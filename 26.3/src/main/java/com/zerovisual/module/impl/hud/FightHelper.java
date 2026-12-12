package com.zerovisual.module.impl.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.emote.EmoteSync;
import com.zerovisual.friend.FriendManager;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.HudModule;
import com.zerovisual.module.impl.utilities.Friends;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.Render2D;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.NumberSetting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;

/** A compact situation table: players around, real warnings, and one line of AI advice. Advice only. */
public class FightHelper extends HudModule {
	private static final int RED = 0xFFF43F5E;
	private static final int AMBER = 0xFFFACC15;
	private static final int BLUE = 0xFF60A5FA;
	private static final int GREEN = 0xFF4ADE80;
	private static final int MUTED = 0xFF9A9AAD;
	private static final int ROW = 12;
	private static final int WARNINGS = 3;
	private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

	public final NumberSetting radius = add(new NumberSetting("Radius", 32, 8, 64, 4));
	public final BooleanSetting mobs = add(new BooleanSetting("Mob warnings", true));
	public final BooleanSetting terrain = add(new BooleanSetting("Terrain warnings", true));
	public final BooleanSetting players = add(new BooleanSetting("Player radar", true));
	public final BooleanSetting ai = add(new BooleanSetting("AI advice", true));

	private static final long AI_GAP_MS = 5000;
	private static final long AI_FRESH_MS = 12000;
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

