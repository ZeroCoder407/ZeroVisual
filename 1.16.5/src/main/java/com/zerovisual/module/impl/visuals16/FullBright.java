package com.zerovisual.module.impl.visuals16;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.NumberSetting;

/** Unlimited brightness: raises the vanilla gamma while it is on, puts it back after. */
public class FullBright extends Module {
	public final NumberSetting brightness = add(new NumberSetting("Brightness", 10, 1, 15, 0.5));
	private double savedGamma = 1;

	public FullBright() {
		super("FullBright", "Unlimited brightness: see in the dark", Category.VISUALS);
	}

	@Override
	protected void onEnable() {
		savedGamma = mc.options.gamma;
	}

	@Override
	protected void onDisable() {
		mc.options.gamma = savedGamma;
	}

	@Override
	public void onTick() {
		if (mc.world != null) mc.options.gamma = brightness.get();
	}
}
