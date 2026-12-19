package com.zerovisual.module.impl.hud;

import com.google.gson.JsonArray;
import com.zerovisual.lidar.TerrainScan;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zerovisual.emote.EmoteSync;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.HudModule;
import com.zerovisual.module.impl.utilities.Friends;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.Render2D;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.NumberSetting;
import com.zerovisual.render.DrawContext;
import com.zerovisual.util.Lang;
import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.block.material.Material;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.ResourceLocation;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

public class FightHelper extends HudModule {
	private static final int RED = 0xFFF43F5E;
	private static final int AMBER = 0xFFFACC15;
	private static final int BLUE = 0xFF60A5FA;
	private static final int GREEN = 0xFF4ADE80;
	private static final int MUTED = 0xFF9A9AAD;
	private static final int ROW = 12;
	private static final int WARNINGS = 3;

	public final NumberSetting radius = add(new NumberSetting("Radius", 32, 8, 64, 4));
	public final BooleanSetting mobs = add(new BooleanSetting("Mob warnings", true));
	public final BooleanSetting terrain = add(new BooleanSetting("Terrain warnings", true));
	public final BooleanSetting players = add(new BooleanSetting("Player radar", true));
	public final BooleanSetting ai = add(new BooleanSetting("AI advice", true));

	private static final long AI_GAP_MS = 5000;
	private static final long AI_FRESH_MS = 12000;

	private final List<Tip> warnings = new ArrayList<>();

	private final List<Long> hitTimes = new ArrayList<>();
	private volatile String aiText = "";
	private volatile int aiColor = MUTED;
	private volatile long aiReceivedAt;
	private volatile boolean aiFailed;

	private static final int[] AI_PORTS = {8443, 2053, 2083, 2087, 2096, 443};
	private int aiPort;
	private float lastHealth = -1;
	private long attackerUntil;
	private String attackerName;
	EntityPlayer attackerRef;
	private volatile String quickAdvice;
	private long aiAskedAt;
	private String aiSent;
	private int ticker;
	private int nearbyPlayers;
	private int nearbyFriends;
	private Object lastWorldPlayer, lastWorld;
	private long adviceEpoch;
	private boolean pending;

	private void resetAdvice() {
		adviceEpoch++;
		pending = false;
		aiAskedAt = aiReceivedAt = 0;
		aiText = "";
		aiSent = null;
		aiFailed = false;
		aiColor = MUTED;
	}

	@Override
	protected void onDisable() {
		resetAdvice();
		lastWorld = lastWorldPlayer = focus = attackerRef = null;
		warnings.clear();
	}

	private static final Map<UUID, Track> THREATS = new HashMap<>();

	public FightHelper() {
		super("Fight helper", "Situation table: players around, warnings and AI advice, without playing for you");
		setEnabled(true);
	}

	@Override
	public boolean isDraggable() {
		return true;
	}

	@Override
	protected float[] defaultPosition(float screenW, float screenH, float w, float h) {
		return new float[]{screenW / 2f - w / 2, 44};
	}

	@Override
	public void onTick() {
		if (lastWorldPlayer != mc.player || lastWorld != mc.world) {
			lastWorldPlayer = mc.player;
			lastWorld = mc.world;
			nearbyPlayers = nearbyFriends = ticker = 0;
			warnings.clear();
			resetAdvice();
			THREATS.clear();
			lastHealth = -1;
			attackerUntil = 0;
			focus = null;
			situational = null;
			attackerName = null;
			attackerRef = null;
			quickAdvice = null;
			hitTimes.clear();
		}
		if (lastWorld == null || lastWorldPlayer == null) return;
		if (!ai.get() && (pending || aiSent != null || aiFailed)) resetAdvice();
		if (System.currentTimeMillis() - aiReceivedAt >= AI_FRESH_MS) aiText = "";
		if (ticker++ % 4 == 0) analyze();
	}

