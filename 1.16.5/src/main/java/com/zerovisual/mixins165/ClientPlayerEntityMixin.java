package com.zerovisual.mixins165;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.friend.FriendManager;
import com.zerovisual.module.impl.hud.Notifications;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Outgoing chat belongs to the player entity on Minecraft 1.16.5. */
@Mixin(ClientPlayerEntity.class)
public class ClientPlayerEntityMixin {
	/** .friends add/remove/list is handled locally and never reaches the server. */
	@Inject(method = "sendChatMessage(Ljava/lang/String;)V", at = @At("HEAD"), cancellable = true)
	private void zerovisual$friendsCommand(String message, CallbackInfo ci) {
		String answer = FriendManager.command(message);
		if (answer == null) return;
		ci.cancel();
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client != null) {
			Notifications notifications = client.modules().get(Notifications.class);
			if (notifications.isEnabled()) notifications.notify("Friends", answer, true);
		}
	}

}
