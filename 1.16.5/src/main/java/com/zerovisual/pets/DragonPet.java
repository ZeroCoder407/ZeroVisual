package com.zerovisual.pets;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.boss.dragon.EnderDragonEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Quaternion;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.Vec3f;
import org.joml.Quaternionf;

/**
 * The mini dragon pet: the vanilla ender dragon model, scaled down and flown like a companion.
 * Wings, neck, jaw and tail animate from the dragon's own wing position; the body sways and banks
 * along a soft S-curve, bobbing as it floats.
 */
public final class DragonPet {
	private EnderDragonEntity dummy;
	@SuppressWarnings("rawtypes")
	private EntityRenderer renderer;
	private boolean ready, failed;
	private float wing;
	private float sway;

	@SuppressWarnings({"unchecked", "rawtypes"})
	private void ensure() {
		if (ready || failed) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null) return;
		try {
			dummy = EntityType.ENDER_DRAGON.create(mc.world);
			if (dummy == null) {
				failed = true;
				return;
			}
			dummy.setPosition(0, 0, 0);
			renderer = mc.getEntityRenderDispatcher().getRenderer(dummy);
			ready = true;
		} catch (Throwable t) {
			failed = true;
			com.zerovisual.ZeroVisualClient.LOGGER.warn("Mini dragon pet failed to set up", t);
		}
	}

	public void render(Vec3d p, Vec3d cam, float yawNow, float running, float phase, float size, MatrixStack view) {
		ensure();
		MinecraftClient mc = MinecraftClient.getInstance();
		if (!ready || mc.world == null) return;
		long now = System.currentTimeMillis();
		float time = (now % 100_000L) / 1000f;

		// wing flap: faster while it chases you
		float flapSpeed = 0.55f + running * 1.3f;
		wing = (wing + flapSpeed * 0.016f) % 1f;
		dummy.prevWingPosition = dummy.wingPosition;
		dummy.wingPosition = wing;
		// calm floating pose, no death animation
		dummy.ticksSinceDeath = 0;
		dummy.hurtTime = 0;
		dummy.deathTime = 0;
		dummy.limbAngle = phase;
		dummy.limbDistance = running;
		dummy.prevBodyYaw = dummy.bodyYaw = yawNow;
		dummy.prevYaw = dummy.yaw = yawNow;
		dummy.prevHeadYaw = dummy.headYaw = yawNow;
		dummy.prevPitch = dummy.pitch = 0;
		dummy.setPosition(p.x, p.y, p.z);

		float s = size * 0.085f;
		float bob = MathHelper.sin(time * 2.1f) * 0.05f;
		float hover = 0.7f + bob + running * 0.2f;

		shadow(p, cam, 0.32f * size * (1 - bob));

		// gentle S-curve bank from the floating motion
		sway = MathHelper.sin(time * 0.62f) * 8f + MathHelper.sin(time * 0.31f + 1.7f) * 4f;

		MatrixStack matrices = view;
		matrices.push();
		matrices.translate(p.x - cam.x, p.y - cam.y + hover, p.z - cam.z);
		matrices.multiply(new Quaternion(Vec3f.POSITIVE_Y, -yawNow + 180f, true));
		matrices.multiply(new Quaternion(Vec3f.POSITIVE_Z, -MathHelper.clamp(sway, -18f, 18f) * 0.3f, true));
		matrices.scale(s, s, s);
		VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();
		renderer.render(dummy, yawNow, 1f, matrices, consumers, 0xF000F0);
		consumers.draw();
		matrices.pop();
	}

	private void shadow(Vec3d p, Vec3d cam, float r) {
		org.joml.Matrix4f m = new org.joml.Matrix4f()
			.translate((float) (p.x - cam.x), (float) (p.y - cam.y) + 0.015f, (float) (p.z - cam.z))
			.rotateX((float) Math.toRadians(90));
		int c = 0x4A000000;
		com.zerovisual.render.Render2D.shape(m, -r, -r * 0.55f, r * 2, r * 1.1f, r, 0, r * 0.5f, c, c, c, c);
	}
}
