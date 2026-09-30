package com.system22.feature.misc;

import com.google.gson.JsonObject;
import com.system22.auth.Whitelist;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.util.Background;
import com.system22.util.Http;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpRequest;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Consumer;

public final class FeedbackSender {

    private static final String FEEDBACK_URL = "https://system22-auth.22yrs.workers.dev/feedback";

    private FeedbackSender() {}

    public static void send(String type, String title, String details, Consumer<String> onDone) {
        String context = context();
        Background.SCHEDULER.execute(() -> {
            if (Whitelist.getTokenB64() == null) Whitelist.refreshNow();
            post(type, title, details, context, onDone);
        });
    }

    private static void post(String type, String title, String details, String context, Consumer<String> onDone) {
        JsonObject o = new JsonObject();
        o.addProperty("type", type);
        o.addProperty("title", title);
        o.addProperty("details", details);
        o.addProperty("version", InstallReporter.version());
        o.addProperty("context", context);
        o.addProperty("ign", InstallReporter.currentIgn());

        Http.sendWithToken(token -> HttpRequest.newBuilder(URI.create(FEEDBACK_URL))
                .timeout(Duration.ofSeconds(10))
                .header("content-type", "application/json")
                .header("X-Auth-Token", token)
                .header("User-Agent", Http.USER_AGENT)
                .POST(HttpRequest.BodyPublishers.ofString(o.toString(), StandardCharsets.UTF_8))
                .build())
            .thenAccept(resp -> {
                if (resp == null) { mc(() -> onDone.accept("Not authorized")); return; }
                int code = resp.statusCode();
                if (code == 200) {
                    mc(() -> onDone.accept(null));
                    return;
                }
                if (code == 401) { mc(() -> onDone.accept("Session expired | restart Minecraft")); return; }
                if (code == 403) { mc(() -> onDone.accept("Not authorized")); return; }
                if (code == 429) { mc(() -> onDone.accept("Too many requests | wait a minute")); return; }
                mc(() -> onDone.accept("Server error " + code));
            })
            .exceptionally(e -> {
                mc(() -> onDone.accept("No connection"));
                return null;
            });
    }

    private static String context() {
        try {
            if (!DungeonState.isInDungeon()) return "";
            int floor = DungeonState.floorNumber();
            if (floor > 0) return (DungeonState.isMasterMode() ? "M" : "F") + floor;
            if (floor == 0) return "Entrance";
            return "Catacombs";
        } catch (Throwable t) {
            return "";
        }
    }

    private static void mc(Runnable r) {
        Minecraft.getInstance().execute(r);
    }
}
