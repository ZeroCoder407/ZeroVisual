package com.zerovisual.module.impl.utilities;

import com.zerovisual.friend.FriendManager;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.BooleanSetting;

/**
 * Friends are marked with .friends commands: the name tag gets a green mark and FightHelper does not treat them
 * as threats. This module only holds the two switches and the list display in the module menu.
 */
public class Friends extends Module {
	public final BooleanSetting badge = add(new BooleanSetting("Name tag badge", true));
	public final BooleanSetting ignoreThreats = add(new BooleanSetting("Never a threat", true));

	public Friends() {
		super("Friends", "Players marked with .friends add <name>", Category.UTILITIES);
		setEnabled(true);
	}

	@Override
	public void onKeyPressed() {
		// no toggle: the module is a switch panel for the friend list
	}

	@Override
	public boolean isToggleable() {
		return false;
	}

	public static boolean showsBadge() {
		Friends module = com.zerovisual.ZeroVisualClient.get().modules().get(Friends.class);
		return module.isEnabled() && module.badge.get();
	}

	public static boolean ignoresThreats() {
		Friends module = com.zerovisual.ZeroVisualClient.get().modules().get(Friends.class);
		return module.isEnabled() && module.ignoreThreats.get();
	}

	public static boolean isFriend(String name) {
		return ignoresThreats() && FriendManager.isFriend(name);
	}
}
