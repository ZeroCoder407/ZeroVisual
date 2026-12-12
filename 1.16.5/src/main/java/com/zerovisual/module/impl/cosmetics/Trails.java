package com.zerovisual.module.impl.cosmetics;

import com.zerovisual.gui.Theme;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.WorldRender;
import com.zerovisual.setting.NumberSetting;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.Deque;

/** A glowing ribbon following your player, fading out along its length. */
public class Trails extends Module {
	public final NumberSetting length = add(new NumberSetting("Length", 1.2, 0.3, 3, 0.1));
	public final NumberSetting height = add(new NumberSetting("Height", 0.5, 0.1, 1.5, 0.05));

	private final Deque<Point> points = new ArrayDeque<>();

	public Trails() {
		super("Trails", "Glowing trail behind the player", Category.COSMETICS);
	}

	@Override
	protected void onDisable() {
		points.clear();
	}

	public void render(WorldRenderContext context) {
		if (mc.player == null) return;
		long now = System.currentTimeMillis();
		float tickDelta = context.tickDelta();
		Vec3d pos = lerped(mc.player, tickDelta);

		// sample at most every 15 ms and only when moving
		Point last = points.peekLast();
		if (last == null || (now - last.time > 15 && last.pos.squaredDistanceTo(pos) > 0.0004)) {
			points.addLast(new Point(pos, now));
		}
		long life = Math.round(length.get() * 1000);
		while (!points.isEmpty() && now - points.peekFirst().time > life) points.removeFirst();
		if (points.size() < 2) return;

		Vec3d cam = context.camera().getPos();
		boolean firstPerson = !context.camera().isThirdPerson();
		float h = height.getFloat();
		float base = 0.15f;
		int accent = Theme.accent();
		int light = Theme.accentLight();

		Matrix4f id = new Matrix4f();
		WorldRender.quads(q -> {
			Point prev = null;
			float prevAlpha = 0;
			for (Point p : points) {
				if (firstPerson && now - p.time < 200) {
					prev = p;
					prevAlpha = 0;
					continue;
				}
				float age = (now - p.time) / (float) life;
				float alpha = (1f - age) * 0.6f;
				int color = ColorUtil.lerp(light, accent, age);
				int low = ColorUtil.withAlpha(color, alpha * 0.3f), high = ColorUtil.withAlpha(color, alpha);
				if (prev != null && prevAlpha > 0) {
					float x0 = (float) (prev.pos.x - cam.x), y0 = (float) (prev.pos.y - cam.y), z0 = (float) (prev.pos.z - cam.z);
					float x1 = (float) (p.pos.x - cam.x), y1 = (float) (p.pos.y - cam.y), z1 = (float) (p.pos.z - cam.z);
					int plow = ColorUtil.withAlpha(ColorUtil.lerp(light, accent, (now - prev.time) / (float) life), prevAlpha * 0.3f);
					int phigh = ColorUtil.withAlpha(ColorUtil.lerp(light, accent, (now - prev.time) / (float) life), prevAlpha);
					// two triangles of the ribbon segment
					q.vertex(id, x0, y0 + base, z0, plow);
					q.vertex(id, x0, y0 + base + h, z0, phigh);
					q.vertex(id, x1, y1 + base + h, z1, high);
					q.vertex(id, x1, y1 + base, z1, low);
				}
				prev = p;
				prevAlpha = alpha;
			}
		});
	}

	private static Vec3d lerped(net.minecraft.entity.Entity p, float delta) {
		return new Vec3d(
			p.prevX + (p.getX() - p.prevX) * delta,
			p.prevY + (p.getY() - p.prevY) * delta,
			p.prevZ + (p.getZ() - p.prevZ) * delta);
	}

	private record Point(Vec3d pos, long time) {
	}
}
