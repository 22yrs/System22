package com.system22.feature.misc;

import com.system22.auth.CoreLoader;
import com.system22.auth.Whitelist;
import com.system22.data.DataStore;
import com.system22.util.Background;
import com.system22.util.ErrorReport;
import com.system22.util.Http;
import com.system22.util.Warn;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;

import java.net.URI;
import java.net.http.WebSocket;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

public final class LiveSocket {

    private static final String WS_URL = "wss://system22-auth.22yrs.workers.dev/ws";
    private static final long PING_MS = 30_000L;
    private static final long MIN_RETRY_MS = 5_000L;
    private static final long MAX_RETRY_MS = 5 * 60_000L;
    private static final long TOKEN_WAIT_MS = 2_000L;

    private static volatile WebSocket socket;
    private static boolean wanted;
    private static boolean connecting;
    private static boolean retryScheduled;
    private static long retryMs = MIN_RETRY_MS;
    private static volatile long lastHeardMs;
    private static final long DEAD_MS = 3 * PING_MS + 5_000L;
    private static ScheduledFuture<?> pinger;
    private static CompletableFuture<?> sending = CompletableFuture.completedFuture(null);

    private LiveSocket() {}

    public static void register() {
        ClientLifecycleEvents.CLIENT_STARTED.register(c -> ErrorReport.run("E1924", "Live Connection Startup", LiveSocket::start));
        ClientPlayConnectionEvents.JOIN.register((h, s, c) -> ErrorReport.run("E847", "Live Connection", LiveSocket::start));
        ClientLifecycleEvents.CLIENT_STOPPING.register(c -> ErrorReport.run("E848", "Live Connection Close", LiveSocket::stop));
    }

    public static boolean isOpen() {
        return socket != null;
    }

    public static boolean send(String text, Runnable failed) {
        WebSocket w;
        synchronized (LiveSocket.class) {
            w = socket;
            if (w == null) return false;
            sending = sending.handle((r, e) -> null)
                .thenCompose(x -> w.sendText(text, true))
                .handle((r, e) -> {
                    if (e != null) {
                        Warn.once("LiveSocket.send", e);
                        if (failed != null) failed.run();
                        closed(w);
                    }
                    return null;
                });
        }
        return true;
    }

    public static void ircChanged() {
        IrcChat.settingChanged();
        ErrorReport.run("E1918", "IRC Hello", () -> send(IrcChat.hello(DataStore.settings.ircChat), null));
    }

    private static synchronized void start() {
        if (wanted) return;
        wanted = true;
        connect();
    }

    private static void stop() {
        WebSocket w;
        CompletableFuture<?> chain;
        synchronized (LiveSocket.class) {
            wanted = false;
            w = socket;
            chain = sending;
            dropped();
        }
        if (w == null) return;
        CompletableFuture<?> done = chain.handle((r, e) -> null)
            .thenCompose(x -> w.sendText("{\"t\":\"bye\"}", true))
            .handle((r, e) -> null)
            .thenCompose(x -> w.sendClose(WebSocket.NORMAL_CLOSURE, ""));
        try {
            done.get(600, TimeUnit.MILLISECONDS);
        } catch (Exception ignored) {
        }
    }

    private static synchronized void connect() {
        retryScheduled = false;
        if (!wanted || socket != null || connecting) return;
        String token = Whitelist.getTokenB64();
        if (!CoreLoader.isLoaded() || token == null) {
            if (Whitelist.isDenied()) retry();
            else schedule(TOKEN_WAIT_MS);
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
        sending = CompletableFuture.completedFuture(null);
        lastHeardMs = System.currentTimeMillis();
        pinger = Background.SCHEDULER.scheduleWithFixedDelay(LiveSocket::ping, PING_MS, PING_MS, TimeUnit.MILLISECONDS);
        if (DataStore.settings.ircChat) ErrorReport.run("E1918", "IRC Hello", () -> send(IrcChat.hello(true), null));
    }

    private static void ping() {
        WebSocket w = socket;
        if (w == null) return;
        if (w.isInputClosed() || w.isOutputClosed() || System.currentTimeMillis() - lastHeardMs > DEAD_MS) closed(w);
        else send("ping", null);
    }

    private static synchronized void closed(WebSocket ws) {
        if (socket != ws) return;
        dropped();
        try {
            ws.abort();
        } catch (Throwable ignored) {
        }
        retry();
    }

    private static void dropped() {
        socket = null;
        AdminInbox.liveClosed();
        if (pinger != null) pinger.cancel(false);
        pinger = null;
    }

    private static void heard() {
        lastHeardMs = System.currentTimeMillis();
        if (retryMs != MIN_RETRY_MS) synchronized (LiveSocket.class) { retryMs = MIN_RETRY_MS; }
    }

    private static synchronized void retry() {
        if (schedule(retryMs)) retryMs = Math.min(retryMs * 2, MAX_RETRY_MS);
    }

    private static synchronized boolean schedule(long delayMs) {
        if (!wanted || retryScheduled) return false;
        retryScheduled = true;
        Background.SCHEDULER.schedule(LiveSocket::connect, delayMs, TimeUnit.MILLISECONDS);
        return true;
    }

    private static final class Listener implements WebSocket.Listener {
        private final StringBuilder text = new StringBuilder();

        @Override
        public CompletionStage<?> onText(WebSocket ws, CharSequence data, boolean last) {
            text.append(data);
            heard();
            if (last) {
                String msg = text.toString();
                text.setLength(0);
                if (msg.startsWith("{")) {
                    ErrorReport.run("E849", "Live Connection Message", () -> CosmeticNameRegistry.accept(msg));
                    ErrorReport.run("E850", "Live Connection Inbox", () -> AdminInbox.pushed(msg));
                    ErrorReport.run("E1917", "IRC Chat Message", () -> IrcChat.pushed(msg));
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
