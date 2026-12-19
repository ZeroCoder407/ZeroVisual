package com.zerovisual.module.impl.utilities;

import com.zerovisual.gui.ClickGuiScreen;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.ColorSetting;
import com.zerovisual.setting.ModeSetting;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public class ClickGui extends Module {
	public final ColorSetting accent = add(new ColorSetting("Accent", 0xFF8B5CF6));
	public final ModeSetting font = add(new ModeSetting("Font", "Inter", "Minecraft", "Inter", "Montserrat", "Rubik", "Nunito", "Comfortaa"));
	public final BooleanSetting blur = add(new BooleanSetting("Blur", true));

	public ClickGui() {
		super("ClickGUI", "Client menu and its look", Category.UTILITIES);
		setKey(GLFW.GLFW_KEY_RIGHT_SHIFT);
	}

	@Nullable
	public Identifier getFontId() {
		if (font.is("Minecraft")) return null;
		return new Identifier(ZeroVisualClient.MOD_ID, font.get().toLowerCase(Locale.ROOT));
	}

	@Override
	public boolean isToggleable() {
		return false;
	}

	@Override
	public void onKeyPressed() {

		mc.send(() -> {
			if (mc.currentScreen == null) mc.openScreen(new ClickGuiScreen(null));
		});
	}
}
