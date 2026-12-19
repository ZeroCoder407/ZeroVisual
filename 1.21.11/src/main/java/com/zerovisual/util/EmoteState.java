package com.zerovisual.util;

import com.zerovisual.emote.EmotePose;

public interface EmoteState {
	EmotePose zerovisual$pose();

	float zerovisual$weight();

	void zerovisual$setWeight(float weight);
}
