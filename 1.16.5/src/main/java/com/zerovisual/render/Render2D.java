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

public final class Render2D {
	private static final float SECTOR_EDGE = 0.6f;
	private static final int CORNER_STEPS = 16;
	private static float alpha = 1f;

	private static int glassTexture, glassWidth, glassHeight;

	public static void captureGlass(boolean active, int w, int h) {
		if (!active || w < 1 || h < 1) {
			if (glassTexture != 0) GL11.glDeleteTextures(glassTexture);
			glassTexture = 0;
			return;
		}
		int old = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
		try {
			if (glassTexture == 0 || w != glassWidth || h != glassHeight) {
				if (glassTexture == 0) glassTexture = GL11.glGenTextures();
				GL11.glBindTexture(GL11.GL_TEXTURE_2D, glassTexture);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
				GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, org.lwjgl.opengl.GL12.GL_CLAMP_TO_EDGE);
				GL11.glCopyTexImage2D(GL11.GL_TEXTURE_2D,0,GL11.GL_RGBA8,0,0,w,h,0);
				glassWidth=w;
				glassHeight=h;
			} else {
				GL11.glBindTexture(GL11.GL_TEXTURE_2D,glassTexture);
				GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D,0,0,0,0,0,w,h);
			}
		} finally {
			GL11.glBindTexture(GL11.GL_TEXTURE_2D,old);
		}
	}

	private static final GlassShader GLASS = new GlassShader("glass");

	public static boolean glass(DrawContext ctx,float x,float y,float w,float h,float r,float strength,int top,int bottom) {
		if (glassTexture==0 || !GLASS.bind()) return false;
		int old = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
		begin();
		try {
			GL11.glBindTexture(GL11.GL_TEXTURE_2D,glassTexture);
			GLASS.setInt("Sampler0",GL11.glGetInteger(org.lwjgl.opengl.GL13.GL_ACTIVE_TEXTURE)-org.lwjgl.opengl.GL13.GL_TEXTURE0);
			GLASS.set("Screen",glassWidth,glassHeight);
			GLASS.set("Size",w/2,h/2);
			GLASS.set("Radius",r);
			GLASS.set("Power",strength);
			Matrix4f m = toMatrix(ctx.getMatrices().peek().getModel());
			float x0=m.m00()*(x-1)+m.m30(),x1=m.m00()*(x+w+1)+m.m30();
			float y0=m.m11()*(y-1)+m.m31(),y1=m.m11()*(y+h+1)+m.m31();
			float a=w/2+1,b=h/2+1;
			GL11.glBegin(GL11.GL_QUADS);
			glassCorner(x0,y0,-a,-b,applyAlpha(top));
			glassCorner(x0,y1,-a,b,applyAlpha(bottom));
			glassCorner(x1,y1,a,b,applyAlpha(bottom));
			glassCorner(x1,y0,a,-b,applyAlpha(top));
			GL11.glEnd();
			return true;
		} finally {
			GL11.glColor4f(1,1,1,1);
			GL11.glBindTexture(GL11.GL_TEXTURE_2D,old);
			GLASS.unbind();
			end();
		}
	}

	private static void glassCorner(float x,float y,float u,float v,int argb) {
		GL11.glColor4ub((byte)(argb>>16),(byte)(argb>>8),(byte)argb,(byte)(argb>>24));
		GL11.glTexCoord2f(u,v);
		GL11.glVertex2f(x,y);
	}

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
		draw(ctx, x, y, w, h, radius, 0, softness,
			color, color, color, color);
	}

	public static void circle(DrawContext ctx, float cx, float cy, float r, int color) {
		rect(ctx, cx - r, cy - r, r * 2, r * 2, r, color);
	}

	public static void glow(DrawContext ctx, float cx, float cy, float rx, float ry, int color) {
		glow(toMatrix(ctx.getMatrices().peek().getModel()), cx, cy, rx, ry, color);
	}

	public static void glow(Matrix4f m, float cx, float cy, float rx, float ry, int color) {
		if (rx <= 0 || ry <= 0 || alpha <= 0) return;
		m = WorldRender.view(m);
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

	public static void shape(Matrix4f m, float x, float y, float w, float h, float radius, float thickness, float softness,
							 int topLeft, int topRight, int bottomRight, int bottomLeft) {
		shapeRaw(WorldRender.view(m), x, y, w, h, radius, thickness, softness,
			topLeft, topRight, bottomRight, bottomLeft);
	}

	public static void shapeRaw(Matrix4f m, float x, float y, float w, float h, float radius, float thickness, float softness,
							 int topLeft, int topRight, int bottomRight, int bottomLeft) {
		if (w <= 0 || h <= 0) return;
		float r = Math.max(0, Math.min(radius, Math.min(w, h) / 2f));
		begin();
		BufferBuilder buffer = Tessellator.getInstance().getBuffer();
		buffer.begin(GL11.GL_QUADS, VertexFormats.POSITION_COLOR);
		if (softness > 0) {
			softMesh(buffer, m, x, y, w, h, r, thickness, softness, topLeft, topRight, bottomRight, bottomLeft);
		} else if (thickness > 0) {
			outlineMesh(buffer, m, x, y, w, h, r, thickness, topLeft, topRight, bottomRight, bottomLeft);
		} else {
			fillMesh(buffer, m, x, y, w, h, r, topLeft, topRight, bottomRight, bottomLeft);
		}
		Tessellator.getInstance().draw();
		end();
	}

	private static void softMesh(BufferBuilder b, Matrix4f m, float x, float y, float w, float h,
			float r, float thickness, float softness, int tl, int tr, int br, int bl) {
		float inner = Math.max(-softness, -Math.min(w, h) / 2f + 0.0001f);
		if (thickness > 0) inner = Math.max(inner, -thickness);
		int n = (CORNER_STEPS + 1) * 4;
		float[] ax = new float[n], ay = new float[n], bx = new float[n], by = new float[n];
		int[] ac = new int[n], bc = new int[n];
		float t = (inner + softness) / (2 * softness);
		float opacity = 1 - t * t * (3 - 2 * t);
		if (thickness <= 0) fillMesh(b, m, x - inner, y - inner, w + inner * 2, h + inner * 2,
			Math.max(0, r + inner), ColorUtil.fade(tl, opacity), ColorUtil.fade(tr, opacity), ColorUtil.fade(br, opacity), ColorUtil.fade(bl, opacity));
		for (int step = 0; step < 16; step++) {
			float d0 = inner + (softness - inner) * step / 16;
			float d1 = inner + (softness - inner) * (step + 1) / 16;
			perimeter(ax, ay, ac, x - d0, y - d0, w + 2*d0, h + 2*d0, Math.max(0, r+d0), tl,tr,br,bl);
			perimeter(bx, by, bc, x - d1, y - d1, w + 2*d1, h + 2*d1, Math.max(0, r+d1), tl,tr,br,bl);
			float t0 = (d0 + softness)/(2*softness), t1 = (d1 + softness)/(2*softness);
			float a0 = 1-t0*t0*(3-2*t0), a1 = 1-t1*t1*(3-2*t1);
			for (int j=0; j<n; j++) {
				int k=(j+1)%n;
				vertex(b,m,ax[j],ay[j],ColorUtil.fade(ac[j],a0));
				vertex(b,m,bx[j],by[j],ColorUtil.fade(bc[j],a1));
				vertex(b,m,bx[k],by[k],ColorUtil.fade(bc[k],a1));
				vertex(b,m,ax[k],ay[k],ColorUtil.fade(ac[k],a0));
			}
		}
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
				float tx = Math.max(0, Math.min(1, (px[n] - x) / w));
				float ty = Math.max(0, Math.min(1, (py[n] - y) / h));
				pc[n] = ColorUtil.lerp(ColorUtil.lerp(tl, tr, tx), ColorUtil.lerp(bl, br, tx), ty);
				n++;
			}
		}
	}

	private static void vertex(BufferBuilder b, Matrix4f m, float x, float y, int color) {
		Vector3f v = m.transformPosition(x, y, 0, new Vector3f());
		int c = applyAlpha(color);
		b.vertex(v.x, v.y, v.z).color(c >> 16 & 255, c >> 8 & 255, c & 255, c >>> 24).next();
	}

	private static boolean restoreCull, restoreTexture, restoreAlphaTest;
	private static void begin() {
		restoreAlphaTest = GL11.glIsEnabled(GL11.GL_ALPHA_TEST);
		RenderSystem.disableAlphaTest();
		restoreCull = GL11.glIsEnabled(GL11.GL_CULL_FACE);
		restoreTexture = GL11.glIsEnabled(GL11.GL_TEXTURE_2D);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		RenderSystem.disableTexture();
		RenderSystem.disableCull();
		RenderSystem.shadeModel(GL11.GL_SMOOTH);
	}

	private static void end() {
		RenderSystem.shadeModel(GL11.GL_FLAT);
		if (restoreAlphaTest) RenderSystem.enableAlphaTest();
		if (restoreTexture) RenderSystem.enableTexture();
		if (restoreCull) RenderSystem.enableCull();
	}

	static int applyAlpha(int argb) {
		if (alpha >= 1f) return argb;
		int a = Math.round(((argb >>> 24) & 0xFF) * alpha);
		return (a << 24) | (argb & 0x00FFFFFF);
	}

	public static Matrix4f toMatrix(net.minecraft.util.math.Matrix4f mc) {
		FloatBuffer buffer = BufferUtils.createFloatBuffer(16);
		mc.writeRowFirst(buffer);
		buffer.rewind();
		if (buffer.remaining() < 16) return new Matrix4f();
		float[] a = new float[16];
		buffer.get(a);
		return new Matrix4f(a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8], a[9], a[10], a[11], a[12], a[13], a[14], a[15]);
	}

	public static TextRenderer font() {
		return MinecraftClient.getInstance().textRenderer;
	}

	@Nullable
	private static Identifier currentFont() {
		ZeroVisualClient client = ZeroVisualClient.get();
		return client == null ? null : client.modules().get(ClickGui.class).getFontId();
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

		float baselineOffset = currentFont() == null ? 0f : 2.5f;
		ctx.drawText(font(), styled(text), x, y + baselineOffset, c, shadow);
	}

	public static void centeredText(DrawContext ctx, String text, float centerX, float y, int color) {
		text(ctx, text, centerX - textWidth(text) / 2f, y, color);
	}

	public static void centeredSymbol(DrawContext ctx, String symbol, float centerX, float y) {
		int color = applyAlpha(0xFFFFFFFF);
		if ((color >>> 24) < 5) return;
		Text text = new net.minecraft.text.LiteralText(symbol);
		ctx.drawText(font(), text, centerX - font().getWidth(text) / 2f, y, color, false);
	}

	public static void scaledText(DrawContext ctx, String text, float x, float y, float scale, int color) {
		ctx.getMatrices().push();
		ctx.getMatrices().translate(x, y, 0);
		ctx.getMatrices().scale(scale, scale, 1);
		text(ctx, text, 0, 0, color);
		ctx.getMatrices().pop();
	}
}
