package com.zerovisual.mixins165;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.cosmetics.Cape;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** The ZeroVisual cape on the local player (Cape module). */
@Mixin(AbstractClientPlayerEntity.class)
public class AbstractClientPlayerEntityMixin {
	@ModifyReturnValue(method = "getCapeTexture", at = @At("RETURN"))
	private Identifier zerovisual$cape(Identifier original) {
		if ((Object) this != MinecraftClient.getInstance().player) return original;
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return original;
		Identifier cape = client.modules().get(Cape.class).capeTexture();
		return cape != null ? cape : original;
	}
}
