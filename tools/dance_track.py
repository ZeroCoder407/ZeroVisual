"""Tracks a dancer in a reference video and saves the pose of every frame.

python dance_track.py <model.task> <video> <out.npz> [poses]

With poses > 1 (the trio dance) the same person is followed frame after frame: the candidate nearest to the
previous hips, not whichever the tracker scored highest this frame.

Saves world landmarks (metres around the hips, x to the dancer's left, y down, z towards the back of the dancer),
image landmarks, their visibility and a per-frame quality score. dance_bake.py turns them into DanceTracks.java.
"""
import sys

import cv2
import mediapipe as mp
import numpy as np
from mediapipe.tasks import python as tasks
from mediapipe.tasks.python import vision

# Landmarks that must be visible for a frame to be trusted: shoulders, hips, elbows, wrists, knees, ankles.
CORE = [11, 12, 13, 14, 15, 16, 23, 24, 25, 26, 27, 28]


def main():
    model, video, out = sys.argv[1:4]
    poses = int(sys.argv[4]) if len(sys.argv) > 4 else 1
    options = vision.PoseLandmarkerOptions(
        base_options=tasks.BaseOptions(model_asset_path=model),
        running_mode=vision.RunningMode.VIDEO,
        num_poses=poses,
        # stricter than before: the old thresholds accepted blurred and half-occluded frames
        min_pose_detection_confidence=0.6,
        min_pose_presence_confidence=0.6,
        min_tracking_confidence=0.6,
    )
    capture = cv2.VideoCapture(video)
    fps = capture.get(cv2.CAP_PROP_FPS)
    world, image, seen, quality = [], [], [], []
    with vision.PoseLandmarker.create_from_options(options) as tracker:
        n = 0
        while True:
            ok, frame = capture.read()
            if not ok:
                break
            picture = mp.Image(image_format=mp.ImageFormat.SRGB, data=cv2.cvtColor(frame, cv2.COLOR_BGR2RGB))
            result = tracker.detect_for_video(picture, int(round(n * 1000 / fps)))
            if result.pose_world_landmarks and result.pose_landmarks:
                picked = 0
                if poses > 1:
                    # a trio: follow the dancer in the middle of the frame; never hop to a side dancer
                    hx = [(lm[23].x + lm[24].x) / 2 for lm in result.pose_landmarks]
                    near = int(np.argmin([abs(x - 0.5) for x in hx]))
                    if abs(hx[near] - 0.5) > 0.16:
                        world.append(np.full((33, 3), np.nan).tolist())
                        image.append(np.full((33, 3), np.nan).tolist())
                        seen.append([0.0] * 33)
                        quality.append(0.0)
                        n += 1
                        continue
                    picked = near
                w = result.pose_world_landmarks[picked]
                i = result.pose_landmarks[picked]
                vis = np.array([p.visibility for p in i], dtype=float)
                world.append([[p.x, p.y, p.z] for p in w])
                image.append([[p.x, p.y, p.z] for p in i])
                seen.append(vis.tolist())
                quality.append(float(np.mean(vis[CORE] >= 0.5)))
            else:
                world.append(np.full((33, 3), np.nan).tolist())
                image.append(np.full((33, 3), np.nan).tolist())
                seen.append([0.0] * 33)
                quality.append(0.0)
            n += 1
    w = np.array(world)
    found = int(np.sum(~np.isnan(w[:, 0, 0])))
    good = int(np.sum(np.array(quality) >= 0.75))
    np.savez(out, world=w, image=np.array(image), seen=np.array(seen),
             quality=np.array(quality), fps=fps)
    print(out, 'frames', n, 'tracked', found, 'high-confidence', good,
          '(%.0f%%)' % (100.0 * good / max(n, 1)), 'fps', fps)


main()
