package com.zerovisual.module.impl.visuals;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.ColorSetting;
import com.zerovisual.setting.NumberSetting;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ShieldItem;
import net.minecraft.world.World;

import java.util.HashMap;
import java.util.Map;

public class ShieldColor extends Module {

	public static final int READY_ROW = 0, BROKEN_ROW = 1;

	private static final int DISABLE_TICKS = 100;

	public final BooleanSetting ownShield = add(new BooleanSetting("Own shield", true));
	public final BooleanSetting otherShields = add(new BooleanSetting("Other players", true));
	public final ColorSetting readyColor = add(new ColorSetting("Ready color", 0xFF22C55E));
	public final ColorSetting brokenColor = add(new ColorSetting("Broken color", 0xFFEF4444));
	public final NumberSetting opacity = add(new NumberSetting("Opacity", 0.35, 0.1, 0.9, 0.05));

	private final Map<Integer, Long> brokenUntil = new HashMap<>();
	private World trackedWorld;

	public ShieldColor() {
		super("ShieldColor", "Green shield while it can block, red while an axe has disabled it", Category.VISUALS);
	}

	public void onShieldBreak(Entity entity) {
		if (entity == mc.player || !(entity instanceof LivingEntity)) return;
		syncWorld();
		brokenUntil.put(entity.getEntityId(), entity.world.getTime() + DISABLE_TICKS);
	}

	public int overlayFor(ItemStack stack, LivingEntity holder) {
		if (!isEnabled() || holder == null || !(stack.getItem() instanceof ShieldItem)) return -1;
		boolean broken;
		if (holder == mc.player) {
			if (!ownShield.get()) return -1;
			broken = mc.player.getItemCooldownManager().isCoolingDown(stack.getItem());
		} else {
			if (!otherShields.get()) return -1;
			syncWorld();
			Long until = brokenUntil.get(holder.getEntityId());
			long now = holder.world.getTime();

			if (until != null && (now >= until || (holder.isBlocking() && now > until - DISABLE_TICKS + 10))) {
				brokenUntil.remove(holder.getEntityId());
				until = null;
			}
			broken = until != null;
		}
		return OverlayTexture.packUv(0, broken ? BROKEN_ROW : READY_ROW);
	}

	public int rowColor(boolean broken) {
		return ColorUtil.withAlpha(broken ? brokenColor.get() : readyColor.get(), 1 - opacity.getFloat());
	}

	private void syncWorld() {
		if (mc.world != trackedWorld) {
			trackedWorld = mc.world;
			brokenUntil.clear();
		}
	}
}
