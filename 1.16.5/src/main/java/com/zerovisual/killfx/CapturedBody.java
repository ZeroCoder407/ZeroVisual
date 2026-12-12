package com.zerovisual.killfx;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;

/**
 * A captured dying entity: the real entity is hidden by KillEffect while the effect keeps drawing
 * the body itself through its own renderer.
 */
public final class CapturedBody {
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
}
