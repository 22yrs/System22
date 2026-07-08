package com.system22.feature.dungeon.map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.function.Consumer;

/**
 * Minimal async web helper for the dungeon score's Paul/EZPZ bonus check.
 *
 * Replaces Legitcat's Kotlin-coroutine {@code Web} with a plain {@link HttpClient} call to the
 * Hypixel election endpoint (the one real network call in the whole map subsystem). Result is
 * delivered on the client thread by the caller; failures resolve to {@code false}.
 */
public final class MapWeb {

    private MapWeb() {}

    private static final String ELECTION_URL = "https://api.hypixel.net/resources/skyblock/election";
    private static final String USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(5))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    /** Async: true if the current mayor is Paul with the EZPZ perk active. */
    public static void hasBonusPaulScore(Consumer<Boolean> callback) {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(ELECTION_URL))
                .header("Accept", "application/json")
                .header("User-Agent", USER_AGENT)
                .GET()
                .timeout(Duration.ofSeconds(10))
                .build();
        CLIENT.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenApply(resp -> {
                    try {
                        if (resp.statusCode() < 200 || resp.statusCode() >= 300) return false;
                        JsonObject root = JsonParser.parseString(resp.body()).getAsJsonObject();
                        JsonObject mayor = root.getAsJsonObject("mayor");
                        if (mayor == null) return false;
                        JsonElement name = mayor.get("name");
                        if (name == null || !"Paul".equals(name.getAsString())) return false;
                        JsonArray perks = mayor.getAsJsonArray("perks");
                        if (perks == null) return false;
                        for (JsonElement p : perks) {
                            JsonElement pn = p.getAsJsonObject().get("name");
                            if (pn != null && "EZPZ".equals(pn.getAsString())) return true;
                        }
                        return false;
                    } catch (Exception e) {
                        return false;
                    }
                })
                .exceptionally(t -> false)
                .thenAccept(callback);
    }
}
