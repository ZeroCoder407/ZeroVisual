package com.zerovisual.gui.component;

import com.mojang.blaze3d.platform.InputConstants;
import com.zerovisual.gui.Theme;
import com.zerovisual.render.Render2D;
import com.zerovisual.setting.ModeSetting;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class ModeComponent extends Component {
	private final ModeSetting setting;

	public ModeComponent(ModeSetting setting) {
		this.setting = setting;
	}

	@Override
	public float getHeight() {
		return 14;
	}

	@Override
	public boolean isVisible() {
		return setting.isVisible();
	}

	@Override
	protected void draw(GuiGraphicsExtractor ctx, double mouseX, double mouseY) {
		boolean hovered = isHovered(mouseX, mouseY);
		String value = Theme.fit(setting.get(), width - 24);
		float vw = Render2D.textWidth(value);
		float bx = x + width - vw - 8;
		Render2D.text(ctx, Theme.fit(setting.getName(), bx-x-4), x, y + 3, hovered ? Theme.menuMuted() : Theme.menuDim());
		Render2D.rect(ctx, bx, y + 1, vw + 8, 12, 4, Theme.menuTrack());
		Render2D.text(ctx, value, bx + 4, y + 3, Theme.menuValue());
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (!isHovered(mouseX, mouseY) || (button != InputConstants.MOUSE_BUTTON_LEFT && button != InputConstants.MOUSE_BUTTON_RIGHT)) return false;
		setting.cycle(button == InputConstants.MOUSE_BUTTON_LEFT);
		return true;
	}
}
