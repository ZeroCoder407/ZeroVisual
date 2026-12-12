package com.zerovisual.render;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.emote.Looks;
import com.zerovisual.module.impl.visuals.Nametags;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/** The small ZeroVisual plate above the name tag of every player in the room who runs the mod. */
public final class Badges {
	private static final float SCALE = 0.0165f;

	private Badges() {
	}

	public static void render(WorldContext context) {
		if (!com.zerovisual.module.impl.cosmetics.Social.showsBadges()) return;
		Minecraft mc = Minecraft.getInstance();
		if (mc.level == null || mc.player == null) return;
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		boolean styled = client.modules().get(Nametags.class).isEnabled();
		float lift = styled ? 0.82f : 0.36f;

		float delta = context.tickCounter().getGameTimeDeltaPartialTick(true);
		Camera camera = context.camera();
		Vec3 cam = camera.position();
		Component text = Render2D.styled("ZeroVisual");
		float width = mc.font.width(text);
		float pad = 4;

		for (AbstractClientPlayer player : mc.level.players()) {
			if (player == mc.player || player.isInvisible() || !Looks.known(player.getUUID())) continue;
			Vec3 label = player.getAttachments().getNullable(EntityAttachment.NAME_TAG, 0, player.getYRot(delta));
			if (label == null) continue;
			Vec3 pos = player.getPosition(delta).add(label);
			boolean seeThrough = !player.isShiftKeyDown();
			Matrix4f m = new Matrix4f()
				.translate((float) (pos.x - cam.x), (float) (pos.y + lift - cam.y), (float) (pos.z - cam.z))
				.rotate(camera.rotation())
				.scale(SCALE, -SCALE, SCALE);
			int dark = 0xA80C0C12;
			WorldRender.shape(m, -width / 2 - pad, -4, width + pad * 2, 10, 3, 0, 0, dark, dark, dark, dark, seeThrough);
			int accent = 0xFF8B5CF6;
			WorldRender.shape(m, -width / 2 - pad, 4.6f, width + pad * 2, 1, 0.5f, 0, 0, accent, accent, accent, accent, seeThrough);
			WorldRender.text(m, text, -width / 2, -3.5f, 0xFFEDEDF5, 0, seeThrough, false);
		}
	}
}
