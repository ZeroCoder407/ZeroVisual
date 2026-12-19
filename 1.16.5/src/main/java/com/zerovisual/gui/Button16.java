package com.zerovisual.gui;

import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class Button16 {
	private final Text label;
	private final ButtonWidget.PressAction action;
	private int x, y, width = 100, height = 20;

	private Button16(Text label, ButtonWidget.PressAction action) {
		this.label = label;
		this.action = action;
	}

	public static Button16 builder(Text label, ButtonWidget.PressAction action) {
		return new Button16(label, action);
	}

	public Button16 dimensions(int x, int y, int width, int height) {
		this.x = x;
		this.y = y;
		this.width = width;
		this.height = height;
		return this;
	}

	public ButtonWidget build() {
		return new ButtonWidget(x, y, width, height, label, action);
	}
}
