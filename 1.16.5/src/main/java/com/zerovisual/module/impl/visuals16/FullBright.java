package com.zerovisual.module.impl.visuals16;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.NumberSetting;

/** Unlimited brightness: raises the vanilla gamma while it is on, puts it back after. */
public class FullBright extends Module {
	public final NumberSetting brightness = add(new NumberSetting("Brightness", 10, 1, 15, 0.5));
	private double savedGamma = Double.NaN;

	public FullBright() {
		super("FullBright", "Unlimited brightness: see in the dark", Category.VISUALS);
	}

	@Override
	protected void onEnable() {
		// Config loading can enable modules while MinecraftClient is still constructing.
		savedGamma = Double.NaN;
	}

	@Override
	protected void onDisable() {
		restoreGamma();
	}

	/** Prevent the temporary brightness from leaking into options.txt on game shutdown. */
	public void restoreGamma() {
		if (mc.options != null && !Double.isNaN(savedGamma)) mc.options.gamma = savedGamma;
	}

	@Override
	public void onTick() {
		if (mc.options == null) return;
		if (Double.isNaN(savedGamma)) savedGamma = mc.options.gamma;
		mc.options.gamma = mc.world != null ? brightness.get() : savedGamma;
	}
}
