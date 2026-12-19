package com.zerovisual.mixin;

import net.minecraft.client.gui.screen.SplashTextRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(SplashTextRenderer.class)
public abstract class TitleSplashMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void zerovisual$hideSplash(CallbackInfo ci) {
		ci.cancel();
	}
}
