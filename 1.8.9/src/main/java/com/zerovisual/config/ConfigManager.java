package com.zerovisual.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.gui.ClickGuiScreen;
import com.zerovisual.module.HudModule;
import com.zerovisual.module.Module;
import com.zerovisual.module.ModuleManager;
import com.zerovisual.setting.Setting;
import net.minecraft.client.Minecraft;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

public class ConfigManager {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private final Path file = new java.io.File(Minecraft.getMinecraft().mcDataDir, "config").toPath().resolve("zerovisual.json");
	private final ModuleManager modules;

	private boolean saveBlocked;

	public ConfigManager(ModuleManager modules) {
		this.modules = modules;
	}

	public void load() {
		if (!Files.exists(file)) return;
		try {
			applySafely(new JsonParser().parse(read(file)).getAsJsonObject());
			saveBlocked = false;
		} catch (Exception e) {
			saveBlocked = !backupUnreadable();
			ZeroVisualClient.LOGGER.error("Config load failed; recovery requires a successful backup", e);
		}
	}

	private boolean backupUnreadable() {
		try {
			Path backup = Files.createTempFile(file.getParent(), "zerovisual-unreadable-", ".json");
			Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
			return true;
		} catch (IOException failure) {
			ZeroVisualClient.LOGGER.error("Could not back up unreadable config; autosave blocked", failure);
			return false;
		}
	}

	private Path profilesDir() {
		return file.resolveSibling("zerovisual").resolve("profiles");
	}

	public static boolean isValidProfileName(String name) {
		return name.matches("[\\p{L}0-9 _-]{1,24}");
	}

	public List<String> listProfiles() {
		List<String> names = new ArrayList<String>();
		if (!Files.isDirectory(profilesDir())) return names;
		try (Stream<Path> files = Files.list(profilesDir())) {
			files.filter(p -> p.getFileName().toString().endsWith(".json"))
				.map(p -> p.getFileName().toString().replaceFirst("\\.json$", ""))
				.sorted(String.CASE_INSENSITIVE_ORDER)
				.forEach(names::add);
		} catch (IOException e) {
			ZeroVisualClient.LOGGER.error("Failed to list profiles", e);
		}
		return names;
	}

	public boolean saveProfile(String name) {
		if (!isValidProfileName(name)) return false;
		try {
			Files.createDirectories(profilesDir());
			ConfigFiles.write(profilesDir().resolve(name + ".json"), GSON.toJson(serialize()));
			return true;
		} catch (IOException e) {
			ZeroVisualClient.LOGGER.error("Failed to save profile " + name, e);
			return false;
		}
	}

	public boolean loadProfile(String name) {
		if (!isValidProfileName(name)) return false;
		Path path = profilesDir().resolve(name + ".json");
		if (!isValidProfileName(name) || !Files.exists(path)) return false;
		JsonObject previous = serialize();
		try {
			applySafely(new JsonParser().parse(read(path)).getAsJsonObject());
			if (saveBlocked && Files.exists(file)) {

				Path backup = Files.createTempFile(file.getParent(), "zerovisual-unreadable-", ".json");
				Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
			}
			ConfigFiles.write(file, GSON.toJson(serialize()));
			saveBlocked = false;
			return true;
		} catch (Exception e) {
			restore(previous, e);
			ZeroVisualClient.LOGGER.error("Failed to load profile " + name, e);
			return false;
		}
	}

	public void deleteProfile(String name) {
		if (!isValidProfileName(name)) return;
		try {
			Files.deleteIfExists(profilesDir().resolve(name + ".json"));
		} catch (IOException e) {
			ZeroVisualClient.LOGGER.error("Failed to delete profile " + name, e);
		}
	}

	private static final boolean LEGACY_KEYS = true;
	private JsonObject imported;

	private void apply(JsonObject root) {
		JsonObject moduleData = root.getAsJsonObject("modules");
		if (moduleData == null && !root.has("gui")) throw new IllegalArgumentException("Missing profile data");
		imported = moduleData;
		if (moduleData != null) {
			ProfileKeys.normalize(root, moduleData, LEGACY_KEYS);
			for (Module module : modules.getModules()) {
				JsonObject data = moduleData.getAsJsonObject(module.getName());
				if (data != null) loadModule(module, data);
			}
		}

		JsonObject gui = root.getAsJsonObject("gui");
		if (gui != null) {
			for (java.util.Map.Entry<String, JsonElement> entry : gui.entrySet()) {
				if (!entry.getValue().isJsonObject()) continue;
				JsonObject panel = entry.getValue().getAsJsonObject();
				if (panel.has("x")) coordinate(panel, "x");
				if (panel.has("y")) coordinate(panel, "y");
			}
			com.zerovisual.gui.ClickGuiScreen.resetLayout();
			com.zerovisual.gui.ClickGuiScreen.loadLayout(gui);
		}
	}

