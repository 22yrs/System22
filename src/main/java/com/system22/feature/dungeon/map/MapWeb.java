package com.system22.feature.dungeon.map;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.util.ErrorReport;
import com.system22.util.Http;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.function.Consumer;

public final class MapWeb {

    private MapWeb() {}

    private static final String ELECTION_URL = "https://api.hypixel.net/v2/resources/skyblock/election";

    public static void hasBonusPaulScore(Consumer<Boolean> callback) {
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(ELECTION_URL))
                .header("Accept", "application/json")
                .header("User-Agent", Http.USER_AGENT)
                .GET()
                .timeout(Duration.ofSeconds(10))
                .build();
        Http.CLIENT.sendAsync(req, HttpResponse.BodyHandlers.ofString())
                .thenApply(resp -> {
                    try {
                        if (resp.statusCode() < 200 || resp.statusCode() >= 300) {
                            ErrorReport.alert("E1204", "Mayor Check", "election lookup status=" + resp.statusCode() + ", Paul's +10 score not counted");
                            return false;
                        }
                        JsonObject root = JsonParser.parseString(resp.body()).getAsJsonObject();
                        JsonObject mayor = root.getAsJsonObject("mayor");
                        if (mayor == null) return false;
                        JsonArray perks = mayor.getAsJsonArray("perks");
                        if (perks != null) {
                            for (JsonElement p : perks) {
                                if (isEzpz(p.getAsJsonObject())) return true;
                            }
                        }
                        JsonObject minister = mayor.getAsJsonObject("minister");
                        return minister != null && isEzpz(minister.getAsJsonObject("perk"));
                    } catch (Exception e) {
                        ErrorReport.send("E1205", "Mayor Check", e);
                        return false;
                    }
                })
                .exceptionally(t -> {
                    ErrorReport.send("E1206", "Mayor Check Connection", t);
                    return false;
                })
                .thenAccept(callback);
    }

    private static boolean isEzpz(JsonObject perk) {
        if (perk == null) return false;
        JsonElement name = perk.get("name");
        return name != null && "EZPZ".equals(name.getAsString());
    }
}
