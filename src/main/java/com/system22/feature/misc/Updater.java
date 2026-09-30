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

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public final class Updater {

    private static final String UPDATE_URL = "https://system22-auth.22yrs.workers.dev/update";
    private static final Path DIR = FabricLoader.getInstance().getConfigDir().resolve("System22").resolve("update");

    public enum State { NONE, READY, DOWNLOADING, DONE }

    private static volatile State state = State.NONE;
    private static volatile String version, sha256, error;
    private static volatile long size;
    private static volatile float progress;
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
                if (!System22.MC_VERSION.equals(o.has("mc") ? o.get("mc").getAsString() : null)) return;
                String v = o.get("version").getAsString();
                if (!newer(v, System22.MOD_VERSION)) return;
                version = v;
                size = o.get("size").getAsLong();
                sha256 = o.get("sha256").getAsString().toLowerCase(Locale.ROOT);
                state = State.READY;
                Background.SCHEDULER.schedule(Updater::announce, 3, TimeUnit.SECONDS);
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
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> ErrorReport.run("E420", "Update Message", () -> {
            if (mc.player == null || state != State.READY || dismissed) return;
            String d = ErrorReport.divider();
            Component hover = Component.literal("Click to open /22 and download it").withColor(ErrorReport.GRAY);
            mc.player.sendSystemMessage(Component.empty()
                    .append(Component.literal(d).withStyle(s -> s.withStrikethrough(true).withColor(ErrorReport.DIM)))
                    .append(Component.literal("\n  System22 " + version + " Is Available\n").withColor(ErrorReport.WHITE))
                    .append(Component.literal(String.format(Locale.ROOT, "  Size %.1f MB", size / 1048576f)).withColor(ErrorReport.GRAY))
                    .append(Component.literal(" | ").withColor(ErrorReport.DIM))
                    .append(Component.literal("Installs When You Restart\n").withColor(ErrorReport.GRAY))
                    .append(Component.literal("  [ Open Update Page ]\n").withColor(ErrorReport.BLUE))
                    .append(Component.literal(d).withStyle(s -> s.withStrikethrough(true).withColor(ErrorReport.DIM)))
                    .withStyle(s -> s.withHoverEvent(new HoverEvent.ShowText(hover))
                            .withClickEvent(new ClickEvent.RunCommand("/22 update"))));
        }));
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
        try (InputStream in = resp.body(); OutputStream os = Files.newOutputStream(out)) {
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) {
                os.write(buf, 0, n);
                sha.update(buf, 0, n);
                read += n;
                progress = Math.min(1f, read / (float) Math.max(1, size));
            }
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
        return "'" + p.toAbsolutePath().toString().replace("'", "''") + "'";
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
