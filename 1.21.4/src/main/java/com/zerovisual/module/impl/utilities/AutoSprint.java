package com.zerovisual.module.impl.utilities;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

public class AutoSprint extends Module {
	public AutoSprint() {
		super("AutoSprint", "Sprint automatically while moving forward", Category.UTILITIES);
	}

	@Override
	public void onTick() {
		if (mc.player == null) return;

		if (mc.options.getSprintToggled().getValue()) return;
		KeyBinding sprint = mc.options.sprintKey;
		sprint.setPressed(mc.options.forwardKey.isPressed() || physicallyHeld(sprint));
	}

	@Override
	protected void onDisable() {
		if (!mc.options.getSprintToggled().getValue()) {
			mc.options.sprintKey.setPressed(physicallyHeld(mc.options.sprintKey));
		}
	}

	private boolean physicallyHeld(KeyBinding binding) {
		InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(binding);
		return key.getCategory() == InputUtil.Type.KEYSYM && InputUtil.isKeyPressed(mc.getWindow().getHandle(), key.getCode());
	}
}
