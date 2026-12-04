package com.zerovisual.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

/** World effects for 1.16.5: camera-relative geometry through the vanilla Tessellator. */
public final class WorldRender {
	private WorldRender() {
	}

	public static void begin(WorldRenderContext context) {
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.disableCull();
	}

	public static void end() {
		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
	}

	/** Matrix at a world position, facing the camera. */
	public static Matrix4f billboard(Vec3d pos, Vec3d cam, Quaternionf cameraRotation) {
		return new Matrix4f()
			.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z))
			.rotate(cameraRotation);
	}

	/** Matrix lying flat (XZ plane) at a world position. */
	public static Matrix4f flat(Vec3d pos, Vec3d cam) {
		return new Matrix4f()
			.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z))
			.rotateX((float) Math.toRadians(90));
	}

	public static void glowDot(Matrix4f m, float radius, int color) {
		int halo = ColorUtil.fade(color, 0.45f);
		Render2D.shape(m, -radius * 3, -radius * 3, radius * 6, radius * 6, radius * 3, 0, 0, halo, halo, halo, halo);
		Render2D.shape(m, -radius, -radius, radius * 2, radius * 2, radius, 0, 0, color, color, color, color);
	}

	public static void ring(Matrix4f m, float radius, float thickness, int colorA, int colorB, float glow) {
		if (glow > 0) {
			int ga = ColorUtil.fade(colorA, 0.35f), gb = ColorUtil.fade(colorB, 0.35f);
			Render2D.shape(m, -radius, -radius, radius * 2, radius * 2, radius, 0, 0, ga, gb, gb, ga);
		}
		Render2D.shape(m, -radius, -radius, radius * 2, radius * 2, radius, thickness, 0, colorA, colorB, colorB, colorA);
	}

	public static void quads(java.util.function.Consumer<com.zerovisual.fx.Quads> body) {
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		draw(body);
	}

	public static void quadsAdditive(java.util.function.Consumer<com.zerovisual.fx.Quads> body) {
		RenderSystem.enableBlend();
		RenderSystem.blendFunc(com.mojang.blaze3d.platform.GlStateManager.SrcFactor.SRC_ALPHA, com.mojang.blaze3d.platform.GlStateManager.DstFactor.ONE);
		draw(body);
		RenderSystem.defaultBlendFunc();
	}

	private static void draw(java.util.function.Consumer<com.zerovisual.fx.Quads> body) {
		BufferBuilder buffer = Tessellator.getInstance().getBuffer();
		buffer.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
		body.accept((m, x, y, z, c) -> {
			Vector3f v = m.transformPosition(x, y, z, new Vector3f());
			buffer.vertex(v.x, v.y, v.z).color(c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24).next();
		});
		Tessellator.getInstance().draw();
	}

	public static void shape(Matrix4f m, float x, float y, float w, float h, float radius, float thickness, float softness,
							 int topLeft, int topRight, int bottomRight, int bottomLeft) {
		Render2D.shape(m, x, y, w, h, radius, thickness, softness, topLeft, topRight, bottomRight, bottomLeft);
	}

	/** Nothing is queued separately on 1.16.5. */
	public static void flush() {
	}
}
