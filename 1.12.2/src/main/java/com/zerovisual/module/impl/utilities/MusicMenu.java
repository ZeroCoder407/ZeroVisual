package com.zerovisual.module.impl.utilities;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.emote.EmoteSync;
import com.zerovisual.gui.MusicScreen;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.module.impl.cosmetics.EmoteMenu;
import com.zerovisual.module.impl.hud.Notifications;
import com.zerovisual.music.MusicPlayer;
import com.zerovisual.music.MusicQueue;
import com.zerovisual.music.MusicRoom;
import com.zerovisual.music.MusicTrack;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.KeySetting;
import com.zerovisual.setting.NumberSetting;
import com.zerovisual.util.Lang;
import net.minecraft.util.SoundCategory;
import net.minecraft.client.settings.KeyBinding;
import net.minecraftforge.fml.client.registry.ClientRegistry;
import org.lwjgl.input.Keyboard;

public class MusicMenu extends Module {
	private static KeyBinding musicKey;

	public final KeySetting key = add(new KeySetting("Key", () -> musicKey));
	public final NumberSetting volume = add(new NumberSetting("Volume", 50, 0, 100, 1));
	public final BooleanSetting muted = add(new BooleanSetting("Mute", false));
	public final BooleanSetting share = add(new BooleanSetting("Listen together", true));
	public final BooleanSetting muteGameMusic = add(new BooleanSetting("Mute game music", true));
	public final BooleanSetting autoplay = add(new BooleanSetting("Autoplay next", true));

	public final BooleanSetting systemPlayer = add(new BooleanSetting("System player", true));

	public MusicMenu() {
		super("MusicMenu", "Music player: search Audius and Jamendo, listen together with friends (M by default)", Category.UTILITIES);
		setEnabled(true);

		if (!Boolean.getBoolean("zerovisual.noBrowser")) com.zerovisual.music.YouTubeLink.setOpener(url -> org.lwjgl.Sys.openURL(url));
		MusicPlayer.setListener(new MusicPlayer.Listener() {
			@Override
			public void onFinished(MusicTrack track) {
				mc.addScheduledTask(() -> finished());
			}

			@Override
			public void onFailed(MusicTrack track, String reason) {
				mc.addScheduledTask(() -> failed(track, reason));
			}
		});
	}

	public static void registerKeyBinding() {
		musicKey = new KeyBinding("key.zerovisual.music", Keyboard.KEY_M, "category.zerovisual");
		ClientRegistry.registerKeyBinding(musicKey);
	}

	public static boolean isMusicKey(int keyCode) {
		return musicKey != null && keyCode != 0 && musicKey.getKeyCode() == keyCode;
	}

	public boolean wantsRoom() {
		return isEnabled() && share.get();
	}

	@Override
	protected void onDisable() {
		com.zerovisual.music.BrowserMusic.stop();
		com.zerovisual.music.SystemMedia.tick(false);
		MusicPlayer.stop();
		MusicQueue.clear();
		MusicRoom.unfollow();
		MusicRoom.tick(false);
	}

	@Override
	public void onTick() {
		MusicPlayer.setVolume(volume.getFloat() / 100f);
		MusicPlayer.setMaster(mc.gameSettings.getSoundLevel(SoundCategory.MASTER));
		MusicPlayer.setMuted(muted.get());
		com.zerovisual.music.YouTubeLink.tick();
		com.zerovisual.music.SystemMedia.tick(systemPlayer.get());

		String language = mc.gameSettings.language;
		com.zerovisual.music.MusicCatalog.setRegion(language.length() >= 5 ? language.substring(3, 5) : "us");
		while (musicKey.isPressed()) {
			if (mc.currentScreen == null) mc.displayGuiScreen(new MusicScreen(null));
		}
		boolean inWorld = mc.player != null;

		if (!ZeroVisualClient.get().modules().get(EmoteMenu.class).isEnabled()) {
			EmoteSync.setRoom(inWorld && share.get() ? EmoteMenu.place() : null, inWorld ? mc.player.getUniqueID() : null);
		}
		MusicRoom.tick(inWorld && share.get());
		if (muteGameMusic.get() && MusicPlayer.current() != null && !MusicPlayer.isPaused()) mc.getSoundHandler().stop("", SoundCategory.MUSIC);
	}

	private void finished() {

		if (MusicRoom.following() != null) return;
		if (!autoplay.get() || !MusicQueue.next()) MusicPlayer.stop();
	}

	private void failed(MusicTrack track, String reason) {
		ZeroVisualClient.get().modules().get(Notifications.class).notify(
			Lang.get("zerovisual.music.failed"), track.title, false);
		if (MusicRoom.following() != null || !MusicQueue.next()) MusicPlayer.stop();
	}
}