	private void analyze() {
		EntityPlayer p = mc.player;
		List<Tip> found = new ArrayList<>();

		if (p.isInLava()) {
			found.add(new Tip(t("lava"), RED, 0));
		} else if (p.isBurning()) {
			found.add(new Tip(t("fire"), AMBER, 24));
		}
		if (p.isInWater() && p.getAir() < 120) {
			found.add(new Tip(t("air"), RED, 2));
		}
		if (p.fallDistance > 3.5f && p.motionY < -0.35) {
			found.add(new Tip(Lang.get("zerovisual.hud.fighthelper.falling", Math.round(p.fallDistance)), AMBER, 6));
		}
		float health = p.getHealth() + p.getAbsorptionAmount();
		boolean damagedNow = p.hurtTime > 0 || (lastHealth >= 0 && health < lastHealth - 0.05f);
		long nowMs = System.currentTimeMillis();

		boolean collect = ai.get() && !pending
				&& nowMs - aiAskedAt >= ((damagedNow || nowMs < attackerUntil) ? 1500 : AI_GAP_MS);
		lastHealth = health;
		long now0 = System.currentTimeMillis();
		if (damagedNow) hitTimes.add(now0);
		hitTimes.removeIf(time -> now0 - time > 5000);
		boolean combo = hitTimes.size() >= 3;
		EntityPlayer exactAttacker = null;
		lastHealth = health;
		float max = Math.max(1, p.getMaxHealth());
		if (health <= max * 0.3f) found.add(new Tip(t("lowhealth"), RED, 10));
		if (p.getFoodStats().getFoodLevel() <= 6) found.add(new Tip(t("hungry"), AMBER, 30));
		if (p.getActivePotionEffect(net.minecraft.init.MobEffects.WITHER) != null) {
			found.add(new Tip(t("wither"), RED, 8));
		} else if (p.getActivePotionEffect(net.minecraft.init.MobEffects.POISON) != null) {
			found.add(new Tip(t("poison"), AMBER, 28));
		}
		ItemStack hand = p.getHeldItemMainhand();
		if (hand != null && hand.isItemStackDamageable() && remaining(hand) < 0.08f) {
			found.add(new Tip(Lang.get("zerovisual.hud.fighthelper.breaking", hand.getDisplayName()), AMBER, 26));
		}
		for (int i = 0; i < 4; i++) {
			ItemStack armor = p.inventory.armorInventory.get(i);
			if (armor != null && armor.isItemStackDamageable() && remaining(armor) < 0.06f) {
				found.add(new Tip(t("armor"), AMBER, 32));
				break;
			}
		}

		BlockPos feet = new BlockPos(p.posX, p.posY, p.posZ);
		if (terrain.get()) {
			scan.sample((x, y, z) -> terrainAt(feet, x, y, z), p.posX, p.posZ, p.rotationYaw, p.motionX, p.motionZ, p.onGround);
			if (scan.warning() != TerrainScan.AIR && !p.isInLava()) {
				found.add(new Tip(terrainHint(), scan.immediate() ? RED : AMBER, scan.immediate() ? 2 : 14));
			}
		}

		JsonArray mobArray = collect ? new JsonArray() : null;
		int arrows = 0;
		if (mobs.get()) {
			AxisAlignedBB box = p.getEntityBoundingBox().grow(16, 16, 16);
			List<EntityMob> hostile = mc.world.getEntitiesWithinAABB(EntityMob.class, box);
			int targeting = 0;
			EntityMob nearest = null;
			float nearestDist = Float.MAX_VALUE;
			for (EntityMob mob : hostile) {
				if (!mob.isEntityAlive()) continue;
				float dist = mob.getDistance(p);
				if (dist < nearestDist) {
					nearestDist = dist;
					nearest = mob;
				}
				if (mob.getAttackTarget() == p) targeting++;
				if (collect && mobArray.size() < 8) {
					JsonObject m = new JsonObject();
					m.addProperty("type", mobType(mob));
					m.addProperty("dist", Math.round(dist));
					m.addProperty("targeting", mob.getAttackTarget() == p);
					if (mob instanceof EntityCreeper && ((EntityCreeper) mob).getCreeperState() > 0) {
						m.addProperty("fuse", true);
					}
					mobArray.add(m);
				}
			}
			if (nearest instanceof EntityCreeper) {
				EntityCreeper creeper = (EntityCreeper) nearest;
				if (creeper.getCreeperState() > 0) found.add(new Tip(t("creeperfuse"), RED, 1));
				else if (nearestDist <= 7 && creeper.getAttackTarget() == p) found.add(new Tip(t("creeper"), RED, 5));
			}
			if (targeting >= 3) found.add(new Tip(Lang.get("zerovisual.hud.fighthelper.outnumbered", targeting), RED, 3));
			else if (targeting == 2) found.add(new Tip(t("two"), AMBER, 12));
			else if (targeting == 1 && nearest != null && !(nearest instanceof EntityCreeper) && nearestDist <= 6) {
				found.add(new Tip(Lang.get("zerovisual.hud.fighthelper.attacked", nearest.getDisplayName().getUnformattedText()), AMBER, 16));
			}
		}
		AxisAlignedBB arrowBox = p.getEntityBoundingBox().grow(12, 12, 12);
		for (EntityArrow arrow : mc.world.getEntitiesWithinAABB(EntityArrow.class, arrowBox)) {
			if (!arrow.isEntityAlive() || arrow.shootingEntity == p) continue;
			if (headingAt(arrow, p)) {
				if (arrows++ == 0) found.add(new Tip(t("arrow"), RED, 4));
			}
		}

		JsonArray playersJson = collect ? new JsonArray() : null;
		nearbyPlayers = 0;
		nearbyFriends = 0;
		double maxDist = radius.getFloat();
		THREATS.entrySet().removeIf(e -> nowMs - e.getValue().at > 5000);
		EntityPlayer hostile = null;
		EntityPlayer nearestFoe = null;
		EntityPlayer bowAim = null;
		double nearestFoeDist = 99;
		double bestScore = Double.MAX_VALUE;
		int threats = 0;
		for (EntityPlayer other : mc.world.playerEntities) {
			if (other == p || other.isSpectator()) continue;
			double dist = other.getDistance(p);
			if (dist > maxDist) continue;
			boolean friend = Friends.isFriend(other.getGameProfile().getName());
			if (!friend && bowAim == null && dist <= 24) {
				String held = weapon(other.getHeldItemMainhand());
				if (("bow".equals(held) || "trident".equals(held)) && other.isHandActive() && lookingAt(other, p, 0.85)) bowAim = other;
			}

			if ((ai.get() || damagedNow) && !friend && other.getHealth() > 0 && dist <= 16 && !p.isOnSameTeam(other) && p.canEntityBeSeen(other)) {
				boolean aimedAtMe = lookingAt(other, p, 0.82);
				if (dist <= 7 && aimedAtMe) threats++;

				double score = dist - (other == focus ? 1.2 : 0) - (aimedAtMe ? 2 : 0)
					- (other == attackerRef && nowMs < attackerUntil ? 4 : 0);
				if (score < bestScore) {
					bestScore = score;
					nearestFoeDist = dist;
					nearestFoe = other;
				}
			}
			nearbyPlayers++;
			if (friend) nearbyFriends++;
			boolean danger = !friend && players.get() && trackThreat(other, p, dist, nowMs);
			if (danger && hostile == null) hostile = other;
			if (collect && playersJson.size() < 12) {
				JsonObject o = new JsonObject();
				o.addProperty("d", Math.round(dist));
				o.addProperty("friend", friend);
				if (!friend) {
					if (danger) o.addProperty("danger", true);
					o.addProperty("ar", other.getTotalArmorValue());
					String weapon = weapon(other.getHeldItemMainhand());
					if (weapon != null) o.addProperty("wp", weapon);
					if (other.isSprinting()) o.addProperty("sp", true);
					if (lookingAt(other, p, 0.85)) o.addProperty("lk", true);
				}
				playersJson.add(o);
			}
		}
		if (damagedNow) {
			EntityPlayer attacker = exactAttacker != null && exactAttacker.getDistance(p) <= 16 ? exactAttacker : nearestFoe;
			if (attacker != null && (!Friends.isFriend(attacker.getGameProfile().getName()))) {
				attackerName = attacker.getGameProfile().getName();
			attackerRef = attacker;
				attackerUntil = nowMs + 4000;
			} else {
				attackerName = null;
				attackerUntil = nowMs + 2500;
			}
		}
		if (nowMs < attackerUntil) {
			if (combo) {
				found.add(new Tip(t("combo"), RED, 1));
			} else if (attackerName != null) {
				String dir = attackerRef != null ? attackDirection(p, attackerRef) : null;
				found.add(new Tip(dir != null
					? Lang.get("zerovisual.hud.fighthelper.attacking_dir", attackerName, t("dir_" + dir))
					: Lang.get("zerovisual.hud.fighthelper.attacking", attackerName), RED, 1));
			} else {
				found.add(new Tip(t("underattack"), RED, 1));
			}
			quickAdvice = ai.get() ? quickAdvice(p) : null;
		} else {
			quickAdvice = null;
			attackerRef = null;
		}
		if (ai.get() && focus != nearestFoe) {

			long asked = aiAskedAt;
			resetAdvice();
			aiAskedAt = asked;
		}
		situational = ai.get() ? assess(p, nearestFoe, nearestFoeDist, nowMs, threats) : null;
		if (ai.get() && terrain.get() && scan.immediate() && !p.isInLava()) {
			situational = scan.alternate() < 0 ? t("scan_stop") : t("scan_go") + " " + t("scan_dir" + scan.alternate());
		}
		if (bowAim != null) {
			found.add(new Tip(Lang.get("zerovisual.hud.fighthelper.aiming", bowAim.getGameProfile().getName()), AMBER, 20));
		}
		if (hostile != null) {
			found.add(new Tip(Lang.get("zerovisual.hud.fighthelper.threat", hostile.getGameProfile().getName()), RED, 15));
		}

		found.sort(new Comparator<Tip>() {
			@Override
			public int compare(Tip a, Tip b) {
				return Integer.compare(a.priority, b.priority);
			}
		});
		warnings.clear();
		for (int i = 0; i < Math.min(WARNINGS, found.size()); i++) warnings.add(found.get(i));
		if (!collect) return;
		JsonObject state = new JsonObject();
		state.addProperty("hp", p.getHealth() / Math.max(1, p.getMaxHealth()));
		state.addProperty("food", p.getFoodStats().getFoodLevel());
		state.addProperty("armor", p.getTotalArmorValue());
		state.addProperty("fall", p.fallDistance);
		JsonArray effects = new JsonArray();
		if (p.getActivePotionEffect(net.minecraft.init.MobEffects.POISON) != null) effects.add(new com.google.gson.JsonPrimitive("poison"));
		if (p.getActivePotionEffect(net.minecraft.init.MobEffects.WITHER) != null) effects.add(new com.google.gson.JsonPrimitive("wither"));
		if (p.getActivePotionEffect(net.minecraft.init.MobEffects.WEAKNESS) != null) effects.add(new com.google.gson.JsonPrimitive("weakness"));
		state.add("effects", effects);
		JsonObject terrainState = new JsonObject();
		if (terrain.get()) {
			terrainState.addProperty("lava", scan.nearby(TerrainScan.LAVA));
			terrainState.addProperty("cliff", scan.immediate() && scan.warning() == TerrainScan.EDGE);
			terrainState.add("lidar", lidar());
		}
		terrainState.addProperty("fire", p.isBurning());
		terrainState.addProperty("water", p.isInWater());
		state.add("terrain", terrainState);
		state.addProperty("players", nearbyPlayers - nearbyFriends);
		state.addProperty("friends", nearbyFriends);
		state.add("near", playersJson);
		if (attackerRef != null && nowMs < attackerUntil) {
			JsonObject attacker = new JsonObject();
			attacker.addProperty("hp", Math.round(attackerRef.getHealth()));
			attacker.addProperty("ar", attackerRef.getTotalArmorValue());
			String heldWeapon = weapon(attackerRef.getHeldItemMainhand());
			if (heldWeapon != null) attacker.addProperty("wp", heldWeapon);
			String dir = attackDirection(p, attackerRef);
			if (dir != null) attacker.addProperty("dir", dir);
			state.add("attacker", attacker);
		}
		state.addProperty("hit", damagedNow);
		state.addProperty("hits", hitTimes.size());
		state.addProperty("underAttack", nowMs < attackerUntil);
		state.addProperty("arrows", arrows);
		state.addProperty("night", mc.world.getWorldTime() % 24000L >= 13000L);
		state.add("mobs", mobArray);
		state.add("inventory", inventory(p));
		maybeAskAi(state);
	}

