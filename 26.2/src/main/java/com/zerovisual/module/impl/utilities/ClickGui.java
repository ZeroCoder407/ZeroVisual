package com.zerovisual.module.impl.utilities;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.gui.ClickGuiScreen;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.ColorSetting;
import com.zerovisual.setting.ModeSetting;
import org.jetbrains.annotations.Nullable;
import com.mojang.blaze3d.platform.InputConstants;

import java.util.Locale;
import net.minecraft.resources.Identifier;

public class ClickGui extends Module {
	public final ColorSetting accent = add(new ColorSetting("Accent", 0xFF8B5CF6));
	public final ModeSetting font = add(new ModeSetting("Font", "Inter", "Minecraft", "Inter", "Montserrat", "Rubik", "Nunito", "Comfortaa"));
	public final BooleanSetting blur = add(new BooleanSetting("Blur", true));

	public ClickGui() {
		super("ClickGUI", "Client menu and its look", Category.UTILITIES);
		setKey(InputConstants.KEY_RSHIFT);
	}

	@Nullable
	public Identifier getFontId() {
		if (font.is("Minecraft")) return null;
		return Identifier.fromNamespaceAndPath(ZeroVisualClient.MOD_ID, font.get().toLowerCase(Locale.ROOT));
	}

	@Override
	public boolean isToggleable() {
		return false;
	}

	@Override
	public void onKeyPressed() {

		mc.schedule(() -> {
			if (mc.gui.screen() == null) mc.gui.setScreen(new ClickGuiScreen(null));
		});
	}
}
