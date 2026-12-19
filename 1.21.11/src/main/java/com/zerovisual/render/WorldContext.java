package com.zerovisual.render;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import org.joml.Matrix4f;

public record WorldContext(Camera camera, DeltaTracker tickCounter, WorldRenderContext raw) {
	public static WorldContext of(WorldRenderContext context) {
		Minecraft mc = Minecraft.getInstance();
		return new WorldContext(mc.gameRenderer.getMainCamera(), mc.getDeltaTracker(), context);
	}

	public net.minecraft.client.renderer.state.CameraRenderState cameraState() {
		return raw.worldState().cameraRenderState;
	}

	public Matrix4f positionMatrix() {
		return new Matrix4f();
	}
}
