package com.zerovisual.module.impl.visuals;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.NumberSetting;

public class CinematicCamera extends Module {
	public final NumberSetting smoothness = add(new NumberSetting("Smoothness", 1, 0.3, 4, 0.1));

	public CinematicCamera() {
		super("CinematicCamera", "Smooth camera like in OptiFine, for filming", Category.VISUALS);
	}

	public double smoothingTime(double time) {
		return isEnabled() ? time / smoothness.get() : time;
	}

	@Override
	public void onTick() {
		mc.options.smoothCameraEnabled = true;
	}

	@Override
	protected void onDisable() {
		mc.options.smoothCameraEnabled = false;
	}
}
