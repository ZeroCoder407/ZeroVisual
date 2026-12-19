package com.zerovisual.module.impl.minigames;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.Render2D;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.TntEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public final class TNTTime extends Module {
	public TNTTime() {
		super("TNTTime", "BedWars: show a countdown above each primed TNT", Category.MINIGAMES);
	}

	public void render(WorldRenderContext context) {
		if (mc.world == null || mc.player == null) return;
		List<TntEntity> nearby = mc.world.getEntitiesByClass(TntEntity.class, mc.player.getBoundingBox().expand(16), e -> true);
		if (nearby.isEmpty()) return;
		float tickDelta = context.tickCounter().getTickDelta(true);
		Vec3d cam = context.camera().getPos();
		VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();
		TextRenderer font = mc.textRenderer;
		float s = 0.025f;
		for (TntEntity t : nearby) {
			float seconds = Math.max(0, t.getFuse() - tickDelta) / 20f;
			String label = String.format(Locale.ROOT, "%.2fs", seconds);
			int color = seconds <= 1 ? 0xFFFF5959 : seconds <= 2 ? 0xFFFFCD55 : 0xFFFFFFFF;
			Vec3d pos = t.getLerpedPos(tickDelta);
			Text text = Render2D.styled(label);
			Matrix4f m = new Matrix4f()
				.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y) + 1.38f, (float) (pos.z - cam.z))
				.rotate(context.camera().getRotation())
				.scale(s, -s, s);
			font.draw(text, -font.getWidth(text) / 2f, 0, color, true, m, consumers, TextRenderer.TextLayerType.NORMAL, 0x66000000,
				LightmapTextureManager.MAX_LIGHT_COORDINATE);
		}
		consumers.draw();
	}
}
