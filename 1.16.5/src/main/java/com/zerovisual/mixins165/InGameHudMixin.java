package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.hud.Potions;
import com.zerovisual.module.impl.hud.Saturation;
import com.zerovisual.module.impl.visuals.Crosshair;
import com.zerovisual.render.DrawContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.hit.HitResult;
import net.minecraft.world.GameMode;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InGameHud.class)
public abstract class InGameHudMixin {
	@Shadow @Final private MinecraftClient client;
	@Shadow private int scaledWidth;
	@Shadow private int scaledHeight;
	@Shadow protected abstract boolean shouldRenderSpectatorCrosshair(HitResult hitResult);

	@Inject(method = "renderStatusEffectOverlay", at = @At("HEAD"), cancellable = true)
	private void zerovisual$potions(MatrixStack matrices, CallbackInfo ci) {
		ZeroVisualClient zv = ZeroVisualClient.get();
		if (zv != null) {
			Potions potions = zv.modules().get(Potions.class);
			if (potions.isEnabled() && potions.hideVanilla.get()) ci.cancel();
		}
	}

	@Inject(method = "renderStatusBars", at = @At("TAIL"))
	private void zerovisual$saturation(MatrixStack matrices, CallbackInfo ci) {
		ZeroVisualClient zv = ZeroVisualClient.get();
		if (zv == null || client.player == null) return;
		Saturation saturation = zv.modules().get(Saturation.class);
		if (saturation.isEnabled()) saturation.draw(new DrawContext(matrices), client.player,
			scaledHeight - 39, scaledWidth / 2 + 91);
	}

	@Inject(method = "renderCrosshair", at = @At("HEAD"), cancellable = true)
	private void zerovisual$crosshair(MatrixStack matrices, CallbackInfo ci) {
		ZeroVisualClient zv = ZeroVisualClient.get();
		if (zv == null || client.options.debugEnabled) return;
		Crosshair crosshair = zv.modules().get(Crosshair.class);
		if (!crosshair.isEnabled()) return;
		ci.cancel();
		if (!client.options.getPerspective().isFirstPerson()) return;
		if (client.interactionManager.getCurrentGameMode() == GameMode.SPECTATOR
				&& !shouldRenderSpectatorCrosshair(client.crosshairTarget)) return;
		crosshair.draw(new DrawContext(matrices));
	}
}
