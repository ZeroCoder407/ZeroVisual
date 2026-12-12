package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.performance.LiteDrops;
import com.zerovisual.module.impl.visuals.ItemPhysics;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.entity.ItemEntityRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.Quaternion;
import net.minecraft.util.math.Vec3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes dropped stacks cheaper and gives dropped items grounded and flying poses. */
@Mixin(ItemEntityRenderer.class)
public class ItemEntityRendererMixin {
	@Inject(method = "getRenderedAmount", at = @At("HEAD"), cancellable = true)
	private void zerovisual$liteDrops(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client != null && client.modules().get(LiteDrops.class).isEnabled()) cir.setReturnValue(1);
	}

	@Redirect(method = "render(Lnet/minecraft/entity/ItemEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;translate(DDD)V", ordinal = 0))
	private void zerovisual$height(MatrixStack matrices, double x, double y, double z,
			ItemEntity entity, float yaw, float tickDelta, MatrixStack outer, VertexConsumerProvider consumers, int light) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client != null && client.modules().get(ItemPhysics.class).isEnabled()) {
			y = entity.isOnGround() ? (entity.getStack().getItem() instanceof net.minecraft.item.BlockItem ? 0.25 : 0.03) : 0.25;
		}
		matrices.translate(x, y, z);
	}

	@Redirect(method = "render(Lnet/minecraft/entity/ItemEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;multiply(Lnet/minecraft/util/math/Quaternion;)V", ordinal = 0))
	private void zerovisual$pose(MatrixStack matrices, Quaternion vanilla,
			ItemEntity entity, float yaw, float tickDelta, MatrixStack outer, VertexConsumerProvider consumers, int light) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null || !client.modules().get(ItemPhysics.class).isEnabled()) {
			matrices.multiply(vanilla);
			return;
		}
		float facing = entity.uniqueOffset * 2f;
		if (!entity.isOnGround()) {
			double vx = entity.getVelocity().x, vz = entity.getVelocity().z;
			double speed = Math.sqrt(vx * vx + vz * vz);
			if (speed > 0.01) facing = (float) Math.atan2(vx, vz);
			matrices.multiply(Vec3f.POSITIVE_Y.getRadialQuaternion(facing));
			matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion((entity.getItemAge() + tickDelta) * (12f + (float) Math.min(speed, 1) * 60f)));
		} else {
			matrices.multiply(Vec3f.POSITIVE_Y.getRadialQuaternion(facing));
		}
		if (!(entity.getStack().getItem() instanceof net.minecraft.item.BlockItem))
			matrices.multiply(Vec3f.POSITIVE_X.getDegreesQuaternion(-90));
	}
}
