package com.zerovisual.module.impl.hud;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.setting.BooleanSetting;
import com.zerovisual.setting.ModeSetting;
import com.zerovisual.setting.ColorSetting;
import com.zerovisual.setting.NumberSetting;

public class HudStyle extends Module {
	public final ModeSetting layout = add(new ModeSetting("ClickGUI Style", "Classic", "Classic", "Dashboard", "Orbit"));
	public final ModeSetting appearance = add(new ModeSetting("Appearance", "Original", "Original", "Liquid Glass", "Frosted Glass", "AMOLED", "Neon", "Minimal", "Aurora", "Light"));
	public final NumberSetting refraction = add(new NumberSetting("Refraction", 1, .1, 2, .05)
		.visibleWhen(() -> appearance.is("Liquid Glass")));
	public final NumberSetting flow = add(new NumberSetting("Flow", 6, 0, 15, 1)
		.visibleWhen(() -> appearance.is("Aurora")));
	public final NumberSetting gradient = add(new NumberSetting("Gradient", 1, 0, 1.5, .05)
		.visibleWhen(() -> !appearance.is("Minimal") && !appearance.is("AMOLED")));
	public final ModeSetting motion = add(new ModeSetting("Animation", "Zoom", "Spring", "Fade", "Slide", "Zoom", "Cascade", "Liquid", "None"));
	public final NumberSetting speed = add(new NumberSetting("Animation speed", 1, 0.25, 3, 0.05));
	public final BooleanSetting applyHud = add(new BooleanSetting("Apply to HUD", false));
	public final BooleanSetting glow = add(new BooleanSetting("Cursor glow", false));
	public final ModeSetting menuOptions = add(new ModeSetting("Menu options", "Basic", "Basic", "Layout", "Palette", "Motion"));
	public final ModeSetting density = add(new ModeSetting("Density", "Normal", "Compact", "Normal", "Roomy")
		.visibleWhen(() -> menuOptions.is("Layout")));
	public final ModeSetting windowSize = add(new ModeSetting("Window", "Normal", "Small", "Normal", "Wide", "Full")
		.visibleWhen(() -> menuOptions.is("Layout") && !layout.is("Classic")));
	public final ModeSetting columns = add(new ModeSetting("Columns", "Auto", "Auto", "1", "2", "3", "4", "5")
		.visibleWhen(() -> menuOptions.is("Layout") && layout.is("Dashboard")));
	public final BooleanSetting descriptions = add(new BooleanSetting("Descriptions", true)
		.visibleWhen(() -> menuOptions.is("Layout") && !layout.is("Orbit")));
	public final BooleanSetting showDock = add(new BooleanSetting("Dock", true)
		.visibleWhen(() -> menuOptions.is("Layout") && layout.is("Orbit")));
	public final ModeSetting switches = add(new ModeSetting("Switches", "Pill", "Pill", "Square", "Dot")
		.visibleWhen(() -> menuOptions.is("Layout") && !layout.is("Classic")));
	public final ModeSetting palette = add(new ModeSetting("Palette", "Default", "Default", "Ocean", "Sakura", "Mint", "Sunset", "Custom")
		.visibleWhen(() -> menuOptions.is("Palette")));
	public final ColorSetting panelStart = add(new ColorSetting("Panel top", 0xFF292339)
		.visibleWhen(() -> menuOptions.is("Palette") && palette.is("Custom")));
	public final ColorSetting panelEnd = add(new ColorSetting("Panel base", 0xFF0E0D18)
		.visibleWhen(() -> menuOptions.is("Palette") && palette.is("Custom")));
	public final ColorSetting menuAccent = add(new ColorSetting("Highlight", 0xFFAA78FF)
		.visibleWhen(() -> menuOptions.is("Palette") && palette.is("Custom")));
	public final NumberSetting menuOpacity = add(new NumberSetting("Panel alpha", 0.9, 0.2, 1, 0.05)
		.visibleWhen(() -> menuOptions.is("Palette")));
	public final NumberSetting menuRadius = add(new NumberSetting("Corners", 9, 0, 18, 1)
		.visibleWhen(() -> menuOptions.is("Palette")));
	public final NumberSetting dim = add(new NumberSetting("Dim world", 0.65, 0, 1, 0.05)
		.visibleWhen(() -> menuOptions.is("Palette")));
	public final ModeSetting border = add(new ModeSetting("Border", "Auto", "Auto", "Off", "Thin", "Bold")
		.visibleWhen(() -> menuOptions.is("Palette")));
	public final ModeSetting direction = add(new ModeSetting("Slide from", "Bottom", "Bottom", "Top", "Left", "Right")
		.visibleWhen(() -> menuOptions.is("Motion") && motion.is("Slide")));
	public final NumberSetting intensity = add(new NumberSetting("Strength", 1, 0.1, 2, 0.1)
		.visibleWhen(() -> menuOptions.is("Motion")));
	public final NumberSetting glowSize = add(new NumberSetting("Glow size", 15, 4, 32, 1)
		.visibleWhen(() -> menuOptions.is("Motion") && glow.get()));
	public final ColorSetting background = add(new ColorSetting("Background", 0xFF0D0D12));
	public final NumberSetting lightness = add(new NumberSetting("Lightness", 0.5, 0, 1, 0.02));
	public final NumberSetting opacity = add(new NumberSetting("Opacity", 0.88, 0, 1, 0.02));
	public final NumberSetting radius = add(new NumberSetting("Radius", 6, 0, 12, 1));
	public final BooleanSetting shadow = add(new BooleanSetting("Shadow", true));
	public final BooleanSetting outline = add(new BooleanSetting("Outline", false));
	public final BooleanSetting outlineAccent = add(new BooleanSetting("Outline accent", true)
		.<BooleanSetting>visibleWhen(() -> outline.get()));
	public final ColorSetting outlineColor = add(new ColorSetting("Outline color", 0xFFFFFFFF)
		.<ColorSetting>visibleWhen(() -> outline.get() && !outlineAccent.get()));
	public final NumberSetting outlineWidth = add(new NumberSetting("Outline width", 1, 0.5, 3, 0.25)
		.<NumberSetting>visibleWhen(() -> outline.get()));

	public HudStyle() {
		super("HudStyle", "Background, outline and corners of all HUD cards", Category.HUD);
	}

	@Override
	public boolean isToggleable() {
		return false;
	}
}
