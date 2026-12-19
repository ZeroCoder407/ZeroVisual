package com.zerovisual.render;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;

public record WorldContext(Camera camera, DeltaTracker tickCounter, LevelRenderContext raw) {
	public static WorldContext of(LevelRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		return new WorldContext(mc.gameRenderer.mainCamera(), mc.getDeltaTracker(), context);
	}

	public net.minecraft.client.renderer.state.level.CameraRenderState cameraState() {
		return raw.levelState().cameraRenderState;
	}

	public Matrix4f positionMatrix() {
		return new Matrix4f();
	}
}
