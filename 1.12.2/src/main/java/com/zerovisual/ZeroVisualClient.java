package com.zerovisual;

import com.zerovisual.config.ConfigManager;
import com.zerovisual.gui.HudEditor;
import com.zerovisual.module.ModuleManager;
import com.zerovisual.render.DrawContext;
import com.zerovisual.waypoint.WaypointManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.InputEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.lwjgl.input.Keyboard;

@Mod(modid = ZeroVisualClient.MOD_ID, name = ZeroVisualClient.NAME, clientSideOnly = true, acceptedMinecraftVersions = "[1.12.2]")
public class ZeroVisualClient {
	public static final String MOD_ID = "zerovisual";
	public static final String NAME = "ZeroVisual";
	public static final Logger LOGGER = LogManager.getLogger(NAME);

	private static ZeroVisualClient instance;

	private ModuleManager modules;
	private ConfigManager config;
	private WaypointManager waypoints;
	private com.zerovisual.account.AccountManager accounts;

	@Mod.EventHandler
	public void init(FMLInitializationEvent event) {
		instance = this;
		com.zerovisual.util.BuildVerifier.start();

		com.zerovisual.module.impl.visuals.Zoom.registerKeyBinding();
		com.zerovisual.module.impl.visuals.Freelook.registerKeyBinding();
		com.zerovisual.module.impl.utilities.Waypoints.registerKeyBinding();
		com.zerovisual.module.impl.cosmetics.EmoteMenu.registerKeyBinding();
		com.zerovisual.module.impl.utilities.MusicMenu.registerKeyBinding();

		modules = new ModuleManager();
		modules.init();
		config = new ConfigManager(modules);
		config.load();
		waypoints = new WaypointManager();
		waypoints.load();
		accounts = new com.zerovisual.account.AccountManager();
		accounts.load();

		HudEditor.register();
		MinecraftForge.EVENT_BUS.register(new com.zerovisual.gui.ScreenHooks());
		com.zerovisual.util.DevScreenshots.registerIfRequested();
		MinecraftForge.EVENT_BUS.register(this);

		for (com.zerovisual.module.Module module : modules.getModules()) MinecraftForge.EVENT_BUS.register(module);
		Runtime.getRuntime().addShutdownHook(new Thread(() -> config.save(), "ZeroVisual config"));

		LOGGER.info("{} initialized with {} modules", NAME, modules.getModules().size());
	}

	private boolean glSynced;

	@SubscribeEvent
	public void onRenderTick(TickEvent.RenderTickEvent event) {
		if (glSynced || event.phase != TickEvent.Phase.START) return;
		glSynced = true;
		GlStateManager.setActiveTexture(net.minecraft.client.renderer.OpenGlHelper.defaultTexUnit);
		GlStateManager.disableTexture2D();
		GlStateManager.enableTexture2D();
	}

	@SubscribeEvent
	public void onTick(TickEvent.ClientTickEvent event) {
		if (event.phase == TickEvent.Phase.END) modules.onTick();
	}

	@SubscribeEvent
	public void onKey(InputEvent.KeyInputEvent event) {
		Minecraft mc = Minecraft.getMinecraft();
		if (!Keyboard.getEventKeyState()) return;
		if (Keyboard.getEventKey() == mc.gameSettings.keyBindScreenshot.getKeyCode()) {
			com.zerovisual.module.impl.utilities.ScreenshotPlus screenshot = modules.get(com.zerovisual.module.impl.utilities.ScreenshotPlus.class);
			if (screenshot.isEnabled()) screenshot.onScreenshot(mc.gameDir);
		}
		if (mc.currentScreen == null) modules.onKeyPress(Keyboard.getEventKey());
	}

