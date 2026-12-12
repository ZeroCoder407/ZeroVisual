package com.zerovisual.module.impl.visuals;

import com.mojang.blaze3d.systems.RenderSystem;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.ColorSetting;
import com.zerovisual.setting.NumberSetting;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.render.BufferBuilder;
import net.minecraft.client.render.BufferRenderer;
import net.minecraft.client.render.Tessellator;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Matrix4f;
import net.minecraft.util.math.Vec3d;

/**
 * Colors the hitbox of the entity under the crosshair. With F3+B the vanilla box of that entity is recolored
 * (EntityRenderDispatcherMixin); without it the box can be drawn anyway. The crosshair target is only ever an
 * entity you can see and reach, and the box is hidden behind blocks like any other line.
 */
public class HitboxColor extends Module {
	public final BooleanSetting useAccent = add(new BooleanSetting("Accent color", true));
	public final ColorSetting color = add(new ColorSetting("Color", 0xFFF43F5E)
		.visibleWhen(() -> !useAccent.get()));
	public final BooleanSetting withoutF3 = add(new BooleanSetting("Without F3+B", true));
	public final NumberSetting lineWidth = add(new NumberSetting("Line width", 2, 1, 5, 0.5)
		.visibleWhen(withoutF3::get));

	public HitboxColor() {
		super("HitboxColor", "Colored hitbox of the player or mob under the crosshair", Category.VISUALS);
	}

	public int boxColor() {
		return (useAccent.get() ? Theme.accent() : color.get()) | 0xFF000000;
	}

	/** EntityRenderDispatcherMixin: the vanilla hitbox of this entity gets {@link #boxColor()}. */
	public boolean recolors(Entity entity) {
		return isEnabled() && entity == mc.targetedEntity;
	}

	/** Own box when the vanilla hitboxes are off. */
	public void render(WorldRenderContext context) {
		if (!withoutF3.get() || mc.getEntityRenderDispatcher().shouldRenderHitboxes()) return;
		Entity target = mc.targetedEntity;
		if (target == null || target.isInvisible()) return;
		float tickDelta = context.tickDelta();
		Vec3d cam = context.camera().getPos();
		Vec3d offset = lerped(target, tickDelta).subtract(target.getPos()).subtract(cam);
		Box box = target.getBoundingBox().offset(offset);
		int c = boxColor();
		Matrix4f m = new Matrix4f();

		RenderSystem.enableBlend();
		RenderSystem.disableTexture();
		RenderSystem.defaultBlendFunc();
		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(false);
		RenderSystem.lineWidth(lineWidth.getFloat());
		BufferBuilder lines = Tessellator.getInstance().getBuffer();
		lines.begin(3, VertexFormats.POSITION_COLOR);
		float x1 = (float) box.minX, y1 = (float) box.minY, z1 = (float) box.minZ, x2 = (float) box.maxX, y2 = (float) box.maxY, z2 = (float) box.maxZ;
		float[][] edges = {
			{x1, y1, z1, x2, y1, z1}, {x2, y1, z1, x2, y1, z2}, {x2, y1, z2, x1, y1, z2}, {x1, y1, z2, x1, y1, z1},
			{x1, y2, z1, x2, y2, z1}, {x2, y2, z1, x2, y2, z2}, {x2, y2, z2, x1, y2, z2}, {x1, y2, z2, x1, y2, z1},
			{x1, y1, z1, x1, y2, z1}, {x2, y1, z1, x2, y2, z1}, {x2, y1, z2, x2, y2, z2}, {x1, y1, z2, x1, y2, z2}
		};
		for (float[] e : edges) {
			lines.vertex(m, e[0], e[1], e[2]).color((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, (c >>> 24) & 0xFF).next();
			lines.vertex(m, e[3], e[4], e[5]).color((c >> 16) & 0xFF, (c >> 8) & 0xFF, c & 0xFF, (c >>> 24) & 0xFF).next();
		}
		lines.end();
		BufferRenderer.draw(lines);
		RenderSystem.lineWidth(1f);
		RenderSystem.depthMask(true);
		RenderSystem.enableTexture();
		RenderSystem.disableBlend();
	}

	private static Vec3d lerped(Entity p, float delta) {
		return new Vec3d(
			p.prevX + (p.getX() - p.prevX) * delta,
			p.prevY + (p.getY() - p.prevY) * delta,
			p.prevZ + (p.getZ() - p.prevZ) * delta);
	}
}
