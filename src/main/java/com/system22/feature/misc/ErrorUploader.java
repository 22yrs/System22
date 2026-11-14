package com.system22.feature.misc;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.util.Background;
import com.system22.util.Http;

import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Consumer;

public final class ErrorUploader {

    private static final String ERROR_URL = "https://system22-auth.22yrs.workers.dev/error";

    private ErrorUploader() {}

    public static void send(String code, String feature, String report, Consumer<String> onId) {
        try {
            Background.SCHEDULER.execute(() -> {
                try {
                    post(code, feature, report, onId);
                } catch (Throwable ignored) {
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private static void post(String code, String feature, String report, Consumer<String> onId) {
        JsonObject o = new JsonObject();
        o.addProperty("code", code);
        o.addProperty("feature", feature);
        o.addProperty("report", report);
        o.addProperty("version", InstallReporter.version());

        Http.sendWithToken(token -> HttpRequest.newBuilder(URI.create(ERROR_URL))
                .timeout(Duration.ofSeconds(10))
                .header("content-type", "application/json")
                .header("X-Auth-Token", token)
                .header("User-Agent", Http.USER_AGENT)
                .POST(HttpRequest.BodyPublishers.ofString(o.toString(), StandardCharsets.UTF_8))
                .build())
            .thenAccept(resp -> {
                try {
                    if (resp == null || resp.statusCode() != 200) return;
                    var id = JsonParser.parseString(resp.body()).getAsJsonObject().get("id");
                    if (id != null && id.isJsonPrimitive()) onId.accept(id.getAsString());
                } catch (Throwable ignored) {
                }
            })
            .exceptionally(e -> null);
    }
}
