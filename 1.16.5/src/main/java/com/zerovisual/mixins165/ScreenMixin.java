package com.zerovisual.mixins165;

import com.zerovisual.render.DrawContext;
import com.zerovisual.render.MenuBackground;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.util.math.MatrixStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Star background for menu screens outside a world. */
@Mixin(Screen.class)
public class ScreenMixin {
	@Shadow public int width;
	@Shadow public int height;

	@Inject(method = "renderBackground(Lnet/minecraft/client/util/math/MatrixStack;I)V", at = @At("HEAD"), cancellable = true)
	private void zerovisual$background(MatrixStack matrices, int vOffset, CallbackInfo ci) {
		if (MinecraftClient.getInstance().world != null || !MenuBackground.isEnabled()) return;
		MenuBackground.render(new DrawContext(matrices), width, height, 1f);
		ci.cancel();
	}
}
