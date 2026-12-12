package com.zerovisual.module.impl.cosmetics;

import com.zerovisual.emote.EmoteAnchor;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.Render2D;
import com.zerovisual.render.WorldContext;
import com.zerovisual.render.WorldRender;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.ColorSetting;
import com.zerovisual.setting.NumberSetting;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** A glowing halo floating above the head (third person). */
public class Halo extends Module {
	public final NumberSetting radius = add(new NumberSetting("Radius", 0.3, 0.15, 0.6, 0.01));
	public final BooleanSetting others = add(new BooleanSetting("Other players", true));
	public final BooleanSetting themeColor = add(new BooleanSetting("Theme color", true));
	public final ColorSetting color = add(new ColorSetting("Color", 0xFF8B5CF6));

	public Halo() {
		super("Halo", "Glowing halo above your head", Category.COSMETICS);
	}

	public int colorForSelf() {
		return themeColor.get() ? Theme.accent() : color.get() | 0xFF000000;
	}

	public void render(WorldContext context) {
		if (mc.world == null || mc.player == null) return;
		float tickDelta = context.tickCounter().getTickDelta(true);
		Vec3d cam = context.camera().getPos();
		float bob = (float) Math.sin(System.currentTimeMillis() / 400.0) * 0.03f;

		for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
			boolean self = player == mc.player;
			if (self && !isEnabled()) continue;
			if (self && !context.camera().isThirdPerson()) continue;
			int base;
			if (self) {
				base = colorForSelf();
			} else {
				if (!others.get() || !com.zerovisual.module.impl.cosmetics.Social.showsOthers()) continue;
				com.zerovisual.emote.Looks.Look look = com.zerovisual.emote.Looks.of(player.getUuid());
				if (look == null || !look.halo()) continue;
				base = look.haloColor() >>> 24 == 0 ? Theme.accent() : look.haloColor();
			}
			if (player.isInvisible()) continue;
			Vec3d pos = lerped(player, tickDelta);
			float bodyYaw = MathHelper.lerpAngleDegrees(tickDelta, player.prevBodyYaw, player.bodyYaw);
			Matrix4f m = new Matrix4f()
				.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z))
				.mul(EmoteAnchor.head(player.getUuid(), bodyYaw, bodyYaw, player.getHeight(), 0.2f + bob))
				.rotateX((float) Math.toRadians(90));
			int light = ColorUtil.brighten(base, 1.35f);
			int glow = ColorUtil.fade(base, 0.35f);
			float r = radius.getFloat();
			Render2D.shape(m, -r - 0.08f, -r - 0.08f, (r + 0.08f) * 2, (r + 0.08f) * 2, r + 0.08f, 0.16f, 0.07f, glow, glow, glow, glow);
			com.mojang.blaze3d.systems.RenderSystem.depthMask(true);
			WorldRender.solidQuads(q -> com.zerovisual.fx.HaloRing.emit(q, m, r, 0.032f, light, base));
			com.mojang.blaze3d.systems.RenderSystem.depthMask(false);
		}
	}

	private static Vec3d lerped(AbstractClientPlayerEntity p, float delta) {
		return new Vec3d(
			p.prevX + (p.getX() - p.prevX) * delta,
			p.prevY + (p.getY() - p.prevY) * delta,
			p.prevZ + (p.getZ() - p.prevZ) * delta);
	}
}
