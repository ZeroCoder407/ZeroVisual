package com.zerovisual.mixins165;

import com.mojang.blaze3d.systems.RenderSystem;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.visuals.ShieldColor;
import com.zerovisual.module.impl.visuals.HitColor;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import org.lwjgl.opengl.GL13;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Re-uploads the overlay texture when the shield tint changes: rows 0 and 1 are never read by vanilla, ShieldColor
 * uses them for the ready and broken tint (OverlayTexture.packUv in the module picks the row).
 */
@Mixin(OverlayTexture.class)
public class OverlayTextureMixin {
	@Shadow
	@Final
	private NativeImageBackedTexture texture;

	@Unique
	private int zerovisual$ready = Integer.MIN_VALUE;
	@Unique
	private int zerovisual$broken = Integer.MIN_VALUE;
	@Unique
	private int zerovisual$hurt = Integer.MIN_VALUE;

	@Inject(method = "setupOverlayColor", at = @At("HEAD"))
	private void zerovisual$shieldTint(CallbackInfo ci) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		ShieldColor shield = client.modules().get(ShieldColor.class);
		int ready = shield.rowColor(false), broken = shield.rowColor(true);
		int hurt = client.modules().get(HitColor.class).getOverlayColor();
		if (ready == zerovisual$ready && broken == zerovisual$broken && hurt == zerovisual$hurt) return;
		zerovisual$ready = ready;
		zerovisual$broken = broken;
		zerovisual$hurt = hurt;

		NativeImage image = texture.getImage();
		if (image == null) return;
		int readyAbgr = argbToAbgr(ready);
		int brokenAbgr = argbToAbgr(broken);
		int hurtAbgr = argbToAbgr(hurt);
		for (int u = 0; u < 16; u++) {
			image.setPixelColor(u, ShieldColor.READY_ROW, readyAbgr);
			image.setPixelColor(u, ShieldColor.BROKEN_ROW, brokenAbgr);
			for (int v = 2; v < 8; v++) image.setPixelColor(u, v, hurtAbgr);
		}
		RenderSystem.activeTexture(GL13.GL_TEXTURE1);
		texture.bindTexture();
		image.upload(0, 0, 0, 0, 0, image.getWidth(), image.getHeight(), false, false);
		RenderSystem.activeTexture(GL13.GL_TEXTURE0);
	}

	@Unique
	private static int argbToAbgr(int color) {
		return (color & 0xFF00FF00) | ((color & 0x00FF0000) >>> 16) | ((color & 0x000000FF) << 16);
	}
}
