package com.zerovisual.emote;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.time.Duration;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.TimeUnit;

/**
 * Lets players with ZeroVisual see each other's emotes: vanilla servers do not pass mod data between players, so a
 * small relay (see relay/ in the repository) does. Only the player UUID, the emote id and a hash of the server
 * address are sent, nothing else, and {@link #setRoom} with null ends it. No Minecraft classes here.
 */
public final class EmoteSync {
	/** The relay (see relay/); -Dzerovisual.relay points a test build at a local one, empty keeps emotes local. */
	public static final String RELAY_URL = System.getProperty("zerovisual.relay", "wss://zerovisual-relay.zerovisual.workers.dev:8443");
	private static final long RETRY_MS = 15_000;
	/** Cloudflare answers on these TLS ports too; some networks drop 443 only. */
	private static final int[] PORTS = {8443, 2053, 2083, 2087, 2096, 443};
	private static final boolean FALLBACK = RELAY_URL.contains("workers.dev");
	private static volatile int portIndex;
	/** Failures in a row: after a full round of ports wait longer before trying again. */
	private static volatile int failCount;

	private static volatile String room;
	private static volatile UUID self;
	private static volatile WebSocket socket;
	private static volatile boolean connecting;
	private static volatile long nextTry;
	/** Goes up on every new connection: the room forgot what this player shared before. */
	private static volatile int generation;
	/** One HTTP client per game: creating a new one for every reconnect leaks selector threads. */
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private static final Object SEND_LOCK = new Object();
	/** Sends are chained: the JDK WebSocket refuses a second message while one is still pending. */
	private static CompletableFuture<WebSocket> sendQueue = CompletableFuture.completedFuture(null);

	private EmoteSync() {
	}

	/** Called every tick with where the player is; {@code place} null means nowhere to share emotes. */
	public static void setRoom(String place, UUID player) {
		String wanted = place == null || RELAY_URL.isEmpty() ? null : hash(place);
		self = player;
		if (wanted == null ? room != null : !wanted.equals(room)) {
			room = wanted;
			com.zerovisual.music.MusicRoom.clear();
			WebSocket old = socket;
			socket = null;
			if (old != null) old.abort();
			nextTry = 0;
		}
		if (room != null && socket == null && !connecting && System.currentTimeMillis() >= nextTry) connect();
	}

	public static void sendPlay(String id) {
		send("{\"t\":\"play\",\"id\":\"" + id + "\"}");
	}

	public static void sendStop() {
		send("{\"t\":\"stop\"}");
	}

	/** Goes up with every new connection to the room. */
	public static int generation() {
		return generation;
	}

	/** A message of another feature through the same room (see MusicRoom). */
	public static void sendRaw(String text) {
		send(text);
	}

	private static void send(String text) {
		WebSocket s = socket;
		if (s == null) return;
		synchronized (SEND_LOCK) {
			sendQueue = sendQueue
				.thenCompose(done -> s.sendText(text, true).exceptionally(e -> null))
				.completeOnTimeout(null, 10, TimeUnit.SECONDS);
		}
	}

	private static void connect() {
		connecting = true;
		// the room sends everybody's current track again as soon as it accepts the connection
		com.zerovisual.music.MusicRoom.clearOthers();
		Looks.clearOthers();
		String target = room;
		UUID player = self;
		URI uri = URI.create(endpoint() + "/room/" + target + "?uuid=" + player);
		HTTP.newWebSocketBuilder().buildAsync(uri, new Listener(target)).whenComplete((ws, error) -> {
			connecting = false;
			if (error != null) {
				if (FALLBACK) {
					failCount++;
					portIndex = (portIndex + 1) % PORTS.length;
					nextTry = System.currentTimeMillis() + (failCount < PORTS.length ? 1500 : RETRY_MS);
				} else {
					nextTry = System.currentTimeMillis() + RETRY_MS;
				}
				return;
			}
			if (target.equals(room)) {
				failCount = 0;
				socket = ws;
				synchronized (SEND_LOCK) {
					sendQueue = CompletableFuture.completedFuture(null);
				}
				generation++;
			} else {
				ws.abort();
			}
		});
	}

	/** The relay on the current fallback port (Cloudflare workers.dev drops 443 on some networks). */
	private static String endpoint() {
		if (!FALLBACK) return RELAY_URL;
		try {
			URI base = URI.create(RELAY_URL);
			int port = PORTS[Math.floorMod(portIndex, PORTS.length)];
			return base.getScheme() + "://" + base.getHost() + ":" + port;
		} catch (RuntimeException e) {
			return RELAY_URL;
		}
	}

	private static void lost(WebSocket ws) {
		if (socket == ws) socket = null;
		nextTry = System.currentTimeMillis() + RETRY_MS;
	}

	private static void receive(String text) {
		JsonObject message = JsonParser.parseString(text).getAsJsonObject();
		UUID player = UUID.fromString(message.get("uuid").getAsString());
		if (player.equals(self)) return;
		String type = message.get("t").getAsString();
		if ("play".equals(type)) {
			Emote emote = Emotes.byId(message.get("id").getAsString());
			if (emote != null) EmoteManager.play(player, emote);
		} else if ("stop".equals(type)) {
			EmoteManager.stop(player);
		} else if ("music".equals(type)) {
			com.zerovisual.music.MusicRoom.receive(player, message);
		} else if ("look".equals(type)) {
			Looks.receive(player, message);
		}
	}

	private static String hash(String place) {
		try {
			byte[] digest = MessageDigest.getInstance("SHA-256").digest(place.getBytes(StandardCharsets.UTF_8));
			return HexFormat.of().formatHex(digest, 0, 16);
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	private static final class Listener implements WebSocket.Listener {
		private final StringBuilder buffer = new StringBuilder();

		private Listener(String target) {
		}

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
			lost(ws);
			return null;
		}

		@Override
		public void onError(WebSocket ws, Throwable error) {
			lost(ws);
		}
	}
}
