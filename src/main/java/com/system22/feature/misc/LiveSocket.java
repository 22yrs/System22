package com.system22.feature.misc;

import com.system22.auth.CoreLoader;
import com.system22.auth.Whitelist;
import com.system22.util.Background;
import com.system22.util.ErrorReport;
import com.system22.util.Http;
import com.system22.util.Warn;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

import java.net.URI;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class LiveSocket {

    private static final String WS_URL = "wss://system22-auth.22yrs.workers.dev/ws";
    private static final long PING_MS = 30_000L;
    private static final long MIN_RETRY_MS = 5_000L;
    private static final long MAX_RETRY_MS = 5 * 60_000L;

    private static volatile WebSocket socket;
    private static boolean wanted;
    private static boolean connecting;
    private static boolean retryScheduled;
    private static long retryMs = MIN_RETRY_MS;
    private static ScheduledFuture<?> pinger;

    private LiveSocket() {}

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((h, s, c) -> ErrorReport.run("E847", "Live Connection", LiveSocket::start));
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> ErrorReport.run("E848", "Live Connection Close", LiveSocket::stop));
    }

    public static boolean isOpen() {
        return socket != null;
    }

    private static synchronized void start() {
        wanted = true;
        connect();
    }

    private static synchronized void stop() {
        wanted = false;
        WebSocket w = socket;
        dropped();
        if (w != null) w.sendClose(WebSocket.NORMAL_CLOSURE, "");
    }

    private static synchronized void connect() {
        retryScheduled = false;
        if (!wanted || socket != null || connecting) return;
        String token = Whitelist.getTokenB64();
        if (!CoreLoader.isLoaded() || token == null) {
            retry();
            return;
        }
        connecting = true;
        Http.CLIENT.newWebSocketBuilder()
            .header("X-Auth-Token", token)
            .connectTimeout(Duration.ofSeconds(8))
            .buildAsync(URI.create(WS_URL), new Listener())
            .whenComplete(LiveSocket::opened);
    }

    private static synchronized void opened(WebSocket ws, Throwable error) {
        connecting = false;
        if (error != null || ws == null) {
            if (error != null) Warn.once("LiveSocket.connect", error);
            retry();
            return;
        }
        if (!wanted) {
            ws.sendClose(WebSocket.NORMAL_CLOSURE, "");
            return;
        }
        socket = ws;
        retryMs = MIN_RETRY_MS;
        pinger = Background.SCHEDULER.scheduleWithFixedDelay(LiveSocket::ping, PING_MS, PING_MS, TimeUnit.MILLISECONDS);
    }

    private static void ping() {
        WebSocket w = socket;
        if (w == null) return;
        if (w.isInputClosed() || w.isOutputClosed()) closed(w);
        else w.sendText("ping", true);
    }

    private static synchronized void closed(WebSocket ws) {
        if (socket != ws) return;
        dropped();
        retry();
    }

    private static void dropped() {
        socket = null;
        AdminInbox.liveClosed();
        if (pinger != null) pinger.cancel(false);
        pinger = null;
    }

    private static synchronized void retry() {
        if (!wanted || retryScheduled) return;
        retryScheduled = true;
        Background.SCHEDULER.schedule(LiveSocket::connect, retryMs, TimeUnit.MILLISECONDS);
        retryMs = Math.min(retryMs * 2, MAX_RETRY_MS);
    }

    private static final class Listener implements WebSocket.Listener {
        private final StringBuilder text = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            text.append(data);
            if (last) {
                String msg = text.toString();
                text.setLength(0);
                if (msg.startsWith("{")) {
                    ErrorReport.run("E849", "Live Connection Message", () -> CosmeticNameRegistry.accept(msg));
                    ErrorReport.run("E850", "Live Connection Inbox", () -> AdminInbox.pushed(msg));
                }
            }
            ws.request(1);
            return null;
        }

        @Override
        public CompletionStage<?> onClose(WebSocket ws, int code, String reason) {
            closed(ws);
            return null;
        }

        @Override
        public void onError(WebSocket ws, Throwable error) {
            Warn.once("LiveSocket.error", error);
            closed(ws);
        }
    }
}
