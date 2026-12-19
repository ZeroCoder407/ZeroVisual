package com.zerovisual.util;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.gui.AccountScreen;
import com.zerovisual.gui.ClickGuiScreen;
import com.zerovisual.module.impl.cosmetics.HitParticles;
import com.zerovisual.module.impl.utilities.ClickGui;
import com.zerovisual.module.impl.visuals.NoHurtCam;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.Perspective;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.entity.passive.PigEntity;
import net.minecraft.util.math.Vec3d;

import java.util.Arrays;
import java.util.List;

public final class DevScreenshots {
	private static final List<String> FONTS = List.of("Minecraft", "Inter", "Montserrat", "Rubik", "Nunito", "Comfortaa");
	private static int ticks;
	private static int holdSteps;
	private static int step;
	private static int startFrom;
	private static boolean splashShot;
	private static int splashTicks;
	private static int movingTicks;
	private static int spinTicks;

	private static final java.util.Map<Integer, String> timedShots = new java.util.HashMap<>();
	private static String pendingShot;
	private static int pendingShotTicks;

	private DevScreenshots() {
	}

	public static void registerIfRequested() {
		List<String> args = Arrays.asList(FabricLoader.getInstance().getLaunchArguments(true));
		if (args.contains("--zvDevShot")) {
			ZeroVisualClient.LOGGER.info("Dev screenshots: menus");
			ClientTickEvents.END_CLIENT_TICK.register(DevScreenshots::menus);
		} else if (args.contains("--zvDevShotWorld")) {

			int from = args.indexOf("--zvDevShotFrom");
			if (from >= 0 && from + 1 < args.size()) startFrom = Integer.parseInt(args.get(from + 1));
			ZeroVisualClient.LOGGER.info("Dev screenshots: world");
			ClientTickEvents.END_CLIENT_TICK.register(DevScreenshots::world);
		}
	}

	private static void menus(MinecraftClient mc) {

		if (!splashShot && mc.getOverlay() != null) {
			splashTicks++;
			if (splashTicks == 20) shot(mc, "zv_splash1");
			if (splashTicks == 50) {
				shot(mc, "zv_splash2");
				splashShot = true;
			}
			return;
		}
		if (step == 0 && !(mc.currentScreen instanceof TitleScreen)) return;
		ticks++;
		if (ticks % 40 != 0) return;

		ClickGui clickGui = ZeroVisualClient.get().modules().get(ClickGui.class);
		int fontStep = step / 2;
		if (fontStep < FONTS.size()) {
			if (step % 2 == 0) {
				clickGui.font.set(FONTS.get(fontStep));
				mc.setScreen(new ClickGuiScreen(null));
			} else {
				shot(mc, "zv_menu_" + FONTS.get(fontStep).toLowerCase());
			}
		} else if (step == FONTS.size() * 2) {
			clickGui.font.set("Inter");
			mc.setScreen(new AccountScreen(new TitleScreen()));
		} else if (step == FONTS.size() * 2 + 1) {
			shot(mc, "zv_accounts");
		} else if (step == FONTS.size() * 2 + 2) {
			mc.setScreen(new TitleScreen());
		} else if (step == FONTS.size() * 2 + 3) {
			shot(mc, "zv_title");
		} else {
			mc.scheduleStop();
		}
		step++;
	}

	private static final int SEASONS_STEP = 218;

