"""Turns tracked dances (dance_track.py) into the joint angles of the player model and writes DanceTracks.java.

python dance_bake.py <dir with tracked *.npz> <out DanceTracks.java>

Model axes match the tracker: x to the left of the dancer, y down, z to their back.
Only the new dances are re-baked; the entries already in the output file (RAT, RAMPAGE, FUNK, GROUP) are kept.
"""
import re
import sys

import numpy as np

RATE = 25
LEG = 6.0
SPREAD = 1.22

# key, source npz, minimum loop, maximum loop, crossfade seconds, jumps, mirrored video
NEW_DANCES = [
    ('CHINEHIT', 'ChineHit', 4.5, 8.0, 0.45, False, False),
    ('DANCIN', 'Dancin', 2.5, 6.0, 0.45, False, False),
    ('HYPE', 'Hype', 3.0, 5.5, 0.40, False, False),
    ('TUTU', 'TuTu', 4.0, 8.0, 0.45, False, False),
]

# Landmarks that define the dance: shoulders, elbows, wrists, hips, knees, ankles and feet.
CORE = [11, 12, 13, 14, 15, 16, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32]


def fill(a):
    """Linear interpolation over gaps; an all-empty column stays at zero instead of failing."""
    a = a.copy()
    t = np.arange(len(a))
    for j in range(a.shape[1]):
        for k in range(a.shape[2]):
            good = ~np.isnan(a[:, j, k])
            if good.sum() < 2:
                a[:, j, k] = 0.0
            else:
                a[:, j, k] = np.interp(t, t[good], a[good, j, k])
    return a


def smooth(a, sigma):
    r = int(sigma * 3)
    w = np.exp(-0.5 * (np.arange(-r, r + 1) / sigma) ** 2)
    w /= w.sum()
    flat = a.reshape(len(a), -1)
    out = np.stack([np.convolve(np.pad(flat[:, i], r, mode='edge'), w, mode='valid')
                    for i in range(flat.shape[1])], axis=1)
    return out.reshape(a.shape)


def smooth1(v, sigma):
    r = int(sigma * 3)
    w = np.exp(-0.5 * (np.arange(-r, r + 1) / sigma) ** 2)
    w /= w.sum()
    return np.convolve(np.pad(v, r, mode='edge'), w, mode='valid')


def deglitch(a, threshold):
    """A point that jumped away from both neighbours and came back is a tracker glitch."""
    if len(a) < 3:
        return a
    prev, nxt = a[:-2], a[2:]
    cur = a[1:-1]
    jump = np.abs(cur - prev) + np.abs(cur - nxt)
    returns = np.abs(nxt - prev)
    glitch = (jump > 2 * threshold) & (returns < threshold * 0.6)
    cur[glitch] = np.nan
    return a


def clean(world, image, seen, quality, fps):
    """Rejects low-confidence points, isolated jumps and whole bad frames before smoothing."""
    world = world.copy()
    image = image.copy()
    vis = np.asarray(seen, dtype=float)
    core = np.zeros(33, dtype=bool)
    core[CORE] = True
    low = vis < np.where(core, 0.5, 0.3)
    world[low] = np.nan
    image[low] = np.nan
    bad = np.asarray(quality) < 0.5
    world[bad] = np.nan
    image[bad] = np.nan
    world = smooth(fill(deglitch(world, 0.35)), 1.1)
    image = smooth(fill(deglitch(image, 0.12)), 1.1)
    return world, image


def unit(v):
    return v / (np.linalg.norm(v) + 1e-9)


def euler(r):
    y = np.arcsin(np.clip(-r[2, 0], -1, 1))
    return np.arctan2(r[2, 1], r[2, 2]), y, np.arctan2(r[1, 0], r[0, 0])


def steady(r, last):
    """The same rotation has two sets of angles: the one nearest to the last frame keeps a limb from flipping."""
    a = np.array(euler(r))
    b = np.array([a[0] + np.pi, np.pi - a[1], a[2] + np.pi])
    if last is None:
        return a
    a += 2 * np.pi * np.round((last - a) / (2 * np.pi))
    b += 2 * np.pi * np.round((last - b) / (2 * np.pi))
    return a if np.abs(a - last).sum() <= np.abs(b - last).sum() else b