	private static String mobType(EntityMob mob) {
		String id = EntityList.getEntityString(mob);
		return id == null ? "mob" : id;
	}

	private static boolean trackThreat(EntityPlayer other, EntityPlayer self, double dist, long now) {
		UUID id = other.getUniqueID();
		Track track = THREATS.get(id);
		if (track == null) {
			track = new Track();
			track.dist = dist;
			THREATS.put(id, track);
			return false;
		}
		double previous = track.dist;
		track.dist = dist;
		track.at = now;
		boolean pressure = dist <= 8 && isBlade(other.getHeldItemMainhand()) && (lookingAt(other, self, 0.7) || sprintingToward(other, self)) && dist < previous - 0.01;
		if (pressure) {
			if (track.since == 0) track.since = now;
		} else {
			track.since = 0;
		}
		return track.since != 0 && now - track.since >= 1200;
	}

	private static boolean isBlade(ItemStack stack) {
		String weapon = weapon(stack);
		return "sword".equals(weapon) || "axe".equals(weapon);
	}

	private static String attackDirection(EntityPlayer self, EntityPlayer attacker) {
		double dx = attacker.posX - self.posX, dz = attacker.posZ - self.posZ;
		double len = Math.hypot(dx, dz);
		net.minecraft.util.math.Vec3d look = self.getLook(1f);
		double lookLen = Math.hypot(look.x, look.z);
		if (len < 0.01 || lookLen < 0.01) return null;
		double nx = dx / len, nz = dz / len, ux = look.x / lookLen, uz = look.z / lookLen;
		double dot = nx * ux + nz * uz;
		if (dot > 0.5) return "front";
		if (dot < -0.5) return "behind";
		return ux * nz - uz * nx < 0 ? "left" : "right";
	}

