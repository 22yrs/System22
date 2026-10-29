package com.system22.feature.misc;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.Blaze3D;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.system22.data.DataStore;
import com.system22.gui.ui.Theme;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import com.system22.util.SmoothShapes;
import com.system22.util.Warn;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import com.system22.gui.HudEditScreen;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.function.BooleanSupplier;

public class NowPlaying {

    private record Track(String title, String artist, boolean playing, long pos, long dur, long at, String cover) {
        long position(long now) {
            long p = playing ? pos + Math.max(0, now - at) : pos;
            return dur > 0 ? Math.min(p, dur) : p;
        }
    }

    private record Layout(float x, float y, float s, float w, float h, float artX, float artY, float art, float textX,
                          float bx0, float bx1, float barY, float ctrlY, float gap, float side, float k) {
        float pad() { return artX; }
    }

    private static final float W = 182, H = 81, R = 11, ART = 28, ART_XY = 7, TEXT_X = 42;
    private static final float CW = 115, CH = 18, EW = 186, EH = 90, I_PAD = 14, I_ART = 26;
    private static final float CARD_ROUND = 0.12f, ISLAND_ROUND = 0.25f, TIME_L = 0.056f, TIME_R = 0.943f;
    private static final float CARD_RIGHT = 161.5f, CARD_TOP = 3.5f, M_SPEED = 14, M_GAP = 24, M_FADE = 12;
    private static final double M_PAUSE = 5;
    private static final float VH = 24, V_GAP = 4, VX0 = 24, VX_R = 26;
    private static final class ArtSlot {
        final Identifier id;
        final float round;
        int px = -1;

        ArtSlot(String path, float round) {
            this.id = Identifier.fromNamespaceAndPath("system22", path);
            this.round = round;
        }
    }

    private static final ArtSlot CARD_ART = new ArtSlot("nowplaying/art_card", CARD_ROUND);
    private static final ArtSlot ISLAND_ART = new ArtSlot("nowplaying/art_island", ISLAND_ROUND);
    private static final ArtSlot SMALL_ART = new ArtSlot("nowplaying/art_island_small", ISLAND_ROUND);

    private static volatile Track track;
    private static volatile Process proc;
    private static Writer cmd;
    private static Path artFile;
    private static long nextStart;
    private static volatile int deadStarts;
    private static final int MAX_DEAD_STARTS = 3;
    private static String loadedCover = "";
    private static boolean hasArt;
    private static NativeImage source;
    private static long remotePos = -1, remoteAt = -1;
    private static int tint = 0xFFFFFFFF;

    private static float expand, wave;
    private static long lastFrame;
    private static final float[] PHASE = new float[6];
    private static boolean scrubbing;
    private static float scrub;
    private static int pressed = -1;
    private static volatile int volume = -1;
    private static int remoteVol = -1, sentVol = -1;
    private static long sentAt;
    private static volatile boolean volDrag;
    private static boolean volOpen, volReported;
    private static final Marquee TITLE = new Marquee(), ARTIST = new Marquee();

