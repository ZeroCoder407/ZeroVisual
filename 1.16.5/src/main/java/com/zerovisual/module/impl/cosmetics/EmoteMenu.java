package com.zerovisual.module.impl.cosmetics;

import com.zerovisual.emote.Emote;
import com.zerovisual.emote.EmoteManager;
import com.zerovisual.emote.LookSync;
import com.zerovisual.gui.EmoteWheelScreen;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.KeySetting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

/** The emote wheel: hold the key, point at an emote, let go. Players with ZeroVisual see it through the relay. */
public class EmoteMenu extends Module {
	private static KeyBinding emoteKey;

	public final KeySetting key = add(new KeySetting("Key", () -> emoteKey));
	public final BooleanSetting thirdPerson = add(new BooleanSetting("Third person", true));
	public final BooleanSetting sync = add(new BooleanSetting("Show to other players", true));

	private Perspective savedCamera;
	private boolean wasPlaying;

	public EmoteMenu() {
		super("EmoteMenu", "Emote wheel: dances and gestures (B by default)", Category.COSMETICS);
		setEnabled(true);
	}

	public static void registerKeyBinding() {
		emoteKey = KeyBindingHelper.registerKeyBinding(new KeyBinding(
			"key.zerovisual.emotes", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_B, "category.zerovisual"));
	}

	public static boolean isKeyHeld() {
		if (emoteKey == null) return false;
		InputUtil.Key bound = KeyBindingHelper.getBoundKeyOf(emoteKey);
		return bound.getCategory() == InputUtil.Type.KEYSYM && InputUtil.isKeyPressed(mc.getWindow().getHandle(), bound.getCode());
	}

	public void play(Emote emote) {
		if (mc.player == null) return;
		EmoteManager.play(mc.player.getUuid(), emote);
		if (sync.get()) LookSync.sendPlay(emote.id());
	}

	public void stop() {
		if (mc.player == null) return;
		EmoteManager.stop(mc.player.getUuid());
		if (sync.get()) LookSync.sendStop();
	}

	@Override
	protected void onDisable() {
		stop();
	}

	@Override
	public void onTick() {
		if (mc.player == null) {
			EmoteManager.clear();
			savedCamera = null;
			wasPlaying = false;
			return;
		}
		if (mc.currentScreen == null && emoteKey != null && emoteKey.isPressed()) {
			mc.openScreen(new EmoteWheelScreen(this));
		}
		boolean playing = EmoteManager.current(mc.player.getUuid()) != null;
		if (playing && movementPressed()) {
			stop();
			playing = false;
		}
		if (playing && !wasPlaying && thirdPerson.get() && mc.options.getPerspective() == Perspective.FIRST_PERSON) {
			savedCamera = Perspective.FIRST_PERSON;
			mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
		}
		if (!playing && wasPlaying) {
			if (sync.get()) LookSync.sendStop();
			if (savedCamera != null) mc.options.setPerspective(savedCamera);
			savedCamera = null;
		}
		wasPlaying = playing;
	}

	private boolean movementPressed() {
		return mc.options.keyForward.isPressed() || mc.options.keyBack.isPressed() || mc.options.keyLeft.isPressed()
			|| mc.options.keyRight.isPressed() || mc.options.keyJump.isPressed();
	}
}
