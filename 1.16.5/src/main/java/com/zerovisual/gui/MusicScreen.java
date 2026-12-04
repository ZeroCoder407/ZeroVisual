package com.zerovisual.gui;

import com.zerovisual.music.MusicCatalog;
import com.zerovisual.music.MusicPlayer;
import com.zerovisual.music.MusicQueue;
import com.zerovisual.music.MusicTrack;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.DrawContext;
import com.zerovisual.render.Render2D;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

/** A compact music catalog for 1.16.5: search, results, play and pause. */
public class MusicScreen extends Screen {
	private static final float ROW = 22;
	private TextFieldWidget search;
	private List<MusicTrack> results = new ArrayList<>();
	private boolean loading;
	private double scroll;

	public MusicScreen(Screen parent) {
		super(new LiteralText("Music"));
	}

	@Override
	protected void init() {
		search = new TextFieldWidget(textRenderer, width / 2 - 150, 28, 300, 20, new LiteralText("Search"));
		search.setMaxLength(80);
		addButton(search);
		setInitialFocus(search);
		load("");
	}

	private void load(String query) {
		loading = true;
		MusicCatalog.search(MusicCatalog.ALL, query).thenAccept(list -> client.execute(() -> {
			results = list;
			loading = false;
			scroll = 0;
		})).exceptionally(e -> {
			client.execute(() -> loading = false);
			return null;
		});
	}

	@Override
	public boolean isPauseScreen() {
		return false;
	}

	@Override
	public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
		DrawContext ctx = new DrawContext(matrices);
		ctx.fill(0, 0, width, height, 0xB0000000);
		super.render(matrices, mouseX, mouseY, delta);
		Render2D.text(ctx, "Music", width / 2f - 150, 12, 0xFFEDEDF5);

		float listX = width / 2f - 150, listY = 56, listW = 300, listH = height - 112;
		Theme.card(ctx, listX, listY, listW, listH);
		float maxScroll = Math.max(0, results.size() * ROW - listH);
		scroll = Math.max(0, Math.min(scroll, maxScroll));
		ctx.enableScissor((int) listX, (int) listY, (int) (listX + listW), (int) (listY + listH));
		for (int i = 0; i < results.size(); i++) {
			MusicTrack track = results.get(i);
			float ry = listY + i * ROW - (float) scroll;
			if (ry < listY - ROW || ry > listY + listH) continue;
			boolean hover = mouseX >= listX && mouseX <= listX + listW && mouseY >= ry && mouseY < ry + ROW;
			if (hover) Render2D.rect(ctx, listX, ry, listW, ROW, 3, 0x18FFFFFF);
			boolean playing = MusicPlayer.current() != null && MusicPlayer.current().same(track.svc, track.id);
			Render2D.circle(ctx, listX + 9, ry + ROW / 2f, playing ? 4 : 2.5f, playing ? Theme.accent() : Theme.TRACK);
			Render2D.text(ctx, track.title, listX + 18, ry + 3, playing ? Theme.TEXT : Theme.TEXT_MUTED);
			Render2D.text(ctx, track.artist + " · " + track.label, listX + 18, ry + 12, Theme.TEXT_DIM);
			String time = String.format("%d:%02d", track.duration / 60, track.duration % 60);
			Render2D.text(ctx, time, listX + listW - 8 - Render2D.textWidth(time), ry + 7, Theme.TEXT_DIM);
		}
		ctx.disableScissor();
		if (loading) Render2D.centeredText(ctx, "Loading...", width / 2f, listY + listH / 2, Theme.TEXT_DIM);
		else if (results.isEmpty()) Render2D.centeredText(ctx, "Nothing found", width / 2f, listY + listH / 2, Theme.TEXT_DIM);

		MusicTrack current = MusicPlayer.current();
		if (current != null) {
			float by = height - 48;
			Theme.card(ctx, listX, by, listW, 36);
			Render2D.text(ctx, current.title, listX + 8, by + 6, Theme.TEXT);
			Render2D.text(ctx, current.artist, listX + 8, by + 16, Theme.TEXT_DIM);
			String state = MusicPlayer.isLoading() ? "..." : MusicPlayer.isPaused() ? "Paused" : "Playing";
			Render2D.text(ctx, state, listX + listW - 8 - Render2D.textWidth(state), by + 6, Theme.TEXT_DIM);
			long length = Math.max(1, current.duration * 1000L);
			float p = Math.min(1, MusicPlayer.position() / (float) length);
			Render2D.rect(ctx, listX + 8, by + 29, listW - 16, 2, 1, Theme.TRACK);
			Render2D.rect(ctx, listX + 8, by + 29, (listW - 16) * p, 2, 1, ColorUtil.brighten(Theme.accent(), 1.2f));
		}
		Render2D.text(ctx, "Enter = search, Space = pause, Esc = close", width / 2f - 150, height - 9, Theme.TEXT_DIM);
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		if (super.mouseClicked(mouseX, mouseY, button)) return true;
		float listX = width / 2f - 150, listY = 56, listW = 300, listH = height - 112;
		if (mouseX >= listX && mouseX <= listX + listW && mouseY >= listY && mouseY <= listY + listH) {
			int index = (int) ((mouseY - listY + scroll) / ROW);
			if (index >= 0 && index < results.size()) {
				MusicQueue.play(new ArrayList<>(results), index);
				return true;
			}
		}
		return false;
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double amount) {
		scroll -= amount * 24;
		return true;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		if (keyCode == GLFW.GLFW_KEY_ENTER) {
			load(search.getText());
			return true;
		}
		if (keyCode == GLFW.GLFW_KEY_SPACE && !search.isFocused()) {
			MusicPlayer.togglePause();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}
}
