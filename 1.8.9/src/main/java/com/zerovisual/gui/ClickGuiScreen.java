package com.zerovisual.gui;

import com.google.gson.JsonObject;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.module.impl.hud.Notifications;
import com.zerovisual.module.impl.utilities.ClickGui;
import com.zerovisual.render.Anim;
import com.zerovisual.render.Blur;
import com.zerovisual.render.ColorUtil;
import com.zerovisual.render.Render2D;
import com.zerovisual.util.Lang;
import com.zerovisual.render.DrawContext;
import org.lwjgl.input.Keyboard;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

public class ClickGuiScreen extends ZvScreen {
	private static final float GAP = 10;
	private static final float SEARCH_W = 170;
	private static final float SEARCH_H = 20;

	private static final Map<Category, Panel.PanelState> LAYOUT = new EnumMap<>(Category.class);

	private final net.minecraft.client.gui.GuiScreen parent;
	private final List<Panel> panels = new ArrayList<>();
	private final Anim openAnim = new Anim(10f, 0f);
	private final Anim searchFocus = new Anim(14f, 0f);
	private final Anim profilesHover = new Anim(18f, 0f);

	private Panel dragging;
	private float dragOffsetX, dragOffsetY;
	private String search = "";
	private boolean searchFocused;
	private float scale = 1f;
	private final MenuLayout menu = new MenuLayout();
	private int perRow = 1;

	public ClickGuiScreen(net.minecraft.client.gui.GuiScreen parent) {
		this.parent = parent;
	}

	@Override
	protected void init() {
		panels.clear();
		Category[] categories = Category.values();

		perRow = Math.max(1, Math.min(categories.length, (int) ((width - 12 + GAP) / (Panel.WIDTH + GAP))));
		float total = perRow * Panel.WIDTH + (perRow - 1) * GAP;
		float startX = (width - total) / 2f;
		int rows = (categories.length + perRow - 1) / perRow;
		float startY = rows > 1 ? 6 : Math.min(36, height / 10f);
		float rowStep = (searchY() - 14 - startY) / rows;

		boolean offScreen = false;
		for (Category category : categories) {
			Panel.PanelState s = LAYOUT.get(category);

			if (s == null && !LAYOUT.isEmpty()) offScreen = true;
			if (s != null && (s.x < 0 || s.x > width - Panel.WIDTH || s.y < 0 || s.y > searchY() - 20 - Panel.HEADER - 24)) offScreen = true;
		}
		if (offScreen) LAYOUT.clear();

		for (int i = 0; i < categories.length; i++) {
			Category category = categories[i];
			float defaultX = startX + (i % perRow) * (Panel.WIDTH + GAP);
			float defaultY = startY + (i / perRow) * rowStep;
			Panel.PanelState state = LAYOUT.computeIfAbsent(category, c -> new Panel.PanelState(defaultX, defaultY));
			List<Module> modules = ZeroVisualClient.get().modules().getByCategory(category);
			panels.add(new Panel(category, modules, state));
		}
	}

	@Override
	public void renderBackground(DrawContext ctx, int mouseX, int mouseY, float delta) {
		if (client.theWorld == null) drawBackground(0);
		if (ZeroVisualClient.get().modules().get(ClickGui.class).blur.get()) Blur.apply();
		else Blur.stop();
		float o = openAnim.get();
		float dim = MenuLayout.style().dim.getFloat() * o;
		ctx.fillGradient(0, 0, width, height, ColorUtil.withAlpha(0x000000, dim * 7 / 13), ColorUtil.withAlpha(0x05030A, dim));
	}

