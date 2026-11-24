package com.system22.auth;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.util.Http;
import com.system22.util.Warn;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import net.fabricmc.loader.impl.launch.FabricLauncherBase;

import javax.crypto.Cipher;
import javax.crypto.KeyAgreement;
import javax.crypto.Mac;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.net.URI;
import java.net.URL;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.KeyFactory;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.Locale;
import java.util.Optional;

public final class CoreLoader implements PreLaunchEntrypoint {

    private static final String KEY_URL = "https://system22-auth.22yrs.workers.dev/key";
    private static final long[] KEY_RETRY_MS = {1_000L, 3_000L};

    private static final String PUBLIC_KEY_B64 = "+z5vrT+xI5WQYUMiivjPo5nb9MIIbd4p9YTQUEecBDI=";

    private static final byte[] ED25519_SPKI_PREFIX = new byte[] {
            0x30, 0x2A, 0x30, 0x05, 0x06, 0x03, 0x2B, 0x65, 0x70, 0x03, 0x21, 0x00
    };

    private static final byte[] X25519_SPKI_PREFIX = new byte[] {
            0x30, 0x2A, 0x30, 0x05, 0x06, 0x03, 0x2B, 0x65, 0x6E, 0x03, 0x21, 0x00
    };

    private static final byte[] MAGIC = { 'S', '2', '2', 'C' };
    private static final String CORE_RESOURCE = "system22/core.bin";
    private static final String HKDF_INFO = "system22-core-key-v1";
    private static final String BOOTSTRAP_CLASS = "com.system22.feature.CoreBootstrap";

    private static final String DEV_FLAG_RESOURCE = "system22/dev.flag";

    private static boolean loaded = false;
    private static String failure = null;

    public static boolean isLoaded() { return loaded; }

    public static String failureReason() { return failure; }

    @Override
    public void onPreLaunch() {
        try {
            if (unencryptedBuild()) {
                loaded = true;
                return;
            }

            byte[] blob = readCoreBlob();
            if (blob == null) {
                failure = "Mod files are incomplete (core.bin missing).";
                return;
            }
            Blob core = parseBlob(blob);
            if (core == null) {
                failure = "Mod files are corrupt.";
                return;
            }

            String uuid = launchUuid();
            String accessToken = launchArg("--accessToken");
            if (uuid == null || accessToken == null) {
                failure = "Could not determine your Minecraft account.";
                return;
            }

            KeyPair kp = KeyPairGenerator.getInstance("X25519").generateKeyPair();
            byte[] clientPub = rawFromSpki(kp.getPublic().getEncoded());

            JsonObject proof;
            try {
                proof = SessionProof.prove(uuid, accessToken, Base64.getEncoder().encodeToString(clientPub));
            } catch (SessionProof.ProofException e) {
                failure = e.getMessage();
                return;
            }

            Response r = requestKey(uuid, proof, core.keyId(), clientPub);
            if (r == null) return;

            byte[] coreKey = unwrapCoreKey(kp, clientPub, r);
            if (coreKey == null) {
                failure = "Could not unwrap the access key.";
                return;
            }

            byte[] innerJar = aesGcmDecrypt(coreKey, core.nonce(), core.ciphertext(),
                    core.keyId().getBytes(StandardCharsets.UTF_8));
            Arrays.fill(coreKey, (byte) 0);
            if (innerJar == null) {
                failure = "Access key does not match this build. Reinstall the latest jar.";
                return;
            }

            URL mounted = MemoryClassSource.mount(innerJar);
            Arrays.fill(innerJar, (byte) 0);
            addToClassPath(mounted);
            loaded = true;
        } catch (Throwable t) {
            failure = "Startup check failed: " + t.getClass().getSimpleName();
        }
    }

    private static void addToClassPath(URL url) throws Exception {
        ClassLoader target = FabricLauncherBase.getLauncher().getTargetClassLoader();

        try {
            Method m = target.getClass().getDeclaredMethod("addUrlFwd", URL.class);
            m.setAccessible(true);
            m.invoke(target, url);
            return;
        } catch (Throwable t) {
            Warn.once("CoreLoader", t);
        }

        Field f = target.getClass().getDeclaredField("urlLoader");
        f.setAccessible(true);
        Object urlLoader = f.get(target);
        Method add = urlLoader.getClass().getDeclaredMethod("addURL", URL.class);
        add.setAccessible(true);
        add.invoke(urlLoader, url);
    }

    public static void invokeBootstrap() throws Exception {
        Class.forName(BOOTSTRAP_CLASS, true, FabricLauncherBase.getLauncher().getTargetClassLoader())
                .getMethod("init")
                .invoke(null);
    }

