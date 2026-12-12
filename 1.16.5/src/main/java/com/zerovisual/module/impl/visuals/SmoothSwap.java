package com.zerovisual.module.impl.visuals;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.NumberSetting;
import com.zerovisual.render.DrawContext;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.ScreenHandler;
import net.minecraft.screen.slot.Slot;

import java.util.ArrayList;
import java.util.List;

/**
 * Items glide from slot to slot in inventories (shift click, number keys, double click) instead of jumping.
 * Each frame the slots are compared with the previous frame; a stack that left one slot and showed up in another
 * flies between them, and the target slot is hidden until it lands (HandledScreenMixin).
 */
public class SmoothSwap extends Module {
	public final NumberSetting duration = add(new NumberSetting("Duration ms", 160, 60, 400, 10));

	private record Change(int slot, ItemStack stack) {
	}
	private record Pending(Change change, long at) {
	}

	private record Flight(ItemStack stack, Slot from, Slot to, long start) {
	}

	private ScreenHandler handler;
	private ItemStack[] last;
	private final List<Flight> flights = new ArrayList<>();
	private final List<Pending> pendingLost = new ArrayList<>();
	private final List<Pending> pendingGained = new ArrayList<>();

	public SmoothSwap() {
		super("SmoothSwap", "Items glide between inventory slots", Category.VISUALS);
	}

	@Override
	protected void onDisable() {
		flights.clear();
		pendingLost.clear();
		pendingGained.clear();
		last = null;
		handler = null;
	}

	/** Before the slots are drawn: finds the stacks that moved since the last frame. */
	public void update(ScreenHandler handler) {
		List<Slot> slots = handler.slots;
		if (handler != this.handler || last == null || last.length != slots.size()) {
			this.handler = handler;
			flights.clear();
			pendingLost.clear();
			pendingGained.clear();
			snapshot(slots);
			return;
		}
		List<Change> lost = new ArrayList<>(), gained = new ArrayList<>();
		for (int i = 0; i < slots.size(); i++) {
			ItemStack before = last[i], now = slots.get(i).getStack();
			if (ItemStack.areEqual(before, now)) continue;
			boolean same = (ItemStack.areItemsEqual(before, now) && ItemStack.areTagsEqual(before, now));
			if (!before.isEmpty() && (!same || now.getCount() < before.getCount())) {
				lost.add(new Change(i, withCount(before, same ? before.getCount() - now.getCount() : before.getCount())));
			}
			if (!now.isEmpty() && (!same || now.getCount() > before.getCount())) {
				gained.add(new Change(i, withCount(now, same ? now.getCount() - before.getCount() : now.getCount())));
			}
		}
		// Slot packets may arrive in different frames: retain each half of a move briefly.
		long now = System.currentTimeMillis();
		pendingLost.removeIf(p -> now - p.at() > 300);
		pendingGained.removeIf(p -> now - p.at() > 300);
		if (lost.size() + gained.size() > 24) {
			pendingLost.clear();
			pendingGained.clear();
		} else {
			for (Change change : lost) pendingLost.add(new Pending(change, now));
			for (Change change : gained) pendingGained.add(new Pending(change, now));
			for (int gi = pendingGained.size() - 1; gi >= 0; gi--) {
				Change g = pendingGained.get(gi).change();
				for (int li = pendingLost.size() - 1; li >= 0; li--) {
					Change l = pendingLost.get(li).change();
					if (l.slot() == g.slot() || !ItemStack.areItemsEqual(l.stack(), g.stack())
						|| !ItemStack.areTagsEqual(l.stack(), g.stack())) continue;
					flights.add(new Flight(g.stack(), slots.get(l.slot()), slots.get(g.slot()), now));
					if (System.getProperty("zerovisual.devSwapItemsMs") != null)
						com.zerovisual.ZeroVisualClient.LOGGER.info("Dev SmoothSwap flight {} -> {}", l.slot(), g.slot());
					pendingLost.remove(li);
					pendingGained.remove(gi);
					break;
				}
			}
		}
		snapshot(slots);
	}

	private void snapshot(List<Slot> slots) {
		last = new ItemStack[slots.size()];
		for (int i = 0; i < slots.size(); i++) last[i] = slots.get(i).getStack().copy();
	}

	/** The target slot of a flight stays empty until the item lands. */
	public boolean hides(Slot slot) {
		for (Flight f : flights) if (f.to() == slot) return true;
		return false;
	}

	/** After the slots: the flying items, in the slot coordinates of the screen. */
	public void render(DrawContext ctx) {
		long now = System.currentTimeMillis();
		float length = duration.getFloat();
		flights.removeIf(f -> now - f.start() >= length);
		for (Flight f : flights) {
			float t = (now - f.start()) / length;
			float e = 1f - (1f - t) * (1f - t) * (1f - t);
			float x = f.from().x + (f.to().x - f.from().x) * e, y = f.from().y + (f.to().y - f.from().y) * e;
			ctx.getMatrices().push();
			ctx.getMatrices().translate(x, y, 250);
			ctx.drawItem(f.stack(), 0, 0);
			ctx.drawStackOverlay(f.stack(), 0, 0);
			ctx.getMatrices().pop();
		}
	}

	private static ItemStack withCount(ItemStack stack, int count) {
		ItemStack copy = stack.copy();
		copy.setCount(count);
		return copy;
	}
}
