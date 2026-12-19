package com.zerovisual.module.impl.visuals;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.NumberSetting;

public class FullBright extends Module {
	public final NumberSetting brightness = add(new NumberSetting("Brightness", 10, 1, 15, 0.5));

	public FullBright() {
		super("FullBright", "Unlimited brightness: see in the dark", Category.VISUALS);
	}
}
