package com.zerovisual.module.impl.utilities;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.friend.FriendManager;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.BooleanSetting;

/** Players marked with .friends add <name>: a green mark in the name tag and no threat warnings. */
public class Friends extends Module {
	public final BooleanSetting badge = add(new BooleanSetting("Name tag badge", true));
	public final BooleanSetting ignoreThreats = add(new BooleanSetting("Never a threat", true));

	public Friends() {
		super("Friends", "Players marked with .friends add <name>", Category.UTILITIES);
		setEnabled(true);
	}

	@Override
	public void onKeyPressed() {
	}

	@Override
	public boolean isToggleable() {
		return false;
	}

	public static boolean showsBadge() {
		Friends module = ZeroVisualClient.get().modules().get(Friends.class);
		return module.isEnabled() && module.badge.get();
	}

	public static boolean ignoresThreats() {
		Friends module = ZeroVisualClient.get().modules().get(Friends.class);
		return module.isEnabled() && module.ignoreThreats.get();
	}

	public static boolean isFriend(String name) {
		return ignoresThreats() && FriendManager.isFriend(name);
	}
}
