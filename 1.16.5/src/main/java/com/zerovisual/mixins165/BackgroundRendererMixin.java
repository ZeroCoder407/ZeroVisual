package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.visuals.Ambience;
import com.zerovisual.module.impl.visuals.CustomSky;
import net.minecraft.client.render.BackgroundRenderer;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies the selected sky or ambience fog to both the clear color and the fog state. */
@Mixin(BackgroundRenderer.class)
public class BackgroundRendererMixin {
	@Shadow private static float red;
	@Shadow private static float green;
	@Shadow private static float blue;

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/RenderSystem;clearColor(FFFF)V"))
	private static void zerovisual$fog(Camera camera, float tickDelta, ClientWorld world, int viewDistance, float skyDarkness, CallbackInfo ci) {
		if (world.getRegistryKey() != World.OVERWORLD) return;
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		Ambience ambience = client.modules().get(Ambience.class);
		float[] color;
		if (ambience.isEnabled()) color = ambience.tintFog(red, green, blue);
		else {
			CustomSky sky = client.modules().get(CustomSky.class);
			if (!sky.isActive()) return;
			color = sky.fogColor();
		}
		red = color[0];
		green = color[1];
		blue = color[2];
	}
}
