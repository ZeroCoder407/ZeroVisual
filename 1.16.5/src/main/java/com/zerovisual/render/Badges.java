package com.zerovisual.render;

import com.zerovisual.emote.Looks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.Quaternion;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/** The small ZeroVisual plate above the name tag of every player in the room who runs the mod. */
public final class Badges {
	private static final float SCALE = 0.0165f;

	private Badges() {
	}

	public static void render(WorldContext context) {
		if (!com.zerovisual.module.impl.cosmetics.Social.showsBadges()) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null || mc.player == null) return;
		float delta = context.tickCounter().getTickDelta(true);
		Vec3d cam = context.camera().getPos();
		Quaternionf rotation = context.camera().getRotation();
		Quaternion rotationMc = context.camera().getRotationMc();
		String text = "ZeroVisual";
		float width = mc.textRenderer.getWidth(text);
		float pad = 4;

		for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
			if (player == mc.player || player.isInvisible() || !Looks.known(player.getUuid())) continue;
			Vec3d pos = lerped(player, delta).add(0, player.getHeight() + 0.82, 0);
			float x = (float) (pos.x - cam.x), y = (float) (pos.y - cam.y), z = (float) (pos.z - cam.z);
			Matrix4f jm = new Matrix4f().translate(x, y, z).rotate(rotation).scale(SCALE, -SCALE, SCALE);
			MatrixStack stack = new MatrixStack();
			stack.translate(x, y, z);
			stack.multiply(rotationMc);
			stack.scale(SCALE, -SCALE, SCALE);
			int dark = 0xA80C0C12;
			Render2D.shape(jm, -width / 2 - pad, -4, width + pad * 2, 10, 3, 0, 0, dark, dark, dark, dark);
			int accent = 0xFF8B5CF6;
			Render2D.shape(jm, -width / 2 - pad, 4.6f, width + pad * 2, 1, 0.5f, 0, 0, accent, accent, accent, accent);
			mc.textRenderer.draw(stack, text, -width / 2, -3.5f, 0xFFEDEDF5);
		}
	}

	private static Vec3d lerped(AbstractClientPlayerEntity p, float delta) {
		return new Vec3d(
			p.prevX + (p.getX() - p.prevX) * delta,
			p.prevY + (p.getY() - p.prevY) * delta,
			p.prevZ + (p.getZ() - p.prevZ) * delta);
	}
}
