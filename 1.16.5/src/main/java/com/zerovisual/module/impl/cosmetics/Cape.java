package com.zerovisual.module.impl.cosmetics;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.BooleanSetting;
import net.minecraft.util.Identifier;

public class Cape extends Module {
	public static final Identifier TEXTURE = new Identifier(ZeroVisualClient.MOD_ID, "textures/cape/zerovisual.png");

	public final BooleanSetting elytra = add(new BooleanSetting("Elytra", true));

	public Cape() {
		super("Cape", "ZeroVisual cape (only you can see it)", Category.COSMETICS);
		setEnabled(true);
	}

	public Identifier capeTexture() {
		return isEnabled() ? TEXTURE : null;
	}
}
