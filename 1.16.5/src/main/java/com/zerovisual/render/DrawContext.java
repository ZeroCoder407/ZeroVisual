package com.zerovisual.render;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawableHelper;
import net.minecraft.client.render.DiffuseLighting;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.model.BakedModel;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.client.texture.SpriteAtlasTexture;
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
		BakedModel model = mc.getItemRenderer().getHeldItemModel(stack, mc.world, mc.player);
		boolean depth = org.lwjgl.opengl.GL11.glIsEnabled(org.lwjgl.opengl.GL11.GL_DEPTH_TEST);
		matrices.push();
		try {
			matrices.translate(x + 8, y + 8, 150);
			matrices.scale(16, -16, 16);
			mc.getTextureManager().bindTexture(SpriteAtlasTexture.BLOCK_ATLAS_TEXTURE);
			RenderSystem.enableBlend();
			RenderSystem.defaultBlendFunc();
			RenderSystem.color4f(1, 1, 1, 1);
			RenderSystem.enableDepthTest();
			if (!model.isSideLit()) DiffuseLighting.disableGuiDepthLighting();
			VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();
			mc.getItemRenderer().renderItem(stack, ModelTransformation.Mode.GUI, false,
				matrices, consumers, 0xF000F0, OverlayTexture.DEFAULT_UV, model);
			consumers.draw();
		} finally {
			if (!model.isSideLit()) DiffuseLighting.enableGuiDepthLighting();
			if (!depth) RenderSystem.disableDepthTest();
			matrices.pop();
		}
	}

	public void drawStackOverlay(ItemStack stack, int x, int y) {
		if (stack == null || stack.isEmpty()) return;
		if (stack.getCount() != 1) {
			String count = String.valueOf(stack.getCount());
			drawText(mc.textRenderer, new net.minecraft.text.LiteralText(count),
				x + 17 - mc.textRenderer.getWidth(count), y + 9, 0xFFFFFFFF, true);
		}
		if (stack.isDamaged() && stack.getMaxDamage() > 0) {
			int width = Math.round(13f * (1f - stack.getDamage() / (float) stack.getMaxDamage()));
			fill(x + 2, y + 13, x + 15, y + 15, 0xFF000000);
			fill(x + 2, y + 13, x + 2 + width, y + 14, 0xFF60D75A);
		}
	}

	public void drawTexture(Identifier texture, int x, int y, float u, float v, int w, int h, int textureW, int textureH) {
		mc.getTextureManager().bindTexture(texture);
		RenderSystem.enableBlend();
		DrawableHelper.drawTexture(matrices, x, y, u, v, w, h, textureW, textureH);
	}

	public void drawTexture(Identifier texture, int x, int y, float u, float v, int w, int h,
			int regionW, int regionH, int textureW, int textureH) {
		mc.getTextureManager().bindTexture(texture);
		RenderSystem.enableTexture();
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.color4f(1, 1, 1, 1);
		DrawableHelper.drawTexture(matrices, x, y, w, h, u, v, regionW, regionH, textureW, textureH);
	}

	public void drawText(TextRenderer font, Text text, float x, float y, int color, boolean shadow) {
		matrices.push();
		matrices.translate(x, y, 0);
		if (shadow) font.drawWithShadow(matrices, text, 0, 0, color);
		else font.draw(matrices, text, 0, 0, color);
		matrices.pop();
	}

	private final java.util.Deque<int[]> scissors = new java.util.ArrayDeque<>();

	public void enableScissor(int x1, int y1, int x2, int y2) {
		org.joml.Matrix4f m = Render2D.toMatrix(matrices.peek().getModel());
		org.joml.Vector3f a = m.transformPosition(x1, y1, 0, new org.joml.Vector3f());
		org.joml.Vector3f b = m.transformPosition(x2, y2, 0, new org.joml.Vector3f());
		double scale = mc.getWindow().getScaleFactor();
		int[] box = {(int) Math.floor(Math.min(a.x, b.x) * scale),
			(int) Math.floor(mc.getWindow().getFramebufferHeight() - Math.max(a.y, b.y) * scale),
			(int) Math.ceil(Math.max(a.x, b.x) * scale),
			(int) Math.ceil(mc.getWindow().getFramebufferHeight() - Math.min(a.y, b.y) * scale)};
		if (!scissors.isEmpty()) {
			int[] parent = scissors.peek();
			box[0] = Math.max(box[0], parent[0]); box[1] = Math.max(box[1], parent[1]);
			box[2] = Math.min(box[2], parent[2]); box[3] = Math.min(box[3], parent[3]);
		}
		scissors.push(box);
		applyScissor(box);
	}

	private void applyScissor(int[] b) {
		RenderSystem.enableScissor(b[0], b[1], Math.max(0, b[2] - b[0]), Math.max(0, b[3] - b[1]));
	}

	public void disableScissor() {
		if (!scissors.isEmpty()) scissors.pop();
		if (scissors.isEmpty()) RenderSystem.disableScissor();
		else applyScissor(scissors.peek());
	}
}
