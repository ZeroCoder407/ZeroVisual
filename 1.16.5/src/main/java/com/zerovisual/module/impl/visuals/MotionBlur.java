package com.zerovisual.module.impl.visuals;

import com.mojang.blaze3d.platform.GlStateManager;
import com.mojang.blaze3d.systems.RenderSystem;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.NumberSetting;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;

/**
 * Blends the previous frames into the current one after the world is drawn (before the HUD),
 * which leaves a short trail when the camera moves. The blend is scaled by frame time,
 * so the trail looks the same at 60 and at 300 FPS.
 */
public class MotionBlur extends Module {
	public final NumberSetting strength = add(new NumberSetting("Strength", 0.5, 0.1, 0.9, 0.05));

	private Framebuffer history;
	private boolean fresh = true;
	private long lastFrame;

	public MotionBlur() {
		super("MotionBlur", "Motion blur when the camera moves", Category.VISUALS);
	}

	/** Called from WorldRenderEvents.LAST with the world finished in the main framebuffer. */
	public void apply() {
		Framebuffer main = mc.getFramebuffer();
		int w = main.textureWidth, h = main.textureHeight;
		if (w <= 0 || h <= 0) return;
		if (history == null) {
			history = new Framebuffer(w, h, false, false);
			fresh = true;
		} else if (history.textureWidth != w || history.textureHeight != h) {
			history.resize(w, h, false);
			fresh = true;
		}

		long now = System.nanoTime();
		float frameMs = lastFrame == 0 ? 16.6f : Math.min(100f, (now - lastFrame) / 1_000_000f);
		lastFrame = now;

		main.beginWrite(false);
		if (!fresh) {
			// share of the previous image that is kept, normalized to a 60 FPS frame
			float keep = (float) Math.pow(strength.get(), frameMs / 16.6f);
			// in framebuffer pixels: a fraction of a pixel of offset would add up frame after frame
			GlStateManager.matrixMode(GL11.GL_PROJECTION);
			GlStateManager.pushMatrix();
			GlStateManager.loadIdentity();
			GlStateManager.ortho(0, w, h, 0, -1, 1);
			GlStateManager.matrixMode(GL11.GL_MODELVIEW);
			GlStateManager.pushMatrix();
			GlStateManager.loadIdentity();
			drawHistory(keep, w, h);
			GlStateManager.popMatrix();
			GlStateManager.matrixMode(GL11.GL_PROJECTION);
			GlStateManager.popMatrix();
			GlStateManager.matrixMode(GL11.GL_MODELVIEW);
		}
		fresh = false;

		GlStateManager.bindFramebuffer(GL30.GL_READ_FRAMEBUFFER, main.fbo);
		GlStateManager.bindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, history.fbo);
		GlStateManager.blitFramebuffer(0, 0, w, h, 0, 0, w, h, GL11.GL_COLOR_BUFFER_BIT, GL11.GL_NEAREST);
		main.beginWrite(true);
	}

	/** The history over the screen with a constant alpha: the alpha channel of the world image means nothing. */
	private void drawHistory(float alpha, int w, int h) {
		GlStateManager.disableDepthTest();
		GlStateManager.depthMask(false);
		GlStateManager.enableBlend();
		GlStateManager.disableAlphaTest();
		GL14.glBlendColor(0, 0, 0, alpha);
		RenderSystem.blendFuncSeparate(GL14.GL_CONSTANT_ALPHA, GL14.GL_ONE_MINUS_CONSTANT_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
		GlStateManager.colorMask(true, true, true, false);
		GlStateManager.enableTexture();
		GlStateManager.color4f(1, 1, 1, 1);
		GlStateManager.bindTexture(history.getColorAttachment());
		BufferBuilder b = Tessellator.getInstance().getBuffer();
		b.begin(GL11.GL_QUADS, VertexFormats.POSITION_TEXTURE);
		b.vertex(0, h, 0).texture(0, 0).next();
		b.vertex(w, h, 0).texture(1, 0).next();
		b.vertex(w, 0, 0).texture(1, 1).next();
		b.vertex(0, 0, 0).texture(0, 1).next();
		b.end();
		BufferRenderer.draw(b);
		GlStateManager.bindTexture(0);
		GlStateManager.colorMask(true, true, true, true);
		GL14.glBlendColor(0, 0, 0, 0);
		RenderSystem.defaultBlendFunc();
		GlStateManager.enableAlphaTest();
		GlStateManager.depthMask(true);
		GlStateManager.enableDepthTest();
		GlStateManager.disableBlend();
	}

	@Override
	protected void onEnable() {
		fresh = true;
	}

	@Override
	protected void onDisable() {
		if (history != null) {
			history.delete();
			history = null;
		}
	}
}
