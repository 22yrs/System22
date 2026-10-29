package com.system22.feature.misc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.util.ErrorReport;
import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.CosmeticTextReplacer;
import com.system22.util.Http;
import com.system22.util.Warn;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.net.URI;
import java.net.http.HttpRequest;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class AdminInbox {

    private static final String INBOX_URL = "https://system22-auth.22yrs.workers.dev/inbox";
    private static final long FIRST_POLL_MS = 5_000L;
    private static final long POLL_MS = 10_000L;
    private static final int MAX_SEEN = 256;

    private static final Set<String> seen = ConcurrentHashMap.newKeySet();
    private static ScheduledFuture<?> task;

    private AdminInbox() {}

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((h, s, c) -> ErrorReport.run("E841", "Admin Inbox", AdminInbox::start));
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> stop());
    }

    private static synchronized void start() {
        if (task != null) return;
        task = Background.SCHEDULER.scheduleWithFixedDelay(AdminInbox::poll, FIRST_POLL_MS, POLL_MS, TimeUnit.MILLISECONDS);
    }

    private static synchronized void stop() {
        if (task == null) return;
        task.cancel(false);
        task = null;
    }

    private static void poll() {
        if (!CoreLoader.isLoaded()) return;
        Http.sendWithToken(token -> HttpRequest.newBuilder(URI.create(INBOX_URL))
                .timeout(Duration.ofSeconds(8))
                .header("X-Auth-Token", token)
                .header("User-Agent", Http.USER_AGENT)
                .GET()
                .build())
            .thenAccept(resp -> {
                if (resp != null && resp.statusCode() == 200) handle(resp.body());
            })
            .exceptionally(e -> {
                Warn.once("AdminInbox.poll", e);
                return null;
            });
    }

    private static void handle(String body) {
        JsonObject root;
        try {
            root = JsonParser.parseString(body).getAsJsonObject();
        } catch (Throwable t) {
            ErrorReport.send("E1603", "Admin Inbox Reply", t);
            return;
        }
        if (seen.size() > MAX_SEEN) seen.clear();

        JsonElement reset = root.get("resetName");
        if (reset != null && reset.isJsonPrimitive() && seen.add(reset.getAsString())) {
            Minecraft.getInstance().execute(AdminInbox::resetCosmeticName);
        }

        JsonElement messages = root.get("messages");
        if (messages == null || !messages.isJsonArray()) return;
        for (JsonElement e : messages.getAsJsonArray()) {
            if (!e.isJsonObject()) continue;
            JsonObject m = e.getAsJsonObject();
            if (!m.has("id") || !m.has("text") || !seen.add(m.get("id").getAsString())) continue;
            if (m.has("update")) {
                Minecraft.getInstance().execute(() -> ErrorReport.run("E846", "Update Check from Inbox", Updater::recheck));
                continue;
            }
            String text = m.get("text").getAsString();
            Minecraft.getInstance().execute(() ->
                ChatUtil.send(Component.literal(ChatUtil.prefix()).append(CosmeticTextReplacer.buildComponent(text))));
        }
    }

    private static void resetCosmeticName() {
        Settings s = DataStore.settings;
        s.cosmeticName = false;
        s.cosmeticNameText = "";
        s.cosmeticNameShare = false;
        DataStore.saveSettings();
        CosmeticNameRegistry.invalidate();
        ChatUtil.msg("§fYour Cosmetic Name Was Reset by an Admin");
    }
}
