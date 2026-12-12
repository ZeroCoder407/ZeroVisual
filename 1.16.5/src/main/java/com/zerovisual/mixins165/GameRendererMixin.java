package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.visuals.NoHurtCam;
import net.minecraft.client.render.GameRenderer;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public class GameRendererMixin {
	@Inject(method = "getFov", at = @At("RETURN"), cancellable = true)
	private void zerovisual$zoomFov(net.minecraft.client.render.Camera camera, float tickDelta, boolean changingFov,
			org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable<Double> ci) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client != null && changingFov) {
			ci.setReturnValue(client.modules().get(com.zerovisual.module.impl.visuals16.Zoom.class).applyFov(ci.getReturnValue()));
		}
	}

	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "getBasicProjectionMatrix", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/Matrix4f;viewboxMatrix(DFFF)Lnet/minecraft/util/math/Matrix4f;"), index = 1)
	private float zerovisual$aspectRatio(float aspect) {
		com.zerovisual.module.impl.visuals.AspectRatio module = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.AspectRatio.class);
		return module.isEnabled() ? module.ratio.getFloat() : aspect;
	}

	@Inject(method = "showFloatingItem", at = @At("HEAD"), cancellable = true)
	private void zerovisual$totemPop(net.minecraft.item.ItemStack stack, CallbackInfo ci) {
		if (stack.getItem() == net.minecraft.item.Items.TOTEM_OF_UNDYING
				&& ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.cosmetics.TotemPop.class).replacesFloatingItem()) ci.cancel();
	}

	@Inject(method = "bobViewWhenHurt", at = @At("HEAD"), cancellable = true)
	private void zerovisual$noHurtCam(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
		if (ZeroVisualClient.get().modules().get(NoHurtCam.class).isEnabled()) ci.cancel();
	}
}
