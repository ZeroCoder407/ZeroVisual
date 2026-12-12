package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.util.CpsCounter;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.Mouse;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Mouse.class)
public class MouseMixin {
	@org.spongepowered.asm.mixin.injection.ModifyArg(method = "updateMouse", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/SmoothUtil;smooth(DD)D"), index = 1)
	private double zerovisual$cinematic(double time) {
		ZeroVisualClient client = ZeroVisualClient.get();
		return client == null ? time : client.modules().get(com.zerovisual.module.impl.visuals.CinematicCamera.class).smoothingTime(time);
	}

	@Inject(method = "onMouseScroll", at = @At("HEAD"), cancellable = true)
	private void zerovisual$zoomScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client != null && window == MinecraftClient.getInstance().getWindow().getHandle()
			&& client.modules().get(com.zerovisual.module.impl.visuals16.Zoom.class).scroll(vertical)) ci.cancel();
	}

	@Inject(method = "onMouseButton", at = @At("HEAD"))
	private void zerovisual$countClicks(long window, int button, int action, int mods, CallbackInfo ci) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (action == GLFW.GLFW_PRESS && window == mc.getWindow().getHandle() && mc.currentScreen == null) {
			CpsCounter.click(button);
		}
	}
}
