package com.zerovisual.emote;

public record Emote(String id, String name, float duration, boolean loop, boolean group, int groupSize, Animation animation) {
	public Emote(String id, String name, float duration, boolean loop, Animation animation) {
		this(id, name, duration, loop, false, 0, animation);
	}

	public Emote(String id, String name, float duration, boolean loop, boolean group, Animation animation) {
		this(id, name, duration, loop, group, 0, animation);
	}

	@FunctionalInterface
	public interface Animation {
		void sample(float t, EmotePose p);
	}
}
