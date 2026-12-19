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
	private void zerovisual$lowFireStart(float partialTicks, CallbackInfo ci) {
		GlStateManager.pushMatrix();
		LowFire lowFire = ZeroVisualClient.get().modules().get(LowFire.class);
		if (lowFire.isEnabled()) GlStateManager.translate(0, -lowFire.offset.getFloat(), 0);
	}

	@Inject(method = "renderFireInFirstPerson", at = @At("RETURN"))
	private void zerovisual$lowFireEnd(float partialTicks, CallbackInfo ci) {
		GlStateManager.popMatrix();
	}

	@Inject(method = "transformFirstPersonItem", at = @At("HEAD"), cancellable = true)
	private void zerovisual$placeItem(float equipProgress, float swingProgress, CallbackInfo ci) {
		ViewModel viewModel = ZeroVisualClient.get().modules().get(ViewModel.class);
		if (viewModel.isEnabled()) {
			GlStateManager.translate(viewModel.x.getFloat(), viewModel.y.getFloat(), viewModel.z.getFloat());
			float s = viewModel.scale.getFloat();
			GlStateManager.scale(s, s, s);
		}
		Animations animations = ZeroVisualClient.get().modules().get(Animations.class);
		if (!animations.isEnabled() || animations.mode.is("Vanilla")) return;
		animations.applySwing(swingProgress, equipProgress, 1);

		GlStateManager.rotate(45, 0, 1, 0);
		GlStateManager.scale(0.4f, 0.4f, 0.4f);
		ci.cancel();
	}

	@Inject(method = "doItemUsedTransformations", at = @At("HEAD"), cancellable = true)
	private void zerovisual$noBob(float swingProgress, CallbackInfo ci) {
		Animations animations = ZeroVisualClient.get().modules().get(Animations.class);
		if (animations.isEnabled() && !animations.mode.is("Vanilla")) ci.cancel();
	}
}
