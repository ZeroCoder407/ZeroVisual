package com.zerovisual.mixins16;

import com.zerovisual.emote.EmoteManager;
import com.zerovisual.emote.EmotePose;
import com.zerovisual.module.impl.cosmetics.Pet;
import com.zerovisual.util.EmoteRig16;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin {
	private static final EmotePose POSE = new EmotePose();
	@Unique private EmoteRig16 zerovisual$rig;
	@Unique private ModelPart[] zerovisual$parts;
	@Unique private float[][] zerovisual$basePivots;

	@Inject(method = "setAngles", at = @At("HEAD"))
	private void zerovisual$restorePivots(LivingEntity entity, float limbAngle, float limbDistance, float tickDelta,
			float animationProgress, float headYaw, CallbackInfo ci) {
		if (zerovisual$parts == null) {
			BipedEntityModel<?> model = (BipedEntityModel<?>) (Object) this;
			zerovisual$parts = new ModelPart[]{model.body, model.head, model.hat,
				model.rightArm, model.leftArm, model.rightLeg, model.leftLeg};
			zerovisual$basePivots = new float[zerovisual$parts.length][6];
			for (int i = 0; i < zerovisual$parts.length; i++) {
				ModelPart part = zerovisual$parts[i];
				zerovisual$basePivots[i] = new float[]{part.pivotX, part.pivotY, part.pivotZ,
					part.pitch, part.yaw, part.roll};
			}
		}
		for (int i = 0; i < zerovisual$parts.length; i++) {
			ModelPart part = zerovisual$parts[i];
			part.pivotX = zerovisual$basePivots[i][0];
			part.pivotY = zerovisual$basePivots[i][1];
			part.pivotZ = zerovisual$basePivots[i][2];
			part.pitch = zerovisual$basePivots[i][3];
			part.yaw = zerovisual$basePivots[i][4];
			part.roll = zerovisual$basePivots[i][5];
		}
	}

	@Inject(method = "setAngles", at = @At("TAIL"))
	private void zerovisual$emote(LivingEntity entity, float limbAngle, float limbDistance, float tickDelta,
								  float animationProgress, float headYaw, CallbackInfo ci) {
		if (!(entity instanceof AbstractClientPlayerEntity)) {
			if (zerovisual$rig != null) zerovisual$rig.rest();
			return;
		}
		AbstractClientPlayerEntity player = (AbstractClientPlayerEntity) entity;
		float weight = EmoteManager.sample(player.getUuid(), POSE);
		if (zerovisual$rig != null) zerovisual$rig.rest();
		if (weight <= 0) return;
		EmotePose p = POSE;
		BipedEntityModel<?> model = (BipedEntityModel<?>) (Object) this;
		if (zerovisual$rig == null) zerovisual$rig = new EmoteRig16(model);
		zerovisual$rig.apply(p, weight);
		Quaternionf hip = new Quaternionf().rotationZYX(p.hipRz * weight, p.hipRy * weight, p.hipRx * weight);
		Quaternionf waist = new Quaternionf().rotationZYX(p.waistRz * weight, p.waistRy * weight, p.waistRx * weight);
		posePart(model.body, p, weight, hip, waist, true, 0, 0, 0);
		posePart(model.head, p, weight, hip, waist, true, p.headRx, p.headRy, p.headRz);
		posePart(model.hat, p, weight, hip, waist, true, p.headRx, p.headRy, p.headRz);
		posePart(model.rightArm, p, weight, hip, waist, true, p.rArmRx, p.rArmRy, p.rArmRz);
		posePart(model.leftArm, p, weight, hip, waist, true, p.lArmRx, p.lArmRy, p.lArmRz);
		posePart(model.rightLeg, p, weight, hip, waist, false, p.rLegRx, p.rLegRy, p.rLegRz);
		posePart(model.leftLeg, p, weight, hip, waist, false, p.lLegRx, p.lLegRy, p.lLegRz);
	}

	private static void posePart(ModelPart part, EmotePose pose, float weight, Quaternionf hip,
			Quaternionf waist, boolean upperBody, float rx, float ry, float rz) {
		Vector3f pivot = new Vector3f(part.pivotX, part.pivotY, part.pivotZ);
		if (upperBody) waist.transform(pivot.sub(0, 6, 0)).add(0, 6, 0);
		hip.transform(pivot.sub(0, 12, 0)).add(0, 12, 0);
		pivot.add(pose.hipX * weight, pose.hipY * weight, pose.hipZ * weight);
		part.pivotX = pivot.x;
		part.pivotY = pivot.y;
		part.pivotZ = pivot.z;

		Quaternionf rotation = new Quaternionf(hip);
		if (upperBody) rotation.mul(waist);
		rotation.mul(new Quaternionf().rotationZYX(part.roll, part.yaw, part.pitch));
		rotation.mul(new Quaternionf().rotationZYX(rz * weight, ry * weight, rx * weight));
		Vector3f euler = rotation.getEulerAnglesZYX(new Vector3f());
		part.pitch = euler.x;
		part.yaw = euler.y;
		part.roll = euler.z;
	}

	@Inject(method = "setAngles", at = @At("TAIL"))
	private void zerovisual$miniMeIdle(LivingEntity entity, float limbAngle, float limbDistance, float tickDelta,
									   float animationProgress, float headYaw, CallbackInfo ci) {
		if (entity != null && entity == com.zerovisual.killfx.CapturedBody.strikeTarget) {
			float angle = com.zerovisual.killfx.CapturedBody.strikeSpread;
			BipedEntityModel<?> rig = (BipedEntityModel<?>) (Object) this;
			rig.rightArm.pitch = rig.leftArm.pitch = 0;
			rig.rightArm.yaw = rig.leftArm.yaw = 0;
			rig.rightArm.roll = 1.97f * angle;
			rig.leftArm.roll = -1.97f * angle;
			rig.rightLeg.roll = 0.72f * angle;
			rig.leftLeg.roll = -0.72f * angle;
			return;
		}
		if (entity != Pet.posedEntity || Pet.poseBlend <= 0.001f) return;
		BipedEntityModel<?> model = (BipedEntityModel<?>) (Object) this;
		float k = Pet.poseBlend, t = Pet.poseTime;
		if (Pet.posedSitting) {

			model.rightLeg.pitch = -1.45f;
			model.leftLeg.pitch = -1.45f;
			model.rightLeg.yaw = 0.08f;
			model.leftLeg.yaw = -0.08f;
		}
		switch (Pet.poseAnimation) {
			case Pet.IDLE_ARMS -> {
				float swing = MathHelper.sin(t * 5.2f);
				model.rightArm.pitch += (swing * 0.75f - 0.15f) * k;
				model.leftArm.pitch += (swing * 0.75f - 0.15f) * k;
				model.rightArm.roll += (0.12f + Math.abs(swing) * 0.1f) * k;
				model.leftArm.roll -= (0.12f + Math.abs(swing) * 0.1f) * k;
				model.head.roll += MathHelper.sin(t * 5.2f) * 0.07f * k;
				model.head.pitch += Math.abs(MathHelper.cos(t * 5.2f)) * 0.06f * k;
			}
			case Pet.IDLE_TAP -> {
				float beat = Math.max(0, MathHelper.sin(t * 9f));
				model.rightLeg.pitch += -beat * 0.32f * k;
				model.rightLeg.roll += 0.06f * k;
				model.body.roll += MathHelper.sin(t * 4.5f) * 0.035f * k;
				model.head.roll += MathHelper.sin(t * 4.5f) * 0.06f * k;
				model.rightArm.roll += (0.1f + beat * 0.05f) * k;
				model.leftArm.roll -= (0.1f + beat * 0.05f) * k;
			}
			case Pet.IDLE_SIT -> {
				model.rightArm.pitch += 0.25f * k;
				model.leftArm.pitch += 0.25f * k;
				model.rightLeg.yaw += MathHelper.sin(t * 2f) * 0.08f * k;
				model.leftLeg.yaw -= MathHelper.sin(t * 2f) * 0.08f * k;
			}
			default -> {
			}
		}
	}
}
