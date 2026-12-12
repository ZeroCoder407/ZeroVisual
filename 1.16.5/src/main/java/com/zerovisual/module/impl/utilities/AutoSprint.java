package com.zerovisual.module.impl.utilities;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;

/**
 * Holds the sprint key for you while moving forward, exactly like holding Ctrl.
 * Vanilla still decides whether you can sprint (hunger, using items, sneaking...).
 */
public class AutoSprint extends Module {
	public AutoSprint() {
		super("AutoSprint", "Sprint automatically while moving forward", Category.UTILITIES);
	}

	@Override
	public void onTick() {
		if (mc.player == null) return;
		// with vanilla "Sprint: Toggle" the key is sticky: pressing it every tick would flip sprint on and off
		if (mc.options.sprintToggled) return;
		KeyBinding sprint = mc.options.keySprint;
		sprint.setPressed(mc.options.keyForward.isPressed() || physicallyHeld(sprint));
	}

	@Override
	protected void onDisable() {
		if (!mc.options.sprintToggled) {
			mc.options.keySprint.setPressed(physicallyHeld(mc.options.keySprint));
		}
	}

	private boolean physicallyHeld(KeyBinding binding) {
		InputUtil.Key key = KeyBindingHelper.getBoundKeyOf(binding);
		return key.getCategory() == InputUtil.Type.KEYSYM && InputUtil.isKeyPressed(mc.getWindow().getHandle(), key.getCode());
	}
}