	private static void seasons(MinecraftClient mc) {
		String[] modes = {"Autumn", "Winter", "Spring", "Summer"};
		int n = step - SEASONS_STEP, season = n / 10;
		var module = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.Seasons.class);
		if (season >= modes.length) {
			module.setEnabled(false);
			mc.scheduleStop();
			return;
		}
		if (n % 10 == 0) {
			mc.options.hudHidden = true;
			mc.options.setPerspective(net.minecraft.client.option.Perspective.FIRST_PERSON);
			mc.player.setPitch(18);
			runCommand(mc, "time set noon");
			module.mode.set(modes[season]);
			module.setEnabled(true);
		}
		if (n % 10 == 9) timedShots.put(ticks + 5, "zv_seasons_" + modes[season].toLowerCase());
		step++;
	}

	private static void world(MinecraftClient mc) {
		if (mc.world == null || mc.player == null) return;
		ticks++;
		if (movingTicks > 0) {

			Vec3d look = mc.player.getRotationVector().multiply(1, 0, 1).normalize().multiply(0.25);
			mc.player.setVelocity(look.x, mc.player.getVelocity().y, look.z);
			movingTicks--;
		}
		if (spinTicks > 0) {
			mc.player.setYaw(mc.player.getYaw() + 9);
			spinTicks--;
		}
		if (pendingShot != null && --pendingShotTicks <= 0) {
			shot(mc, pendingShot);
			pendingShot = null;
		}
		if (timedShots.containsKey(ticks)) shot(mc, timedShots.remove(ticks));
		if (ticks < 100 || ticks % 30 != 0) return;
		if (step >= SEASONS_STEP) {
			seasons(mc);
			return;
		}

		switch (step) {
			case 0 -> {
				ZeroVisualClient.get().modules().get(NoHurtCam.class).toggle();
				var modules = ZeroVisualClient.get().modules();
				modules.get(com.zerovisual.module.impl.visuals.Nametags.class).setEnabled(true);
				modules.get(com.zerovisual.module.impl.visuals.Nametags.class).self.set(true);
				modules.get(com.zerovisual.module.impl.hud.Minimap.class).setEnabled(true);
				summonItems(mc);
				var waypoints = ZeroVisualClient.get().waypoints();
				if (waypoints.current().isEmpty()) {
					Vec3d ahead = mc.player.getPos().add(mc.player.getRotationVector().multiply(1, 0, 1).normalize().multiply(12));
					waypoints.add("База", (int) ahead.x, (int) ahead.y, (int) ahead.z);
					waypoints.add("Шахта", mc.player.getBlockX() + 400, 40, mc.player.getBlockZ() - 250);
				}
			}
			case 1 -> {

				mc.world.getEntitiesByClass(PigEntity.class, mc.player.getBoundingBox().expand(8), e -> true)
					.stream().findFirst().ifPresent(TargetTracker::onAttack);
			}
			case 2 -> {

				runCommand(mc, "damage @e[type=pig,limit=1,sort=nearest] 3");
				pendingShot = "zv_world_hud";
				pendingShotTicks = 10;
			}
			case 3 -> {
				mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
				movingTicks = 25;
			}
			case 4 -> shot(mc, "zv_world_cape");
			case 5 -> {
				mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
				HitParticles particles = ZeroVisualClient.get().modules().get(HitParticles.class);

				particles.lifetime.set(3.0);
				particles.gravity.set(false);
				particles.spawn(mc.player);
			}
			case 6 -> {

				runCommand(mc, "kill @e[type=pig]");
				pendingShot = "zv_world_particles";
				pendingShotTicks = 8;
			}
			case 7 -> {
				mc.options.setPerspective(Perspective.FIRST_PERSON);

				mc.player.networkHandler.sendChatMessage("Привет! Это ChatHeads");
				mc.player.networkHandler.sendChatMessage("Длинное сообщение, чтобы проверить перенос строк: голова только у первой строки, а текст всех строк выровнен");
				mc.setScreen(new ChatScreen(""));
			}
			case 8 -> shot(mc, "zv_world_chat");
			case 9 -> mc.setScreen(new com.zerovisual.gui.WaypointsScreen(null));
			case 10 -> shot(mc, "zv_world_waypoints");
			case 11 -> {
				mc.setScreen(null);
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.MotionBlur.class).setEnabled(true);
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.FullBright.class).setEnabled(true);
				spinTicks = 60;
			}
			case 12 -> shot(mc, "zv_world_motionblur");
			case 13 -> {

				String name = mc.player.getName().getString();
				runCommand(mc, "execute at " + name + " run fill ~-5 ~30 ~-5 ~5 ~30 ~5 minecraft:smooth_stone");
				runCommand(mc, "execute at " + name + " run tp " + name + " ~ ~31 ~");
			}
			case 14 -> {

				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.MotionBlur.class).setEnabled(false);
				spinTicks = 0;
				mc.player.setPitch(75);
				var jump = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.JumpCircles.class);
				jump.setEnabled(true);
				jump.mode.set("Star");
				jump.spawn(mc.player.getPos());
				pendingShot = "zv_world_star";
				pendingShotTicks = 5;
			}
			case 15 -> {
				var jump = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.JumpCircles.class);
				jump.mode.set("Shatter");
				jump.breakAfter.set(0.3);
				jump.spawn(mc.player.getPos());

				pendingShot = "zv_world_shatter";
				pendingShotTicks = 14;
			}
			case 16 -> {

				mc.player.setPitch(10);
				Vec3d front = mc.player.getPos().add(mc.player.getRotationVector().multiply(1, 0, 1).normalize().multiply(4));
				runCommand(mc, String.format(java.util.Locale.ROOT, "summon pig %.2f %.2f %.2f {NoAI:1b}", front.x, front.y, front.z));
				var kill = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.cosmetics.KillEffect.class);
				kill.setEnabled(true);
				kill.style.set("Black hole");
			}
			case 17 -> {
				mc.world.getEntitiesByClass(PigEntity.class, mc.player.getBoundingBox().expand(8), e -> true)
					.stream().findFirst().ifPresent(TargetTracker::onAttack);
				runCommand(mc, "kill @e[type=pig]");

				timedShots.put(ticks + 18, "zv_world_hole1");
				timedShots.put(ticks + 40, "zv_world_hole2");
				timedShots.put(ticks + 60, "zv_world_hole3");
			}
			case 18, 19 -> {

			}
			case 20 -> {

				var sky = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.CustomSky.class);
				sky.setEnabled(true);
				sky.mode.set("Galaxy");
				runCommand(mc, "time set 18000");
				mc.player.setYaw(0);
				mc.player.setPitch(-35);
			}
			case 21 -> shot(mc, "zv_sky_galaxy");
			case 22 -> {
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.CustomSky.class).mode.set("Realistic");
				runCommand(mc, "time set 12400");
				mc.player.setYaw(90);
				mc.player.setPitch(-10);
			}
			case 23 -> shot(mc, "zv_sky_sunset");
			case 24 -> {
				var sky = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.CustomSky.class);
				sky.setEnabled(true);
				sky.mode.set("Black hole");

				mc.options.hudHidden = true;
				var m = ZeroVisualClient.get().modules();
				m.get(com.zerovisual.module.impl.utilities.Waypoints.class).setEnabled(false);
				m.get(com.zerovisual.module.impl.cosmetics.Pet.class).setEnabled(false);
				String who = mc.player.getName().getString();
				runCommand(mc, "effect clear " + who);
				runCommand(mc, "kill @e[type=!player]");
				runCommand(mc, "execute at " + who + " run fill ~-2 140 ~-2 ~2 140 ~2 minecraft:barrier");
				runCommand(mc, "execute at " + who + " run tp " + who + " ~ 141 ~");
				mc.player.setYaw(-143.7f);
				mc.player.setPitch(-12);
			}
			case 25 -> {
				shot(mc, "zv_sky_blackhole");
				mc.options.hudHidden = false;
			}
			case 26 -> {
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.CustomSky.class).setEnabled(false);
				runCommand(mc, "time set 6000");
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.cosmetics.Pet.class).setEnabled(true);
				var glint = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.GlintColor.class);
				glint.setEnabled(true);
				glint.color.set(0xFFFF3050);
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.hud.LowHealth.class).setEnabled(true);
				String name = mc.player.getName().getString();
				runCommand(mc, "item replace entity " + name + " weapon.mainhand with minecraft:iron_sword[enchantments={levels:{\"minecraft:sharpness\":5}}]");
				runCommand(mc, "item replace entity " + name + " weapon.offhand with minecraft:totem_of_undying");
				mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
				mc.player.setYaw(30);
				mc.player.setPitch(15);

				movingTicks = 40;
			}
			case 27 -> shot(mc, "zv_pet");
			case 28 -> mc.options.setPerspective(Perspective.FIRST_PERSON);
			case 29 -> shot(mc, "zv_glint");
			case 30 -> {
				runCommand(mc, "damage " + mc.player.getName().getString() + " 100");
				timedShots.put(ticks + 7, "zv_totem1");
				timedShots.put(ticks + 22, "zv_totem2");
			}
			case 31, 32 -> {

			}
			case 33 -> {

				String who = mc.player.getName().getString();
				runCommand(mc, "kill @e[type=!player]");
				runCommand(mc, "execute at " + who + " run fill ~-4 150 ~-4 ~4 150 ~4 minecraft:barrier");
				runCommand(mc, "execute at " + who + " run tp " + who + " ~ 151 ~");
				mc.options.hudHidden = true;
				mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
				mc.player.setPitch(25);
				var pet = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.cosmetics.Pet.class);
				pet.setEnabled(true);
				pet.type.set("Mini me");
				pet.armor.set("Diamond");
			}
			case 34 -> {

			}
			case 35 -> shot(mc, "zv_pet_stand");
			case 36 -> {

				mc.player.setYaw(mc.player.getYaw() + 150);
				mc.player.setBodyYaw(mc.player.getYaw());
				timedShots.put(ticks + 6, "zv_pet_run");
			}
			case 37, 38, 39 -> {

			}
			case 40 -> shot(mc, "zv_pet_sit");
			case 41 -> {

				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.ItemPhysics.class).setEnabled(true);
				mc.options.hudHidden = true;
				mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
				mc.player.setPitch(-5);
				String who = mc.player.getName().getString();
				runCommand(mc, "kill @e[type=!player]");
				runCommand(mc, "item replace entity " + who + " weapon.mainhand with minecraft:golden_apple 16");
			}
			case 42 -> {
				mc.player.dropSelectedItem(true);
				timedShots.put(ticks + 4, "zv_items_fly");
				timedShots.put(ticks + 8, "zv_items_fly2");
			}
			case 43 -> mc.options.hudHidden = false;
			case 44 -> {

				String who = mc.player.getName().getString();
				runCommand(mc, "kill @e[type=!player]");
				runCommand(mc, "execute at " + who + " run fill ~-4 150 ~-4 ~4 150 ~4 minecraft:barrier");
				runCommand(mc, "execute at " + who + " run tp " + who + " ~ 151 ~ 0 40");
				mc.options.hudHidden = true;
				mc.options.setPerspective(Perspective.FIRST_PERSON);
				var pet = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.cosmetics.Pet.class);
				pet.setEnabled(true);
				pet.type.set("Mini me");
				pet.armor.set("Diamond");
			}
			case 45 -> {
				mc.player.setYaw(0);
				mc.player.setPitch(40);
				var pet = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.cosmetics.Pet.class);

				pet.placeAt(mc.player.getPos().add(0, 0, 2), 180);
				timedShots.put(ticks + 70, "zv_mini_arms");
				timedShots.put(ticks + 210, "zv_mini_tap");
				timedShots.put(ticks + 330, "zv_mini_sit");
			}
			case 46, 47, 48, 49, 50, 51, 52, 53, 54, 55 -> {

			}
			case 56 -> mc.options.hudHidden = false;
			case 57 -> {

				mc.options.hudHidden = false;
				mc.options.setPerspective(Perspective.FIRST_PERSON);
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.HitboxColor.class).setEnabled(true);
				String who = mc.player.getName().getString();
				runCommand(mc, "kill @e[type=!player]");
				mc.player.setPitch(35);

				var spot = mc.player.getEyePos().add(mc.player.getRotationVec(1f).multiply(2.5, 2.5, 2.5)).add(0, -0.45, 0);
				runCommand(mc, String.format(java.util.Locale.ROOT, "summon minecraft:pig %.2f %.2f %.2f {NoAI:1b}", spot.x, spot.y, spot.z));
				timedShots.put(ticks + 15, "zv_hitbox");
			}
			case 58 -> {

				var modules = ZeroVisualClient.get().modules();
				modules.get(com.zerovisual.module.impl.visuals.SmoothSwap.class).setEnabled(true);
				modules.get(com.zerovisual.module.impl.visuals.SmoothSwap.class).duration.set(400.0);
				modules.get(com.zerovisual.module.impl.visuals.ItemZoom.class).setEnabled(true);
				runCommand(mc, "item replace entity " + mc.player.getName().getString() + " hotbar.0 with minecraft:diamond 32");
				mc.setScreen(new net.minecraft.client.gui.screen.ingame.InventoryScreen(mc.player));
			}
			case 59 -> {
				mc.interactionManager.clickSlot(mc.player.currentScreenHandler.syncId, 36, 0, net.minecraft.screen.slot.SlotActionType.QUICK_MOVE, mc.player);
				timedShots.put(ticks + 3, "zv_swap1");
				timedShots.put(ticks + 5, "zv_swap2");
			}
			case 60 -> {
				shot(mc, "zv_swap_done");
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.SmoothSwap.class).duration.set(160.0);
				mc.setScreen(null);
			}
			case 61 -> {

				mc.options.hudHidden = false;
				mc.setScreen(com.zerovisual.gui.PwfScreen.host(null));
			}
			case 62 -> {

				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.utilities.PlayWithFriends.class).noLicense.set(true);
				mc.getServer().setOnlineMode(false);
				com.zerovisual.pwf.PwfSelfTest.run(com.zerovisual.pwf.PwfManager.currentHost(mc.getServer().getServerPort()), mc.getServer().getServerPort(), ZeroVisualClient.LOGGER::info);
				timedShots.put(ticks + 4, "zv_pwf_invite");
			}
			case 63, 64 -> {

			}
			case 65 -> shot(mc, "zv_pwf_connected");
			case 66 -> {

				mc.setScreen(null);
				mc.options.setPerspective(Perspective.FIRST_PERSON);
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.ShieldColor.class).setEnabled(true);
				String who = mc.player.getName().getString();
				runCommand(mc, "kill @e[type=!player]");
				runCommand(mc, "item replace entity " + who + " weapon.offhand with minecraft:shield");
				mc.player.setPitch(10);
				Vec3d spot = mc.player.getPos().add(mc.player.getRotationVector().multiply(1, 0, 1).normalize().multiply(2.5));
				runCommand(mc, String.format(java.util.Locale.ROOT, "summon minecraft:husk %.2f %.2f %.2f {NoAI:1b,Silent:1b,HandItems:[{id:\"minecraft:shield\",count:1},{}],Rotation:[%.1ff,0f]}",
					spot.x, spot.y, spot.z, mc.player.getYaw() + 180));
				timedShots.put(ticks + 230, "zv_shield_ready");
			}
			case 67, 68, 69, 70, 71, 72, 73, 74 -> {

			}
			case 75 -> {

				mc.player.getItemCooldownManager().set(mc.player.getOffHandStack(), 100);
				var shield = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.ShieldColor.class);
				mc.world.getEntitiesByClass(net.minecraft.entity.mob.HuskEntity.class, mc.player.getBoundingBox().expand(8), e -> true).forEach(shield::onShieldBreak);
				timedShots.put(ticks + 5, "zv_shield_broken");
			}
			case 76 -> {
				mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
				timedShots.put(ticks + 10, "zv_shield_f5");
			}
			case 77, 78 -> {

			}
			case 79 -> {
				mc.options.setPerspective(Perspective.FIRST_PERSON);
				timedShots.put(ticks + 5, "zv_shield_after");
			}
			case 80 -> {
			}
			case 81 -> {

				mc.setScreen(null);
				mc.options.hudHidden = true;
				String who = mc.player.getName().getString();
				runCommand(mc, "kill @e[type=!player]");
				runCommand(mc, "time set 6000");
				runCommand(mc, "item replace entity " + who + " weapon.offhand with minecraft:shield");
				runCommand(mc, "execute at " + who + " run fill ~-4 150 ~-4 ~4 150 ~4 minecraft:smooth_stone");
				runCommand(mc, "execute at " + who + " run tp " + who + " ~ 151 ~");
				mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
				mc.player.setPitch(0);
				for (var m : ZeroVisualClient.get().modules().getModules()) {
					String n = m.getName();
					if (n.equals("HitParticles") || n.equals("KillEffect") || n.equals("Nametags") || n.equals("TotemPop") || n.equals("JumpCircles")) m.setEnabled(false);
				}
			}
			case 82, 83 -> {

			}
			case 84, 85, 86, 87, 88, 89, 90, 91, 92, 93 -> {
				var emote = com.zerovisual.emote.Emotes.ALL.get(step - 84);
				com.zerovisual.emote.EmoteManager.play(mc.player.getUuid(), emote);
				timedShots.put(ticks + 14, "zv_emote_" + emote.id());
			}
			case 94 -> {
				com.zerovisual.emote.EmoteManager.clear();
				mc.options.setPerspective(Perspective.FIRST_PERSON);
				mc.options.hudHidden = false;
				com.zerovisual.gui.EmoteWheelScreen.keepOpen = true;
				mc.setScreen(new com.zerovisual.gui.EmoteWheelScreen(ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.cosmetics.EmoteMenu.class)));
				timedShots.put(ticks + 15, "zv_emote_wheel");
			}
			case 95 -> {
				com.zerovisual.gui.EmoteWheelScreen.keepOpen = false;
				mc.setScreen(null);
			}
			case 96 -> {

				mc.setScreen(null);
				String who = mc.player.getName().getString();
				var m = ZeroVisualClient.get().modules();
				m.get(com.zerovisual.module.impl.visuals.TargetEsp.class).setEnabled(true);
				m.get(com.zerovisual.module.impl.visuals.JumpCircles.class).setEnabled(true);
				m.get(com.zerovisual.module.impl.cosmetics.KillEffect.class).setEnabled(true);
				m.get(com.zerovisual.module.impl.cosmetics.Wings.class).setEnabled(true);
				m.get(com.zerovisual.module.impl.visuals.Crosshair.class).setEnabled(true);
				m.get(com.zerovisual.module.impl.visuals.CustomSky.class).setEnabled(false);
				runCommand(mc, "kill @e[type=!player]");
				runCommand(mc, "time set 6000");
				runCommand(mc, "execute at " + who + " run fill ~-10 150 ~-10 ~10 150 ~10 minecraft:grass_block");
				runCommand(mc, "execute at " + who + " run tp " + who + " ~ 151 ~");
				mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
				mc.player.setPitch(30);
			}
			case 97 -> {
				var jump = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.JumpCircles.class);
				jump.mode.set("Glyphs");
				jump.radius.set(2.0);
				jump.duration.set(2.0);
				jump.spawn(mc.player.getPos());
				timedShots.put(ticks + 22, "zv_fx_glyphs");
			}
			case 98 -> {
				var jump = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.JumpCircles.class);
				jump.mode.set("Block wave");
				jump.spawn(mc.player.getPos());
				timedShots.put(ticks + 14, "zv_fx_wave");
			}
			case 99 -> {
				mc.player.setPitch(10);
				var ahead = mc.player.getRotationVector().multiply(1, 0, 1).normalize();
				var at = mc.player.getPos().add(ahead.multiply(4.5)).add(-ahead.z * 2.2, 0, ahead.x * 2.2);
				runCommand(mc, String.format(java.util.Locale.ROOT, "summon minecraft:husk %.2f %.2f %.2f {NoAI:1b,Silent:1b}", at.x, at.y, at.z));
			}
			case 100 -> {
				var esp = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.TargetEsp.class);
				esp.style.set("Crystals");
				esp.keepTime.set(10.0);
				mc.world.getEntitiesByClass(net.minecraft.entity.mob.HuskEntity.class, mc.player.getBoundingBox().expand(10), e -> true).stream().findFirst().ifPresent(TargetTracker::onAttack);
				timedShots.put(ticks + 15, "zv_fx_crystals");
			}
			case 101 -> {
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.TargetEsp.class).style.set("Pulse");
				timedShots.put(ticks + 12, "zv_fx_pulse");
			}
			case 102 -> {
				runCommand(mc, "damage @e[type=husk,limit=1] 1");
				timedShots.put(ticks + 4, "zv_fx_pulse_hit");
			}
			case 103 -> {
				var kill = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.cosmetics.KillEffect.class);
				kill.style.set("Soul");
				mc.world.getEntitiesByClass(net.minecraft.entity.mob.HuskEntity.class, mc.player.getBoundingBox().expand(10), e -> true).stream().findFirst().ifPresent(kill::trigger);
				timedShots.put(ticks + 22, "zv_fx_soul");
			}
			case 104 -> {
				var wings = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.cosmetics.Wings.class);
				wings.style.set("Dragon");
				mc.options.hudHidden = true;
				timedShots.put(ticks + 12, "zv_fx_dragon");
			}
			case 105 -> {
				mc.options.setPerspective(Perspective.FIRST_PERSON);
				mc.player.setPitch(-28);
				var sky = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.CustomSky.class);
				sky.setEnabled(true);
				sky.mode.set("Rifts");
				timedShots.put(ticks + 20, "zv_fx_rifts");
			}
			case 106, 107, 108, 109, 110 -> {
				mc.options.hudHidden = false;
				mc.player.setPitch(0);
				var cross = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.Crosshair.class);
				String style = new String[]{"T", "Square", "Brackets", "Chevron", "Diamond"}[step - 106];
				cross.style.set(style);
				cross.size.set(6.0);
				timedShots.put(ticks + 6, "zv_fx_cross_" + style.toLowerCase());
			}
			case 111, 112, 113, 114 -> {
				var anim = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.visuals.Animations.class);
				anim.setEnabled(true);
				anim.mode.set(new String[]{"Stab", "Slam", "Backhand", "Twirl"}[step - 111]);
				anim.swingSpeed.set(0.4);
				mc.player.swingHand(net.minecraft.util.Hand.MAIN_HAND);
				timedShots.put(ticks + 5, "zv_fx_anim_" + (step - 111));
			}
			case 115 -> {
				mc.options.hudHidden = true;
				mc.options.setPerspective(Perspective.FIRST_PERSON);
				mc.player.setPitch(-34);
				timedShots.put(ticks + 6, "zv_fx_rifts_a");
			}
			case 116 -> {
				mc.player.setYaw(mc.player.getYaw() + 14);
				timedShots.put(ticks + 6, "zv_fx_rifts_b");
			}
			case 117 -> mc.options.hudHidden = false;
			case 118 -> {

				mc.setScreen(null);
				mc.options.hudHidden = false;
				String who = mc.player.getName().getString();
				runCommand(mc, "effect give " + who + " minecraft:speed 300 1");
				runCommand(mc, "effect give " + who + " minecraft:strength 300 0");
				runCommand(mc, "effect give " + who + " minecraft:regeneration 300 2");
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.hud.Potions.class).setEnabled(true);
				timedShots.put(ticks + 25, "zv_hud_default");
			}
			case 119 -> {
				var style = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.hud.HudStyle.class);
				style.outline.set(true);
				style.outlineWidth.set(1.5);
				style.radius.set(2.0);
				style.opacity.set(0.5);
				style.background.set(0xFF1E3A8A);
				timedShots.put(ticks + 6, "zv_hud_custom");
			}
			case 120 -> {
				var style = ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.hud.HudStyle.class);
				style.outline.set(false);
				style.outlineWidth.set(1.0);
				style.radius.set(6.0);
				style.opacity.set(0.88);
				style.background.set(0xFF0D0D12);
			}
			case 121 -> {

				mc.options.hudHidden = true;
				for (var m : ZeroVisualClient.get().modules().getModules())
					if (m.getCategory() != com.zerovisual.module.Category.HUD && !m.getName().equals("ClickGUI") && !m.getName().equals("EmoteMenu")) m.setEnabled(false);
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.cosmetics.Halo.class).setEnabled(true);
				mc.options.getFov().setValue(30);
				mc.options.setPerspective(Perspective.THIRD_PERSON_FRONT);
				mc.player.setPitch(12);
				timedShots.put(ticks + 10, "zv_halo_front");
			}
			case 122 -> {
				mc.options.setPerspective(Perspective.THIRD_PERSON_BACK);
				mc.player.setPitch(45);
				timedShots.put(ticks + 10, "zv_halo_above");
			}
			case 123 -> {
				ZeroVisualClient.get().modules().get(com.zerovisual.module.impl.cosmetics.Halo.class).setEnabled(false);
				mc.options.getFov().setValue(70);
				mc.options.hudHidden = false;
			}

			case 160 -> mc.setScreen(new com.zerovisual.gui.MusicScreen(null));
			case 161 -> ZeroVisualClient.LOGGER.info("[sys] {} by {} in {}, paused {}, at {} ms",
				com.zerovisual.music.MusicPlayer.current() == null ? "nothing" : com.zerovisual.music.MusicPlayer.current().title,
				com.zerovisual.music.MusicPlayer.current() == null ? "" : com.zerovisual.music.MusicPlayer.current().artist,
				com.zerovisual.music.MusicPlayer.current() == null ? "" : com.zerovisual.music.MusicPlayer.current().label,
				com.zerovisual.music.MusicPlayer.isPaused(), com.zerovisual.music.MusicPlayer.position());
			case 162 -> shot(mc, "zv_sys_menu");
			case 163 -> com.zerovisual.music.MusicPlayer.togglePause();
			case 164, 165 -> ZeroVisualClient.LOGGER.info("[sys] after pause: paused {}, at {} ms", com.zerovisual.music.MusicPlayer.isPaused(), com.zerovisual.music.MusicPlayer.position());
			case 166 -> {
				com.zerovisual.music.MusicPlayer.togglePause();
				com.zerovisual.music.MusicPlayer.seek(90_000);
			}
			case 167 -> {
				mc.setScreen(null);
				ZeroVisualClient.LOGGER.info("[sys] after play + seek: paused {}, at {} ms", com.zerovisual.music.MusicPlayer.isPaused(), com.zerovisual.music.MusicPlayer.position());
			}
			case 168 -> shot(mc, "zv_sys_hud");
			case 169 -> mc.scheduleStop();

			case 170 -> {
				mc.setScreen(new com.zerovisual.gui.MusicScreen(null));
				com.zerovisual.gui.MusicScreen.devSearch("kamz0ner");
			}
			case 171, 172 -> {
			}
			case 173 -> com.zerovisual.gui.MusicScreen.devPlay(0);
			case 174 -> shot(mc, "zv_yt_waiting");
			case 175 -> {
				ZeroVisualClient.LOGGER.info("[yt] {} at {} ms, loading {}, page {}",
					com.zerovisual.music.MusicPlayer.current() == null ? "nothing" : com.zerovisual.music.MusicPlayer.current().title,
					com.zerovisual.music.MusicPlayer.position(), com.zerovisual.music.MusicPlayer.isLoading(), com.zerovisual.music.YouTubeLink.pageOnline());

				if (++holdSteps < 60) step--;
			}
			case 176 -> {
				com.zerovisual.music.MusicPlayer.seek(60_000);
				shot(mc, "zv_yt_playing");
			}
			case 177, 178 -> ZeroVisualClient.LOGGER.info("[yt] after seek at {} ms, paused {}", com.zerovisual.music.MusicPlayer.position(), com.zerovisual.music.MusicPlayer.isPaused());
			case 179 -> {
				com.zerovisual.music.MusicPlayer.stop();
				mc.scheduleStop();
			}

			case 180 -> mc.setScreen(new com.zerovisual.gui.MusicScreen(null));
			case 181, 182 -> {
			}
			case 183 -> shot(mc, "zv_music_popular");
			case 184 -> com.zerovisual.gui.MusicScreen.devPlay(0);
			case 185, 186, 187 -> ZeroVisualClient.LOGGER.info("[music] {} at {} ms, loading {}",
				com.zerovisual.music.MusicPlayer.current() == null ? "nothing" : com.zerovisual.music.MusicPlayer.current().title,
				com.zerovisual.music.MusicPlayer.position(), com.zerovisual.music.MusicPlayer.isLoading());
			case 188 -> shot(mc, "zv_music_playing");
			case 189 -> com.zerovisual.gui.MusicScreen.devSearch("макс корж");
			case 190, 191 -> {
			}
			case 192 -> shot(mc, "zv_music_search");
			case 193 -> com.zerovisual.gui.MusicScreen.devTab(1);
			case 194 -> shot(mc, "zv_music_together");
			case 195 -> {
				mc.setScreen(null);
				com.zerovisual.music.MusicPlayer.seek(60_000);
			}
			case 196, 197 -> ZeroVisualClient.LOGGER.info("[music] after seek at {} ms, loading {}",
				com.zerovisual.music.MusicPlayer.position(), com.zerovisual.music.MusicPlayer.isLoading());
			case 198 -> shot(mc, "zv_music_hud");
			case 199 -> com.zerovisual.music.MusicPlayer.stop();

			case 200 -> mc.setScreen(new com.zerovisual.gui.MusicScreen(null));
			case 201 -> com.zerovisual.gui.MusicScreen.devTab(1);
			case 202 -> shot(mc, "zv_music_together_list");
			case 203 -> {
				var others = com.zerovisual.music.MusicRoom.listening();
				ZeroVisualClient.LOGGER.info("[music] others in the room: {}", others.size());
				if (!others.isEmpty()) com.zerovisual.music.MusicRoom.follow(others.get(0).player);
			}
			case 204, 205, 206 -> ZeroVisualClient.LOGGER.info("[music] following: {} at {} ms, loading {}",
				com.zerovisual.music.MusicPlayer.current() == null ? "nothing" : com.zerovisual.music.MusicPlayer.current().title,
				com.zerovisual.music.MusicPlayer.position(), com.zerovisual.music.MusicPlayer.isLoading());
			case 207 -> shot(mc, "zv_music_following");
			case 208, 209, 210, 211 -> ZeroVisualClient.LOGGER.info("[music] following: {} at {} ms, paused {}",
				com.zerovisual.music.MusicPlayer.current() == null ? "nothing" : com.zerovisual.music.MusicPlayer.current().id,
				com.zerovisual.music.MusicPlayer.position(), com.zerovisual.music.MusicPlayer.isPaused());
			case 212 -> com.zerovisual.music.MusicPlayer.stop();
			default -> mc.scheduleStop();
		}
		step++;
		if (step == 1 && startFrom > 1) step = startFrom;
	}

	private static void runCommand(MinecraftClient mc, String command) {
		var server = mc.getServer();
		if (server == null) return;
		server.execute(() -> server.getCommandManager().executeWithPrefix(server.getCommandSource(), command));
	}

	private static void summonItems(MinecraftClient mc) {
		var server = mc.getServer();
		if (server == null) return;
		Vec3d front = mc.player.getPos().add(mc.player.getRotationVector().multiply(1, 0, 1).normalize().multiply(2.5));
		String[] items = {"diamond_sword", "golden_apple", "grass_block", "ender_pearl"};
		String player = mc.player.getName().getString();
		server.execute(() -> {
			server.getCommandManager().executeWithPrefix(server.getCommandSource(), "give " + player + " minecraft:totem_of_undying 3");
			server.getCommandManager().executeWithPrefix(server.getCommandSource(), "give " + player + " minecraft:diamond_pickaxe 1");
			server.getCommandManager().executeWithPrefix(server.getCommandSource(), "item replace entity " + player + " armor.chest with minecraft:diamond_chestplate");
			server.getCommandManager().executeWithPrefix(server.getCommandSource(), "item replace entity " + player + " armor.head with minecraft:iron_helmet");

			server.getCommandManager().executeWithPrefix(server.getCommandSource(), "gamemode survival " + player);
			server.getCommandManager().executeWithPrefix(server.getCommandSource(), String.format(java.util.Locale.ROOT,
				"summon pig %.2f %.2f %.2f {NoAI:1b}", front.x + 1.5, front.y + 0.5, front.z));
			for (int i = 0; i < items.length; i++) {
				String command = String.format(java.util.Locale.ROOT, "summon item %.2f %.2f %.2f {Item:{id:\"minecraft:%s\",count:1}}",
					front.x + (i - 1.5) * 0.6, front.y + 0.5, front.z, items[i]);
				server.getCommandManager().executeWithPrefix(server.getCommandSource(), command);
			}
		});
	}

	private static void shot(MinecraftClient mc, String name) {
		ScreenshotRecorder.saveScreenshot(mc.runDirectory, name + ".png", mc.getFramebuffer(),
			message -> ZeroVisualClient.LOGGER.info("Dev screenshot: {}", message.getString()));
	}
}
