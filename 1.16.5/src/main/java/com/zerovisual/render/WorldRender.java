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
	private static Matrix4f view;
	private static final java.util.Deque<State> states = new java.util.ArrayDeque<>();
	private WorldRender() { }

	private static final class State {
		final Matrix4f camera = view;
		final boolean depth = GL11.glIsEnabled(GL11.GL_DEPTH_TEST);
		final boolean depthMask = GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK);
		final boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
		final boolean blend = GL11.glIsEnabled(GL11.GL_BLEND);
		final boolean texture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
		final boolean alphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
		final int depthFunc = GL11.glGetInteger(GL11.GL_DEPTH_FUNC);
		final int srcRgb = GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_RGB);
		final int dstRgb = GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_RGB);
		final int srcAlpha = GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_SRC_ALPHA);
		final int dstAlpha = GL11.glGetInteger(org.lwjgl.opengl.GL14.GL_BLEND_DST_ALPHA);
	}

	public static void begin(WorldRenderContext context) {
		states.push(new State());
		view = Render2D.toMatrix(context.matrixStack().peek().getModel());
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.disableCull();
	}

	public static void end() {
		State state = states.pop();
		view = state.camera;
		if (state.depth) RenderSystem.enableDepthTest(); else RenderSystem.disableDepthTest();
		RenderSystem.depthMask(state.depthMask);
		RenderSystem.depthFunc(state.depthFunc);
		if (state.cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
		if (state.texture) RenderSystem.enableTexture(); else RenderSystem.disableTexture();
		if (state.alphaTest) RenderSystem.enableAlphaTest(); else RenderSystem.disableAlphaTest();
		RenderSystem.blendFuncSeparate(state.srcRgb, state.dstRgb, state.srcAlpha, state.dstAlpha);
		if (state.blend) RenderSystem.enableBlend(); else RenderSystem.disableBlend();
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
		Render2D.glow(m, 0, 0, radius * 3, radius * 3, halo);
		Render2D.shape(m, -radius, -radius, radius * 2, radius * 2, radius, 0, 0, color, color, color, color);
	}

	public static void ring(Matrix4f m, float radius, float thickness, int colorA, int colorB, float glow) {
		if (glow > 0) {
			int ga = ColorUtil.fade(colorA, 0.35f), gb = ColorUtil.fade(colorB, 0.35f);
			Render2D.shape(m, -radius, -radius, radius * 2, radius * 2, radius, thickness + glow, glow, ga, gb, gb, ga);
		}
		Render2D.shape(m, -radius, -radius, radius * 2, radius * 2, radius, thickness, 0, colorA, colorB, colorB, colorA);
	}

	public static void text(Matrix4f model, String text, float x, float y, int color) {
		net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
		Matrix4f transform = view(model);
		net.minecraft.client.render.VertexConsumerProvider.Immediate buffers = mc.getBufferBuilders().getEntityVertexConsumers();
		net.minecraft.client.render.VertexConsumerProvider transformed = layer ->
			new TransformVertexConsumer(buffers.getBuffer(layer), transform);
		net.minecraft.util.math.Matrix4f identity = new net.minecraft.util.math.Matrix4f();
		identity.loadIdentity();
		mc.textRenderer.draw(text, x, y, color, false, identity, transformed, false, 0, 0xF000F0);
		buffers.draw();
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

	public static void solidQuads(java.util.function.Consumer<com.zerovisual.fx.Quads> body) {
		draw(body, true);
	}

	private static void draw(java.util.function.Consumer<com.zerovisual.fx.Quads> body) {
		draw(body, false);
	}

	private static void draw(java.util.function.Consumer<com.zerovisual.fx.Quads> body, boolean solid) {
		boolean cull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
		if (solid) RenderSystem.enableCull(); else RenderSystem.disableCull();
		RenderSystem.disableTexture();
		RenderSystem.shadeModel(GL11.GL_SMOOTH);
		BufferBuilder buffer = Tessellator.getInstance().getBuffer();
		buffer.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
		body.accept((m, x, y, z, c) -> {
			Vector3f v = m.transformPosition(x, y, z, new Vector3f());
			if (view != null) view.transformPosition(v);
			buffer.vertex(v.x, v.y, v.z).color(c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24).next();
		});
		Tessellator.getInstance().draw();
		RenderSystem.shadeModel(GL11.GL_FLAT);
		RenderSystem.enableTexture();
		if (cull) RenderSystem.enableCull(); else RenderSystem.disableCull();
	}

	/** Camera transform for immediate world shapes; null while drawing GUI or vanilla text. */
	public static Matrix4f view(Matrix4f model) {
		return view == null ? model : new Matrix4f(view).mul(model);
	}

	public static void shape(Matrix4f m, float x, float y, float w, float h, float radius, float thickness, float softness,
							 int topLeft, int topRight, int bottomRight, int bottomLeft) {
		Render2D.shape(m, x, y, w, h, radius, thickness, softness, topLeft, topRight, bottomRight, bottomLeft);
	}

	/** The top of a block, bent by the wave; the side faces only where the neighbour is open. */
	public static void bentTop(net.minecraft.block.BlockState state, net.minecraft.util.math.BlockPos pos, float x, float y, float z,
							   boolean[] open, com.zerovisual.fx.WaveSheet.Heights heights) {
		net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
		if (mc.world == null) return;
		int light = net.minecraft.client.render.WorldRenderer.getLightmapCoordinates(mc.world, pos.up());
		int overlay = net.minecraft.client.render.OverlayTexture.DEFAULT_UV;
		net.minecraft.client.render.model.BakedModel model = mc.getBlockRenderManager().getModel(state);
		net.minecraft.client.texture.Sprite sprite = model.getSprite();
		int tint = 0xFFFFFFFF;
		try {
			int c = mc.getBlockColors().getColor(state, mc.world, pos);
			if (c != -1) tint = 0xFF000000 | c;
		} catch (RuntimeException ignored) {
		}

		net.minecraft.client.render.BufferBuilder buffer = net.minecraft.client.render.Tessellator.getInstance().getBuffer();
		buffer.begin(7, net.minecraft.client.render.VertexFormats.POSITION_COLOR_TEXTURE_OVERLAY_LIGHT_NORMAL);
		com.zerovisual.fx.WaveSheet.Sink sink = (vx, vy, vz, color, u, v, nx, ny, nz) ->
			buffer.vertex(vx, vy, vz).color((color >> 16) & 255, (color >> 8) & 255, color & 255, (color >>> 24) & 255).texture(u, v).overlay(overlay).light(light).normal(nx, ny, nz).next();

		float wx = pos.getX(), wz = pos.getZ();
		com.zerovisual.fx.WaveSheet.top(sink, x, y, z, wx, wz,
			sprite.getMinU(), sprite.getMinV(), sprite.getMaxU(), sprite.getMaxV(), tint, heights);
		for (int side = 0; side < 4; side++) {
			if (!open[side]) continue;
			com.zerovisual.fx.WaveSheet.side(sink, side, x, y, z, wx, wz,
				sprite.getMinU(), sprite.getMinV(), sprite.getMaxU(), sprite.getMaxV(), tint, heights);
		}
		net.minecraft.client.render.Tessellator.getInstance().draw();
	}

	/** Nothing is queued separately on 1.16.5. */
	public static void flush() {
	}
}
