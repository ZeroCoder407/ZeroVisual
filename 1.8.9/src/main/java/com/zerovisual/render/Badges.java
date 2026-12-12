package com.zerovisual.render;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.emote.Looks;
import com.zerovisual.module.impl.visuals.Nametags;
import com.zerovisual.util.Vec3d;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.entity.player.EntityPlayer;
import org.joml.Matrix4f;

/** The small ZeroVisual plate above the name tag of every player in the room who runs the mod. */
public final class Badges {
	private static final float SCALE = 0.0165f;

	private Badges() {
	}

	public static void render(WorldRenderContext context) {
		if (!com.zerovisual.module.impl.cosmetics.Social.showsBadges()) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.theWorld == null || mc.thePlayer == null) return;
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		boolean styled = client.modules().get(Nametags.class).isEnabled();
		float lift = styled ? 0.82f : 0.36f;

		float delta = context.tickCounter().getTickDelta(true);
		Vec3d cam = context.camera().getPos();
		String text = "ZeroVisual";
		float width = mc.fontRendererObj.getStringWidth(text);
		float pad = 4;

		for (Object entry : mc.theWorld.playerEntities) {
			if (!(entry instanceof AbstractClientPlayer)) continue;
			AbstractClientPlayer player = (AbstractClientPlayer) entry;
			if (player == mc.thePlayer || player.isInvisible() || !Looks.known(player.getUniqueID())) continue;
			Vec3d pos = Vec3d.lerpedPos(player, delta).add(0, player.height + 0.5 + lift, 0);
			boolean seeThrough = !player.isSneaking();
			Matrix4f m = WorldRender.billboard(pos, cam, context.camera().getRotation()).scale(SCALE, -SCALE, SCALE);
			int dark = 0xA80C0C12;
			WorldRender.shape(m, -width / 2 - pad, -4, width + pad * 2, 10, 3, 0, 0, dark, dark, dark, dark);
			int accent = 0xFF8B5CF6;
			WorldRender.shape(m, -width / 2 - pad, 4.6f, width + pad * 2, 1, 0.5f, 0, 0, accent, accent, accent, accent);
			WorldRender.text(m, text, -width / 2, -3.5f, 0xFFEDEDF5, 0, seeThrough, false);
		}
	}
}
