package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.visuals.CustomSky;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** CustomSky replaces the overworld sky; its clouds do not belong in space. */
@Mixin(WorldRenderer.class)
public class WorldRendererMixin {
	@Unique
	private static CustomSky zerovisual$sky() {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return null;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null || mc.world.getRegistryKey() != World.OVERWORLD) return null;
		CustomSky sky = client.modules().get(CustomSky.class);
		return sky.isActive() ? sky : null;
	}

	@Inject(method = "renderSky", at = @At("HEAD"), cancellable = true)
	private void zerovisual$sky(MatrixStack matrices, float tickDelta, CallbackInfo ci) {
		CustomSky sky = zerovisual$sky();
		if (sky == null) return;
		sky.render(matrices);
		ci.cancel();
	}

	@Inject(method = "renderClouds(Lnet/minecraft/client/util/math/MatrixStack;FDDD)V", at = @At("HEAD"), cancellable = true)
	private void zerovisual$clouds(MatrixStack matrices, float tickDelta, double cameraX, double cameraY, double cameraZ, CallbackInfo ci) {
		CustomSky sky = zerovisual$sky();
		if (sky != null && sky.hidesClouds()) ci.cancel();
	}
}