	@Override
	public void render(DrawContext ctx, int mouseX, int mouseY, float delta) {

		Render2D.prepareGlass(MenuLayout.style().appearance.is("Liquid Glass"), net.minecraft.client.Minecraft.getMinecraft().displayWidth, net.minecraft.client.Minecraft.getMinecraft().displayHeight);
		float o = openAnim.update(1f);
		float eased = 1f - (1f - o) * (1f - o) * (1f - o);
		menu.animate();
		eased = menu.alpha;
		scale = menu.scale;
		double mx = toLocalX(mouseX);
		double my = toLocalY(mouseY);

		ctx.getMatrices().push();
		ctx.getMatrices().translate(width / 2f + menu.offsetX, height / 2f + menu.offset, 0);
		ctx.getMatrices().scale(scale, scale, 1);
		ctx.getMatrices().translate(-width / 2f, -height / 2f, 0);
		Render2D.setAlpha(eased);
		if (MenuLayout.classic()) {
			for (Panel panel : panels) panel.cascade = MenuLayout.style().motion.get().equals("Cascade")
				? 24 * MenuLayout.style().intensity.getFloat() * Math.max(0, 1 - menu.phase * 2 + panel.category.ordinal() / (float) panels.size()) : 0;
		}
		if (!MenuLayout.classic()) {
			menu.render(new MenuCanvas(ctx),panels,width,height,search,mx,my);
		} else {

			for (Panel panel : panels) {
				float bottom = searchY() - 20;
				for (Panel next : panels) {
					if (next.state.y > panel.state.y + Panel.HEADER && Math.abs(next.state.x - panel.state.x) < Panel.WIDTH)
						bottom = Math.min(bottom, next.state.y - 6);
				}
				panel.render(ctx, mx, my, search, bottom);
			}
		}
		if (MenuLayout.style().glow.get()) Render2D.shadow(ctx,(float)mx-4,(float)my-4,8,8,4,MenuLayout.style().glowSize.getFloat(),MenuLayout.highlight());
		renderSearch(ctx, mx, my);
		if (MenuLayout.classic() && MenuLayout.style().descriptions.get()) renderDescription(ctx, mx, my);

		Render2D.setAlpha(1f);
		ctx.getMatrices().pop();

		Notifications notifications = ZeroVisualClient.get().modules().get(Notifications.class);
		if (notifications.isEnabled()) notifications.renderOnTop(ctx);
	}

	private float searchX() {

		return (width - SEARCH_W - 80) / 2f;
	}

	private float searchY() {
		return height - SEARCH_H - 14;
	}

	private void renderSearch(DrawContext ctx, double mx, double my) {
		float x = searchX(), y = searchY();
		float f = searchFocus.update(searchFocused);
		int accent = Theme.menuAccent();

		MenuLayout.panel(new MenuCanvas(ctx), x, y, SEARCH_W, SEARCH_H);
		if (f > .01f) Render2D.outline(ctx, x, y, SEARCH_W, SEARCH_H, Math.min(10,MenuLayout.style().menuRadius.getFloat()), 1, ColorUtil.fade(accent,f));

		int iconColor = ColorUtil.lerp(Theme.menuMuted(), Theme.menuValue(), f);
		Render2D.outline(ctx, x + 8, y + 5.5f, 7, 7, 3.5f, 1.2f, iconColor);
		Render2D.rect(ctx, x + 14, y + 12, 3, 1.4f, 0.7f, iconColor);

		boolean empty = search.isEmpty();
		String shown = empty && !searchFocused ? Lang.get("zerovisual.gui.search") : search;
		if (searchFocused && (System.currentTimeMillis() / 500) % 2 == 0) shown += "_";
		Render2D.text(ctx, shown, x + 22, y + 6, empty ? Theme.menuMuted() : Theme.menuInk());

		float bx = profilesX(), bw = 74;
		float hv = profilesHover.update(mx >= bx && mx <= bx + bw && my >= y && my <= y + SEARCH_H);
		MenuLayout.panel(new MenuCanvas(ctx), bx, y, bw, SEARCH_H);
		if (hv > .01f) Render2D.outline(ctx, bx, y, bw, SEARCH_H, Math.min(10,MenuLayout.style().menuRadius.getFloat()), 1, ColorUtil.fade(accent,hv));
		Render2D.centeredText(ctx, "☰ " + Lang.get("zerovisual.profiles.title"), bx + bw / 2, y + 6, ColorUtil.lerp(Theme.menuMuted(), Theme.menuInk(), hv));
	}

	private float profilesX() {
		return searchX() + SEARCH_W + 6;
	}

	private void renderDescription(DrawContext ctx, double mx, double my) {
		Module hovered = null;
		for (int i = panels.size() - 1; i >= 0 && hovered == null; i--) {
			Panel panel = panels.get(i);
			if (panel.isHovered(mx, my)) hovered = panel.getHoveredModule(mx, my, search);
			if (panel.isHovered(mx, my)) break;
		}
		if (hovered == null) return;
		Render2D.centeredText(ctx, hovered.getDescription(), width / 2f, searchY() - 14, Theme.TEXT_MUTED);
	}

	private double toLocalX(double x) {
		return width / 2.0 + (x - width / 2.0 - menu.offsetX) / scale;
	}

	private double toLocalY(double y) {
		return height / 2.0 + (y - height / 2.0 - menu.offset) / scale;
	}

