package com.system22.auth;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.util.Http;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.regex.Pattern;

final class SessionProof {

    private static final String CERT_URL = "https://api.minecraftservices.com/player/certificates";
    private static final long REFETCH_BEFORE_EXPIRY_MS = 60 * 60 * 1000L;

    private record Cert(PrivateKey privateKey, String publicKey, String keySignature, long expiresAt) {}

    private static volatile Cert cert;

    static final class ProofException extends Exception {
        ProofException(String message) { super(message); }
    }

    private SessionProof() {}

    static JsonObject prove(String uuid, String accessToken, String nonce) throws ProofException {
        try {
            Cert c = cert;
            if (c == null || c.expiresAt - System.currentTimeMillis() < REFETCH_BEFORE_EXPIRY_MS) {
                cert = c = fetch(accessToken);
            }
            long ts = System.currentTimeMillis();
            Signature s = Signature.getInstance("SHA256withRSA");
            s.initSign(c.privateKey);
            s.update(("system22|" + uuid + "|" + nonce + "|" + ts).getBytes(StandardCharsets.UTF_8));

            JsonObject p = new JsonObject();
            p.addProperty("publicKey", c.publicKey);
            p.addProperty("keySignature", c.keySignature);
            p.addProperty("expiresAt", c.expiresAt);
            p.addProperty("timestamp", ts);
            p.addProperty("signature", Base64.getEncoder().encodeToString(s.sign()));
            return p;
        } catch (ProofException e) {
            throw e;
        } catch (IOException | InterruptedException e) {
            throw new ProofException("Could not reach Mojang. Check your connection.");
        } catch (Exception e) {
            throw new ProofException("Could not load your Minecraft profile key.");
        }
    }

    private static Cert fetch(String accessToken) throws Exception {
        HttpRequest req = HttpRequest.newBuilder(URI.create(CERT_URL))
                .timeout(Duration.ofSeconds(10))
                .header("Authorization", "Bearer " + accessToken)
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();
        HttpResponse<String> resp =
                Http.CLIENT.send(req, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));

        int s = resp.statusCode();
        if (s == 401 || s == 403) {
            throw new ProofException("Minecraft session is invalid. Restart your launcher and sign in again.");
        }
        if (s != 200) throw new ProofException("Mojang services error (" + s + "). Try again shortly.");

        JsonObject j = JsonParser.parseString(resp.body()).getAsJsonObject();
        JsonObject kp = j.getAsJsonObject("keyPair");
        PrivateKey priv = KeyFactory.getInstance("RSA")
                .generatePrivate(new PKCS8EncodedKeySpec(pem(kp.get("privateKey").getAsString())));
        return new Cert(priv,
                Base64.getEncoder().encodeToString(pem(kp.get("publicKey").getAsString())),
                j.get("publicKeySignatureV2").getAsString(),
                Instant.parse(j.get("expiresAt").getAsString()).toEpochMilli());
    }

    private static final Pattern PEM_HEADER = Pattern.compile("-----[A-Z ]+-----");

    private static byte[] pem(String s) {
        return Base64.getMimeDecoder().decode(PEM_HEADER.matcher(s).replaceAll(""));
    }
}
