package com.zerovisual.mixin;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.friend.FriendManager;
import com.zerovisual.module.impl.hud.Notifications;
import net.minecraft.client.entity.EntityPlayerSP;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** .friends add/remove/list is handled locally and never reaches the server. */
@Mixin(EntityPlayerSP.class)
public class EntityPlayerSPMixin {
	@Inject(method = "sendChatMessage", at = @At("HEAD"), cancellable = true)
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
