package com.zerovisual.util;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

public final class TargetTracker {
	private static EntityLivingBase target;
	private static long lastAttack;
	private static Object owner;

	public static void tick() {
		if (target != null && (owner != Minecraft.getMinecraft().player || target.world != Minecraft.getMinecraft().world
				|| System.currentTimeMillis() - lastAttack > 10000)) {
			target = null;
			owner = null;
		}
	}

	private TargetTracker() {
	}

	public static void onAttack(Entity entity) {
		if (entity instanceof EntityLivingBase) {
			target = (EntityLivingBase) entity;
			owner = Minecraft.getMinecraft().player;
			lastAttack = System.currentTimeMillis();
		}
	}

	public static EntityLivingBase lastAttacked(long keepMs) {
		if (target == null || System.currentTimeMillis() - lastAttack > keepMs) return null;
		return target;
	}

	public static EntityLivingBase get(long keepMs) {
		Minecraft mc = Minecraft.getMinecraft();
		if (target == null || mc.player == null) return null;
		if (!target.isEntityAlive() || target.isDead || target.world != mc.world
			|| System.currentTimeMillis() - lastAttack > keepMs
			|| target.getDistanceSq(mc.player) > 32 * 32) {
			return null;
		}
		return target;
	}
}
