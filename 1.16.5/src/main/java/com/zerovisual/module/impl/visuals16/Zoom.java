package com.zerovisual.module.impl.visuals16;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.Anim;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.KeySetting;
import com.zerovisual.setting.NumberSetting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** OptiFine-style zoom while the key is held; the FOV option is changed directly on 1.16.5. */
public class Zoom extends Module {
	private static KeyBinding zoomKey;

	public final KeySetting key = add(new KeySetting("Key", () -> zoomKey));
	public final NumberSetting factor = add(new NumberSetting("Factor", 4, 1.5, 10, 0.5));
	public final BooleanSetting smooth = add(new BooleanSetting("Smooth", true));

	private final Anim anim = new Anim(14f, 1f);
	private double baseFov = -1;
	private float applied = 1f;

	public Zoom() {
		super("Zoom", "Zoom the camera while the key is held (C by default)", Category.VISUALS);
		setEnabled(true);
	}

	public static void registerKeyBinding() {
		zoomKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
			"key.zerovisual.zoom", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_C, "category.zerovisual"));
	}

	public boolean isZooming() {
		return isEnabled() && zoomKey != null && zoomKey.isPressed() && mc.currentScreen == null;
	}

	@Override
	public void onTick() {
		if (mc.player == null) return;
		boolean zooming = isZooming();
		if (!zooming) {
			anim.set(1f);
			if (baseFov >= 0 && applied != 1f) {
				mc.options.fov = baseFov;
				applied = 1f;
			}
			baseFov = mc.options.fov;
			return;
		}
		if (baseFov < 0) baseFov = mc.options.fov;
		float divisor = smooth.get() ? anim.update(factor.getFloat()) : factor.getFloat();
		if (divisor == applied) return;
		mc.options.fov = Math.max(1, baseFov / divisor);
		applied = divisor;
	}

	@Override
	protected void onDisable() {
		if (baseFov >= 0) mc.options.fov = baseFov;
		applied = 1f;
	}
}
