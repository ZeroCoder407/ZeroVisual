package com.zerovisual.module.impl.utilities;

import com.mojang.blaze3d.platform.InputConstants;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;

public class AutoSprint extends Module {
	public AutoSprint() {
		super("AutoSprint", "Sprint automatically while moving forward", Category.UTILITIES);
	}

	@Override
	public void onTick() {
		if (mc.player == null) return;

		if (mc.options.toggleSprint().get()) return;
		KeyMapping sprint = mc.options.keySprint;
		sprint.setDown(mc.options.keyUp.isDown() || physicallyHeld(sprint));
	}

	@Override
	protected void onDisable() {
		if (!mc.options.toggleSprint().get()) {
			mc.options.keySprint.setDown(physicallyHeld(mc.options.keySprint));
		}
	}

	private boolean physicallyHeld(KeyMapping binding) {
		InputConstants.Key key = KeyMappingHelper.getBoundKeyOf(binding);
		return key.getType() == InputConstants.Type.KEYSYM && InputConstants.isKeyDown(net.minecraft.client.Minecraft.getInstance().getWindow(), key.getValue());
	}
}
