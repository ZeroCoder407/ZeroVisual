package com.zerovisual.module.impl.minigames;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.Slot;
import net.minecraft.util.registry.Registry;

public final class LootCompare extends Module {
	public LootCompare() {
		super("LootCompare", "SkyWars: highlight chest armor with better base protection than yours", Category.MINIGAMES);
	}

	public boolean highlight(Slot cell) {
		if (!isEnabled() || mc.player == null || !(mc.player.currentScreenHandler instanceof net.minecraft.screen.GenericContainerScreenHandler)) return false;
		net.minecraft.screen.GenericContainerScreenHandler chest = (net.minecraft.screen.GenericContainerScreenHandler) mc.player.currentScreenHandler;
		if (cell.id < 0 || cell.id >= chest.getRows() * 9 || chest.getSlot(cell.id) != cell) return false;
		String item = itemPath(cell.getStack());
		int slot = item.endsWith("_boots") ? 0 : item.endsWith("_leggings") ? 1 :
			item.endsWith("_chestplate") ? 2 : item.endsWith("_helmet") ? 3 : -1;
		if (slot < 0) return false;
		String worn = itemPath(mc.player.playerScreenHandler.getSlot(8-slot).getStack());
		int equipped = worn.isEmpty() ? 0 : protection(worn, slot);
		return equipped >= 0 && protection(item, slot) > equipped;
	}

	private static int protection(String item, int slot) {
		if (item.startsWith("leather_")) return slot == 2 ? 30 : slot == 1 ? 20 : 10;
		if (item.startsWith("golden_")) return slot == 2 ? 50 : slot == 1 ? 30 : slot == 3 ? 20 : 10;
		if (item.startsWith("chainmail_")) return slot == 2 ? 50 : slot == 1 ? 40 : slot == 3 ? 20 : 10;
		if (item.equals("turtle_helmet")) return 20;
		if (item.startsWith("iron_")) return slot == 2 ? 60 : slot == 1 ? 50 : 20;
		if (item.startsWith("diamond_") || item.startsWith("netherite_")) {
			int defense = slot == 2 ? 80 : slot == 1 ? 60 : 30;
			return defense + (item.startsWith("netherite_") ? 3 : 2);
		}
		return -1;
	}

	static String itemPath(ItemStack stack) {
		return stack.isEmpty() ? "" : Registry.ITEM.getId(stack.getItem()).getPath();
	}
}
