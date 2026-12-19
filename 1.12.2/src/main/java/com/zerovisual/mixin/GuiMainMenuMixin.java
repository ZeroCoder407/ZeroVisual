package com.zerovisual.mixin;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.utilities.MainMenu;
import com.zerovisual.render.DrawContext;
import com.zerovisual.render.MenuBackground;
import com.zerovisual.util.BuildVerifier;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GuiMainMenu.class)
public abstract class GuiMainMenuMixin extends GuiScreen {
	@Unique
	private static final ResourceLocation ZEROVISUAL_LOGO = new ResourceLocation(ZeroVisualClient.MOD_ID, "textures/gui/title_logo.png");

	@Unique
	private static MainMenu zerovisual$settings() {
		ZeroVisualClient client = ZeroVisualClient.get();
		return client == null ? null : client.modules().get(MainMenu.class);
	}

	@Inject(method = "renderSkybox", at = @At("HEAD"), cancellable = true)
	private void zerovisual$starBackground(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		if (!MenuBackground.isEnabled()) return;
		MenuBackground.render(new DrawContext(), width, height, 1f);
		ci.cancel();
	}

	@Redirect(method = "drawScreen", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiMainMenu;drawGradientRect(IIIIII)V"))
	private void zerovisual$noWash(GuiMainMenu screen, int left, int top, int right, int bottom, int startColor, int endColor) {
		if (!MenuBackground.isEnabled()) ((GuiMainMenuMixin) (Object) screen).drawGradientRect(left, top, right, bottom, startColor, endColor);
	}

	@Redirect(method = "drawScreen", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiMainMenu;drawTexturedModalRect(IIIIII)V"))
	private void zerovisual$noVanillaLogo(GuiMainMenu screen, int x, int y, int u, int v, int w, int h) {
		MainMenu settings = zerovisual$settings();
		if (settings == null || !settings.customLogo.get()) ((Gui) (Object) screen).drawTexturedModalRect(x, y, u, v, w, h);
	}

	@Inject(method = "drawScreen", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/GlStateManager;pushMatrix()V", ordinal = 0))
	private void zerovisual$logo(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		MainMenu settings = zerovisual$settings();
		if (settings == null || !settings.customLogo.get()) return;
		mc.getTextureManager().bindTexture(ZEROVISUAL_LOGO);
		GlStateManager.enableBlend();
		GlStateManager.color(1, 1, 1, 1);
		Gui.drawModalRectWithCustomSizedTexture(width / 2 - 128, 30 - 4, 0, 0, 256, 64, 256, 64);
	}

	@Inject(method = "drawScreen", at = @At("TAIL"))
	private void zerovisual$unofficial(int mouseX, int mouseY, float partialTicks, CallbackInfo ci) {
		BuildVerifier.renderTitleWarning(new DrawContext(), width, height);
	}

	@ModifyArg(method = "drawScreen", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiMainMenu;drawCenteredString(Lnet/minecraft/client/gui/FontRenderer;Ljava/lang/String;III)V"), index = 1)
	private String zerovisual$hideSplash(String splash) {
		return "";
	}

	@Redirect(method = "drawScreen", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiMainMenu;drawModalRectWithCustomSizedTexture(IIFFIIFF)V"))
	private void zerovisual$edition(int x, int y, float u, float v, int w, int h, float tw, float th) {
		MainMenu settings = zerovisual$settings();
		if (settings == null || !settings.customLogo.get()) Gui.drawModalRectWithCustomSizedTexture(x, y, u, v, w, h, tw, th);
	}
}
