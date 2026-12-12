package com.zerovisual.module.impl.visuals;

import com.zerovisual.friend.FriendManager;
import com.zerovisual.module.Category;
import com.zerovisual.module.impl.utilities.Friends;
import com.zerovisual.module.Module;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.Render2D;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.ColorSetting;
import com.zerovisual.setting.NumberSetting;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.Locale;

/**
 * Replaces the vanilla player name tags with styled ones (health, ping).
 * Tags are drawn where the game itself decided to show a name tag (EntityRendererMixin),
 * so hidden team name tags stay hidden and sneaking players are not visible through walls.
 */
public class Nametags extends Module {
	public final NumberSetting scale = add(new NumberSetting("Scale", 1, 0.5, 2, 0.1));
	public final BooleanSetting health = add(new BooleanSetting("Health", true));
	public final BooleanSetting ping = add(new BooleanSetting("Ping", false));
	public final BooleanSetting items = add(new BooleanSetting("Items", true));
	public final BooleanSetting self = add(new BooleanSetting("Self", false));
	public final ColorSetting friendColor = add(new ColorSetting("Friend background", 0xFF14532D));

	public Nametags() {
		super("Nametags", "Styled player name tags with health, ping and armor", Category.VISUALS);
	}

	/** The local player's vanilla label is normally absent, so draw it in third person. */
	public void renderSelf(WorldRenderContext context) {
		if (!self.get() || mc.player == null || mc.options.getPerspective() == Perspective.FIRST_PERSON
			|| mc.player.isInvisible()) return;
		float delta = context.tickDelta();
		PlayerEntity player = mc.player;
		Vec3d cam = context.camera().getPos();
		double x = player.lastRenderX + (player.getX() - player.lastRenderX) * delta;
		double y = player.lastRenderY + (player.getY() - player.lastRenderY) * delta;
		double z = player.lastRenderZ + (player.getZ() - player.lastRenderZ) * delta;
		MatrixStack matrices = context.matrixStack();
		matrices.push();
		matrices.translate(x - cam.x, y - cam.y, z - cam.z);
		VertexConsumerProvider.Immediate consumers = mc.getBufferBuilders().getEntityVertexConsumers();
		drawTag(player, player.getDisplayName(), matrices, consumers, 0xF000F0);
		consumers.draw();
		matrices.pop();
	}

	/** EntityRendererMixin calls this at the entity origin, before vanilla label transforms. */
	public void drawTag(PlayerEntity player, Text text, MatrixStack matrices, VertexConsumerProvider consumers, int light) {
		matrices.push();
		matrices.translate(0, player.getHeight() + 0.5f, 0);
		matrices.multiply(mc.getEntityRenderDispatcher().getRotation());
		float sc = 0.025f * scale.getFloat();
		matrices.scale(-sc, -sc, sc);

		boolean friend = player != null && Friends.showsBadge() && FriendManager.isFriend(player.getGameProfile().getName());
		Text hpText = null;
		int hpColor = 0xFFFFFFFF;
		if (health.get()) {
			float value = player.getHealth() + player.getAbsorptionAmount();
			String hp = value % 1 == 0 ? String.valueOf((int) value) : String.format(Locale.ROOT, "%.1f", value);
			hpText = Render2D.styled(hp + " ♥");
			float ratio = Math.min(1, player.getHealth() / Math.max(1, player.getMaxHealth()));
			hpColor = ratio > 0.6f ? 0xFF4ADE80 : ratio > 0.3f ? 0xFFFACC15 : 0xFFF43F5E;
			if (player.getAbsorptionAmount() > 0) hpColor = 0xFFFBBF24;
		}
		Text pingText = ping.get() ? Render2D.styled(ping(player) + "ms") : null;
		float gap = 5;
		float w = mc.textRenderer.getWidth(text);
		if (hpText != null) w += gap + mc.textRenderer.getWidth(hpText);
		if (pingText != null) w += gap + mc.textRenderer.getWidth(pingText);
		float x = -w / 2f;
		org.joml.Matrix4f model = Render2D.toMatrix(matrices.peek().getModel());
		int bg = friend ? ColorUtil.withAlpha(friendColor.get(), 0.63f) : 0xA00C0C12;
		Render2D.shapeRaw(model, x - 5, -3, w + 10, 12, 4, 0, 0, bg, bg, bg, bg);
		Render2D.shapeRaw(model, x - 2, 6.5f, w + 4, 1, 0.5f, 0, 0,
			ColorUtil.fade(0xFF388CFF, 0.9f), ColorUtil.fade(0xFFB050F5, 0.9f),
			ColorUtil.fade(0xFFB050F5, 0.9f), ColorUtil.fade(0xFF388CFF, 0.9f));
		float tx = x;
		mc.textRenderer.draw(text, tx, 0, 0xFFFFFFFF, false, matrices.peek().getModel(), consumers, false, 0, light);
		tx += mc.textRenderer.getWidth(text);
		tx += gap;
		if (hpText != null) {
			mc.textRenderer.draw(hpText, tx, 0, hpColor, false, matrices.peek().getModel(), consumers, false, 0, light);
			tx += mc.textRenderer.getWidth(hpText) + gap;
		}
		if (pingText != null)
			mc.textRenderer.draw(pingText, tx, 0, 0xFFA1A1B5, false, matrices.peek().getModel(), consumers, false, 0, light);

		if (items.get()) {
			EquipmentSlot[] slots = {EquipmentSlot.MAINHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET, EquipmentSlot.OFFHAND};
			int shown = 0;
			for (EquipmentSlot slot : slots) if (!player.getEquippedStack(slot).isEmpty()) shown++;
			int ix = -shown * 8;
			for (EquipmentSlot slot : slots) {
				ItemStack stack = player.getEquippedStack(slot);
				if (stack.isEmpty()) continue;
				matrices.push();
				matrices.translate(ix + 8, -13, 0);
				matrices.scale(14, -14, 14);
				mc.getItemRenderer().renderItem(stack, ModelTransformation.Mode.GUI,
					light, OverlayTexture.DEFAULT_UV, matrices, consumers);
				matrices.pop();
				if (stack.isDamaged() && stack.getMaxDamage() > 0) {
					float bx = ix + 2;
					Render2D.shapeRaw(model, bx, -5.5f, 12, 1.5f, 0.5f, 0, 0,
						0xFF000000, 0xFF000000, 0xFF000000, 0xFF000000);
					float ratio = 1f - stack.getDamage() / (float) stack.getMaxDamage();
					int color = ratio > 0.6f ? 0xFF4ADE80 : ratio > 0.3f ? 0xFFFACC15 : 0xFFF43F5E;
					float width = 12f * ratio;
					Render2D.shapeRaw(model, bx, -5.5f, width, 1.5f, 0.5f, 0, 0,
						color, color, color, color);
				}
				ix += 16;
			}
		}

		matrices.pop();
	}

	private static int ping(PlayerEntity player) {
		if (mc.getNetworkHandler() == null) return 0;
		PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(player.getUuid());
		return entry == null ? 0 : entry.getLatency();
	}
}
