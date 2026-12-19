package com.zerovisual.mixins16;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.utilities.MainMenu;
import com.zerovisual.render.DrawContext;
import com.zerovisual.render.MenuBackground;
import net.minecraft.client.gui.Drawable;
import net.minecraft.client.gui.Element;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TitleScreen.class)
public abstract class TitleScreenMixin extends Screen {
	private static final Identifier LOGO = new Identifier(ZeroVisualClient.MOD_ID, "textures/gui/title_logo.png");

	protected TitleScreenMixin(Text title) {
		super(title);
	}

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void zerovisual$title(MatrixStack matrices, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null || !client.modules().get(MainMenu.class).background.get()) return;
		DrawContext ctx = new DrawContext(matrices);
		MenuBackground.render(ctx, width, height, 1f);
		if (client.modules().get(MainMenu.class).customLogo.get()) {
			ctx.drawTexture(LOGO, width / 2 - 128, 30, 0, 0, 256, 64, 256, 64);
		}
		net.minecraft.client.MinecraftClient mc = net.minecraft.client.MinecraftClient.getInstance();
		String version = "Minecraft " + mc.getGameVersion() + "/" + mc.getVersionType();
		mc.textRenderer.drawWithShadow(matrices, version, 2, height - 10, 0xFFFFFFFF);
		String copyright = "Copyright Mojang AB. Do not distribute!";
		mc.textRenderer.drawWithShadow(matrices, copyright, width - mc.textRenderer.getWidth(copyright) - 2, height - 10, 0xFFFFFFFF);
		for (Element element : children()) {
			if (element instanceof Drawable drawable) drawable.render(matrices, mouseX, mouseY, delta);
		}
		ci.cancel();
	}

	@ModifyArg(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/TitleScreen;drawCenteredText(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/font/TextRenderer;Ljava/lang/String;III)V"), index = 2)
	private String zerovisual$hideSplash(String splash) {
		return "";
	}
}