	private final List<Tip> warnings = new ArrayList<>();
	/** Times of recent hits, for the "taking heavy damage" line. */
	private final List<Long> hitTimes = new ArrayList<>();
	private volatile String aiText = "";
	private volatile int aiColor = MUTED;
	private volatile long aiReceivedAt;
	private volatile boolean aiFailed;
	/** Cloudflare answers on these TLS ports too; some networks drop 443 only. */
	private static final int[] AI_PORTS = {8443, 2053, 2083, 2087, 2096, 443};
	private int aiPort;
	private float lastHealth = -1;
	private long attackerUntil;
	private String attackerName;
	private Player attackerRef;
	private volatile String quickAdvice;
	private long aiAskedAt;
	private String aiSent;
	private int ticker;
	private int nearbyPlayers;
	private int nearbyFriends;
	private UUID lastWorldPlayer;
	/** Players that have been closing in with a blade for a while: nearness alone is not a threat. */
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
		if (++ticker % 4 != 0) return;
		if (mc.player == null || mc.level == null) {
			warnings.clear();
			nearbyPlayers = 0;
			nearbyFriends = 0;
			lastWorldPlayer = null;
			return;
		}
		if (!mc.player.getUUID().equals(lastWorldPlayer)) {
			lastWorldPlayer = mc.player.getUUID();
			warnings.clear();
			aiText = "";
			THREATS.clear();
			lastHealth = -1;
			attackerUntil = 0;
			attackerName = null;
			attackerRef = null;
			quickAdvice = null;
			hitTimes.clear();
		}
		analyze();
	}

	private void analyze() {
		Player p = mc.player;
		List<Tip> found = new ArrayList<>();
		JsonObject state = new JsonObject();
		state.addProperty("hp", p.getHealth() / Math.max(1, p.getMaxHealth()));
		state.addProperty("food", p.getFoodData().getFoodLevel());
		state.addProperty("armor", p.getArmorValue());
		state.addProperty("fall", p.fallDistance);
		JsonArray effects = new JsonArray();
		if (p.getEffect(net.minecraft.world.effect.MobEffects.POISON) != null) effects.add("poison");
		if (p.getEffect(net.minecraft.world.effect.MobEffects.WITHER) != null) effects.add("wither");
		if (p.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS) != null) effects.add("weakness");
		state.add("effects", effects);
		JsonObject terrainState = new JsonObject();

		if (p.isInLava()) found.add(new Tip(t("lava"), RED, 0));
		else if (p.isOnFire()) found.add(new Tip(t("fire"), AMBER, 24));
		if (p.isUnderWater() && p.getAirSupply() < 120) found.add(new Tip(t("air"), RED, 2));
		if (p.fallDistance > 3.5f && p.getDeltaMovement().y < -0.35) {
			found.add(new Tip(I18n.get("zerovisual.hud.fighthelper.falling", Math.round(p.fallDistance)), AMBER, 6));
		}
		float health = p.getHealth() + p.getAbsorptionAmount();
		boolean damagedNow = p.hurtTime > 0 || (lastHealth >= 0 && health < lastHealth - 0.05f);
		lastHealth = health;
		long now0 = System.currentTimeMillis();
		if (damagedNow) hitTimes.add(now0);
		hitTimes.removeIf(time -> now0 - time > 5000);
		boolean combo = hitTimes.size() >= 3;
		Player exactAttacker = null;
		try {
			net.minecraft.world.damagesource.DamageSource source = p.getLastDamageSource();
			if (source != null && source.getEntity() instanceof Player attacker && attacker != p) exactAttacker = attacker;
		} catch (RuntimeException ignored) {
		}
		lastHealth = health;
		float max = Math.max(1, p.getMaxHealth());
		if (health <= max * 0.3f) found.add(new Tip(t("lowhealth"), RED, 10));
		if (p.getFoodData().getFoodLevel() <= 6) found.add(new Tip(t("hungry"), AMBER, 30));
		if (p.getEffect(net.minecraft.world.effect.MobEffects.WITHER) != null) found.add(new Tip(t("wither"), RED, 8));
		else if (p.getEffect(net.minecraft.world.effect.MobEffects.POISON) != null) found.add(new Tip(t("poison"), AMBER, 28));
		ItemStack hand = p.getMainHandItem();
		if (hand.isDamageableItem() && remaining(hand) < 0.08f) {
			found.add(new Tip(I18n.get("zerovisual.hud.fighthelper.breaking", hand.getHoverName().getString()), AMBER, 26));
		}
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack armor = p.getItemBySlot(slot);
			if (armor.isDamageableItem() && remaining(armor) < 0.06f) {
				found.add(new Tip(t("armor"), AMBER, 32));
				break;
			}
		}

		BlockPos feet = p.blockPosition();
		if (terrain.get()) {
			boolean lava = lavaNear(feet);
			boolean cliff = p.onGround() && p.getDeltaMovement().horizontalDistance() > 0.14 && cliffAhead(p, feet);
			terrainState.addProperty("lava", lava);
			terrainState.addProperty("cliff", cliff);
			if (lava) found.add(new Tip(t("lavanear"), AMBER, 14));
			if (cliff) found.add(new Tip(t("cliff"), AMBER, 18));
		}
		terrainState.addProperty("fire", p.isOnFire());
		terrainState.addProperty("water", p.isInWater());
		terrainState.add("lidar", lidar(p, feet));
		state.add("terrain", terrainState);

		JsonArray mobArray = new JsonArray();
		int arrows = 0;
		if (mobs.get()) {
			AABB box = p.getBoundingBox().inflate(16);
			List<Monster> hostile = mc.level.getEntitiesOfClass(Monster.class, box, LivingEntity::isAlive);
			int targeting = 0;
			Monster nearest = null;
			float nearestDist = Float.MAX_VALUE;
			for (Monster mob : hostile) {
				float dist = mob.distanceTo(p);
				if (dist < nearestDist) { nearestDist = dist; nearest = mob; }
				if (mob.getTarget() == p) targeting++;
				if (mobArray.size() < 8) {
					JsonObject m = new JsonObject();
					m.addProperty("type", BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).getPath());
					m.addProperty("dist", Math.round(dist));
					m.addProperty("targeting", mob.getTarget() == p);
					if (mob instanceof Creeper creeper && creeper.getSwellDir() > 0) m.addProperty("fuse", true);
					mobArray.add(m);
				}
			}
			if (nearest instanceof Creeper creeper) {
				if (creeper.getSwellDir() > 0) found.add(new Tip(t("creeperfuse"), RED, 1));
				else if (nearestDist <= 7 && creeper.getTarget() == p) found.add(new Tip(t("creeper"), RED, 5));
			}
			if (targeting >= 3) found.add(new Tip(I18n.get("zerovisual.hud.fighthelper.outnumbered", targeting), RED, 3));
			else if (targeting == 2) found.add(new Tip(t("two"), AMBER, 12));
			else if (targeting == 1 && nearest != null && !(nearest instanceof Creeper) && nearestDist <= 6) {
				found.add(new Tip(I18n.get("zerovisual.hud.fighthelper.attacked", nearest.getName().getString()), AMBER, 16));
			}
		}
		for (Arrow arrow : mc.level.getEntitiesOfClass(Arrow.class, p.getBoundingBox().inflate(12), a -> a.isAlive() && a.getOwner() != p)) {
			if (headingAt(arrow, p)) {
				if (arrows++ == 0) found.add(new Tip(t("arrow"), RED, 4));
			}
		}

		JsonArray playersJson = new JsonArray();
		nearbyPlayers = 0;
		nearbyFriends = 0;
		double maxDist = radius.getFloat();
		long nowMs = System.currentTimeMillis();
		THREATS.entrySet().removeIf(e -> nowMs - e.getValue().at > 5000);
		Player hostile = null;
		Player nearestFoe = null;
		Player bowAim = null;
		double nearestFoeDist = 99;
		for (Player other : mc.level.players()) {
			if (other == p || other.isSpectator()) continue;
			double dist = other.distanceTo(p);
			if (dist > maxDist) continue;
			boolean friend = Friends.isFriend(other.getScoreboardName());
			if (!friend && bowAim == null && dist <= 24) {
				String held = weapon(other.getMainHandItem());
				if (("bow".equals(held) || "trident".equals(held)) && other.isUsingItem() && lookingAt(other, p, 0.85)) bowAim = other;
			}

			if (damagedNow && !friend && dist < nearestFoeDist) {
				nearestFoeDist = dist;
				nearestFoe = other;
			}
			nearbyPlayers++;
			if (friend) nearbyFriends++;
			boolean danger = !friend && players.get() && trackThreat(other, p, dist, nowMs);
			if (danger && hostile == null) hostile = other;
			if (playersJson.size() < 12) {
				JsonObject o = new JsonObject();
				o.addProperty("d", Math.round(dist));
				o.addProperty("friend", friend);
				if (!friend) {
				if (danger) o.addProperty("danger", true);
					o.addProperty("ar", other.getArmorValue());
					String weapon = weapon(other.getMainHandItem());
					if (weapon != null) o.addProperty("wp", weapon);
					if (other.isSprinting()) o.addProperty("sp", true);
					if (lookingAt(other, p, 0.85)) o.addProperty("lk", true);
				}
				playersJson.add(o);
			}
		}
		if (damagedNow) {
			Player attacker = exactAttacker != null && exactAttacker.distanceTo(p) <= 16 ? exactAttacker : nearestFoe;
			if (attacker != null && (!Friends.isFriend(attacker.getScoreboardName()))) {
				attackerName = attacker.getScoreboardName();
				attackerRef = attacker;
				attackerUntil = nowMs + 4000;
			} else {
				attackerName = null;
				attackerRef = null;
				attackerUntil = nowMs + 2500;
			}
		}
		if (nowMs < attackerUntil) {
			if (combo) {
				found.add(new Tip(t("combo"), RED, 1));
			} else if (attackerName != null) {
				String dir = attackerRef != null ? attackDirection(p, attackerRef) : null;
				found.add(new Tip(dir != null
					? I18n.get("zerovisual.hud.fighthelper.attacking_dir", attackerName, t("dir_" + dir))
					: I18n.get("zerovisual.hud.fighthelper.attacking", attackerName), RED, 1));
			} else {
				found.add(new Tip(t("underattack"), RED, 1));
			}
			quickAdvice = quickAdvice(p);
		} else {
			quickAdvice = null;
			attackerRef = null;
		}
		if (bowAim != null) {
			found.add(new Tip(I18n.get("zerovisual.hud.fighthelper.aiming", bowAim.getScoreboardName()), AMBER, 20));
		}
		if (hostile != null) {
			found.add(new Tip(I18n.get("zerovisual.hud.fighthelper.threat", hostile.getScoreboardName()), RED, 15));
		}

		state.addProperty("players", nearbyPlayers - nearbyFriends);
		state.addProperty("friends", nearbyFriends);
		state.add("near", playersJson);
		if (attackerRef != null && nowMs < attackerUntil) {
			JsonObject attacker = new JsonObject();
			attacker.addProperty("hp", Math.round(attackerRef.getHealth()));
			attacker.addProperty("ar", attackerRef.getArmorValue());
			String heldWeapon = weapon(attackerRef.getMainHandItem());
			if (heldWeapon != null) attacker.addProperty("wp", heldWeapon);
			String dir = attackDirection(p, attackerRef);
			if (dir != null) attacker.addProperty("dir", dir);
			state.add("attacker", attacker);
		}
		state.addProperty("hit", damagedNow);
		state.addProperty("hits", hitTimes.size());
		state.addProperty("underAttack", nowMs < attackerUntil);
		state.addProperty("arrows", arrows);
		state.add("mobs", mobArray);
		state.add("inventory", inventory(p));

		found.sort(Comparator.comparingInt(Tip::priority));
		warnings.clear();
		for (int i = 0; i < Math.min(WARNINGS, found.size()); i++) warnings.add(found.get(i));
		maybeAskAi(state);
	}

	/**
	 * A player is hostile only when they keep closing the distance with a sword or axe and look at us
	 * for a while; armour, sprinting past or simply standing nearby never count.
	 */
	private static boolean trackThreat(Player other, Player self, double dist, long now) {
		UUID id = other.getUUID();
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
		boolean pressure = dist <= 8 && isBlade(other.getMainHandItem()) && (lookingAt(other, self, 0.7) || sprintingToward(other, self)) && dist < previous - 0.01;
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
	/** Where the attacker is relative to the way the player looks. */
	private static String attackDirection(Player self, Player attacker) {
		double dx = attacker.getX() - self.getX(), dz = attacker.getZ() - self.getZ();
		double len = Math.hypot(dx, dz);
		Vec3 look = self.getViewVector(1f);
		double lookLen = Math.hypot(look.x, look.z);
		if (len < 0.01 || lookLen < 0.01) return null;
		double nx = dx / len, nz = dz / len, ux = look.x / lookLen, uz = look.z / lookLen;
		double dot = nx * ux + nz * uz;
		if (dot > 0.5) return "front";
		if (dot < -0.5) return "behind";
		return ux * nz - uz * nx < 0 ? "left" : "right";
	}

	/** A quick local hint while the AI is still thinking. */
	private String quickAdvice(Player p) {
		float hp = p.getHealth() + p.getAbsorptionAmount();
		if (hp <= 10 && hasItem(p, "golden_apple")) return t("advice_gapple");
		ItemStack off = p.getItemBySlot(EquipmentSlot.OFFHAND);
		if (itemPath(off).equals("shield") && !p.isBlocking()) return t("advice_shield");
		if (hasItem(p, "ender_pearl")) return t("advice_pearl");
		return t("advice_run");
	}

	private static boolean hasItem(Player p, String id) {
		for (ItemStack stack : p.getInventory().getNonEquipmentItems()) {
			if (itemPath(stack).equals(id)) return true;
		}
		return itemPath(p.getItemBySlot(EquipmentSlot.OFFHAND)).equals(id);
	}

	private static String itemPath(ItemStack stack) {
		return stack.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
	}

	/** sword / axe / bow / trident, or null for anything else. */
	private static String weapon(ItemStack stack) {
		if (stack.isEmpty()) return null;
		String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
		if (id.endsWith("_sword")) return "sword";
		if (id.endsWith("_axe")) return "axe";
		if ("bow".equals(id) || "crossbow".equals(id)) return "bow";
		if ("trident".equals(id)) return "trident";
		return null;
	}

	private static boolean lookingAt(Player other, Player self, double minCos) {
		double dx = self.getX() - other.getX(), dz = self.getZ() - other.getZ();
		double len = Math.hypot(dx, dz);
		if (len < 0.01) return false;
		Vec3 look = other.getViewVector(1f);
		double lookLen = Math.hypot(look.x, look.z);
		return lookLen > 0.01 && (look.x * dx + look.z * dz) / (lookLen * len) > minCos;
	}

	private static boolean sprintingToward(Player other, Player self) {
		Vec3 v = other.getDeltaMovement();
		double dx = self.getX() - other.getX(), dz = self.getZ() - other.getZ();
		double len = Math.hypot(dx, dz);
		double speed = Math.hypot(v.x, v.z);
		if (len < 0.01 || speed < 0.08) return false;
		return other.isSprinting() && (v.x * dx + v.z * dz) / (speed * len) > 0.5;
	}


	private static JsonArray inventory(Player p) {
		JsonArray out = new JsonArray();
		for (ItemStack stack : p.getInventory().getNonEquipmentItems()) addStack(out, stack);
		addStack(out, p.getItemBySlot(EquipmentSlot.OFFHAND));
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			addStack(out, p.getItemBySlot(slot));
		}
		return out;
	}

	private static void addStack(JsonArray out, ItemStack stack) {
		if (stack == null || stack.isEmpty()) return;
		JsonObject o = new JsonObject();
		o.addProperty("n", BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath());
		if (stack.getCount() > 1) o.addProperty("c", stack.getCount());
		if (stack.isDamageableItem() && stack.getDamageValue() > 0 && stack.getMaxDamage() > 0) {
			o.addProperty("d", Math.round(100f * (1f - stack.getDamageValue() / (float) stack.getMaxDamage())));
		}
		out.add(o);
	}

	private JsonArray lidar(Player p, BlockPos feet) {
		JsonArray rays = new JsonArray();
		Vec3 eye = p.getEyePosition();
		for (int i = 0; i < 8; i++) {
			double angle = Math.PI * i / 4;
			double dx = Math.sin(angle), dz = -Math.cos(angle);
			Vec3 end = eye.add(dx * 10, 0, dz * 10);
			BlockHitResult hit = mc.level.clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
			int wall = hit.getType() == HitResult.Type.MISS ? 10 : (int) Math.round(Math.sqrt(eye.distanceToSqr(hit.getLocation())));
			int drop = 0;
			boolean lava = false, water = false, fire = false;
			for (int step = 2; step <= 8; step += 2) {
				BlockPos at = feet.offset((int) Math.round(dx * step), 0, (int) Math.round(dz * step));
				int ground = groundBelow(at, 16);
				if (ground < at.getY()) drop = Math.max(drop, at.getY() - ground);
				for (int dy = -1; dy <= 1; dy++) {
					BlockPos check = at.offset(0, dy, 0);
					if (mc.level.getFluidState(check).is(FluidTags.LAVA)) lava = true;
					if (mc.level.getFluidState(check).is(FluidTags.WATER)) water = true;
					if (mc.level.getBlockState(check).getBlock() == net.minecraft.world.level.block.Blocks.FIRE) fire = true;
				}
			}
			JsonObject ray = new JsonObject();
			ray.addProperty("a", i * 45);
			ray.addProperty("wall", wall);
			ray.addProperty("drop", Math.min(drop, 16));
			if (lava) ray.addProperty("lava", true);
			if (water) ray.addProperty("water", true);
			if (fire) ray.addProperty("fire", true);
			rays.add(ray);
		}
		return rays;
	}

	private int groundBelow(BlockPos at, int max) {
		for (int dy = 0; dy <= max; dy++) {
			BlockPos check = at.below(dy);
			if (!mc.level.getBlockState(check).getCollisionShape(mc.level, check).isEmpty()) return check.getY() + 1;
		}
		return at.getY() - max;
	}

	private void maybeAskAi(JsonObject state) {
		if (!ai.get()) return;
		long now = System.currentTimeMillis();
		boolean urgent = state.has("underAttack") && state.get("underAttack").getAsBoolean();
		if (urgent ? now - aiAskedAt < 1500 : now - aiAskedAt < AI_GAP_MS) return;
		state.addProperty("lang", mc.options.languageCode.startsWith("ru") ? "ru" : "en");
		String payload = state.toString();
		if (!urgent && payload.equals(aiSent) && now - aiReceivedAt < AI_FRESH_MS) return;
		String url = aiUrl(aiPort);
		if (url == null) return;
		aiAskedAt = now;
		aiSent = payload;
		HttpRequest request = HttpRequest.newBuilder(URI.create(url))
			.timeout(Duration.ofSeconds(6))
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(payload))
			.build();
		HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
			if (response.statusCode() != 200) {
				aiFailed = true;
				rotatePort(now);
				ZeroVisualClient.LOGGER.warn("FightHelper AI: HTTP {} from {}", response.statusCode(), url);
				return;
			}
			try {
				JsonArray array = JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonArray("tips");
				if (array.size() == 0) {
					aiText = t("calm");
					aiColor = GREEN;
				} else {
					JsonObject tip = array.get(0).getAsJsonObject();
					aiText = tip.get("text").getAsString();
					String level = tip.has("level") ? tip.get("level").getAsString() : "info";
					aiColor = "danger".equals(level) ? RED : "warn".equals(level) ? AMBER : BLUE;
				}
				aiReceivedAt = System.currentTimeMillis();
				aiFailed = false;
			} catch (RuntimeException e) {
				aiFailed = true;
				ZeroVisualClient.LOGGER.warn("FightHelper AI: bad response", e);
			}
		}).exceptionally(e -> {
			aiFailed = true;
			rotatePort(now);
			ZeroVisualClient.LOGGER.warn("FightHelper AI: request failed", e);
			return null;
		});
	}

	/** The advice URL on the current fallback port. */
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

	/** Moves to the next port and lets the next tick retry right away. */
	private void rotatePort(long now) {
		if (EmoteSync.RELAY_URL == null || !EmoteSync.RELAY_URL.contains("workers.dev")) return;
		aiPort = (aiPort + 1) % AI_PORTS.length;
		aiAskedAt = now + 1500 - AI_GAP_MS;
	}

	private static float remaining(ItemStack stack) {
		if (!stack.isDamageableItem() || stack.getMaxDamage() == 0) return 1;
		return 1f - stack.getDamageValue() / (float) stack.getMaxDamage();
	}

	private boolean lavaNear(BlockPos feet) {
		for (int dy = -2; dy <= 0; dy++) {
			for (Direction side : SIDES) {
				BlockPos pos = feet.offset(side.getStepX(), dy, side.getStepZ());
				if (mc.level.getFluidState(pos).is(FluidTags.LAVA)) return true;
			}
		}
		return false;
	}

	private boolean cliffAhead(Player p, BlockPos feet) {
		Vec3 velocity = p.getDeltaMovement();
		for (Direction side : SIDES) {
			if (velocity.x * side.getStepX() + velocity.z * side.getStepZ() <= 0.01) continue;
			BlockPos front = feet.relative(side);
			if (!mc.level.getBlockState(front).getCollisionShape(mc.level, front).isEmpty()) continue;
			boolean floor = false;
			for (int dy = 1; dy <= 4; dy++) {
				BlockPos below = front.below(dy);
				if (!mc.level.getBlockState(below).getCollisionShape(mc.level, below).isEmpty()) { floor = true; break; }
			}
			if (!floor) return true;
		}
		return false;
	}

	private static boolean headingAt(Arrow arrow, Player p) {
		Vec3 v = arrow.getDeltaMovement();
		if (v.lengthSqr() < 0.01) return false;
		Vec3 target = p.position().add(0, p.getBbHeight() * 0.5, 0);
		Vec3 to = target.subtract(arrow.position());
		if (to.dot(v) <= 0) return false;
		double t = to.dot(v) / v.lengthSqr();
		if (t > 12) return false;
		return arrow.position().add(v.scale(t)).distanceToSqr(target) < 2.25;
	}

	private static String t(String key) {
		return I18n.get("zerovisual.hud.fighthelper." + key);
	}

	@Override
	public void render(GuiGraphicsExtractor ctx, float tickDelta) {
		if (mc.player == null) return;
		String count = I18n.get("zerovisual.hud.fighthelper.count", nearbyPlayers) + (nearbyFriends > 0 ? " · " + I18n.get("zerovisual.hud.fighthelper.friends", nearbyFriends) : "");
		boolean quick = ai.get() && aiText.isEmpty() && quickAdvice != null;
		String aiLine = ai.get() ? (aiText.isEmpty() ? (quick ? quickAdvice : aiFailed ? t("unavailable") : t("thinking")) : aiText) : t("off");
		int aiLineColor = aiText.isEmpty() ? (quick ? AMBER : MUTED) : aiColor;
		List<Tip> rows = new ArrayList<>(warnings);
		if (rows.size() > WARNINGS) rows = rows.subList(0, WARNINGS);

		boolean danger = false;
		for (Tip tip : rows) if (tip.color() == RED) danger = true;
		String status = rows.isEmpty() ? t("status_calm") : danger ? t("status_danger") : t("status_warn");
		int statusColor = rows.isEmpty() ? GREEN : danger ? RED : AMBER;
		String title = "AI Fight helper";
		String aiLabel = quick ? t("advice_label") : t("ai_label");
		float titleW = Render2D.textWidth(title) + 6 + Render2D.textWidth(status);

		float w = Math.max(160, Math.max(titleW + 24, 24 + Render2D.textWidth(count)));
		for (Tip tip : rows) w = Math.max(w, 24 + Render2D.textWidth(tip.text()));
		w = Math.max(w, 34 + Render2D.textWidth(aiLabel) + 4 + Render2D.textWidth(aiLine));
		float h = 22 + (1 + rows.size() + 1) * ROW + 4;
		float[] pos = place(ctx, w, h);
		float x = pos[0], y = pos[1];

		Render2D.shadow(ctx, x, y + 3, w, h, 10, 16, 0x90000000);
		Render2D.rect(ctx, x, y, w, h, 10, 0xE6151322);
		Render2D.rect(ctx, x + 1, y + 1, w - 2, h - 2, 9, 0x22000000);
		gradientBorder(ctx, x, y, w, h, 10, System.currentTimeMillis() / 2200f);

		// left-aligned header: AI Fight helper + the state of the surroundings
		float headX = x + 17;
		Render2D.text(ctx, title, headX, y + 5, Theme.TEXT);
		Render2D.text(ctx, status, headX + Render2D.textWidth(title) + 6, y + 5, statusColor);
		Render2D.rect(ctx, x + 7, y + 17, w - 14, 1, 0.5f, 0x30FFFFFF);

		float ry = y + 21;
		Render2D.circle(ctx, x + 10, ry + 3.5f, 2f, Theme.accentLight());
		Render2D.text(ctx, count, x + 17, ry, Theme.TEXT);
		ry += ROW;
		for (Tip tip : rows) {
			Render2D.circle(ctx, x + 10, ry + 3.5f, 2f, tip.color());
			Render2D.text(ctx, tip.text(), x + 17, ry, Theme.TEXT_MUTED);
			ry += ROW;
		}
		Render2D.circle(ctx, x + 10, ry + 3.5f, 2f, aiLineColor);
		Render2D.text(ctx, aiLabel, x + 17, ry, Theme.TEXT_DIM);
		Render2D.text(ctx, aiLine, x + 17 + Render2D.textWidth(aiLabel) + 4, ry, aiLineColor);
	}
	private static void gradientBorder(GuiGraphicsExtractor ctx, float x, float y, float w, float h, float r, float phase) {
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

	private record Tip(String text, int color, int priority) {
	}
}
