package com.zerovisual.mixin;

import com.zerovisual.emote.EmoteManager;
import com.zerovisual.emote.EmotePose;
import com.zerovisual.util.EmoteRig;
import com.zerovisual.util.EmoteRigHolder;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelBiped.class)
public class ModelBipedMixin implements EmoteRigHolder {
	@Unique
	private EmoteRig zerovisual$rig;
	@Unique
	private final EmotePose zerovisual$pose = new EmotePose();

	@Override
	public EmoteRig zerovisual$rig() {
		return zerovisual$rig;
	}

	@Inject(method = "setRotationAngles", at = @At("TAIL"))
	private void zerovisual$emote(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
								  float scaleFactor, Entity entity, CallbackInfo ci) {
		if (!(entity instanceof EntityPlayer)) return;
		float weight = EmoteManager.sample(entity.getUniqueID(), zerovisual$pose);
		if (weight > 0 && zerovisual$rig == null) zerovisual$rig = new EmoteRig((ModelBiped) (Object) this);
		if (zerovisual$rig == null) return;
		zerovisual$rig.rest();
		if (weight > 0) zerovisual$rig.apply(zerovisual$pose, weight);
	}

	@Inject(method = "setRotationAngles", at = @At("HEAD"))
	private void zerovisual$miniMeSit(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
									  float scaleFactor, Entity entity, CallbackInfo ci) {
		ModelBiped model = (ModelBiped) (Object) this;

		model.bipedHead.rotateAngleZ = 0;
		model.bipedBody.rotateAngleZ = 0;
		model.bipedRightLeg.rotateAngleZ = 0;
		model.bipedLeftLeg.rotateAngleZ = 0;
		if (entity != null && entity == com.zerovisual.module.impl.cosmetics.Pet.posedState) model.isRiding = com.zerovisual.module.impl.cosmetics.Pet.posedSitting;
		else if (entity != null) model.isRiding = entity.isRiding();
	}

	@Inject(method = "setRotationAngles", at = @At("TAIL"))
	private void zerovisual$miniMeIdle(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch,
									   float scaleFactor, Entity entity, CallbackInfo ci) {
		if (entity != null && entity == com.zerovisual.killfx.CapturedBody.strikeTarget) {
			float angle = com.zerovisual.killfx.CapturedBody.strikeSpread;
			ModelBiped rig = (ModelBiped) (Object) this;
			rig.bipedRightArm.rotateAngleX = rig.bipedLeftArm.rotateAngleX = 0;
			rig.bipedRightArm.rotateAngleY = rig.bipedLeftArm.rotateAngleY = 0;
			rig.bipedRightArm.rotateAngleZ = 1.97f * angle;
			rig.bipedLeftArm.rotateAngleZ = -1.97f * angle;
			rig.bipedRightLeg.rotateAngleZ = 0.72f * angle;
			rig.bipedLeftLeg.rotateAngleZ = -0.72f * angle;
			return;
		}
		if (entity == null || entity != com.zerovisual.module.impl.cosmetics.Pet.posedState || com.zerovisual.module.impl.cosmetics.Pet.poseBlend <= 0.001f) return;
		ModelBiped model = (ModelBiped) (Object) this;
		float k = com.zerovisual.module.impl.cosmetics.Pet.poseBlend, t = com.zerovisual.module.impl.cosmetics.Pet.poseTime;
		switch (com.zerovisual.module.impl.cosmetics.Pet.poseAnimation) {
			case com.zerovisual.module.impl.cosmetics.Pet.IDLE_ARMS: {

				float swing = net.minecraft.util.math.MathHelper.sin(t * 5.2f);
				model.bipedRightArm.rotateAngleX += (swing * 0.75f - 0.15f) * k;
				model.bipedLeftArm.rotateAngleX += (swing * 0.75f - 0.15f) * k;
				model.bipedRightArm.rotateAngleZ += (0.12f + Math.abs(swing) * 0.1f) * k;
				model.bipedLeftArm.rotateAngleZ -= (0.12f + Math.abs(swing) * 0.1f) * k;
				model.bipedHead.rotateAngleZ += net.minecraft.util.math.MathHelper.sin(t * 5.2f) * 0.07f * k;
				model.bipedHead.rotateAngleX += Math.abs(net.minecraft.util.math.MathHelper.cos(t * 5.2f)) * 0.06f * k;
				break;
			}
			case com.zerovisual.module.impl.cosmetics.Pet.IDLE_TAP: {

				float beat = Math.max(0, net.minecraft.util.math.MathHelper.sin(t * 9f));
				model.bipedRightLeg.rotateAngleX += -beat * 0.32f * k;
				model.bipedRightLeg.rotateAngleZ += 0.06f * k;
				model.bipedBody.rotateAngleZ += net.minecraft.util.math.MathHelper.sin(t * 4.5f) * 0.035f * k;
				model.bipedHead.rotateAngleZ += net.minecraft.util.math.MathHelper.sin(t * 4.5f) * 0.06f * k;

				model.bipedRightArm.rotateAngleZ += (0.1f + beat * 0.05f) * k;
				model.bipedLeftArm.rotateAngleZ -= (0.1f + beat * 0.05f) * k;
				break;
			}
			case com.zerovisual.module.impl.cosmetics.Pet.IDLE_SIT: {

				model.bipedRightArm.rotateAngleX += 0.25f * k;
				model.bipedLeftArm.rotateAngleX += 0.25f * k;
				model.bipedRightLeg.rotateAngleY += net.minecraft.util.math.MathHelper.sin(t * 2f) * 0.08f * k;
				model.bipedLeftLeg.rotateAngleY -= net.minecraft.util.math.MathHelper.sin(t * 2f) * 0.08f * k;
				break;
			}
			default:
				break;
		}
		ModelBiped.copyModelAngles(model.bipedHead, model.bipedHeadwear);
	}

	@Inject(method = "render", at = @At("HEAD"))
	private void zerovisual$hipsStart(Entity entity, float f, float g, float h, float i, float j, float scale, CallbackInfo ci) {
		if ((Object) this instanceof ModelPlayer) return;
		if (zerovisual$rig != null) zerovisual$rig.applyHips(scale);
		else GlStateManager.pushMatrix();
	}

	@Inject(method = "render", at = @At("RETURN"))
	private void zerovisual$hipsEnd(Entity entity, float f, float g, float h, float i, float j, float scale, CallbackInfo ci) {
		if ((Object) this instanceof ModelPlayer) return;
		GlStateManager.popMatrix();
	}

	@Inject(method = "postRenderArm", at = @At("TAIL"))
	private void zerovisual$toForearm(float scale, net.minecraft.util.EnumHandSide side, CallbackInfo ci) {
		if (zerovisual$rig != null) zerovisual$rig.toHand(side == net.minecraft.util.EnumHandSide.RIGHT, scale);
	}
}
