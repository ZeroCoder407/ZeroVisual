package com.zerovisual.module.impl.cosmetics;

import com.mojang.blaze3d.systems.RenderSystem;
import com.zerovisual.emote.EmoteAnchor;
import com.zerovisual.emote.Looks;
import com.zerovisual.fx.Shapes;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.WorldRender;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.ModeSetting;
import com.zerovisual.setting.NumberSetting;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.gl.ShaderProgramKeys;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Translucent gradient wings on your back that slowly flap (third person and other players). */
public class Wings extends Module {
	/** Outline of the right wing (x outwards, y up), root at (0, 0). Alternating radii give the feather tips. */
	private static final float[][] SHAPE = {
		{0.10f, 0.22f}, {0.32f, 0.42f}, {0.55f, 0.55f}, {0.78f, 0.58f}, {0.95f, 0.50f}, {1.00f, 0.32f},
		{0.86f, 0.20f}, {0.98f, 0.05f}, {0.80f, -0.04f}, {0.88f, -0.20f}, {0.66f, -0.24f}, {0.70f, -0.42f},
		{0.48f, -0.40f}, {0.46f, -0.58f}, {0.28f, -0.48f}, {0.12f, -0.30f}
	};

	public final ModeSetting style = add(new ModeSetting("Style", "Angel", "Angel", "Dragon"));
	public final NumberSetting size = add(new NumberSetting("Size", 0.7, 0.4, 1.2, 0.05));
	public final NumberSetting flapSpeed = add(new NumberSetting("Flap speed", 1, 0.2, 3, 0.1));
	public final BooleanSetting others = add(new BooleanSetting("Other players", true));

	public Wings() {
		super("Wings", "Wings on your back (third-person view)", Category.COSMETICS);
	}

	/** 0 = Angel, 1 = Dragon; also travels to other players. */
	public int styleIndex() {
		return style.is("Dragon") ? 1 : 0;
	}

	private static String styleOf(int index) {
		return index == 1 ? "Dragon" : "Angel";
	}

	public void render(WorldRenderContext context) {
		if (mc.world == null || mc.player == null) return;
		float tickDelta = context.tickCounter().getTickDelta(true);
		Vec3d cam = context.camera().getPos();
		float time = (System.currentTimeMillis() % 100_000L) / 1000f;

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.disableCull();
		RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

		for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
			boolean self = player == mc.player;
			if (self && !isEnabled()) continue;
			if (self && !context.camera().isThirdPerson()) continue;
			String styleName;
			int accent, light;
			if (self) {
				styleName = style.get();
				accent = Theme.accent();
				light = Theme.accentLight();
			} else {
				if (!others.get() || !com.zerovisual.module.impl.cosmetics.Social.showsOthers()) continue;
				Looks.Look look = Looks.of(player.getUuid());
				if (look == null || !look.wings()) continue;
				styleName = styleOf(look.wingStyle());
				accent = look.accent() >>> 24 == 0 ? Theme.accent() : look.accent();
				light = ColorUtil.brighten(accent, 1.35f);
			}
			if (player.isInvisible() || player.isGliding()) continue;

			Vec3d pos = player.getLerpedPos(tickDelta);
			float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw);
			// faster flapping while moving
			double speed = player.getVelocity().horizontalLength();
			boolean dragon = "Dragon".equals(styleName);
			float beat = dragon ? 0.6f : 1f;
			float flap = (float) Math.sin(time * flapSpeed.getFloat() * beat * (2.2 + speed * 8)) * (dragon ? 26f : 18f) + 22f;
			float back = player.isInSneakingPose() ? 0.35f : 0.18f;
			float height = player.getHeight() * (player.isInSneakingPose() ? 0.7f : 0.74f);

			Matrix4f base = new Matrix4f()
				.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z))
				.mul(EmoteAnchor.chest(player.getUuid(), bodyYaw, height))
				.translate(0, 0, -back);
			drawWing(base, 1, flap, dragon, accent, light);
			drawWing(base, -1, flap, dragon, accent, light);
		}

		RenderSystem.enableCull();
		RenderSystem.depthMask(true);
		RenderSystem.disableBlend();
	}

	/** @param side 1 = right wing, -1 = left wing */
	private void drawWing(Matrix4f base, int side, float flapDegrees, boolean dragonStyle, int accent, int light) {
		float s = size.getFloat();
		// hinge near the spine, the wing tips swing backwards (-z, away from the body) around the vertical axis
		Matrix4f m = new Matrix4f(base)
			.translate(side * 0.08f, 0, 0)
			.rotateY((float) Math.toRadians(side * flapDegrees))
			.scale(side * s, s, s);

		if (dragonStyle) {
			Matrix4f dragon = new Matrix4f(m).scale(1.3f);
			int membrane = ColorUtil.withAlpha(ColorUtil.lerp(accent, 0xFF000000, 0.45f), 0.82f);
			int shade = ColorUtil.withAlpha(ColorUtil.lerp(accent, 0xFF000000, 0.7f), 0.92f);
			int bone = ColorUtil.withAlpha(ColorUtil.lerp(light, 0xFF000000, 0.25f), 1f);
			WorldRender.quads(q -> Shapes.dragonWing(q, dragon, membrane, shade, bone));
			return;
		}

		BufferBuilder fan = Tessellator.getInstance().begin(VertexFormat.DrawMode.TRIANGLE_FAN, VertexFormats.POSITION_COLOR);
		fan.vertex(m, 0, 0, 0).color(ColorUtil.withAlpha(accent, 0.85f));
		for (float[] p : SHAPE) {
			float reach = (float) Math.sqrt(p[0] * p[0] + p[1] * p[1]);
			fan.vertex(m, p[0], p[1], 0).color(ColorUtil.withAlpha(ColorUtil.lerp(accent, light, reach), 0.25f + 0.2f * (1 - reach)));
		}
		BufferRenderer.drawWithGlobalProgram(fan.end());

		BufferBuilder outline = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINE_STRIP, VertexFormats.POSITION_COLOR);
		outline.vertex(m, 0, 0, 0).color(ColorUtil.withAlpha(light, 0.9f));
		for (float[] p : SHAPE) outline.vertex(m, p[0], p[1], 0).color(ColorUtil.withAlpha(light, 0.9f));
		outline.vertex(m, 0, 0, 0).color(ColorUtil.withAlpha(light, 0.9f));
		BufferRenderer.drawWithGlobalProgram(outline.end());

		// a few feather lines from the root
		BufferBuilder feathers = Tessellator.getInstance().begin(VertexFormat.DrawMode.DEBUG_LINES, VertexFormats.POSITION_COLOR);
		for (int i = 1; i < SHAPE.length; i += 3) {
			feathers.vertex(m, 0, 0, 0).color(ColorUtil.withAlpha(light, 0.35f));
			feathers.vertex(m, SHAPE[i][0] * 0.85f, SHAPE[i][1] * 0.85f, 0).color(ColorUtil.withAlpha(light, 0.05f));
		}
		BufferRenderer.drawWithGlobalProgram(feathers.end());
	}
}
