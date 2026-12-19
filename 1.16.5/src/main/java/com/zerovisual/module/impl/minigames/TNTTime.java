package com.zerovisual.module.impl.minigames;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import java.util.List;
import java.util.Locale;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.TntEntity;
import net.minecraft.util.math.Quaternion;
import net.minecraft.util.math.Vec3d;

public final class TNTTime extends Module {
	public TNTTime() {
		super("TNTTime", "BedWars: show a countdown above each primed TNT", Category.MINIGAMES);
	}

	public void render(WorldRenderContext context) {
		if (mc.world == null || mc.player == null) return;
		List<TntEntity> nearby = mc.world.getEntitiesByClass(TntEntity.class, mc.player.getBoundingBox().expand(16), e -> true);
		if (nearby.isEmpty()) return;
		float tickDelta = context.tickDelta();
		Vec3d cam = context.camera().getPos();
		VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();
		TextRenderer font = mc.textRenderer;
		float s = 0.025f;
		for (TntEntity t : nearby) {
			float seconds = Math.max(0, t.getFuse() - tickDelta) / 20f;
			String label = String.format(Locale.ROOT, "%.2fs", seconds);
			int color = seconds <= 1 ? 0xFFFF5959 : seconds <= 2 ? 0xFFFFCD55 : 0xFFFFFFFF;
			Vec3d pos = new Vec3d(t.prevX + (t.getX()-t.prevX)*tickDelta, t.prevY + (t.getY()-t.prevY)*tickDelta, t.prevZ + (t.getZ()-t.prevZ)*tickDelta);
			Quaternion q = context.camera().getRotation();
			net.minecraft.util.math.Matrix4f m = new net.minecraft.util.math.Matrix4f(context.matrixStack().peek().getModel());
			m.multiply(net.minecraft.util.math.Matrix4f.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y) + 1.38f, (float) (pos.z - cam.z)));
			m.multiply(new net.minecraft.util.math.Matrix4f(q));
			m.multiply(net.minecraft.util.math.Matrix4f.scale(-s, -s, s));
			font.draw(label, -font.getWidth(label) / 2f, 0, color, true, m, consumers, false, 0x66000000, 0xF000F0);
		}
		consumers.draw();
	}
}
