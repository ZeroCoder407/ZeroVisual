package com.zerovisual.module;

import com.zerovisual.module.impl.cosmetics.EmoteMenu;
import com.zerovisual.module.impl.visuals16.FullBright;
import com.zerovisual.module.impl.visuals16.NoWeather;
import com.zerovisual.module.impl.visuals16.Zoom;
import com.zerovisual.module.impl.cosmetics.Halo;
import com.zerovisual.module.impl.cosmetics.Wings;
import com.zerovisual.module.impl.hud.ArmorHud;
import com.zerovisual.module.impl.hud.Coordinates;
import com.zerovisual.module.impl.hud.FightHelper;
import com.zerovisual.module.impl.hud.HudStyle;
import com.zerovisual.module.impl.hud.InfoHud;
import com.zerovisual.module.impl.hud.LowHealth;
import com.zerovisual.module.impl.hud.ModuleList;
import com.zerovisual.module.impl.hud.NowPlaying;
import com.zerovisual.module.impl.utilities.MainMenu;
import com.zerovisual.module.impl.utilities.MusicMenu;
import com.zerovisual.module.impl.hud.Notifications;
import com.zerovisual.module.impl.hud.Potions;
import com.zerovisual.module.impl.hud.Keystrokes;
import com.zerovisual.module.impl.hud.Saturation;
import com.zerovisual.module.impl.hud.Watermark;
import com.zerovisual.module.impl.utilities.ClickGui;
import com.zerovisual.module.impl.utilities.ScreenshotPlus;
import com.zerovisual.render.DrawContext;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ModuleManager {
	private final List<Module> modules = new ArrayList<>();

	public void init() {
		// HUD
		add(new HudStyle());
		add(new Potions());
		add(new Keystrokes());
		add(new Watermark());
		add(new ModuleList());
		add(new Coordinates());
		add(new ArmorHud());
		add(new Notifications());
		add(new NowPlaying());
		add(new InfoHud());
		add(new Saturation());
		add(new LowHealth());
		add(new FightHelper());

		// Cosmetics
		add(new EmoteMenu());
		add(new Halo());
		add(new Wings());

		add(new FullBright());
		add(new Zoom());
		add(new NoWeather());

		// Utilities
		add(new MainMenu());
		add(new ClickGui());
		add(new MusicMenu());
		add(new ScreenshotPlus());
	}

	private void add(Module module) {
		modules.add(module);
	}

	public List<Module> getModules() {
		return Collections.unmodifiableList(modules);
	}

	public List<Module> getByCategory(Category category) {
		List<Module> out = new ArrayList<>();
		for (Module module : modules) if (module.getCategory() == category) out.add(module);
		return out;
	}

	public <T extends Module> T get(Class<T> type) {
		for (Module module : modules) {
			if (type.isInstance(module)) return type.cast(module);
		}
		throw new IllegalArgumentException("Module not registered: " + type.getSimpleName());
	}

	public void onTick() {
		for (Module module : modules) {
			if (module.isEnabled()) module.onTick();
		}
	}

	public void onKeyPress(int key) {
		for (Module module : modules) {
			if (module.getKey() == key) module.onKeyPressed();
		}
	}

	public void renderHud(DrawContext ctx, float tickDelta) {
		for (Module module : modules) {
			if (module instanceof HudModule && module.isEnabled()) ((HudModule) module).render(ctx, tickDelta);
		}
	}
}
