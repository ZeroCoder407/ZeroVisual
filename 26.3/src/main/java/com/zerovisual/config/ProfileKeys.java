package com.zerovisual.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map;

final class ProfileKeys {
	private static final int[] GLFW = new int[256];
	private static final int[] LWJGL = new int[349];
	static {
		row(1, 256,49,50,51,52,53,54,55,56,57,48,45,61,259,258);
		row(16, 81,87,69,82,84,89,85,73,79,80,91,93,257,341);
		row(30, 65,83,68,70,71,72,74,75,76,59,39,96,340,92);
		row(44, 90,88,67,86,66,78,77,44,46,47,344,332,342,32,280);
		row(59, 290,291,292,293,294,295,296,297,298,299,282,281);
		row(71, 327,328,329,333,324,325,326,334,321,322,323,320,330);
		row(86, 161,300,301);
		row(100, 302,303,304,305,306,307);
		row(113,308);
		row(141,336);
		row(156,335,345);
		row(181,331);
		row(183,283,346);
		row(197,284);
		row(199,268,265,266);
		row(203,263);
		row(205,262);
		row(207,269,264,267,260,261);
		row(219,343,347,348);
	}

	private static void row(int scan, int... keys) {
		for (int key : keys) {
			GLFW[scan] = key;
			LWJGL[key] = scan++;
		}
	}

	private static boolean legacy(JsonObject root, JsonObject modules, boolean localLegacy) {
		if (root.has("keyFormat")) return "lwjgl2".equals(root.get("keyFormat").getAsString());
		boolean zero = false, minus = false;
		for (Map.Entry<String, JsonElement> entry : modules.entrySet()) {
			if (!entry.getValue().isJsonObject()) continue;
			JsonElement key = entry.getValue().getAsJsonObject().get("key");
			if (key == null || !key.isJsonPrimitive()) continue;
			int code = key.getAsInt();
			if (code >= 256) return false;
			zero |= code == 0;
			minus |= code == -1;
		}
		if (zero != minus) return zero;
		JsonObject zoom = modules.getAsJsonObject("Zoom");
		if (zoom != null && zoom.has("settings")) {
			JsonElement key = zoom.getAsJsonObject("settings").get("Key");
			if (key != null && key.isJsonPrimitive()) return key.getAsJsonPrimitive().isNumber();
		}
		JsonObject menu = modules.getAsJsonObject("ClickGUI");
		if (menu != null && menu.has("key") && menu.get("key").getAsInt() == 54) return true;
		return localLegacy;
	}

	static void normalize(JsonObject root, JsonObject modules, boolean localLegacy) {
		boolean fromLegacy = legacy(root, modules, localLegacy);
		for (Map.Entry<String, JsonElement> entry : modules.entrySet()) {
			if (!entry.getValue().isJsonObject()) continue;
			JsonObject data = entry.getValue().getAsJsonObject();
			if (!data.has("key")) continue;
			int key = data.get("key").getAsInt();
			data.addProperty("key", encode(key, fromLegacy));
		}
	}

	static int encode(int key, boolean legacy) {
		if (key <= 0) return -1;
		if (!legacy) return key;
		if (key >= GLFW.length) return -1;

		return GLFW[key] == 0 ? 1000 + key : GLFW[key];
	}

	static int decode(int key, boolean legacy, String module) {
		int result;
		if (legacy) {
			result = key > 1000 && key < 1256 ? key - 1000 : key > 0 && key < LWJGL.length ? LWJGL[key] : 0;
		} else {
			result = key > 0 && key < LWJGL.length && (LWJGL[key] != 0 || key == 162 || (key >= 309 && key <= 314)) ? key : -1;
		}
		if (result <= 0 && "ClickGUI".equalsIgnoreCase(module)) return legacy ? 54 : 344;
		return result;
	}

	static void keepMissing(JsonObject original, JsonObject current) {
		if (original == null) return;
		for (Map.Entry<String, JsonElement> entry : original.entrySet()) {
			if (!current.has(entry.getKey())) current.add(entry.getKey(), entry.getValue());
		}
	}
}
