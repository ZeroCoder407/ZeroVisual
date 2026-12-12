package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.visuals.Nametags;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Replaces the vanilla player name tag with the styled one. */
@Mixin(EntityRenderer.class)
public class EntityRendererMixin {
	@Inject(method = "renderLabelIfPresent", at = @At("HEAD"), cancellable = true)
	private void zerovisual$nametags(Entity entity, Text text, MatrixStack matrices, VertexConsumerProvider consumers, int light, CallbackInfo ci) {
		// Mini me borrows the owner profile, but is a cosmetic model, not another player.
		if (entity == com.zerovisual.module.impl.cosmetics.Pet.posedEntity) {
			ci.cancel();
			return;
		}
		if (!(entity instanceof PlayerEntity player)) return;
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		Nametags nametags = client.modules().get(Nametags.class);
		if (!nametags.isEnabled()) return;
		if (player == MinecraftClient.getInstance().player) {
			if (nametags.self.get()) ci.cancel();
			return;
		}
		nametags.drawTag(player, text, matrices, consumers, light);
		ci.cancel();
	}
}