	private String quickAdvice(EntityPlayer p) {
		float hp = p.getHealth() + p.getAbsorptionAmount();
		if (hp <= 10 && hasItem(p, "golden_apple")) return t("advice_gapple");
		if (hasItem(p, "ender_pearl")) return t("advice_pearl");
		return t("advice_run");
	}

	private static boolean hasItem(EntityPlayer p, String id) {
		for (ItemStack stack : p.inventory.mainInventory) {
			if (itemPath(stack).equals(id)) return true;
		}
		return false;
	}

	private static String itemPath(ItemStack stack) {
		if (stack == null || stack.getCount() <= 0) return "";
		ResourceLocation id = Item.REGISTRY.getNameForObject(stack.getItem());
		return id == null ? "" : id.getPath();
	}

	private static String weapon(ItemStack stack) {
		if (stack == null || stack.getCount() <= 0) return null;
		ResourceLocation id = Item.REGISTRY.getNameForObject(stack.getItem());
		if (id == null) return null;
		String path = id.getPath();
		if (path.endsWith("_sword")) return "sword";
		if (path.endsWith("_axe")) return "axe";
		if ("bow".equals(path) || "crossbow".equals(path)) return "bow";
		if ("trident".equals(path)) return "trident";
		return null;
	}

	private static boolean lookingAt(EntityPlayer other, EntityPlayer self, double minCos) {
		double dx = self.posX - other.posX, dz = self.posZ - other.posZ;
		double len = Math.hypot(dx, dz);
		if (len < 0.01) return false;
		net.minecraft.util.math.Vec3d look = other.getLook(1f);
		double lookLen = Math.hypot(look.x, look.z);
		return lookLen > 0.01 && (look.x * dx + look.z * dz) / (lookLen * len) > minCos;
	}

