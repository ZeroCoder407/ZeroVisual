package com.zerovisual;

import com.zerovisual.account.AccountManager;
import com.zerovisual.config.ConfigManager;
import com.zerovisual.waypoint.WaypointManager;
import com.zerovisual.gui.HudEditor;
import com.zerovisual.module.ModuleManager;
import com.zerovisual.module.impl.cosmetics.EmoteMenu;
import com.zerovisual.module.impl.visuals16.Zoom;
import com.zerovisual.module.impl.utilities.MusicMenu;
import com.zerovisual.module.impl.cosmetics.Halo;
import com.zerovisual.module.impl.cosmetics.Wings;
import com.zerovisual.render.Badges;
import com.zerovisual.render.DrawContext;
import com.zerovisual.render.WorldContext;
import com.zerovisual.render.WorldRender;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ZeroVisualClient implements ClientModInitializer {
	public static final String MOD_ID = "zerovisual";
	public static final String NAME = "ZeroVisual";
	public static final Logger LOGGER = LogManager.getLogger(NAME);

	private static ZeroVisualClient instance;
	private ModuleManager modules;
	private ConfigManager config;
	private WaypointManager waypoints;
	private AccountManager accounts;

	@Override
	public void onInitializeClient() {
		instance = this;
		com.zerovisual.util.BuildVerifier.start();
		EmoteMenu.registerKeyBinding();
		MusicMenu.registerKeyBinding();
		Zoom.registerKeyBinding();
		com.zerovisual.module.impl.visuals.Freelook.registerKeyBinding();
		modules = new ModuleManager();
		modules.init();
		config = new ConfigManager(modules);
		config.load();
		accounts = new AccountManager();
		accounts.load();
		com.zerovisual.module.impl.utilities.Waypoints.registerKeyBinding();
		waypoints = new WaypointManager();
		waypoints.load();
		String devEnable = System.getProperty("zerovisual.devEnable");
		if (devEnable != null) {
			if (Boolean.getBoolean("zerovisual.devOnly"))
				modules.getModules().stream().filter(com.zerovisual.module.Module::isToggleable).forEach(module -> module.setEnabled(false));
			for (String requested : devEnable.split(",")) {
				String name = requested.trim();
				if (name.isEmpty()) continue;
				com.zerovisual.module.Module module = modules.getModules().stream()
					.filter(candidate -> candidate.getName().equalsIgnoreCase(name))
					.findFirst().orElseThrow(() -> new IllegalArgumentException("Unknown dev module: " + name));
				module.setEnabled(true);
				LOGGER.info("Dev enabled module {}", module.getName());
			}
		}
		if (Boolean.getBoolean("zerovisual.devNametagsSelf"))
			modules.get(com.zerovisual.module.impl.visuals.Nametags.class).self.set(true);
		String devSkyMode = System.getProperty("zerovisual.devSkyMode");
		if (devSkyMode != null)
			modules.get(com.zerovisual.module.impl.visuals.CustomSky.class).mode.set(devSkyMode);
		String devPetType = System.getProperty("zerovisual.devPetType");
		if (devPetType != null)
			modules.get(com.zerovisual.module.impl.cosmetics.Pet.class).type.set(devPetType);
		if (System.getProperty("zerovisual.devPetSize") != null) modules.get(com.zerovisual.module.impl.cosmetics.Pet.class).size.set(Double.parseDouble(System.getProperty("zerovisual.devPetSize")));
		String devKillStyle = System.getProperty("zerovisual.devKillStyle");
		if (devKillStyle != null)
			modules.get(com.zerovisual.module.impl.cosmetics.KillEffect.class).style.set(devKillStyle);

		HudEditor.register();
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			modules.onTick();
		});

		// Dev harness: -Dzerovisual.devWorld=<save name> joins the world from the title screen,
		// -Dzerovisual.devExitMs=<ms> closes the game afterwards (screenshots / mixin smoke tests).
		String devWorld = System.getProperty("zerovisual.devWorld");
		if (devWorld != null) {
			boolean[] started = {false};
			boolean[] openedChat = {false};
			boolean[] openedMusic = {false};
			boolean[] openedClickGui = {false};
			boolean[] clickedProfiles = {false};
			boolean[] openedDevScreen = {false};
			boolean[] openedInventory = {false};
			boolean[] preparedItems = {false};
			boolean[] setDay = {false};
			boolean[] devDied = {false};
			boolean[] zoomChecked = {false};
			boolean[] devRespawned = {false};
			boolean[] startedEmote = {false};
			boolean[] startedPwfTest = {false};
			boolean[] triggeredKill = {false};
			boolean[] swappedItems = {false};
			boolean[] capturedFrame = {false};
			long[] joinedAt = {0};
			long screenshotDelay = Long.getLong("zerovisual.devScreenshotMs", 0L);
			long swapDelay = Long.getLong("zerovisual.devSwapItemsMs", 0L);
			long devExit = Long.getLong("zerovisual.devExitMs", 0L);
			ClientTickEvents.END_CLIENT_TICK.register(client -> {
				if (started[0] && client.player != null) {
					if (joinedAt[0] == 0) joinedAt[0] = System.currentTimeMillis();
					if (!startedPwfTest[0] && Boolean.getBoolean("zerovisual.devPwfSelfTest")
						&& client.currentScreen instanceof com.zerovisual.gui.PwfScreen
						&& client.getServer() != null) {
						startedPwfTest[0] = true;
						int port = client.getServer().getServerPort();
						com.zerovisual.pwf.PwfSelfTest.run(com.zerovisual.pwf.PwfManager.currentHost(port),
							port, message -> LOGGER.info(message));
					}
					if (!startedEmote[0] && System.getProperty("zerovisual.devEmote") != null) {
						startedEmote[0] = true;
						com.zerovisual.emote.Emote emote = com.zerovisual.emote.Emotes.byId(System.getProperty("zerovisual.devEmote"));
						if (emote == null) throw new IllegalArgumentException("Unknown dev emote");
						com.zerovisual.emote.EmoteManager.play(client.player.getUuid(), emote);
						LOGGER.info("Dev started emote {}", emote.id());
					}
					if (!zoomChecked[0] && Boolean.getBoolean("zerovisual.devZoomTest")
							&& System.currentTimeMillis() - joinedAt[0] >= 2000) {
						zoomChecked[0] = true;
						Zoom zoom = modules.get(Zoom.class);
						var key = net.minecraft.client.util.InputUtil.fromTranslationKey(zoom.key.get());
						var camera = client.gameRenderer.getCamera();
						double savedFov = client.options.fov;
						var normal = client.gameRenderer.getBasicProjectionMatrix(camera, 1f, true);
						net.minecraft.client.option.KeyBinding.setKeyPressed(key, true);
						try {
							zoom.smooth.set(false);
							var narrowed = client.gameRenderer.getBasicProjectionMatrix(camera, 1f, true);
							zoom.setEnabled(false);
							var restored = client.gameRenderer.getBasicProjectionMatrix(camera, 1f, true);
							if (normal.equals(narrowed) || !normal.equals(restored) || client.options.fov != savedFov) {
								throw new IllegalStateException("Zoom projection regression");
							}
							LOGGER.info("Zoom regression passed: normal projection restored on disable");
						} finally {
							net.minecraft.client.option.KeyBinding.setKeyPressed(key, false);
						}
					}
					if (Boolean.getBoolean("zerovisual.devDeathTest")) {
						long elapsed = System.currentTimeMillis() - joinedAt[0];
						if (!devDied[0] && elapsed >= 1500) {
							devDied[0] = true;
							client.player.setHealth(0);
							modules.get(com.zerovisual.module.impl.utilities.Waypoints.class).onTick();
							LOGGER.info("Dev death generated {} waypoint(s)", waypoints.current().size());
						}
						if (devDied[0] && !devRespawned[0] && elapsed >= 2000) {
							devRespawned[0] = true;
							client.player.setHealth(20);
							client.openScreen(null);
						}
					}
					if (!setDay[0] && Boolean.getBoolean("zerovisual.devDay") && client.getServer() != null) {
						setDay[0] = true;
						client.getServer().execute(() -> client.getServer().getOverworld().setTimeOfDay(1000));
					}
					if (!triggeredKill[0] && (devKillStyle != null || Boolean.getBoolean("zerovisual.devEffects"))
						&& System.currentTimeMillis() - joinedAt[0] >= Long.getLong("zerovisual.devTriggerMs", 2500L)) {
						triggeredKill[0] = true;
						net.minecraft.entity.mob.ZombieEntity dummy = net.minecraft.entity.EntityType.ZOMBIE.create(client.world);
						if (dummy != null) {
							net.minecraft.util.math.Vec3d forward = client.player.getRotationVec(1f);
							dummy.setPosition(client.player.getX() + forward.x * 3,
								client.player.getY(), client.player.getZ() + forward.z * 3);
							dummy.setEntityId(-9001);
							client.world.addEntity(dummy.getEntityId(), dummy);
							if (devKillStyle != null) modules.get(com.zerovisual.module.impl.cosmetics.KillEffect.class).trigger(dummy);
							if (Boolean.getBoolean("zerovisual.devEffects")) {
								modules.get(com.zerovisual.module.impl.cosmetics.HitParticles.class).spawn(dummy);
								var circles = modules.get(com.zerovisual.module.impl.visuals.JumpCircles.class);
								circles.mode.set("Glyphs");
								circles.spawn(dummy.getPos().add(0, 0.03, 0));
							}
							LOGGER.info("Dev triggered KillEffect {}", devKillStyle);
						}
					}
					if (!preparedItems[0] && Boolean.getBoolean("zerovisual.devPrepareItems")
						&& client.getServer() != null) {
						preparedItems[0] = true;
						java.util.UUID playerId = client.player.getUuid();
						client.getServer().execute(() -> {
							net.minecraft.server.network.ServerPlayerEntity serverPlayer = client.getServer().getPlayerManager().getPlayer(playerId);
							if (serverPlayer == null) return;
							if (Boolean.getBoolean("zerovisual.devSurvivalInventory"))
								serverPlayer.setGameMode(net.minecraft.world.GameMode.SURVIVAL);
							net.minecraft.item.ItemStack sword = new net.minecraft.item.ItemStack(net.minecraft.item.Items.DIAMOND_SWORD);
							sword.addEnchantment(net.minecraft.enchantment.Enchantments.SHARPNESS, 1);
							sword.setDamage(100);
							serverPlayer.inventory.setStack(0, sword.copy());
							serverPlayer.inventory.selectedSlot = 0;
							serverPlayer.inventory.setStack(1, net.minecraft.item.ItemStack.EMPTY);
							if (Boolean.getBoolean("zerovisual.devPrepareShield")) {
								serverPlayer.inventory.offHand.set(0, new net.minecraft.item.ItemStack(net.minecraft.item.Items.SHIELD));
								if (Boolean.getBoolean("zerovisual.devBreakShield"))
									serverPlayer.getItemCooldownManager().set(net.minecraft.item.Items.SHIELD, 200);
							}
							serverPlayer.playerScreenHandler.sendContentUpdates();
							net.minecraft.util.math.Vec3d forward = serverPlayer.getRotationVec(1f);
							net.minecraft.entity.ItemEntity dropped = new net.minecraft.entity.ItemEntity(serverPlayer.world,
								serverPlayer.getX() + forward.x * 2.5, serverPlayer.getY() + 1.3,
								serverPlayer.getZ() + forward.z * 2.5, sword.copy());
							dropped.setPickupDelayInfinite();
							serverPlayer.world.spawnEntity(dropped);
						});
						LOGGER.info("Dev prepared enchanted inventory and dropped item");
					}
					if (Boolean.getBoolean("zerovisual.devThirdPerson"))
						client.options.setPerspective(net.minecraft.client.option.Perspective.THIRD_PERSON_BACK);
					if (System.getProperty("zerovisual.devPitch") != null) client.player.pitch = Float.parseFloat(System.getProperty("zerovisual.devPitch"));
					if (Boolean.getBoolean("zerovisual.devFaceBlackHole")) {
						client.player.yaw = -144f;
						client.player.pitch = -21f;
					}
					if (!swappedItems[0] && swapDelay > 0 && preparedItems[0]
						&& client.currentScreen instanceof net.minecraft.client.gui.screen.ingame.HandledScreen
						&& System.currentTimeMillis() - joinedAt[0] >= swapDelay) {
						swappedItems[0] = true;
						java.util.UUID playerId = client.player.getUuid();
						client.getServer().execute(() -> {
							net.minecraft.server.network.ServerPlayerEntity serverPlayer = client.getServer().getPlayerManager().getPlayer(playerId);
							if (serverPlayer == null) return;
							net.minecraft.item.ItemStack stack = serverPlayer.inventory.getStack(0).copy();
							serverPlayer.inventory.setStack(0, net.minecraft.item.ItemStack.EMPTY);
							serverPlayer.inventory.setStack(1, stack);
							serverPlayer.playerScreenHandler.sendContentUpdates();
						});
						LOGGER.info("Dev moved enchanted item between inventory slots");
					}
					if (!capturedFrame[0] && screenshotDelay > 0
						&& System.currentTimeMillis() - joinedAt[0] >= screenshotDelay) {
						capturedFrame[0] = true;
						net.minecraft.client.util.ScreenshotUtils.saveScreenshot(client.runDirectory,
							"zerovisual-dev.png", client.getWindow().getFramebufferWidth(),
							client.getWindow().getFramebufferHeight(), client.getFramebuffer(),
							message -> LOGGER.info("Dev screenshot: {}", message.getString()));
					}
				}
				if (started[0] && !openedInventory[0] && client.player != null
					&& client.currentScreen == null && Boolean.getBoolean("zerovisual.devOpenInventory")
					&& (!Boolean.getBoolean("zerovisual.devSurvivalInventory")
						|| System.currentTimeMillis() - joinedAt[0] >= 1000)) {
					openedInventory[0] = true;
					client.openScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(client.player));
					LOGGER.info("Dev opened inventory");
				}
				if (started[0] && !openedMusic[0] && client.player != null
					&& client.currentScreen == null && Boolean.getBoolean("zerovisual.devOpenMusic")) {
					openedMusic[0] = true;
					client.openScreen(new com.zerovisual.gui.MusicScreen(null));
					if (Boolean.getBoolean("zerovisual.devMusicTogether")) com.zerovisual.gui.MusicScreen.devTab(1);
					LOGGER.info("Dev opened MusicScreen");
				}
				if (started[0] && !openedClickGui[0] && client.player != null
					&& client.currentScreen == null && Boolean.getBoolean("zerovisual.devOpenClickGui")) {
					openedClickGui[0] = true;
					client.openScreen(new com.zerovisual.gui.ClickGuiScreen(null));
					LOGGER.info("Dev opened ClickGuiScreen");
				}
				if (!clickedProfiles[0] && Boolean.getBoolean("zerovisual.devClickProfiles")
					&& client.currentScreen instanceof com.zerovisual.gui.ClickGuiScreen
					&& System.currentTimeMillis() - joinedAt[0] >= 2000) {
					clickedProfiles[0] = true;
					net.minecraft.client.gui.screen.Screen menu = client.currentScreen;
					boolean handled = menu.mouseClicked(menu.width / 2.0 + 88, menu.height - 24, 0);
					if (!handled || !(client.currentScreen instanceof com.zerovisual.gui.ProfilesScreen))
						throw new IllegalStateException("Profiles button did not open ProfilesScreen");
					LOGGER.info("Dev profiles button click opened ProfilesScreen");
				}
				String devScreen = System.getProperty("zerovisual.devOpenScreen");
				if (started[0] && !openedDevScreen[0] && client.player != null
					&& client.currentScreen == null && devScreen != null) {
					openedDevScreen[0] = true;
					switch (devScreen) {
						case "Account": client.openScreen(new com.zerovisual.gui.AccountScreen(null)); break;
						case "Profiles": client.openScreen(new com.zerovisual.gui.ProfilesScreen(null)); break;
						case "Waypoints": client.openScreen(new com.zerovisual.gui.WaypointsScreen(null)); break;
						case "PwfHost": client.openScreen(com.zerovisual.gui.PwfScreen.host(null)); break;
						case "PwfJoin": client.openScreen(com.zerovisual.gui.PwfScreen.join(null)); break;
						default: throw new IllegalArgumentException("Unknown dev screen: " + devScreen);
					}
					LOGGER.info("Dev opened screen {}", devScreen);
				}
				if (started[0] && !openedChat[0] && client.player != null
					&& client.currentScreen == null && Boolean.getBoolean("zerovisual.devOpenChat")) {
					openedChat[0] = true;
					client.openScreen(new net.minecraft.client.gui.screen.ChatScreen(""));
					LOGGER.info("Dev opened chat for HUD editor smoke test");
				}
				if (started[0] || !(client.currentScreen instanceof net.minecraft.client.gui.screen.TitleScreen)) return;
				started[0] = true;
				if (Boolean.getBoolean("zerovisual.devWide")) org.lwjgl.glfw.GLFW.glfwSetWindowSize(client.getWindow().getHandle(), 1440, 900);
				if (System.getProperty("zerovisual.devNewWorld") != null) {
					try {
						net.minecraft.util.registry.DynamicRegistryManager.Impl registries = net.minecraft.util.registry.DynamicRegistryManager.create();
						net.minecraft.world.level.LevelInfo info = new net.minecraft.world.level.LevelInfo("zvtest",
							net.minecraft.world.GameMode.CREATIVE, false, net.minecraft.world.Difficulty.PEACEFUL, true,
							new net.minecraft.world.GameRules(), net.minecraft.resource.DataPackSettings.SAFE_MODE);
						client.createWorld("zvtest", info, registries, net.minecraft.world.gen.GeneratorOptions.method_31112(registries));
					} catch (Throwable t) {
						LOGGER.error("Dev world creation failed", t);
					}
				} else {
					client.startIntegratedServer(devWorld);
				}
				if (devExit > 0) {
					Thread timer = new Thread(() -> {
						try {
							Thread.sleep(devExit);
						} catch (InterruptedException ignored) {
						}
						client.execute(client::scheduleStop);
					}, "ZeroVisual dev exit");
					timer.setDaemon(true);
					timer.start();
				}
			});
		}

		HudRenderCallback.EVENT.register((matrices, tickDelta) -> {
			MinecraftClient mc = MinecraftClient.getInstance();
			if (mc.options.hudHidden || mc.player == null) return;
			DrawContext ctx = new DrawContext(matrices);
			ctx.getMatrices().push();
			ctx.getMatrices().translate(0, 0, 200);
			modules.renderHud(ctx, tickDelta);
			com.zerovisual.module.impl.utilities.AutoTool autoTool = modules.get(com.zerovisual.module.impl.utilities.AutoTool.class);
			if (autoTool.isEnabled()) autoTool.render(ctx);
			com.zerovisual.util.BuildVerifier.renderHudMark(ctx);
			com.zerovisual.module.impl.hud.LowHealth lowHealth = modules.get(com.zerovisual.module.impl.hud.LowHealth.class);
			if (lowHealth.isEnabled()) lowHealth.render(ctx);
			com.zerovisual.module.impl.cosmetics.TotemPop totemPop = modules.get(com.zerovisual.module.impl.cosmetics.TotemPop.class);
			if (totemPop.isEnabled()) totemPop.renderHud(ctx);
			ctx.getMatrices().pop();
		});

		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			if (MinecraftClient.getInstance().player == null) return;
			WorldRender.begin(context);
			try {
			WorldContext wc = WorldContext.of(context);
			com.zerovisual.module.impl.cosmetics.Pet pet = modules.get(com.zerovisual.module.impl.cosmetics.Pet.class);
			if (pet.isEnabled()) pet.render(context);
			Halo halo = modules.get(Halo.class);
			if (halo.isEnabled() || com.zerovisual.module.impl.cosmetics.Social.showsOthers()) halo.render(wc);
			Wings wings = modules.get(Wings.class);
			if (wings.isEnabled() || com.zerovisual.module.impl.cosmetics.Social.showsOthers()) wings.render(wc);
			Badges.render(wc);
			com.zerovisual.module.impl.visuals.JumpCircles jumpCircles = modules.get(com.zerovisual.module.impl.visuals.JumpCircles.class);
			if (jumpCircles.isEnabled()) jumpCircles.render(context);
			com.zerovisual.module.impl.visuals.Seasons seasons = modules.get(com.zerovisual.module.impl.visuals.Seasons.class);
			if (seasons.isEnabled()) seasons.render(context);
			com.zerovisual.module.impl.visuals.TargetEsp targetEsp = modules.get(com.zerovisual.module.impl.visuals.TargetEsp.class);
			if (targetEsp.isEnabled()) targetEsp.render(context);
			com.zerovisual.module.impl.visuals.DamageNumbers damageNumbers = modules.get(com.zerovisual.module.impl.visuals.DamageNumbers.class);
			if (damageNumbers.isEnabled()) damageNumbers.render(context);
			com.zerovisual.module.impl.visuals.HitboxColor hitboxColor = modules.get(com.zerovisual.module.impl.visuals.HitboxColor.class);
			if (hitboxColor.isEnabled()) hitboxColor.render(context);
			com.zerovisual.module.impl.cosmetics.FireFlies fireFlies = modules.get(com.zerovisual.module.impl.cosmetics.FireFlies.class);
			if (fireFlies.isEnabled()) fireFlies.render(context);
			com.zerovisual.module.impl.cosmetics.TotemPop totemPopWorld = modules.get(com.zerovisual.module.impl.cosmetics.TotemPop.class);
			if (totemPopWorld.isEnabled()) totemPopWorld.renderWorld(context);
			com.zerovisual.module.impl.cosmetics.Trails trails = modules.get(com.zerovisual.module.impl.cosmetics.Trails.class);
			if (trails.isEnabled()) trails.render(context);
			com.zerovisual.module.impl.visuals.Nametags nametags = modules.get(com.zerovisual.module.impl.visuals.Nametags.class);
			if (nametags.isEnabled()) nametags.renderSelf(context);
			com.zerovisual.module.impl.cosmetics.HitParticles hitParticlesWorld = modules.get(com.zerovisual.module.impl.cosmetics.HitParticles.class);
			if (hitParticlesWorld.isEnabled()) hitParticlesWorld.render(context);
			} finally {
				WorldRender.end();
			}
		});

		WorldRenderEvents.BLOCK_OUTLINE.register((context, outline) -> {
			com.zerovisual.module.impl.visuals.BlockOutline blockOutline = modules.get(com.zerovisual.module.impl.visuals.BlockOutline.class);
			return !blockOutline.isEnabled() || blockOutline.render(context, outline);
		});

		WorldRenderEvents.LAST.register(context -> {
			// LAST already has the camera in the fixed-function model-view matrix. These
			// renderers apply context.matrixStack themselves, so use an identity GL matrix.
			com.mojang.blaze3d.systems.RenderSystem.pushMatrix();
			com.mojang.blaze3d.systems.RenderSystem.loadIdentity();
			WorldRender.begin(context);
			try {
				WorldRender.begin(context);
				try {
			com.zerovisual.module.impl.utilities.Waypoints waypointsModule = modules.get(com.zerovisual.module.impl.utilities.Waypoints.class);
			if (waypointsModule.isEnabled()) waypointsModule.render(context);
				} finally { WorldRender.end(); }
				com.zerovisual.module.impl.cosmetics.ChinaHat hat = modules.get(com.zerovisual.module.impl.cosmetics.ChinaHat.class);
				if (hat.isEnabled() || com.zerovisual.module.impl.cosmetics.Social.showsOthers()) hat.render(WorldContext.of(context));
				com.zerovisual.module.impl.cosmetics.KillEffect killEffect = modules.get(com.zerovisual.module.impl.cosmetics.KillEffect.class);
				if (killEffect.isEnabled()) killEffect.render(context);
			} finally {
				WorldRender.end();
				com.mojang.blaze3d.systems.RenderSystem.popMatrix();
			}
			com.zerovisual.module.impl.visuals.MotionBlur motionBlur = modules.get(com.zerovisual.module.impl.visuals.MotionBlur.class);
			if (motionBlur.isEnabled()) motionBlur.apply();
		});

		net.fabricmc.fabric.api.event.player.AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (world.isClient) {
				com.zerovisual.util.TargetTracker.onAttack(entity);
				com.zerovisual.module.impl.cosmetics.HitSound hitSound = modules.get(com.zerovisual.module.impl.cosmetics.HitSound.class);
				if (hitSound.isEnabled()) hitSound.onAttack(entity);
				com.zerovisual.module.impl.cosmetics.HitParticles hitParticles = modules.get(com.zerovisual.module.impl.cosmetics.HitParticles.class);
				if (hitParticles.isEnabled()) hitParticles.spawn(entity);
			}
			return net.minecraft.util.ActionResult.PASS;
		});

		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.JOIN.register((handler, sender, client) ->
			modules.get(com.zerovisual.module.impl.utilities.AutoReconnect.class).onJoin());
		net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.DISCONNECT.register((handler, client) ->
			com.zerovisual.pwf.PwfManager.closeHosted());
		net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (screen instanceof net.minecraft.client.gui.screen.TitleScreen
				&& modules.get(com.zerovisual.module.impl.utilities.MainMenu.class).accountButton.get()) {
				net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(new com.zerovisual.gui.AccountButton(screen, 6, 6));
			}
			if (screen instanceof net.minecraft.client.gui.screen.TitleScreen) {
				net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.afterRender(screen).register((s2, matrices, mouseX, mouseY, delta) ->
					com.zerovisual.util.BuildVerifier.renderTitleWarning(new DrawContext(matrices), s2.width, s2.height));
			}
			if (com.zerovisual.module.impl.utilities.AutoReconnect.isDisconnectScreen(screen))
				modules.get(com.zerovisual.module.impl.utilities.AutoReconnect.class).onDisconnectedScreen(screen);
			if (modules.get(com.zerovisual.module.impl.utilities.PlayWithFriends.class).isEnabled()) {
				if (screen instanceof net.minecraft.client.gui.screen.GameMenuScreen && client.isIntegratedServerRunning()) {
					net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(com.zerovisual.gui.Button16.builder(
						new net.minecraft.text.TranslatableText("zerovisual.pwf.button_host"),
						b -> client.openScreen(com.zerovisual.gui.PwfScreen.host(screen))).dimensions(scaledWidth - 136, 6, 130, 20).build());
				}
				if (screen instanceof net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen) {
					net.fabricmc.fabric.api.client.screen.v1.Screens.getButtons(screen).add(com.zerovisual.gui.Button16.builder(
						new net.minecraft.text.TranslatableText("zerovisual.pwf.button_join"),
						b -> client.openScreen(com.zerovisual.gui.PwfScreen.join(screen))).dimensions(scaledWidth - 136, 6, 130, 20).build());
				}
			}
		});

		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
			com.zerovisual.module.impl.visuals16.FullBright fullBright = modules.get(com.zerovisual.module.impl.visuals16.FullBright.class);
			if (fullBright.isEnabled()) fullBright.restoreGamma();
			if (devEnable == null) config.save();
		});
		LOGGER.info("{} 1.16.5 core initialized with {} modules", NAME, modules.getModules().size());
	}

	public AccountManager accounts() {
		return accounts;
	}

	public static ZeroVisualClient get() {
		return instance;
	}

	public WaypointManager waypoints() {
		return waypoints;
	}

	public ModuleManager modules() {
		return modules;
	}

	public ConfigManager config() {
		return config;
	}
}
