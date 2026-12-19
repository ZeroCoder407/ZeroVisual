package com.zerovisual.module.impl.utilities;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.BooleanSetting;

public class PlayWithFriends extends Module {

	public final BooleanSetting noLicense = add(new BooleanSetting("Without license", false));

	public PlayWithFriends() {
		super("PlayWithFriends", "Friends join your world directly, no server or VPN", Category.UTILITIES);
		setEnabled(true);
	}
}
