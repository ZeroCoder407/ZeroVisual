package com.zerovisual.music;

import java.io.IOException;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.io.InputStream;
import java.nio.file.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class PlaylistInstaller {
    private static final AtomicBoolean busy = new AtomicBoolean();
    public static volatile boolean failed;

    private PlaylistInstaller() {}

    public static void open() {
        if (!busy.compareAndSet(false, true)) return;
        Thread worker = new Thread(() -> {
            try {
                failed = false;
                Path page = extract(Paths.get(System.getProperty("user.home"), ".zerovisual"));
                String os = System.getProperty("os.name");
                if (os.startsWith("Windows") && openWindowsBrowser(page)) return;
                String launcher = os.startsWith("Windows") ? "explorer.exe"
                        : os.startsWith("Mac") ? "open" : "xdg-open";
                new ProcessBuilder(launcher, page.toString()).start();
            } catch (Exception e) {
                failed = true;
                e.printStackTrace();
            } finally {
                busy.set(false);
            }
        }, "ZeroVisual playlist installer");
        worker.setDaemon(true);
        worker.start();
    }

    static Path windowsBrowser() throws IOException {
        String id = registry("HKCU\\Software\\Microsoft\\Windows\\Shell\\Associations\\UrlAssociations\\https\\UserChoice", "/v", "ProgId");
        if (!id.matches("[A-Za-z0-9._-]+")) return null;
        String command = registry("HKCR\\" + id + "\\shell\\open\\command", "/ve");
        Matcher match = Pattern.compile("(?i)^\"?([a-z]:\\\\[^\"]+?\\.exe)\"?(?:\\s|$)").matcher(command);
        if (!match.find()) return null;
        Path exe = Paths.get(match.group(1));
        return Files.isRegularFile(exe) ? exe : null;
    }

    private static String registry(String key, String... flags) throws IOException {
        ProcessBuilder pb = new ProcessBuilder(Paths.get(System.getenv("SystemRoot"), "System32", "reg.exe").toString(), "query", key);
        java.util.Collections.addAll(pb.command(), flags);
        Process proc = pb.redirectErrorStream(true).start();
        String result = "";
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(proc.getInputStream()))) {
            String line;
            while ((line = reader.readLine()) != null) {
                int offset = line.indexOf("REG_SZ");
                if (offset >= 0) result = line.substring(offset + 6).trim();
            }
        }
        return result;
    }

    private static boolean openWindowsBrowser(Path page) {
        try {
            Path exe = windowsBrowser();
            if (exe == null) return false;
            String scheme;
            switch (exe.getFileName().toString().toLowerCase(Locale.ROOT)) {
                case "brave.exe": scheme = "brave"; break;
                case "msedge.exe": scheme = "edge"; break;
                case "chrome.exe": case "vivaldi.exe": case "browser.exe":
                case "opera.exe": case "chromium.exe": scheme = "chrome"; break;
                default: return false;
            }

            new ProcessBuilder(exe.toString(), scheme + "://extensions/", page.toUri().toASCIIString()).start();
            return true;
        } catch (IOException | SecurityException e) {
            return false;
        }
    }

    static Path extract(Path home) throws IOException {
        Path folder = Files.createDirectories(home.resolve("playlist-bridge"));
        for (String file : new String[]{"popup.html", "popup.js", "worker.js", "manifest.json", "install.html"}) {
            Path target = (file.equals("install.html") ? home : folder).resolve(file);
            try (InputStream in = PlaylistInstaller.class.getResourceAsStream("/assets/zerovisual/playlist-bridge/" + file)) {
                if (in == null) throw new IOException("Missing resource: " + file);
                Path tmp = Files.createTempFile(home, "playlist", ".tmp");
                try {
                    Files.copy(in, tmp, StandardCopyOption.REPLACE_EXISTING);
                    Files.move(tmp, target, StandardCopyOption.REPLACE_EXISTING);
                } finally {
                    Files.deleteIfExists(tmp);
                }
            }
        }
        return home.resolve("install.html");
    }
}
