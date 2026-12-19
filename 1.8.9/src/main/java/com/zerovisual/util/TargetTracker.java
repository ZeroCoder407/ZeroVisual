package com.zerovisual.util;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;

public final class TargetTracker {
	private static EntityLivingBase target;
	private static long lastAttack;
	private static Object owner;

	public static void tick() {
		if (target != null && (owner != Minecraft.getMinecraft().thePlayer || target.worldObj != Minecraft.getMinecraft().theWorld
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
			owner = Minecraft.getMinecraft().thePlayer;
			lastAttack = System.currentTimeMillis();
		}
	}

	public static EntityLivingBase lastAttacked(long keepMs) {
		if (target == null || System.currentTimeMillis() - lastAttack > keepMs) return null;
		return target;
	}

	public static EntityLivingBase get(long keepMs) {
		Minecraft mc = Minecraft.getMinecraft();
		if (target == null || mc.thePlayer == null) return null;
		if (!target.isEntityAlive() || target.isDead || target.worldObj != mc.theWorld
			|| System.currentTimeMillis() - lastAttack > keepMs
			|| target.getDistanceSqToEntity(mc.thePlayer) > 32 * 32) {
			return null;
		}
		return target;
	}
}
