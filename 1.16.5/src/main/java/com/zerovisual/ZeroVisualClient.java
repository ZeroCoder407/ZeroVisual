package com.zerovisual;

import com.zerovisual.config.ConfigManager;
import com.zerovisual.gui.HudEditor;
import com.zerovisual.module.ModuleManager;
import com.zerovisual.emote.LookSync;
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

	@Override
	public void onInitializeClient() {
		instance = this;
		EmoteMenu.registerKeyBinding();
		MusicMenu.registerKeyBinding();
		Zoom.registerKeyBinding();
		modules = new ModuleManager();
		modules.init();
		config = new ConfigManager(modules);
		config.load();

		HudEditor.register();
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			modules.onTick();
			LookSync.tick(client);
		});

		HudRenderCallback.EVENT.register((matrices, tickDelta) -> {
			MinecraftClient mc = MinecraftClient.getInstance();
			if (mc.options.hudHidden || mc.player == null) return;
			DrawContext ctx = new DrawContext(matrices);
			ctx.getMatrices().push();
			ctx.getMatrices().translate(0, 0, 200);
			modules.renderHud(ctx, tickDelta);
			ctx.getMatrices().pop();
		});

		WorldRenderEvents.AFTER_ENTITIES.register(context -> {
			if (MinecraftClient.getInstance().player == null) return;
			WorldRender.begin(context);
			WorldContext wc = WorldContext.of(context);
			Halo halo = modules.get(Halo.class);
			if (halo.isEnabled()) halo.render(wc);
			Wings wings = modules.get(Wings.class);
			if (wings.isEnabled()) wings.render(wc);
			Badges.render(wc);
			WorldRender.end();
		});

		ClientLifecycleEvents.CLIENT_STOPPING.register(client -> config.save());
		LOGGER.info("{} 1.16.5 core initialized with {} modules", NAME, modules.getModules().size());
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
}
