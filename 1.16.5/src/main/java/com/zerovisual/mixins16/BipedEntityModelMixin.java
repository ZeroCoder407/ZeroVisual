package com.zerovisual.mixins16;

import com.zerovisual.emote.EmoteManager;
import com.zerovisual.emote.EmotePose;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Turns the vanilla player model into the emote pose while the player dances. */
@Mixin(BipedEntityModel.class)
public abstract class BipedEntityModelMixin {
	private static final EmotePose POSE = new EmotePose();

	@Inject(method = "setAngles", at = @At("TAIL"))
	private void zerovisual$emote(LivingEntity entity, float limbAngle, float limbDistance, float tickDelta,
								  float animationProgress, float headYaw, CallbackInfo ci) {
		if (!(entity instanceof AbstractClientPlayerEntity)) return;
		AbstractClientPlayerEntity player = (AbstractClientPlayerEntity) entity;
		float weight = EmoteManager.sample(player.getUuid(), POSE);
		if (weight <= 0) return;
		EmotePose p = POSE;
		BipedEntityModel<?> model = (BipedEntityModel<?>) (Object) this;
		model.body.yaw += p.waistRy * weight;
		model.body.pitch += p.waistRx * weight;
		model.body.roll += p.waistRz * weight;
		model.head.yaw += p.headRy * weight;
		model.head.pitch += p.headRx * weight;
		model.head.roll += p.headRz * weight;
		model.rightArm.yaw += p.rArmRy * weight;
		model.rightArm.pitch += p.rArmRx * weight;
		model.rightArm.roll += p.rArmRz * weight;
		model.leftArm.yaw += p.lArmRy * weight;
		model.leftArm.pitch += p.lArmRx * weight;
		model.leftArm.roll += p.lArmRz * weight;
		model.rightLeg.yaw += p.rLegRy * weight;
		model.rightLeg.pitch += p.rLegRx * weight;
		model.rightLeg.roll += p.rLegRz * weight;
		model.leftLeg.yaw += p.lLegRy * weight;
		model.leftLeg.pitch += p.lLegRx * weight;
		model.leftLeg.roll += p.lLegRz * weight;
	}
}
