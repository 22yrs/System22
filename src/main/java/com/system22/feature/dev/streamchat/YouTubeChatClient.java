package com.system22.feature.dev.streamchat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.util.Http;
import com.system22.util.ErrorReport;

import java.awt.Color;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class YouTubeChatClient {

    private static final String UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) "
          + "Chrome/124.0.0.0 Safari/537.36";

    private static final Pattern P_API_KEY   = Pattern.compile("\"INNERTUBE_API_KEY\":\"([^\"]+)\"");
    private static final Pattern P_CLIENT_V  = Pattern.compile("\"INNERTUBE_CLIENT_VERSION\":\"([^\"]+)\"");
    private static final Pattern P_CONT      = Pattern.compile("\"continuation\":\"([^\"]+)\"");
    private static final Pattern P_VIDEO_ID  = Pattern.compile("\"videoId\":\"([A-Za-z0-9_-]{11})\"");

    private final String target;
    private final Consumer<StreamMessage> sink;
    private final Consumer<String> status;

    private final AtomicBoolean running = new AtomicBoolean(false);
    private Thread worker;

    private String apiKey;
    private String clientVersion = "2.20240101.00.00";
    private String continuation;
    private String videoId;

    public YouTubeChatClient(String target, Consumer<StreamMessage> sink, Consumer<String> status) {
        this.target = target == null ? "" : target.trim();
        this.sink   = sink;
        this.status = status;
    }

    public boolean isRunning() { return running.get(); }
    public String  videoId()   { return videoId; }

    public void start() {
        if (target.isEmpty()) {
            status.accept("§cYouTube: no video or channel set.");
            return;
        }
        if (!running.compareAndSet(false, true)) return;
        worker = new Thread(this::run, "System22-YouTubeChat");
        worker.setDaemon(true);
        worker.start();
    }

    public void stop() {
        running.set(false);
        if (worker != null) worker.interrupt();
        worker = null;
    }

    private void run() {
        try {
            status.accept("§7YouTube: resolving §f" + target + "§7...");
            videoId = resolveVideoId(target);
            if (videoId == null) {
                status.accept("§cYouTube: could not find a live video for that link.");
                running.set(false);
                return;
            }
            if (!bootstrap()) {
                status.accept("§cYouTube: chat is not open for that video.");
                running.set(false);
                return;
            }
            status.accept("§aYouTube: connected to §f" + videoId);

            int failures = 0;
            while (running.get()) {
                long wait = poll();
                if (wait < 0) {
                    if (++failures >= 5) {
                        status.accept("§cYouTube: chat feed ended.");
                        break;
                    }
                    wait = 4000;
                } else {
                    failures = 0;
                }
                Thread.sleep(Math.max(1000, Math.min(10000, wait)));
            }
        } catch (InterruptedException ignored) {
        } catch (Exception e) {
            ErrorReport.send("E1701", "YouTube Chat Connection", e);
            status.accept("§cYouTube: " + e.getClass().getSimpleName());
        } finally {
            running.set(false);
        }
    }

    private static final Pattern VIDEO_ID = Pattern.compile("[A-Za-z0-9_-]{11}");
    private static final Pattern VIDEO_ID_IN_URL =
            Pattern.compile("(?:v=|youtu\\.be/|/live/|/embed/)([A-Za-z0-9_-]{11})");

    private String resolveVideoId(String input) {
        String s = input;
        if (VIDEO_ID.matcher(s).matches()) return s;

        Matcher m = VIDEO_ID_IN_URL.matcher(s);
        if (m.find()) return m.group(1);

        String livePage;
        if (s.startsWith("http")) {
            livePage = s.endsWith("/live") ? s : s + "/live";
        } else if (s.startsWith("@")) {
            livePage = "https://www.youtube.com/" + s + "/live";
        } else if (s.startsWith("UC")) {
            livePage = "https://www.youtube.com/channel/" + s + "/live";
        } else {
            livePage = "https://www.youtube.com/@" + s + "/live";
        }

        String html = get(livePage);
        if (html == null) return null;
        Matcher vm = P_VIDEO_ID.matcher(html);
        return vm.find() ? vm.group(1) : null;
    }

    private boolean bootstrap() {
        String html = get("https://www.youtube.com/live_chat?is_popout=1&v=" + videoId);
        if (html == null) return false;

        Matcher k = P_API_KEY.matcher(html);
        if (k.find()) apiKey = k.group(1);
        Matcher c = P_CLIENT_V.matcher(html);
        if (c.find()) clientVersion = c.group(1);
        Matcher t = P_CONT.matcher(html);
        if (t.find()) continuation = t.group(1);

        return apiKey != null && continuation != null;
    }

    private long poll() {
        String body = "{\"context\":{\"client\":{\"clientName\":\"WEB\",\"clientVersion\":\""
                + clientVersion + "\"}},\"continuation\":\"" + continuation + "\"}";
        String res = post("https://www.youtube.com/youtubei/v1/live_chat/get_live_chat?key=" + apiKey, body);
        if (res == null) return -1;

        try {
            JsonObject root = JsonParser.parseString(res).getAsJsonObject();
            JsonObject cc = root.getAsJsonObject("continuationContents");
            if (cc == null) return -1;
            JsonObject lcc = cc.getAsJsonObject("liveChatContinuation");
            if (lcc == null) return -1;

            long timeout = 2000;
            JsonArray conts = lcc.getAsJsonArray("continuations");
            if (conts != null && !conts.isEmpty()) {
                JsonObject c0 = conts.get(0).getAsJsonObject();
                for (String key : c0.keySet()) {
                    JsonObject data = c0.getAsJsonObject(key);
                    if (data == null) continue;
                    if (data.has("continuation")) continuation = data.get("continuation").getAsString();
                    if (data.has("timeoutMs"))    timeout = data.get("timeoutMs").getAsLong();
                }
            }

            JsonArray actions = lcc.getAsJsonArray("actions");
            if (actions != null) {
                for (JsonElement a : actions) {
                    try { handleAction(a.getAsJsonObject()); } catch (Exception t) {
                        ErrorReport.send("E505", "YouTube Chat", t);
                    }
                }
            }
            return timeout;
        } catch (Exception e) {
            ErrorReport.send("E1702", "YouTube Chat Reply", e);
            return -1;
        }
    }

    private void handleAction(JsonObject action) {
        JsonObject add = action.getAsJsonObject("addChatItemAction");
        if (add == null) return;
        JsonObject item = add.getAsJsonObject("item");
        if (item == null) return;

        JsonObject r = item.getAsJsonObject("liveChatTextMessageRenderer");
        String amount = null;
        if (r == null) {
            r = item.getAsJsonObject("liveChatPaidMessageRenderer");
            if (r != null && r.has("purchaseAmountText")) {
                amount = simpleText(r.getAsJsonObject("purchaseAmountText"));
            }
        }
        if (r == null) return;

        String author = r.has("authorName") ? simpleText(r.getAsJsonObject("authorName")) : "?";
        author = StreamChat.sanitize(author == null ? "" : author);
        if (author.isBlank()) author = "?";

        StreamChatConfig cfg = StreamChatConfig.get();
        if (cfg.isBlocked(author)) return;
        if (ChatFilter.blocks(author)) return;
        if (ChatFilter.blocks(plainText(r.getAsJsonObject("message")))) return;

        List<StreamMessage.Segment> segments = new ArrayList<>();
        if (amount != null && !amount.isBlank()) {
            segments.add(StreamMessage.Segment.text("§6" + amount + " §r"));
        }
        JsonObject message = r.getAsJsonObject("message");
        if (message != null) appendRuns(message.getAsJsonArray("runs"), segments, cfg);

        if (segments.isEmpty()) return;
        if (cfg.hideCommands) {
            var first = segments.get(0);
            if (!first.isEmote() && first.text().startsWith("!")) return;
        }

        int color = cfg.useAuthorColor ? nameColor(author) : cfg.defaultNameColor;
        sink.accept(new StreamMessage(StreamMessage.Platform.YOUTUBE, author, color, segments));
    }

    private void appendRuns(JsonArray runs, List<StreamMessage.Segment> out, StreamChatConfig cfg) {
        if (runs == null) return;
        for (JsonElement el : runs) {
            JsonObject run = el.getAsJsonObject();
            if (run.has("text")) {
                out.add(StreamMessage.Segment.text(
                        ChatFilter.mask(StreamChat.sanitize(run.get("text").getAsString()))));
                continue;
            }
            JsonObject emoji = run.getAsJsonObject("emoji");
            if (emoji == null) continue;

            String id = emoji.has("emojiId") ? emoji.get("emojiId").getAsString() : null;
            String label = id;
            JsonArray shortcuts = emoji.getAsJsonArray("shortcuts");
            if (shortcuts != null && !shortcuts.isEmpty()) label = shortcuts.get(0).getAsString();

            String url = bestThumbnail(emoji.getAsJsonObject("image"));
            if (url == null || !cfg.showEmotes) {
                out.add(StreamMessage.Segment.text(label == null ? "" : label));
                continue;
            }
            String key = "yt_" + (id == null ? Integer.toHexString(url.hashCode()) : id);
            out.add(StreamMessage.Segment.emote(EmoteStore.adhoc(key, label == null ? "" : label, url)));
        }
    }

    private static String bestThumbnail(JsonObject image) {
        if (image == null) return null;
        JsonArray thumbs = image.getAsJsonArray("thumbnails");
        if (thumbs == null || thumbs.isEmpty()) return null;
        String best = null;
        int bestW = -1;
        for (JsonElement t : thumbs) {
            JsonObject o = t.getAsJsonObject();
            if (!o.has("url")) continue;
            int w = o.has("width") ? o.get("width").getAsInt() : 24;
            if (w <= 128 && w > bestW) { bestW = w; best = o.get("url").getAsString(); }
        }
        if (best == null) best = thumbs.get(0).getAsJsonObject().get("url").getAsString();
        return best;
    }

    private static String plainText(JsonObject message) {
        if (message == null) return "";
        JsonArray runs = message.getAsJsonArray("runs");
        if (runs == null) return "";
        StringBuilder sb = new StringBuilder();
        for (JsonElement el : runs) {
            JsonObject run = el.getAsJsonObject();
            if (run.has("text")) sb.append(run.get("text").getAsString()).append(' ');
        }
        return sb.toString();
    }

    private static String simpleText(JsonObject node) {
        if (node == null) return null;
        if (node.has("simpleText")) return node.get("simpleText").getAsString();
        JsonArray runs = node.getAsJsonArray("runs");
        if (runs == null) return null;
        StringBuilder sb = new StringBuilder();
        for (JsonElement r : runs) {
            JsonObject o = r.getAsJsonObject();
            if (o.has("text")) sb.append(o.get("text").getAsString());
        }
        return sb.toString();
    }

    private static int nameColor(String name) {
        int h = name.hashCode();
        float hue = ((h % 360) + 360) % 360 / 360f;
        return 0xFF000000 | (Color.HSBtoRGB(hue, 0.55f, 1.0f) & 0xFFFFFF);
    }

    private String get(String url) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(12))
                    .header("User-Agent", UA)
                    .header("Accept-Language", "en-US,en;q=0.9")
                    .GET().build();
            HttpResponse<String> res = Http.CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
            return res.statusCode() == 200 ? res.body() : null;
        } catch (Exception e) {
            return null;
        }
    }

    private String post(String url, String json) {
        try {
            HttpRequest req = HttpRequest.newBuilder(URI.create(url))
                    .timeout(Duration.ofSeconds(12))
                    .header("User-Agent", UA)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> res = Http.CLIENT.send(req, HttpResponse.BodyHandlers.ofString());
            return res.statusCode() == 200 ? res.body() : null;
        } catch (Exception e) {
            return null;
        }
    }
}
