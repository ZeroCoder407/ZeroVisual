package com.zerovisual.module;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.hud.Notifications;
import com.zerovisual.setting.Setting;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.language.I18n;

public abstract class Module {
	protected static final Minecraft mc = Minecraft.getInstance();

	private final String name;
	private final String description;
	private final Category category;
	private final List<Setting<?>> settings = new ArrayList<>();
	private boolean enabled;
	private ModuleManager owner;

	final void attach(ModuleManager manager) {
		owner = manager;
	}
	private int key = InputConstants.UNKNOWN.getValue();

	protected Module(String name, String description, Category category) {
		this.name = name;
		this.description = description;
		this.category = category;
	}

	protected <S extends Setting<?>> S add(S setting) {
		settings.add(setting);
		return setting;
	}

	public void toggle() {
		setEnabled(!enabled);
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client != null) client.modules().get(Notifications.class).onToggle(this);
	}

	public boolean isToggleable() {
		return true;
	}

	public void onKeyPressed() {
		toggle();
	}

	public void setEnabled(boolean enabled) {
		if (this.enabled == enabled) return;
		this.enabled = enabled;
		if (owner != null) owner.invalidateActive();
		if (enabled) onEnable();
		else onDisable();
	}

	protected void onEnable() {
	}

	protected void onDisable() {
	}

	public void onTick() {
	}

	public boolean isEnabled() {
		return enabled;
	}

	public String getName() {
		return name;
	}

	public String getDescription() {
		String key = "zerovisual.module." + name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "") + ".desc";
		return net.minecraft.locale.Language.getInstance().has(key) ? I18n.get(key) : description;
	}

	public Category getCategory() {
		return category;
	}

	public List<Setting<?>> getSettings() {
		return Collections.unmodifiableList(settings);
	}

	public int getKey() {
		return key;
	}

	public void setKey(int key) {
		this.key = key;
	}
}
