package com.zerovisual.module.impl.hud;

import com.zerovisual.ZeroVisualClient;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.Category;
import com.zerovisual.module.HudModule;
import com.zerovisual.module.Module;
import com.zerovisual.render.Anim;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.Render2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;

public class ModuleList extends HudModule {
	private static final float ROW_H = 13;
	private static final float GAP = 2;

	private static final class Row {
		final Module module;
		final Anim anim = new Anim(12f, 0f);
		int width;

		Row(Module module) { this.module = module; }
	}

	private final List<Row> rows = new ArrayList<>();
	private int revision = -1;
	private long nextMeasure;

	private void refreshRows() {
		com.zerovisual.module.ModuleManager manager = ZeroVisualClient.get().modules();
		long now = System.nanoTime();
		if (revision != manager.revision()) {
			revision = manager.revision();
			for (Module module : manager.getModules()) {
				if (!module.isEnabled() || !module.isToggleable() || module.getCategory() == Category.HUD) continue;
				boolean known = false;
				for (Row row : rows) if (row.module == module) { known = true; break; }
				if (!known) rows.add(new Row(module));
			}
			nextMeasure = now;
		}

		if (now < nextMeasure) return;
		nextMeasure = now + 1000000000L;
		boolean changed = false;
		for (Row row : rows) {
			int width = Render2D.textWidth(row.module.getName()) + 10;
			if (row.width != width) changed = true;
			row.width = width;
		}
		if (changed) rows.sort(Comparator.comparingInt((Row row) -> row.width).reversed());
	}

	public ModuleList() {
		super("ModuleList", "List of enabled modules");
		setEnabled(true);
	}

	@Override
	public boolean isDraggable() {
		return true;
	}

	@Override
	protected float[] defaultPosition(float screenW, float screenH, float w, float h) {
		return new float[]{screenW - w - 6, 6};
	}

	@Override
	public void render(GuiGraphicsExtractor ctx, float tickDelta) {
		refreshRows();
		float maxW = 0, totalH = 0;
		for (int i = rows.size() - 1; i >= 0; i--) {
			Row row = rows.get(i);
			boolean on = row.module.isEnabled();
			float t = row.anim.update(on);
			if (t <= 0.01f) {
				if (!on) rows.remove(i);
				continue;
			}
			maxW = Math.max(maxW, row.width);
			totalH += (ROW_H + GAP) * t;
		}

		boolean placeholder = totalH == 0;
		if (placeholder) {
			if (!isEditing()) return;
			maxW = Render2D.textWidth(getName()) + 10;
			totalH = ROW_H;
		}

		float[] pos = place(ctx, maxW, Math.max(ROW_H, totalH - GAP));
		float x = pos[0], y = pos[1];
		boolean rightAligned = x + maxW / 2 > ctx.guiWidth() / 2f;
		int accent = Theme.accent();
		int accentLight = Theme.accentLight();

		if (placeholder) {
			Render2D.rect(ctx, x, y, maxW, ROW_H, 3, Theme.cardColor());
			Render2D.text(ctx, getName(), x + 5, y + 3, Theme.TEXT_DIM);
			return;
		}

		for (int i = 0; i < rows.size(); i++) {
			Row row = rows.get(i);
			Module module = row.module;
			float t = row.anim.get();
			if (t <= 0.01f) continue;
			float w = row.width;

			float rx = rightAligned ? x + maxW - w * t : x - w * (1 - t);

			float prev = Render2D.getAlpha();
			Render2D.setAlpha(t);
			Render2D.rect(ctx, rx, y, w, ROW_H, 3, Theme.cardColor());
			float barX = rightAligned ? rx + w - 2 : rx;
			Render2D.gradientV(ctx, barX, y + 2, 2, ROW_H - 4, 1, accentLight, accent);
			Render2D.text(ctx, module.getName(), rx + (rightAligned ? 4 : 6), y + 3, ColorUtil.lerp(Theme.TEXT, accentLight, 0.15f));
			Render2D.setAlpha(prev);

			y += (ROW_H + GAP) * t;
		}
	}
}
