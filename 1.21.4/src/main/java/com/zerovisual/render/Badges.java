package com.zerovisual.render;

import com.mojang.blaze3d.systems.RenderSystem;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.emote.Looks;
import com.zerovisual.module.impl.visuals.Nametags;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.entity.EntityAttachmentType;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/** The small ZeroVisual plate above the name tag of every player in the room who runs the mod. */
public final class Badges {
	private static final float SCALE = 0.0165f;

	private Badges() {
	}

	public static void render(WorldRenderContext context) {
		if (!com.zerovisual.module.impl.cosmetics.Social.showsBadges()) return;
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc.world == null || mc.player == null) return;
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		boolean styled = client.modules().get(Nametags.class).isEnabled();
		float lift = styled ? 0.82f : 0.36f;

		float delta = context.tickCounter().getTickDelta(true);
		Vec3d cam = context.camera().getPos();
		Matrix4f view = new Matrix4f(context.positionMatrix());
		VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();
		Text text = Render2D.styled("ZeroVisual");
		float width = mc.textRenderer.getWidth(text);
		float pad = 4;

		RenderSystem.enableDepthTest();
		RenderSystem.depthMask(false);
		for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
			if (player == mc.player || player.isInvisible() || !Looks.known(player.getUuid())) continue;
			Vec3d label = player.getAttachments().getPointNullable(EntityAttachmentType.NAME_TAG, 0, player.getLerpedYaw(delta));
			if (label == null) continue;
			Vec3d pos = player.getLerpedPos(delta).add(label);
			Matrix4f m = new Matrix4f(view)
				.translate((float) (pos.x - cam.x), (float) (pos.y + lift - cam.y), (float) (pos.z - cam.z))
				.rotate(context.camera().getRotation())
				.scale(SCALE, -SCALE, SCALE);
			int dark = 0xA80C0C12;
			Render2D.shape(m, -width / 2 - pad, -4, width + pad * 2, 10, 3, 0, 0, dark, dark, dark, dark);
			int accent = 0xFF8B5CF6;
			Render2D.shape(m, -width / 2 - pad, 4.6f, width + pad * 2, 1, 0.5f, 0, 0, accent, accent, accent, accent);
			mc.textRenderer.draw(text, -width / 2, -3.5f, 0xFFEDEDF5, false, m, consumers,
				net.minecraft.client.font.TextRenderer.TextLayerType.NORMAL, 0, LightmapTextureManager.MAX_LIGHT_COORDINATE);
		}
		consumers.draw();
		RenderSystem.depthMask(true);
	}
}
