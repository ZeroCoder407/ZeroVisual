package com.zerovisual.module.impl.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zerovisual.emote.EmoteSync;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.HudModule;
import com.zerovisual.render.Render2D;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.NumberSetting;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.resource.language.I18n;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.CreeperEntity;
import net.minecraft.entity.mob.HostileEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ArrowEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/**
 * Reads the situation around the player and shows short advice: threats, health, hunger, terrain.
 * Advice only - it never moves, attacks or uses anything for the player.
 */
public class FightHelper extends HudModule {
	private static final int RED = 0xFFF43F5E;
	private static final int AMBER = 0xFFFACC15;
	private static final int BLUE = 0xFF60A5FA;
	private static final int MUTED = 0xFF9A9AAD;
	private static final int ROW = 12;
	private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

	public final NumberSetting lines = add(new NumberSetting("Max lines", 3, 1, 5, 1));
	public final BooleanSetting mobs = add(new BooleanSetting("Mob warnings", true));
	public final BooleanSetting terrain = add(new BooleanSetting("Terrain warnings", true));
	public final BooleanSetting players = add(new BooleanSetting("Player radar", true));
	public final BooleanSetting ai = add(new BooleanSetting("AI advice", true));

	private static final long AI_GAP_MS = 6000;
	private static final long AI_FRESH_MS = 10000;
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

	private final List<Tip> tips = new ArrayList<>();
	private volatile List<Tip> aiTips = List.of();
	private volatile long aiReceivedAt;
	private long aiAskedAt;
	private String aiSent;
	private int ticker;
	private UUID lastWorldPlayer;

