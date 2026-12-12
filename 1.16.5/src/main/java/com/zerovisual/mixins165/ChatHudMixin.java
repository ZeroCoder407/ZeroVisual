package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.hud.ChatHeads;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.gui.hud.ChatHud;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.OrderedText;
import net.minecraft.text.StringVisitable;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/** ChatHeads: a player head in front of the message plus the sender lookup while the message is wrapped. */
@Mixin(ChatHud.class)
public class ChatHudMixin {
	@Shadow
	@Final
	private List<ChatHudLine<OrderedText>> visibleMessages;

	@Unique
	private int zerovisual$visibleBefore;

	@Inject(method = "addMessage(Lnet/minecraft/text/Text;IIZ)V", at = @At("HEAD"))
	private void zerovisual$beforeAdd(Text message, int width, int id, boolean flag, CallbackInfo ci) {
		this.zerovisual$visibleBefore = this.visibleMessages.size();
	}

	@Redirect(method = "addMessage(Lnet/minecraft/text/Text;IIZ)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/ChatMessages;breakRenderedChatMessageLines(Lnet/minecraft/text/StringVisitable;ILnet/minecraft/client/font/TextRenderer;)Ljava/util/List;"))
	private List<OrderedText> zerovisual$wrap(StringVisitable message, int width, TextRenderer renderer) {
		ChatHeads heads = zerovisual$heads();
		if (heads != null && message instanceof Text) heads.beginMessage((Text) message);
		return net.minecraft.client.util.ChatMessages.breakRenderedChatMessageLines(message, heads != null ? heads.wrapWidth(width) : width, renderer);
	}

	@Inject(method = "addMessage(Lnet/minecraft/text/Text;IIZ)V", at = @At("RETURN"))
	private void zerovisual$afterAdd(Text message, int width, int id, boolean flag, CallbackInfo ci) {
		ChatHeads heads = zerovisual$heads();
		if (heads == null) return;
		heads.endMessage(this.visibleMessages, this.visibleMessages.size() - this.zerovisual$visibleBefore);
	}

	@Redirect(method = "render",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/font/TextRenderer;drawWithShadow(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/text/OrderedText;FFI)I"))
	private int zerovisual$drawLine(TextRenderer renderer, MatrixStack matrices, OrderedText text, float x, float y, int color) {
		ChatHeads heads = zerovisual$heads();
		Identifier skin = heads == null ? null : heads.head(text);
		if (skin == null) return renderer.drawWithShadow(matrices, text, x, y, color);
		zerovisual$drawHead(matrices, skin, (int) y, (color >>> 24) & 0xFF);
		return renderer.drawWithShadow(matrices, text, x + ChatHeads.OFFSET, y, color);
	}

	@Unique
	private static void zerovisual$drawHead(MatrixStack matrices, Identifier skin, int y, int alpha) {
		MinecraftClient mc = MinecraftClient.getInstance();
		com.mojang.blaze3d.systems.RenderSystem.enableTexture();
		com.mojang.blaze3d.systems.RenderSystem.enableBlend();
		com.mojang.blaze3d.systems.RenderSystem.defaultBlendFunc();
		com.mojang.blaze3d.systems.RenderSystem.color4f(1f, 1f, 1f, Math.max(alpha, 4) / 255f);
		mc.getTextureManager().bindTexture(skin);
		DrawableHelper.drawTexture(matrices, 0, y, 8, 8, 8, 8, 64, 64);
		com.mojang.blaze3d.systems.RenderSystem.color4f(1f, 1f, 1f, 1f);
	}

	@Unique
	private static ChatHeads zerovisual$heads() {
		ZeroVisualClient client = ZeroVisualClient.get();
		return client == null ? null : client.modules().get(ChatHeads.class);
	}
}
