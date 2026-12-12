package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.visuals.ShieldColor;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.ItemRenderer;
import net.minecraft.client.render.model.json.ModelTransformation;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Selects the shield tint row for items held by living entities. */
@Mixin(ItemRenderer.class)
public class ItemRendererMixin {
	@ModifyVariable(
		method = "renderItem(Lnet/minecraft/entity/LivingEntity;Lnet/minecraft/item/ItemStack;Lnet/minecraft/client/render/model/json/ModelTransformation$Mode;ZLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;Lnet/minecraft/world/World;II)V",
		at = @At("HEAD"), argsOnly = true, index = 9)
	private int zerovisual$shieldOverlay(int overlay, LivingEntity holder, ItemStack stack,
			ModelTransformation.Mode mode, boolean leftHanded, MatrixStack matrices,
			VertexConsumerProvider consumers, World world, int light) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return overlay;
		int tint = client.modules().get(ShieldColor.class).overlayFor(stack, holder);
		return tint < 0 ? overlay : tint;
	}
}
