package com.zerovisual.gui;

import com.zerovisual.render.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ClickableWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.Text;

/**
 * A 1.16.5 screen with the input and render methods of the newer versions (the DrawContext takes a MatrixStack),
 * so the menus share their layout code with 1.21.x.
 */
public abstract class ZScreen16 extends Screen {
	protected ZScreen16(Text title) {
		super(title);
	}

	protected <T extends ClickableWidget> T addDrawableChild(T widget) {
		return addButton(widget);
	}

	protected void setInitialFocus(ClickableWidget widget) {
		setFocused(widget);
	}

	@Override
	public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
		DrawContext ctx = new DrawContext(matrices);
		renderBackground(ctx, mouseX, mouseY, delta);
		render(ctx, mouseX, mouseY, delta);
	}

	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.render(ctx.getMatrices(), mouseX, mouseY, delta);
	}

	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
		super.renderBackground(ctx.getMatrices());
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		return mouseScrolled(mouseX, mouseY, 0, amount);
	}

	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		return super.mouseScrolled(mouseX, mouseY, verticalAmount);
	}

	public void close() {
		onClose();
	}

	public boolean shouldPause() {
		return false;
	}

	@Override
	public boolean isPauseScreen() {
		return shouldPause();
	}
}
