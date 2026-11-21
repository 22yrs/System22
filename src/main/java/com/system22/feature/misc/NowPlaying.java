package com.system22.feature.misc;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.SmoothShapes;
import com.system22.util.Warn;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class NowPlaying {

    public record Track(String title, String artist, String mainArtist, String album, boolean playing, long pos, long dur, long at, String cover) {
        public long position(long now) {
            long p = playing ? pos + Math.max(0, now - at) : pos;
            return dur > 0 ? Math.min(p, dur) : p;
        }

        Track with(boolean play, long p, long now) {
            return new Track(title, artist, mainArtist, album, play, p, dur, now, cover);
        }
    }

    public static final class ArtSlot {
        final Identifier id;
        final float round;
        int px = -1;

        public ArtSlot(String path, float round) {
            this.id = Identifier.fromNamespaceAndPath("system22", path);
            this.round = round;
        }
    }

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
    private static int artGen;
    private static long remotePos = -1, remoteAt = -1;
    private static volatile int tint = 0xFFFFFFFF;
    private static volatile int volume = -1;
    private static volatile boolean wantPlaying;
    private static volatile long wantAt;
    private static int remoteVol = -1, sentVol = -1;
    private static long sentAt;
    private static boolean volReported;

    private NowPlaying() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E739", "Notch Media Bridge", client -> tick()));
    }

    public static boolean supported() { return Util.getPlatform() == Util.OS.WINDOWS; }

    public static Track track() { return track; }

    public static int tint() { return tint; }

    public static int volume() { return volume; }

    public static boolean volumeWorks() { return volume >= 0; }

    private static void tick() {
        boolean want = DataStore.settings.nowPlaying && supported();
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
            ErrorReport.send("E407", "Notch Media Bridge", e);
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
                    ErrorReport.send("E1604", "Notch Track Data", e);
                }
            }
        } catch (Exception e) {
            Warn.once("NowPlaying#read", e);
        }
        if (proc != p) return;
        track = null;
        deadStarts = any ? 0 : deadStarts + 1;
        if (deadStarts == MAX_DEAD_STARTS)
            ErrorReport.send("E433", "Notch Media Bridge", new IllegalStateException("Media bridge failed to start "
                    + MAX_DEAD_STARTS + " times in a row, stopped retrying | Turn the Notch off and on to try again"));
        if (!any) {
            try {
                p.waitFor(2, java.util.concurrent.TimeUnit.SECONDS);
                String code = p.isAlive() ? "running" : String.valueOf(p.exitValue());
                ErrorReport.send("E409", "Notch Media Bridge", new IllegalStateException("Media bridge stopped before sending anything | Exit code " + code));
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
        }
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? ChatFormatting.stripFormatting(o.get(k).getAsString()) : "";
    }

    private static void accept(String line) {
        if (!line.isEmpty() && line.charAt(0) == 0xFEFF) line = line.substring(1);
        JsonObject o = JsonParser.parseString(line).getAsJsonObject();
        String title = str(o, "title");
        if (title.isEmpty()) {
            track = null;
            return;
        }
        long pos = o.get("pos").getAsLong(), at = o.get("at").getAsLong(), now = System.currentTimeMillis();
        boolean playing = now - wantAt < 2500 ? wantPlaying : o.get("playing").getAsBoolean();
        int v = o.has("vol") ? o.get("vol").getAsInt() : -1;
        if (v == -2 && !volReported) {
            volReported = true;
            ErrorReport.send("E421", "Notch Volume", new IllegalStateException("Volume control couldn't load"));
        }
        if (v != remoteVol) {
            remoteVol = v;
            if (v == sentVol || now - sentAt > 1000) volume = v;
        }
        Track old = track;
        boolean stale = old != null && old.title.equals(title) && pos == remotePos && at == remoteAt;
        remotePos = pos;
        remoteAt = at;
        String artist = str(o, "artist"), main = str(o, "mainArtist");
        Track t = new Track(title, artist, main.isEmpty() ? artist : main, str(o, "album"), playing,
                stale ? old.position(now) : pos, o.get("dur").getAsLong(), stale ? now : at, str(o, "cover"));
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
                artGen++;
                hasArt = true;
            } catch (Exception e) {
                ErrorReport.send("E408", "Notch Album Art", e);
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
                float a = Math.max(0f, Math.min(1f, r - (float) Math.sqrt(dx * dx + dy * dy) + 0.5f));
                int c = img.getPixel(x, y);
                img.setPixel(x, y, Math.round((c >>> 24) * a) << 24 | c & 0xFFFFFF);
            }
        }
    }

    private static final java.util.Map<ArtSlot, Integer> SLOT_GEN = new java.util.IdentityHashMap<>();

    public static void art(GuiGraphicsExtractor g, ArtSlot slot, float x, float y, float size, float ppu, float a, int bg) {
        int al = Math.round(a * 255);
        if (al <= 3) return;
        if (hasArt && source != null) {
            int px = Math.max(1, Math.round(size * ppu));
            Integer gen = SLOT_GEN.get(slot);
            if (slot.px != px || gen == null || gen != artGen) {
                slot.px = px;
                SLOT_GEN.put(slot, artGen);
                NativeImage img = resample(source, px);
                round(img, px * slot.round);
                texture(slot.id, img);
            }
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(x, y);
            pose.scale(size / px, size / px);
            g.blit(RenderPipelines.GUI_TEXTURED, slot.id, 0, 0, 0, 0, px, px, px, px, px, px, al << 24 | 0xFFFFFF);
            pose.popMatrix();
            return;
        }
        SmoothShapes.rect(g, x, y, x + size, y + size, size * slot.round, Math.round((bg >>> 24) * a) << 24 | bg & 0xFFFFFF);
    }

    private static void send(String line) {
        Writer w = cmd;
        if (w == null || proc == null) return;
        try {
            w.write(line + "\n");
            w.flush();
        } catch (Exception e) {
            ErrorReport.send("E1605", "Notch Media Command", e);
        }
    }

    public static void toggle() {
        Track t = track;
        if (t == null) return;
        long now = System.currentTimeMillis();
        track = t.with(!t.playing, t.position(now), now);
        wantPlaying = !t.playing;
        wantAt = now;
        send(t.playing ? "pause" : "play");
    }

    public static void next() {
        if (track != null) send("next");
    }

    public static void prev() {
        Track t = track;
        if (t == null) return;
        long now = System.currentTimeMillis();
        if (t.position(now) > 3000) track = t.with(t.playing, 0, now);
        send("prev");
    }

    public static void seek(long ms) {
        Track t = track;
        if (t == null) return;
        long now = System.currentTimeMillis();
        track = t.with(t.playing, ms, now);
        send("seek " + ms);
    }

    public static void setVolume(int v) {
        v = Math.max(0, Math.min(100, v));
        volume = v;
        if (v != sentVol) {
            sentVol = v;
            sentAt = System.currentTimeMillis();
            send("vol " + v);
        }
    }
}
