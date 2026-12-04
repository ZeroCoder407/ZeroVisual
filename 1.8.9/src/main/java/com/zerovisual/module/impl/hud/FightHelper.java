package com.zerovisual.module.impl.hud;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import com.zerovisual.emote.EmoteSync;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.HudModule;
import com.zerovisual.render.DrawContext;
import com.zerovisual.render.Render2D;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.NumberSetting;
import com.zerovisual.util.Lang;
import net.minecraft.block.material.Material;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityMob;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.item.ItemStack;
import net.minecraft.potion.Potion;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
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
	private static final EnumFacing[] SIDES = {EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST, EnumFacing.EAST};

	public final NumberSetting lines = add(new NumberSetting("Max lines", 3, 1, 5, 1));
	public final BooleanSetting mobs = add(new BooleanSetting("Mob warnings", true));
	public final BooleanSetting terrain = add(new BooleanSetting("Terrain warnings", true));
	public final BooleanSetting players = add(new BooleanSetting("Player radar", true));
	public final BooleanSetting ai = add(new BooleanSetting("AI advice", true));

	private static final long AI_GAP_MS = 6000;
	private static final long AI_FRESH_MS = 10000;

	private final List<Tip> tips = new ArrayList<Tip>();
	private volatile List<Tip> aiTips = Collections.emptyList();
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
		if (mc.thePlayer == null || mc.theWorld == null) {
			tips.clear();
			lastWorldPlayer = null;
			return;
		}
		if (!mc.thePlayer.getUniqueID().equals(lastWorldPlayer)) {
			lastWorldPlayer = mc.thePlayer.getUniqueID();
			tips.clear();
		}
		analyze();
	}

	private void analyze() {
		EntityPlayer p = mc.thePlayer;
		List<Tip> found = new ArrayList<Tip>();
		JsonObject state = new JsonObject();
		state.addProperty("hp", p.getHealth() / Math.max(1, p.getMaxHealth()));
		state.addProperty("food", p.getFoodStats().getFoodLevel());
		state.addProperty("armor", p.getTotalArmorValue());
		state.addProperty("fall", p.fallDistance);
		JsonArray effects = new JsonArray();
		if (p.isPotionActive(Potion.poison)) effects.add(new JsonPrimitive("poison"));
		if (p.isPotionActive(Potion.wither)) effects.add(new JsonPrimitive("wither"));
		if (p.isPotionActive(Potion.moveSlowdown)) effects.add(new JsonPrimitive("slowness"));
		if (p.isPotionActive(Potion.weakness)) effects.add(new JsonPrimitive("weakness"));
		state.add("effects", effects);
		JsonObject terrainState = new JsonObject();

		boolean lava = mc.theWorld.getBlockState(new BlockPos(p.posX, p.posY, p.posZ)).getBlock().getMaterial() == Material.lava;
		if (lava) {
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
		float max = Math.max(1, p.getMaxHealth());
		if (health <= max * 0.3f) {
			found.add(new Tip(t("lowhealth"), RED, 10));
		}
		if (p.getFoodStats().getFoodLevel() <= 6) {
			found.add(new Tip(t("hungry"), AMBER, 30));
		}
		if (p.isPotionActive(Potion.poison)) {
			found.add(new Tip(t("poison"), AMBER, 28));
		} else if (p.isPotionActive(Potion.wither)) {
			found.add(new Tip(t("wither"), RED, 8));
		}
		if (p.isPotionActive(Potion.moveSlowdown)) {
			found.add(new Tip(t("slowness"), MUTED, 70));
		}

		ItemStack hand = p.getHeldItem();
		if (hand != null && hand.isItemStackDamageable() && remaining(hand) < 0.08f) {
			found.add(new Tip(Lang.get("zerovisual.hud.fighthelper.breaking", hand.getDisplayName()), AMBER, 26));
		}
		for (int slot = 3; slot >= 0; slot--) {
			ItemStack armor = p.getCurrentArmor(slot);
			if (armor != null && armor.isItemStackDamageable() && remaining(armor) < 0.06f) {
				found.add(new Tip(t("armor"), AMBER, 32));
				break;
			}
		}

		if (terrain.get()) {
			BlockPos feet = p.getPosition();
			boolean lavaNear = lavaNear(feet);
			double speed = MathHelper.sqrt_double(p.motionX * p.motionX + p.motionZ * p.motionZ);
			boolean cliff = p.onGround && speed > 0.14 && cliffAhead(p, feet);
			terrainState.addProperty("lava", lavaNear);
			terrainState.addProperty("cliff", cliff);
			if (lavaNear) found.add(new Tip(t("lavanear"), AMBER, 14));
			if (cliff) found.add(new Tip(t("cliff"), AMBER, 18));
		}
		terrainState.addProperty("fire", p.isBurning());
		terrainState.addProperty("water", p.isInWater());
		state.add("terrain", terrainState);

		JsonArray mobArray = new JsonArray();
		int arrowCount = 0;
		if (mobs.get()) {
			AxisAlignedBB box = p.getEntityBoundingBox().expand(16, 16, 16);
			List<EntityMob> hostile = mc.theWorld.getEntitiesWithinAABB(EntityMob.class, box);
			int targeting = 0;
			EntityMob nearest = null;
			float nearestDist = Float.MAX_VALUE;
			for (EntityMob mob : hostile) {
				float dist = (float) Math.sqrt(mob.getDistanceSqToEntity(p));
				if (dist < nearestDist) {
					nearestDist = dist;
					nearest = mob;
				}
				if (mob.getAttackTarget() == p) targeting++;
				if (mobArray.size() < 8) {
					JsonObject m = new JsonObject();
					m.addProperty("type", mob.getClass().getSimpleName().replace("Entity", "").toLowerCase());
					m.addProperty("dist", Math.round(dist));
					m.addProperty("targeting", mob.getAttackTarget() == p);
					if (mob instanceof EntityCreeper && ((EntityCreeper) mob).getCreeperState() > 0) m.addProperty("fuse", true);
					mobArray.add(m);
				}
			}
			if (nearest instanceof EntityCreeper) {
				EntityCreeper creeper = (EntityCreeper) nearest;
				if (creeper.getCreeperState() > 0) {
					found.add(new Tip(t("creeperfuse"), RED, 1));
				} else if (nearestDist <= 7 && creeper.getAttackTarget() == p) {
					found.add(new Tip(t("creeper"), RED, 5));
				}
			}
			if (targeting >= 3) {
				found.add(new Tip(Lang.get("zerovisual.hud.fighthelper.outnumbered", targeting), RED, 3));
			} else if (targeting == 2) {
				found.add(new Tip(t("two"), AMBER, 12));
			} else if (targeting == 1 && nearest != null && !(nearest instanceof EntityCreeper) && nearestDist <= 6) {
				found.add(new Tip(Lang.get("zerovisual.hud.fighthelper.attacked", nearest.getDisplayName().getFormattedText()), AMBER, 16));
			}
			long dayTime = mc.theWorld.getWorldTime() % 24000L;
			if (dayTime >= 13000 && dayTime < 23000 && hostile.isEmpty() && p.posY < 60) {
				found.add(new Tip(t("night"), MUTED, 80));
			}
		}

		List<EntityArrow> arrows = mc.theWorld.getEntitiesWithinAABB(EntityArrow.class, p.getEntityBoundingBox().expand(12, 12, 12));
		for (EntityArrow arrow : arrows) {
			if (arrow.isEntityAlive() && arrow.shootingEntity != p && headingAt(arrow, p)) {
				if (arrowCount++ == 0) found.add(new Tip(t("arrow"), RED, 4));
			}
		}

		int nearby = 0;
		for (Object entry : mc.theWorld.playerEntities) {
			EntityPlayer other = (EntityPlayer) entry;
			if (other != p && !other.isSpectator() && other.getDistanceSqToEntity(p) <= 24 * 24) nearby++;
		}
		if (players.get() && nearby > 0) {
			found.add(new Tip(nearby == 1 ? t("player1") : Lang.get("zerovisual.hud.fighthelper.players", nearby), nearby > 2 ? AMBER : MUTED, 50));
		}
		long dayTime = mc.theWorld.getWorldTime() % 24000L;
		boolean night = dayTime >= 13000 && dayTime < 23000;
		state.addProperty("players", nearby);
		state.addProperty("arrows", arrowCount);
		state.addProperty("night", night);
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
		state.addProperty("lang", "ru".equals(mc.gameSettings.language) ? "ru" : "en");
		final String payload = state.toString();
		if (payload.equals(aiSent) && now - aiAskedAt < AI_FRESH_MS) return;
		String base = EmoteSync.RELAY_URL;
		if (base == null || base.isEmpty()) return;
		final String url = base.replace("wss://", "https://").replace("ws://", "http://") + "/ai/advice";
		aiAskedAt = now;
		aiSent = payload;
		Thread thread = new Thread(new Runnable() {
			@Override
			public void run() {
				HttpURLConnection connection = null;
				try {
					connection = (HttpURLConnection) new URL(url).openConnection();
					connection.setConnectTimeout(5000);
					connection.setReadTimeout(6000);
					connection.setRequestMethod("POST");
					connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
					connection.setDoOutput(true);
					connection.getOutputStream().write(payload.getBytes(StandardCharsets.UTF_8));
					if (connection.getResponseCode() != 200) return;
					StringBuilder text = new StringBuilder();
					BufferedReader reader = new BufferedReader(new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8));
					String line;
					while ((line = reader.readLine()) != null) text.append(line);
					reader.close();
					JsonArray array = new JsonParser().parse(text.toString()).getAsJsonObject().getAsJsonArray("tips");
					List<Tip> parsed = new ArrayList<Tip>();
					for (int i = 0; i < array.size() && parsed.size() < 3; i++) {
						JsonObject tip = array.get(i).getAsJsonObject();
						String message = tip.get("text").getAsString();
						if (message == null || message.isEmpty()) continue;
						String level = tip.has("level") ? tip.get("level").getAsString() : "info";
						int color = "danger".equals(level) ? RED : "warn".equals(level) ? AMBER : BLUE;
						parsed.add(new Tip(message, color, i));
					}
					aiTips = parsed;
					aiReceivedAt = System.currentTimeMillis();
				} catch (Exception ignored) {
					// no answer: the local tips stay
				} finally {
					if (connection != null) connection.disconnect();
				}
			}
		}, "ZeroVisual AI");
		thread.setDaemon(true);
		thread.start();
	}

	private static float remaining(ItemStack stack) {
		if (!stack.isItemStackDamageable() || stack.getMaxDamage() == 0) return 1;
		return 1f - stack.getItemDamage() / (float) stack.getMaxDamage();
	}

	private boolean lavaNear(BlockPos feet) {
		for (int dy = -2; dy <= 0; dy++) {
			for (EnumFacing side : SIDES) {
				BlockPos pos = feet.add(side.getFrontOffsetX(), dy, side.getFrontOffsetZ());
				if (mc.theWorld.getBlockState(pos).getBlock().getMaterial() == Material.lava) return true;
			}
		}
		return false;
	}

	/** Moving towards a drop with no floor within four blocks. */
	private boolean cliffAhead(EntityPlayer p, BlockPos feet) {
		for (EnumFacing side : SIDES) {
			if (p.motionX * side.getFrontOffsetX() + p.motionZ * side.getFrontOffsetZ() <= 0.01) continue;
			BlockPos front = feet.add(side.getFrontOffsetX(), 0, side.getFrontOffsetZ());
			if (mc.theWorld.getBlockState(front).getBlock().getMaterial().isSolid()) continue;
			boolean floor = false;
			for (int dy = 1; dy <= 4; dy++) {
				BlockPos below = front.add(0, -dy, 0);
				if (mc.theWorld.getBlockState(below).getBlock().getMaterial().isSolid()) {
					floor = true;
					break;
				}
			}
			if (!floor) return true;
		}
		return false;
	}

	/** The arrow is on its way to the player (closest approach within a couple of blocks). */
	private static boolean headingAt(EntityArrow arrow, EntityPlayer p) {
		double vx = arrow.motionX, vy = arrow.motionY, vz = arrow.motionZ;
		if (vx * vx + vy * vy + vz * vz < 0.01) return false;
		double tx = p.posX, ty = p.posY + p.height * 0.5, tz = p.posZ;
		double dx = tx - arrow.posX, dy = ty - arrow.posY, dz = tz - arrow.posZ;
		double dot = dx * vx + dy * vy + dz * vz;
		if (dot <= 0) return false;
		double t = dot / (vx * vx + vy * vy + vz * vz);
		if (t > 12) return false;
		double cx = arrow.posX + vx * t - tx, cy = arrow.posY + vy * t - ty, cz = arrow.posZ + vz * t - tz;
		return cx * cx + cy * cy + cz * cz < 2.25;
	}

	private static String t(String key) {
		return Lang.get("zerovisual.hud.fighthelper." + key);
	}

	@Override
	public void render(DrawContext ctx, float tickDelta) {
		if (mc.thePlayer == null) return;
		boolean editing = isEditing();
		if (tips.isEmpty() && !editing) return;

		List<Tip> rows = tips;
		List<Tip> fromAi = aiTips;
		if (!fromAi.isEmpty() && System.currentTimeMillis() - aiReceivedAt < AI_FRESH_MS) {
			rows = new ArrayList<Tip>(fromAi);
			int limit = lines.getInt();
			while (rows.size() > limit) rows.remove(rows.size() - 1);
		}
		if (rows.isEmpty() && !editing) return;
		if (rows.isEmpty()) rows.add(new Tip(t("clear"), MUTED, 0));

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

	private static final class Tip {
		private final String text;
		private final int color;
		private final int priority;

		private Tip(String text, int color, int priority) {
			this.text = text;
			this.color = color;
			this.priority = priority;
		}

		private String text() {
			return text;
		}

		private int color() {
			return color;
		}

		private int priority() {
			return priority;
		}
	}
}
