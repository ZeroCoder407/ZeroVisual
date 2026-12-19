package com.zerovisual.module.impl.minigames;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

public final class LootCompare extends Module {
	public LootCompare() {
		super("LootCompare", "SkyWars: highlight chest armor with better base protection than yours", Category.MINIGAMES);
	}

	public boolean highlight(Slot cell) {
		if (!isEnabled() || mc.thePlayer == null || !(mc.thePlayer.openContainer instanceof net.minecraft.inventory.ContainerChest)) return false;
		net.minecraft.inventory.ContainerChest chest = (net.minecraft.inventory.ContainerChest) mc.thePlayer.openContainer;
		if (cell.slotNumber < 0 || cell.slotNumber >= chest.getLowerChestInventory().getSizeInventory() || chest.getSlot(cell.slotNumber) != cell) return false;
		String item = itemPath(cell.getStack());
		int slot = item.endsWith("_boots") ? 0 : item.endsWith("_leggings") ? 1 :
			item.endsWith("_chestplate") ? 2 : item.endsWith("_helmet") ? 3 : -1;
		if (slot < 0) return false;
		String worn = itemPath(mc.thePlayer.inventory.armorInventory[slot]);
		int equipped = worn.isEmpty() ? 0 : protection(worn, slot);
		return equipped >= 0 && protection(item, slot) > equipped;
	}

	private static int protection(String item, int slot) {
		if (item.startsWith("leather_")) return slot == 2 ? 30 : slot == 1 ? 20 : 10;
		if (item.startsWith("golden_")) return slot == 2 ? 50 : slot == 1 ? 30 : slot == 3 ? 20 : 10;
		if (item.startsWith("chainmail_")) return slot == 2 ? 50 : slot == 1 ? 40 : slot == 3 ? 20 : 10;
		if (item.startsWith("iron_")) return slot == 2 ? 60 : slot == 1 ? 50 : 20;
		if (item.startsWith("diamond_") || item.startsWith("netherite_")) {
			int defense = slot == 2 ? 80 : slot == 1 ? 60 : 30;
			return defense + (item.startsWith("netherite_") ? 3 : 2);
		}
		return -1;
	}

	static String itemPath(ItemStack stack) {
		if (stack == null || stack.stackSize <= 0) return "";
		ResourceLocation id = Item.itemRegistry.getNameForObject(stack.getItem());
		return id == null ? "" : id.getResourcePath();
	}
}