def turn(y, z):
    cy, sy, cz, sz = np.cos(y), np.sin(y), np.cos(z), np.sin(z)
    return np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]])


def limb(parent, a, b, c, sign, prev):
    """Rotation of a limb in its parent frame; sign -1 bends forwards (arms), +1 backwards (knees)."""
    u = unit(parent.T @ (b - a))
    f = unit(parent.T @ (c - b))
    bend = float(np.arccos(np.clip(u @ f, -1, 1)))
    # nothing in a human body bends past ~155 degrees; MediaPipe invents such folds when the limb is occluded
    bend = min(bend, 2.7)
    side = f - u * (u @ f)
    z = prev - u * (u @ prev)
    if np.linalg.norm(side) > 1e-4:
        k = min(1.0, bend / 0.45)
        z = (1 - k) * unit(z) + k * unit(side) * sign
    z = unit(z - u * (u @ z))
    x = unit(np.cross(u, z))
    r = np.stack([x, u, np.cross(x, u)], axis=1)
    return r, sign * bend, r[:, 2].copy()


def frame(x, y):
    x = unit(x)
    y = unit(y - x * (x @ y))
    return np.stack([x, y, np.cross(x, y)], axis=1)


def bake(world, image, fps, jumps):
    n = len(world)
    spine = np.mean((world[:, 23] + world[:, 24]) - (world[:, 11] + world[:, 12]), axis=0)
    s = unit(spine)
    down = np.array([0, 1.0, 0])
    v = np.cross(s, down)
    c = s @ down
    k = np.array([[0, -v[2], v[1]], [v[2], 0, -v[0]], [-v[1], v[0], 0]])
    tilt = np.eye(3) + k + k @ k / (1 + c)
    world = world @ tilt.T

    H0 = [frame(p[23] - p[24], np.array([0, 1.0, 0])) for p in world]
    yaw = float(np.median([euler(h)[1] for h in H0]))
    world = world @ turn(-yaw, 0).T

    def chest(p):
        return frame(p[11] - p[12], (p[23] + p[24]) / 2 - (p[11] + p[12]) / 2)

    def face(p):
        x = unit(p[7] - p[8])
        back = (p[7] + p[8]) / 2 - p[0]
        z = unit(back - x * (x @ back))
        return np.stack([x, np.cross(z, x), z], axis=1)

    bends = np.array([euler(frame(p[23] - p[24], np.array([0, 1.0, 0])).T @ chest(p)) for p in world])
    chest_fix = turn(np.median(bends[:, 1]), np.median(bends[:, 2])).T
    heads = np.array([euler((chest(p) @ chest_fix).T @ face(p)) for p in world])
    head_fix = turn(np.median(heads[:, 1]), np.median(heads[:, 2])).T

    hx = (image[:, 23, 0] + image[:, 24, 0]) / 2
    hy = (image[:, 23, 1] + image[:, 24, 1]) / 2
    torso = np.linalg.norm((image[:, 23, :2] + image[:, 24, :2]) / 2 - (image[:, 11, :2] + image[:, 12, :2]) / 2, axis=1)
    torso = np.maximum(torso, 1e-3)
    px = 12.0 / torso
    window = int(fps * 2.5) | 1
    kernel = np.ones(window) / window
    slow = np.convolve(np.pad(hx, window // 2, mode='edge'), kernel, mode='valid')
    side = np.clip((hx - slow) * px, -5, 5)

    # forward/back: a bigger torso in the frame means the dancer came closer to the camera
    depth = -(np.median(torso) / torso - 1.0) * 1.8
    depth = smooth1(depth, 0.8)
    depth = np.clip(depth - np.median(depth), -1.2, 1.2)

    out = np.zeros((n, 28))
    z = {'ra': np.array([0, 0, 1.0]), 'la': np.array([0, 0, 1.0]),
         'rl': np.array([0, 0, 1.0]), 'll': np.array([0, 0, 1.0])}
    stands = np.zeros(n)
    last = {}

    def track(key, r):
        last[key] = steady(r, last.get(key))
        return last[key]

    for i in range(n):
        p = world[i]
        H = frame(p[23] - p[24], np.array([0, 1.0, 0]))
        C = chest(p) @ chest_fix
        W = H.T @ C
        Hd = C.T @ face(p) @ head_fix
        ra, re, z['ra'] = limb(C, p[12], p[14], p[16], -1, z['ra'])
        la, le, z['la'] = limb(C, p[11], p[13], p[15], -1, z['la'])
        rl, rk, z['rl'] = limb(H, p[24], p[26], p[28], 1, z['rl'])
        ll, lk, z['ll'] = limb(H, p[23], p[25], p[27], 1, z['ll'])
        hr = track('hip', H)
        wr = track('waist', W)
        dr = track('head', Hd)
        foot = []
        for r, b in ((rl, rk), (ll, lk)):
            knee = r @ np.array([0, LEG, 0])
            ankle = r @ np.array([0, LEG * np.cos(b), LEG * np.sin(b)])
            foot.append((H @ (knee + ankle))[1])
        stands[i] = max(foot)
        out[i] = [side[i], 0, depth[i], *hr, *wr, *dr,
                  *track('ra', ra), re, *track('la', la), le,
                  *track('rl', rl), rk, *track('ll', ll), lk]
    lift = np.zeros(n)
    if jumps:
        rise = (np.median(hy) - hy) * px
        lift = np.clip((rise - np.median(rise)) - (stands - np.median(stands)), 0, 6)
        lift[lift < 1.0] = 0
    low = np.minimum(np.abs(out[:, 22]), np.abs(out[:, 26]))
    out[:, 22] *= SPREAD
    out[:, 26] *= SPREAD
    out[:, 1] = 2 * LEG - stands - lift + 2 * LEG * (np.cos(low) - np.cos(low * SPREAD))
    out[:, 0] = np.clip(out[:, 0], -5, 5)
    return out


def mirrored(a):
    """Mirror a baked table across the sagittal plane: swap sides, flip side offsets and Y/Z rotations."""
    m = a.copy()
    m[:, 0] *= -1
    for base in (3, 6, 9):
        m[:, base + 1] *= -1
        m[:, base + 2] *= -1
    m[:, [12, 13, 14, 15, 16, 17, 18, 19]] = a[:, [16, 17, 18, 19, 12, 13, 14, 15]]
    m[:, [20, 21, 22, 23, 24, 25, 26, 27]] = a[:, [24, 25, 26, 27, 20, 21, 22, 23]]
    for first in (12, 16, 20, 24):
        m[:, first + 1] *= -1
        m[:, first + 2] *= -1
    return m


def pick_strict(tracks, fps, min_sec, max_sec, cut):
    """A close loop inside one cut-free take, with a real dance and a strict seam quality gate.

    Preferred: pose mismatch <= 0.30 rad and speed mismatch <= 0.16. When the source has no such loop
    (continuous hand-in-hand choreography), the best available loop is used and its quality is printed.
    """
    n = len(tracks)
    speed = np.mean(np.abs(np.diff(tracks[:, 3:], axis=0)), axis=1)
    bounds = [0] + [int(i) for i in np.where(cut)[0]] + [n]
    weights = np.ones(28)
    weights[[0, 1, 2]] = 2.5
    weights[3:12] = 0.8
    weights[[15, 19, 23, 27]] = 1.2
    accepted = []
    fallback = None
    for a, b in zip(bounds[:-1], bounds[1:]):
        margin = int(0.40 * fps)
        i0, i1 = a + margin, b - margin
        if i1 - i0 < int(1.6 * fps):
            continue
        for i in range(i0, i1):
            va = tracks[i] - tracks[i - 1]
            j0 = i + int(1.5 * fps)
            j1 = min(i1, i + int(max_sec * fps))
            for j in range(j0, j1):
                err = float(np.mean(np.abs(tracks[i] - tracks[j]) * weights))
                vb = tracks[j] - tracks[j - 1]
                dv = va - vb
                dv[3:] = (dv[3:] + np.pi) % (2 * np.pi) - np.pi
                verr = float(np.mean(np.abs(dv) * weights))
                motion = float(np.mean(speed[i:j]))
                sec = (j - i) / fps
                if motion < 0.012:
                    continue
                entry = (err, verr, i, j, motion, sec)
                if fallback is None or err + 0.4 * verr < fallback[0] + 0.4 * fallback[1]:
                    fallback = entry
                if sec >= min_sec and err <= 0.30 and verr <= 0.16:
                    score = err + 0.4 * verr - 0.030 * sec - 0.20 * motion
                    accepted.append((score, entry))
    if accepted:
        accepted.sort()
        _, best = accepted[0]
    else:
        best = fallback
    if best is None:
        return None
    err, verr, i, j, motion, sec = best
    return (err + 0.4 * verr, err, verr, i, j, motion)


def line(name, table):
    rows = ';'.join(','.join(str(int(round(v * 100))) for v in row) for row in table)
    return '\tstatic final DanceTrack %s = new DanceTrack(%d, "%s");\n' % (name, RATE, rows)


def main():
    root, target = sys.argv[1:3]
    generated = {}
    for name, file_name, min_sec, max_sec, fade, jumps, mirror in NEW_DANCES:
        d = np.load(root + '/' + file_name + '.npz')
        fps = float(d['fps'])
        world, image = clean(d['world'], d['image'], d['seen'], d['quality'], fps)
        tracks = bake(world, image, fps, jumps)
        if mirror:
            tracks = mirrored(tracks)
        err, pose_err, verr, i, j, motion = pick_strict(tracks, fps, min_sec, max_sec, d['cut'])
        sec = (j - i) / fps
        print('%-9s loop %5.2f..%5.2f s  %.2fs  pose %.3f  vel %.3f  motion %.3f' %
              (name, i / fps, j / fps, sec, pose_err, verr, motion))
        count = int(round(sec * RATE))
        t = i + np.arange(count) * fps / RATE
        table = np.stack([np.interp(t, np.arange(len(tracks)), tracks[:, k]) for k in range(28)], axis=1)
        m = int(fade * RATE)
        for q in range(m):
            w = (q + 1) / (m + 1)
            w = w * w * (3 - 2 * w)
            table[count - m + q] = table[count - m + q] * (1 - w) + table[0] * w
        assert np.isfinite(table).all(), name
        seam = np.abs(((table[-1] - table[0] + np.pi) % (2 * np.pi)) - np.pi)[2:]
        if seam.max() > 0.9:
            print('  WARNING: loop seam up to %.2f rad' % seam.max())
        generated[name] = line(name, table)

    # keep the already baked dances untouched; replace or append the new ones
    try:
        text = open(target, encoding='utf-8').read()
    except FileNotFoundError:
        text = ''
    old_lines = {m.group(1): m.group(0) for m in
                 re.finditer(r'\tstatic final DanceTrack (\w+) = new DanceTrack\(\d+, "[^"]*"\);\n', text)}
    order = [m.group(1) for m in
             re.finditer(r'\tstatic final DanceTrack (\w+) = new DanceTrack\(\d+, "[^"]*"\);\n', text)]
    lines = []
    for name in order:
        lines.append(generated.pop(name, old_lines[name]))
    for name in generated:
        order.append(name)
        lines.append(generated[name])
    body = ('package com.zerovisual.emote;\n\n'
            '/** Dances tracked from reference videos. Generated by tools/dance_bake.py, do not edit by hand. */\n'
            'final class DanceTracks {\n' + ''.join(lines) + '\n\tprivate DanceTracks() {\n\t}\n}\n')
    with open(target, 'w', encoding='utf-8', newline='') as f:
        f.write(body)
    print('wrote', target, 'with', len(lines), 'dances')


if __name__ == '__main__':
	main()
