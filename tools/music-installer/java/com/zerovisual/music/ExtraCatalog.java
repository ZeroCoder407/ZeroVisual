package com.zerovisual.music;

import com.google.gson.*;
import java.io.*;
import java.net.*;
import java.util.*;

final class ExtraCatalog {
    private static final String POD = "https://open.audio";
    private static final String RADIO = "https://somafm.com";
    private static volatile List<MusicTrack> stations;
    private static volatile long expires;

    static List<MusicTrack> search(String source, String q) {
        try {
            String query = URLEncoder.encode(q, "UTF-8");
            List<MusicTrack> out = new ArrayList<>();
            if ("SomaFM".equals(source)) {
                for (MusicTrack t : radio())
                    if ((t.title + " " + t.artist).toLowerCase(Locale.ROOT).contains(q.toLowerCase(Locale.ROOT))) out.add(t);
            } else if ("Funkwhale".equals(source)) {
                JsonObject data = fetch(POD + "/api/v2/tracks?playable=true&ordering=random&page_size=50&q=" + query).getAsJsonObject();
                for (JsonElement item : data.getAsJsonArray("results")) {
                    JsonObject t = item.getAsJsonObject();
                    if (!"music".equals(str(t,"content_category"))) continue;
                    String path = str(t,"listen_url");
                    if (!path.matches("/api/v2/listen/[a-f0-9-]+/") || t.getAsJsonArray("uploads").size()==0) continue;
                    StringBuilder artist = new StringBuilder();
                    for (JsonElement credit : t.getAsJsonArray("artist_credit"))
                        artist.append(str(credit.getAsJsonObject(),"credit")).append(str(credit.getAsJsonObject(),"joinphrase"));
                    int duration = seconds(t.getAsJsonArray("uploads").get(0).getAsJsonObject());
                    String id = str(t,"id");
                    out.add(new MusicTrack("funkwhale",id,source,str(t,"title"),artist.toString(),duration,
                        POD + path + "?to=mp3", POD + "/library/tracks/" + id));
                }
            } else {
                String path = q.isEmpty() ? "feed/?type=popular" : "search/?type=tracks&t=" + query;
                for (JsonElement item : fetch("https://api-v2.hearthis.at/" + path + "&page=1&count=30").getAsJsonArray()) {
                    JsonObject t = item.getAsJsonObject(), user = t.getAsJsonObject("user");
                    String stream = str(t,"stream_url").replace("https://hearthis.app/", "https://hearthis.at/");
                    if (user == null || !stream.matches("https://([a-z0-9-]+[.])*hearthis[.](app|at)/.+")) continue;
                    out.add(new MusicTrack("hearthis",str(user,"permalink")+":"+str(t,"permalink"),source,str(t,"title"),
                        str(user,"username"),seconds(t),stream,str(t,"permalink_url")));
                }
            }
            return out;
        } catch (Exception e) {
            throw new MusicCatalog.CatalogException("upstream");
        }
    }

    private static synchronized List<MusicTrack> radio() throws IOException {
        if (stations != null && System.currentTimeMillis() < expires) return stations;
        List<MusicTrack> list = new ArrayList<>();
        for (JsonElement item : fetch(RADIO + "/channels.json").getAsJsonObject().getAsJsonArray("channels")) {
            JsonObject t = item.getAsJsonObject();
            String id = str(t,"id");
            if (!id.matches("[a-z0-9-]+")) continue;
            for (JsonElement playlist : t.getAsJsonArray("playlists")) {
                JsonObject p = playlist.getAsJsonObject();
                if (!"mp3".equals(str(p,"format"))) continue;
                list.add(new MusicTrack("somafm",id,"SomaFM",str(t,"title"),str(t,"genre"),0,
                    "https://ice5.somafm.com/" + id + "-128-mp3", RADIO+"/"+id+"/"));
                break;
            }
        }
        stations = list;
        expires = System.currentTimeMillis()+3600000;
        return list;
    }

    private static String str(JsonObject obj, String key) {
        JsonElement value = obj.get(key);
        return value == null || value.isJsonNull() ? "" : value.getAsString();
    }
    private static int seconds(JsonObject obj) {
        try { return (int) Double.parseDouble(str(obj,"duration")); }
        catch (NumberFormatException e) { return 0; }
    }
    private static JsonElement fetch(String url) throws IOException {
        HttpURLConnection c = (HttpURLConnection)new URL(url).openConnection();
        c.setConnectTimeout(6000);
        c.setReadTimeout(12000);
        c.setRequestProperty("User-Agent","ZeroVisual/0.8.0");
        try (Reader reader = new InputStreamReader(c.getInputStream(), "UTF-8")) {
            return new JsonParser().parse(reader);
        } finally { c.disconnect(); }
    }
}
