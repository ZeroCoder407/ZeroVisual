package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.visuals.ViewModel;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.item.HeldItemRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Moves and scales the first-person item (ViewModel). */
@Mixin(HeldItemRenderer.class)
public class HeldItemRendererMixin {
	@Inject(method = "renderFirstPersonItem", at = @At("HEAD"))
	private void zerovisual$viewModelPush(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress,
										  ItemStack item, float equipProgress, MatrixStack matrices, VertexConsumerProvider vertexConsumers,
										  int light, CallbackInfo ci) {
		matrices.push();
		ViewModel viewModel = ZeroVisualClient.get().modules().get(ViewModel.class);
		if (!viewModel.isEnabled()) return;
		Arm arm = hand == Hand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
		float side = arm == Arm.RIGHT ? 1f : -1f;
		matrices.translate(viewModel.x.getFloat() * side, viewModel.y.getFloat(), viewModel.z.getFloat());
		float s = viewModel.scale.getFloat();
		matrices.scale(s, s, s);
	}

	@Inject(method = "renderFirstPersonItem", at = @At("RETURN"))
	private void zerovisual$viewModelPop(AbstractClientPlayerEntity player, float tickDelta, float pitch, Hand hand, float swingProgress,
										 ItemStack item, float equipProgress, MatrixStack matrices, VertexConsumerProvider vertexConsumers,
										 int light, CallbackInfo ci) {
		matrices.pop();
	}
}
