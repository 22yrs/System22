package com.system22.feature.misc;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.System22;
import com.system22.auth.CoreLoader;
import com.system22.auth.Whitelist;
import com.system22.util.Background;
import com.system22.util.ErrorReport;
import com.system22.util.Http;
import com.system22.util.Warn;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

public final class Updater {

    private static final String UPDATE_URL = "https://system22-auth.22yrs.workers.dev/update";
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("System22").resolve("update");

    public enum State { NONE, READY, DOWNLOADING, DONE }

    private static volatile State state = State.NONE;
    private static volatile String version, sha256, error;
    private static volatile long size, lastByteAt;
    private static volatile float progress;
    private static final long STALL_MS = 30_000L;
    private static volatile boolean dismissed, checked;

    private Updater() {}

    public static State state() { return state; }
    public static String version() { return version; }
    public static long size() { return size; }
    public static float progress() { return progress; }
    public static String error() { return error; }
    public static boolean showNotice() { return state != State.NONE && !dismissed; }
    public static void dismiss() { dismissed = true; }

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((h, s, c) -> ErrorReport.run("E843", "Update Check", Updater::check));
    }

    public static void recheck() {
        if (state != State.NONE) return;
        checked = false;
        check();
    }

    private static void check() {
        if (checked || !CoreLoader.isLoaded() || modJar() == null) return;
        checked = true;
        Http.sendWithToken(token -> HttpRequest.newBuilder(URI.create(UPDATE_URL))
                .timeout(Duration.ofSeconds(8))
                .header("X-Auth-Token", token)
                .header("User-Agent", Http.USER_AGENT)
                .GET()
                .build())
            .thenAccept(resp -> {
                if (resp == null || resp.statusCode() != 200) { checked = false; return; }
                JsonObject o = JsonParser.parseString(resp.body()).getAsJsonObject();
                if (!o.has("version") || !o.has("sha256") || !o.has("size")) return;
                String v = o.get("version").getAsString();
                if (!v.matches("\\d+(\\.\\d+){0,3}") || !newer(v, System22.MOD_VERSION)) return;
                String mc = o.has("mc") ? o.get("mc").getAsString() : null;
                if (!System22.MC_VERSION.equals(mc)) {
                    if (mc != null) card("E439", "Minecraft Update Message", () -> true,
                            "System22 " + v + " Is Available",
                            "Requires Minecraft " + mc,
                            null, "Update this instance to Minecraft " + mc + " in your launcher, then add the new System22 jar", null);
                    return;
                }
                version = v;
                size = o.get("size").getAsLong();
                sha256 = o.get("sha256").getAsString().toLowerCase(Locale.ROOT);
                state = State.READY;
                announce();
            })
            .exceptionally(e -> {
                checked = false;
                Throwable c = e.getCause() != null ? e.getCause() : e;
                if (c instanceof IOException) Warn.once("Updater.check", c);
                else ErrorReport.send("E411", "Update Check", c);
                return null;
            });
    }

    private static void announce() {
        card("E420", "Update Message", () -> state == State.READY && !dismissed,
                "System22 " + version + " Is Available",
                String.format(Locale.ROOT, "Size %.1f MB | Installs When You Restart", size / 1048576f),
                "Open Update Page", "Click to open /22 and download it", "/22 update");
    }

    public static void announceChangelog() {
        List<String> notes = changelog().get(System22.MOD_VERSION);
        if (notes == null || notes.isEmpty()) {
            ErrorReport.check("E436", "Changelog", "changelog.txt has no " + System22.MOD_VERSION
                    + " section, so the Updated to System22 card was skipped (sections: " + changelog().keySet() + ")");
            return;
        }
        card("E434", "Changelog Message", () -> true,
                "Updated to System22 " + System22.MOD_VERSION,
                notes.size() == 1 ? "1 Change" : notes.size() + " Changes",
                "View Changelog", "Click to see every change in /22", "/22 changelog");
    }

    private static void card(String code, String feature, BooleanSupplier still, String title, String sub, String button, String hover, String cmd) {
        Minecraft mc = Minecraft.getInstance();
        Background.SCHEDULER.schedule(() -> mc.execute(() -> ErrorReport.run(code, feature, () -> {
            if (mc.player == null || !still.getAsBoolean()) return;
            String d = ErrorReport.divider();
            MutableComponent subLine = Component.literal("  ");
            String[] parts = sub.split(" \\| ");
            for (int i = 0; i < parts.length; i++) {
                if (i > 0) subLine.append(Component.literal(" | ").withColor(ErrorReport.DIM));
                subLine.append(Component.literal(parts[i]).withColor(ErrorReport.GRAY));
            }
            mc.player.sendSystemMessage(Component.empty()
                    .append(Component.literal(d).withStyle(s -> s.withStrikethrough(true).withColor(ErrorReport.DIM)))
                    .append(Component.literal("\n  " + title + "\n").withColor(ErrorReport.WHITE))
                    .append(subLine)
                    .append(Component.literal(button == null ? "\n" : "\n  [ " + button + " ]\n").withColor(ErrorReport.BLUE))
                    .append(Component.literal(d).withStyle(s -> s.withStrikethrough(true).withColor(ErrorReport.DIM)))
                    .withStyle(s -> {
                        s = s.withHoverEvent(new HoverEvent.ShowText(Component.literal(hover).withColor(ErrorReport.GRAY)));
                        return cmd == null ? s : s.withClickEvent(new ClickEvent.RunCommand(cmd));
                    }));
        })), 3, TimeUnit.SECONDS);
    }

    private static Map<String, List<String>> changelog;

    public static Map<String, List<String>> changelog() {
        if (changelog != null) return changelog;
        Map<String, List<String>> out = new LinkedHashMap<>();
        try (InputStream in = Updater.class.getResourceAsStream("/assets/system22/changelog.txt")) {
            List<String> cur = null;
            for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\\R")) {
                l = l.strip();
                if (l.isEmpty()) continue;
                if (l.matches("\\d+(\\.\\d+)+")) out.put(l, cur = new ArrayList<>());
                else if (cur != null) cur.add(l);
            }
        } catch (Exception e) {
            ErrorReport.send("E435", "Changelog", e);
        }
        return changelog = out;
    }

    static boolean newer(String a, String b) {
        String[] x = a.split("\\D+"), y = b.split("\\D+");
        for (int i = 0; i < Math.max(x.length, y.length); i++) {
            int p = i < x.length && !x[i].isEmpty() ? Integer.parseInt(x[i]) : 0;
            int q = i < y.length && !y[i].isEmpty() ? Integer.parseInt(y[i]) : 0;
            if (p != q) return p > q;
        }
        return false;
    }

    public static void download() {
        if (state != State.READY) return;
        state = State.DOWNLOADING;
        progress = 0;
        error = null;
        Thread.ofPlatform().daemon().name("System22-Updater").start(() -> {
            try {
                install(fetch());
                state = State.DONE;
            } catch (UpdateError e) {
                error = e.getMessage();
                state = State.READY;
            } catch (Throwable t) {
                ErrorReport.send("E419", "Updater", t);
                error = "Download failed | Error 419";
                state = State.READY;
            }
        });
    }

    private static Path fetch() throws Exception {
        HttpResponse<InputStream> resp = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            if (Whitelist.getTokenB64() == null || attempt > 0) Whitelist.refreshNow();
            String token = Whitelist.getTokenB64();
            if (token == null) throw new UpdateError("E413", "Not authorized");
            HttpRequest req = HttpRequest.newBuilder(URI.create(UPDATE_URL + "/jar"))
                    .timeout(Duration.ofSeconds(60))
                    .header("X-Auth-Token", token)
                    .header("User-Agent", Http.USER_AGENT)
                    .GET()
                    .build();
            try {
                resp = Http.CLIENT.send(req, HttpResponse.BodyHandlers.ofInputStream());
            } catch (IOException e) {
                throw new UpdateError("E412", "No connection");
            }
            if (resp.statusCode() != 401) break;
            resp.body().close();
        }
        int code = resp.statusCode();
        if (code != 200) {
            resp.body().close();
            if (code == 429) throw new UpdateError("E415", "Too many requests | wait a minute");
            if (code == 403) throw new UpdateError("E413", "Not authorized");
            if (code == 401) throw new UpdateError("E414", "Session expired | restart Minecraft");
            throw new UpdateError("E416", "Server returned " + code);
        }

        Files.createDirectories(DIR);
        Path out = DIR.resolve("System22-" + version + "+" + System22.MC_VERSION + ".jar");
        MessageDigest sha = MessageDigest.getInstance("SHA-256");
        long read = 0;
        Thread reader = Thread.currentThread();
        lastByteAt = System.currentTimeMillis();
        var watchdog = Background.SCHEDULER.scheduleAtFixedRate(() -> {
            if (System.currentTimeMillis() - lastByteAt > STALL_MS) reader.interrupt();
        }, 5, 5, TimeUnit.SECONDS);
        try (InputStream in = resp.body(); OutputStream os = Files.newOutputStream(out)) {
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) {
                lastByteAt = System.currentTimeMillis();
                os.write(buf, 0, n);
                sha.update(buf, 0, n);
                read += n;
                progress = Math.min(1f, read / (float) Math.max(1, size));
            }
        } catch (IOException e) {
            if (!Thread.interrupted()) throw e;
            Files.deleteIfExists(out);
            throw new UpdateError("E437", "Download stalled | try again");
        } finally {
            watchdog.cancel(false);
        }
        if (read != size || !HexFormat.of().formatHex(sha.digest()).equals(sha256)) {
            Files.deleteIfExists(out);
            throw new UpdateError("E417", "Download was damaged | try again");
        }
        return out;
    }

    private static void install(Path fresh) throws IOException {
        Path old = modJar();
        if (old == null) throw new UpdateError("E418", "Can't find the System22 jar");
        Path dest = old.resolveSibling(fresh.getFileName());
        if (!System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win")) {
            Files.move(fresh, dest, StandardCopyOption.REPLACE_EXISTING);
            if (!old.equals(dest)) Files.deleteIfExists(old);
            return;
        }
        Path bak = old.resolveSibling(old.getFileName() + ".bak");
        String script = "Wait-Process -Id " + ProcessHandle.current().pid() + " -ErrorAction SilentlyContinue;"
                + "for($i=0;$i -lt 30;$i++){try{"
                + "if(Test-Path -LiteralPath " + ps(old) + "){Move-Item -LiteralPath " + ps(old) + " -Destination " + ps(bak) + " -Force -ErrorAction Stop};"
                + "Move-Item -LiteralPath " + ps(fresh) + " -Destination " + ps(dest) + " -Force -ErrorAction Stop;"
                + "Remove-Item -LiteralPath " + ps(bak) + " -Force -ErrorAction SilentlyContinue;break"
                + "}catch{Start-Sleep 1}};"
                + "if(-not(Test-Path -LiteralPath " + ps(dest) + ") -and (Test-Path -LiteralPath " + ps(bak) + ")){Move-Item -LiteralPath " + ps(bak) + " -Destination " + ps(old) + " -Force}";
        try {
            new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-WindowStyle", "Hidden", "-Command", script)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
        } catch (IOException e) {
            ErrorReport.send("E410", "Updater", e);
            throw new UpdateError("E410", "Couldn't start the installer");
        }
    }

    private static String ps(Path p) {
        return "'" + p.toAbsolutePath().toString().replaceAll("['‘’‚‛]", "$0$0") + "'";
    }

    private static Path modJar() {
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) return null;
        return FabricLoader.getInstance().getModContainer("system22")
                .filter(c -> c.getOrigin().getKind() == ModOrigin.Kind.PATH)
                .flatMap(c -> c.getOrigin().getPaths().stream().findFirst())
                .filter(p -> p.getFileName().toString().endsWith(".jar") && Files.isRegularFile(p))
                .orElse(null);
    }

    private static final class UpdateError extends IOException {
        UpdateError(String code, String msg) { super(msg + " | Error " + code.substring(1)); }
    }
}
