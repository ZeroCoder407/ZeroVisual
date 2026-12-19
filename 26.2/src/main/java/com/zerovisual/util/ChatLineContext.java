package com.zerovisual.util;

import net.minecraft.client.multiplayer.chat.GuiMessage;
import org.jetbrains.annotations.Nullable;

public final class ChatLineContext {
	private static GuiMessage.@Nullable Line current;

	private ChatLineContext() {
	}

	public static GuiMessage.@Nullable Line current() {
		return current;
	}

	public static void set(GuiMessage.@Nullable Line line) {
		current = line;
	}
}
