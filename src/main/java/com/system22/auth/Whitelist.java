package com.system22.auth;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Base64;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Whitelist {

    private static final String AUTH_URL = "https://system22-auth.22yrs.workers.dev/check";

    // Raw 32-byte Ed25519 public key (base64). Pairs with the AUTH_PRIVATE_KEY secret on the Worker.
    private static final String PUBLIC_KEY_B64 = "+z5vrT+xI5WQYUMiivjPo5nb9MIIbd4p9YTQUEecBDI=";

    // SPKI prefix for Ed25519 (12 bytes), followed by the 32-byte raw key.
    private static final byte[] SPKI_PREFIX = new byte[] {
            0x30, 0x2A, 0x30, 0x05, 0x06, 0x03, 0x2B, 0x65, 0x70, 0x03, 0x21, 0x00
    };

    private static final Path CACHE_PATH =
            FabricLoader.getInstance().getConfigDir().resolve("system22").resolve("auth.dat");

    // null = not checked yet, TRUE = allowed, FALSE = denied
    private static final AtomicReference<Boolean> state = new AtomicReference<>(null);
    // Raw JSON of the most recent verified /check response — sent verbatim (base64-wrapped) as X-Auth-Token.
    private static final AtomicReference<String> tokenJson = new AtomicReference<>(null);
    private static volatile boolean checkStarted = false;

    private Whitelist() {}

    public static Boolean getStateOrNull() { return state.get(); }

    public static boolean isDenied() { return Boolean.FALSE.equals(state.get()); }

    /** Base64-encoded verified /check JSON, or null if not whitelisted / not yet checked. */
    public static String getTokenB64() {
        String json = tokenJson.get();
        if (json == null || !Boolean.TRUE.equals(state.get())) return null;
        return Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
    }

    /** Kick off the check (idempotent). Safe to call repeatedly. */
    public static synchronized void ensureChecked() {
        if (checkStarted) return;
        checkStarted = true;

        UUID profileId;
        try {
            profileId = Minecraft.getInstance().getUser().getProfileId();
        } catch (Throwable t) {
            profileId = null;
        }
        final String uuid = profileId == null ? null : profileId.toString().replace("-", "").toLowerCase();

        // Try cache first so we have an answer even if the network is down.
        Boolean cached = loadCachedDecision(uuid);
        if (cached != null) state.set(cached);

        if (uuid == null) {
            state.set(false);
            return;
        }

        // Always hit the server too (in background) to refresh.
        Thread t = new Thread(() -> doRemoteCheck(uuid), "system22-auth-check");
        t.setDaemon(true);
        t.start();
    }

    private static void doRemoteCheck(String uuid) {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
            String body = "{\"uuid\":\"" + uuid + "\"}";
            HttpRequest req = HttpRequest.newBuilder(URI.create(AUTH_URL))
                    .timeout(Duration.ofSeconds(8))
                    .header("content-type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resp = client.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (resp.statusCode() != 200) return;
            Decision d = parse(resp.body());
            if (d == null) return;
            if (!d.uuid.equalsIgnoreCase(uuid)) return;
            if (!verify(d)) return;
            state.set(d.allowed);
            tokenJson.set(resp.body());
            saveCache(resp.body());
        } catch (Throwable ignored) {
            // network failure — keep whatever cached state we had
        }
    }

    private static Boolean loadCachedDecision(String uuid) {
        try {
            if (!Files.exists(CACHE_PATH)) return null;
            String json = Files.readString(CACHE_PATH, StandardCharsets.UTF_8);
            Decision d = parse(json);
            if (d == null) return null;
            if (uuid != null && !d.uuid.equalsIgnoreCase(uuid)) return null;
            if (System.currentTimeMillis() > d.expiresAt) return null;
            if (!verify(d)) return null;
            tokenJson.set(json);
            return d.allowed;
        } catch (Throwable t) {
            return null;
        }
    }

    private static void saveCache(String json) {
        try {
            Files.createDirectories(CACHE_PATH.getParent());
            Files.writeString(CACHE_PATH, json, StandardCharsets.UTF_8);
        } catch (Throwable ignored) {}
    }

    private static boolean verify(Decision d) {
        try {
            byte[] raw = Base64.getDecoder().decode(PUBLIC_KEY_B64);
            byte[] spki = new byte[SPKI_PREFIX.length + raw.length];
            System.arraycopy(SPKI_PREFIX, 0, spki, 0, SPKI_PREFIX.length);
            System.arraycopy(raw, 0, spki, SPKI_PREFIX.length, raw.length);
            PublicKey pub = KeyFactory.getInstance("Ed25519").generatePublic(new X509EncodedKeySpec(spki));
            Signature sig = Signature.getInstance("Ed25519");
            sig.initVerify(pub);
            String payload = d.uuid + "|" + d.allowed + "|" + d.issuedAt + "|" + d.expiresAt;
            sig.update(payload.getBytes(StandardCharsets.UTF_8));
            return sig.verify(Base64.getDecoder().decode(d.signature));
        } catch (Throwable t) {
            return false;
        }
    }

    private static final Pattern P_UUID    = Pattern.compile("\"uuid\"\\s*:\\s*\"([^\"]+)\"");
    private static final Pattern P_ALLOWED = Pattern.compile("\"allowed\"\\s*:\\s*(true|false)");
    private static final Pattern P_ISSUED  = Pattern.compile("\"issuedAt\"\\s*:\\s*(\\d+)");
    private static final Pattern P_EXPIRES = Pattern.compile("\"expiresAt\"\\s*:\\s*(\\d+)");
    private static final Pattern P_SIG     = Pattern.compile("\"signature\"\\s*:\\s*\"([^\"]+)\"");

    private static Decision parse(String json) {
        try {
            Matcher u = P_UUID.matcher(json);    if (!u.find()) return null;
            Matcher a = P_ALLOWED.matcher(json); if (!a.find()) return null;
            Matcher i = P_ISSUED.matcher(json);  if (!i.find()) return null;
            Matcher e = P_EXPIRES.matcher(json); if (!e.find()) return null;
            Matcher s = P_SIG.matcher(json);     if (!s.find()) return null;
            Decision d = new Decision();
            d.uuid      = u.group(1);
            d.allowed   = Boolean.parseBoolean(a.group(1));
            d.issuedAt  = Long.parseLong(i.group(1));
            d.expiresAt = Long.parseLong(e.group(1));
            d.signature = s.group(1);
            return d;
        } catch (Throwable t) {
            return null;
        }
    }

    private static final class Decision {
        String uuid;
        boolean allowed;
        long issuedAt;
        long expiresAt;
        String signature;
    }
}
