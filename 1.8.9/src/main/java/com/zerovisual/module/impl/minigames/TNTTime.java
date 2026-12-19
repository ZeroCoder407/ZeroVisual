package com.zerovisual.module.impl.minigames;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.WorldRender;
import com.zerovisual.render.WorldRenderContext;
import com.zerovisual.util.Vec3d;
import java.util.List;
import java.util.Locale;
import net.minecraft.entity.item.EntityTNTPrimed;
import org.joml.Matrix4f;

public final class TNTTime extends Module implements com.zerovisual.ZeroVisualClient.WorldEffect {
	public TNTTime() {
		super("TNTTime", "BedWars: show a countdown above each primed TNT", Category.MINIGAMES);
	}

	public void render(WorldRenderContext context) {
		if (mc.theWorld == null || mc.thePlayer == null) return;
		List<EntityTNTPrimed> nearby = mc.theWorld.getEntitiesWithinAABB(EntityTNTPrimed.class, mc.thePlayer.getEntityBoundingBox().expand(16,16,16));
		if (nearby.isEmpty()) return;
		float tickDelta = context.tickCounter().getTickDelta(true);
		Vec3d cam = context.camera().getPos();
		float s = 0.025f;
		WorldRender.begin();
		try {
			for (EntityTNTPrimed t : nearby) {
				float seconds = Math.max(0, t.fuse - tickDelta) / 20f;
				String label = String.format(Locale.ROOT, "%.2fs", seconds);
				int color = seconds <= 1 ? 0xFFFF5959 : seconds <= 2 ? 0xFFFFCD55 : 0xFFFFFFFF;
				Vec3d pos = Vec3d.lerpedPos(t, tickDelta);
				Matrix4f m = new Matrix4f()
					.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y) + 1.38f, (float) (pos.z - cam.z))
					.rotate(context.camera().getRotation())
					.scale(s, -s, s);
				WorldRender.text(m, label, -mc.fontRendererObj.getStringWidth(label) / 2f, 0, color, 0x66000000, false, true);
			}
		} finally {
			WorldRender.end();
		}
	}
}
