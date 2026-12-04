package com.zerovisual.mixins16;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.impl.visuals16.NoWeather;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** A client-side clear sky. The gradients are declared on World, which ClientWorld inherits. */
@Mixin(World.class)
public class NoWeatherMixin {
	@Inject(method = "getRainGradient(F)F", at = @At("HEAD"), cancellable = true)
	private void zerovisual$noRain(float delta, CallbackInfoReturnable<Float> ci) {
		if (enabled()) ci.setReturnValue(0f);
	}

	@Inject(method = "getThunderGradient(F)F", at = @At("HEAD"), cancellable = true)
	private void zerovisual$noThunder(float delta, CallbackInfoReturnable<Float> ci) {
		if (enabled()) ci.setReturnValue(0f);
	}

	private static boolean enabled() {
		ZeroVisualClient client = ZeroVisualClient.get();
		return client != null && client.modules().get(NoWeather.class).isEnabled();
	}
}
