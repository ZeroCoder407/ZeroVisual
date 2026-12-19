package com.zerovisual.mixin;

import com.zerovisual.module.impl.visuals.GlintColor;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin(LayerArmorBase.class)
public class LayerArmorBaseMixin {
	@Redirect(method = "renderEnchantedGlint", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;color(FFFF)V", ordinal = 1))
	private static void zerovisual$glint(float r, float g, float b, float a) {
		GlintColor glint = GlintColor.active();
		if (glint == null) {
			GlStateManager.color(r, g, b, a);
			return;
		}
		float[] c = glint.armorTint(r / 0.5f);
		GlStateManager.color(c[0], c[1], c[2], a);
	}
}
