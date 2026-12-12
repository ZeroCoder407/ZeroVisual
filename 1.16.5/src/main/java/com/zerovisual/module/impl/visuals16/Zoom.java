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

/** OptiFine-style zoom while the key is held; applied to the world camera projection. */
public class Zoom extends Module {
	private static KeyBinding zoomKey;

	public final KeySetting key = add(new KeySetting("Key", () -> zoomKey));
	public final NumberSetting factor = add(new NumberSetting("Factor", 4, 1.5, 10, 0.5));
	public final BooleanSetting smooth = add(new BooleanSetting("Smooth", true));

	private final Anim anim = new Anim(14f, 1f);
	public final BooleanSetting scroll = add(new BooleanSetting("Scroll", true));
	private float scrolled = -1;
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

	public double applyFov(double fov) {
		if (!isZooming() || mc.player == null) {
			scrolled = -1;
			anim.set(1f);
			updateVisibility(1f);
			return fov;
		}
		float target = scrolled > 0 ? scrolled : factor.getFloat();
		float divisor = smooth.get() ? anim.update(target) : target;
		updateVisibility(divisor);
		return Math.max(1, fov / divisor);
	}

	private void updateVisibility(float divisor) {
		if (divisor == applied) return;
		applied = divisor;
		if (mc.world != null) mc.worldRenderer.scheduleTerrainUpdate();
	}

	public boolean scroll(double amount) {
		if (!scroll.get() || !isZooming() || amount == 0) return false;
		float current = scrolled > 0 ? scrolled : factor.getFloat();
		scrolled = Math.max(1.5f, Math.min(50f, current * (amount > 0 ? 1.25f : 0.8f)));
		return true;
	}

	@Override
	protected void onDisable() {
		scrolled = -1;
		anim.set(1f);
		updateVisibility(1f);
	}
}
