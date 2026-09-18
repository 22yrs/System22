package com.system22.auth;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.util.Background;
import com.system22.util.Http;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

public final class Whitelist {

    private static final String AUTH_URL = "https://system22-auth.22yrs.workers.dev/check";

    private static final long REFRESH_LEAD_MS = 10 * 60 * 1000L;
    private static final long MIN_REFRESH_MS = 60 * 1000L;
    private static final long MAX_BACKOFF_MS = 10 * 60 * 1000L;

    private static final AtomicReference<Boolean> state = new AtomicReference<>(null);
    private static final AtomicReference<Boolean> devState = new AtomicReference<>(null);
    private static final AtomicReference<String> tokenJson = new AtomicReference<>(null);
    private static boolean checkStarted = false;
    private static volatile ScheduledFuture<?> refreshTask;

    private Whitelist() {}

    public static boolean isDenied() { return Boolean.FALSE.equals(state.get()); }

    public static boolean isDev() { return Boolean.TRUE.equals(devState.get()); }

    public static String getTokenB64() {
        String json = tokenJson.get();
        if (json == null || !Boolean.TRUE.equals(state.get())) return null;
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    public static synchronized void ensureChecked() {
        if (checkStarted) return;
        checkStarted = true;

        final String uuid = currentUuid();
        if (uuid == null) {
            state.set(false);
            return;
        }

        Thread t = new Thread(() -> {
            if (!doRemoteCheck(uuid)) scheduleRefresh(uuid, MIN_REFRESH_MS, MIN_REFRESH_MS * 2);
        }, "system22-auth-check");
        t.setDaemon(true);
        t.start();
    }

    public static boolean refreshNow() {
        String uuid = currentUuid();
        if (uuid == null) return false;
        doRemoteCheck(uuid);
        return Boolean.TRUE.equals(state.get());
    }

    private static String currentUuid() {
        UUID profileId;
        try {
            profileId = Minecraft.getInstance().getUser().getProfileId();
        } catch (Throwable t) {
            profileId = null;
        }
        return profileId == null ? null : profileId.toString().replace("-", "").toLowerCase(Locale.ROOT);
    }

    private static synchronized void scheduleRefresh(String uuid, long delayMs, long backoffMs) {
        if (refreshTask != null) refreshTask.cancel(false);
        refreshTask = Background.SCHEDULER.schedule(() -> {
            if (!doRemoteCheck(uuid)) {
                scheduleRefresh(uuid, backoffMs, Math.min(backoffMs * 2, MAX_BACKOFF_MS));
            }
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    private static boolean doRemoteCheck(String uuid) {
        try {
            User user = Minecraft.getInstance().getUser();
            JsonObject body = new JsonObject();
            body.addProperty("uuid", uuid);
            try {
                body.add("proof", SessionProof.prove(uuid, user.getAccessToken(), "check"));
            } catch (SessionProof.ProofException ignored) {
            }
            HttpRequest req = HttpRequest.newBuilder(URI.create(AUTH_URL))
                    .timeout(Duration.ofSeconds(8))
                    .header("content-type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resp = Http.CLIENT.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200) return false;
            Decision d = parse(resp.body());
            if (d == null) return false;
            if (!d.uuid().equalsIgnoreCase(uuid)) return false;
            if (!verify(d)) return false;
            state.set(d.allowed());
            devState.set(d.dev());
            tokenJson.set(resp.body());
            long delay = Math.max(MIN_REFRESH_MS, d.expiresAt() - System.currentTimeMillis() - REFRESH_LEAD_MS);
            scheduleRefresh(uuid, delay, MIN_REFRESH_MS);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static boolean verify(Decision d) {
        String payload = d.uuid() + "|" + d.allowed() + "|" + d.dev() + "|" + d.issuedAt() + "|" + d.expiresAt();
        return CoreLoader.verifySignature(payload, d.signature());
    }

    private static Decision parse(String json) {
        try {
            JsonObject o = JsonParser.parseString(json).getAsJsonObject();
            if (!o.has("uuid") || !o.has("allowed") || !o.has("dev")
                    || !o.has("issuedAt") || !o.has("expiresAt") || !o.has("signature")) {
                return null;
            }
            return new Decision(o.get("uuid").getAsString(),
                    o.get("allowed").getAsBoolean(),
                    o.get("dev").getAsBoolean(),
                    o.get("issuedAt").getAsLong(),
                    o.get("expiresAt").getAsLong(),
                    o.get("signature").getAsString());
        } catch (Throwable t) {
            return null;
        }
    }

    private record Decision(String uuid, boolean allowed, boolean dev,
                           long issuedAt, long expiresAt, String signature) {}
}
