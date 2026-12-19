package com.zerovisual.module.impl.utilities;

import com.zerovisual.gui.ClickGuiScreen;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.ColorSetting;
import com.zerovisual.setting.ModeSetting;
import org.lwjgl.input.Keyboard;

import java.util.Locale;

public class ClickGui extends Module {
	public final ColorSetting accent = add(new ColorSetting("Accent", 0xFF8B5CF6));
	public final ModeSetting font = add(new ModeSetting("Font", "Inter", "Minecraft", "Inter", "Montserrat", "Rubik", "Nunito", "Comfortaa"));
	public final BooleanSetting blur = add(new BooleanSetting("Blur", true));

	public ClickGui() {
		super("ClickGUI", "Client menu and its look", Category.UTILITIES);
		setKey(Keyboard.KEY_RSHIFT);
	}

	public String getFontName() {
		if (font.is("Minecraft")) return null;
		return font.get().toLowerCase(Locale.ROOT);
	}

	@Override
	public boolean isToggleable() {
		return false;
	}

	@Override
	public void onKeyPressed() {

		mc.addScheduledTask(() -> {
			if (mc.currentScreen == null) mc.displayGuiScreen(new ClickGuiScreen(null));
		});
	}
}