    public static void register() {
        for (int i = 0; i < PHASE.length; i++) PHASE[i] = (float) (Math.random() * Math.PI * 2);
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "now_playing"), ErrorReport.hud("E771", "Spotify Player HUD", (g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!interactiveScreen(mc.gui.screen()) && !(mc.gui.screen() instanceof HudEditScreen)) draw(g, mc, false);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E739", "Spotify Player", client -> tick()));
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!interactiveScreen(screen)) return;
            ScreenEvents.afterBackground(screen).register((s, g, mx, my, delta) -> ErrorReport.run("E772", "Spotify Player Screen", () -> draw(g, mc, true)));
            ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !controls(() -> click(e.x(), e.y(), e.button())));
            ScreenMouseEvents.allowMouseDrag(screen).register((s, e, dx, dy) -> !controls(() -> drag(e.x())));
            ScreenMouseEvents.allowMouseRelease(screen).register((s, e) -> !controls(NowPlaying::release));
        });
    }

    private static boolean controls(BooleanSupplier handler) {
        try { return handler.getAsBoolean(); } catch (Throwable t) { ErrorReport.send("E773", "Spotify Player Controls", t); return false; }
    }

    private static boolean interactiveScreen(Screen s) {
        return s instanceof ChatScreen || s instanceof AbstractContainerScreen;
    }

    private static void draw(GuiGraphicsExtractor g, Minecraft mc, boolean live) {
        if (!DataStore.settings.nowPlaying || mc.gui.hud.isHidden()) return;
        Track t = track;
        if (t == null) return;
        if (island()) renderIsland(g, mc, t, live);
        else renderCard(g, mc, t, live);
    }

    private static void tick() {
        boolean want = DataStore.settings.nowPlaying && Util.getPlatform() == Util.OS.WINDOWS;
        Process p = proc;
        if (want == (p != null && p.isAlive())) return;
        if (!want) {
            stop();
            nextStart = 0;
            deadStarts = 0;
            return;
        }
        long now = System.currentTimeMillis();
        if (now < nextStart || deadStarts >= MAX_DEAD_STARTS) return;
        nextStart = now + 10_000;
        start();
    }

    private static void start() {
        stop();
        try {
            Path dir = Path.of(System.getProperty("java.io.tmpdir"));
            long pid = ProcessHandle.current().pid();
            cleanTemp(dir);
            Path script = dir.resolve("system22-nowplaying-" + pid + ".ps1");
            artFile = dir.resolve("system22-nowplaying-" + pid + ".png");
            try (InputStream in = NowPlaying.class.getClassLoader().getResourceAsStream("assets/system22/nowplaying.ps1")) {
                Files.copy(in, script, StandardCopyOption.REPLACE_EXISTING);
            }
            script.toFile().deleteOnExit();
            artFile.toFile().deleteOnExit();
            Path ps = Path.of(System.getenv().getOrDefault("SystemRoot", "C:\\Windows"), "System32", "WindowsPowerShell", "v1.0", "powershell.exe");
            Process p = new ProcessBuilder(Files.exists(ps) ? ps.toString() : "powershell.exe", "-NoProfile", "-NonInteractive", "-ExecutionPolicy", "Bypass",
                    "-File", script.toString(), artFile.toString())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            cmd = new OutputStreamWriter(p.getOutputStream(), StandardCharsets.UTF_8);
            proc = p;
            Thread reader = new Thread(() -> read(p), "System22 Now Playing");
            reader.setDaemon(true);
            reader.start();
        } catch (Exception e) {
            ErrorReport.send("E407", "Spotify Player", e);
        }
    }

    private static void cleanTemp(Path dir) {
        try (var files = Files.newDirectoryStream(dir, "system22-nowplaying-*")) {
            for (Path f : files) {
                String n = f.getFileName().toString();
                int dot = n.lastIndexOf('.'), start = "system22-nowplaying-".length();
                if (dot <= start) continue;
                String id = n.substring(start, dot);
                if (!id.chars().allMatch(Character::isDigit)) continue;
                if (ProcessHandle.of(Long.parseLong(id)).isEmpty()) Files.deleteIfExists(f);
            }
        } catch (Exception e) {
            Warn.once("NowPlaying#clean", e);
        }
    }

    private static void stop() {
        Process p = proc;
        proc = null;
        track = null;
        if (p != null) p.destroy();
    }

    private static void read(Process p) {
        boolean any = false;
        try (BufferedReader in = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) {
                if (proc != p) return;
                any = true;
                try {
                    accept(line);
                } catch (Exception e) {
                    ErrorReport.send("E1604", "Spotify Player Track Data", e);
                }
            }
        } catch (Exception e) {
            Warn.once("NowPlaying#read", e);
        }
        if (proc != p) return;
        track = null;
        deadStarts = any ? 0 : deadStarts + 1;
        if (deadStarts == MAX_DEAD_STARTS)
            ErrorReport.send("E433", "Spotify Player", new IllegalStateException("Media bridge failed to start "
                    + MAX_DEAD_STARTS + " times in a row, stopped retrying | Turn Spotify Player off and on to try again"));
        if (!any) {
            try {
                p.waitFor(2, java.util.concurrent.TimeUnit.SECONDS);
                String code = p.isAlive() ? "running" : String.valueOf(p.exitValue());
                ErrorReport.send("E409", "Spotify Player", new IllegalStateException("Media bridge stopped before sending anything | Exit code " + code));
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static void accept(String line) {
        if (!line.isEmpty() && line.charAt(0) == 0xFEFF) line = line.substring(1);
        JsonObject o = JsonParser.parseString(line).getAsJsonObject();
        String title = o.has("title") ? ChatFormatting.stripFormatting(o.get("title").getAsString()) : "";
        if (title.isEmpty()) {
            track = null;
            return;
        }
        long pos = o.get("pos").getAsLong(), at = o.get("at").getAsLong(), now = System.currentTimeMillis();
        boolean playing = o.get("playing").getAsBoolean();
        int v = o.has("vol") ? o.get("vol").getAsInt() : -1;
        if (v == -2 && !volReported) {
            volReported = true;
            ErrorReport.send("E421", "Spotify Player Volume", new IllegalStateException("Volume control couldn't load"));
        }
        if (v != remoteVol) {
            remoteVol = v;
            if (!volDrag && (v == sentVol || now - sentAt > 1000)) volume = v;
        }
        Track old = track;
        boolean stale = old != null && old.title.equals(title) && pos == remotePos && at == remoteAt;
        remotePos = pos;
        remoteAt = at;
        Track t = new Track(title, ChatFormatting.stripFormatting(o.get("artist").getAsString()), playing,
                stale ? old.position(now) : pos, o.get("dur").getAsLong(), stale ? now : at, o.get("cover").getAsString());
        if (!t.cover.equals(loadedCover)) loadArt(t.cover);
        track = t;
    }

    private static void loadArt(String cover) {
        loadedCover = cover;
        byte[] bytes;
        try {
            bytes = cover.isEmpty() ? null : Files.readAllBytes(artFile);
        } catch (Exception e) {
            bytes = null;
        }
        byte[] b = bytes;
        Minecraft.getInstance().execute(() -> {
            if (b == null) {
                hasArt = false;
                tint = 0xFFFFFFFF;
                return;
            }
            try {
                NativeImage src = NativeImage.read(b);
                tint = tintOf(src);
                if (source != null) source.close();
                source = src;
                CARD_ART.px = ISLAND_ART.px = SMALL_ART.px = -1;
                hasArt = true;
            } catch (Exception e) {
                ErrorReport.send("E408", "Spotify Player Album Art", e);
            }
        });
    }

    private static void texture(Identifier id, NativeImage img) {
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, img) {{
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }});
    }

    private static NativeImage resample(NativeImage src, int n) {
        int sw = src.getWidth(), sh = src.getHeight();
        float fx = sw / (float) n, fy = sh / (float) n;
        NativeImage out = new NativeImage(n, n, false);
        for (int dy = 0; dy < n; dy++) {
            float y0 = dy * fy, y1 = y0 + fy;
            for (int dx = 0; dx < n; dx++) {
                float x0 = dx * fx, x1 = x0 + fx;
                double r = 0, gr = 0, b = 0, sum = 0;
                for (int sy = (int) y0; sy < Math.min(sh, (int) Math.ceil(y1)); sy++) {
                    float wy = Math.min(y1, sy + 1) - Math.max(y0, sy);
                    for (int sx = (int) x0; sx < Math.min(sw, (int) Math.ceil(x1)); sx++) {
                        float w = (Math.min(x1, sx + 1) - Math.max(x0, sx)) * wy;
                        int c = src.getPixel(sx, sy);
                        r += (c >> 16 & 0xFF) * w; gr += (c >> 8 & 0xFF) * w; b += (c & 0xFF) * w; sum += w;
                    }
                }
                out.setPixel(dx, dy, 0xFF000000 | (int) Math.round(r / sum) << 16 | (int) Math.round(gr / sum) << 8 | (int) Math.round(b / sum));
            }
        }
        return out;
    }

    private static int tintOf(NativeImage img) {
        long r = 0, gr = 0, b = 0, n = 0;
        for (int y = 0; y < img.getHeight(); y += 4) {
            for (int x = 0; x < img.getWidth(); x += 4) {
                int c = img.getPixel(x, y);
                r += c >> 16 & 0xFF; gr += c >> 8 & 0xFF; b += c & 0xFF; n++;
            }
        }
        float[] hsb = java.awt.Color.RGBtoHSB((int) (r / n), (int) (gr / n), (int) (b / n), null);
        return 0xFF000000 | java.awt.Color.HSBtoRGB(hsb[0], Math.min(hsb[1] * 1.4f, 0.85f), Math.max(hsb[2], 0.9f)) & 0xFFFFFF;
    }

    private static void round(NativeImage img, float r) {
        int w = img.getWidth(), h = img.getHeight();
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                float dx = Math.max(0, Math.max(r - x - 0.5f, x + 0.5f - (w - r)));
                float dy = Math.max(0, Math.max(r - y - 0.5f, y + 0.5f - (h - r)));
                if (dx == 0 || dy == 0) continue;
                float a = clamp01(r - (float) Math.sqrt(dx * dx + dy * dy) + 0.5f);
                int c = img.getPixel(x, y);
                img.setPixel(x, y, Math.round((c >>> 24) * a) << 24 | c & 0xFFFFFF);
            }
        }
    }

    private static void send(String line) {
        Writer w = cmd;
        if (w == null || proc == null) return;
        try {
            w.write(line + "\n");
            w.flush();
        } catch (Exception e) {
            ErrorReport.send("E1605", "Spotify Player Command", e);
        }
    }

    private static void toggle() {
        Track t = track;
        if (t == null) return;
        long now = System.currentTimeMillis();
        track = new Track(t.title, t.artist, !t.playing, t.position(now), t.dur, now, t.cover);
        send("toggle");
    }

    private static boolean island() { return DataStore.settings.nowPlayingStyle == 1; }

    private static int guiScale() { return Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale())); }

    private static float scale(DataStore.HudPos p) {
        int gs = guiScale();
        return Math.max(1, Math.round(GuiUtil.clampScale(p.scale) * gs)) / (float) gs;
    }

    public static float cardScale() { return scale(DataStore.nowPlayingCardHud); }
    public static float islandScale() { return scale(DataStore.nowPlayingIslandHud); }

    private static float snap(float v) {
        int gs = guiScale();
        return Math.round(v * gs) / (float) gs;
    }

    private static float snap(float v, float ppu) { return Math.round(v * ppu) / ppu; }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(v, Math.max(lo, hi))); }

    public static float cardX(Minecraft mc) {
        DataStore.HudPos p = DataStore.nowPlayingCardHud;
        float w = W * scale(p), gw = mc.getWindow().getGuiScaledWidth();
        return snap(clamp(p.x < 0 ? gw - w - CARD_RIGHT : p.x, 0, gw - w));
    }

    public static float cardY(Minecraft mc) {
        DataStore.HudPos p = DataStore.nowPlayingCardHud;
        return snap(clamp(p.y < 0 ? CARD_TOP : p.y, 0, mc.getWindow().getGuiScaledHeight() - H * scale(p)));
    }

    public static float islandX(Minecraft mc) {
        DataStore.HudPos p = DataStore.nowPlayingIslandHud;
        float gw = mc.getWindow().getGuiScaledWidth(), half = CW * scale(p) / 2f;
        return snap(clamp(p.x < 0 ? gw / 2f : p.x, half, gw - half));
    }

    public static float islandY(Minecraft mc) {
        DataStore.HudPos p = DataStore.nowPlayingIslandHud;
        return snap(clamp(p.y < 0 ? 4 : p.y, 0, mc.getWindow().getGuiScaledHeight() - CH * scale(p)));
    }

    public static int cardWidth() { return (int) W; }
    public static int cardHeight() { return (int) H; }
    public static int islandWidth() { return (int) CW; }
    public static int islandHeight() { return (int) CH; }

    private static Track preview() {
        Track t = track;
        return t != null ? t : new Track("Not Playing", "", false, 0, 0, 0, "");
    }

    public static void renderCardForEdit(GuiGraphicsExtractor g, Minecraft mc) { renderCard(g, mc, preview(), false); }

    public static void renderIslandForEdit(GuiGraphicsExtractor g, Minecraft mc) { renderIsland(g, mc, preview(), false); }

    private static float small(Minecraft mc, float s) {
        float total = (float) mc.getWindow().getGuiScale() * s;
        return Math.max(1, (int) Math.ceil(0.67f * total - 0.01f)) / total;
    }

    private static Layout layout(Minecraft mc) { return layout(mc, island()); }

    private static Layout layout(Minecraft mc, boolean isl) {
        if (isl) {
            float s = scale(DataStore.nowPlayingIslandHud), slot = mc.font.width(slotText()) * small(mc, s);
            float ppu = guiScale() * s;
            return new Layout(snap(islandX(mc) - EW * s / 2f), islandY(mc), s, EW, EH, I_PAD, I_PAD, I_ART, I_PAD + I_ART + 8,
                    snap(I_PAD + slot + 6, ppu), snap(EW - I_PAD - slot - 6, ppu), 58, 76, 44, 0.405f * EW, 0.85f);
        }
        float s = scale(DataStore.nowPlayingCardHud), slot = mc.font.width(slotText()) * small(mc, s);
        float ppu = guiScale() * s;
        return new Layout(cardX(mc), cardY(mc), s, W, H, ART_XY, ART_XY, ART, TEXT_X,
                snap(TIME_L * W + slot + 5, ppu), snap(TIME_R * W - slot - 5, ppu), 44, 64, 0.205f * W, 0.405f * W, 1f);
    }

    private static String slotText() {
        Track t = track;
        return t != null && t.dur >= 3_600_000 ? "-0:00:00" : "-00:00";
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static float clamp01(float v) { return v < 0 ? 0 : Math.min(v, 1); }

    private static int alpha(int c, float a) { return Math.round((c >>> 24) * a) << 24 | c & 0xFFFFFF; }

    private static int textColor(int c, float a) { return Math.max(4, Math.round((c >>> 24) * a)) << 24 | c & 0xFFFFFF; }

    private static double[] mouse(Minecraft mc, Layout l) {
        return new double[]{(mc.mouseHandler.getScaledXPos(mc.getWindow()) - l.x) / l.s, (mc.mouseHandler.getScaledYPos(mc.getWindow()) - l.y) / l.s};
    }

    private static boolean onBar(Layout l, Track t, double mx, double my) {
        return t.dur > 0 && mx >= l.bx0 - 2 && mx <= l.bx1 + 2 && Math.abs(my - l.barY) <= 5;
    }

    private static boolean onArt(Layout l, double mx, double my) {
        return mx >= l.artX && mx <= l.artX + l.art && my >= l.artY && my <= l.artY + l.art;
    }

    private static int control(Layout l, double mx, double my) {
        float cx = l.w / 2f;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(mx - (cx + (i - 1) * l.gap)) <= 15 * l.k && Math.abs(my - l.ctrlY) <= 15 * l.k) return i;
        }
        if (l.side > 0 && Math.abs(my - l.ctrlY) <= 10 && Math.abs(mx - (cx + l.side)) <= 10) return 3;
        return -1;
    }

    private static float controlX(Layout l, int i) {
        return l.w / 2f + (i < 3 ? (i - 1) * l.gap : l.side);
    }

    private static int body(Theme T) {
        return T.light && T.main >>> 24 < 0xD0 ? 0xD0000000 | T.main & 0xFFFFFF : T.main;
    }

    private static void glass(GuiGraphicsExtractor g, Theme T, float w, float h, float r) {
        SmoothShapes.halo(g, 0, 0, w, h, r, 0.75f, T.light ? 0x14000000 : 0x33000000);
        SmoothShapes.rect(g, 0, 0, w, h, r, body(T));
        if (T.sheen != 0) {
            SmoothShapes.gradient(g, 0, 0, w, h, r, T.sheen, T.sheen & 0x00FFFFFF, false, 0.42f);
            SmoothShapes.gradient(g, 0, 0, w, h, r, Theme.alpha(T.sheen, 0.45f), T.sheen & 0x00FFFFFF, true, 0.4f);
        }
        SmoothShapes.stroke(g, 0, 0, w, h, r, 0.5f, T.borderTop, T.border, 0.5f);
    }

    private static void renderCard(GuiGraphicsExtractor g, Minecraft mc, Track t, boolean live) {
        Theme T = Theme.current();
        Layout l = layout(mc, false);
        double[] m = live ? mouse(mc, l) : new double[]{-1, -1};
        if (!live) { scrubbing = volOpen = volDrag = false; pressed = -1; }
        long now = System.currentTimeMillis();
        animate(t, false, now);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(l.x, l.y);
        pose.scale(l.s, l.s);
        glass(g, T, W, H, R);

        float ppu = guiScale() * l.s;
        art(g, CARD_ART, l.artX, l.artY, l.art, ppu, 1, T.light ? 0xFFE3E3E8 : 0xFF3A3A3F, T.muted);
        float textW = TIME_R * W - 16 - l.textX;
        marquee(g, mc, TITLE, t.title, l.textX, l.artY + 4, textW, l.s, T.text);
        marquee(g, mc, ARTIST, t.artist, l.textX, l.artY + 15, textW, l.s, T.muted);
        bars(g, snap(TIME_R * W - 10, ppu), l.artY + 8, 7, 1, 0.8f, 1, now, Theme.alpha(T.muted, 0.7f));

        long shown = scrubbing ? (long) (scrub * t.dur) : t.position(now);
        bar(g, l, t, shown, m, 1, T.light ? 0x1F000000 : 0x24FFFFFF, T.light ? 0x99000000 : 0xA3FFFFFF);
        times(g, mc, l, t, shown, snap(TIME_L * W, ppu), snap(TIME_R * W, ppu), T.muted);

        int hover = controls(g, l, t.playing, m, 1, T.text, T.light ? 0x14000000 : 0x1FFFFFFF, T.light ? 0x29000000 : 0x40FFFFFF);
        volumeButton(g, l, T, 1);
        boolean onVol = volPopup(g, mc, l, T, m, 1);
        pose.popMatrix();
        if (hover >= 0 || onBar(l, t, m[0], m[1]) || onArt(l, m[0], m[1]) || scrubbing || onVol || volDrag) g.requestCursor(CursorTypes.POINTING_HAND);
    }

    private static boolean volPopup(GuiGraphicsExtractor g, Minecraft mc, Layout l, Theme T, double[] m, float a) {
        if (!volShown()) return false;
        int ic = iconColor(T, a), vol = volume;
        float vy = volY(mc, l), cy = vy + VH / 2f;
        boolean on = onVol(l, m[0], m[1]);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(0, vy);
        glass(g, T, l.w, VH, VH / 2f);
        pose.popMatrix();
        speaker(g, 13, cy, 0, ic);
        slider(g, VX0, l.w - VX_R, cy, vol / 100f, volDrag || on, 1, T.light ? 0x1F000000 : 0x24FFFFFF, T.light ? 0x99000000 : 0xA3FFFFFF);
        speaker(g, l.w - 13, cy, 2, ic);
        return on;
    }

    private static int iconColor(Theme T, float a) {
        return alpha(Theme.mix(0xFF000000 | T.main, T.text, 0.6f) | 0xFF000000, a);
    }

    private static void volumeButton(GuiGraphicsExtractor g, Layout l, Theme T, float a) {
        int vol = volume;
        speaker(g, controlX(l, 3), l.ctrlY, vol == 0 ? 0 : vol > 0 && vol < 50 ? 1 : 2, iconColor(T, a));
    }

    private static boolean volShown() { return volOpen && volume >= 0 && interactive(); }

    private static float volY(Minecraft mc, Layout l) {
        return l.y + (l.h + V_GAP + VH) * l.s <= mc.getWindow().getGuiScaledHeight() ? l.h + V_GAP : -V_GAP - VH;
    }

    private static boolean onVol(Layout l, double mx, double my) {
        return mx >= VX0 - 2 && mx <= l.w - VX_R + 2 && Math.abs(my - volY(Minecraft.getInstance(), l) - VH / 2f) <= VH / 2f;
    }

    private static void setVol(Layout l, double px) {
        int v = Math.round(clamp01((float) (px - VX0) / (l.w - VX_R - VX0)) * 100);
        volume = v;
        if (v != sentVol) {
            sentVol = v;
            sentAt = System.currentTimeMillis();
            send("vol " + v);
        }
    }

    private static void animate(Track t, boolean open, long now) {
        float dt = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1000f);
        lastFrame = now;
        expand += ((open ? 1 : 0) - expand) * (1 - (float) Math.exp(-dt * 14));
        if (Math.abs((open ? 1 : 0) - expand) < 0.002f) expand = open ? 1 : 0;
        wave += ((t.playing ? 1 : 0) - wave) * (1 - (float) Math.exp(-dt * 8));
    }

    private static boolean islandHovered(Minecraft mc) {
        float s = scale(DataStore.nowPlayingIslandHud), w = lerp(CW, EW, expand) * s, h = lerp(CH, EH, expand) * s;
        double mx = mc.mouseHandler.getScaledXPos(mc.getWindow()), my = mc.mouseHandler.getScaledYPos(mc.getWindow());
        float x0 = islandX(mc) - w / 2f, y0 = islandY(mc);
        if (volShown()) {
            Layout l = layout(mc, true);
            float vy = volY(mc, l);
            double px = (mx - l.x) / l.s, py = (my - l.y) / l.s;
            if (px >= -2 && px <= l.w + 2 && py >= Math.min(0, vy) - 2 && py <= Math.max(l.h, vy + VH) + 2) return true;
        }
        return mx >= x0 - 2 && mx <= x0 + w + 2 && my >= y0 - 2 && my <= y0 + h + 2;
    }

    private static void renderIsland(GuiGraphicsExtractor g, Minecraft mc, Track t, boolean live) {
        boolean open = live && DataStore.settings.nowPlayingExpandOnHover && (scrubbing || volDrag || islandHovered(mc));
        long now = System.currentTimeMillis();
        animate(t, open, now);
        if (!open) { scrubbing = volOpen = volDrag = false; pressed = -1; }

        Theme T = Theme.current();
        Layout l = layout(mc, true);
        float e = expand, w = lerp(CW, EW, e), h = lerp(CH, EH, e);
        float ppu = guiScale() * l.s;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(snap(islandX(mc) - w * l.s / 2f), l.y);
        pose.scale(l.s, l.s);
        glass(g, T, w, h, lerp(CH / 2f, 22, e));
        float ca = clamp01(1 - e * 3);
        int placeholder = T.light ? 0xFFE3E3E8 : 0xFF3A3A3F;
        if (ca > 0.02f) {
            art(g, SMALL_ART, 4, 3, 12, ppu, ca, placeholder, T.muted);
            bars(g, snap(w - 7 - 10, ppu), CH / 2f, 8, 1, 0.8f, ca, now, Theme.alpha(T.muted, 0.7f));
        }
        pose.popMatrix();
        float a = clamp01((e - 0.5f) * 2);
        int hover = -1;
        double[] m = open ? mouse(mc, l) : new double[]{-1, -1};
        pose.pushMatrix();
        pose.translate(l.x, l.y);
        pose.scale(l.s, l.s);
        if (a > 0.02f) {
            g.enableScissor((int) Math.floor((EW - w) / 2f), 0, (int) Math.ceil((EW + w) / 2f), (int) Math.ceil(h));
            art(g, ISLAND_ART, l.artX, l.artY, l.art, ppu, a, placeholder, T.muted);
            float textW = EW - l.textX - l.pad() - 16;
            marquee(g, mc, TITLE, t.title, l.textX, l.artY + 5, textW, l.s, textColor(T.text, a));
            marquee(g, mc, ARTIST, t.artist, l.textX, l.artY + 16, textW, l.s, textColor(T.muted, a));
            bars(g, snap(EW - l.pad() - 10, ppu), l.artY + 9, 9, 1, 0.8f, a, now, Theme.alpha(T.muted, 0.7f));
            long shown = scrubbing ? (long) (scrub * t.dur) : t.position(now);
            bar(g, l, t, shown, m, a, T.light ? 0x1F000000 : 0x24FFFFFF, T.light ? 0x99000000 : 0xA3FFFFFF);
            times(g, mc, l, t, shown, l.pad(), EW - l.pad(), textColor(T.muted, a));
            hover = controls(g, l, t.playing, m, a, T.text, T.light ? 0x14000000 : 0x1FFFFFFF, T.light ? 0x29000000 : 0x40FFFFFF);
            volumeButton(g, l, T, a);
            g.disableScissor();
        }
        boolean onVol = a > 0.02f && volPopup(g, mc, l, T, m, a);
        pose.popMatrix();
        if (a > 0.9f && (hover >= 0 || onBar(l, t, m[0], m[1]) || onArt(l, m[0], m[1]) || scrubbing || onVol || volDrag)) g.requestCursor(CursorTypes.POINTING_HAND);
    }

    private static final class Marquee {
        String text = "";
        long start;
    }

    private static void marquee(GuiGraphicsExtractor g, Minecraft mc, Marquee mq, String s, float x, float y, float w, float hudScale, int color) {
        Font font = mc.font;
        if (!s.equals(mq.text)) {
            mq.text = s;
            mq.start = System.nanoTime();
        }
        float tw = font.width(s);
        var pose = g.pose();
        if (tw <= w) {
            pose.pushMatrix();
            pose.translate(x, y);
            g.text(font, s, 0, 0, color, false);
            pose.popMatrix();
            return;
        }
        float span = tw + M_GAP;
        double t = (System.nanoTime() - mq.start) / 1e9, cycle = M_PAUSE + span / M_SPEED, ph = t % cycle;
        float px = (float) mc.getWindow().getGuiScale() * hudScale;
        float off = ph < M_PAUSE ? 0 : (float) Math.floor((ph - M_PAUSE) * M_SPEED * px) / px;
        g.enableScissor((int) Math.floor(x), (int) Math.floor(y) - 1, (int) Math.ceil(x + w), (int) Math.ceil(y) + 10);
        for (int copy = 0; copy < 2; copy++) {
            float cx = x - off + copy * span;
            for (int i = 0; i < s.length(); ) {
                int n = Character.charCount(s.codePointAt(i));
                String ch = s.substring(i, i + n);
                i += n;
                float cw = font.width(ch);
                if (cx + cw > x && cx < x + w) {
                    float mid = cx + cw / 2f, fade = clamp01((x + w - mid) / M_FADE);
                    if (off > 0) fade = Math.min(fade, clamp01((mid - x) / M_FADE));
                    if (fade > 0.02f) {
                        pose.pushMatrix();
                        pose.translate(cx, y);
                        g.text(font, ch, 0, 0, textColor(color, fade), false);
                        pose.popMatrix();
                    }
                }
                cx += cw;
            }
        }
        g.disableScissor();
    }

    private static void times(GuiGraphicsExtractor g, Minecraft mc, Layout l, Track t, long shown, float left, float right, int color) {
        String a = t.dur > 0 ? time(shown) : "-", b = t.dur > 0 ? "-" + time(t.dur - shown) : "-";
        float k = small(mc, l.s);
        var pose = g.pose();
        pose.pushMatrix();
        float ppu = guiScale() * l.s, ty = snap(l.barY - 3.5f * k, ppu);
        pose.translate(snap(left, ppu), ty);
        pose.scale(k, k);
        g.text(mc.font, a, 0, 0, color, false);
        pose.popMatrix();
        pose.pushMatrix();
        pose.translate(snap(right - mc.font.width(b) * k, ppu), ty);
        pose.scale(k, k);
        g.text(mc.font, b, 0, 0, color, false);
        pose.popMatrix();
    }

    private static void bar(GuiGraphicsExtractor g, Layout l, Track t, long shown, double[] m, float a, int track, int fill) {
        slider(g, l.bx0, l.bx1, l.barY, t.dur > 0 ? clamp01((float) shown / t.dur) : 0, scrubbing || onBar(l, t, m[0], m[1]), a, track, fill);
    }

    private static void slider(GuiGraphicsExtractor g, float x0, float x1, float y, float frac, boolean big, float a, int track, int fill) {
        float bh = big ? 2.5f : 1.75f;
        SmoothShapes.rect(g, x0, y - bh, x1, y + bh, bh, alpha(track, a));
        if (frac > 0) SmoothShapes.rect(g, x0, y - bh, Math.max(x0 + (x1 - x0) * frac, x0 + bh), y + bh, bh, 0, 0, bh, alpha(fill, a), alpha(fill, a), false, 0f);
    }

    private static int controls(GuiGraphicsExtractor g, Layout l, boolean playing, double[] m, float a, int color, int hoverColor, int pressColor) {
        float cy = l.ctrlY, k = l.k;
        int hover = control(l, m[0], m[1]), c = alpha(color, a);
        if (hover >= 0) SmoothShapes.disc(g, controlX(l, hover), cy, (hover < 3 ? 16 : 11) * k, alpha(pressed == hover ? pressColor : hoverColor, a));
        skip(g, controlX(l, 0), cy, -1, k, c);
        float cx = controlX(l, 1);
        if (playing) {
            SmoothShapes.rect(g, cx - 6.2f * k, cy - 8 * k, cx - 1.6f * k, cy + 8 * k, 1.3f * k, c);
            SmoothShapes.rect(g, cx + 1.6f * k, cy - 8 * k, cx + 6.2f * k, cy + 8 * k, 1.3f * k, c);
        } else {
            tri(g, cx - 6.4f * k, cy - 8 * k, cx - 6.4f * k, cy + 8 * k, cx + 7.8f * k, cy, 1.4f * k, c);
        }
        skip(g, controlX(l, 2), cy, 1, k, c);
        return hover;
    }

    private static void skip(GuiGraphicsExtractor g, float cx, float cy, int dir, float k, int c) {
        for (int i = 0; i < 2; i++) {
            float base = cx + dir * (i - 1) * 8.5f * k, tip = base + dir * 8.5f * k;
            tri(g, base, cy - 5 * k, base, cy + 5 * k, tip, cy, 0.9f * k, c);
        }
    }

    private static void tri(GuiGraphicsExtractor g, float ax, float ay, float bx, float by, float cx, float cy, float r, int c) {
        float a = (float) Math.hypot(bx - cx, by - cy), b = (float) Math.hypot(ax - cx, ay - cy), cc = (float) Math.hypot(ax - bx, ay - by);
        float p = a + b + cc, ix = (a * ax + b * bx + cc * cx) / p, iy = (a * ay + b * by + cc * cy) / p;
        float area = Math.abs((bx - ax) * (cy - ay) - (cx - ax) * (by - ay)) / 2f, in = 2 * area / p;
        float f = Math.max(0, (in - r) / in);
        float ax1 = ix + (ax - ix) * f, ay1 = iy + (ay - iy) * f, bx1 = ix + (bx - ix) * f, by1 = iy + (by - iy) * f, cx1 = ix + (cx - ix) * f, cy1 = iy + (cy - iy) * f;
        SmoothShapes.triangle(g, ax1, ay1, bx1, by1, cx1, cy1, c);
        SmoothShapes.line(g, ax1, ay1, bx1, by1, r * 2, c);
        SmoothShapes.line(g, bx1, by1, cx1, cy1, r * 2, c);
        SmoothShapes.line(g, cx1, cy1, ax1, ay1, r * 2, c);
    }

    private static void speaker(GuiGraphicsExtractor g, float cx, float cy, int waves, int c) {
        SmoothShapes.rect(g, cx - 4.5f, cy - 2, cx - 1.5f, cy + 2, 0.6f, c);
        tri(g, cx + 0.5f, cy - 4.5f, cx + 0.5f, cy + 4.5f, cx - 4, cy, 0.5f, c);
        float[] from = {-0.8f}, to = {0.8f};
        int[] col = {c};
        if (waves > 0) SmoothShapes.ring(g, cx - 1, cy, 3.2f, 4f, from, to, col);
        if (waves > 1) SmoothShapes.ring(g, cx - 1, cy, 5.4f, 6.2f, from, to, col);
    }

    private static void art(GuiGraphicsExtractor g, ArtSlot slot, float x, float y, float size, float ppu, float a, int bg, int note) {
        if (hasArt && source != null) {
            int px = Math.max(1, Math.round(size * ppu));
            if (slot.px != px) {
                slot.px = px;
                NativeImage img = resample(source, px);
                round(img, px * slot.round);
                texture(slot.id, img);
            }
            g.blit(RenderPipelines.GUI_TEXTURED, slot.id, (int) x, (int) y, 0, 0, (int) size, (int) size, px, px, px, px, alpha(0xFFFFFFFF, a));
            return;
        }
        int n = alpha(note, a);
        SmoothShapes.rect(g, x, y, x + size, y + size, size * slot.round, alpha(bg, a));
        float cx = x + size / 2f, cy = y + size / 2f, u = size / 12f;
        SmoothShapes.disc(g, cx - u, cy + 1.5f * u, 1.4f * u, n);
        SmoothShapes.rect(g, cx - 0.1f * u, cy - 3 * u, cx + 0.4f * u, cy + 1.5f * u, 0, n);
        SmoothShapes.rect(g, cx - 0.1f * u, cy - 3 * u, cx + 2.2f * u, cy - 2 * u, 0, n);
    }

    private static void bars(GuiGraphicsExtractor g, float x, float cy, float max, float bw, float gap, float a, long now, int idle) {
        float t = (now % 100_000) / 1000f;
        int c = alpha(Theme.mix(idle, tint, wave), a);
        for (int i = 0; i < PHASE.length; i++) {
            float lvl = 0.5f + 0.3f * (float) Math.sin(t * (5.1f + i * 1.3f) + PHASE[i]) + 0.2f * (float) Math.sin(t * (8.7f - i) + PHASE[i] * 2);
            float bh = Math.max(bw, max * lvl * wave);
            float bx = x + i * (bw + gap);
            SmoothShapes.rect(g, bx, cy - bh / 2f, bx + bw, cy + bh / 2f, bw / 2f, c);
        }
    }

    private static String time(long ms) {
        long sec = Math.max(0, ms / 1000), h = sec / 3600, m = sec / 60 % 60;
        return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec % 60) : String.format(Locale.ROOT, "%d:%02d", m, sec % 60);
    }

    private static boolean interactive() {
        return !island() || expand > 0.9f;
    }

    private static boolean click(double x, double y, int button) {
        Track t = track;
        if (button != InputConstants.MOUSE_BUTTON_LEFT || !DataStore.settings.nowPlaying || t == null || !interactive()) return false;
        Layout l = layout(Minecraft.getInstance());
        double px = (x - l.x) / l.s, py = (y - l.y) / l.s;
        if (volShown()) {
            float vy = volY(Minecraft.getInstance(), l);
            if (onVol(l, px, py)) {
                volDrag = true;
                sentVol = -1;
                setVol(l, px);
                return true;
            }
            if (px >= 0 && px <= l.w && py >= vy && py <= vy + VH) return true;
        }
        if (px < 0 || px > l.w || py < 0 || py > l.h) {
            volOpen = false;
            return false;
        }
        if (onBar(l, t, px, py)) {
            scrubbing = true;
            scrub = clamp01((float) (px - l.bx0) / (l.bx1 - l.bx0));
            return true;
        }
        int c = control(l, px, py);
        if (c >= 0) pressed = c;
        switch (c) {
            case 0 -> {
                long now = System.currentTimeMillis();
                if (t.position(now) > 3000) track = new Track(t.title, t.artist, t.playing, 0, t.dur, now, t.cover);
                send("prev");
            }
            case 1 -> toggle();
            case 2 -> send("next");
            case 3 -> {
                if (volume >= 0) volOpen = !volOpen;
                else Blaze3D.openUri(URI.create("ms-settings:sound"));
            }
            default -> { if (onArt(l, px, py)) Blaze3D.openUri(URI.create("spotify:")); }
        }
        return true;
    }

    private static boolean drag(double x) {
        if (!scrubbing && !volDrag) return false;
        Layout l = layout(Minecraft.getInstance());
        if (volDrag) {
            setVol(l, (x - l.x) / l.s);
            return true;
        }
        scrub = clamp01((float) ((x - l.x) / l.s - l.bx0) / (l.bx1 - l.bx0));
        return true;
    }

    private static boolean release() {
        pressed = -1;
        if (volDrag) {
            volDrag = false;
            return true;
        }
        if (!scrubbing) return false;
        scrubbing = false;
        Track t = track;
        if (t == null) return true;
        long ms = (long) (scrub * t.dur), now = System.currentTimeMillis();
        track = new Track(t.title, t.artist, t.playing, ms, t.dur, now, t.cover);
        send("seek " + ms);
        return true;
    }
}
