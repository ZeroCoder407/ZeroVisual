package com.zerovisual.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.impl.utilities.ClickGui;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import java.nio.FloatBuffer;

/**
 * Anti-aliased-by-fade rounded shapes for 1.16.5, drawn with the vanilla Tessellator, plus float-positioned text.
 * The method names match the newer versions' Render2D, so the HUD code is the same.
 */
public final class Render2D {
	private static final float SECTOR_EDGE = 0.6f;
	private static final int CORNER_STEPS = 5;
	private static float alpha = 1f;

	private Render2D() {
	}

	public static void setAlpha(float value) {
		alpha = Math.max(0f, Math.min(1f, value));
	}

	public static float getAlpha() {
		return alpha;
	}

	public static void rect(DrawContext ctx, float x, float y, float w, float h, float radius, int color) {
		draw(ctx, x, y, w, h, radius, 0, 0, color, color, color, color);
	}

	public static void gradientH(DrawContext ctx, float x, float y, float w, float h, float radius, int left, int right) {
		draw(ctx, x, y, w, h, radius, 0, 0, left, right, right, left);
	}

	public static void gradientV(DrawContext ctx, float x, float y, float w, float h, float radius, int top, int bottom) {
		draw(ctx, x, y, w, h, radius, 0, 0, top, top, bottom, bottom);
	}

	public static void outline(DrawContext ctx, float x, float y, float w, float h, float radius, float thickness, int color) {
		draw(ctx, x, y, w, h, radius, thickness, 0, color, color, color, color);
	}

	public static void shadow(DrawContext ctx, float x, float y, float w, float h, float radius, float softness, int color) {
		draw(ctx, x - softness, y - softness, w + softness * 2, h + softness * 2, radius + softness, 0, 0,
			color, color, color, color);
	}

	public static void circle(DrawContext ctx, float cx, float cy, float r, int color) {
		rect(ctx, cx - r, cy - r, r * 2, r * 2, r, color);
	}

	/** A soft elliptical glow: opaque centre fading to transparent at the edge. */
	public static void glow(DrawContext ctx, float cx, float cy, float rx, float ry, int color) {
		if (rx <= 0 || ry <= 0 || alpha <= 0) return;
		Matrix4f m = toMatrix(ctx.getMatrices().peek().getModel());
		begin();
		BufferBuilder buffer = Tessellator.getInstance().getBuffer();
		buffer.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
		int centre = applyAlpha(color);
		int edge = centre & 0x00FFFFFF;
		int steps = 40;
		for (int i = 0; i < steps; i++) {
			float a0 = (float) (Math.PI * 2 * i / steps), a1 = (float) (Math.PI * 2 * (i + 1) / steps);
			vertex(buffer, m, cx, cy, centre);
			vertex(buffer, m, cx + (float) Math.cos(a0) * rx, cy + (float) Math.sin(a0) * ry, edge);
			vertex(buffer, m, cx + (float) Math.cos(a1) * rx, cy + (float) Math.sin(a1) * ry, edge);
			vertex(buffer, m, cx + (float) Math.cos(a1) * rx, cy + (float) Math.sin(a1) * ry, edge);
		}
		Tessellator.getInstance().draw();
		end();
	}

	public static void sector(DrawContext ctx, float cx, float cy, float inner, float outer, float from, float to, int innerColor, int outerColor) {
		if (alpha <= 0) return;
		Matrix4f m = toMatrix(ctx.getMatrices().peek().getModel());
		begin();
		BufferBuilder buffer = Tessellator.getInstance().getBuffer();
		buffer.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
		float[] radii = {inner - SECTOR_EDGE, inner, outer, outer + SECTOR_EDGE};
		int steps = Math.max(1, (int) Math.ceil((to - from) * outer / 4));
		for (int j = 0; j < 3; j++) {
			for (int i = -1; i <= steps; i++) {
				sectorVertex(buffer, m, cx, cy, radii, j, i, steps, from, to, innerColor, outerColor);
				sectorVertex(buffer, m, cx, cy, radii, j, i + 1, steps, from, to, innerColor, outerColor);
				sectorVertex(buffer, m, cx, cy, radii, j + 1, i + 1, steps, from, to, innerColor, outerColor);
				sectorVertex(buffer, m, cx, cy, radii, j + 1, i, steps, from, to, innerColor, outerColor);
			}
		}
		Tessellator.getInstance().draw();
		end();
	}

