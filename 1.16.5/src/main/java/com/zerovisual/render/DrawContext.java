package com.zerovisual.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;

/**
 * What the newer versions get from the game's DrawContext, on 1.16.5: a wrapper around the GUI MatrixStack with the
 * same method names, so the HUD and screen code keeps its shape.
 */
public final class DrawContext {
	private final MatrixStack matrices;
	private final MinecraftClient mc = MinecraftClient.getInstance();

	public DrawContext(MatrixStack matrices) {
		this.matrices = matrices;
	}

	public DrawContext() {
		this(new MatrixStack());
	}

	public MatrixStack getMatrices() {
		return matrices;
	}

	public int getScaledWindowWidth() {
		return mc.getWindow().getScaledWidth();
	}

	public int getScaledWindowHeight() {
		return mc.getWindow().getScaledHeight();
	}

	/** Nothing is batched separately on 1.16.5. */
	public void draw() {
	}

	public void fill(int x1, int y1, int x2, int y2, int color) {
		DrawableHelper.fill(matrices, x1, y1, x2, y2, color);
	}

	public void fillGradient(int x1, int y1, int x2, int y2, int top, int bottom) {
		Render2D.gradientV(this, x1, y1, x2 - x1, y2 - y1, 0, top, bottom);
	}

	public void drawItem(ItemStack stack, int x, int y) {
		if (stack == null || stack.isEmpty()) return;
		mc.getItemRenderer().renderInGuiWithOverrides(stack, x, y);
	}

	public void drawStackOverlay(ItemStack stack, int x, int y) {
		if (stack == null || stack.isEmpty()) return;
		mc.getItemRenderer().renderGuiItemOverlay(mc.textRenderer, stack, x, y);
	}

	public void drawTexture(Identifier texture, int x, int y, float u, float v, int w, int h, int textureW, int textureH) {
		mc.getTextureManager().bindTexture(texture);
		RenderSystem.enableBlend();
		DrawableHelper.drawTexture(matrices, x, y, u, v, w, h, textureW, textureH);
	}

	public void drawText(TextRenderer font, Text text, float x, float y, int color, boolean shadow) {
		matrices.push();
		matrices.translate(x, y, 0);
		if (shadow) font.drawWithShadow(matrices, text, 0, 0, color);
		else font.draw(matrices, text, 0, 0, color);
		matrices.pop();
	}

	public void enableScissor(int x1, int y1, int x2, int y2) {
		int scale = (int) mc.getWindow().getScaleFactor();
		int height = mc.getWindow().getScaledHeight();
		RenderSystem.enableScissor((int) (x1 * scale), (int) ((height - y2) * scale), (int) (Math.max(0, x2 - x1) * scale), (int) (Math.max(0, y2 - y1) * scale));
	}

	public void disableScissor() {
		RenderSystem.disableScissor();
	}
}
