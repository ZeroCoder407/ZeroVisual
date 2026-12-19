package com.zerovisual.util;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.LivingEntity;
import org.jetbrains.annotations.Nullable;

public final class TargetTracker {
	private static LivingEntity target;
	private static long lastAttack;
	private static Object owner;

	public static void tick() {
		if (target != null && (owner != MinecraftClient.getInstance().player || target.getWorld() != MinecraftClient.getInstance().world
				|| System.currentTimeMillis() - lastAttack > 10000)) {
			target = null;
			owner = null;
		}
	}

	private TargetTracker() {
	}

	public static void onAttack(Entity entity) {
		if (entity instanceof LivingEntity living) {
			target = living;
			owner = MinecraftClient.getInstance().player;
			lastAttack = System.currentTimeMillis();
		}
	}

	@Nullable
	public static LivingEntity lastAttacked(long keepMs) {
		if (target == null || System.currentTimeMillis() - lastAttack > keepMs) return null;
		return target;
	}

	@Nullable
	public static LivingEntity get(long keepMs) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (target == null || mc.player == null) return null;
		if (!target.isAlive() || target.isRemoved() || target.getWorld() != mc.world
			|| System.currentTimeMillis() - lastAttack > keepMs
			|| target.squaredDistanceTo(mc.player) > 32 * 32) {
			return null;
		}
		return target;
	}
}
