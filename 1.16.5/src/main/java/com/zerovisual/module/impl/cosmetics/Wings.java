package com.zerovisual.module.impl.cosmetics;

import com.mojang.blaze3d.systems.RenderSystem;
import com.zerovisual.emote.EmoteAnchor;
import com.zerovisual.emote.Looks;
import com.zerovisual.fx.Shapes;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.WorldContext;
import com.zerovisual.render.WorldRender;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.ModeSetting;
import com.zerovisual.setting.NumberSetting;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** Translucent gradient wings on your back that slowly flap (third person and other players). */
public class Wings extends Module {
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

	public int styleIndex() {
		return style.is("Dragon") ? 1 : 0;
	}

	private static String styleOf(int index) {
		return index == 1 ? "Dragon" : "Angel";
	}

	public void render(WorldContext context) {
		if (mc.world == null || mc.player == null) return;
		float tickDelta = context.tickCounter().getTickDelta(true);
		Vec3d cam = context.camera().getPos();
		float time = (System.currentTimeMillis() % 100_000L) / 1000f;

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.disableCull();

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
			if (player.isInvisible() || player.isFallFlying()) continue;

			Vec3d pos = lerped(player, tickDelta);
			float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw);
			double speedX = player.getVelocity().x, speedZ = player.getVelocity().z;
			double speed = Math.sqrt(speedX * speedX + speedZ * speedZ);
			boolean dragon = "Dragon".equals(styleName);
			float beat = dragon ? 0.6f : 1f;
			float flap = (float) Math.sin(time * flapSpeed.getFloat() * beat * (2.2 + speed * 8)) * (dragon ? 26f : 18f) + 22f;
			float back = player.isSneaking() ? 0.35f : 0.18f;
			float height = player.getHeight() * (player.isSneaking() ? 0.7f : 0.74f);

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

	private void drawWing(Matrix4f base, int side, float flapDegrees, boolean dragonStyle, int accent, int light) {
		float s = size.getFloat();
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

		int root = ColorUtil.withAlpha(accent, 0.85f);
		int edge = ColorUtil.withAlpha(light, 0.9f);
		WorldRender.quads(q -> {
			for (int i = 0; i + 1 < SHAPE.length; i++) {
				float[] p0 = SHAPE[i], p1 = SHAPE[i + 1];
				q.triangle(m, 0, 0, 0, p0[0], p0[1], 0, p1[0], p1[1], 0, root, membrane(p0, accent, light), membrane(p1, accent, light));
			}
			float px = 0, py = 0;
			for (float[] p : SHAPE) {
				q.line(m, px, py, p[0], p[1], 0.012f, edge, edge);
				px = p[0];
				py = p[1];
			}
			q.line(m, px, py, 0, 0, 0.012f, edge, edge);
			for (int i = 1; i < SHAPE.length; i += 3) {
				q.line(m, 0, 0, SHAPE[i][0] * 0.85f, SHAPE[i][1] * 0.85f, 0.008f,
					ColorUtil.withAlpha(light, 0.35f), ColorUtil.withAlpha(light, 0.05f));
			}
		});
	}

	private static int membrane(float[] p, int accent, int light) {
		float reach = (float) Math.sqrt(p[0] * p[0] + p[1] * p[1]);
		return ColorUtil.withAlpha(ColorUtil.lerp(accent, light, reach), 0.25f + 0.2f * (1 - reach));
	}

	private static Vec3d lerped(AbstractClientPlayerEntity p, float delta) {
		return new Vec3d(
			p.prevX + (p.getX() - p.prevX) * delta,
			p.prevY + (p.getY() - p.prevY) * delta,
			p.prevZ + (p.getZ() - p.prevZ) * delta);
	}
}
