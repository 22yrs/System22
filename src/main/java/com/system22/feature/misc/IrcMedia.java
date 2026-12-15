/* Tenor/Giphy page links resolved to their og:image GIF is from FishMod by Redfish2471: https://github.com/Redfish247/FishMod */
package com.system22.feature.misc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.platform.NativeImage;
import com.system22.feature.dev.streamchat.GifDecoder;
import com.system22.feature.dungeon.map.MapImageLoader;
import com.system22.mixin.ChatComponentAccessor;
import com.system22.mixin.GuiGraphicsTooltipInvoker;
import com.system22.util.CosmeticTextReplacer;
import com.system22.util.ErrorReport;
import com.system22.util.Http;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.multiplayer.chat.GuiMessage;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;
import org.joml.Vector2i;
import org.joml.Vector2ic;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class IrcMedia {

    public record Media(String tag, String kind, String url, List<String> prev) {}

    private record Spot(int right, int top, int bottom) {}

    private static final class Preview {
        boolean done, gif;
        Identifier[] ids;
        int[] ends;
        MapImageLoader.Frames pending;
        Identifier[] loading;
        int made, base;
        int w, h;
        long bytes;
    }

    private static final int TAG_COLOR = 0x7FB2FF;
    private static final int HINT_COLOR = 0x8C8C92;
    private static final int MAX_TAG = 64;
    private static final int MAX_PREV = 4;
    private static final int MAX_LINKS = 300;
    private static final int MAX_CACHED = 16;
    private static final long CACHE_BYTES = 96L << 20;
    private static final long FRAME_BUDGET = 24L << 20;
    private static final int MAX_DOWNLOAD = 8 << 20;
    private static final int MAX_REDIRECTS = 2;
    private static final int UPLOADS_PER_FRAME = 4;
    private static final int BOX_W = 336;
    private static final int BOX_H = 252;
    private static final int GIF_W = 224;
    private static final int GIF_H = 168;
    private static final Pattern HOST = Pattern.compile(
        "^(cdn\\.discordapp\\.com|media\\.discordapp\\.net|images-ext-\\d+\\.discordapp\\.net|media\\d*\\.tenor\\.com|c\\.tenor\\.com|media\\d*\\.giphy\\.com|i\\.giphy\\.com)$");

    private static final Pattern PAGE_HOST = Pattern.compile("^(?:www\\.)?(tenor|giphy)\\.com$");
    private static final Pattern OG_IMAGE_A = Pattern.compile("<meta[^>]+property=[\"']og:image[\"'][^>]+content=[\"']([^\"']+)[\"']", Pattern.CASE_INSENSITIVE);
    private static final Pattern OG_IMAGE_B = Pattern.compile("<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+property=[\"']og:image[\"']", Pattern.CASE_INSENSITIVE);

    private static final HttpClient CLIENT = HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(8))
        .followRedirects(HttpClient.Redirect.NEVER)
        .build();

    private static final ExecutorService POOL = new ThreadPoolExecutor(0, 2, 30L, TimeUnit.SECONDS, new LinkedBlockingQueue<>(), r -> {
        Thread t = new Thread(r, "System22-IrcMedia");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });

    private static final Map<String, Media> LINKS = new LinkedHashMap<>(64, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Media> e) {
            return size() > MAX_LINKS;
        }
    };
    private static final LinkedHashMap<String, Preview> CACHE = new LinkedHashMap<>(16, 0.75f, true);
    private static int counter;

    private IrcMedia() {}

    static List<Media> parse(JsonElement el) {
        if (el == null || !el.isJsonArray()) return List.of();
        List<Media> out = new ArrayList<>();
        for (JsonElement e : el.getAsJsonArray()) {
            if (!e.isJsonObject()) continue;
            JsonObject o = e.getAsJsonObject();
            String tag = string(o.get("tag"));
            if (tag == null || tag.isEmpty() || tag.length() > MAX_TAG) continue;
            String url = string(o.get("url"));
            if (url != null && uri(url) == null) url = null;
            List<String> prev = new ArrayList<>();
            JsonElement p = o.get("prev");
            if (p != null && p.isJsonArray()) {
                for (JsonElement x : p.getAsJsonArray()) {
                    String s = string(x);
                    if (s != null && allowed(s) && prev.size() < MAX_PREV) prev.add(s);
                }
            }
            String kind = string(o.get("kind"));
            out.add(new Media(tag, kind == null ? "file" : kind, url, List.copyOf(prev)));
        }
        return out;
    }

    static MutableComponent tag(Media m, String shown) {
        String label = label(m.kind());
        Style style = Style.EMPTY.withColor(TAG_COLOR);
        URI uri = m.url() == null ? null : uri(m.url());
        if (uri != null) {
            LINKS.put(uri.toString(), m);
            style = style.withClickEvent(new ClickEvent.OpenUrl(uri))
                .withHoverEvent(new HoverEvent.ShowText(Component.literal(label).append(Component.literal("\nClick to open").withColor(HINT_COLOR))));
        } else {
            style = style.withHoverEvent(new HoverEvent.ShowText(Component.literal(label)));
        }
        return Component.literal(shown).withStyle(style);
    }

    public static boolean hasMedia(Component c) {
        if (c.getStyle().getClickEvent() instanceof ClickEvent.OpenUrl open && LINKS.containsKey(open.uri().toString())) return true;
        for (Component s : c.getSiblings()) if (hasMedia(s)) return true;
        return false;
    }

    public static boolean hover(GuiGraphicsExtractor g, Font font, Style style, int x, int y) {
        if (style == null || !(style.getClickEvent() instanceof ClickEvent.OpenUrl open)) return false;
        Media m = LINKS.get(open.uri().toString());
        if (m == null || m.prev().isEmpty() && !page(m.url())) return false;
        Preview p = preview(m);
        if (p.pending != null) pump(p);
        List<ClientTooltipComponent> lines = new ArrayList<>();
        Spot spot = spot(font, open.uri().toString(), g.guiHeight(), x, y);
        if (p.ids != null) lines.add(new Image(p, spot, g.guiWidth(), g.guiHeight()));
        else lines.add(line(Component.literal(p.done ? "No preview" : "Loading...").withColor(0xD4D4DA)));
        ((GuiGraphicsTooltipInvoker) (Object) g).system22$tooltip(font, lines, x, y, (sw, sh, mx, my, w, h) -> place(sw, sh, spot, w, h), null, false);
        return true;
    }

    private static Spot spot(Font font, String uri, int sh, int mx, int my) {
        Minecraft mc = Minecraft.getInstance();
        double s = mc.options.chatScale().get();
        if (s <= 0) s = 1;
        int lineH = Math.max(1, (int) (9 * (mc.options.chatLineSpacing().get() + 1)));
        int bottom = (int) Math.floor((sh - 40) / s);
        int slot = Math.max(0, (int) Math.floor((bottom - my / s) / lineH));
        int lineTop = (int) Math.floor((bottom - (slot + 1) * lineH) * s);
        int lineBottom = (int) Math.ceil((bottom - slot * lineH) * s);
        int right = mx + 8;
        var chat = (ChatComponentAccessor) mc.gui.hud.getChat();
        int i = chat.getChatScrollbarPos() + slot;
        List<GuiMessage.Line> trimmed = chat.getTrimmedMessages();
        if (i < trimmed.size()) {
            float end = tagEnd(font, trimmed.get(i).content(), uri);
            if (end >= 0) right = (int) Math.ceil((4 + end) * s);
        }
        return new Spot(right, lineTop, lineBottom);
    }

    private static float tagEnd(Font font, FormattedCharSequence seq, String uri) {
        float[] at = {0, -1};
        CosmeticTextReplacer.handleCharSequence(seq).accept((idx, st, cp) -> {
            at[0] += font.getSplitter().stringWidth(FormattedCharSequence.codepoint(cp, st));
            if (st.getClickEvent() instanceof ClickEvent.OpenUrl u && u.uri().toString().equals(uri)) at[1] = at[0];
            return true;
        });
        return at[1];
    }

    private static Vector2ic place(int sw, int sh, Spot s, int w, int h) {
        if (s.right + 6 + w + 4 > sw) return new Vector2i(Math.max(sw - w - 4, 4), Math.max(s.top - h - 4, 4));
        return new Vector2i(s.right + 6, Math.max(Math.min(s.bottom - h - 3, sh - h - 4), 4));
    }

    private static ClientTooltipComponent line(Component c) {
        return ClientTooltipComponent.create(c.getVisualOrderText());
    }

    private static String label(String kind) {
        return switch (kind == null ? "" : kind) {
            case "gif" -> "GIF";
            case "image" -> "Image";
            case "video" -> "Video";
            case "sticker" -> "Sticker";
            default -> "File";
        };
    }

    private static Preview preview(Media m) {
        String key = m.prev().isEmpty() ? m.url() : m.prev().get(0);
        Preview p = CACHE.get(key);
        if (p != null) return p;
        Preview fresh = new Preview();
        CACHE.put(key, fresh);
        trim();
        List<String> urls = new ArrayList<>(m.prev());
        if (page(m.url())) urls.add(m.url());
        POOL.execute(() -> load(key, fresh, urls));
        return fresh;
    }

    private static void load(String key, Preview p, List<String> urls) {
        for (String url : urls) {
            try {
                byte[] b = page(url) ? fromPage(url) : download(url);
                if (b == null) continue;
                MapImageLoader.Frames f = frames(b);
                if (f.images().isEmpty()) continue;
                p.gif = gif(b);
                Minecraft.getInstance().execute(() -> upload(key, p, f));
                return;
            } catch (IOException ignored) {
            } catch (Throwable t) {
                ErrorReport.send("E1929", "IRC Media Load", t);
            }
        }
        Minecraft.getInstance().execute(() -> p.done = true);
    }

    private static boolean gif(byte[] b) {
        return b.length > 3 && b[0] == 'G' && b[1] == 'I' && b[2] == 'F';
    }

    private static MapImageLoader.Frames frames(byte[] b) throws IOException {
        int scale = Minecraft.getInstance().getWindow().getGuiScale();
        boolean gif = gif(b);
        if (gif) {
            try {
                GifDecoder.Result r = GifDecoder.decode(b, GIF_W * Math.min(scale, 2), GIF_H * Math.min(scale, 2), FRAME_BUDGET);
                if (r != null && !r.frames().isEmpty()) {
                    int[] ms = new int[r.delaysMs().size()];
                    for (int i = 0; i < ms.length; i++) ms[i] = r.delaysMs().get(i);
                    return new MapImageLoader.Frames(r.width(), r.height(), r.frames(), ms);
                }
            } catch (Exception ignored) {
            }
        }
        MapImageLoader.Frames f = MapImageLoader.decode(b, FRAME_BUDGET);
        List<NativeImage> small = new ArrayList<>();
        for (NativeImage img : f.images()) small.add(GifDecoder.shrink(img, (gif ? GIF_W : BOX_W) * scale, (gif ? GIF_H : BOX_H) * scale));
        return new MapImageLoader.Frames(small.get(0).getWidth(), small.get(0).getHeight(), small, f.delays());
    }

    private static boolean page(String url) {
        URI u = url == null ? null : uri(url);
        if (u == null) return false;
        java.util.regex.Matcher h = PAGE_HOST.matcher(u.getHost().toLowerCase(Locale.ROOT));
        String path = u.getPath() == null ? "" : u.getPath();
        return h.matches() && path.startsWith(h.group(1).equals("tenor") ? "/view/" : "/gifs/");
    }

    private static byte[] fromPage(String url) throws IOException, InterruptedException {
        byte[] html = download(url);
        if (html == null) return null;
        String s = new String(html, java.nio.charset.StandardCharsets.UTF_8);
        java.util.regex.Matcher m = OG_IMAGE_A.matcher(s);
        if (!m.find()) {
            m = OG_IMAGE_B.matcher(s);
            if (!m.find()) return null;
        }
        String img = m.group(1).replace("&amp;", "&");
        return allowed(img) ? download(img) : null;
    }

    private static byte[] download(String url) throws IOException, InterruptedException {
        String at = url;
        for (int hop = 0; hop <= MAX_REDIRECTS; hop++) {
            URI u = uri(at);
            if (u == null || !allowed(at) && !page(at)) return null;
            HttpRequest req = HttpRequest.newBuilder(u).timeout(Duration.ofSeconds(10)).header("User-Agent", Http.USER_AGENT).GET().build();
            HttpResponse<InputStream> res = CLIENT.send(req, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream in = res.body()) {
                int code = res.statusCode();
                if (code >= 300 && code < 400) {
                    String next = res.headers().firstValue("location").orElse(null);
                    if (next == null) return null;
                    at = u.resolve(next).toString();
                    continue;
                }
                if (code != 200 || res.headers().firstValueAsLong("content-length").orElse(0L) > MAX_DOWNLOAD) return null;
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[16384];
                for (int n; (n = in.read(buf)) > 0; ) {
                    if (out.size() + n > MAX_DOWNLOAD) return null;
                    out.write(buf, 0, n);
                }
                return out.size() == 0 ? null : out.toByteArray();
            }
        }
        return null;
    }

    private static void upload(String key, Preview p, MapImageLoader.Frames f) {
        if (CACHE.get(key) != p) {
            for (NativeImage img : f.images()) img.close();
            return;
        }
        int n = f.images().size();
        p.pending = f;
        p.ids = null;
        p.base = counter++;
        p.made = 0;
        p.ends = new int[n];
        p.w = f.w();
        p.h = f.h();
        p.bytes = 4L * f.w() * f.h() * n;
        trim();
    }

    private static void pump(Preview p) {
        MapImageLoader.Frames f = p.pending;
        var textures = Minecraft.getInstance().getTextureManager();
        int n = f.images().size();
        Identifier[] ids = p.loading == null ? new Identifier[n] : p.loading;
        try {
            for (int done = 0; done < UPLOADS_PER_FRAME && p.made < n; done++) {
                int i = p.made;
                Identifier id = Identifier.fromNamespaceAndPath("system22", "irc_media/" + p.base + "_" + i);
                textures.register(id, new DynamicTexture(id::toString, f.images().get(i)));
                ids[i] = id;
                p.made = i + 1;
                p.ends[i] = (i == 0 ? 0 : p.ends[i - 1]) + Math.max(20, f.delays()[i]);
            }
        } catch (Throwable t) {
            ErrorReport.send("E1930", "IRC Media Upload", t);
            for (int i = 0; i < p.made; i++) textures.release(ids[i]);
            for (int i = p.made; i < n; i++) f.images().get(i).close();
            p.pending = null;
            p.loading = null;
            p.ids = null;
            p.bytes = 0;
            p.done = true;
            return;
        }
        if (p.made < n) {
            p.loading = ids;
            return;
        }
        p.pending = null;
        p.loading = null;
        p.ids = ids;
        p.done = true;
    }

    private static void trim() {
        long total = 0;
        for (Preview p : CACHE.values()) total += p.bytes;
        Iterator<Preview> it = CACHE.values().iterator();
        while (CACHE.size() > 1 && (CACHE.size() > MAX_CACHED || total > CACHE_BYTES) && it.hasNext()) {
            Preview old = it.next();
            it.remove();
            total -= old.bytes;
            release(old);
        }
    }

    private static void release(Preview p) {
        var textures = Minecraft.getInstance().getTextureManager();
        if (p.loading != null) for (int i = 0; i < p.made; i++) textures.release(p.loading[i]);
        if (p.pending != null) for (int i = p.made; i < p.pending.images().size(); i++) p.pending.images().get(i).close();
        p.pending = null;
        p.loading = null;
        if (p.ids == null) return;
        for (Identifier id : p.ids) textures.release(id);
        p.ids = null;
    }

    private static boolean allowed(String url) {
        URI u = uri(url);
        return u != null && u.getHost() != null && HOST.matcher(u.getHost().toLowerCase(Locale.ROOT)).matches();
    }

    private static URI uri(String s) {
        try {
            URI u = new URI(s);
            return "https".equalsIgnoreCase(u.getScheme()) && u.getHost() != null ? u : null;
        } catch (Exception e) {
            return null;
        }
    }

    private static String string(JsonElement e) {
        return e != null && e.isJsonPrimitive() ? e.getAsString() : null;
    }

    private static final class Image implements ClientTooltipComponent {
        private final Preview p;
        private final int w, h;

        Image(Preview p, Spot s, int sw, int sh) {
            this.p = p;
            double k = Math.min(1.0, Math.min((p.gif ? GIF_W : BOX_W) / (double) p.w, (p.gif ? GIF_H : BOX_H) / (double) p.h));
            double beside = Math.min((sw - s.right - 10) / (double) p.w, (sh - 8) / (double) p.h);
            double above = Math.min((sw - 8) / (double) p.w, (s.top - 8) / (double) p.h);
            k = Math.min(k, Math.max(beside, above));
            this.w = Math.max(1, (int) Math.round(p.w * k));
            this.h = Math.max(1, (int) Math.round(p.h * k));
        }

        @Override
        public int getHeight(Font font) {
            return h + 2;
        }

        @Override
        public int getWidth(Font font) {
            return w;
        }

        @Override
        public void extractImage(Font font, int x, int y, int width, int height, GuiGraphicsExtractor g) {
            Identifier[] ids = p.ids;
            if (ids == null) return;
            Identifier id = ids[0];
            int total = p.ends[p.ends.length - 1];
            if (ids.length > 1 && total > 0) {
                long t = Util.getMillis() % total;
                int i = 0;
                while (i < ids.length - 1 && p.ends[i] <= t) i++;
                id = ids[i];
            }
            g.blit(RenderPipelines.GUI_TEXTURED, id, x, y, 0f, 0f, w, h, w, h);
        }
    }
}