	@SubscribeEvent
	public void onHudPart(RenderGameOverlayEvent.Pre event) {
		if (event.getType() == RenderGameOverlayEvent.ElementType.ALL) {

			com.zerovisual.module.impl.visuals.MotionBlur motionBlur = modules.get(com.zerovisual.module.impl.visuals.MotionBlur.class);
			if (motionBlur.isEnabled()) motionBlur.apply(event.getResolution().getScaledWidth(), event.getResolution().getScaledHeight());
			net.minecraft.client.Minecraft game = net.minecraft.client.Minecraft.getMinecraft();
			if (game.currentScreen instanceof com.zerovisual.gui.ClickGuiScreen
					&& modules.get(com.zerovisual.module.impl.hud.HudStyle.class).appearance.is("Liquid Glass")) {
				com.zerovisual.render.Render2D.captureGlass(true,game.displayWidth,game.displayHeight);
			}
			return;
		}
		if (event.getType() != RenderGameOverlayEvent.ElementType.CROSSHAIRS) return;
		Minecraft mc = Minecraft.getMinecraft();
		com.zerovisual.module.impl.visuals.Crosshair crosshair = modules.get(com.zerovisual.module.impl.visuals.Crosshair.class);
		if (!crosshair.isEnabled() || mc.gameSettings.showDebugInfo) return;
		event.setCanceled(true);
		if (mc.gameSettings.thirdPersonView != 0) return;
		GlStateManager.pushMatrix();
		crosshair.draw(new DrawContext(event.getResolution()));
		GlStateManager.popMatrix();

		mc.getTextureManager().bindTexture(net.minecraft.client.gui.Gui.ICONS);
	}

	@SubscribeEvent
	public void onBlockHighlight(net.minecraftforge.client.event.DrawBlockHighlightEvent event) {
		com.zerovisual.module.impl.visuals.BlockOutline outline = modules.get(com.zerovisual.module.impl.visuals.BlockOutline.class);
		if (outline.isEnabled() && outline.render(event.getTarget(), event.getPlayer(), event.getPartialTicks())) event.setCanceled(true);
	}

