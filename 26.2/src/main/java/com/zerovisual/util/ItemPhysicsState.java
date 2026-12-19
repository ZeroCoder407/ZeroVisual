package com.zerovisual.util;

public interface ItemPhysicsState {
	boolean zerovisual$isOnGround();

	void zerovisual$setOnGround(boolean onGround);

	float zerovisual$velocityX();

	float zerovisual$velocityZ();

	void zerovisual$setVelocity(float x, float z);
}
