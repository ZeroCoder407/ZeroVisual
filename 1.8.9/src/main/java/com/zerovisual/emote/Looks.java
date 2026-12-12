package com.zerovisual.emote;

import com.google.gson.JsonObject;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.impl.cosmetics.Halo;
import com.zerovisual.module.impl.cosmetics.Wings;
import com.zerovisual.module.impl.visuals.ChinaHat;

import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Which cosmetics a player with ZeroVisual wears. They travel through the same relay room as the emotes, so everybody
 * in the room sees the halo, the wings and the hat of the others as soon as they are turned on. No Minecraft classes here.
 */
public final class Looks {
	private static final long SEND_GAP_MS = 400;

	/** The shared part of a player's look; colours are ARGB. */
	public static final class Look {
		private final boolean halo;
		private final int haloColor;
		private final boolean wings;
		private final int wingStyle;
		private final boolean hat;
		private final int accent;

		public Look(boolean halo, int haloColor, boolean wings, int wingStyle, boolean hat, int accent) {
			this.halo = halo;
			this.haloColor = haloColor;
			this.wings = wings;
			this.wingStyle = wingStyle;
			this.hat = hat;
			this.accent = accent;
		}

		public boolean halo() {
			return halo;
		}

		public int haloColor() {
			return haloColor;
		}

		public boolean wings() {
			return wings;
		}

		public int wingStyle() {
			return wingStyle;
		}

		public boolean hat() {
			return hat;
		}

		public int accent() {
			return accent;
		}

		@Override
		public boolean equals(Object o) {
			if (this == o) return true;
			if (!(o instanceof Look)) return false;
			Look other = (Look) o;
			return halo == other.halo && haloColor == other.haloColor && wings == other.wings
				&& wingStyle == other.wingStyle && hat == other.hat && accent == other.accent;
		}

		@Override
		public int hashCode() {
			return Objects.hash(halo, haloColor, wings, wingStyle, hat, accent);
		}
	}

	private static final Map<UUID, Look> OTHERS = new ConcurrentHashMap<>();
	/** Sent while the player keeps the cosmetics private: others still see the badge, not the cosmetics. */
	private static final Look EMPTY = new Look(false, 0, false, 0, false, 0);
	private static Look sent;
	private static int sentGeneration = -1;
	private static long lastSend;
	private static boolean sentClear;

	private Looks() {
	}

	/** A "look" message from the relay (relay thread). No cos: the player takes the cosmetics off or leaves. */
	public static void receive(UUID player, JsonObject message) {
		if (!message.has("cos") || !message.get("cos").isJsonObject()) {
			OTHERS.remove(player);
			return;
		}
		JsonObject cos = message.getAsJsonObject("cos");
		try {
			OTHERS.put(player, new Look(
				cos.has("h") && cos.get("h").getAsBoolean(),
				cos.has("hc") ? (int) cos.get("hc").getAsLong() : 0,
				cos.has("w") && cos.get("w").getAsBoolean(),
				cos.has("ws") ? cos.get("ws").getAsInt() : 0,
				cos.has("c") && cos.get("c").getAsBoolean(),
				cos.has("a") ? (int) cos.get("a").getAsLong() : 0));
		} catch (RuntimeException ignored) {
			OTHERS.remove(player);
		}
	}

	public static Look of(UUID player) {
		return OTHERS.get(player);
	}

	/** True for everybody in the room with ZeroVisual: the name tag gets the small badge. */
	public static boolean known(UUID player) {
		return OTHERS.containsKey(player);
	}

	/** A new connection: the room tells again what the others wear. */
	public static void clearOthers() {
		OTHERS.clear();
	}

	/** Left the world: forget everything and send the look again after the next connection. */
	public static void clear() {
		OTHERS.clear();
		sent = null;
		sentGeneration = -1;
		sentClear = false;
	}

	/**
	 * Every game tick: tells the room about the own cosmetics when they change (and once after every reconnect).
	 *
	 * @param room  the relay room is open
	 * @param share the player allows others to see the cosmetics
	 */
	public static void tick(boolean room, boolean share) {
		if (!room) {
			sent = null;
			sentClear = false;
			return;
		}
		long now = System.currentTimeMillis();
		if (!share) {
			// not sharing: tell the room once that there is nothing to show, the badge goes with it
			if (!sentClear || EmoteSync.generation() != sentGeneration) {
				JsonObject clear = new JsonObject();
				clear.addProperty("t", "look");
				EmoteSync.sendRaw(clear.toString());
				sentClear = true;
				sent = null;
				sentGeneration = EmoteSync.generation();
				lastSend = now;
			}
			return;
		}
		sentClear = false;
		Look mine = own();
		boolean changed = !Objects.equals(mine, sent) || EmoteSync.generation() != sentGeneration;
		if (!changed || now - lastSend < SEND_GAP_MS) return;

		JsonObject message = new JsonObject();
		message.addProperty("t", "look");
		JsonObject cos = new JsonObject();
		cos.addProperty("h", mine.halo());
		cos.addProperty("hc", mine.haloColor());
		cos.addProperty("w", mine.wings());
		cos.addProperty("ws", mine.wingStyle());
		cos.addProperty("c", mine.hat());
		cos.addProperty("a", mine.accent());
		message.add("cos", cos);
		EmoteSync.sendRaw(message.toString());
		sent = mine;
		sentGeneration = EmoteSync.generation();
		lastSend = now;
	}

	private static Look own() {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return null;
		Halo halo = client.modules().get(Halo.class);
		Wings wings = client.modules().get(Wings.class);
		ChinaHat hat = client.modules().get(ChinaHat.class);
		return new Look(halo.isEnabled(), halo.colorForSelf(), wings.isEnabled(), wings.styleIndex(), hat.isEnabled(), Theme.accent());
	}
}
