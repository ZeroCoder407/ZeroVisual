package com.zerovisual.module.impl.hud;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import com.zerovisual.render.DrawContext;
import com.zerovisual.util.Skins;
import net.minecraft.client.gui.ChatLine;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.ResourceLocation;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public class ChatHeads extends Module {

	public static final int OFFSET = 10;

	private static final int MAX_NAME_POSITION = 40;

	private final Map<ChatLine, Head> heads = Collections.synchronizedMap(new WeakHashMap<>());
	private ResourceLocation pending;

	public ChatHeads() {
		super("ChatHeads", "Player heads next to their chat messages", Category.HUD);
		setEnabled(true);
	}

	public void beginMessage(ITextComponent content) {
		pending = isEnabled() ? findSender(content.getUnformattedText()) : null;
	}

	public int wrapWidth(int width) {
		return pending != null ? width - OFFSET : width;
	}

	public void endMessage(List<ChatLine> visible, int count) {
		if (pending == null) return;
		count = Math.min(count, visible.size());
		for (int i = 0; i < count; i++) {

			heads.put(visible.get(i), new Head(pending, i == count - 1));
		}
		pending = null;
	}

	public int drawHead(DrawContext ctx, ChatLine line, int y, int color) {
		if (!isEnabled() || line == null) return 0;
		Head head = heads.get(line);
		if (head == null) return 0;
		if (head.first) {
			int alpha = (color >>> 24) & 0xFF;
			GlStateManager.color(1, 1, 1, Math.max(alpha, 4) / 255f);
			Skins.drawHead(head.skin, 0, y, 8);
			GlStateManager.color(1, 1, 1, 1);
		}
		return OFFSET;
	}

	private ResourceLocation findSender(String message) {
		NetHandlerPlayClient network = mc.getConnection();
		if (network == null) return null;
		NetworkPlayerInfo best = null;
		int bestIndex = Integer.MAX_VALUE;
		for (NetworkPlayerInfo entry : network.getPlayerInfoMap()) {
			String name = entry.getGameProfile().getName();
			int index = indexOfWord(message, name);
			if (index >= 0 && index < bestIndex && index <= MAX_NAME_POSITION) {
				best = entry;
				bestIndex = index;
			}
		}
		return best != null ? best.getLocationSkin() : null;
	}

	private static int indexOfWord(String text, String name) {
		int from = 0;
		while (true) {
			int i = text.indexOf(name, from);
			if (i < 0) return -1;
			int end = i + name.length();
			boolean startOk = i == 0 || !isNameChar(text.charAt(i - 1));
			boolean endOk = end == text.length() || !isNameChar(text.charAt(end));
			if (startOk && endOk) return i;
			from = i + 1;
		}
	}

	private static boolean isNameChar(char c) {
		return c == '_' || Character.isLetterOrDigit(c);
	}

	private static final class Head {
		final ResourceLocation skin;
		final boolean first;

		Head(ResourceLocation skin, boolean first) {
			this.skin = skin;
			this.first = first;
		}
	}
}
