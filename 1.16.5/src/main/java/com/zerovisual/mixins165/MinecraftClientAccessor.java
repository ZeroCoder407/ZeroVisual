package com.zerovisual.mixins165;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Session;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Offline accounts swap the session of the running client. */
@Mixin(MinecraftClient.class)
public interface MinecraftClientAccessor {
	@Accessor("session")
	void zerovisual$setSession(Session session);
}
