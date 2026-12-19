package com.zerovisual.module.impl.minigames;

import com.zerovisual.gui.Theme;
import com.zerovisual.module.Category;
import com.zerovisual.module.HudModule;
import com.zerovisual.render.Render2D;
import com.zerovisual.setting.NumberSetting;
import com.zerovisual.util.TargetTracker;
import com.zerovisual.util.Lang;
import net.minecraft.item.ItemStack;
import java.util.*;
import com.zerovisual.render.DrawContext;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.util.BlockPos;

public final class MiniGameHud extends HudModule {
	public enum Feature {
		HeightOverlay("BedWars: blocks left to the configured build limit"),
		TeamUpgrades("BedWars: latest upgrade announced in chat"),
		ResourceCounter("BedWars: iron, gold, diamonds and emeralds in your inventory"),
		WoolAlert("BedWars: warn when your wool runs low"),
		IronGoal("BedWars: iron still needed for a custom purchase goal"),
		TrapAlert("BedWars: highlight trap activations reported in chat"),
		OpenedChests("SkyWars: count distinct chest positions opened this round"),
		RefillAlert("SkyWars: configurable timer starting at the first chest"),
		ComboCounter("Duels: consecutive observed hits on the same player"),
		ProjectileStats("Duels: observed arrows fired and longest flight"),
		RoundRecap("Duels: summary after a fight ends");

		final String description;
		Feature(String description) { this.description = description; }
	}

	private final Feature feature;
	private final NumberSetting limit;
	private static final EnumMap<Feature, MiniGameHud> active = new EnumMap<>(Feature.class);
	private Object world, owner, previousMenu, opponent, finishedOpponent;
	private int recapUntil, trapUntil;
	private final Set<BlockPos> opened = new HashSet<>();

	private final Map<Object, double[]> origins = new WeakHashMap<>();
	private int tick, refill, combo, best, shots, dealt, taken, previousHurt, foeHurt, first, last;
	private double longest;
	private String label = "";

	public MiniGameHud(Feature feature) {
		super(feature.name(), feature.description, Category.MINIGAMES);
		this.feature = feature;
		limit = feature == Feature.HeightOverlay ? add(new NumberSetting("Max Y", 100, 0, 320, 1))
			: feature == Feature.WoolAlert ? add(new NumberSetting("Min wool", 16, 0, 128, 1))
			: feature == Feature.IronGoal ? add(new NumberSetting("Iron goal", 40, 1, 256, 1))
			: feature == Feature.TrapAlert ? add(new NumberSetting("Seconds", 5, 1, 15, 1))
			: feature == Feature.RefillAlert ? add(new NumberSetting("Seconds", 180, 10, 600, 5)) : null;
	}

	@Override protected void onEnable() { active.put(feature, this); }
	@Override protected void onDisable() { active.remove(feature); reset(); }

	private void reset() {
		opened.clear();
		trapUntil = 0;
		recapUntil = 0;
		origins.clear();
		world = owner = previousMenu = opponent = finishedOpponent = null;
		tick = refill = combo = best = shots = dealt = taken = previousHurt = foeHurt = first = last = 0;
		longest = 0;
		label = "";
	}

	public static void announcement(String text) {
		if (active.isEmpty()) return;
		String msg = text.replaceAll("§.", "").trim();
		String lower = msg.toLowerCase(Locale.ROOT);
		if (lower.startsWith("protect your bed") || lower.startsWith("cages opened") || lower.startsWith("клетки открыты")) {
			for (MiniGameHud hud : active.values()) hud.reset();
		}
		MiniGameHud trap = active.get(Feature.TrapAlert);
		if (trap != null && !lower.contains(":") && !lower.contains(">") &&
				(lower.contains("trap triggered") || lower.contains("trap has been triggered")
				|| lower.contains("ловушка сработала") || lower.contains("сработала ловушка")
				|| lower.contains("ловушка активирована"))) {
			trap.trapUntil = trap.tick + trap.limit.getInt() * 20;
		}
		MiniGameHud timer = active.get(Feature.RefillAlert);
		if (timer != null && (lower.startsWith("all chests have been refilled") || lower.startsWith("сундуки пополнены"))) {
			timer.refill = timer.tick;
		}
		MiniGameHud upgrades = active.get(Feature.TeamUpgrades);
		if (upgrades != null && !lower.contains(":") && (lower.contains(" purchased ") || lower.contains(" купил"))) {
			for (String key : new String[]{"sharpened swords", "reinforced armor", "maniac miner", "forge", "heal pool", "trap", "protection", "sharpness", "острот", "защит", "ловуш", "кузниц", "спешк"}) {
				if (lower.contains(key)) {
					upgrades.label = msg.substring(0, Math.min(48, msg.length()));
					break;
				}
			}
		}
	}

	@Override public void onTick() {
		if (mc.theWorld == null || mc.thePlayer == null) {
			if (world != null) reset();
			return;
		}
		if (world != mc.theWorld || owner != mc.thePlayer) {
			String recap = world == mc.theWorld && feature == Feature.RoundRecap && recapUntil > tick ? label : "";
			reset();
			if (!recap.isEmpty()) { label = recap; recapUntil = 160; }
			world = mc.theWorld;
			owner = mc.thePlayer;
		}
		tick++;
		switch (feature) {
			case HeightOverlay:
				int y = (int)Math.floor(mc.thePlayer.posY);
				label = "Y " + y + " / " + limit.getInt() + "  (" + Math.max(0, limit.getInt()-y) + ")";
				break;
			case TeamUpgrades: break;
			case TrapAlert:
				label = tick <= trapUntil ? tr("trap") : "";
				break;
			case ResourceCounter: case WoolAlert: case IronGoal:
				if (tick == 1 || tick % 5 == 0) supplies();
				break;
			case OpenedChests: case RefillAlert: chest(); break;
			case ProjectileStats:
				if (tick % 2 == 0) projectiles();
				break;
			default: duel();
		}
	}

