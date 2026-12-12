package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.cosmetics.TotemPop;
import com.zerovisual.module.impl.visuals.ShieldColor;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** After the packet was moved to the main thread: shield breaks for ShieldColor. */
@Mixin(ClientPlayNetworkHandler.class)
public class ClientPlayNetworkHandlerMixin {
	/** Entity status codes in 1.16.5. */
	private static final int BREAK_SHIELD = 30, USE_TOTEM = 35;

	@Shadow
	private ClientWorld world;


	@Inject(method = "onEntityStatus", at = @At("TAIL"))
	private void zerovisual$shieldBreak(EntityStatusS2CPacket packet, CallbackInfo ci) {
		if (world == null) return;
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		Entity entity = packet.getEntity(world);
		if (entity == null) return;
		if (packet.getStatus() == BREAK_SHIELD) client.modules().get(ShieldColor.class).onShieldBreak(entity);
		else if (packet.getStatus() == USE_TOTEM) client.modules().get(TotemPop.class).onPop(entity);
	}
}
