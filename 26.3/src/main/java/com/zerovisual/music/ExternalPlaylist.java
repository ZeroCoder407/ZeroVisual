package com.zerovisual.music;

import java.util.ArrayList;
import java.util.List;

public final class ExternalPlaylist {
	private ExternalPlaylist() {}

	public static List<MusicTrack> parse(String text) {
		List<MusicTrack> result = new ArrayList<>();
		if (text == null || text.length() > 2000000) return result;
		String source = "Playlist";
		for (String line : text.replace("\uFEFF", "").split("\\r\\n?|\\n", 10002)) {
			line = line.trim();
			if (line.startsWith("#ZV\t")) {
				source = clean(line.substring(4));
				continue;
			}
			if (line.startsWith("#EXTINF:") && line.contains(",")) line = line.substring(line.indexOf(',') + 1);
			else if (line.isEmpty() || line.startsWith("#") || line.startsWith("/") || line.contains("://")
					|| line.matches("(?i).*\\.(mp3|flac|m4a|wav|ogg|opus)$")) continue;
			String[] parts = line.indexOf(9) >= 0 ? line.split("\t", 2) : line.split("\\t| [–—-] ", 2);
			String artist = parts.length == 2 ? clean(parts[0]) : "";
			String title = clean(parts[parts.length - 1]);
			if (title.isEmpty()) continue;
			result.add(new MusicTrack("playlist", Integer.toString(result.size()), source, title, artist, 0, "", ""));
			if (result.size() == 10000) break;
		}
		return result;
	}

	private static String clean(String value) {
		String s = value.replaceAll("[\\p{Cntrl}§]", "").trim();
		return s.substring(0, Math.min(240, s.length()));
	}
}
