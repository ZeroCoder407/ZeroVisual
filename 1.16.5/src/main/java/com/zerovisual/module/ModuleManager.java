package com.zerovisual.module;

import com.zerovisual.module.impl.minigames.MiniGameHud;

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
		add(new com.zerovisual.module.impl.minigames.TNTTime());
		for (MiniGameHud.Feature feature : MiniGameHud.Feature.values()) {
			if (feature == MiniGameHud.Feature.OpenedChests) add(new com.zerovisual.module.impl.minigames.LootCompare());
			add(new MiniGameHud(feature));
		}

		add(new EmoteMenu());
		add(new Halo());
		add(new Wings());
		add(new com.zerovisual.module.impl.cosmetics.ChinaHat());
		add(new com.zerovisual.module.impl.cosmetics.Cape());
		add(new com.zerovisual.module.impl.cosmetics.FireFlies());
		add(new com.zerovisual.module.impl.cosmetics.HitSound());
		add(new com.zerovisual.module.impl.cosmetics.HitParticles());
		add(new com.zerovisual.module.impl.cosmetics.TotemPop());
		add(new com.zerovisual.module.impl.cosmetics.Trails());
		add(new com.zerovisual.module.impl.cosmetics.Social());
		add(new com.zerovisual.module.impl.cosmetics.KillEffect());
		add(new com.zerovisual.module.impl.cosmetics.Pet());

		add(new FullBright());
		add(new Zoom());
		add(new NoWeather());
		add(new com.zerovisual.module.impl.visuals.Ambience());
		add(new com.zerovisual.module.impl.visuals.AspectRatio());
		add(new com.zerovisual.module.impl.visuals.CinematicCamera());
		add(new com.zerovisual.module.impl.visuals.Crosshair());
		add(new com.zerovisual.module.impl.visuals.Freelook());
		add(new com.zerovisual.module.impl.visuals.GlintColor());
		add(new com.zerovisual.module.impl.visuals.HitColor());
		add(new com.zerovisual.module.impl.visuals.ItemPhysics());
		add(new com.zerovisual.module.impl.visuals.ItemZoom());
		add(new com.zerovisual.module.impl.visuals.LowFire());
		add(new com.zerovisual.module.impl.visuals.NoHurtCam());
		add(new com.zerovisual.module.impl.visuals.ShieldColor());
		add(new com.zerovisual.module.impl.visuals.SmoothSwap());
		add(new com.zerovisual.module.impl.visuals.ViewModel());
		add(new com.zerovisual.module.impl.visuals.Animations());
		add(new com.zerovisual.module.impl.visuals.Seasons());
		add(new com.zerovisual.module.impl.visuals.TargetEsp());
		add(new com.zerovisual.module.impl.visuals.DamageNumbers());
		add(new com.zerovisual.module.impl.visuals.JumpCircles());
		add(new com.zerovisual.module.impl.visuals.TimeChanger());
		add(new com.zerovisual.module.impl.visuals.CustomSky());
		add(new com.zerovisual.module.impl.visuals.Nametags());
		add(new com.zerovisual.module.impl.visuals.MotionBlur());
		add(new com.zerovisual.module.impl.visuals.BlockOutline());
		add(new com.zerovisual.module.impl.visuals.HitboxColor());
		add(new com.zerovisual.module.impl.hud.Cooldowns());
		add(new com.zerovisual.module.impl.hud.TotemCounter());
		add(new com.zerovisual.module.impl.hud.ChatTweaks());
		add(new com.zerovisual.module.impl.hud.Compass());
		add(new com.zerovisual.module.impl.hud.PlayerView());
		add(new com.zerovisual.module.impl.hud.TargetHud());
		add(new com.zerovisual.module.impl.hud.Minimap());
		add(new com.zerovisual.module.impl.hud.ChatHeads());
		add(new com.zerovisual.module.impl.performance.EntityCulling());
		add(new com.zerovisual.module.impl.performance.ParticleLimit());
		add(new com.zerovisual.module.impl.performance.CrystalOptimizer());
		add(new com.zerovisual.module.impl.performance.LiteDrops());

		add(new MainMenu());
		add(new ClickGui());
		add(new com.zerovisual.module.impl.utilities.AutoSprint());
		add(new com.zerovisual.module.impl.utilities.AutoTool());
		add(new com.zerovisual.module.impl.utilities.AutoReconnect());
		add(new com.zerovisual.module.impl.utilities.Waypoints());
		add(new com.zerovisual.module.impl.utilities.PlayWithFriends());
		add(new com.zerovisual.module.impl.utilities.Friends());
		add(new MusicMenu());
		add(new ScreenshotPlus());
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
		List<Module> out = new ArrayList<>();
		for (Module module : modules) if (module.getCategory() == category) out.add(module);
		return out;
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
