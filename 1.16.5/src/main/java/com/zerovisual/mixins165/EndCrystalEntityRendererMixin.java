package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.performance.CrystalOptimizer;
import net.minecraft.client.render.entity.EndCrystalEntityRenderer;
import net.minecraft.entity.decoration.EndCrystalEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Quaternion;
import net.minecraft.util.math.Vec3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/** Rendering only: a still crystal without its healing beam. */
@Mixin(EndCrystalEntityRenderer.class)
public class EndCrystalEntityRendererMixin {
	private static CrystalOptimizer zerovisual$optimizer() {
		ZeroVisualClient client = ZeroVisualClient.get();
		return client == null ? null : client.modules().get(CrystalOptimizer.class);
	}

	@Redirect(method = "render(Lnet/minecraft/entity/decoration/EndCrystalEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/EndCrystalEntityRenderer;getYOffset(Lnet/minecraft/entity/decoration/EndCrystalEntity;F)F"))
	private float zerovisual$bob(EndCrystalEntity entity, float tickDelta) {
		CrystalOptimizer optimizer = zerovisual$optimizer();
		return optimizer != null && optimizer.isEnabled() && optimizer.still.get() ? 0 : EndCrystalEntityRenderer.getYOffset(entity, tickDelta);
	}

	@Redirect(method = "render(Lnet/minecraft/entity/decoration/EndCrystalEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/Vec3f;getDegreesQuaternion(F)Lnet/minecraft/util/math/Quaternion;"))
	private Quaternion zerovisual$spin(Vec3f axis, float degrees) {
		CrystalOptimizer optimizer = zerovisual$optimizer();
		return axis.getDegreesQuaternion(optimizer != null && optimizer.isEnabled() && optimizer.still.get() ? 0 : degrees);
	}

	@Redirect(method = "render(Lnet/minecraft/entity/decoration/EndCrystalEntity;FFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/decoration/EndCrystalEntity;getBeamTarget()Lnet/minecraft/util/math/BlockPos;"))
	private BlockPos zerovisual$beam(EndCrystalEntity entity) {
		CrystalOptimizer optimizer = zerovisual$optimizer();
		return optimizer != null && optimizer.isEnabled() && optimizer.noBeam.get() ? null : entity.getBeamTarget();
	}
}
