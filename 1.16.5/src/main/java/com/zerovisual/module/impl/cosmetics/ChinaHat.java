package com.zerovisual.module.impl.cosmetics;

import com.zerovisual.emote.EmoteAnchor;
import com.zerovisual.emote.Looks;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.WorldContext;
import com.zerovisual.render.WorldRender;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.NumberSetting;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** A translucent gradient cone above the head (visible in third person and on other players). */
public class ChinaHat extends Module {
	private static final int SEGMENTS = 48;

	public final NumberSetting radius = add(new NumberSetting("Radius", 0.6, 0.3, 1, 0.05));
	public final NumberSetting height = add(new NumberSetting("Height", 0.3, 0.1, 0.6, 0.05));
	public final BooleanSetting others = add(new BooleanSetting("Other players", true));

	public ChinaHat() {
		super("ChinaHat", "Cone hat above your head (third-person view)", Category.COSMETICS);
	}

	public void render(WorldContext context) {
		if (mc.world == null || mc.player == null) return;
		float tickDelta = context.tickCounter().getTickDelta(true);
		Vec3d cam = context.camera().getPos();

		for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
			boolean self = player == mc.player;
			if (self && !isEnabled()) continue;
			if (self && !context.camera().isThirdPerson()) continue;
			int accent, light;
			if (self) {
				accent = Theme.accent();
				light = Theme.accentLight();
			} else {
				if (!others.get() || !Social.showsOthers()) continue;
				Looks.Look look = Looks.of(player.getUuid());
				if (look == null || !look.hat()) continue;
				accent = look.accent() >>> 24 == 0 ? Theme.accent() : look.accent();
				light = ColorUtil.brighten(accent, 1.35f);
			}
			if (player.isInvisible()) continue;
			float yaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevHeadYaw, player.headYaw);
			float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw);
			Vec3d pos = lerped(player, tickDelta);
			Matrix4f m = new Matrix4f()
				.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z))
				.mul(EmoteAnchor.head(player.getUuid(), bodyYaw, yaw, player.getHeight(), 0.03f));

			float r = radius.getFloat();
			float h = height.getFloat();
			int accent0 = accent, light0 = light;
			WorldRender.quads(q -> {
				int apex = ColorUtil.withAlpha(light0, 0.75f);
				for (int i = 0; i < SEGMENTS; i++) {
					double a0 = Math.PI * 2 * i / SEGMENTS, a1 = Math.PI * 2 * (i + 1) / SEGMENTS;
					float x0 = (float) (Math.cos(a0) * r), z0 = (float) (Math.sin(a0) * r);
					float x1 = (float) (Math.cos(a1) * r), z1 = (float) (Math.sin(a1) * r);
					float mix0 = (float) (0.5 + 0.5 * Math.sin(a0));
					float mix1 = (float) (0.5 + 0.5 * Math.sin(a1));
					int c0 = ColorUtil.withAlpha(ColorUtil.lerp(accent0, light0, mix0), 0.35f);
					int c1 = ColorUtil.withAlpha(ColorUtil.lerp(accent0, light0, mix1), 0.35f);
					q.triangle(m, 0, h, 0, x0, 0, z0, x1, 0, z1, apex, c0, c1);
				}
				// a thin rim so the foot of the cone reads as a circle
				float inner = r, outer = r + 0.02f;
				for (int i = 0; i < SEGMENTS; i++) {
					double a0 = Math.PI * 2 * i / SEGMENTS, a1 = Math.PI * 2 * (i + 1) / SEGMENTS;
					float mix0 = (float) (0.5 + 0.5 * Math.sin(a0));
					float mix1 = (float) (0.5 + 0.5 * Math.sin(a1));
					int c0 = ColorUtil.withAlpha(ColorUtil.lerp(accent0, light0, mix0), 0.9f);
					int c1 = ColorUtil.withAlpha(ColorUtil.lerp(accent0, light0, mix1), 0.9f);
					float x0 = (float) Math.cos(a0), z0 = (float) Math.sin(a0);
					float x1 = (float) Math.cos(a1), z1 = (float) Math.sin(a1);
					q.triangle(m, x0 * inner, 0, z0 * inner, x0 * outer, 0, z0 * outer, x1 * outer, 0, z1 * outer, c0, c0, c1);
					q.triangle(m, x0 * inner, 0, z0 * inner, x1 * outer, 0, z1 * outer, x1 * inner, 0, z1 * inner, c0, c1, c1);
				}
			});
		}
	}

	private static Vec3d lerped(AbstractClientPlayerEntity p, float delta) {
		return new Vec3d(
			p.prevX + (p.getX() - p.prevX) * delta,
			p.prevY + (p.getY() - p.prevY) * delta,
			p.prevZ + (p.getZ() - p.prevZ) * delta);
	}
}
