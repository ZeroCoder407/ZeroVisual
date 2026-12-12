package com.zerovisual.friend;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zerovisual.ZeroVisualClient;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Players marked as friends: they are never counted as threats by FightHelper and get a badge in their name tag.
 * Managed with the chat commands {@code .friends add <name>}, {@code .friends remove <name>}, {@code .friends list}.
 */
public final class FriendManager {
	public static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{3,16}");
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
	private static final Path FILE = new java.io.File(Minecraft.getMinecraft().mcDataDir, "config/zerovisual/friends.json").toPath();
	private static final List<String> FRIENDS = new ArrayList<>();
	private static boolean loaded;

	private FriendManager() {
	}

	public static void load() {
		if (loaded) return;
		loaded = true;
		if (!Files.exists(FILE)) return;
		try {
			JsonObject root = new JsonParser().parse(new String(Files.readAllBytes(FILE), StandardCharsets.UTF_8)).getAsJsonObject();
			for (JsonElement e : root.getAsJsonArray("friends")) {
				String name = e.getAsString();
				if (NAME.matcher(name).matches() && !contains(name)) FRIENDS.add(name);
			}
		} catch (Exception e) {
			ZeroVisualClient.LOGGER.error("Failed to load friends", e);
		}
	}

	public static boolean isFriend(String name) {
		if (name == null) return false;
		load();
		for (String friend : FRIENDS) if (friend.equalsIgnoreCase(name)) return true;
		return false;
	}

	public static boolean contains(String name) {
		for (String friend : FRIENDS) if (friend.equalsIgnoreCase(name)) return true;
		return false;
	}

	public static List<String> list() {
		load();
		return Collections.unmodifiableList(FRIENDS);
	}

	public static boolean add(String name) {
		if (name == null || !NAME.matcher(name).matches() || contains(name)) return false;
		FRIENDS.add(name);
		save();
		return true;
	}

	public static boolean remove(String name) {
		load();
		for (int i = 0; i < FRIENDS.size(); i++) {
			if (FRIENDS.get(i).equalsIgnoreCase(name)) {
				FRIENDS.remove(i);
				save();
				return true;
			}
		}
		return false;
	}

	public static void clear() {
		FRIENDS.clear();
		save();
	}

	private static void save() {
		JsonObject root = new JsonObject();
		JsonArray array = new JsonArray();
		for (String friend : FRIENDS) array.add(new com.google.gson.JsonPrimitive(friend));
		root.add("friends", array);
		try {
			Files.createDirectories(FILE.getParent());
			Files.write(FILE, GSON.toJson(root).getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			ZeroVisualClient.LOGGER.error("Failed to save friends", e);
		}
	}

	/** Handles a .friends command; returns the answer for the notification, or null when it is not one. */
	public static String command(String message) {
		if (!message.startsWith(".friends")) return null;
		String[] parts = message.trim().split("\\s+");
		if (parts.length == 1 || "list".equalsIgnoreCase(parts[1])) {
			List<String> list = list();
			return list.isEmpty() ? "Friends: nobody yet" : "Friends: " + String.join(", ", list);
		}
		if ("clear".equalsIgnoreCase(parts[1])) {
			clear();
			return "Friends cleared";
		}
		if (parts.length < 3) return "Usage: .friends add|remove <name>";
		String name = parts[2];
		if ("add".equalsIgnoreCase(parts[1])) {
			if (!NAME.matcher(name).matches()) return "Invalid name";
			return add(name) ? "Added " + name : name + " is already a friend";
		}
		if ("remove".equalsIgnoreCase(parts[1])) {
			return remove(name) ? "Removed " + name : name + " is not a friend";
		}
		return "Usage: .friends add|remove <name>";
	}
}
