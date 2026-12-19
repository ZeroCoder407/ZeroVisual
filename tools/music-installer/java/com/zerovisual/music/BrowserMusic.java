package com.zerovisual.music;

import com.google.gson.*;
import com.sun.net.httpserver.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public final class BrowserMusic {
    private static HttpServer server;
    private static String token;
    private static long last;
    private static String pending = "";
    private static long sent;
    public static volatile List<MusicTrack> tracks;
    public static volatile String status = "";

    private BrowserMusic() {}

    public static synchronized boolean active() {
        return server != null;
    }

    public static synchronized void stop() {
        if (server != null) server.stop(0);
        server = null;
        tracks = null;
        pending = status = token = "";
    }

    public static synchronized String pair() {
        stop();
        try {
            HttpServer listener = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 2);
            token = UUID.randomUUID().toString();
            last = System.currentTimeMillis();
            listener.createContext("/music", BrowserMusic::handle);
            server = listener;
            Thread thread = new Thread(() -> {
                listener.start();
                while (true) {
                    try { Thread.sleep(3000); } catch (InterruptedException e) { return; }
                    synchronized (BrowserMusic.class) {
                        if (server != listener) return;
                        if (System.currentTimeMillis() - last > (tracks == null ? 120000 : 45000)) {
                            stop();
                            return;
                        }
                    }
                }
            }, "MusicMenu local connection");
            thread.setDaemon(true);
            thread.start();
            return "ZV-" + listener.getAddress().getPort() + "-" + token;
        } catch (IOException e) {
            stop();
            return "";
        }
    }

    public static synchronized void command(String action) {
        if (tracks == null) return;
        pending = action;
        sent = System.currentTimeMillis();
    }

    private static synchronized boolean valid(HttpExchange exchange) {
        String origin = exchange.getRequestHeaders().getFirst("Origin");
        return exchange.getHttpContext().getServer() == server &&
            "POST".equals(exchange.getRequestMethod()) &&
            (origin == null || origin.matches("chrome-extension://[a-p]{32}")) &&
            token.equals(exchange.getRequestHeaders().getFirst("X-ZV-Key"));
    }

    private static void handle(HttpExchange exchange) throws IOException {
        try {
            if (!valid(exchange)) { exchange.sendResponseHeaders(403,-1); return; }
            int size = Integer.parseInt(exchange.getRequestHeaders().getFirst("Content-Length"));
            if (size < 2 || size > 2000000) { exchange.sendResponseHeaders(413,-1); return; }
            byte[] bytes = new byte[size];
            new DataInputStream(exchange.getRequestBody()).readFully(bytes);
            JsonObject body = new JsonParser().parse(new String(bytes, StandardCharsets.UTF_8)).getAsJsonObject();
            String reply;
            synchronized (BrowserMusic.class) {
                if (!valid(exchange)) { exchange.sendResponseHeaders(403,-1); return; }
                boolean pairing = tracks == null;
                if (pairing && !body.has("list")) { exchange.sendResponseHeaders(400,-1); return; }
                if (body.has("list")) tracks = ExternalPlaylist.parse(body.get("list").getAsString());
                status = body.has("error") ? body.get("error").getAsString() : "";
                last = System.currentTimeMillis();
                reply = last - sent < 6000 && !pending.isEmpty() ? pending : "ok";
                if (pairing) {
                    token = UUID.randomUUID().toString();
                    reply = "key:" + token;
                }
                pending = "";
            }
            byte[] data = reply.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(200,data.length);
            exchange.getResponseBody().write(data);
        } catch (RuntimeException e) {
            exchange.sendResponseHeaders(400,-1);
        } finally { exchange.close(); }
    }
}
