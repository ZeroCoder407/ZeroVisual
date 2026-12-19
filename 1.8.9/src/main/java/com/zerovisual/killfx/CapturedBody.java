package com.zerovisual.killfx;

import com.zerovisual.render.WorldRender;
import com.zerovisual.util.Vec3d;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.EntityLivingBase;
import org.joml.Matrix4f;

public final class CapturedBody {
	private static Object strikeTarget;
	private static float strikeSpread;

	public static boolean applyStrike(net.minecraft.client.model.ModelBiped rig, net.minecraft.entity.Entity entity) {
		if (entity != null && entity == strikeTarget) {
			float angle = strikeSpread;
			rig.bipedRightArm.rotateAngleX = rig.bipedLeftArm.rotateAngleX = 0;
			rig.bipedRightArm.rotateAngleY = rig.bipedLeftArm.rotateAngleY = 0;
			rig.bipedRightArm.rotateAngleZ = 1.97f * angle;
			rig.bipedLeftArm.rotateAngleZ = -1.97f * angle;
			rig.bipedRightLeg.rotateAngleZ = 0.72f * angle;
			rig.bipedLeftLeg.rotateAngleZ = -0.72f * angle;
			return true;
		}
		return false;
	}

	public void poseStrike(float spread) {
		strikeTarget = spread > 0 ? entity : null;
		strikeSpread = spread;
	}

	private final EntityLivingBase entity;
	final int entityId;
	final Vec3d pos;
	final float height;

	public CapturedBody(EntityLivingBase entity) {
		this.entity = entity;
		entityId = entity.getEntityId();
		pos = Vec3d.pos(entity);
		height = entity.height;
	}

	void submit(Matrix4f transform) {
		int death = entity.deathTime, hurt = entity.hurtTime;
		float swing = entity.limbSwingAmount, previous = entity.prevLimbSwingAmount;
		WorldRender.push(transform);
		try {
			entity.deathTime = entity.hurtTime = 0;
			entity.limbSwingAmount = entity.prevLimbSwingAmount = 0;
			WorldRender.end();
			RenderHelper.enableStandardItemLighting();
			Minecraft.getMinecraft().getRenderManager().renderEntityWithPosYaw(entity, 0, 0, 0, entity.rotationYaw, 1f);
		} finally {
			entity.deathTime = death;
			entity.hurtTime = hurt;
			entity.limbSwingAmount = swing;
			entity.prevLimbSwingAmount = previous;
			RenderHelper.disableStandardItemLighting();
			GlStateManager.popMatrix();
			WorldRender.begin();
		}
	}

	public void petals(Matrix4f transform, double cut) {
		int plane = org.lwjgl.opengl.GL11.GL_CLIP_PLANE0;
		java.nio.DoubleBuffer equation = org.lwjgl.BufferUtils.createDoubleBuffer(4);
		equation.put(0).put(-1).put(0).put(cut).flip();
		org.lwjgl.opengl.GL11.glPushAttrib(org.lwjgl.opengl.GL11.GL_TRANSFORM_BIT);
		try {
			org.lwjgl.opengl.GL11.glClipPlane(plane, equation);
			org.lwjgl.opengl.GL11.glEnable(plane);
			submit(transform);
		} finally {
			org.lwjgl.opengl.GL11.glPopAttrib();
			Minecraft.getMinecraft().entityRenderer.disableLightmap();
		}
	}
}
