package com.zerovisual.emote;

import com.google.gson.JsonObject;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** The cosmetics another player with ZeroVisual shares through the relay room. No Minecraft classes here. */
public final class Looks {
	/** The shared part of a player's look; colours are ARGB. */
	public record Look(boolean halo, int haloColor, boolean wings, int wingStyle, boolean hat, int accent) {
	}

	private static final Map<UUID, Look> OTHERS = new ConcurrentHashMap<>();

	private Looks() {
	}

	/** A "look" message from the relay; without cos the player takes the cosmetics off or leaves. */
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

	public static boolean known(UUID player) {
		return OTHERS.containsKey(player);
	}

	public static void clearOthers() {
		OTHERS.clear();
	}

	public static void clear() {
		OTHERS.clear();
	}
}
