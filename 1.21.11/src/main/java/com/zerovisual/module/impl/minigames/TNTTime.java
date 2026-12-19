package com.zerovisual.module.impl.minigames;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.Render2D;
import com.zerovisual.render.WorldContext;
import com.zerovisual.render.WorldRender;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public final class TNTTime extends Module {
	public TNTTime() {
		super("TNTTime", "BedWars: show a countdown above each primed TNT", Category.MINIGAMES);
	}

	public void render(WorldContext context) {
		if (mc.level == null || mc.player == null) return;
		List<PrimedTnt> nearby = mc.level.getEntitiesOfClass(PrimedTnt.class, mc.player.getBoundingBox().inflate(16));
		if (nearby.isEmpty()) return;
		float tickDelta = context.tickCounter().getGameTimeDeltaPartialTick(true);
		Vec3 cam = context.camera().position();
		Font font = mc.font;
		float s = 0.025f;
		for (PrimedTnt t : nearby) {
			float seconds = Math.max(0, t.getFuse() - tickDelta) / 20f;
			String label = String.format(Locale.ROOT, "%.2fs", seconds);
			int color = seconds <= 1 ? 0xFFFF5959 : seconds <= 2 ? 0xFFFFCD55 : 0xFFFFFFFF;
			Vec3 pos = t.getPosition(tickDelta);
			Component text = Render2D.styled(label);
			Matrix4f m = new Matrix4f()
				.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y) + 1.38f, (float) (pos.z - cam.z))
				.rotate(context.camera().rotation())
				.scale(s, -s, s);
			WorldRender.text(m, text, -font.width(text) / 2f, 0, color, 0x66000000, false, true);
		}
	}
}
