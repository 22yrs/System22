package com.system22.util;

import com.google.gson.JsonParser;
import com.system22.System22;
import com.system22.auth.Whitelist;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

public final class Http {

    private Http() {}

    public static final String USER_AGENT = "System22-Mod/" + System22.VERSION;

    public static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public static CompletableFuture<HttpResponse<String>> sendWithToken(Function<String, HttpRequest> request) {
        String token = Whitelist.getTokenB64();
        if (token == null) return CompletableFuture.completedFuture(null);
        return CLIENT.sendAsync(request.apply(token), HttpResponse.BodyHandlers.ofString())
            .thenCompose(resp -> {
                if (resp.statusCode() != 401) return CompletableFuture.completedFuture(resp);
                return CompletableFuture
                    .supplyAsync(() -> Whitelist.refreshNow() ? Whitelist.getTokenB64() : null, Background.SCHEDULER)
                    .thenCompose(fresh -> fresh == null
                        ? CompletableFuture.completedFuture(resp)
                        : CLIENT.sendAsync(request.apply(fresh), HttpResponse.BodyHandlers.ofString()));
            });
    }

    private record CachedUuid(String uuid, String name, long fetchedAt) {}

    private static final Map<String, CachedUuid> UUID_CACHE = new ConcurrentHashMap<>();
    private static final long UUID_TTL_MS = 10 * 60 * 1000L;

    public static String mojangUuid(String ign) throws IOException, InterruptedException {
        CachedUuid c = mojangProfile(ign);
        return c == null ? null : c.uuid();
    }

    public static String mojangCasedName(String ign) throws IOException, InterruptedException {
        CachedUuid c = mojangProfile(ign);
        return c == null ? null : c.name();
    }

    private static CachedUuid mojangProfile(String ign) throws IOException, InterruptedException {
        if (ign == null || !ign.matches("\\w{1,16}")) return null;
        String key = ign.toLowerCase(Locale.ROOT);
        CachedUuid c = UUID_CACHE.get(key);
        if (c != null && System.currentTimeMillis() - c.fetchedAt() < UUID_TTL_MS) return c;
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://api.mojang.com/users/profiles/minecraft/" + ign))
                .timeout(Duration.ofSeconds(6))
                .build();
        HttpResponse<String> resp = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() == 404 || resp.statusCode() == 204) return null;
        if (resp.statusCode() != 200) throw new IOException("Mojang error " + resp.statusCode());
        var o = JsonParser.parseString(resp.body()).getAsJsonObject();
        String name = o.has("name") ? o.get("name").getAsString() : ign;
        long now = System.currentTimeMillis();
        UUID_CACHE.values().removeIf(v -> now - v.fetchedAt() >= UUID_TTL_MS);
        CachedUuid out = new CachedUuid(o.get("id").getAsString(), name, now);
        UUID_CACHE.put(key, out);
        return out;
    }

    public static String mojangName(String uuid) throws IOException, InterruptedException {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create("https://sessionserver.mojang.com/session/minecraft/profile/" + uuid))
                .timeout(Duration.ofSeconds(5))
                .build();
        HttpResponse<String> resp = CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
        if (resp.statusCode() != 200) return null;
        return JsonParser.parseString(resp.body()).getAsJsonObject().get("name").getAsString();
    }
}