	private static boolean sprintingToward(EntityPlayer other, EntityPlayer self) {
		double dx = self.posX - other.posX, dz = self.posZ - other.posZ;
		double len = Math.hypot(dx, dz);
		double speed = Math.hypot(other.motionX, other.motionZ);
		if (len < 0.01 || speed < 0.08) return false;
		return other.isSprinting() && (other.motionX * dx + other.motionZ * dz) / (speed * len) > 0.5;
	}

	private static JsonArray inventory(EntityPlayer p) {
		JsonArray out = new JsonArray();
		addStacks(out, p.inventory.mainInventory);
		addStacks(out, p.inventory.armorInventory);
		return out;
	}

	private static void addStacks(JsonArray out, Iterable<ItemStack> stacks) {
		if (stacks == null) return;
		for (ItemStack stack : stacks) {
			if (stack == null || stack.getCount() <= 0) continue;
			ResourceLocation id = Item.REGISTRY.getNameForObject(stack.getItem());
			if (id == null) continue;
			JsonObject o = new JsonObject();
			o.addProperty("n", id.getPath());
			if (stack.getCount() > 1) o.addProperty("c", stack.getCount());
			if (stack.isItemStackDamageable() && stack.getItemDamage() > 0 && stack.getMaxDamage() > 0) {
				o.addProperty("d", Math.round(100f * (1f - stack.getItemDamage() / (float) stack.getMaxDamage())));
			}
			out.add(o);
		}
	}

	private final TerrainScan scan = new TerrainScan();

	private int terrainAt(BlockPos feet, int x, int y, int z) {
		BlockPos check = feet.add(x, y, z);
		if (!mc.world.isBlockLoaded(check)) return TerrainScan.UNKNOWN;
		net.minecraft.block.state.IBlockState state = mc.world.getBlockState(check);
		net.minecraft.block.Block block = state.getBlock();
		Material material = state.getMaterial();
		if (material == Material.LAVA) return TerrainScan.LAVA;
		if (material == Material.WATER) return TerrainScan.WATER;
		if (block == Blocks.FIRE) return TerrainScan.FIRE;
		if (block == Blocks.CACTUS || block == Blocks.WEB || block == Blocks.MAGMA) return TerrainScan.HAZARD;
		return material.isSolid() ? TerrainScan.WALL : TerrainScan.AIR;
	}

