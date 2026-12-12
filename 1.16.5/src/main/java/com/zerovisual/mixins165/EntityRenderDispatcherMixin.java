package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.performance.EntityCulling;
import com.zerovisual.module.impl.visuals.HitboxColor;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(EntityRenderDispatcher.class)
public class EntityRenderDispatcherMixin {
	/** EntityCulling skips entities beyond its distance. */
	@Inject(method = "shouldRender", at = @At("HEAD"), cancellable = true)
	private <E extends Entity> void zerovisual$culling(E entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> cir) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		if (client.modules().get(com.zerovisual.module.impl.cosmetics.KillEffect.class).isHidden(entity)) {
			cir.setReturnValue(false);
			return;
		}
		EntityCulling culling = client.modules().get(EntityCulling.class);
		if (culling.isEnabled() && culling.hides(entity, x, y, z)) cir.setReturnValue(false);
	}

	/** HitboxColor: the F3+B box of the entity under the crosshair gets the module color. */
	@ModifyArgs(method = "render(Lnet/minecraft/entity/Entity;DDDFFLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/EntityRenderDispatcher;renderHitbox(Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/entity/Entity;F)V", ordinal = 0))
	private void zerovisual$hitboxColor(Args args) {
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		HitboxColor hitbox = client.modules().get(HitboxColor.class);
		Entity entity = args.get(2);
		if (!hitbox.recolors(entity)) return;
		args.set(1, new com.zerovisual.render.RecolorVertexConsumer(args.get(1), hitbox.boxColor()));
	}
}
