package com.system22.feature.misc;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.System22;
import com.system22.util.Background;
import com.system22.util.ErrorReport;
import com.system22.util.Http;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Lyrics {

    private record Line(long at, String text, long[] words) {}

    public record View(String text, long start, long end, long[] words) {}

    private static final String BASE = "https://lrclib.net/api/";
    private static final String AGENT = "System22-Mod/" + System22.VERSION + " (https://github.com/22yrs/System22)";
    private static final Pattern STAMP = Pattern.compile("\\[(\\d+):(\\d{1,2})(?:[.:](\\d{1,3}))?]");
    private static final Pattern WORD = Pattern.compile("<(\\d+):(\\d{1,2})(?:[.:](\\d{1,3}))?>");
    private static final List<Line> NONE = List.of();
    private static final Map<String, List<Line>> CACHE = new LinkedHashMap<>(32, 0.75f, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, List<Line>> e) { return size() > 40; }
    };

    private static final long RETRY_MS = 15_000;
    private static final Map<String, Boolean> RETRIED = new LinkedHashMap<>(16, 0.75f, false) {
        @Override protected boolean removeEldestEntry(Map.Entry<String, Boolean> e) { return size() > 40; }
    };

    private static String wanted = "", asking = "";
    private static List<Line> lines = NONE;
    private static long retryAt;
    private static String wantTitle, wantArtist, wantAlbum;
    private static long wantDur;

    private Lyrics() {}

    public static void want(String title, String artist, String album, long durMs) {
        if (wantTitle != null && wantTitle.equals(title) && Objects.equals(wantArtist, artist)
                && Objects.equals(wantAlbum, album) && wantDur == durMs) return;
        wantTitle = title;
        wantArtist = artist;
        wantAlbum = album;
        wantDur = durMs;
        String key = title + '\n' + artist + '\n' + album + '\n' + Math.round(durMs / 1000.0);
        if (key.equals(wanted)) return;
        wanted = key;
        List<Line> hit = CACHE.get(key);
        lines = hit != null ? hit : NONE;
        if (hit == null) fetch(key, title, artist, album, durMs);
    }

    public static void clear() {
        wanted = "";
        lines = NONE;
        wantTitle = null;
    }

    public static boolean has() { return !lines.isEmpty(); }

    public static long firstAt() { List<Line> l = lines; return l.isEmpty() ? 0 : l.get(0).at; }

    public static View at(long posMs) {
        List<Line> l = lines;
        if (l.isEmpty() || posMs < l.get(0).at) return null;
        int lo = 0, hi = l.size() - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (l.get(mid).at <= posMs) lo = mid; else hi = mid - 1;
        }
        Line ln = l.get(lo);
        long end = lo + 1 < l.size() ? l.get(lo + 1).at : ln.at + 5000;
        return new View(ln.text, ln.at, end, ln.words);
    }

    public static int widest(java.util.function.ToIntFunction<String> width, int cap) {
        int w = 0;
        for (Line ln : lines) {
            w = Math.max(w, width.applyAsInt(ln.text));
            if (w >= cap) break;
        }
        return w;
    }

    private static void fetch(String key, String title, String artist, String album, long durMs) {
        if (key.equals(asking)) return;
        if (System.currentTimeMillis() < retryAt) {
            retry(key, title, artist, album, durMs);
            return;
        }
        asking = key;
        StringBuilder q = new StringBuilder("get?track_name=").append(enc(title)).append("&artist_name=").append(enc(artist));
        if (!album.isEmpty()) q.append("&album_name=").append(enc(album));
        if (durMs > 0) q.append("&duration=").append(Math.round(durMs / 1000.0));
        request(q.toString()).thenCompose(resp -> {
            if (resp.statusCode() == 200) return java.util.concurrent.CompletableFuture.completedFuture(parseOne(resp.body()));
            if (resp.statusCode() != 404) return java.util.concurrent.CompletableFuture.completedFuture(status(resp));
            return request("search?track_name=" + enc(title) + "&artist_name=" + enc(artist)).thenApply(r ->
                    r.statusCode() == 200 ? pick(r.body(), durMs, album) : status(r));
        }).whenComplete((found, err) -> Minecraft.getInstance().execute(() -> {
            if (key.equals(asking)) asking = "";
            if (err != null) {
                ErrorReport.logOnce("E1610", "Notch Lyrics", "Lyrics request failed | " + err);
                retry(key, title, artist, album, durMs);
                return;
            }
            if (found == null) {
                retry(key, title, artist, album, durMs);
                return;
            }
            CACHE.put(key, found);
            if (key.equals(wanted)) lines = found;
        }));
    }

    private static void retry(String key, String title, String artist, String album, long durMs) {
        if (RETRIED.containsKey(key)) {
            ErrorReport.logOnce("E1613", "Notch Lyrics Retry", "Lyrics lookup failed after its one retry, no lyrics for this song");
            return;
        }
        RETRIED.put(key, Boolean.TRUE);
        long wait = Math.max(RETRY_MS, retryAt - System.currentTimeMillis());
        Background.SCHEDULER.schedule(() -> Minecraft.getInstance().execute(() -> ErrorReport.run("E1614", "Notch Lyrics Retry", () -> {
            if (key.equals(wanted) && !CACHE.containsKey(key)) fetch(key, title, artist, album, durMs);
        })), wait, TimeUnit.MILLISECONDS);
    }

    private static java.util.concurrent.CompletableFuture<HttpResponse<String>> request(String path) {
        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + path)).timeout(Duration.ofSeconds(8))
                .header("User-Agent", AGENT).header("Lrclib-Client", AGENT).GET().build();
        return Http.CLIENT.sendAsync(req, HttpResponse.BodyHandlers.ofString());
    }

    private static List<Line> status(HttpResponse<String> r) {
        if (r.statusCode() == 429) {
            long wait = r.headers().firstValueAsLong("Retry-After").orElse(30);
            retryAt = System.currentTimeMillis() + Math.min(300, Math.max(5, wait)) * 1000;
            return null;
        }
        ErrorReport.logOnce("E1610", "Notch Lyrics", "Lyrics request answered " + r.statusCode());
        return null;
    }

    private static List<Line> parseOne(String body) {
        try {
            return lrc(JsonParser.parseString(body).getAsJsonObject());
        } catch (Exception e) {
            ErrorReport.send("E1611", "Notch Lyrics", e);
            return NONE;
        }
    }

    private static List<Line> pick(String body, long durMs, String album) {
        try {
            JsonArray arr = JsonParser.parseString(body).getAsJsonArray();
            JsonObject best = null;
            double bestScore = Double.MAX_VALUE;
            for (JsonElement el : arr) {
                JsonObject o = el.getAsJsonObject();
                if (!o.has("syncedLyrics") || o.get("syncedLyrics").isJsonNull()) continue;
                double gap = durMs > 0 && o.has("duration") && !o.get("duration").isJsonNull()
                        ? o.get("duration").getAsDouble() - durMs / 1000.0 : 0;
                if (gap < -3 || gap > 13) continue;
                boolean sameAlbum = !album.isEmpty() && o.has("albumName") && !o.get("albumName").isJsonNull()
                        && o.get("albumName").getAsString().equalsIgnoreCase(album);
                double score = Math.abs(gap) + (sameAlbum ? 0 : 20);
                if (score < bestScore) { best = o; bestScore = score; }
            }
            return best == null ? NONE : lrc(best);
        } catch (Exception e) {
            ErrorReport.send("E1611", "Notch Lyrics", e);
            return NONE;
        }
    }

    private static List<Line> lrc(JsonObject o) {
        if (o.has("instrumental") && o.get("instrumental").getAsBoolean()) return NONE;
        if (!o.has("syncedLyrics") || o.get("syncedLyrics").isJsonNull()) return NONE;
        List<Line> out = new ArrayList<>();
        for (String raw : o.get("syncedLyrics").getAsString().split("\\r?\\n")) {
            Matcher m = STAMP.matcher(raw);
            int end = 0;
            List<Long> stamps = new ArrayList<>();
            while (m.find() && m.start() == end) {
                stamps.add(stamp(m));
                end = m.end();
            }
            if (stamps.isEmpty()) continue;
            String body = raw.substring(end);
            Matcher w = WORD.matcher(body);
            if (w.find()) {
                List<Long> times = new ArrayList<>();
                StringBuilder text = new StringBuilder();
                long cur = stamps.get(0);
                int from = 0;
                w.reset();
                while (true) {
                    boolean more = w.find();
                    String seg = clean(body.substring(from, more ? w.start() : body.length()));
                    for (String piece : seg.split(" ")) {
                        if (piece.isEmpty()) continue;
                        if (text.length() > 0) text.append(' ');
                        text.append(piece);
                        times.add(cur);
                    }
                    if (!more) break;
                    cur = stamp(w);
                    from = w.end();
                }
                long[] words = times.stream().mapToLong(Long::longValue).toArray();
                for (long at : stamps) out.add(new Line(at, text.toString(), words));
                continue;
            }
            String text = clean(body);
            for (long at : stamps) out.add(new Line(at, text, null));
        }
        out.sort((a, b) -> Long.compare(a.at, b.at));
        return out.isEmpty() ? NONE : List.copyOf(out);
    }

    private static long stamp(Matcher m) {
        String frac = m.group(3) == null ? "0" : m.group(3);
        return Long.parseLong(m.group(1)) * 60_000 + Long.parseLong(m.group(2)) * 1000 + (long) (Double.parseDouble("0." + frac) * 1000);
    }

    private static String clean(String s) {
        StringBuilder b = new StringBuilder(s.length());
        s.trim().codePoints().forEach(c -> {
            if (c == '\u2019' || c == '\u2018') b.append('\'');
            else if (c == '\u201c' || c == '\u201d') b.append('"');
            else if (c == '\u2026') b.append("...");
            else if (c == '\u2014' || c == '\u2013') b.append('-');
            else b.appendCodePoint(c);
        });
        return b.toString();
    }

    private static String enc(String s) { return URLEncoder.encode(s, StandardCharsets.UTF_8); }

    private static final Pattern CURSE = Pattern.compile(
            "(?i)\\b(motherfuck\\w*|fuck\\w*|f\\*ck\\w*|shit\\w*|bullshit|bitch\\w*|niggas?|niggaz|nigger\\w*|pussy|pussies|dick|dicks|cock|cocks|cunt\\w*"
            + "|asshole\\w*|ass|asses|damn|goddamn|hoes?|whores?|sluts?|fag\\w*|bastards?|twats?|wank\\w*|cum|cumming|tits|titties|thot|thots)\\b");

    public static String censor(String s) {
        Matcher m = CURSE.matcher(s);
        if (!m.find()) return s;
        StringBuilder b = new StringBuilder(s);
        do {
            for (int i = m.start() + 1; i < m.end(); i++) if (Character.isLetter(b.charAt(i))) b.setCharAt(i, '*');
        } while (m.find());
        return b.toString();
    }
}
