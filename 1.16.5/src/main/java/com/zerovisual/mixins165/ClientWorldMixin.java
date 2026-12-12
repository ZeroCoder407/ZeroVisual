package com.zerovisual.mixins165;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.visuals.Ambience;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Tints the sky color used by WorldRenderer in Minecraft 1.16.5. */
@Mixin(ClientWorld.class)
public class ClientWorldMixin {
	@ModifyReturnValue(method = "method_23777", at = @At("RETURN"))
	private Vec3d zerovisual$skyColor(Vec3d color) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return color;
		Ambience ambience = client.modules().get(Ambience.class);
		if (!ambience.isEnabled()) return color;
		int rgb = ((int) (color.x * 255) << 16) | ((int) (color.y * 255) << 8) | (int) (color.z * 255);
		return Vec3d.unpackRgb(ambience.tintSky(rgb));
	}
}
