package com.zerovisual.setting;

import com.google.gson.JsonElement;
import com.google.gson.JsonPrimitive;
import net.minecraft.client.Minecraft;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;

public class KeySetting extends Setting<Integer> {
	public interface Binding {
		KeyBinding get();
	}

	private final Binding binding;

	public KeySetting(String name, Binding binding) {
		super(name, 0);
		this.binding = binding;
	}

	@Override
	public Integer get() {
		KeyBinding b = binding.get();
		return b != null ? b.getKeyCode() : 0;
	}

	@Override
	public void set(Integer code) {
		KeyBinding b = binding.get();
		if (b == null) return;
		Minecraft.getMinecraft().gameSettings.setOptionKeyBinding(b, code);
		KeyBinding.resetKeyBindingArrayAndHash();
		Minecraft.getMinecraft().gameSettings.saveOptions();
	}

	public void setKey(int code) {
		set(code);
	}

	@Override
	public void reset() {
		KeyBinding b = binding.get();
		if (b != null) setKey(b.getKeyCodeDefault());
	}

	public String displayName() {
		int code = get();
		return code == 0 ? "None" : GameSettings.getKeyDisplayString(code);
	}

	@Override
	public JsonElement toJson() {
		return new JsonPrimitive(get());
	}

	@Override
	public void fromJson(JsonElement json) {

	}
}
