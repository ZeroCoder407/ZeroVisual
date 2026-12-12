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
import com.zerovisual.render.DrawContext;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.registry.Registry;
import net.minecraft.tag.FluidTags;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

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

/**
 * A compact situation table: how many players are around, the real warnings, and one line from the AI.
 * Advice only - it never moves, attacks or uses anything for the player.
 */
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
	PlayerEntity attackerRef;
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
		if (mc.player == null || mc.world == null) {
			warnings.clear();
			nearbyPlayers = 0;
			nearbyFriends = 0;
			lastWorldPlayer = null;
			return;
		}
		if (!mc.player.getUuid().equals(lastWorldPlayer)) {
			lastWorldPlayer = mc.player.getUuid();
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
		PlayerEntity p = mc.player;
		List<Tip> found = new ArrayList<>();
		JsonObject state = new JsonObject();
		state.addProperty("hp", p.getHealth() / Math.max(1, p.getMaxHealth()));
		state.addProperty("food", p.getHungerManager().getFoodLevel());
		state.addProperty("armor", p.getArmor());
		state.addProperty("fall", p.fallDistance);
		JsonArray effects = new JsonArray();
		if (p.getStatusEffect(net.minecraft.entity.effect.StatusEffects.POISON) != null) effects.add("poison");
		if (p.getStatusEffect(net.minecraft.entity.effect.StatusEffects.WITHER) != null) effects.add("wither");
		if (p.getStatusEffect(net.minecraft.entity.effect.StatusEffects.WEAKNESS) != null) effects.add("weakness");
		state.add("effects", effects);
		JsonObject terrainState = new JsonObject();

		if (p.isInLava()) {
			found.add(new Tip(t("lava"), RED, 0));
		} else if (p.isOnFire()) {
			found.add(new Tip(t("fire"), AMBER, 24));
		}
		if (p.isSubmergedInWater() && p.getAir() < 120) {
			found.add(new Tip(t("air"), RED, 2));
		}
		if (p.fallDistance > 3.5f && p.getVelocity().y < -0.35) {
			found.add(new Tip(I18n.translate("zerovisual.hud.fighthelper.falling", Math.round(p.fallDistance)), AMBER, 6));
		}
		float health = p.getHealth() + p.getAbsorptionAmount();
		boolean damagedNow = p.hurtTime > 0 || (lastHealth >= 0 && health < lastHealth - 0.05f);
		lastHealth = health;
		long now0 = System.currentTimeMillis();
		if (damagedNow) hitTimes.add(now0);
		hitTimes.removeIf(time -> now0 - time > 5000);
		boolean combo = hitTimes.size() >= 3;
		PlayerEntity exactAttacker = null;
		try {
			net.minecraft.entity.damage.DamageSource source = p.getRecentDamageSource();
			if (source != null && source.getAttacker() instanceof PlayerEntity attacker && attacker != p) exactAttacker = attacker;
		} catch (RuntimeException ignored) {
		}
		lastHealth = health;
		float max = Math.max(1, p.getMaxHealth());
		if (health <= max * 0.3f) found.add(new Tip(t("lowhealth"), RED, 10));
		if (p.getHungerManager().getFoodLevel() <= 6) found.add(new Tip(t("hungry"), AMBER, 30));
		if (p.getStatusEffect(net.minecraft.entity.effect.StatusEffects.WITHER) != null) {
			found.add(new Tip(t("wither"), RED, 8));
		} else if (p.getStatusEffect(net.minecraft.entity.effect.StatusEffects.POISON) != null) {
			found.add(new Tip(t("poison"), AMBER, 28));
		}
		ItemStack hand = p.getMainHandStack();
		if (hand.isDamageable() && remaining(hand) < 0.08f) {
			found.add(new Tip(I18n.translate("zerovisual.hud.fighthelper.breaking", hand.getName().getString()), AMBER, 26));
		}
		for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
			ItemStack armor = p.getEquippedStack(slot);
			if (armor.isDamageable() && remaining(armor) < 0.06f) {
				found.add(new Tip(t("armor"), AMBER, 32));
				break;
			}
		}

		BlockPos feet = p.getBlockPos();
		if (terrain.get()) {
			boolean lava = lavaNear(feet);
			boolean cliff = p.isOnGround() && Math.hypot(p.getVelocity().x, p.getVelocity().z) > 0.14 && cliffAhead(p, feet);
			terrainState.addProperty("lava", lava);
			terrainState.addProperty("cliff", cliff);
			if (lava) found.add(new Tip(t("lavanear"), AMBER, 14));
			if (cliff) found.add(new Tip(t("cliff"), AMBER, 18));
		}
		terrainState.addProperty("fire", p.isOnFire());
		terrainState.addProperty("water", p.isTouchingWater());
		terrainState.add("lidar", lidar(p, feet));
		state.add("terrain", terrainState);

		JsonArray mobArray = new JsonArray();
		int arrows = 0;
		if (mobs.get()) {
			Box box = p.getBoundingBox().expand(16);
			List<HostileEntity> hostile = mc.world.getEntitiesByClass(HostileEntity.class, box, LivingEntity::isAlive);
			int targeting = 0;
			HostileEntity nearest = null;
			float nearestDist = Float.MAX_VALUE;
			for (HostileEntity mob : hostile) {
				float dist = mob.distanceTo(p);
				if (dist < nearestDist) {
					nearestDist = dist;
					nearest = mob;
				}
				if (mob.getTarget() == p) targeting++;
				if (mobArray.size() < 8) {
					JsonObject m = new JsonObject();
					m.addProperty("type", Registry.ENTITY_TYPE.getId(mob.getType()).getPath());
					m.addProperty("dist", Math.round(dist));
					m.addProperty("targeting", mob.getTarget() == p);
					if (mob instanceof CreeperEntity creeper && creeper.getFuseSpeed() > 0) m.addProperty("fuse", true);
					mobArray.add(m);
				}
			}
			if (nearest instanceof CreeperEntity creeper) {
				if (creeper.getFuseSpeed() > 0) found.add(new Tip(t("creeperfuse"), RED, 1));
				else if (nearestDist <= 7 && creeper.getTarget() == p) found.add(new Tip(t("creeper"), RED, 5));
			}
			if (targeting >= 3) found.add(new Tip(I18n.translate("zerovisual.hud.fighthelper.outnumbered", targeting), RED, 3));
			else if (targeting == 2) found.add(new Tip(t("two"), AMBER, 12));
			else if (targeting == 1 && nearest != null && !(nearest instanceof CreeperEntity) && nearestDist <= 6) {
				found.add(new Tip(I18n.translate("zerovisual.hud.fighthelper.attacked", nearest.getType().getName().getString()), AMBER, 16));
			}
		}
		for (ArrowEntity arrow : mc.world.getEntitiesByClass(ArrowEntity.class, p.getBoundingBox().expand(12), a -> a.isAlive() && a.getOwner() != p)) {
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
		PlayerEntity hostile = null;
		PlayerEntity nearestFoe = null;
		PlayerEntity bowAim = null;
		double nearestFoeDist = 99;
		for (PlayerEntity other : mc.world.getPlayers()) {
			if (other == p || other.isSpectator()) continue;
			double dist = other.distanceTo(p);
			if (dist > maxDist) continue;
			boolean friend = isFriend(other);
			if (!friend && bowAim == null && dist <= 24) {
				String held = weapon(other.getMainHandStack());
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
					o.addProperty("ar", other.getArmor());
					String weapon = weapon(other.getMainHandStack());
					if (weapon != null) o.addProperty("wp", weapon);
					if (other.isSprinting()) o.addProperty("sp", true);
					if (lookingAt(other, p, 0.85)) o.addProperty("lk", true);
				}
				playersJson.add(o);
			}
		}
		if (damagedNow) {
			PlayerEntity attacker = exactAttacker != null && exactAttacker.distanceTo(p) <= 16 ? exactAttacker : nearestFoe;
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
					? I18n.translate("zerovisual.hud.fighthelper.attacking_dir", attackerName, t("dir_" + dir))
					: I18n.translate("zerovisual.hud.fighthelper.attacking", attackerName), RED, 1));
			} else {
				found.add(new Tip(t("underattack"), RED, 1));
			}
			quickAdvice = quickAdvice(p);
		} else {
			quickAdvice = null;
			attackerRef = null;
		}
		if (bowAim != null) {
			found.add(new Tip(I18n.translate("zerovisual.hud.fighthelper.aiming", bowAim.getGameProfile().getName()), AMBER, 20));
		}
		if (hostile != null) {
			found.add(new Tip(I18n.translate("zerovisual.hud.fighthelper.threat", hostile.getGameProfile().getName()), RED, 15));
		}

		state.addProperty("players", nearbyPlayers - nearbyFriends);
		state.addProperty("friends", nearbyFriends);
		state.add("near", playersJson);
		if (attackerRef != null && nowMs < attackerUntil) {
			JsonObject attacker = new JsonObject();
			attacker.addProperty("hp", Math.round(attackerRef.getHealth()));
			attacker.addProperty("ar", attackerRef.getArmor());
			String heldWeapon = weapon(attackerRef.getMainHandStack());
			if (heldWeapon != null) attacker.addProperty("wp", heldWeapon);
			String dir = attackDirection(p, attackerRef);
			if (dir != null) attacker.addProperty("dir", dir);
			state.add("attacker", attacker);
		}
		state.addProperty("hit", damagedNow);
		state.addProperty("hits", hitTimes.size());
		state.addProperty("underAttack", nowMs < attackerUntil);
		state.addProperty("arrows", arrows);
		state.addProperty("night", mc.world.isNight());
		state.add("mobs", mobArray);
		state.add("inventory", inventory(p));

		found.sort(Comparator.comparingInt(Tip::priority));
		warnings.clear();
		for (int i = 0; i < Math.min(WARNINGS, found.size()); i++) warnings.add(found.get(i));
		maybeAskAi(state);
	}

	/** The whole inventory as short ids and counts; durability only for damaged gear. */
	/**
	 * A player is hostile only when they keep closing the distance with a sword or axe and look at us
	 * for a while; armour, sprinting past or simply standing nearby never count.
	 */
	private static boolean trackThreat(PlayerEntity other, PlayerEntity self, double dist, long now) {
		UUID id = other.getUuid();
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
		boolean pressure = dist <= 8 && isBlade(other.getMainHandStack()) && (lookingAt(other, self, 0.7) || sprintingToward(other, self)) && dist < previous - 0.01;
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
	private static String attackDirection(PlayerEntity self, PlayerEntity attacker) {
		double dx = attacker.getX() - self.getX(), dz = attacker.getZ() - self.getZ();
		double len = Math.hypot(dx, dz);
		Vec3d look = self.getRotationVec(1f);
		double lookLen = Math.hypot(look.x, look.z);
		if (len < 0.01 || lookLen < 0.01) return null;
		double nx = dx / len, nz = dz / len, ux = look.x / lookLen, uz = look.z / lookLen;
		double dot = nx * ux + nz * uz;
		if (dot > 0.5) return "front";
		if (dot < -0.5) return "behind";
		return ux * nz - uz * nx < 0 ? "left" : "right";
	}

	/** A quick local hint while the AI is still thinking. */
	private String quickAdvice(PlayerEntity p) {
		float hp = p.getHealth() + p.getAbsorptionAmount();
		if (hp <= 10 && hasItem(p, "golden_apple")) return t("advice_gapple");
		if (itemPath(p.getOffHandStack()).equals("shield") && !p.isBlocking()) return t("advice_shield");
		if (hasItem(p, "ender_pearl")) return t("advice_pearl");
		return t("advice_run");
	}

	private static boolean hasItem(PlayerEntity p, String id) {
		for (ItemStack stack : p.inventory.main) {
			if (itemPath(stack).equals(id)) return true;
		}
		return itemPath(p.getOffHandStack()).equals(id);
	}

	private static String itemPath(ItemStack stack) {
		return stack.isEmpty() ? "" : Registry.ITEM.getId(stack.getItem()).getPath();
	}

	/** sword / axe / bow / trident, or null for anything else. */
	private static String weapon(ItemStack stack) {
		if (stack.isEmpty()) return null;
		String id = Registry.ITEM.getId(stack.getItem()).getPath();
		if (id.endsWith("_sword")) return "sword";
		if (id.endsWith("_axe")) return "axe";
		if ("bow".equals(id) || "crossbow".equals(id)) return "bow";
		if ("trident".equals(id)) return "trident";
		return null;
	}

	private static boolean lookingAt(PlayerEntity other, PlayerEntity self, double minCos) {
		double dx = self.getX() - other.getX(), dz = self.getZ() - other.getZ();
		double len = Math.hypot(dx, dz);
		if (len < 0.01) return false;
		Vec3d look = other.getRotationVec(1f);
		double lookLen = Math.hypot(look.x, look.z);
		return lookLen > 0.01 && (look.x * dx + look.z * dz) / (lookLen * len) > minCos;
	}

	private static boolean sprintingToward(PlayerEntity other, PlayerEntity self) {
		Vec3d v = other.getVelocity();
		double dx = self.getX() - other.getX(), dz = self.getZ() - other.getZ();
		double len = Math.hypot(dx, dz);
		double speed = Math.hypot(v.x, v.z);
		if (len < 0.01 || speed < 0.08) return false;
		return other.isSprinting() && (v.x * dx + v.z * dz) / (speed * len) > 0.5;
	}


	private static JsonArray inventory(PlayerEntity p) {
		JsonArray out = new JsonArray();
		addStacks(out, p.inventory.main);
		addStacks(out, p.inventory.armor);
		addStacks(out, p.inventory.offHand);
		return out;
	}

	private static void addStacks(JsonArray out, Iterable<ItemStack> stacks) {
		for (ItemStack stack : stacks) {
			if (stack == null || stack.isEmpty()) continue;
			JsonObject o = new JsonObject();
			o.addProperty("n", Registry.ITEM.getId(stack.getItem()).getPath());
			if (stack.getCount() > 1) o.addProperty("c", stack.getCount());
			if (stack.isDamageable() && stack.getDamage() > 0 && stack.getMaxDamage() > 0) {
				o.addProperty("d", Math.round(100f * (1f - stack.getDamage() / (float) stack.getMaxDamage())));
			}
			out.add(o);
		}
	}

	/** A coarse 2D lidar: eight directions, wall distance, drop and hazards along each ray. */
	private JsonArray lidar(PlayerEntity p, BlockPos feet) {
		JsonArray rays = new JsonArray();
		Vec3d eye = p.getPos().add(0, p.getStandingEyeHeight(), 0);
		for (int i = 0; i < 8; i++) {
			double angle = Math.PI * i / 4;
			double dx = Math.sin(angle), dz = -Math.cos(angle);
			Vec3d end = eye.add(dx * 10, 0, dz * 10);
			BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, end, RaycastContext.ShapeType.COLLIDER,
				RaycastContext.FluidHandling.NONE, p));
			int wall = hit.getType() == HitResult.Type.MISS ? 10 : (int) Math.round(Math.sqrt(eye.squaredDistanceTo(hit.getPos())));
			int drop = 0;
			boolean lava = false, water = false, fire = false;
			for (int step = 2; step <= 8; step += 2) {
				BlockPos at = feet.add((int) Math.round(dx * step), 0, (int) Math.round(dz * step));
				int ground = groundBelow(at, 16);
				if (ground < at.getY()) drop = Math.max(drop, at.getY() - ground);
				for (int dy = -1; dy <= 1; dy++) {
					BlockPos check = at.add(0, dy, 0);
					if (mc.world.getFluidState(check).isIn(FluidTags.LAVA)) lava = true;
					if (mc.world.getFluidState(check).isIn(FluidTags.WATER)) water = true;
					if (mc.world.getBlockState(check).getBlock() == net.minecraft.block.Blocks.FIRE) fire = true;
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
			BlockPos check = at.down(dy);
			if (!mc.world.getBlockState(check).getCollisionShape(mc.world, check).isEmpty()) return check.getY() + 1;
		}
		return at.getY() - max;
	}

	private static boolean isFriend(PlayerEntity player) {
		return Friends.isFriend(player.getGameProfile().getName());
	}

	private void maybeAskAi(JsonObject state) {
		if (!ai.get()) return;
		long now = System.currentTimeMillis();
		boolean urgent = state.has("underAttack") && state.get("underAttack").getAsBoolean();
		if (urgent ? now - aiAskedAt < 1500 : now - aiAskedAt < AI_GAP_MS) return;
		state.addProperty("lang", mc.options.language.startsWith("ru") ? "ru" : "en");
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
				JsonArray array = new JsonParser().parse(response.body()).getAsJsonObject().getAsJsonArray("tips");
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
		if (!stack.isDamageable() || stack.getMaxDamage() == 0) return 1;
		return 1f - stack.getDamage() / (float) stack.getMaxDamage();
	}

	private boolean lavaNear(BlockPos feet) {
		for (int dy = -2; dy <= 0; dy++) {
			for (Direction side : SIDES) {
				BlockPos pos = feet.add(side.getOffsetX(), dy, side.getOffsetZ());
				if (mc.world.getFluidState(pos).isIn(FluidTags.LAVA)) return true;
			}
		}
		return false;
	}

	private boolean cliffAhead(PlayerEntity p, BlockPos feet) {
		Vec3d velocity = p.getVelocity();
		for (Direction side : SIDES) {
			if (velocity.x * side.getOffsetX() + velocity.z * side.getOffsetZ() <= 0.01) continue;
			BlockPos front = feet.offset(side);
			if (!mc.world.getBlockState(front).getCollisionShape(mc.world, front).isEmpty()) continue;
			boolean floor = false;
			for (int dy = 1; dy <= 4; dy++) {
				BlockPos below = front.down(dy);
				if (!mc.world.getBlockState(below).getCollisionShape(mc.world, below).isEmpty()) {
					floor = true;
					break;
				}
			}
			if (!floor) return true;
		}
		return false;
	}

	private static boolean headingAt(ArrowEntity arrow, PlayerEntity p) {
		Vec3d v = arrow.getVelocity();
		if (v.lengthSquared() < 0.01) return false;
		Vec3d target = p.getPos().add(0, p.getHeight() * 0.5, 0);
		Vec3d to = target.subtract(arrow.getPos());
		if (to.dotProduct(v) <= 0) return false;
		double t = to.dotProduct(v) / v.lengthSquared();
		if (t > 12) return false;
		return arrow.getPos().add(v.multiply(t)).squaredDistanceTo(target) < 2.25;
	}

	private static String t(String key) {
		return I18n.translate("zerovisual.hud.fighthelper." + key);
	}

	@Override
	public void render(DrawContext ctx, float tickDelta) {
		if (mc.player == null) return;
		String count = I18n.translate("zerovisual.hud.fighthelper.count", nearbyPlayers) + (nearbyFriends > 0 ? " · " + I18n.translate("zerovisual.hud.fighthelper.friends", nearbyFriends) : "");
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

	private record Tip(String text, int color, int priority) {
	}
}
