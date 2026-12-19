package com.zerovisual.mixin;

import com.zerovisual.module.impl.cosmetics.Pet;
import com.zerovisual.util.EmoteRig;
import com.zerovisual.util.EmoteRigHolder;
import com.zerovisual.util.EmoteState;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.entity.model.BipedEntityModel;
import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(BipedEntityModel.class)
public class BipedEntityModelMixin implements EmoteRigHolder {
	@Unique
	private EmoteRig zerovisual$rig;

	@Shadow
	@Final
	public ModelPart head;
	@Shadow
	@Final
	public ModelPart body;
	@Shadow
	@Final
	public ModelPart rightArm;
	@Shadow
	@Final
	public ModelPart leftArm;
	@Shadow
	@Final
	public ModelPart rightLeg;
	@Shadow
	@Final
	public ModelPart leftLeg;

	@Override
	public EmoteRig zerovisual$rig() {
		return zerovisual$rig;
	}

	@Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V", at = @At("TAIL"))
	private void zerovisual$emote(BipedEntityRenderState state, CallbackInfo ci) {
		if (!(state instanceof EmoteState emote)) return;
		float weight = emote.zerovisual$weight();
		if (weight > 0 && zerovisual$rig == null) zerovisual$rig = new EmoteRig((BipedEntityModel<?>) (Object) this);
		if (zerovisual$rig == null) return;
		zerovisual$rig.rest();
		if (weight > 0) zerovisual$rig.apply(emote.zerovisual$pose(), weight);
	}

	@Inject(method = "copyTransforms", at = @At("TAIL"))
	private void zerovisual$emoteArmor(BipedEntityModel<?> target, CallbackInfo ci) {
		if (zerovisual$rig == null) return;
		EmoteRigHolder holder = (EmoteRigHolder) target;
		if (holder.zerovisual$rig() == null) ((BipedEntityModelMixin) (Object) target).zerovisual$rig = new EmoteRig(target);
		holder.zerovisual$rig().copyFrom(zerovisual$rig);
	}

	@Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/BipedEntityRenderState;)V", at = @At("TAIL"))
	private void zerovisual$miniMeIdle(BipedEntityRenderState state, CallbackInfo ci) {
		if (state != null && state == com.zerovisual.killfx.CapturedBody.strikeTarget) {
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
		if (state != Pet.posedState || Pet.poseBlend <= 0.001f) return;
		float k = Pet.poseBlend, t = Pet.poseTime;
		switch (Pet.poseAnimation) {
			case Pet.IDLE_ARMS -> {

				float swing = MathHelper.sin(t * 5.2f);
				rightArm.pitch += (swing * 0.75f - 0.15f) * k;
				leftArm.pitch += (swing * 0.75f - 0.15f) * k;
				rightArm.roll += (0.12f + Math.abs(swing) * 0.1f) * k;
				leftArm.roll -= (0.12f + Math.abs(swing) * 0.1f) * k;
				head.roll += MathHelper.sin(t * 5.2f) * 0.07f * k;
				head.pitch += Math.abs(MathHelper.cos(t * 5.2f)) * 0.06f * k;
			}
			case Pet.IDLE_TAP -> {

				float beat = Math.max(0, MathHelper.sin(t * 9f));
				rightLeg.pitch += -beat * 0.32f * k;
				rightLeg.roll += 0.06f * k;
				body.roll += MathHelper.sin(t * 4.5f) * 0.035f * k;
				head.roll += MathHelper.sin(t * 4.5f) * 0.06f * k;

				rightArm.roll += (0.1f + beat * 0.05f) * k;
				leftArm.roll -= (0.1f + beat * 0.05f) * k;
			}
			case Pet.IDLE_SIT -> {

				rightArm.pitch += 0.25f * k;
				leftArm.pitch += 0.25f * k;
				rightLeg.yaw += MathHelper.sin(t * 2f) * 0.08f * k;
				leftLeg.yaw -= MathHelper.sin(t * 2f) * 0.08f * k;
			}
			default -> {
			}
		}
	}
}
