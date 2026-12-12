package com.zerovisual.module.impl.hud;

import com.zerovisual.module.Category;
import com.zerovisual.module.Module;
import net.minecraft.client.gui.hud.ChatHudLine;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Shows the head of the player who wrote a chat message next to it. The sender is the online player
 * whose name appears first near the start of the message (works with ranks and prefixes). Applied in ChatHudMixin.
 */
public class ChatHeads extends Module {
	/** Space taken by the head in front of the text. */
	public static final int OFFSET = 10;
	/** The name must start within this many characters, so names mentioned later in a message are ignored. */
	private static final int MAX_NAME_POSITION = 40;

	private final Map<OrderedText, Identifier> heads = Collections.synchronizedMap(new WeakHashMap<>());
	@Nullable
	private Identifier pending;

	public ChatHeads() {
		super("ChatHeads", "Player heads next to their chat messages", Category.HUD);
		setEnabled(true);
	}

	/** Start of ChatHud#addMessage: find the sender of the message. */
	public void beginMessage(Text content) {
		pending = isEnabled() ? findSender(content.getString()) : null;
	}

	/** Width available for the text of the message being added. */
	public int wrapWidth(int width) {
		return pending != null ? width - OFFSET : width;
	}

	/** End of ChatHud#addMessage: the first {@code added} visible lines belong to the message, topmost gets the head. */
	public void endMessage(List<ChatHudLine<OrderedText>> visible, int added) {
		if (pending == null) return;
		added = Math.min(added, visible.size());
		if (added > 0) {
			// lines are inserted at the front, so the first line of the message has the highest index
			heads.put(visible.get(added - 1).getText(), pending);
		}
		pending = null;
	}

	/** Skin to draw in front of this chat line, or null. */
	@Nullable
	public Identifier head(OrderedText text) {
		return isEnabled() ? heads.get(text) : null;
	}

	@Nullable
	private Identifier findSender(String message) {
		ClientPlayNetworkHandler network = mc.getNetworkHandler();
		if (network == null) return null;
		PlayerListEntry best = null;
		int bestIndex = Integer.MAX_VALUE;
		for (PlayerListEntry entry : network.getPlayerList()) {
			String name = entry.getProfile().getName();
			int index = indexOfWord(message, name);
			if (index >= 0 && index < bestIndex && index <= MAX_NAME_POSITION) {
				best = entry;
				bestIndex = index;
			}
		}
		return best != null && best.hasSkinTexture() ? best.getSkinTexture() : null;
	}

	/** Position of {@code name} in {@code text} as a whole word (Steve must not match Steve123), or -1. */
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
}