	private static float coordinate(JsonObject position, String axis) {
		float value = position.get(axis).getAsFloat();
		if (!Float.isFinite(value)) throw new IllegalArgumentException("Invalid layout coordinate: " + axis);
		return value;
	}

	private void loadModule(Module module, JsonObject data) {
		if (data.has("key")) module.setKey(ProfileKeys.decode(data.get("key").getAsInt(), LEGACY_KEYS, module.getName()));

		JsonObject settings = data.getAsJsonObject("settings");
		if (settings != null) {
			for (Setting<?> setting : module.getSettings()) {
				JsonElement value = settings.get(setting.getName());
				if (value != null) setting.fromJson(value);
			}
		}

		if (module instanceof HudModule && data.has("hud")) {
			HudModule hud = (HudModule) module;
			JsonObject pos = data.getAsJsonObject("hud");
			hud.setHudPosition(coordinate(pos, "x"), coordinate(pos, "y"));
		} else if (module instanceof HudModule) {

			((HudModule) module).resetPosition();
		}

		if (data.has("enabled")) module.setEnabled(data.get("enabled").getAsBoolean());
	}

	public void save() {
		if (saveBlocked) return;
		try {
			ConfigFiles.write(file, GSON.toJson(serialize()));
		} catch (IOException e) {
			ZeroVisualClient.LOGGER.error("Failed to save config", e);
		}
	}

	private void applySafely(JsonObject root) {
		JsonObject previous = serialize();
		try {
			apply(root);
		} catch (RuntimeException invalid) {
			restore(previous, invalid);
			throw invalid;
		}
	}

	private void restore(JsonObject previous, Exception failure) {
		try {
			for (Module module : modules.getModules()) {
				if (module instanceof HudModule) ((HudModule) module).resetPosition();
			}
			com.zerovisual.gui.ClickGuiScreen.resetLayout();
			apply(previous);
		} catch (RuntimeException rollback) {
			saveBlocked = true;
			failure.addSuppressed(rollback);
		}
	}

	private static String read(Path path) throws IOException {
		return new String(Files.readAllBytes(path), StandardCharsets.UTF_8);
	}

	private static void write(Path path, String text) throws IOException {
		Files.write(path, text.getBytes(StandardCharsets.UTF_8));
	}

	private JsonObject serialize() {
		JsonObject root = new JsonObject();

		JsonObject moduleData = new JsonObject();
		for (Module module : modules.getModules()) {
			JsonObject data = new JsonObject();
			data.addProperty("enabled", module.isEnabled());
			int key = ProfileKeys.encode(module.getKey(), LEGACY_KEYS);
			JsonObject previous = imported == null ? null : imported.getAsJsonObject(module.getName());
			if (previous != null && previous.has("key")) {
				int original = previous.get("key").getAsInt();
				if (original > 0 && ProfileKeys.decode(original, LEGACY_KEYS, module.getName()) == module.getKey()) key = original;
			}
			data.addProperty("key", key);
			JsonObject settings = new JsonObject();
			for (Setting<?> setting : module.getSettings()) {
				settings.add(setting.getName(), setting.toJson());
			}
			if (previous != null) ProfileKeys.keepMissing(previous.getAsJsonObject("settings"), settings);
			data.add("settings", settings);
			if (module instanceof HudModule && ((HudModule) module).hasCustomPosition()) {
				HudModule hud = (HudModule) module;
				JsonObject pos = new JsonObject();
				pos.addProperty("x", hud.getHudX());
				pos.addProperty("y", hud.getHudY());
				data.add("hud", pos);
			}
			moduleData.add(module.getName(), data);
		}
		ProfileKeys.keepMissing(imported, moduleData);
		root.addProperty("keyFormat", "glfw");
		root.add("modules", moduleData);
		root.add("gui", ClickGuiScreen.saveLayout());
		return root;
	}
}
