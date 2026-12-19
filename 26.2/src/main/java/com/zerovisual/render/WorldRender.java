package com.zerovisual.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;

public final class WorldRender {
	private static final PoseStack IDENTITY = new PoseStack();
	private static @Nullable SubmitNodeCollector collector;
	private static @Nullable CameraRenderState cameraState;

	private WorldRender() {
	}

	public static void begin(LevelRenderContext context) {
		collector = context.submitNodeCollector();
		cameraState = context.levelState().cameraRenderState;
	}

	public static @Nullable CameraRenderState cameraState() {
		return cameraState;
	}

	public static void end() {
		collector = null;
	}

	public static @Nullable SubmitNodeCollector collector() {
		return collector;
	}

	public static void withCollector(SubmitNodeCollector target, Runnable draw) {
		SubmitNodeCollector previous = collector;
		collector = target;
		try {
			draw.run();
		} finally {
			collector = previous;
		}
	}

	public static Matrix4f billboard(Vec3 pos, Vec3 cam, Quaternionf cameraRotation) {
		return new Matrix4f()
			.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z))
			.rotate(cameraRotation);
	}

	public static Matrix4f flat(Vec3 pos, Vec3 cam) {
		return new Matrix4f()
			.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z))
			.rotateX((float) Math.toRadians(90));
	}

	public static void shape(Matrix4fc m, float x, float y, float w, float h, float radius, float thickness, float softness,
							 int topLeft, int topRight, int bottomRight, int bottomLeft, boolean seeThrough) {
		if (collector == null || w <= 0 || h <= 0) return;
		Matrix4f pose = new Matrix4f(m);
		int c0 = Render2D.applyAlpha(topLeft), c1 = Render2D.applyAlpha(topRight), c2 = Render2D.applyAlpha(bottomRight), c3 = Render2D.applyAlpha(bottomLeft);
		RenderType type = seeThrough ? ZvPipelines.WORLD_SHAPE_SEE_THROUGH_TYPE : ZvPipelines.WORLD_SHAPE_TYPE;
		collector.submitCustomGeometry(IDENTITY, type,
			(p, buffer) -> Render2D.shapeVertices(buffer, null, pose, x, y, w, h, radius, thickness, softness, c0, c1, c2, c3));
	}

	public static void shape(Matrix4fc m, float x, float y, float w, float h, float radius, float thickness, float softness,
							 int topLeft, int topRight, int bottomRight, int bottomLeft) {
		shape(m, x, y, w, h, radius, thickness, softness, topLeft, topRight, bottomRight, bottomLeft, false);
	}

	public static void glowDot(Matrix4fc m, float radius, int color) {
		int halo = ColorUtil.fade(color, 0.45f);
		shape(m, -radius * 3, -radius * 3, radius * 6, radius * 6, radius * 3, 0, radius * 2.5f, halo, halo, halo, halo);
		shape(m, -radius, -radius, radius * 2, radius * 2, radius, 0, 0, color, color, color, color);
	}

	public static void ring(Matrix4fc m, float radius, float thickness, int colorA, int colorB, float glow) {
		if (glow > 0) {
			int ga = ColorUtil.fade(colorA, 0.35f), gb = ColorUtil.fade(colorB, 0.35f);
			shape(m, -radius, -radius, radius * 2, radius * 2, radius, 0, glow, ga, gb, gb, ga);
		}
		shape(m, -radius, -radius, radius * 2, radius * 2, radius, thickness, 0, colorA, colorB, colorB, colorA);
	}

	public static void geometry(RenderType type, java.util.function.Consumer<VertexConsumer> builder) {
		if (collector == null) return;
		collector.submitCustomGeometry(IDENTITY, type, (p, buffer) -> builder.accept(buffer));
	}

	public static void flush() {
	}

	public static void quads(java.util.function.Consumer<com.zerovisual.fx.Quads> body) {
		geometry(ZvPipelines.WORLD_COLOR_TYPE, b -> body.accept((m, x, y, z, c) -> b.addVertex(m, x, y, z).setColor(c)));
	}

	public static void quadsAdditive(java.util.function.Consumer<com.zerovisual.fx.Quads> body) {
		geometry(ZvPipelines.WORLD_COLOR_ADDITIVE_TYPE, b -> body.accept((m, x, y, z, c) -> b.addVertex(m, x, y, z).setColor(c)));
	}

	public static void bentTop(net.minecraft.world.level.block.state.BlockState state, net.minecraft.core.BlockPos pos, float x, float y, float z,
							   boolean[] open, com.zerovisual.fx.WaveSheet.Heights heights) {
		var mc = net.minecraft.client.Minecraft.getInstance();
		var level = mc.level;
		if (level == null) return;
		java.util.List<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart> parts = new java.util.ArrayList<>();
		mc.getModelManager().getBlockStateModelSet().get(state).collectParts(net.minecraft.util.RandomSource.create(state.getSeed(pos)), parts);
		net.minecraft.core.BlockPos above = pos.above();
		int light = net.minecraft.util.LightCoordsUtil.pack(level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, above), level.getBrightness(net.minecraft.world.level.LightLayer.SKY, above));
		int overlay = net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY;
		geometry(net.minecraft.client.renderer.Sheets.cutoutBlockItemSheet(), b -> {
			com.zerovisual.fx.WaveSheet.Sink sink = (vx, vy, vz, color, u, v, nx, ny, nz) -> b.addVertex(vx, vy, vz, color, u, v, overlay, light, nx, ny, nz);
			float wx = pos.getX(), wz = pos.getZ();
			for (var part : parts) {
				for (var quad : part.getQuads(net.minecraft.core.Direction.UP)) {
					var sprite = quad.materialInfo().sprite();
					com.zerovisual.fx.WaveSheet.top(sink, x, y, z, wx, wz, sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1(), tint(mc, state, level, pos, quad), heights);
				}
				net.minecraft.core.Direction[] sides = {net.minecraft.core.Direction.NORTH, net.minecraft.core.Direction.EAST, net.minecraft.core.Direction.SOUTH, net.minecraft.core.Direction.WEST};
				for (int side = 0; side < 4; side++) {
					if (!open[side]) continue;
					for (var quad : part.getQuads(sides[side])) {
						var sprite = quad.materialInfo().sprite();
						com.zerovisual.fx.WaveSheet.side(sink, side, x, y, z, wx, wz, sprite.getU0(), sprite.getV0(), sprite.getU1(), sprite.getV1(), tint(mc, state, level, pos, quad), heights);
					}
				}
			}
		});
	}

	private static int tint(net.minecraft.client.Minecraft mc, net.minecraft.world.level.block.state.BlockState state, net.minecraft.client.multiplayer.ClientLevel level,
							net.minecraft.core.BlockPos pos, net.minecraft.client.resources.model.geometry.BakedQuad quad) {
		int index = quad.materialInfo().tintIndex();
		if (index < 0) return 0xFFFFFFFF;
		var source = mc.getBlockColors().getTintSource(state, index);
		return source == null ? 0xFFFFFFFF : 0xFF000000 | source.colorInWorld(state, level, pos);
	}

	public static void line(VertexConsumer buffer, Matrix4fc m, float x0, float y0, float x1, float y1, float width, int color0, int color1) {
		float dx = x1 - x0, dy = y1 - y0;
		float len = (float) Math.sqrt(dx * dx + dy * dy);
		if (len < 1e-6f) return;
		float nx = -dy / len * width / 2, ny = dx / len * width / 2;
		buffer.addVertex(m, x0 + nx, y0 + ny, 0).setColor(color0);
		buffer.addVertex(m, x0 - nx, y0 - ny, 0).setColor(color0);
		buffer.addVertex(m, x1 - nx, y1 - ny, 0).setColor(color1);
		buffer.addVertex(m, x1 + nx, y1 + ny, 0).setColor(color1);
	}

	public static void text(Matrix4fc m, Component text, float x, float y, int color, int background, boolean seeThrough) {
		text(m, text, x, y, color, background, seeThrough, false);
	}

	public static void text(Matrix4fc m, Component text, float x, float y, int color, int background, boolean seeThrough, boolean shadow) {
		if (collector == null) return;
		PoseStack stack = new PoseStack();
		stack.last().pose().set(m);

		collector.order(1).submitText(stack, x, y, text.getVisualOrderText(), shadow,
			seeThrough ? Font.DisplayMode.SEE_THROUGH : Font.DisplayMode.NORMAL, LightCoordsUtil.FULL_BRIGHT, color, background, 0);
	}

	public static Font font() {
		return Minecraft.getInstance().font;
	}
}
