package com.zerovisual.module.impl.cosmetics;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.BooleanSetting;

/**
 * The social part of the cosmetics: shares the own halo, wings and hat with the other ZeroVisual players in the
 * relay room and shows theirs. A separate switch, so the cosmetics can be worn privately.
 */
public class Social extends Module {
	public final BooleanSetting share = add(new BooleanSetting("Share my cosmetics", true));
	public final BooleanSetting others = add(new BooleanSetting("Show others' cosmetics", true));
	public final BooleanSetting badges = add(new BooleanSetting("ZeroVisual badges", true));

	public Social() {
		super("Social", "Share your cosmetics with other ZeroVisual players and see theirs", Category.COSMETICS);
		setEnabled(true);
	}

	public static boolean showsOthers() {
		Social social = find();
		return social != null && social.isEnabled() && social.others.get();
	}

	public static boolean showsBadges() {
		Social social = find();
		return social != null && social.isEnabled() && social.badges.get();
	}

	public static boolean sharesMine() {
		Social social = find();
		return social != null && social.isEnabled() && social.share.get();
	}

	private static Social find() {
		ZeroVisualClient client = ZeroVisualClient.get();
		return client == null ? null : client.modules().get(Social.class);
	}
}