	private static void sectorVertex(BufferBuilder buffer, Matrix4f m, float cx, float cy, float[] radii, int j, int i,
									 int steps, float from, float to, int innerColor, int outerColor) {
		float r = radii[j];
		float side = SECTOR_EDGE / Math.max(r, 1);
		float angle = i < 0 ? from - side : i > steps ? to + side : from + (to - from) * i / steps;
		int color = ColorUtil.lerp(innerColor, outerColor, Math.max(0, Math.min(1, (r - radii[1]) / (radii[2] - radii[1]))));
		boolean edge = j == 0 || j == 3 || i < 0 || i > steps;
		vertex(buffer, m, cx + (float) Math.cos(angle) * r, cy + (float) Math.sin(angle) * r, edge ? color & 0x00FFFFFF : color);
	}

	private static void draw(DrawContext ctx, float x, float y, float w, float h, float radius, float thickness, float softness,
							 int topLeft, int topRight, int bottomRight, int bottomLeft) {
		if (w <= 0 || h <= 0 || alpha <= 0) return;
		Matrix4f m = toMatrix(ctx.getMatrices().peek().getModel());
		shape(m, x, y, w, h, radius, thickness, softness, topLeft, topRight, bottomRight, bottomLeft);
	}

	/** A rounded shape in the plane of a matrix (also used in world space). */
	public static void shape(Matrix4f m, float x, float y, float w, float h, float radius, float thickness, float softness,
							 int topLeft, int topRight, int bottomRight, int bottomLeft) {
		if (w <= 0 || h <= 0) return;
		float r = Math.max(0, Math.min(radius, Math.min(w, h) / 2f));
		begin();
		BufferBuilder buffer = Tessellator.getInstance().getBuffer();
		buffer.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
		if (thickness > 0) {
			outlineMesh(buffer, m, x, y, w, h, r, thickness, topLeft, topRight, bottomRight, bottomLeft);
		} else {
			fillMesh(buffer, m, x, y, w, h, r, topLeft, topRight, bottomRight, bottomLeft);
		}
		Tessellator.getInstance().draw();
		end();
	}

	private static void fillMesh(BufferBuilder b, Matrix4f m, float x, float y, float w, float h, float r,
								 int tl, int tr, int br, int bl) {
		int center = ColorUtil.lerp(ColorUtil.lerp(tl, tr, 0.5f), ColorUtil.lerp(bl, br, 0.5f), 0.5f);
		float cx = x + w / 2, cy = y + h / 2;
		float[] px = new float[(CORNER_STEPS + 1) * 4];
		float[] py = new float[px.length];
		int[] pc = new int[px.length];
		perimeter(px, py, pc, x, y, w, h, r, tl, tr, br, bl);
		for (int i = 0; i < px.length; i++) {
			int next = (i + 1) % px.length;
			vertex(b, m, cx, cy, center);
			vertex(b, m, px[i], py[i], pc[i]);
			vertex(b, m, px[next], py[next], pc[next]);
			vertex(b, m, px[next], py[next], pc[next]);
		}
	}

	private static void outlineMesh(BufferBuilder b, Matrix4f m, float x, float y, float w, float h, float r, float thickness,
									int tl, int tr, int br, int bl) {
		float innerW = Math.max(0, w - thickness * 2), innerH = Math.max(0, h - thickness * 2);
		float innerR = Math.max(0, r - thickness);
		float[] ox = new float[(CORNER_STEPS + 1) * 4], oy = new float[ox.length];
		int[] oc = new int[ox.length];
		perimeter(ox, oy, oc, x, y, w, h, r, tl, tr, br, bl);
		float[] ix = new float[ox.length], iy = new float[ox.length];
		int[] ic = new int[ox.length];
		perimeter(ix, iy, ic, x + thickness, y + thickness, innerW, innerH, innerR, tl, tr, br, bl);
		for (int i = 0; i < ox.length; i++) {
			int next = (i + 1) % ox.length;
			vertex(b, m, ox[i], oy[i], oc[i]);
			vertex(b, m, ix[i], iy[i], ic[i]);
			vertex(b, m, ix[next], iy[next], ic[next]);
			vertex(b, m, ox[next], oy[next], oc[next]);
		}
	}

