package com.zerovisual.mixin;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.visuals.Animations;
import com.zerovisual.module.impl.visuals.LowFire;
import com.zerovisual.module.impl.visuals.ViewModel;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemRenderer.class)
public class ItemRendererMixin {
	@Inject(method = "renderFireInFirstPerson", at = @At("HEAD"))
	private void zerovisual$lowFireStart(CallbackInfo ci) {
		GlStateManager.pushMatrix();
		LowFire lowFire = ZeroVisualClient.get().modules().get(LowFire.class);
		if (lowFire.isEnabled()) GlStateManager.translate(0, -lowFire.offset.getFloat(), 0);
	}

	@Inject(method = "renderFireInFirstPerson", at = @At("RETURN"))
	private void zerovisual$lowFireEnd(CallbackInfo ci) {
		GlStateManager.popMatrix();
	}

	@Inject(method = "transformSideFirstPerson", at = @At("HEAD"))
 	private void zerovisual$placeItem(net.minecraft.util.EnumHandSide side, float equipProgress, CallbackInfo ci) {
 		ViewModel viewModel = ZeroVisualClient.get().modules().get(ViewModel.class);
 		if (!viewModel.isEnabled()) return;
 		float sign = side == net.minecraft.util.EnumHandSide.RIGHT ? 1 : -1;
 		GlStateManager.translate(sign * viewModel.x.getFloat(), viewModel.y.getFloat(), viewModel.z.getFloat());
 		float scale = viewModel.scale.getFloat();
 		GlStateManager.scale(scale, scale, scale);
 	}

 	@Inject(method = "transformFirstPerson", at = @At("HEAD"), cancellable = true)
 	private void zerovisual$swing(net.minecraft.util.EnumHandSide side, float swingProgress, CallbackInfo ci) {
 		Animations animations = ZeroVisualClient.get().modules().get(Animations.class);
 		if (!animations.isEnabled() || animations.mode.is("Vanilla")) return;
 		animations.applySwing(swingProgress, 0, side == net.minecraft.util.EnumHandSide.RIGHT ? 1 : -1);
 		ci.cancel();
 	}
}
 