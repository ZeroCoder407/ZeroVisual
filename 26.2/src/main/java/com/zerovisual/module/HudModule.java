package com.zerovisual.module;

import com.zerovisual.gui.HudEditor;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public abstract class HudModule extends Module {

	private float hudX = -1, hudY = -1;
	private float lastX, lastY, lastW, lastH;
	private long lastRenderTime;

	protected HudModule(String name, String description) {
		this(name, description, Category.HUD);
	}

	protected HudModule(String name, String description, Category category) {
		super(name, description, category);
	}

	public abstract void render(GuiGraphicsExtractor ctx, float tickDelta);

	public boolean isDraggable() {
		return false;
	}

	protected float[] defaultPosition(float screenW, float screenH, float w, float h) {
		return new float[]{6, 6};
	}

	protected float[] place(GuiGraphicsExtractor ctx, float w, float h) {
		float sw = ctx.guiWidth();
		float sh = ctx.guiHeight();
		float x, y;
		if (hudX < 0) {
			float[] d = defaultPosition(sw, sh, w, h);
			x = d[0];
			y = d[1];
		} else {
			x = hudX * Math.max(0, sw - w);
			y = hudY * Math.max(0, sh - h);
		}
		x = Math.max(0, Math.min(x, sw - w));
		y = Math.max(0, Math.min(y, sh - h));
		lastX = x;
		lastY = y;
		lastW = w;
		lastH = h;
		lastRenderTime = System.currentTimeMillis();
		return new float[]{x, y};
	}

	public void moveTo(float x, float y, float screenW, float screenH) {
		float freeW = Math.max(1, screenW - lastW);
		float freeH = Math.max(1, screenH - lastH);
		hudX = Math.max(0, Math.min(1, x / freeW));
		hudY = Math.max(0, Math.min(1, y / freeH));
	}

	public void resetPosition() {
		hudX = -1;
		hudY = -1;
	}

	public boolean hasCustomPosition() {
		return hudX >= 0;
	}

	public float getHudX() {
		return hudX;
	}

	public float getHudY() {
		return hudY;
	}

	public void setHudPosition(float x, float y) {
		hudX = x;
		hudY = y;
	}

	public boolean isOnScreen() {
		return System.currentTimeMillis() - lastRenderTime < 150;
	}

	public boolean contains(double mx, double my) {
		return mx >= lastX && mx <= lastX + lastW && my >= lastY && my <= lastY + lastH;
	}

	public float getLastX() {
		return lastX;
	}

	public float getLastY() {
		return lastY;
	}

	public float getLastW() {
		return lastW;
	}

	public float getLastH() {
		return lastH;
	}

	protected boolean isEditing() {
		return HudEditor.isEditing();
	}
}
