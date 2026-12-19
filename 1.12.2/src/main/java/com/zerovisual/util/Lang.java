package com.zerovisual.util;

import net.minecraft.client.resources.I18n;

public final class Lang {
	private Lang() {
	}

	public static String get(String key, Object... args) {
		return I18n.format(key, args);
	}

	public static boolean has(String key) {
		return !I18n.format(key).equals(key);
	}

	public static String orElse(String key, String fallback, Object... args) {
		return has(key) ? get(key, args) : String.format(fallback, args);
	}
}
