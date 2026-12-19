package com.zerovisual.killfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

public final class CapturedBody {
	public static Object strikeTarget;
	public static float strikeSpread;

	public void poseStrike(float spread) {
		strikeTarget = spread > 0 ? entity : null;
		strikeSpread = spread;
	}

	@SuppressWarnings("rawtypes")
	public final EntityRenderer renderer;
	public final LivingEntity entity;
	public final int entityId;
	public final Vec3d pos;
	public final float height;
	public final int light;

	@SuppressWarnings("rawtypes")
	private CapturedBody(EntityRenderer renderer, LivingEntity entity, Vec3d pos, int light) {
		this.renderer = renderer;
		this.entity = entity;
		this.entityId = entity.getEntityId();
		this.pos = pos;
		this.height = entity.getHeight();
		this.light = light;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public static CapturedBody of(LivingEntity entity) {
		MinecraftClient mc = MinecraftClient.getInstance();
		EntityRenderer renderer = mc.getEntityRenderDispatcher().getRenderer(entity);
		int light = mc.getEntityRenderDispatcher().getLight(entity, 1f);
		return new CapturedBody(renderer, entity, entity.getPos(), light);
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	public void submit(MatrixStack matrices, VertexConsumerProvider.Immediate consumers) {
		Vec3d offset = renderer.getPositionOffset(entity, 1f);
		matrices.translate(offset.x, offset.y, offset.z);
		renderer.render(entity, entity.yaw, 1f, matrices, consumers, light);
		consumers.draw();
	}

	@SuppressWarnings("unchecked")
	public void petals(MatrixStack matrices, VertexConsumerProvider.Immediate buffers, float cut) {
		org.joml.Matrix4f inverse = com.zerovisual.render.Render2D.toMatrix(matrices.peek().getModel()).invert();
		VertexConsumerProvider clipped = layer -> new PetalClip(buffers.getBuffer(layer),
			inverse.m01(), inverse.m11(), inverse.m21(), cut - inverse.m31());
		int death = entity.deathTime, hurt = entity.hurtTime;
		try {
			entity.deathTime = entity.hurtTime = 0;
			renderer.render(entity, entity.yaw, 1f, matrices, clipped, light);
			buffers.draw();
		} finally {
			entity.deathTime = death;
			entity.hurtTime = hurt;
		}
	}
}
