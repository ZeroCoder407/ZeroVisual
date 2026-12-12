package com.zerovisual.module.impl.cosmetics;

import com.zerovisual.emote.Emote;
import com.zerovisual.emote.EmoteManager;
import com.zerovisual.emote.EmoteSync;
import com.zerovisual.emote.Looks;
import com.zerovisual.gui.EmoteWheelScreen;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.pwf.PwfManager;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.KeySetting;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.network.ServerInfo;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

/** The emote wheel: hold the key, point at an emote, let go. Players with ZeroVisual see it through the relay. */
public class EmoteMenu extends Module {
	private static KeyBinding emoteKey;
	private static final int INVITE_RANGE = 24;

	public final KeySetting key = add(new KeySetting("Key", () -> emoteKey));
	public final BooleanSetting thirdPerson = add(new BooleanSetting("Third person", true));
	public final BooleanSetting sync = add(new BooleanSetting("Show to other players", true));

	private Perspective savedCamera;
	private boolean wasPlaying;
	private final java.util.Set<java.util.UUID> invited = new java.util.HashSet<>();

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

	/** Where the relay room comes from: the shared world, the test room or the server address. */
	public static String place() {
		String room = PwfManager.room();
		if (room != null) return "pwf:" + room;
		String dev = System.getProperty("zerovisual.devRoom");
		if (dev != null) return "dev:" + dev;
		ServerInfo server = mc.getCurrentServerEntry();
		return server != null ? "server:" + server.address.toLowerCase(Locale.ROOT) : null;
	}

	public void play(Emote emote) {
		if (mc.player == null) return;
		EmoteManager.play(mc.player.getUuid(), emote);
		if (sync.get()) EmoteSync.sendPlay(emote.id());
	}

	public void stop() {
		if (mc.player == null) return;
		EmoteManager.stop(mc.player.getUuid());
		if (sync.get()) EmoteSync.sendStop();
	}

	@Override
	protected void onDisable() {
		stop();
		EmoteSync.setRoom(null, null);
		Looks.clear();
		invited.clear();
	}

	@Override
	public void onTick() {
		if (mc.player == null) {
			EmoteSync.setRoom(null, null);
			EmoteManager.clear();
			Looks.clear();
			invited.clear();
			savedCamera = null;
			wasPlaying = false;
			return;
		}
		boolean music = com.zerovisual.ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.utilities.MusicMenu.class).wantsRoom();
		EmoteSync.setRoom(sync.get() || music ? place() : null, mc.player.getUuid());
		Looks.tick(sync.get() || music, Social.sharesMine());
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
			if (sync.get()) EmoteSync.sendStop();
			if (savedCamera != null) mc.options.setPerspective(savedCamera);
			savedCamera = null;
		}
		wasPlaying = playing;
		inviteToGroups();
	}

	private void inviteToGroups() {
		Emote mine = EmoteManager.current(mc.player.getUuid());
		for (var player : mc.world.getPlayers()) {
			java.util.UUID id = player.getUuid();
			Emote emote = EmoteManager.current(id);
			if (emote == null || !emote.group()) invited.remove(id);
			else if (player != mc.player && (mine == null || !mine.group())
				&& mc.player.squaredDistanceTo(player) < INVITE_RANGE * INVITE_RANGE && invited.add(id)) {
				com.zerovisual.ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.hud.Notifications.class)
					.notify(net.minecraft.client.resource.language.I18n.translate("zerovisual.emote.group"),
						net.minecraft.client.resource.language.I18n.translate("zerovisual.emote.invite", player.getName().getString()), true);
			}
		}
	}

	private boolean movementPressed() {
		return mc.options.keyForward.isPressed() || mc.options.keyBack.isPressed() || mc.options.keyLeft.isPressed()
			|| mc.options.keyRight.isPressed() || mc.options.keyJump.isPressed()
			|| mc.options.keyAttack.isPressed() || mc.options.keyUse.isPressed();
	}
}