	private static String tr(String key, Object... args) {
		return Lang.get("zerovisual.bedwars." + key, args);
	}

	private void supplies() {
		int iron = 0, gold = 0, diamonds = 0, emeralds = 0, wool = 0;
		for (ItemStack stack : mc.thePlayer.inventory.mainInventory) {
			String id = LootCompare.itemPath(stack);
			if (id.isEmpty()) continue;
			int count = stack.stackSize;
			switch (id) {
				case "iron_ingot": iron += count; break;
				case "gold_ingot": gold += count; break;
				case "diamond": diamonds += count; break;
				case "emerald": emeralds += count; break;
				default: if (id.equals("wool") || id.endsWith("_wool")) wool += count;
			}
		}
		if (feature == Feature.ResourceCounter) label = tr("resources", iron, gold, diamonds, emeralds);
		else if (feature == Feature.WoolAlert) label = wool <= limit.getInt() ? tr("wool", wool) : "";
		else label = iron >= limit.getInt() ? tr("ready") : tr("iron", limit.getInt() - iron);
	}

	private void chest() {
		Object menu = mc.thePlayer.openContainer;
		if (menu instanceof net.minecraft.inventory.ContainerChest) {
			if (menu != previousMenu) {
				if (mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == net.minecraft.util.MovingObjectPosition.MovingObjectType.BLOCK) {
					BlockPos at = mc.objectMouseOver.getBlockPos();
					boolean realChest = mc.theWorld.getBlockState(at).getBlock() instanceof net.minecraft.block.BlockChest;
					if (realChest && feature == Feature.OpenedChests) opened.add(at);
					if (realChest && refill == 0 && limit != null) refill = tick + limit.getInt()*20;
				}
			}
		}
		previousMenu = menu;
		if (feature == Feature.OpenedChests) label = "Chests " + opened.size();
		if (feature == Feature.RefillAlert && refill > 0) {
			int left = refill - tick;
			label = left > 0 ? "Refill ~" + ((left+19)/20) + "s" : "Refill!";
			if (left < -100) { refill = 0; label = ""; }
		}
	}

	private void projectiles() {
		for (EntityArrow a : mc.theWorld.getEntitiesWithinAABB(EntityArrow.class, mc.thePlayer.getEntityBoundingBox().expand(64,64,64))) {
			if (a.shootingEntity != mc.thePlayer) continue;
			if (!origins.containsKey(a)) {
				if (a.getDistanceToEntity(mc.thePlayer) > 6) { origins.put(a, null); continue; }
				shots++;
				origins.put(a, new double[]{a.posX,a.posY,a.posZ});
			}
			double[] from = origins.get(a);
			if (from != null) longest = Math.max(longest, Math.hypot(Math.hypot(a.posX-from[0],a.posZ-from[2]),a.posY-from[1]));
		}
		label = "Arrows " + shots + "  /  " + Math.round(longest) + "m";
	}

	private void duel() {
		if (feature == Feature.RoundRecap && tick > recapUntil) label = "";
		net.minecraft.entity.EntityLivingBase foe = TargetTracker.lastAttacked(600);
		if (mc.thePlayer.hurtTime > previousHurt) {
			combo = 0;
			if (first > 0) { taken++; last = tick; }
		}
		previousHurt = mc.thePlayer.hurtTime;

		if (foe != finishedOpponent) finishedOpponent = null;
		if (foe != finishedOpponent && foe instanceof EntityPlayer && foe != mc.thePlayer) {
			if (opponent != foe) { combo = foeHurt = 0; opponent = foe; }
			if (foe.hurtTime > foeHurt) {
				if (first == 0) { first = tick; label = ""; recapUntil = 0; }
				if (tick-last > 40) combo = 0;
				dealt++;
				best = Math.max(best, ++combo);
				last = tick;
			}
			foeHurt = foe.hurtTime;
		} else if (opponent != null) foeHurt = ((net.minecraft.entity.EntityLivingBase)opponent).hurtTime;
		if (tick-last > 40) combo = 0;
		if (feature == Feature.ComboCounter) label = "Combo " + combo;
		if (first > 0 && (tick-last > 120 || mc.thePlayer.getHealth() <= 0 || (opponent != null && ((net.minecraft.entity.EntityLivingBase)opponent).getHealth() <= 0))) {
			if (feature == Feature.RoundRecap) recapUntil = tick+200;
			if (feature == Feature.RoundRecap) label = "Hits " + dealt + " / " + taken + "   Best " + best + "   " + ((last-first+19)/20) + "s";
			first = dealt = taken = combo = best = 0;
			finishedOpponent = opponent;
			opponent = null;
		}
	}

	@Override public boolean isDraggable() { return true; }
	@Override protected float[] defaultPosition(float sw, float sh, float w, float h) {
		return new float[]{sw-w-8, 46 + feature.ordinal()*19};
	}

	@Override public void render(DrawContext ctx, float tickDelta) {
		if (label.isEmpty() && !isEditing()) return;
		String text = label.isEmpty() ? feature.name() : label;
		float width = Render2D.textWidth(text)+16;
		float[] pos = place(ctx, width, 17);
		Render2D.rect(ctx, pos[0], pos[1], width, 17, 5, 0xDE100F20);
		Render2D.text(ctx, text, pos[0]+8, pos[1]+4, feature == Feature.TrapAlert || feature == Feature.WoolAlert ? 0xFFFF7777 : Theme.TEXT);
	}
}
