package com.zerovisual.render;

import org.lwjgl.opengl.GL11;
import com.mojang.blaze3d.systems.RenderSystem;
import com.zerovisual.ZeroVisualClient;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gl.Defines;
import net.minecraft.client.gl.GlUniform;
import net.minecraft.client.gl.ShaderProgram;
import net.minecraft.client.gl.ShaderProgramKey;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import com.zerovisual.module.impl.utilities.ClickGui;
import net.minecraft.text.MutableText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

public final class Render2D {
	private static final ShaderProgramKey ROUNDED_RECT = new ShaderProgramKey(
		Identifier.of(ZeroVisualClient.MOD_ID, "core/rounded_rect"), VertexFormats.POSITION_TEXTURE_COLOR, Defines.EMPTY);

	private static final float SECTOR_EDGE = 0.6f;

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

	private static final ShaderProgramKey GLASS = new ShaderProgramKey(
		Identifier.of(ZeroVisualClient.MOD_ID, "core/glass"), VertexFormats.POSITION_TEXTURE_COLOR, Defines.EMPTY);

	public static boolean glass(DrawContext ctx,float x,float y,float w,float h,float r,float strength,int top,int bottom) {
		if (glassTexture==0) return false;
		ctx.draw();
		int previous = RenderSystem.getShaderTexture(0);
		try {
			RenderSystem.setShaderTexture(0,glassTexture);
			return shape(ctx.getMatrices().peek().getPositionMatrix(),x,y,w,h,r,-strength,0,top,top,bottom,bottom);
		} finally { RenderSystem.setShaderTexture(0,previous); }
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
		draw(ctx, x, y, w, h, radius, 0, softness, color, color, color, color);
	}

	public static void circle(DrawContext ctx, float cx, float cy, float r, int color) {
		rect(ctx, cx - r, cy - r, r * 2, r * 2, r, color);
	}

	public static void sector(DrawContext ctx, float cx, float cy, float inner, float outer, float from, float to, int innerColor, int outerColor) {
		if (alpha <= 0) return;
		ctx.draw();
		Matrix4f m = ctx.getMatrices().peek().getPositionMatrix();
		RenderSystem.setShader(net.minecraft.client.gl.ShaderProgramKeys.POSITION_COLOR);
		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_COLOR);
		sectorMesh((x, y, color) -> buffer.vertex(m, x, y, 0).color(color), cx, cy, inner, outer, from, to, applyAlpha(innerColor), applyAlpha(outerColor));
		BufferRenderer.drawWithGlobalProgram(buffer.end());
		RenderSystem.disableBlend();
	}

	private static void draw(DrawContext ctx, float x, float y, float w, float h, float radius, float thickness, float softness,
							 int topLeft, int topRight, int bottomRight, int bottomLeft) {
		if (w <= 0 || h <= 0 || alpha <= 0) return;
		ctx.draw();
		if (!shape(ctx.getMatrices().peek().getPositionMatrix(), x, y, w, h, radius, thickness, softness,
			topLeft, topRight, bottomRight, bottomLeft)) {
			ctx.fill((int) x, (int) y, (int) (x + w), (int) (y + h), applyAlpha(topLeft));
		}
	}

	public static boolean shape(Matrix4f m, float x, float y, float w, float h, float radius, float thickness, float softness,
								int topLeft, int topRight, int bottomRight, int bottomLeft) {
		ShaderProgram shader = RenderSystem.setShader(thickness < 0 ? GLASS : ROUNDED_RECT);
		if (shader == null) return false;

		float hw = w / 2f;
		float hh = h / 2f;
		setUniform(shader, "Size", hw, hh);
		setUniform(shader, "Radius", Math.min(radius, Math.min(hw, hh)));
		setUniform(shader, "Thickness", thickness);
		setUniform(shader, "Softness", softness);

		float pad = softness + 1f;
		float x0 = x - pad, y0 = y - pad, x1 = x + w + pad, y1 = y + h + pad;
		float u = hw + pad, v = hh + pad;

		RenderSystem.enableBlend();
		RenderSystem.defaultBlendFunc();
		BufferBuilder buffer = Tessellator.getInstance().begin(VertexFormat.DrawMode.QUADS, VertexFormats.POSITION_TEXTURE_COLOR);
		buffer.vertex(m, x0, y0, 0).texture(-u, -v).color(applyAlpha(topLeft));
		buffer.vertex(m, x0, y1, 0).texture(-u, v).color(applyAlpha(bottomLeft));
		buffer.vertex(m, x1, y1, 0).texture(u, v).color(applyAlpha(bottomRight));
		buffer.vertex(m, x1, y0, 0).texture(u, -v).color(applyAlpha(topRight));
		BufferRenderer.drawWithGlobalProgram(buffer.end());
		RenderSystem.disableBlend();
		return true;
	}

	private static void setUniform(ShaderProgram shader, String name, float... values) {
		GlUniform uniform = shader.getUniform(name);
		if (uniform == null) return;
		if (values.length == 2) uniform.set(values[0], values[1]);
		else uniform.set(values[0]);
	}

	private static int applyAlpha(int argb) {
		if (alpha >= 1f) return argb;
		int a = Math.round(((argb >>> 24) & 0xFF) * alpha);
		return (a << 24) | (argb & 0x00FFFFFF);
	}

	private interface Corner {
		void put(float x, float y, int color);
	}

	private static void sectorMesh(Corner out, float cx, float cy, float inner, float outer, float from, float to, int innerColor, int outerColor) {
		float[] radii = {inner - SECTOR_EDGE, inner, outer, outer + SECTOR_EDGE};
		int steps = Math.max(1, (int) Math.ceil((to - from) * outer / 4));
		for (int j = 0; j < 3; j++) {
			for (int i = -1; i <= steps; i++) {
				sectorCorner(out, cx, cy, radii, j, i, steps, from, to, innerColor, outerColor);
				sectorCorner(out, cx, cy, radii, j, i + 1, steps, from, to, innerColor, outerColor);
				sectorCorner(out, cx, cy, radii, j + 1, i + 1, steps, from, to, innerColor, outerColor);
				sectorCorner(out, cx, cy, radii, j + 1, i, steps, from, to, innerColor, outerColor);
			}
		}
	}

	private static void sectorCorner(Corner out, float cx, float cy, float[] radii, int j, int i, int steps, float from, float to, int innerColor, int outerColor) {
		float r = radii[j];
		float side = SECTOR_EDGE / Math.max(r, 1);
		float angle = i < 0 ? from - side : i > steps ? to + side : from + (to - from) * i / steps;
		int color = ColorUtil.lerp(innerColor, outerColor, Math.max(0, Math.min(1, (r - radii[1]) / (radii[2] - radii[1]))));
		boolean edge = j == 0 || j == 3 || i < 0 || i > steps;
		out.put(cx + (float) Math.cos(angle) * r, cy + (float) Math.sin(angle) * r, edge ? color & 0x00FFFFFF : color);
	}

	public static TextRenderer font() {
		return MinecraftClient.getInstance().textRenderer;
	}

	@Nullable
	private static Identifier currentFont() {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return null;
		return client.modules().get(ClickGui.class).getFontId();
	}

	public static Text styled(String text) {
		Identifier font = currentFont();
		MutableText literal = Text.literal(text);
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
		ctx.getMatrices().push();
		ctx.getMatrices().translate(x, y, 0);
		ctx.drawText(font(), styled(text), 0, 0, c, shadow);
		ctx.getMatrices().pop();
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