	private String terrainHint() {
		String key;
		switch (scan.warning()) {
			case TerrainScan.LAVA: key = "lava"; break;
			case TerrainScan.FIRE: key = "fire"; break;
			case TerrainScan.EDGE: key = "edge"; break;
			case TerrainScan.WALL: key = "wall"; break;
			default: key = "hazard";
		}
		String line = t("scan_" + key) + " " + t("scan_dir" + scan.direction()) + " ~" + scan.distance() + t("scan_unit");
		if ((!ai.get() && scan.immediate()) || scan.warning() == TerrainScan.WALL) {
			line += " / " + (scan.alternate() < 0 ? t("scan_stop") : t("scan_go") + " " + t("scan_dir" + scan.alternate()));
		}
		return line;
	}

	private JsonArray lidar() {
		JsonArray rays = new JsonArray();
		for (int i = 0; i < 8; i++) {
			JsonObject ray = new JsonObject();
			ray.addProperty("a", i * 45);
			ray.addProperty("wall", scan.wall(i));
			ray.addProperty("drop", scan.drop(i));
			if (scan.type(i) == TerrainScan.LAVA) ray.addProperty("lava", true);
			if (scan.type(i) == TerrainScan.WATER) ray.addProperty("water", true);
			if (scan.type(i) == TerrainScan.FIRE) ray.addProperty("fire", true);
			rays.add(ray);
		}
		return rays;
	}

	private EntityPlayer focus;
	private long sampled;
	private double lastRange, approach;
	private String situational;

	private String assess(EntityPlayer self, EntityPlayer foe, double distance, long now, int threats) {
		long dt = now - sampled;
		boolean reset = foe != focus || dt <= 0 || dt > 750;
		focus = foe;
		sampled = now;

		double delta = lastRange - distance;
		approach = reset || Math.abs(delta) > 4 ? 0 : approach * 0.55 + delta * 450 / dt;
		lastRange = distance;
		if (foe == null || distance > 16) return null;
		boolean aimed = lookingAt(foe, self, 0.82);
		if (!aimed && threats < 2 && now >= attackerUntil) return null;
		if (terrain.get() && distance < 7) {
			double dx = self.posX - foe.posX, dz = self.posZ - foe.posZ;
			if (Math.hypot(dx, dz) > 0.1) {
				int behind = scan.obstacle(dx, dz);
				if (behind == TerrainScan.WALL) return t("wall_back");
				if (behind == TerrainScan.EDGE) return t("edge_back");
			}
		}
		if (threats >= 2) return t("outnumbered");
		if (aimed && approach > 1.6 && distance < 8 && foe.isSprinting()) return t("closing");
		if (approach < -1.6 && now < attackerUntil && distance > 4) return t("opening");
		return null;
	}

	private void maybeAskAi(JsonObject state) {
		if (!ai.get() || pending) return;
		long now = System.currentTimeMillis();
		boolean urgent = state.has("underAttack") && state.get("underAttack").getAsBoolean();
		if (urgent ? now - aiAskedAt < 1500 : now - aiAskedAt < AI_GAP_MS) return;
		state.addProperty("lang", "ru".equals(mc.gameSettings.language) ? "ru" : "en");
		final String payload = state.toString();
		if (!urgent && payload.equals(aiSent) && now - aiReceivedAt < AI_FRESH_MS) return;
		final String url = aiUrl(aiPort);
		if (url == null) return;
		aiAskedAt = now;
		final long epoch = adviceEpoch;
		pending = true;
		Thread thread = new Thread(new Runnable() {
			@Override
			public void run() {
				askAi(url, payload, epoch);
			}
		}, "ZeroVisual-AI");
		thread.setDaemon(true);
		thread.start();
	}

	private void askAi(String url, String payload, long epoch) {
		HttpURLConnection connection = null;
		try {
			connection = (HttpURLConnection) new URL(url).openConnection();
			connection.setConnectTimeout(5000);
			connection.setReadTimeout(6000);
			connection.setRequestMethod("POST");
			connection.setDoOutput(true);
			connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
			OutputStream out = connection.getOutputStream();
			out.write(payload.getBytes(StandardCharsets.UTF_8));
			out.close();
			if (connection.getResponseCode() != 200) throw new java.io.IOException("AI HTTP error");
			StringBuilder body = new StringBuilder();
			BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
			String line;
			while ((line = reader.readLine()) != null) body.append(line);
			reader.close();
			String result = body.toString();
			mc.addScheduledTask(() -> applyAdvice(epoch, payload, result));
		} catch (Exception e) {
			mc.addScheduledTask(() -> applyAdvice(epoch, payload, null));
		} finally {
			if (connection != null) connection.disconnect();
		}
	}

