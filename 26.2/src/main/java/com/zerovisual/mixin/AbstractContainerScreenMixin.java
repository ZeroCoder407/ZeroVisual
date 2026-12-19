package com.zerovisual.mixin;

import com.zerovisual.module.impl.minigames.LootCompare;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.visuals.ItemZoom;
import com.zerovisual.module.impl.visuals.SmoothSwap;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
public abstract class AbstractContainerScreenMixin<T extends AbstractContainerMenu> {
	@Shadow
	protected @Nullable Slot hoveredSlot;
	@Shadow
	@Final
	protected T menu;

	@Inject(method = "extractContents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractSlots(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V"))
	private void zerovisual$swapUpdate(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		SmoothSwap swap = ZeroVisualClient.get().modules().get(SmoothSwap.class);
		if (swap.isEnabled()) swap.update(menu);
	}

	@Inject(method = "extractContents", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/inventory/AbstractContainerScreen;extractSlots(Lnet/minecraft/client/gui/GuiGraphicsExtractor;II)V", shift = At.Shift.AFTER))
	private void zerovisual$swapRender(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float a, CallbackInfo ci) {
		SmoothSwap swap = ZeroVisualClient.get().modules().get(SmoothSwap.class);
		if (swap.isEnabled()) swap.render(graphics);
	}

	@Inject(method = "extractSlot", at = @At("HEAD"), cancellable = true)
	private void zerovisual$slotBegin(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		var modules = ZeroVisualClient.get().modules();
		SmoothSwap swap = modules.get(SmoothSwap.class);
		if (swap.isEnabled() && swap.hides(slot)) {
			ci.cancel();
			return;
		}
		if (modules.get(LootCompare.class).highlight(slot)) {
			graphics.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, 0x8534DC78);
		}
		graphics.pose().pushMatrix();
		ItemZoom zoom = modules.get(ItemZoom.class);
		if (!zoom.isEnabled()) return;
		float s = zoom.scaleFor(slot, slot == hoveredSlot && slot.hasItem());
		if (s <= 1.001f) return;

		graphics.pose().translate(slot.x + 8, slot.y + 8);
		graphics.pose().scale(s, s);
		graphics.pose().translate(-(slot.x + 8), -(slot.y + 8));
	}

	@Inject(method = "extractSlot", at = @At("RETURN"))
	private void zerovisual$slotEnd(GuiGraphicsExtractor graphics, Slot slot, int mouseX, int mouseY, CallbackInfo ci) {
		graphics.pose().popMatrix();
	}
}