	public FightHelper() {
		super("Fight helper", "Reads the fight around you and gives advice, without playing for you");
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
			tips.clear();
			lastWorldPlayer = null;
			return;
		}
		if (!mc.player.getUuid().equals(lastWorldPlayer)) {
			lastWorldPlayer = mc.player.getUuid();
			tips.clear();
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
		if (p.getStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS) != null) effects.add("slowness");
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
		float max = Math.max(1, p.getMaxHealth());
		if (health <= max * 0.3f) {
			found.add(new Tip(t("lowhealth"), RED, 10));
		}
		if (p.getHungerManager().getFoodLevel() <= 6) {
			found.add(new Tip(t("hungry"), AMBER, 30));
		}
		if (p.getStatusEffect(net.minecraft.entity.effect.StatusEffects.POISON) != null) {
			found.add(new Tip(t("poison"), AMBER, 28));
		} else if (p.getStatusEffect(net.minecraft.entity.effect.StatusEffects.WITHER) != null) {
			found.add(new Tip(t("wither"), RED, 8));
		}
		if (p.getStatusEffect(net.minecraft.entity.effect.StatusEffects.SLOWNESS) != null) {
			found.add(new Tip(t("slowness"), MUTED, 70));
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

		if (terrain.get()) {
			BlockPos feet = p.getBlockPos();
			boolean lava = lavaNear(feet);
			boolean cliff = p.isOnGround() && p.getVelocity().horizontalLength() > 0.14 && cliffAhead(p, feet);
			terrainState.addProperty("lava", lava);
			terrainState.addProperty("cliff", cliff);
			if (lava) found.add(new Tip(t("lavanear"), AMBER, 14));
			if (cliff) found.add(new Tip(t("cliff"), AMBER, 18));
		}
		terrainState.addProperty("fire", p.isOnFire());
		terrainState.addProperty("water", p.isTouchingWater());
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
					m.addProperty("type", mob.getType().getUntranslatedName().replace("minecraft:", ""));
					m.addProperty("dist", Math.round(dist));
					m.addProperty("targeting", mob.getTarget() == p);
					if (mob instanceof CreeperEntity creeper && creeper.getFuseSpeed() > 0) m.addProperty("fuse", true);
					mobArray.add(m);
				}
			}
			if (nearest instanceof CreeperEntity creeper) {
				if (creeper.getFuseSpeed() > 0) {
					found.add(new Tip(t("creeperfuse"), RED, 1));
				} else if (nearestDist <= 7 && creeper.getTarget() == p) {
					found.add(new Tip(t("creeper"), RED, 5));
				}
			}
			if (targeting >= 3) {
				found.add(new Tip(I18n.translate("zerovisual.hud.fighthelper.outnumbered", targeting), RED, 3));
			} else if (targeting == 2) {
				found.add(new Tip(t("two"), AMBER, 12));
			} else if (targeting == 1 && nearest != null && !(nearest instanceof CreeperEntity) && nearestDist <= 6) {
				found.add(new Tip(I18n.translate("zerovisual.hud.fighthelper.attacked", nearest.getType().getName().getString()), AMBER, 16));
			}
			if (targeting > 0 && nearestDist > 3.5f && nearestDist < 9 && p.getAttackCooldownProgress(0) > 0.9f && p.isOnGround()) {
				found.add(new Tip(t("crit"), BLUE, 60));
			}
			if (mc.world.isNight() && hostile.isEmpty() && p.getBlockPos().getY() < 60) {
				found.add(new Tip(t("night"), MUTED, 80));
			}
		}

		for (ArrowEntity arrow : mc.world.getEntitiesByClass(ArrowEntity.class, p.getBoundingBox().expand(12), a -> a.isAlive() && a.getOwner() != p)) {
			if (headingAt(arrow, p)) {
				if (arrows++ == 0) found.add(new Tip(t("arrow"), RED, 4));
			}
		}

		int nearby = 0;
		for (PlayerEntity other : mc.world.getPlayers()) {
			if (other != p && !other.isSpectator() && other.distanceTo(p) <= 24) nearby++;
		}
		if (players.get() && nearby > 0) {
			found.add(new Tip(nearby == 1 ? t("player1") : I18n.translate("zerovisual.hud.fighthelper.players", nearby), nearby > 2 ? AMBER : MUTED, 50));
		}
		state.addProperty("players", nearby);
		state.addProperty("arrows", arrows);
		state.addProperty("night", mc.world.isNight());
		state.add("mobs", mobArray);

		found.sort(Comparator.comparingInt(Tip::priority));
		tips.clear();
		int limit = lines.getInt();
		for (int i = 0; i < Math.min(limit, found.size()); i++) tips.add(found.get(i));
		maybeAskAi(state, found);
	}

	/** Asks the relay for advice; the Groq key stays on the relay. The local tips stay until the answer comes. */
	private void maybeAskAi(JsonObject state, List<Tip> local) {
		if (!ai.get() || local.isEmpty()) return;
		long now = System.currentTimeMillis();
		if (!aiTips.isEmpty() && now - aiReceivedAt < AI_FRESH_MS) return;
		if (now - aiAskedAt < AI_GAP_MS) return;
		state.addProperty("lang", mc.options.language.startsWith("ru") ? "ru" : "en");
		String payload = state.toString();
		if (payload.equals(aiSent) && now - aiAskedAt < AI_FRESH_MS) return;
		String base = EmoteSync.RELAY_URL;
		if (base == null || base.isEmpty()) return;
		String url = base.replace("wss://", "https://").replace("ws://", "http://") + "/ai/advice";
		aiAskedAt = now;
		aiSent = payload;
		HttpRequest request = HttpRequest.newBuilder(URI.create(url))
			.timeout(Duration.ofSeconds(6))
			.header("Content-Type", "application/json")
			.POST(HttpRequest.BodyPublishers.ofString(payload))
			.build();
		HTTP.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenAccept(response -> {
			if (response.statusCode() != 200) return;
			try {
				JsonArray array = JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonArray("tips");
				List<Tip> parsed = new ArrayList<>();
				for (int i = 0; i < array.size() && parsed.size() < 3; i++) {
					JsonObject tip = array.get(i).getAsJsonObject();
					String text = tip.get("text").getAsString();
					if (text == null || text.isEmpty()) continue;
					String level = tip.has("level") ? tip.get("level").getAsString() : "info";
					int color = "danger".equals(level) ? RED : "warn".equals(level) ? AMBER : BLUE;
					parsed.add(new Tip(text, color, i));
				}
				aiTips = parsed;
				aiReceivedAt = System.currentTimeMillis();
			} catch (RuntimeException ignored) {
				// a malformed answer changes nothing: the local tips stay
			}
		}).exceptionally(e -> null);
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

	/** Moving towards a drop with no floor within four blocks. */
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

	/** The arrow is on its way to the player (closest approach within a couple of blocks). */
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
		boolean editing = isEditing();
		List<Tip> rows = tips;
		List<Tip> fromAi = aiTips;
		if (!fromAi.isEmpty() && System.currentTimeMillis() - aiReceivedAt < AI_FRESH_MS) {
			rows = new ArrayList<>(fromAi);
			int limit = lines.getInt();
			while (rows.size() > limit) rows.remove(rows.size() - 1);
		}
		if (rows.isEmpty() && !editing) return;
		if (rows.isEmpty()) rows = List.of(new Tip(t("clear"), MUTED, 0));

		float titleW = Render2D.textWidth("Fight helper") + 22;
		float w = Math.max(112, titleW);
		for (Tip tip : rows) w = Math.max(w, 24 + Render2D.textWidth(tip.text()));
		float h = 20 + rows.size() * ROW + 4;
		float[] pos = place(ctx, w, h);
		float x = pos[0], y = pos[1];

		Theme.card(ctx, x, y, w, h);
		Render2D.circle(ctx, x + 10, y + 9, 2.5f, Theme.accent());
		Render2D.text(ctx, "Fight helper", x + 17, y + 5, Theme.TEXT);
		float chipX = x + 17 + Render2D.textWidth("Fight helper") + 5;
		Render2D.rect(ctx, chipX, y + 4.5f, 13, 8, 2.5f, Theme.accent());
		Render2D.scaledText(ctx, "AI", chipX + 3.1f, y + 5.2f, 0.62f, 0xFFFFFFFF);
		Render2D.rect(ctx, x + 6, y + 17, w - 12, 1, 0.5f, 0x20FFFFFF);

		float ry = y + 21;
		for (Tip tip : rows) {
			Render2D.circle(ctx, x + 10, ry + 3.5f, 2f, tip.color());
			Render2D.text(ctx, tip.text(), x + 17, ry, Theme.TEXT_MUTED);
			ry += ROW;
		}
	}

	private record Tip(String text, int color, int priority) {
	}
}