	private void applyAdvice(long epoch, String payload, String result) {
		if (epoch != adviceEpoch) return;
		pending = false;
		try {
			if (result == null) throw new IllegalStateException();
			JsonArray array = new JsonParser().parse(result).getAsJsonObject().getAsJsonArray("tips");
			if (array.size() == 0) {
				aiText = t("calm");
				aiColor = GREEN;
			} else {
				JsonObject tip = array.get(0).getAsJsonObject();
				aiText = tip.get("text").getAsString();
				String level = tip.has("level") ? tip.get("level").getAsString() : "info";
				aiColor = "danger".equals(level) ? RED : "warn".equals(level) ? AMBER : BLUE;
			}
			aiSent = payload;
			aiReceivedAt = System.currentTimeMillis();
			aiFailed = false;
		} catch (RuntimeException e) {
			aiFailed = true;
			rotatePort(System.currentTimeMillis());
		}
	}

	private static String aiUrl(int index) {
		String base = EmoteSync.RELAY_URL;
		if (base == null || base.isEmpty()) return null;
		String http = base.replace("wss://", "https://").replace("ws://", "http://");
		if (!base.contains("workers.dev")) return http + "/ai/advice";
		try {
			URI parsed = URI.create(http);
			int port = AI_PORTS[Math.floorMod(index, AI_PORTS.length)];
			return new URI(parsed.getScheme(), null, parsed.getHost(), port, "/ai/advice", null, null).toString();
		} catch (Exception e) {
			return http + "/ai/advice";
		}
	}

	private void rotatePort(long now) {
		if (EmoteSync.RELAY_URL == null || !EmoteSync.RELAY_URL.contains("workers.dev")) return;
		aiPort = (aiPort + 1) % AI_PORTS.length;
		aiAskedAt = now + 1500 - AI_GAP_MS;
	}

	private static float remaining(ItemStack stack) {
		if (!stack.isItemStackDamageable() || stack.getMaxDamage() == 0) return 1;
		return 1f - stack.getItemDamage() / (float) stack.getMaxDamage();
	}

	private static boolean headingAt(EntityArrow arrow, EntityPlayer p) {
		double vx = arrow.motionX, vy = arrow.motionY, vz = arrow.motionZ;
		double lenSq = vx * vx + vy * vy + vz * vz;
		if (lenSq < 0.01) return false;
		double tx = p.posX - arrow.posX;
		double ty = p.posY + p.height * 0.5 - arrow.posY;
		double tz = p.posZ - arrow.posZ;
		if (tx * vx + ty * vy + tz * vz <= 0) return false;
		double t = (tx * vx + ty * vy + tz * vz) / lenSq;
		if (t > 12) return false;
		double dx = arrow.posX + vx * t - p.posX;
		double dy = arrow.posY + vy * t - (p.posY + p.height * 0.5);
		double dz = arrow.posZ + vz * t - p.posZ;
		return dx * dx + dy * dy + dz * dz < 2.25;
	}

	private static String t(String key) {
		return Lang.get("zerovisual.hud.fighthelper." + key);
	}