	private static void perimeter(float[] px, float[] py, int[] pc, float x, float y, float w, float h, float r,
								  int tl, int tr, int br, int bl) {
		float[][] centers = {{x + r, y + r}, {x + w - r, y + r}, {x + w - r, y + h - r}, {x + r, y + h - r}};
		float[] from = {(float) Math.PI, (float) (Math.PI * 1.5f), 0, (float) (Math.PI * 0.5f)};
		int[] colors = {tl, tr, br, bl};
		int n = 0;
		for (int corner = 0; corner < 4; corner++) {
			for (int i = 0; i <= CORNER_STEPS; i++) {
				double angle = from[corner] + Math.PI / 2 * i / CORNER_STEPS;
				px[n] = centers[corner][0] + (float) Math.cos(angle) * r;
				py[n] = centers[corner][1] + (float) Math.sin(angle) * r;
				pc[n] = applyAlpha(colors[corner]);
				n++;
			}
		}
	}

	private static void vertex(BufferBuilder b, Matrix4f m, float x, float y, int color) {
		Vector3f v = m.transformPosition(x, y, 0, new Vector3f());
		int c = applyAlpha(color);
		b.vertex(v.x, v.y, v.z).color(c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24).next();
	}

	private static void begin() {
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableTexture();
		RenderSystem.disableCull();
		RenderSystem.shadeModel(GL11.GL_SMOOTH);
	}

	private static void end() {
		RenderSystem.shadeModel(GL11.GL_FLAT);
		RenderSystem.enableTexture();
		RenderSystem.enableCull();
	}

	static int applyAlpha(int argb) {
		if (alpha >= 1f) return argb;
		int a = Math.round(((argb >>> 24) & 0xFF) * alpha);
		return (a << 24) | (argb & 0x00FFFFFF);
	}

	/** The game's GUI matrix is a row-major 4x4 of its own class; JOML needs column-major values. */
	public static Matrix4f toMatrix(net.minecraft.util.math.Matrix4f mc) {
		FloatBuffer buffer = BufferUtils.createFloatBuffer(16);
		mc.writeRowFirst(buffer);
		buffer.rewind();
		if (buffer.remaining() < 16) return new Matrix4f();
		float[] a = new float[16];
		buffer.get(a);
		return new Matrix4f(a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8], a[9], a[10], a[11], a[12], a[13], a[14], a[15]);
	}

	// ---- Text ----

	public static TextRenderer font() {
		return MinecraftClient.getInstance().textRenderer;
	}

	@Nullable
	private static Identifier currentFont() {
		// the 1.16.5 font providers are ported later; the vanilla font always works
		return null;
	}

	public static Text styled(String text) {
		Identifier font = currentFont();
		MutableText literal = new net.minecraft.text.LiteralText(text);
		return font == null ? literal : literal.setStyle(Style.EMPTY.withFont(font));
	}

	public static int textWidth(String text) {
		return font().getWidth(styled(text));
	}

	public static void text(DrawContext ctx, String text, float x, float y, int color) {
		text(ctx, text, x, y, color, false);
	}

	public static void text(DrawContext ctx, String text, float x, float y, int color, boolean shadow) {
		int c = applyAlpha(color);
		if (((c >>> 24) & 0xFF) < 5) return;
		ctx.drawText(font(), styled(text), x, y, c, shadow);
	}

	public static void centeredText(DrawContext ctx, String text, float centerX, float y, int color) {
		text(ctx, text, centerX - textWidth(text) / 2f, y, color);
	}

	public static void scaledText(DrawContext ctx, String text, float x, float y, float scale, int color) {
		ctx.getMatrices().push();
		ctx.getMatrices().translate(x, y, 0);
		ctx.getMatrices().scale(scale, scale, 1);
		text(ctx, text, 0, 0, color);
		ctx.getMatrices().pop();
	}
}