    private static boolean unencryptedBuild() {
        try {
            if (FabricLoader.getInstance().isDevelopmentEnvironment()
                    && CoreLoader.class.getClassLoader().getResource(DEV_FLAG_RESOURCE) != null) {
                return true;
            }
            return FabricLoader.getInstance()
                    .getModContainer("system22")
                    .flatMap(c -> c.findPath(DEV_FLAG_RESOURCE))
                    .isPresent();
        } catch (Throwable t) {
            return false;
        }
    }

    private static byte[] readCoreBlob() {
        try {
            Optional<Path> p = FabricLoader.getInstance()
                    .getModContainer("system22")
                    .flatMap(c -> c.findPath(CORE_RESOURCE));
            return p.isPresent() ? Files.readAllBytes(p.get()) : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String launchArg(String name) {
        try {
            String[] args = FabricLoader.getInstance().getLaunchArguments(false);
            if (args == null) return null;
            for (int i = 0; i < args.length - 1; i++) {
                if (name.equals(args[i])) {
                    String v = args[i + 1];
                    return v == null || v.isEmpty() || v.startsWith("--") ? null : v;
                }
            }
        } catch (Throwable t) {
            Warn.once("CoreLoader#2", t);
        }
        return null;
    }

    private static String launchUuid() {
        String raw = launchArg("--uuid");
        if (raw == null) return null;
        raw = raw.replace("-", "").toLowerCase(Locale.ROOT);
        return raw.matches("[0-9a-f]{32}") ? raw : null;
    }

    private record Blob(String keyId, byte[] nonce, byte[] ciphertext) {}

    private static Blob parseBlob(byte[] b) {
        try {
            if (b.length < 4 + 1 + 1 + 12) return null;
            for (int i = 0; i < MAGIC.length; i++) {
                if (b[i] != MAGIC[i]) return null;
            }
            if (b[4] != 2) return null;
            int keyIdLen = b[5] & 0xFF;
            int off = 6;
            if (b.length < off + keyIdLen + 12) return null;
            String keyId = new String(b, off, keyIdLen, StandardCharsets.UTF_8);
            off += keyIdLen;
            byte[] nonce = Arrays.copyOfRange(b, off, off + 12);
            off += 12;
            return new Blob(keyId, nonce, Arrays.copyOfRange(b, off, b.length));
        } catch (Throwable t) {
            return null;
        }
    }

    private record Response(String serverPub, String nonce, String wrapped) {}

    private static Response requestKey(String uuid, JsonObject proof, String keyId, byte[] clientPub) {
        try {
            String clientPubB64 = Base64.getEncoder().encodeToString(clientPub);
            JsonObject body = new JsonObject();
            body.addProperty("uuid", uuid);
            body.addProperty("keyId", keyId);
            body.addProperty("clientPub", clientPubB64);
            body.add("proof", proof);

            HttpRequest req = HttpRequest.newBuilder(URI.create(KEY_URL))
                    .timeout(Duration.ofSeconds(10))
                    .header("content-type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                    .build();
            HttpResponse<String> resp = null;
            for (int attempt = 0; ; attempt++) {
                try {
                    resp = Http.CLIENT.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                    if (attempt >= KEY_RETRY_MS.length || (resp.statusCode() != 429 && resp.statusCode() < 500)) break;
                } catch (IOException e) {
                    if (attempt >= KEY_RETRY_MS.length) throw e;
                }
                Thread.sleep(KEY_RETRY_MS[attempt]);
            }

            if (resp.statusCode() == 403) {
                failure = "This account is not whitelisted for System22.";
                return null;
            }
            if (resp.statusCode() == 401) {
                failure = "Could not verify your Minecraft session. Restart your launcher.";
                return null;
            }
            if (resp.statusCode() == 404) {
                failure = "This build is no longer supported. Get the current jar from 22yrs.";
                return null;
            }
            if (resp.statusCode() == 429) {
                failure = "Too many launches in a row - wait a minute and try again.";
                return null;
            }
            if (resp.statusCode() != 200) {
                failure = "Authorization server error (" + resp.statusCode() + ").";
                return null;
            }

            JsonObject json = JsonParser.parseString(resp.body()).getAsJsonObject();
            String rUuid    = str(json, "uuid");
            String rKeyId   = str(json, "keyId");
            String rClient  = str(json, "clientPub");
            String rServer  = str(json, "serverPub");
            String rNonce   = str(json, "nonce");
            String rWrapped = str(json, "wrapped");
            String rIssued  = str(json, "issuedAt");
            String rExpires = str(json, "expiresAt");
            String rSig     = str(json, "signature");
            if (rUuid == null || rKeyId == null || rClient == null || rServer == null || rNonce == null
                    || rWrapped == null || rIssued == null || rExpires == null || rSig == null) {
                failure = "Malformed response from the authorization server.";
                return null;
            }

            if (!rUuid.equalsIgnoreCase(uuid) || !rKeyId.equals(keyId) || !rClient.equals(clientPubB64)) {
                failure = "Authorization response did not match this session.";
                return null;
            }
            if (System.currentTimeMillis() > Long.parseLong(rExpires)) {
                failure = "Authorization expired - check your system clock.";
                return null;
            }

            String payload = rUuid + "|" + rKeyId + "|" + rClient + "|" + rServer + "|" + rNonce
                    + "|" + rWrapped + "|" + rIssued + "|" + rExpires;
            if (!verifySignature(payload, rSig)) {
                failure = "Authorization response failed signature check.";
                return null;
            }

            return new Response(rServer, rNonce, rWrapped);
        } catch (IOException | InterruptedException e) {
            failure = "Could not reach the authorization server. Check your connection.";
            return null;
        } catch (Throwable t) {
            failure = "Authorization failed: " + t.getClass().getSimpleName();
            return null;
        }
    }

    private static PublicKey cachedVerifyKey;

    static boolean verifySignature(String payload, String sigB64) {
        try {
            PublicKey pub = cachedVerifyKey;
            if (pub == null) {
                pub = spkiKey("Ed25519", ED25519_SPKI_PREFIX,
                        Base64.getDecoder().decode(PUBLIC_KEY_B64));
                cachedVerifyKey = pub;
            }
            Signature sig = Signature.getInstance("Ed25519");
            sig.initVerify(pub);
            sig.update(payload.getBytes(StandardCharsets.UTF_8));
            return sig.verify(Base64.getDecoder().decode(sigB64));
        } catch (Throwable t) {
            return false;
        }
    }

    private static byte[] unwrapCoreKey(KeyPair kp, byte[] clientPub, Response r) {
        try {
            byte[] serverPub = Base64.getDecoder().decode(r.serverPub());
            if (serverPub.length != 32) return null;

            KeyAgreement ka = KeyAgreement.getInstance("X25519");
            ka.init(kp.getPrivate());
            ka.doPhase(spkiKey("X25519", X25519_SPKI_PREFIX, serverPub), true);
            byte[] shared = ka.generateSecret();

            byte[] salt = new byte[clientPub.length + serverPub.length];
            System.arraycopy(clientPub, 0, salt, 0, clientPub.length);
            System.arraycopy(serverPub, 0, salt, clientPub.length, serverPub.length);

            byte[] wrapKey = hkdfSha256(shared, salt, HKDF_INFO.getBytes(StandardCharsets.UTF_8), 32);
            Arrays.fill(shared, (byte) 0);

            byte[] out = aesGcmDecrypt(wrapKey, Base64.getDecoder().decode(r.nonce()),
                    Base64.getDecoder().decode(r.wrapped()), null);
            Arrays.fill(wrapKey, (byte) 0);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private static PublicKey spkiKey(String alg, byte[] prefix, byte[] raw) throws Exception {
        byte[] spki = new byte[prefix.length + raw.length];
        System.arraycopy(prefix, 0, spki, 0, prefix.length);
        System.arraycopy(raw, 0, spki, prefix.length, raw.length);
        return KeyFactory.getInstance(alg).generatePublic(new X509EncodedKeySpec(spki));
    }

    private static byte[] rawFromSpki(byte[] spki) {
        return Arrays.copyOfRange(spki, spki.length - 32, spki.length);
    }

    private static byte[] hkdfSha256(byte[] ikm, byte[] salt, byte[] info, int len) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(salt, "HmacSHA256"));
        byte[] prk = mac.doFinal(ikm);

        mac.init(new SecretKeySpec(prk, "HmacSHA256"));
        mac.update(info);
        mac.update((byte) 1);
        byte[] t = mac.doFinal();
        Arrays.fill(prk, (byte) 0);
        return Arrays.copyOf(t, len);
    }

    private static byte[] aesGcmDecrypt(byte[] key, byte[] nonce, byte[] ciphertext, byte[] aad) {
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key, "AES"), new GCMParameterSpec(128, nonce));
            if (aad != null) c.updateAAD(aad);
            return c.doFinal(ciphertext);
        } catch (Throwable t) {
            return null;
        }
    }

    private static String str(JsonObject o, String key) {
        JsonElement el = o.get(key);
        return el == null || !el.isJsonPrimitive() ? null : el.getAsString();
    }
}
