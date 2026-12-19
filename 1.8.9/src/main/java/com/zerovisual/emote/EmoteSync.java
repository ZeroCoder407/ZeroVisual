package com.zerovisual.emote;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.UUID;

public final class EmoteSync {

	public static final String RELAY_URL = System.getProperty("zerovisual.relay", "wss://zerovisual-relay.zerovisual.workers.dev:8443");
	private static final long RETRY_MS = 15_000;

	private static final int[] PORTS = {8443, 2053, 2083, 2087, 2096, 443};
	private static final boolean FALLBACK = RELAY_URL.contains("workers.dev");
	private static volatile int portIndex;

	private static volatile int failCount;

	private static volatile String room;
	private static volatile UUID self;
	private static volatile WsClient socket;
	private static volatile boolean connecting;
	private static volatile long nextTry;

	private static volatile int generation;

	private EmoteSync() {
	}

	public static void setRoom(String place, UUID player) {
		String wanted = place == null || RELAY_URL.isEmpty() ? null : hash(place);
		self = player;
		if (wanted == null ? room != null : !wanted.equals(room)) {
			room = wanted;
			com.zerovisual.music.MusicRoom.clear();
			WsClient old = socket;
			socket = null;
			OUTBOX.clear();
			if (old != null) old.close();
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

	public static int generation() {
		return generation;
	}

	public static void sendRaw(String text) {
		send(text);
	}

	private static final java.util.concurrent.BlockingQueue<String> OUTBOX =
		new java.util.concurrent.LinkedBlockingQueue<String>(256);
	private static final Object SENDER_LOCK = new Object();
	private static Thread sender;

	private static void send(String text) {
		if (socket == null) return;
		if (!OUTBOX.offer(text)) {
			OUTBOX.poll();
			OUTBOX.offer(text);
		}
		synchronized (SENDER_LOCK) {
			if (sender == null) {
				sender = new Thread(EmoteSync::pump, "ZeroVisual emote send");
				sender.setDaemon(true);
				sender.start();
			}
		}
	}

	private static void pump() {
		while (true) {
			String text;
			try {
				text = OUTBOX.take();
			} catch (InterruptedException e) {
				return;
			}
			WsClient s = socket;
			if (s == null) continue;
			try {
				s.sendText(text);
			} catch (IOException e) {
				lost(s);
			}
		}
	}

	private static void connect() {
		connecting = true;

		com.zerovisual.music.MusicRoom.clearOthers();
		Looks.clearOthers();
		final String target = room;
		final UUID player = self;
		Thread thread = new Thread(() -> {
			WsClient ws;
			try {
				ws = WsClient.open(URI.create(endpoint() + "/room/" + target + "?uuid=" + player));
			} catch (IOException | RuntimeException e) {
				connecting = false;
				if (FALLBACK) {
					failCount++;
					portIndex = (portIndex + 1) % PORTS.length;
					nextTry = System.currentTimeMillis() + (failCount < PORTS.length ? 1500 : RETRY_MS);
				} else {
					nextTry = System.currentTimeMillis() + RETRY_MS;
				}
				return;
			}
			connecting = false;
			if (!target.equals(room)) {
				ws.close();
				return;
			}
			socket = ws;
			failCount = 0;
			generation++;
			listen(ws);
		}, "ZeroVisual emote relay");
		thread.setDaemon(true);
		thread.start();
	}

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

	private static void listen(WsClient ws) {
		try {
			String text;
			while ((text = ws.read()) != null) {
				try {
					receive(text);
				} catch (RuntimeException ignored) {

				}
			}
		} catch (IOException ignored) {

		}
		lost(ws);
	}

	private static void lost(WsClient ws) {
		if (socket == ws) socket = null;
		ws.close();
		nextTry = System.currentTimeMillis() + RETRY_MS;
	}

	private static void receive(String text) {
		JsonObject message = new JsonParser().parse(text).getAsJsonObject();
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
			StringBuilder hex = new StringBuilder();
			for (int i = 0; i < 16; i++) hex.append(String.format("%02x", digest[i] & 0xFF));
			return hex.toString();
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
