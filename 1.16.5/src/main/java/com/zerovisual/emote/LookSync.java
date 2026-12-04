package com.zerovisual.emote;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.zerovisual.ZeroVisualClient;
import com.zerovisual.gui.Theme;
import com.zerovisual.module.impl.cosmetics.Halo;
import com.zerovisual.module.impl.cosmetics.Wings;
import com.zerovisual.util.Relay;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ServerInfo;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CompletionStage;

/**
 * The relay room of the current server: tells the others which cosmetics are on and reads theirs. The same room as
 * the newer versions, so 1.16.5 players share cosmetics with them.
 */
public final class LookSync {
	private static final long RETRY_MS = 15_000;
	private static final long SEND_GAP_MS = 400;
	private static final String RELAY = Relay.URL;

	private static volatile String room;
	private static volatile UUID self;
	private static volatile WebSocket socket;
	private static volatile boolean connecting;
	private static volatile long nextTry;
	private static volatile int generation;

	private static Looks.Look sent;
	private static int sentGeneration = -1;
	private static long lastSend;

	private LookSync() {
	}

	/** Every client tick: joins the room of the server and sends the own look when it changes. */
	public static void tick(MinecraftClient mc) {
		if (mc.player == null || mc.world == null) {
			setRoom(null, null);
			return;
		}
		setRoom(place(mc), mc.player.getUuid());
		sendOwnLook();
	}

	private static String place(MinecraftClient mc) {
		String dev = System.getProperty("zerovisual.devRoom");
		if (dev != null) return "dev:" + dev;
		ServerInfo server = mc.getCurrentServerEntry();
		return server != null ? "server:" + server.address.toLowerCase(Locale.ROOT) : null;
	}

	private static void setRoom(String place, UUID player) {
		String wanted = place == null || RELAY.isEmpty() ? null : hash(place);
		self = player;
		if (wanted == null ? room != null : !wanted.equals(room)) {
			room = wanted;
			WebSocket old = socket;
			socket = null;
			sent = null;
			sentGeneration = -1;
			Looks.clear();
			EmoteManager.clear();
			com.zerovisual.music.MusicRoom.clear();
			if (old != null) old.abort();
			nextTry = 0;
		}
		if (room != null && socket == null && !connecting && System.currentTimeMillis() >= nextTry) connect();
	}

	private static void sendOwnLook() {
		if (room == null || socket == null) return;
		ZeroVisualClient client = ZeroVisualClient.get();
		if (client == null) return;
		Halo halo = client.modules().get(Halo.class);
		Wings wings = client.modules().get(Wings.class);
		Looks.Look mine = new Looks.Look(halo.isEnabled(), halo.colorForSelf(), wings.isEnabled(), wings.styleIndex(), false, Theme.accent());
		long now = System.currentTimeMillis();
		if (Objects.equals(mine, sent) && generation == sentGeneration) return;
		if (now - lastSend < SEND_GAP_MS) return;
		JsonObject cos = new JsonObject();
		cos.addProperty("h", mine.halo());
		cos.addProperty("hc", mine.haloColor());
		cos.addProperty("w", mine.wings());
		cos.addProperty("ws", mine.wingStyle());
		cos.addProperty("c", false);
		cos.addProperty("a", mine.accent());
		JsonObject message = new JsonObject();
		message.addProperty("t", "look");
		message.add("cos", cos);
		socket.sendText(message.toString(), true).exceptionally(e -> null);
		sent = mine;
		sentGeneration = generation;
		lastSend = now;
	}

	private static void connect() {
		connecting = true;
		Looks.clearOthers();
		com.zerovisual.music.MusicRoom.clearOthers();
		String target = room;
		UUID player = self;
		URI uri = URI.create(RELAY + "/room/" + target + "?uuid=" + player);
		HttpClient.newHttpClient().newWebSocketBuilder().buildAsync(uri, new Listener()).whenComplete((ws, error) -> {
			connecting = false;
			if (error != null) {
				nextTry = System.currentTimeMillis() + RETRY_MS;
				return;
			}
			if (target.equals(room)) {
				socket = ws;
				generation++;
				sent = null;
			} else {
				ws.abort();
			}
		});
	}

	private static void receive(String text) {
		JsonObject message = new JsonParser().parse(text).getAsJsonObject();
		UUID player = UUID.fromString(message.get("uuid").getAsString());
		if (player.equals(self)) return;
		String type = message.get("t").getAsString();
		if ("look".equals(type)) {
			Looks.receive(player, message);
		} else if ("play".equals(type)) {
			Emote emote = Emotes.byId(message.get("id").getAsString());
			if (emote != null) EmoteManager.play(player, emote);
		} else if ("stop".equals(type)) {
			EmoteManager.stop(player);
		} else if ("music".equals(type)) {
			com.zerovisual.music.MusicRoom.receive(player, message);
		}
	}

	public static int generation() {
		return generation;
	}

	public static void sendRaw(String text) {
		WebSocket s = socket;
		if (s != null) s.sendText(text, true).exceptionally(e -> null);
	}

	public static void sendPlay(String id) {
		WebSocket s = socket;
		if (s != null) s.sendText("{\"t\":\"play\",\"id\":\"" + id + "\"}", true).exceptionally(e -> null);
	}

	public static void sendStop() {
		WebSocket s = socket;
		if (s != null) s.sendText("{\"t\":\"stop\"}", true).exceptionally(e -> null);
	}

	private static String hash(String place) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(place.getBytes(StandardCharsets.UTF_8));
			StringBuilder hex = new StringBuilder();
			for (int i = 0; i < 16; i++) hex.append(String.format("%02x", digest[i] & 0xFF));
			return hex.toString();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	private static final class Listener implements WebSocket.Listener {
		private final StringBuilder buffer = new StringBuilder();

		@Override
		public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
			buffer.append(data);
			if (last) {
				try {
					receive(buffer.toString());
				} catch (RuntimeException ignored) {
					// a malformed message changes nothing
				}
				buffer.setLength(0);
			}
			ws.request(1);
			return null;
		}

		@Override
		public CompletionStage<?> onClose(WebSocket ws, int status, String reason) {
			nextTry = System.currentTimeMillis() + RETRY_MS;
			return null;
		}

		@Override
		public void onError(WebSocket ws, Throwable error) {
			nextTry = System.currentTimeMillis() + RETRY_MS;
		}
	}
}
