package com.zerovisual.gui.component;

import com.zerovisual.render.DrawContext;

public abstract class Component {
	protected float x, y, width;

	public abstract float getHeight();

	public boolean isVisible() {
		return true;
	}

	public void render(DrawContext ctx, float x, float y, float width, double mouseX, double mouseY) {
		this.x = x;
		this.y = y;
		this.width = width;
		draw(ctx, mouseX, mouseY);
	}

	protected abstract void draw(DrawContext ctx, double mouseX, double mouseY);

	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		return false;
	}

	public void mouseReleased(double mouseX, double mouseY, int button) {
	}

	public void mouseDragged(double mouseX, double mouseY, int button) {
	}

	public boolean keyPressed(int key) {
		return false;
	}

	public boolean isListening() {
		return false;
	}

	public boolean captureMouse(int button) {
		return false;
	}

	protected boolean isHovered(double mouseX, double mouseY) {
		return mouseX >= x && mouseX <= x + width && mouseY >= y && mouseY <= y + getHeight();
	}

	protected static String fitLabel(String label, float available) {
		if (com.zerovisual.render.Render2D.textWidth(label) <= available) return label;
		String ellipsis = "…";
		if (com.zerovisual.render.Render2D.textWidth(ellipsis) > available) return "";
		int end = label.length();
		do {
			end = label.offsetByCodePoints(end, -1);
		} while (com.zerovisual.render.Render2D.textWidth(label.substring(0, end) + ellipsis) > available);
		return label.substring(0, end) + ellipsis;
	}
}
