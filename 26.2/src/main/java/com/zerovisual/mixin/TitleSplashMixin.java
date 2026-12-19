package com.zerovisual.mixin;

import net.minecraft.client.gui.components.SplashRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SplashRenderer.class)
public abstract class TitleSplashMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void zerovisual$hideSplash(CallbackInfo ci) {
		ci.cancel();
	}
}