	@Override
	public void render(DrawContext ctx, float tickDelta) {
		if (mc.player == null) return;
		String count = Lang.get("zerovisual.hud.fighthelper.count", nearbyPlayers) + (nearbyFriends > 0 ? " · " + Lang.get("zerovisual.hud.fighthelper.friends", nearbyFriends) : "");
		boolean urgent = ai.get() && situational != null;
		boolean quick = urgent || (ai.get() && aiText.isEmpty() && quickAdvice != null);
		String aiLine = urgent ? situational : ai.get() ? (aiText.isEmpty() ? (quick ? quickAdvice : aiFailed ? t("unavailable") : t("thinking")) : aiText) : t("off");
		int aiLineColor = urgent ? AMBER : aiText.isEmpty() ? (quick ? AMBER : MUTED) : aiColor;
		List<Tip> rows = new ArrayList<>(warnings);
		if (rows.size() > WARNINGS) rows = rows.subList(0, WARNINGS);

		boolean danger = false;
		for (Tip tip : rows) if (tip.color == RED) danger = true;
		String status = rows.isEmpty() ? t("status_calm") : danger ? t("status_danger") : t("status_warn");
		int statusColor = rows.isEmpty() ? GREEN : danger ? RED : AMBER;
		String title = "AI Fight helper";
		String aiLabel = quick ? t("advice_label") : t("ai_label");
		float titleW = Render2D.textWidth(title) + 6 + Render2D.textWidth(status);

		float w = Math.max(160, Math.max(titleW + 24, 24 + Render2D.textWidth(count)));
		for (Tip tip : rows) w = Math.max(w, 24 + Render2D.textWidth(tip.text));
		w = Math.max(w, 34 + Render2D.textWidth(aiLabel) + 4 + Render2D.textWidth(aiLine));
		float h = 22 + (1 + rows.size() + 1) * ROW + 4;
		float[] pos = place(ctx, w, h);
		float x = pos[0], y = pos[1];

		Render2D.shadow(ctx, x, y + 3, w, h, 10, 16, 0x90000000);
		Render2D.rect(ctx, x, y, w, h, 10, 0xE6151322);
		Render2D.rect(ctx, x + 1, y + 1, w - 2, h - 2, 9, 0x22000000);
		gradientBorder(ctx, x, y, w, h, 10, System.currentTimeMillis() / 2200f);

		float headX = x + 17;
		Render2D.text(ctx, title, headX, y + 5, Theme.TEXT);
		Render2D.text(ctx, status, headX + Render2D.textWidth(title) + 6, y + 5, statusColor);
		Render2D.rect(ctx, x + 7, y + 17, w - 14, 1, 0.5f, 0x30FFFFFF);

		float ry = y + 21;
		Render2D.circle(ctx, x + 10, ry + 3.5f, 2f, Theme.accentLight());
		Render2D.text(ctx, count, x + 17, ry, Theme.TEXT);
		ry += ROW;
		for (Tip tip : rows) {
			Render2D.circle(ctx, x + 10, ry + 3.5f, 2f, tip.color);
			Render2D.text(ctx, tip.text, x + 17, ry, Theme.TEXT_MUTED);
			ry += ROW;
		}
		Render2D.circle(ctx, x + 10, ry + 3.5f, 2f, aiLineColor);
		Render2D.text(ctx, aiLabel, x + 17, ry, Theme.TEXT_DIM);
		Render2D.text(ctx, aiLine, x + 17 + Render2D.textWidth(aiLabel) + 4, ry, aiLineColor);
	}
	private static void gradientBorder(DrawContext ctx, float x, float y, float w, float h, float r, float phase) {
		int a = hue(phase), b = hue(phase + 0.25f), c = hue(phase + 0.5f), d = hue(phase + 0.75f);
		Render2D.gradientH(ctx, x + r, y, w - 2 * r, 1.2f, 0, a, b);
		Render2D.gradientV(ctx, x + w - 1.2f, y + r, 1.2f, h - 2 * r, 0, b, c);
		Render2D.gradientH(ctx, x + r, y + h - 1.2f, w - 2 * r, 1.2f, 0, c, d);
		Render2D.gradientV(ctx, x, y + r, 1.2f, h - 2 * r, 0, d, a);
		Render2D.circle(ctx, x + r, y + r, 1.4f, a);
		Render2D.circle(ctx, x + w - r, y + r, 1.4f, b);
		Render2D.circle(ctx, x + w - r, y + h - r, 1.4f, c);
		Render2D.circle(ctx, x + r, y + h - r, 1.4f, d);
	}

	private static int hue(float t) {
		float h = (t - (float) Math.floor(t)) * 6f;
		float c = 0.85f, x = c * (1 - Math.abs(h % 2 - 1));
		float r, g, b;
		if (h < 1) { r = c; g = x; b = 0; }
		else if (h < 2) { r = x; g = c; b = 0; }
		else if (h < 3) { r = 0; g = c; b = x; }
		else if (h < 4) { r = 0; g = x; b = c; }
		else if (h < 5) { r = x; g = 0; b = c; }
		else { r = c; g = 0; b = x; }
		return ColorUtil.withAlpha(0xFF000000 | (int) (r * 255) << 16 | (int) (g * 255) << 8 | (int) (b * 255), 0.85f);
	}

	private static final class Track {
		double dist;
		long at;
		long since;
	}

	private static final class Tip {
		final String text;
		final int color;
		final int priority;

		Tip(String text, int color, int priority) {
			this.text = text;
			this.color = color;
			this.priority = priority;
		}
	}
}
