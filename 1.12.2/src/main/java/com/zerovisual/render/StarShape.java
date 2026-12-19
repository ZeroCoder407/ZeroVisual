package com.zerovisual.render;

import net.minecraft.client.renderer.GlStateManager;
import com.zerovisual.render.Mesh;
import org.joml.Matrix4f;

public final class StarShape {
	public static final int LEFT = 0xFF388CFF;
	public static final int RIGHT = 0xFFB050F5;

	public static final float INNER = 0.40f;
	private static final float GLOW_SCALE = 1.18f;
	private static final float GLOW_ALPHA = 0.22f;

	private StarShape() {
	}

	public static void draw(Matrix4f m, float r, float alpha) {
		if (r <= 0.001f || alpha <= 0.01f) return;
		Mesh b = begin();
		for (int i = 0; i < 5; i++) addRay(b, m, r * GLOW_SCALE, i, alpha * GLOW_ALPHA);
		for (int i = 0; i < 5; i++) addRay(b, m, r, i, alpha);
		end(b);
	}

	public static void drawRay(Matrix4f m, float r, int index, float alpha) {
		if (alpha <= 0.01f) return;
		Mesh b = begin();
		addRay(b, m, r * GLOW_SCALE, index, alpha * GLOW_ALPHA);
		addRay(b, m, r, index, alpha);
		end(b);
	}

	public static double rayAngle(int index) {
		return -Math.PI / 2 + index * 2 * Math.PI / 5;
	}

	private static void addRay(Mesh b, Matrix4f m, float r, int index, float alpha) {
		double tip = rayAngle(index);
		double step = Math.PI / 5;
		float tx = (float) Math.cos(tip) * r, ty = (float) Math.sin(tip) * r;
		float lx = (float) Math.cos(tip - step) * r * INNER, ly = (float) Math.sin(tip - step) * r * INNER;
		float rx = (float) Math.cos(tip + step) * r * INNER, ry = (float) Math.sin(tip + step) * r * INNER;
		vertex(b, m, 0, 0, r, alpha);
		vertex(b, m, lx, ly, r, alpha);
		vertex(b, m, tx, ty, r, alpha);
		vertex(b, m, 0, 0, r, alpha);
		vertex(b, m, tx, ty, r, alpha);
		vertex(b, m, rx, ry, r, alpha);
	}

	private static void vertex(Mesh b, Matrix4f m, float x, float y, float r, float alpha) {
		float t = Math.max(0f, Math.min(1f, (x + r) / (2 * r)));
		b.vertex(m, x, y, 0).color(ColorUtil.withAlpha(ColorUtil.lerp(LEFT, RIGHT, t), alpha));
	}

	private static Mesh begin() {
		GlStateManager.enableBlend();
		Mesh.defaultBlendFunc();
		return Mesh.begin(Mesh.TRIANGLES);
	}

	private static void end(Mesh b) {
		b.draw();
		GlStateManager.disableBlend();
	}
}
