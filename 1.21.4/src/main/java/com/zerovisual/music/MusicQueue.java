package com.zerovisual.music;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class MusicQueue {
	private static List<MusicTrack> tracks = Collections.emptyList();
	private static int index = -1;

	private MusicQueue() {
	}

	public static synchronized void play(List<MusicTrack> list, int i) {
		if (i < 0 || i >= list.size()) return;
		tracks = new ArrayList<>(list);
		index = i;
		MusicPlayer.play(tracks.get(i), 0, false);
	}

	public static synchronized MusicTrack upcoming() {
		return hasNext() ? tracks.get(index + 1) : null;
	}

	public static synchronized int remaining() {
		return index < 0 ? 0 : tracks.size() - index - 1;
	}

	public static synchronized int position(MusicTrack track) {
		if (index >= 0) {
			for (int i = index + 1; i < tracks.size(); i++) {
				if (tracks.get(i).same(track.svc, track.id)) return i - index;
			}
		}
		return 0;
	}

	public static synchronized void queue(MusicTrack track, boolean first) {
		MusicTrack current = MusicPlayer.current();
		if (current == null || MusicPlayer.isSystem() || current.same(track.svc, track.id)) return;
		if (index < 0 || !tracks.get(index).same(current.svc, current.id)) {
			tracks = Collections.singletonList(current);
			index = 0;
		}
		boolean queued = position(track) > 0;
		List<MusicTrack> updated = new ArrayList<>(tracks);
		for (int i = updated.size() - 1; i > index; i--) {
			if (updated.get(i).same(track.svc, track.id)) updated.remove(i);
		}
		if (first) updated.add(index + 1, track);
		else if (!queued) updated.add(track);
		tracks = updated;
	}

	public static synchronized boolean next() {
		if (MusicPlayer.isSystem()) {
			SystemMedia.next();
			return true;
		}
		if (index < 0 || index + 1 >= tracks.size()) return false;
		index++;
		MusicPlayer.play(tracks.get(index), 0, false);
		return true;
	}

	public static synchronized void previous() {
		if (MusicPlayer.isSystem()) {
			SystemMedia.previous();
			return;
		}
		if (MusicPlayer.current() != null && MusicPlayer.position() > 4000) {
			MusicPlayer.seek(0);
			return;
		}
		if (index > 0) {
			index--;
			MusicPlayer.play(tracks.get(index), 0, false);
		} else if (MusicPlayer.current() != null) {
			MusicPlayer.seek(0);
		}
	}

	public static synchronized boolean hasNext() {
		return index >= 0 && index + 1 < tracks.size();
	}

	public static synchronized void clear() {
		tracks = Collections.emptyList();
		index = -1;
	}
}
