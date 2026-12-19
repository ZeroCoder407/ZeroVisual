package com.zerovisual.module;

import com.zerovisual.module.impl.minigames.MiniGameHud;

import com.zerovisual.module.impl.hud.HudStyle;
import com.zerovisual.module.impl.hud.Notifications;
import com.zerovisual.module.impl.utilities.ClickGui;
import com.zerovisual.render.DrawContext;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ModuleManager {
	private final List<Module> modules = new ArrayList<Module>();
	private final List<Module> view = Collections.unmodifiableList(modules);
	private final java.util.Map<Class<?>, Module> byType = new java.util.IdentityHashMap<>();
	private Module[] active = new Module[0];
	private HudModule[] visible = new HudModule[0];
	private boolean dirty = true;
	private int revision;

	public int revision() {
		return revision;
	}

	void invalidateActive() {
		revision++;
		dirty = true;
	}

	private void refreshActive() {
		if (!dirty) return;
		List<Module> enabled = new ArrayList<>();
		List<HudModule> hud = new ArrayList<>();
		for (Module module : modules) {
			if (!module.isEnabled()) continue;
			enabled.add(module);
			if (module instanceof HudModule) hud.add((HudModule) module);
		}
		active = enabled.toArray(new Module[enabled.size()]);
		visible = hud.toArray(new HudModule[hud.size()]);
		dirty = false;
	}

	public void init() {

		add(new com.zerovisual.module.impl.visuals.FullBright());
		add(new com.zerovisual.module.impl.visuals.Zoom());
		add(new com.zerovisual.module.impl.visuals.NoHurtCam());
		add(new com.zerovisual.module.impl.visuals.Crosshair());
		add(new com.zerovisual.module.impl.visuals.HitColor());
		add(new com.zerovisual.module.impl.visuals.TimeChanger());
		add(new com.zerovisual.module.impl.visuals.BlockOutline());
		add(new com.zerovisual.module.impl.visuals.ViewModel());
		add(new com.zerovisual.module.impl.visuals.Animations());
		add(new com.zerovisual.module.impl.visuals.ItemPhysics());
		add(new com.zerovisual.module.impl.visuals.MotionBlur());
		add(new com.zerovisual.module.impl.visuals.NoWeather());
		add(new com.zerovisual.module.impl.visuals.AspectRatio());
		add(new com.zerovisual.module.impl.visuals.Ambience());
		add(new com.zerovisual.module.impl.visuals.LowFire());
		add(new com.zerovisual.module.impl.visuals.Freelook());
		add(new com.zerovisual.module.impl.visuals.CinematicCamera());
		add(new com.zerovisual.module.impl.visuals.GlintColor());
		add(new com.zerovisual.module.impl.visuals.ChinaHat());
		add(new com.zerovisual.module.impl.visuals.TargetEsp());
		add(new com.zerovisual.module.impl.visuals.CustomSky());
		add(new com.zerovisual.module.impl.visuals.Seasons());
		add(new com.zerovisual.module.impl.visuals.JumpCircles());
		add(new com.zerovisual.module.impl.visuals.DamageNumbers());
		add(new com.zerovisual.module.impl.visuals.Nametags());

		add(new com.zerovisual.module.impl.cosmetics.Cape());
		add(new com.zerovisual.module.impl.cosmetics.EmoteMenu());
		add(new com.zerovisual.module.impl.cosmetics.HitParticles());
		add(new com.zerovisual.module.impl.cosmetics.Trails());
		add(new com.zerovisual.module.impl.cosmetics.FireFlies());
		add(new com.zerovisual.module.impl.cosmetics.Halo());
		add(new com.zerovisual.module.impl.cosmetics.Wings());
		add(new com.zerovisual.module.impl.cosmetics.Social());
		add(new com.zerovisual.module.impl.cosmetics.HitSound());
		add(new com.zerovisual.module.impl.cosmetics.KillEffect());
		add(new com.zerovisual.module.impl.cosmetics.Pet());
		add(new com.zerovisual.module.impl.visuals.HitboxColor());
		add(new com.zerovisual.module.impl.visuals.SmoothSwap());
		add(new com.zerovisual.module.impl.visuals.ItemZoom());

		add(new HudStyle());
		add(new com.zerovisual.module.impl.hud.Watermark());
		add(new com.zerovisual.module.impl.hud.ModuleList());
		add(new com.zerovisual.module.impl.hud.Coordinates());
		add(new com.zerovisual.module.impl.hud.Potions());
		add(new com.zerovisual.module.impl.hud.Keystrokes());
		add(new com.zerovisual.module.impl.hud.ArmorHud());
		add(new com.zerovisual.module.impl.hud.TargetHud());
		add(new com.zerovisual.module.impl.hud.InfoHud());
		add(new Notifications());
		add(new com.zerovisual.module.impl.hud.ChatTweaks());
		add(new com.zerovisual.module.impl.hud.ChatHeads());
		add(new com.zerovisual.module.impl.hud.Saturation());
		add(new com.zerovisual.module.impl.hud.Compass());
		add(new com.zerovisual.module.impl.hud.PlayerView());
		add(new com.zerovisual.module.impl.hud.Minimap());
		add(new com.zerovisual.module.impl.hud.LowHealth());
		add(new com.zerovisual.module.impl.hud.NowPlaying());
		add(new com.zerovisual.module.impl.hud.FightHelper());
		add(new com.zerovisual.module.impl.minigames.TNTTime());
		for (MiniGameHud.Feature feature : MiniGameHud.Feature.values()) {
			if (feature == MiniGameHud.Feature.OpenedChests) add(new com.zerovisual.module.impl.minigames.LootCompare());
			add(new MiniGameHud(feature));
		}

		add(new ClickGui());
		add(new com.zerovisual.module.impl.utilities.MainMenu());
		add(new com.zerovisual.module.impl.utilities.AutoSprint());
		add(new com.zerovisual.module.impl.utilities.Waypoints());
		add(new com.zerovisual.module.impl.utilities.AutoTool());
		add(new com.zerovisual.module.impl.utilities.ScreenshotPlus());
		add(new com.zerovisual.module.impl.utilities.AutoReconnect());
		add(new com.zerovisual.module.impl.utilities.PlayWithFriends());
		add(new com.zerovisual.module.impl.utilities.Friends());
		add(new com.zerovisual.module.impl.utilities.MusicMenu());
		add(new com.zerovisual.module.impl.performance.EntityCulling());
		add(new com.zerovisual.module.impl.performance.ParticleLimit());
		add(new com.zerovisual.module.impl.performance.CrystalOptimizer());
		add(new com.zerovisual.module.impl.performance.LiteDrops());
	}

	private void add(Module module) {
		modules.add(module);
		module.attach(this);

		for (Class<?> type = module.getClass(); type != Object.class; type = type.getSuperclass()) {
			byType.putIfAbsent(type, module);
		}
		revision++;
		dirty = true;
	}

	public List<Module> getModules() {
		return view;
	}

	public List<Module> getByCategory(Category category) {
		List<Module> list = new ArrayList<Module>();
		for (Module m : modules) if (m.getCategory() == category) list.add(m);
		return list;
	}

	public <T extends Module> T get(Class<T> type) {
		Module match = byType.get(type);
		if (match != null) return type.cast(match);
		throw new IllegalArgumentException("Module not registered: " + type.getSimpleName());
	}

	public void onTick() {
		com.zerovisual.util.TargetTracker.tick();
		refreshActive();
		for (Module module : active) {
			if (module.isEnabled()) module.onTick();
		}
	}

	public void onKeyPress(int key) {
		if (key == Keyboard.KEY_NONE) return;
		for (Module module : modules) {
			if (module.getKey() == key) module.onKeyPressed();
		}
	}

	public void renderHud(DrawContext ctx, float tickDelta) {
		refreshActive();
		for (HudModule hud : visible) {
			if (hud.isEnabled()) hud.render(ctx, tickDelta);
		}
	}
}