	@SubscribeEvent
	public void onHud(RenderGameOverlayEvent.Post event) {
		if (event.getType() == RenderGameOverlayEvent.ElementType.FOOD) {
			com.zerovisual.module.impl.hud.Saturation saturation = modules.get(com.zerovisual.module.impl.hud.Saturation.class);
			Minecraft mc = Minecraft.getMinecraft();
			if (saturation.isEnabled() && mc.player != null) {

				int top = event.getResolution().getScaledHeight() - net.minecraftforge.client.GuiIngameForge.right_height + 10;
				saturation.draw(new DrawContext(event.getResolution()), mc.player, top, event.getResolution().getScaledWidth() / 2 + 91);
				mc.getTextureManager().bindTexture(net.minecraft.client.gui.Gui.ICONS);
			}
			return;
		}
		if (event.getType() != RenderGameOverlayEvent.ElementType.ALL) return;
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.gameSettings.hideGUI || mc.gameSettings.showDebugInfo) return;
		DrawContext ctx = new DrawContext(event.getResolution());
		GlStateManager.pushMatrix();
		modules.renderHud(ctx, event.getPartialTicks());
		com.zerovisual.util.BuildVerifier.renderHudMark(ctx);
		com.zerovisual.module.impl.utilities.AutoTool autoTool = modules.get(com.zerovisual.module.impl.utilities.AutoTool.class);
		if (autoTool.isEnabled()) autoTool.render(ctx);
		com.zerovisual.module.impl.hud.LowHealth lowHealth = modules.get(com.zerovisual.module.impl.hud.LowHealth.class);
		if (lowHealth.isEnabled()) lowHealth.render(ctx);
		GlStateManager.popMatrix();
	}

	private int effectRevision = -1;
	private boolean lastSocial;
	private final java.util.List<WorldEffect> effects = new java.util.ArrayList<>();

	private void refreshEffects(boolean social) {
		if (modules.revision() == effectRevision && lastSocial == social) return;
		effectRevision = modules.revision();
		lastSocial = social;
		effects.clear();
		for (com.zerovisual.module.Module module : modules.getModules()) {
			if (!(module instanceof WorldEffect)) continue;
			boolean cosmetic = module instanceof com.zerovisual.module.impl.cosmetics.Halo
				|| module instanceof com.zerovisual.module.impl.cosmetics.Wings
				|| module instanceof com.zerovisual.module.impl.visuals.ChinaHat;
			if (module.isEnabled() || (social && cosmetic)) effects.add((WorldEffect) module);
		}
	}

	@SubscribeEvent
	public void onWorldRender(net.minecraftforge.client.event.RenderWorldLastEvent event) {
		Minecraft mc = Minecraft.getMinecraft();
		if (mc.world == null || mc.getRenderViewEntity() == null) return;
		refreshEffects(com.zerovisual.module.impl.cosmetics.Social.showsOthers());
		boolean badges = com.zerovisual.module.impl.cosmetics.Social.showsBadges();
		if (effects.isEmpty() && !badges) return;
		com.zerovisual.render.WorldRenderContext context = new com.zerovisual.render.WorldRenderContext(event.getPartialTicks());

		for (int i = 0; i < effects.size(); i++) {
			GlStateManager.pushMatrix();
			com.zerovisual.render.WorldRenderContext.begin();
			effects.get(i).render(context);
			com.zerovisual.render.WorldRenderContext.end();
			GlStateManager.popMatrix();
		}
		if (badges) {
			GlStateManager.pushMatrix();
			com.zerovisual.render.WorldRenderContext.begin();
			com.zerovisual.render.Badges.render(context);
			com.zerovisual.render.WorldRenderContext.end();
			GlStateManager.popMatrix();
		}
		GlStateManager.color(1, 1, 1, 1);
	}

	public interface WorldEffect {
		void render(com.zerovisual.render.WorldRenderContext context);
	}

	@SubscribeEvent
	public void onAttack(net.minecraftforge.event.entity.player.AttackEntityEvent event) {
		Minecraft mc = Minecraft.getMinecraft();
		if (event.getEntityPlayer() != mc.player || !event.getEntityPlayer().world.isRemote) return;
		com.zerovisual.util.TargetTracker.onAttack(event.getTarget());
		com.zerovisual.module.impl.cosmetics.HitParticles hitParticles = modules.get(com.zerovisual.module.impl.cosmetics.HitParticles.class);
		if (hitParticles.isEnabled()) hitParticles.spawn(event.getTarget());
		com.zerovisual.module.impl.cosmetics.HitSound hitSound = modules.get(com.zerovisual.module.impl.cosmetics.HitSound.class);
		if (hitSound.isEnabled()) hitSound.onAttack(event.getTarget());
	}

	@SubscribeEvent
	public void onMouse(net.minecraftforge.client.event.MouseEvent event) {
		if (Minecraft.getMinecraft().currentScreen != null) return;
		if (event.isButtonstate() && event.getButton() >= 0) com.zerovisual.util.CpsCounter.click(event.getButton());
		if (event.getDwheel() != 0 && modules.get(com.zerovisual.module.impl.visuals.Zoom.class).onScroll(Math.signum(event.getDwheel()))) event.setCanceled(true);
	}

	@SubscribeEvent
	public void onCamera(net.minecraftforge.client.event.EntityViewRenderEvent.CameraSetup event) {
		com.zerovisual.module.impl.visuals.Freelook freelook = modules.get(com.zerovisual.module.impl.visuals.Freelook.class);
		if (!freelook.isActive()) return;
		event.setYaw(freelook.getYaw() + 180);
		event.setPitch(freelook.getPitch());
	}

	@SubscribeEvent
	public void onFogColor(net.minecraftforge.client.event.EntityViewRenderEvent.FogColors event) {
		com.zerovisual.module.impl.visuals.CustomSky sky = modules.get(com.zerovisual.module.impl.visuals.CustomSky.class);
		if (sky.isActive() && Minecraft.getMinecraft().world.provider.getDimension() == 0) {

			float[] fog = sky.fogColor();
			event.setRed(fog[0]);
			event.setGreen(fog[1]);
			event.setBlue(fog[2]);
		}
		com.zerovisual.module.impl.visuals.Ambience ambience = modules.get(com.zerovisual.module.impl.visuals.Ambience.class);
		if (!ambience.isEnabled()) return;
		float[] c = ambience.tintFog(event.getRed(), event.getGreen(), event.getBlue());
		event.setRed(c[0]);
		event.setGreen(c[1]);
		event.setBlue(c[2]);
	}

	public static ZeroVisualClient get() {
		return instance;
	}

	public ModuleManager modules() {
		return modules;
	}

	public ConfigManager config() {
		return config;
	}

	public com.zerovisual.account.AccountManager accounts() {
		return accounts;
	}

	public WaypointManager waypoints() {
		return waypoints;
	}
}
