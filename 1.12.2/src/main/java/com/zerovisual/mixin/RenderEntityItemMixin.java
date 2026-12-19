package com.zerovisual.mixin;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.performance.LiteDrops;
import com.zerovisual.module.impl.visuals.ItemPhysics;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.entity.RenderEntityItem;
import net.minecraft.client.renderer.block.model.IBakedModel;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(RenderEntityItem.class)
public abstract class RenderEntityItemMixin {
	@Shadow
	protected abstract int getModelCount(ItemStack stack);

	@Inject(method = "getModelCount", at = @At("HEAD"), cancellable = true)
	private void zerovisual$liteDrops(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client != null && client.modules().get(LiteDrops.class).isEnabled()) cir.setReturnValue(1);
	}

	@Inject(method = "transformModelCount", at = @At("HEAD"), cancellable = true)
	private void zerovisual$itemPhysics(EntityItem item, double x, double y, double z, float partialTicks, IBakedModel model,
										CallbackInfoReturnable<Integer> cir) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null || !client.modules().get(ItemPhysics.class).isEnabled()) return;
		ItemStack stack = item.getItem();
		if (stack == null || stack.isEmpty() || stack.getItem() == null) return;
		boolean block = model.isGui3d();
		float scaleY = model.getItemCameraTransforms().getTransform(ItemCameraTransforms.TransformType.GROUND).scale.y;

		float yaw = (float) Math.toDegrees(item.hoverStart * 2f);
		if (item.onGround) {
			if (block) {

				GlStateManager.translate((float) x, (float) y + 0.25f * scaleY, (float) z);
				GlStateManager.rotate(yaw, 0, 1, 0);
			} else {

				GlStateManager.translate((float) x, (float) y + 0.02f, (float) z);
				GlStateManager.rotate(yaw, 0, 1, 0);
				GlStateManager.rotate(-90, 1, 0, 0);
			}
		} else {

			float vx = (float) item.motionX, vz = (float) item.motionZ;
			float speed = (float) Math.sqrt(vx * vx + vz * vz);
			float facing = speed > 0.01f ? (float) Math.toDegrees(Math.atan2(vx, vz)) : yaw;
			float flip = (item.getAge() + partialTicks) * (12f + Math.min(speed, 1f) * 60f) + item.hoverStart * 57f;
			GlStateManager.translate((float) x, (float) y + 0.25f * scaleY, (float) z);
			GlStateManager.rotate(facing, 0, 1, 0);
			GlStateManager.rotate(flip, 1, 0, 0);
			if (!block) GlStateManager.rotate(-90, 1, 0, 0);
			GlStateManager.translate(0, -0.25f * scaleY, 0);
		}
		GlStateManager.color(1, 1, 1, 1);
		cir.setReturnValue(getModelCount(stack));
	}
}
