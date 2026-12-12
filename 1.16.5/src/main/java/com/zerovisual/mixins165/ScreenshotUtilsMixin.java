package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.utilities.ScreenshotPlus;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.util.ScreenshotUtils;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.File;
import java.util.function.Consumer;

@Mixin(ScreenshotUtils.class)
public class ScreenshotUtilsMixin {
	private static long zerovisual$lastCall;

	@Inject(method = "saveScreenshot(Ljava/io/File;Ljava/lang/String;IILnet/minecraft/client/gl/Framebuffer;Ljava/util/function/Consumer;)V", at = @At("HEAD"))
	private static void zerovisual$named(File gameDirectory, String fileName, int width, int height, Framebuffer framebuffer,
										Consumer<Text> messageReceiver, CallbackInfo ci) {
		// named screenshots come from our own dev tooling, not from F2
		if (fileName == null) trigger(gameDirectory);
	}

	@Inject(method = "saveScreenshot(Ljava/io/File;IILnet/minecraft/client/gl/Framebuffer;Ljava/util/function/Consumer;)V", at = @At("HEAD"))
	private static void zerovisual$plain(File gameDirectory, int width, int height, Framebuffer framebuffer,
										 Consumer<Text> messageReceiver, CallbackInfo ci) {
		trigger(gameDirectory);
	}

	private static void trigger(File gameDirectory) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		long now = System.currentTimeMillis();
		if (now - zerovisual$lastCall < 500) return;
		zerovisual$lastCall = now;
		ScreenshotPlus screenshotPlus = client.modules().get(ScreenshotPlus.class);
		if (screenshotPlus.isEnabled()) screenshotPlus.onScreenshot(gameDirectory);
	}
}
