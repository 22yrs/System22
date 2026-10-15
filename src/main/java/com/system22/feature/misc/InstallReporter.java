package com.system22.feature.misc;

import com.google.gson.JsonObject;
import com.system22.util.ErrorReport;
import com.system22.System22;
import com.system22.auth.Whitelist;
import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.util.Background;
import com.system22.util.Http;
import com.system22.util.NameFilter;
import com.system22.util.Warn;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

public final class InstallReporter {

    private static final String REPORT_URL = "https://system22-auth.22yrs.workers.dev/installs/report";
    private static final long FIRST_FLUSH_DELAY_MS = 5_000L;
    private static final long FLUSH_INTERVAL_MS = 10 * 60_000L;
    private static final long TOKEN_WAIT_MS = 30_000L;
    private static final int MAX_TOKEN_WAITS = 4;
    private static final int MAX_STARTUP_ATTEMPTS = 3;
    private static final int MAX_NAME_LEN = 160;

    private static final AtomicInteger pending = new AtomicInteger();
    private static volatile boolean flushScheduled = false;
    private static volatile boolean firstFlushDone = false;
    private static volatile boolean startupReported = false;
    private static volatile int startupAttempts = 0;
    private static volatile int tokenWaits = 0;
    private static volatile String ign = null;
    private static volatile String sentName = null;

    private InstallReporter() {}

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> ErrorReport.run("E839", "Install Reporter", InstallReporter::onJoin));
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ErrorReport.run("E840", "Install Reporter Flush", () -> {
            if (pending.get() > 0) flushNow();
        }));
        schedule(FIRST_FLUSH_DELAY_MS);
    }

    public static void nameChanged() {
        ErrorReport.run("E845", "Install Reporter Name Change", () -> {
            if (startupReported && !sharedName().equals(sentName)) flushNow();
        });
    }

    private static void onJoin() {
        if (Minecraft.getInstance().getCurrentServer() == null) return;
        pending.incrementAndGet();
        schedule(firstFlushDone ? FLUSH_INTERVAL_MS : FIRST_FLUSH_DELAY_MS);
    }

    private static synchronized void schedule(long delayMs) {
        if (flushScheduled) return;
        flushScheduled = true;
        Background.SCHEDULER.schedule(InstallReporter::flush, delayMs, TimeUnit.MILLISECONDS);
    }

    private static void flushNow() {
        Background.SCHEDULER.execute(InstallReporter::flush);
    }

    private static synchronized void flush() {
        flushScheduled = false;

        int count = pending.get();
        if (count <= 0 && startupReported && sharedName().equals(sentName)) return;

        if (Whitelist.getTokenB64() == null) {
            if (tokenWaits++ < MAX_TOKEN_WAITS) schedule(TOKEN_WAIT_MS);
            return;
        }
        tokenWaits = 0;

        pending.addAndGet(-count);
        send(count);
    }

    private static void send(int count) {
        String shared = sharedName();
        JsonObject o = new JsonObject();
        o.addProperty("ign", currentIgn());
        o.addProperty("version", version());
        o.addProperty("name", cosmeticName());
        o.addProperty("share", sharesName());
        o.addProperty("joins", count);

        Http.sendWithToken(token -> HttpRequest.newBuilder(URI.create(REPORT_URL))
                .timeout(Duration.ofSeconds(8))
                .header("content-type", "application/json")
                .header("X-Auth-Token", token)
                .header("User-Agent", Http.USER_AGENT)
                .POST(HttpRequest.BodyPublishers.ofString(o.toString(), StandardCharsets.UTF_8))
                .build())
            .thenAccept(resp -> {
                if (resp != null && resp.statusCode() == 200) {
                    firstFlushDone = true;
                    startupReported = true;
                    sentName = shared;
                    if (!shared.equals(sharedName())) flushNow();
                    return;
                }
                if (resp == null || resp.statusCode() != 403) requeue(count);
            })
            .exceptionally(e -> {
                requeue(count);
                return null;
            });
    }

    private static void requeue(int count) {
        pending.addAndGet(count);
        if (count == 0 && startupAttempts++ >= MAX_STARTUP_ATTEMPTS) return;
        schedule(FLUSH_INTERVAL_MS);
    }

    static String currentIgn() {
        try {
            String n = Minecraft.getInstance().getUser().getName();
            if (n != null && !n.isEmpty()) ign = n;
        } catch (Throwable t) {
            Warn.once("InstallReporter.ign", t);
        }
        return ign == null ? "" : ign;
    }

    private static String cosmeticName() {
        Settings s = DataStore.settings;
        if (!s.cosmeticName || s.cosmeticNameText == null) return "";
        String t = s.cosmeticNameText.trim();
        return t.length() > MAX_NAME_LEN ? t.substring(0, MAX_NAME_LEN) : t;
    }

    private static boolean sharesName() {
        Settings s = DataStore.settings;
        if (!s.cosmeticName || !s.cosmeticNameShare) return false;
        String t = cosmeticName();
        return !t.isEmpty() && NameFilter.isClean(t);
    }

    private static String sharedName() {
        return sharesName() ? cosmeticName() : "";
    }

    static String version() {
        return System22.MOD_VERSION + "-" + System22.MC_VERSION;
    }
}