	@Override
	public boolean mouseClicked(double mouseX, double mouseY, int button) {
		double mx = toLocalX(mouseX), my = toLocalY(mouseY);

		for (Panel panel : panels) {
			if (panel.isListening() && panel.captureMouse(button)) return true;
		}

		if (button == 0 && mx >= profilesX() && mx <= profilesX() + 74 && my >= searchY() && my <= searchY() + SEARCH_H) {
			ZeroVisualClient.get().config().save();
			client.displayGuiScreen(new ProfilesScreen(this));
			return true;
		}

		searchFocused = mx >= searchX() && mx <= searchX() + SEARCH_W && my >= searchY() && my <= searchY() + SEARCH_H;
		if (searchFocused) {
			if (button == 1) search = "";
			return true;
		}

		if (!MenuLayout.classic()) return menu.click(mx,my,button);
		for (int i = panels.size() - 1; i >= 0; i--) {
			Panel panel = panels.get(i);
			if (!panel.isHovered(mx, my)) continue;

			panels.remove(i);
			panels.add(panel);
			if (button == 0 && panel.isHeaderHovered(mx, my)) {
				dragging = panel;
				dragOffsetX = (float) (mx - panel.state.x);
				dragOffsetY = (float) (my - panel.state.y);
				return true;
			}
			return panel.mouseClicked(mx, my, button, search);
		}
		return super.mouseClicked(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseReleased(double mouseX, double mouseY, int button) {
		dragging = null;
		double mx = toLocalX(mouseX), my = toLocalY(mouseY);
		for (Panel panel : panels) panel.mouseReleased(mx, my, button);
		return super.mouseReleased(mouseX, mouseY, button);
	}

	@Override
	public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
		if (dragging != null) {
			dragging.state.x = (float) (toLocalX(mouseX) - dragOffsetX);
			dragging.state.y = Math.max(0, Math.min(searchY() - 20 - Panel.HEADER - 24, (float) (toLocalY(mouseY) - dragOffsetY)));
			return true;
		}
		return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
	}

	@Override
	public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
		double mx = toLocalX(mouseX), my = toLocalY(mouseY);
		if (!MenuLayout.classic()) return menu.scroll(mx,my,verticalAmount);
		for (int i = panels.size() - 1; i >= 0; i--) {
			if (panels.get(i).isHovered(mx, my)) {
				panels.get(i).scroll(verticalAmount);
				break;
			}
		}
		return true;
	}

	@Override
	public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
		for (Panel panel : panels) {
			if (panel.isListening()) {
				panel.keyPressed(keyCode);
				return true;
			}
		}

		if (keyCode == Keyboard.KEY_F && (modifiers & ZvScreen.MOD_CONTROL) != 0) {
			searchFocused = true;
			return true;
		}

		if (searchFocused) {
			if (keyCode == Keyboard.KEY_BACK && !search.isEmpty()) {
				search = (modifiers & ZvScreen.MOD_CONTROL) != 0 ? "" : search.substring(0, search.length() - 1);
				return true;
			}
			if (keyCode == Keyboard.KEY_ESCAPE || keyCode == Keyboard.KEY_RETURN) {
				searchFocused = false;
				return true;
			}
			return true;
		}

		if (keyCode == ZeroVisualClient.get().modules().get(ClickGui.class).getKey()) {
			close();
			return true;
		}
		return super.keyPressed(keyCode, scanCode, modifiers);
	}

	@Override
	public boolean charTyped(char chr, int modifiers) {
		if (Character.isISOControl(chr)) return false;
		if (!searchFocused) {
			if (!Character.isLetterOrDigit(chr)) return false;
			searchFocused = true;
		}
		if (search.length() < 24) search += chr;
		return true;
	}

	@Override
	public boolean shouldPause() {
		return false;
	}

	@Override
	protected void removed() {
		Render2D.captureGlass(false,0,0);
		Blur.stop();
	}

	@Override
	public void close() {
		ZeroVisualClient.get().config().save();
		client.displayGuiScreen(parent);
	}

	public static void resetLayout() {
		MenuLayout.load(null);
		LAYOUT.clear();
	}

	public static JsonObject saveLayout() {
		JsonObject json = new JsonObject();
		LAYOUT.forEach((category, state) -> {
			JsonObject s = new JsonObject();
			s.addProperty("x", state.x);
			s.addProperty("y", state.y);
			s.addProperty("open", state.open);
			json.add(category.name(), s);
		});
		MenuLayout.save(json);
		return json;
	}

	public static void loadLayout(JsonObject json) {
		MenuLayout.load(json);
		for (Category category : Category.values()) {
			if (!json.has(category.name())) continue;
			JsonObject s = json.getAsJsonObject(category.name());
			Panel.PanelState state = new Panel.PanelState(s.get("x").getAsFloat(), s.get("y").getAsFloat());
			state.open = !s.has("open") || s.get("open").getAsBoolean();
			LAYOUT.put(category, state);
		}
	}
}
