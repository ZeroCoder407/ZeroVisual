package com.zerovisual.mixin;

import com.zerovisual.killfx.CapturedBody;
import net.minecraft.client.model.ModelSkeleton;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ModelSkeleton.class)
public class ModelSkeletonMixin {

	@Inject(method = "setRotationAngles", at = @At("TAIL"))
	private void zerovisual$strike(float swing, float amount, float age, float yaw, float pitch,
			float scale, Entity entity, CallbackInfo ci) {
		CapturedBody.applyStrike((ModelSkeleton) (Object) this, entity);
	}
}
