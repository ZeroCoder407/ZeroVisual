package com.zerovisual.render;

import com.zerovisual.fx.Quads;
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
		WorldRender.quads(q -> {
			for (int i = 0; i < 5; i++) addRay(q, m, r * GLOW_SCALE, i, alpha * GLOW_ALPHA);
			for (int i = 0; i < 5; i++) addRay(q, m, r, i, alpha);
		});
	}

	public static void drawRay(Matrix4f m, float r, int index, float alpha) {
		if (alpha <= 0.01f) return;
		WorldRender.quads(q -> {
			addRay(q, m, r * GLOW_SCALE, index, alpha * GLOW_ALPHA);
			addRay(q, m, r, index, alpha);
		});
	}

	public static double rayAngle(int index) {
		return -Math.PI / 2 + index * 2 * Math.PI / 5;
	}

	private static void addRay(Quads q, Matrix4f m, float r, int index, float alpha) {
		double tip = rayAngle(index);
		double step = Math.PI / 5;
		float tx = (float) Math.cos(tip) * r, ty = (float) Math.sin(tip) * r;
		float lx = (float) Math.cos(tip - step) * r * INNER, ly = (float) Math.sin(tip - step) * r * INNER;
		float rx = (float) Math.cos(tip + step) * r * INNER, ry = (float) Math.sin(tip + step) * r * INNER;
		int c0 = vertex(m, 0, 0, r, alpha);
		int cl = vertex(m, lx, ly, r, alpha);
		int ct = vertex(m, tx, ty, r, alpha);
		int cr = vertex(m, rx, ry, r, alpha);
		q.triangle(m, 0, 0, 0, lx, ly, 0, tx, ty, 0, c0, cl, ct);
		q.triangle(m, 0, 0, 0, tx, ty, 0, rx, ry, 0, c0, ct, cr);
	}

	private static int vertex(Matrix4f m, float x, float y, float r, float alpha) {
		float t = Math.max(0f, Math.min(1f, (x + r) / (2 * r)));
		return ColorUtil.withAlpha(ColorUtil.lerp(LEFT, RIGHT, t), alpha);
	}
}
