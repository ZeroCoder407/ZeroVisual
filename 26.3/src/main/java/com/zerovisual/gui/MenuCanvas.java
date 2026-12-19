package com.zerovisual.gui;

import com.zerovisual.render.Render2D;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

final class MenuCanvas {
	final GuiGraphicsExtractor ctx;
	MenuCanvas(GuiGraphicsExtractor ctx) { this.ctx = ctx; }

	void box(float x, float y, float w, float h, float radius, int color) {
		Render2D.rect(ctx, x, y, w, h, radius, color);
	}

	void label(String text, float x, float y) {
		Render2D.centeredText(ctx, text, x, y - 4, Theme.menuInk());
	}

	String tr(String name) { return I18n.get("zerovisual.preview." + name); }

	void clip(int x, int y, int w, int h) { ctx.enableScissor(x, y, x + w, y + h); }
	void endClip() { ctx.disableScissor(); }
}
