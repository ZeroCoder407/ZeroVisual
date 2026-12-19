package com.zerovisual.mixins165;

import com.zerovisual.module.impl.minigames.LootCompare;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.visuals.ItemZoom;
import com.zerovisual.module.impl.visuals.SmoothSwap;
import com.zerovisual.render.DrawContext;
import net.minecraft.client.gui.screen.ingame.HandledScreen;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(HandledScreen.class)
public abstract class HandledScreenMixin {
	@Shadow protected Slot focusedSlot;
	@Shadow protected int x;
	@Shadow protected int y;
	@Shadow protected ScreenHandler handler;
	private int zerovisual$mouseX;
	private int zerovisual$mouseY;

	@Inject(method = "render", at = @At("HEAD"))
	private void zerovisual$prepare(MatrixStack matrices, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		zerovisual$mouseX = mouseX;
		zerovisual$mouseY = mouseY;
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		SmoothSwap swap = client.modules().get(SmoothSwap.class);
		if (swap.isEnabled()) swap.update(handler);
	}

	@Inject(method = "render", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screen/ingame/HandledScreen;drawForeground(Lnet/minecraft/client/util/math/MatrixStack;II)V", shift = At.Shift.AFTER))
	private void zerovisual$renderSwap(MatrixStack matrices, int mouseX, int mouseY, float delta, CallbackInfo ci) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		SmoothSwap swap = client.modules().get(SmoothSwap.class);
		if (swap.isEnabled()) swap.render(new DrawContext(matrices));
	}

	@Inject(method = "drawSlot", at = @At("HEAD"), cancellable = true)
	private void zerovisual$slotBegin(MatrixStack matrices, Slot slot, CallbackInfo ci) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client != null) {
			SmoothSwap swap = client.modules().get(SmoothSwap.class);
			if (swap.isEnabled() && swap.hides(slot)) {
				ci.cancel();
				return;
			}
			if (client.modules().get(LootCompare.class).highlight(slot)) {
				net.minecraft.client.gui.DrawableHelper.fill(matrices, slot.x, slot.y, slot.x + 16, slot.y + 16, 0x8534DC78);
			}
		}
	}

	@org.spongepowered.asm.mixin.injection.Redirect(method = "drawSlot", at = @At(value = "INVOKE",
		target = "Lnet/minecraft/client/render/item/ItemRenderer;renderInGuiWithOverrides(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;II)V"))
	private void zerovisual$zoomItem(net.minecraft.client.render.item.ItemRenderer renderer,
			net.minecraft.entity.LivingEntity entity, net.minecraft.item.ItemStack stack, int itemX, int itemY,
			MatrixStack matrices, Slot slot) {
		ZeroVisualClient client = ZeroVisualClient.get();
		ItemZoom zoom = client == null ? null : client.modules().get(ItemZoom.class);
		boolean hovered = zerovisual$mouseX >= x + slot.x && zerovisual$mouseX < x + slot.x + 16
			&& zerovisual$mouseY >= y + slot.y && zerovisual$mouseY < y + slot.y + 16;
		float scale = zoom != null && zoom.isEnabled() ? zoom.scaleFor(slot, hovered && slot.hasStack()) : 1f;
		if (scale <= 1.001f) {
			renderer.renderInGuiWithOverrides(entity, stack, itemX, itemY);
			return;
		}

		com.mojang.blaze3d.systems.RenderSystem.pushMatrix();
		try {
			com.mojang.blaze3d.systems.RenderSystem.translatef(itemX + 8, itemY + 8, 0);
			com.mojang.blaze3d.systems.RenderSystem.scalef(scale, scale, 1);
			com.mojang.blaze3d.systems.RenderSystem.translatef(-itemX - 8, -itemY - 8, 0);
			renderer.renderInGuiWithOverrides(entity, stack, itemX, itemY);
		} finally {
			com.mojang.blaze3d.systems.RenderSystem.popMatrix();
		}
	}
}
