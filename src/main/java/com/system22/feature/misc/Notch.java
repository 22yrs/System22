package com.system22.feature.misc;

import com.system22.gui.HudEditScreen;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.system22.client.ModKeybinds;
import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.feature.general.PingTracker;
import com.system22.feature.general.TpsTracker;
import com.system22.gui.ui.Theme;
import com.system22.mixin.PlayerTabOverlayAccessor;
import com.system22.util.ErrorReport;
import com.system22.util.SmoothShapes;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;
import org.lwjgl.sdl.SDLMisc;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.BooleanSupplier;

public final class Notch {

    private static final float PAD = 7, GAP = 7, HDR = 13, LYR = 11, SH = 6, R = 6.5f, R_OPEN = 11;
    private static final float ART = 9, BIG_ART = 20, WAVE_W = 11, TITLE_MAX = 90, LYRIC_MAX = 180, MIN_W = 76;
    private static final long SPOTIFY_LEAD = 340;
    private static final float PLAYER = 58, PLAYER_VOL = 70, OPEN_MIN = 170;
    private static final float BAR_L = 33, BAR_R = 37, SEEK_Y = 33, CTRL_Y = 46, CTRL_GAP = 22, CTRL_R = 8, VOL_Y = 60, P_TEXT = 33, SPK_X = 12;
    private static final float KNOB_W = 12, KNOB_H = 7, KNOB_I = KNOB_W / 2;
    private static int BLACK = 0xFF000000, W = 0xFFF4F4F6, MU = 0xFFB0B0B8, FA = 0xFF8A8A92;
    private static final int GR = 0xFF4AF068, OR = 0xFFFFB86C, RD = 0xFFFF5F56;
    private static int TRACK = 0x24FFFFFF, HOVER = 0x1AFFFFFF, PRESS = 0x40FFFFFF;
    private static boolean themed, liquid, lightSkin, ownAccent;
    private static int ACC;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("EEE MMM d", Locale.US);
    private static final NowPlaying.ArtSlot SMALL = new NowPlaying.ArtSlot("notch/art_small", 0.25f);
    private static final NowPlaying.ArtSlot LARGE = new NowPlaying.ArtSlot("notch/art_large", 0.22f);
    private static final float[] PHASE = {0.7f, 2.1f, 4.4f, 1.3f, 5.6f, 3.2f};

    private record Popup(int kind, String label, String sub, int value, long until) {}

    private static float aw = 200, ah = HDR, ay = -40, aFloat, aOpen, aPop, aHdr = 1, aLyr, aL = 1, aWave, aPush, mx = -1, rx = -1;
    private static boolean placed, preview;
    private static float sc = 1, radiusK = 1;
    private static float unit = 2;
    private static long lastFrame;
    private static boolean hovered, scrubbing, volDrag;
    private static long leaveAt;
    private static float scrub;
    private static int pressed = -1;
    private static Popup popup;
    private static int muteRestore = 50;
    private static volatile int bossBars;
    private static volatile float bossOffset;

    private static long statsAt;
    private static String sFps = "", sTps = "-", sPing = "-";
    private static int cFps = W, cTps = W, cPing = W;
    private static String clock = "", date = "";

    private Notch() {}

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "notch"), ErrorReport.hud("E771", "Notch HUD", (g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!interactive(mc.gui.screen()) && !(mc.gui.screen() instanceof HudEditScreen)) draw(g, mc, false);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E791", "Notch Keybinds", client -> keys()));
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> {
            if (!interactive(screen)) return;
            ScreenEvents.afterBackground(screen).register((s, g, x, y, delta) -> ErrorReport.run("E772", "Notch Screen", () -> draw(g, mc, true)));
            ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !controls(() -> click(e.x(), e.y(), e.button())));
            ScreenMouseEvents.allowMouseDrag(screen).register((s, e, dx, dy) -> !controls(() -> drag(e.x())));
            ScreenMouseEvents.allowMouseRelease(screen).register((s, e) -> !controls(Notch::release));
        });
    }

    public static void bossBars(int n) { bossBars = n; }

    public static float bossOffset() { return bossOffset; }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        String c = clock, d = date, fp = sFps, tp = sTps, pi = sPing;
        preview = true;
        try { draw(g, mc, false); } finally { preview = false; clock = c; date = d; sFps = fp; sTps = tp; sPing = pi; }
    }

    public static int[] editBox(Minecraft mc) {
        Settings s = st();
        float k = 2 * Math.round(Math.max(0.5f, Math.min(2f, s.notchScale)) * 2) / 2f / guiScale();
        float w = Math.max(aw, MIN_W) * k, h = Math.max(ah, HDR) * k;
        float gw = mc.getWindow().getGuiScaledWidth();
        float x = Math.max(0, Math.min(gw - w, gw / 2f - w / 2f + s.notchOffsetX));
        return new int[]{ Math.round(x), Math.round(s.notchOffsetY), Math.round(w), Math.round(h) };
    }

    private static boolean controls(BooleanSupplier handler) {
        try { return handler.getAsBoolean(); } catch (Throwable t) { ErrorReport.send("E773", "Notch Controls", t); return false; }
    }

    private static boolean interactive(Screen s) {
        return s instanceof ChatScreen || s instanceof AbstractContainerScreen;
    }

    private static Settings st() { return DataStore.settings; }

    private static void keys() {
        Settings s = st();
        while (ModKeybinds.NOTCH_PLAY.consumeClick()) media(0);
        while (ModKeybinds.NOTCH_NEXT.consumeClick()) media(1);
        while (ModKeybinds.NOTCH_PREV.consumeClick()) media(2);
        while (ModKeybinds.NOTCH_VOL_UP.consumeClick()) volume(s.notchVolStep == 1 ? 10 : 5);
        while (ModKeybinds.NOTCH_VOL_DOWN.consumeClick()) volume(s.notchVolStep == 1 ? -10 : -5);
    }

    private static void say(int kind, String label, String sub, int value) {
        if (!st().nowPlaying || !st().notchPopups) return;
        popup = new Popup(kind, label, sub, value, System.currentTimeMillis() + 1600);
    }

    private static void media(int what) {
        if (!st().nowPlaying) return;
        NowPlaying.Track t = NowPlaying.track();
        if (t == null) {
            say(0, NowPlaying.supported() ? "Spotify isn't open" : "Song controls are Windows only", "", 0);
            return;
        }
        switch (what) {
            case 0 -> {
                NowPlaying.toggle();
                NowPlaying.Track n = NowPlaying.track();
                boolean playing = n != null && n.playing();
                say(playing ? 1 : 2, playing ? "Playing" : "Paused", t.title(), 0);
            }
            case 1 -> { NowPlaying.next(); say(3, "Skipped", t.title(), 0); }
            default -> { NowPlaying.prev(); say(4, "Back", t.title(), 0); }
        }
    }

    private static void volume(int delta) {
        if (!st().nowPlaying) return;
        if (NowPlaying.track() == null) {
            say(0, NowPlaying.supported() ? "Spotify isn't open" : "Song controls are Windows only", "", 0);
            return;
        }
        if (!NowPlaying.volumeWorks()) {
            say(0, "Volume control isn't available", "", 0);
            return;
        }
        int v = NowPlaying.volume();
        if (delta == 0) {
            if (v > 0) { muteRestore = v; v = 0; }
            else v = muteRestore > 0 ? muteRestore : 50;
        } else {
            v = Math.max(0, Math.min(100, (v == 0 && delta > 0 ? 0 : v) + delta));
        }
        NowPlaying.setVolume(v);
        say(5, "", "", v);
    }

    private static int guiScale() { return Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale())); }

    private static float gsnap(float v) { int gs = guiScale(); return Math.round(v * gs) / (float) gs; }

    private static float snap(float v) { return Math.round(v * unit) / unit; }

    private static float clamp01(float v) { return v < 0 ? 0 : Math.min(v, 1); }

    private static int alpha(int c, float a) { return Math.round((c >>> 24) * clamp01(a)) << 24 | c & 0xFFFFFF; }

    private static float approach(float cur, float target, float dt, float rate) {
        float v = cur + (target - cur) * (1 - (float) Math.exp(-dt * rate));
        return Math.abs(target - v) < 0.01f ? target : v;
    }

    private static String fit(Font f, String s, float max) {
        if (f.width(s) <= max) return s;
        String cut = f.plainSubstrByWidth(s, (int) Math.max(0, max - f.width("...")));
        return cut.stripTrailing() + "...";
    }

    private static void text(GuiGraphicsExtractor g, Font f, String s, float x, float y, float k, int color, float a) {
        if (a < 0.02f || s.isEmpty()) return;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(snap(x), snap(y));
        if (k != 1) pose.scale(k, k);
        g.text(f, s, 0, 0, Math.max(4, Math.round((color >>> 24) * clamp01(a))) << 24 | color & 0xFFFFFF, false);
        pose.popMatrix();
    }

    private static void refresh(Minecraft mc, long now) {
        if (now - statsAt < 250) return;
        statsAt = now;
        Settings s = st();
        skin(s);
        custom(s);
        int fps = mc.getFps();
        sFps = String.valueOf(fps);
        cFps = quiet(fps >= 90 ? GR : fps >= 60 ? OR : RD);
        boolean online = mc.getCurrentServer() != null && !mc.isLocalServer();
        if (online) {
            if (s.notchTps || s.notchPing) PingTracker.ping();
            if (!TpsTracker.none()) {
                double tps = TpsTracker.getCurrentTps();
                long held = PingTracker.heldSince();
                if (held > 0) tps = TpsTracker.tpsAt(held);
                sTps = String.format(Locale.US, "%.1f", tps);
                cTps = quiet(tps >= 19 ? GR : tps >= 16 ? OR : RD);
            } else {
                sTps = "-";
                cTps = FA;
            }
            int p = PingTracker.shownPing();
            if (p >= 0) {
                sPing = p + "ms";
                cPing = quiet(p <= 60 ? GR : p <= 120 ? OR : RD);
            } else if (!sPing.endsWith("ms")) {
                sPing = "-";
                cPing = FA;
            }
        } else {
            sTps = "-";
            cTps = FA;
            sPing = "-";
            cPing = FA;
        }
        LocalTime t = LocalTime.now();
        int h = t.getHour();
        clock = s.notch24h ? String.format(Locale.ROOT, "%02d:%02d", h, t.getMinute()) : String.format(Locale.ROOT, "%d:%02d", h % 12 == 0 ? 12 : h % 12, t.getMinute());
        date = LocalDate.now().format(DATE);
    }

    private static int quiet(int c) { return c == GR ? W : c; }

    private static final String[] CLEAN_IN = {"", "", "", ""}, CLEAN_OUT = {"", "", "", ""};
    private static int cleanNext;

    private static String clean(String s) {
        if (!st().notchCensor || s.isEmpty()) return s;
        for (int i = 0; i < CLEAN_IN.length; i++) if (CLEAN_IN[i].equals(s)) return CLEAN_OUT[i];
        int i = cleanNext;
        cleanNext = (i + 1) % CLEAN_IN.length;
        CLEAN_IN[i] = s;
        return CLEAN_OUT[i] = Lyrics.censor(s);
    }

    private static void skin(Settings s) {
        themed = s.notchTheme;
        if (!themed) {
            liquid = lightSkin = false;
            BLACK = 0xFF000000; W = 0xFFF4F4F6; MU = 0xFFB0B0B8; FA = 0xFF8A8A92;
            TRACK = 0x24FFFFFF; HOVER = 0x1AFFFFFF; PRESS = 0x40FFFFFF;
            return;
        }
        Theme T = Theme.current();
        liquid = T.glass == Theme.GLASS_LIQUID;
        lightSkin = T.light;
        BLACK = liquid ? (T.light ? 0xBDF6F6F9 : 0x940A0A0E) : T.main;
        W = T.text; MU = T.muted; FA = T.faint;
        TRACK = T.swOff;
        HOVER = T.light ? 0x14000000 : 0x1AFFFFFF;
        PRESS = T.light ? 0x29000000 : 0x40FFFFFF;
    }

    private static void custom(Settings s) {
        if (s.notchCustomColors) {
            themed = liquid = lightSkin = false;
            TRACK = 0x24FFFFFF; HOVER = 0x1AFFFFFF; PRESS = 0x40FFFFFF;
            BLACK = s.notchBgColor;
            W = s.notchTextColor | 0xFF000000;
            MU = mix(BLACK, W, 0.72f);
            FA = mix(BLACK, W, 0.57f);
        }
        ownAccent = s.notchCustomColors && !s.notchAlbumAccent;
        ACC = s.notchAccentColor | 0xFF000000;
    }

    private static int visibleBars(Minecraft mc, int n) {
        int h = mc.getWindow().getGuiScaledHeight(), y = 12, drawn = 0;
        for (int i = 0; i < n; i++) {
            drawn++;
            y += 19;
            if (y >= h / 3) break;
        }
        return drawn;
    }

    private static boolean screenHidden(Minecraft mc, Settings s) {
        Screen scr = mc.gui.screen();
        return s.notchHideChat && scr instanceof ChatScreen || s.notchHideInventory && scr instanceof AbstractContainerScreen<?> || s.notchHidePause && scr instanceof PauseScreen;
    }

    private static boolean tabShown(Minecraft mc) {
        return mc.gui != null && ((PlayerTabOverlayAccessor) mc.gui.hud.getTabList()).system22$visible();
    }

    private static void draw(GuiGraphicsExtractor g, Minecraft mc, boolean live) {
        Settings s = st();
        long now = System.currentTimeMillis();
        float dt = lastFrame == 0 ? 0 : Math.min(0.1f, (now - lastFrame) / 1000f) * Math.max(0.5f, Math.min(2f, s.notchAnimSpeed));
        lastFrame = now;
        if (!s.nowPlaying || mc.gui.hud.isHidden()) {
            bossOffset = 0;
            placed = false;
            if (!live) { scrubbing = volDrag = false; }
            return;
        }
        refresh(mc, now);
        if (preview) { clock = "2:22"; date = "Sun Dec 22"; sFps = "222"; sTps = "22.2"; sPing = "22ms"; }
        boolean pv = preview && !(s.notchClock || s.notchDate || s.notchFps || s.notchTps || s.notchPing);
        boolean onClock = s.notchClock || pv, onFps = s.notchFps || pv, onTps = s.notchTps || pv;
        int gs = guiScale();
        unit = 2 * Math.round(Math.max(0.5f, Math.min(2f, s.notchScale)) * 2) / 2f;
        sc = unit / gs;
        Font f = mc.font;
        NowPlaying.Track t = NowPlaying.track();
        long pos = t == null ? 0 : (scrubbing ? (long) (scrub * t.dur()) : t.position(now));
        boolean playing = t != null && t.playing();
        aWave = approach(aWave, playing ? 1 : 0, dt, 8);

        if (!hovered && leaveAt > 0 && now > leaveAt) leaveAt = 0;
        boolean tabHidden = s.notchTabHide && tabShown(mc);
        boolean open = live && s.notchExpand && t != null && !tabHidden && (hovered || leaveAt > now || scrubbing || volDrag);
        Popup pp = popup != null && now < popup.until ? popup : null;
        boolean popOn = !open && pp != null;

        boolean songSide = t != null && (s.notchArt || s.notchTitle || s.notchWave);
        String title = t != null && s.notchTitle ? clean(t.title()) : "";
        boolean hasTitle = s.notchTitle && !title.isBlank();
        float titleW = hasTitle ? Math.min(f.width(title), TITLE_MAX) : 0;
        float lW = 0;
        if (songSide) {
            if (s.notchArt) lW += ART;
            if (hasTitle) lW += (lW > 0 ? 4 : 0) + titleW;
            if (s.notchWave) lW += (lW > 0 ? 4 : 0) + WAVE_W;
        }
        boolean showDate = !songSide && s.notchDate;
        if (showDate) lW = f.width(date);
        float mW = onClock ? f.width("12:59") : 0;
        float rW = 0;
        int stats = 0;
        fpsHold = hold(f.width(sFps), fpsHold, now, false);
        pingHold = hold(f.width(sPing.endsWith("ms") ? sPing : "-"), pingHold, now, true);
        if (onFps) { rW += fpsHold + 3 + f.width("FPS"); stats++; }
        if (onTps) { rW += (stats > 0 ? 7 : 0) + f.width(sTps.equals("-") ? "-" : "20.0") + 3 + f.width("TPS"); stats++; }
        if (s.notchPing) { rW += (stats > 0 ? 7 : 0) + pingHold; stats++; }

        float closedW = packed(lW, mW, rW);
        float openW = packed(0, mW, rW);
        boolean hdrOn = closedW > 0;
        boolean lyricsOn = s.notchLyrics && t != null;
        if (lyricsOn) Lyrics.want(t.title(), t.mainArtist(), t.album(), t.dur());
        else Lyrics.clear();
        long lyricPos = pos - SPOTIFY_LEAD + Math.round(s.notchLyricOffset * 1000);
        Lyrics.View lv = lyricsOn && Lyrics.has() ? Lyrics.at(lyricPos) : null;
        String lyric = lv == null ? "" : clean(lv.text());
        boolean lyrRow = lyricsOn && Lyrics.has();
        float lyrW = lyrRow ? Math.min(LYRIC_MAX, Lyrics.widest(f::width, (int) LYRIC_MAX)) + PAD * 2 : 0;

        boolean liveSong = pp != null && (pp.kind == 3 || pp.kind == 4) && t != null;
        String pLabel = pp == null ? "" : liveSong ? fit(f, clean(t.title()), 140) : pp.label;
        String pSub = pp == null ? "" : liveSong ? fit(f, clean(t.artist()), 120) : fit(f, clean(pp.sub), 140);
        float popW = 0;
        if (pp != null) popW = PAD * 2 + 12 + 6 + (pp.kind == 5 ? 90 + 6 + f.width("Muted") : f.width(pLabel) + (pSub.isEmpty() ? 0 : f.width(" | ") + f.width(pSub)));

        boolean volRow = s.notchVolSlider && NowPlaying.volumeWorks();
        curL = BAR_L;
        curR = BAR_R;
        if (t != null && t.dur() > 0) {
            curL = Math.max(BAR_L, PAD + f.width(time(t.dur())) + 6);
            curR = Math.max(BAR_R, PAD + f.width("-" + time(t.dur())) + 5);
        }
        if (volRow) curR = Math.max(curR, PAD + f.width("Muted") + 5);
        float playerH = volRow ? PLAYER_VOL : PLAYER;
        float base = Math.max(Math.max(MIN_W, closedW), lyrW);
        float tw = open ? Math.max(closedW, OPEN_MIN) : popOn ? Math.max(120, popW) : base;
        float closedH = (hdrOn ? HDR : 0) + (lyrRow ? (hdrOn ? LYR : HDR) : 0);
        float th = open ? (hdrOn ? HDR : 0) + playerH : popOn ? HDR : closedH;
        boolean empty = th <= 0;

        int n = visibleBars(mc, bossBars);
        boolean drop = n > 0 && s.notchBossMode == 0, lifted = drop || s.notchOffsetY > 0;
        boolean gone = empty || !preview && (tabHidden || (s.notchHidden && !popOn && !open) || screenHidden(mc, s));
        float floatY = drop ? 22 + 19 * (n - 1) : 0;
        float ty = gone ? -(Math.max(ah, th) * sc + 12) : floatY + s.notchOffsetY;
        tw = (float) Math.ceil(tw);

        if (!placed) { aw = tw; ah = Math.max(th, 1); ay = ty; aFloat = lifted ? 1 : 0; placed = true; }
        float rate = 13;
        aw = approach(aw, tw, dt, rate);
        if (!empty) ah = approach(ah, th, dt, rate);
        ay = approach(ay, ty, dt, rate);
        aFloat = approach(aFloat, lifted ? 1 : 0, dt, rate);
        aOpen = approach(aOpen, open ? 1 : 0, dt, 16);
        aPop = approach(aPop, popOn ? 1 : 0, dt, 16);
        aHdr = approach(aHdr, hdrOn && !popOn ? 1 : 0, dt, 16);
        aLyr = approach(aLyr, lyrRow && !open && !popOn ? 1 : 0, dt, 16);
        aL = approach(aL, open ? 0 : 1, dt, 16);
        aPush = approach(aPush, n > 0 && s.notchBossMode == 1 && !gone ? closedH * sc + 4 + s.notchOffsetY : 0, dt, rate);
        bossOffset = gsnap(aPush);

        float gw = mc.getWindow().getGuiScaledWidth();
        float x0 = gsnap(Math.max(0, Math.min(gw - aw * sc, gw / 2f - aw * sc / 2f + s.notchOffsetX))), y0 = gsnap(ay);
        if (ay + ah * sc <= -2) return;
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x0, y0);
        pose.scale(sc, sc);

        radiusK = Math.max(0, Math.min(12, s.notchRadius)) / R;
        float rb = (R + (R_OPEN - R) * aOpen) * radiusK, lift = (1 - aFloat) * 3, edgeY = -lift;
        float rr = Math.min(rb, ah / 2), up = (1 - aFloat) * (rr + 1);
        if (aFloat > 0.02f) SmoothShapes.halo(g, 0, 0, aw, ah, rr, 0.75f, alpha(0x40000000, aFloat));
        int pts = outline(edgeY);
        SmoothShapes.poly(g, PX, PY, pts, aw / 2f, (edgeY + ah) / 2f, BLACK);
        if (themed && liquid && aFloat > 0.02f) {
            int sheen = alpha(lightSkin ? 0x40FFFFFF : 0x1FFFFFFF, aFloat);
            SmoothShapes.gradient(g, 0, -up, aw, ah, rr, sheen, sheen & 0xFFFFFF, false, 0.42f);
            SmoothShapes.gradient(g, 0, -up, aw, ah, rr, alpha(sheen, 0.45f), sheen & 0xFFFFFF, true, 0.4f);
        }
        int edgeTop = 0, edgeSide = 0;
        if (themed) {
            edgeTop = liquid ? (lightSkin ? 0xF2FFFFFF : 0x80FFFFFF) : lightSkin ? 0x2E000000 : 0x24FFFFFF;
            edgeSide = liquid ? (lightSkin ? 0xB3FFFFFF : 0x4DFFFFFF) : lightSkin ? 0x2E000000 : 0x1AFFFFFF;
        } else if (aFloat > 0.02f) edgeTop = edgeSide = alpha(0x14FFFFFF, aFloat);
        if (edgeSide != 0) {
            float span = Math.max(1, (ah - edgeY) * 0.5f);
            for (int i = 0; i < pts; i++) PC[i] = mixA(edgeTop, edgeSide, (PY[i] - edgeY) / span);
            SmoothShapes.polyStroke(g, PX, PY, PC, pts, aFloat > 0.5f, 0.5f);
        }

        g.enableScissor(0, 0, (int) Math.ceil(aw), (int) Math.ceil(ah));
        float ppu = unit;
        float cy = HDR / 2f;

        if (aHdr > 0.02f) {
            float targetW = open ? openW : closedW;
            float start = aw / 2f - targetW / 2f + PAD;
            float lx = start, mxT = start + (open || lW == 0 ? 0 : lW + GAP), rxT = mxT + (mW > 0 ? mW + GAP : 0);
            if (rW == 0 && (open || lW == 0)) mxT += (mW - f.width(clock) + 1) / 2f;
            if (mx < 0 || dt == 0) { mx = mxT; rx = rxT; }
            mx = approach(mx, mxT, dt, rate);
            rx = approach(rx, rxT, dt, rate);
            float la = aHdr * aL;
            if (la > 0.02f && lW > 0) {
                float x = lx;
                if (showDate) text(g, f, date, x, cy - 3.5f, 1, MU, la);
                else {
                    if (s.notchArt) { NowPlaying.art(g, SMALL, snap(x), snap(cy - ART / 2f - 0.5f), ART, ppu, la, 0xFF3A3A3F); x += ART + 4; }
                    if (hasTitle) { marquee(g, f, title, x, cy - 3.5f, titleW, playing ? W : MU, la, now); x += titleW + 4; }
                    if (s.notchWave) bars(g, snap(x), cy, 8, 1, 1, la, now);
                }
            }
            if (mW > 0) text(g, f, clock, mx, cy - 3.5f, 1, W, aHdr);
            if (rW > 0) {
                float x = rx + rW;
                if (s.notchPing) { x -= f.width(sPing); text(g, f, sPing, x, cy - 3.5f, 1, cPing, aHdr); x -= 7; }
                if (onTps) { x -= f.width("TPS"); text(g, f, "TPS", x, cy - 3.5f, 1, FA, aHdr); x -= 3 + f.width(sTps); text(g, f, sTps, x, cy - 3.5f, 1, cTps, aHdr); x -= 7; }
                if (onFps) { x -= f.width("FPS"); text(g, f, "FPS", x, cy - 3.5f, 1, FA, aHdr); x -= 3 + f.width(sFps); text(g, f, sFps, x, cy - 3.5f, 1, cFps, aHdr); }
            }
        }

        if (aLyr > 0.02f) {
            float ly = hdrOn ? HDR : cy - 3.5f;
            if (hasLetterOrDigit(lyric)) lyricLine(g, f, lyric, lv, lyricPos, ly, playing, aLyr, dt);
            else {
                long from = lv == null ? 0 : lv.start(), to = lv == null ? Lyrics.firstAt() : lv.end();
                dots(g, aw / 2f, ly + 3.5f, to > from ? clamp01((lyricPos - from) / (float) (to - from)) : 0, playing, aLyr, now);
            }
        }

        if (aPop > 0.02f && pp != null) {
            float x = aw / 2f - popW / 2f + PAD, pa = aPop * clamp01((aw - popW + 4) / 6f);
            int ic = alpha(pp.kind == 5 || pp.kind == 0 ? MU : W, pa);
            icon(g, pp.kind, x + 6, cy, ic, pp.value);
            x += 18;
            if (pp.kind == 5) {
                slider(g, x, x + 90, cy, pp.value / 100f, 0, pa);
                String pc = pp.value == 0 ? "Muted" : pp.value + "%";
                text(g, f, pc, x + 96 + f.width("Muted") - f.width(pc), cy - 3.5f, 1, MU, pa);
            } else {
                text(g, f, pLabel, x, cy - 3.5f, 1, W, pa);
                if (!pSub.isEmpty()) {
                    x += f.width(pLabel);
                    text(g, f, " | ", x, cy - 3.5f, 1, FA, pa);
                    text(g, f, pSub, x + f.width(" | "), cy - 3.5f, 1, MU, pa);
                }
            }
        }

        boolean cursor = false;
        if (aOpen > 0.02f && t != null) {
            float top = hdrOn ? HDR : 0, a = aOpen;
            double[] m = live ? mouse(mc, x0, y0) : new double[]{-1, -1};
            NowPlaying.art(g, LARGE, PAD, top + 4, BIG_ART, ppu, a, 0xFF3A3A3F);
            float textW = aw - P_TEXT - PAD - WAVE_W - 6;
            text(g, f, fit(f, clean(t.title()), textW), P_TEXT, top + 5, 1, W, a);
            text(g, f, fit(f, clean(t.artist()), textW), P_TEXT, top + 15, 1, MU, a);
            bars(g, snap(aw - PAD - WAVE_W), top + 14, 8, 1, 1, a, now);
            String el = t.dur() > 0 ? time(pos) : "-", rem = t.dur() > 0 ? "-" + time(t.dur() - pos) : "-";
            text(g, f, el, PAD, top + SEEK_Y - 3.5f, 1, MU, a);
            text(g, f, rem, aw - PAD - f.width(rem), top + SEEK_Y - 3.5f, 1, MU, a);
            boolean onSeek = onBar(m, top + SEEK_Y);
            aSeekG = approach(aSeekG, scrubbing ? 1 : onSeek ? 0.5f : 0, dt, 18);
            slider(g, curL, aw - curR, top + SEEK_Y, t.dur() > 0 ? clamp01((float) pos / t.dur()) : 0, aSeekG, a);
            int hover = control(m, top);
            for (int i = 0; i < 3; i++) {
                float cx = aw / 2f + (i - 1) * CTRL_GAP;
                if (hover == i) SmoothShapes.disc(g, cx, top + CTRL_Y, CTRL_R, alpha(pressed == i ? PRESS : HOVER, a));
            }
            skip(g, aw / 2f - CTRL_GAP, top + CTRL_Y, -1, 0.58f, alpha(W, a));
            playPause(g, aw / 2f, top + CTRL_Y, playing, 0.66f, alpha(W, a));
            skip(g, aw / 2f + CTRL_GAP, top + CTRL_Y, 1, 0.58f, alpha(W, a));
            boolean onVol = false, onSpk = false;
            if (volRow) {
                int v = NowPlaying.volume();
                onSpk = Math.hypot(m[0] - SPK_X, m[1] - (top + VOL_Y)) <= 7;
                if (onSpk) SmoothShapes.disc(g, SPK_X, top + VOL_Y, 7, alpha(HOVER, a));
                speaker(g, SPK_X - 0.35f, top + VOL_Y, v == 0 ? 0 : v < 50 ? 1 : 2, alpha(onSpk ? W : MU, a));
                onVol = onBar(m, top + VOL_Y);
                aVolG = approach(aVolG, volDrag ? 1 : onVol ? 0.5f : 0, dt, 18);
                slider(g, curL, aw - curR, top + VOL_Y, v / 100f, aVolG, a);
                String pc = v == 0 ? "Muted" : v + "%";
                text(g, f, pc, aw - PAD - f.width(pc), top + VOL_Y - 3.5f, 1, MU, a);
            }
            cursor = a > 0.9f && (hover >= 0 || onSeek || onVol || onSpk || scrubbing || volDrag || onArt(m, top));
        }
        g.disableScissor();
        pose.popMatrix();
        if (live) {
            double gx = mc.mouseHandler.getScaledXPos(mc.getWindow()), gy = mc.mouseHandler.getScaledYPos(mc.getWindow());
            boolean in = !gone && gx >= x0 - 2 && gx <= x0 + aw * sc + 2 && gy >= Math.max(0, y0) - 2 && gy <= y0 + ah * sc + 2;
            if (in) { hovered = true; leaveAt = 0; }
            else if (hovered) { hovered = false; leaveAt = now + 350; }
            if (cursor) g.requestCursor(CursorTypes.POINTING_HAND);
        } else {
            hovered = false;
            leaveAt = 0;
            scrubbing = volDrag = false;
            pressed = -1;
        }
        lastX0 = x0;
        lastY0 = y0;
        lastTop = hdrOn ? HDR : 0;
        lastOpen = aOpen > 0.9f;
        lastVolRow = volRow;
    }

    private static final float[] PX = new float[160], PY = new float[160];
    private static final int[] PC = new int[160];
    private static int pn;

    private static void pt(float x, float y) {
        if (pn > 0 && Math.abs(PX[pn - 1] - x) < 1e-3f && Math.abs(PY[pn - 1] - y) < 1e-3f) return;
        if (pn > 0 && Math.abs(PX[0] - x) < 1e-3f && Math.abs(PY[0] - y) < 1e-3f) return;
        PX[pn] = x;
        PY[pn++] = y;
    }

    private static void cubic(float x0, float y0, float x1, float y1, float x2, float y2, float x3, float y3) {
        for (int i = 0; i <= 18; i++) {
            float t = i / 18f, u = 1 - t;
            pt(u * u * u * x0 + 3 * u * u * t * x1 + 3 * u * t * t * x2 + t * t * t * x3,
               u * u * u * y0 + 3 * u * u * t * y1 + 3 * u * t * t * y2 + t * t * t * y3);
        }
    }

    private static final float[] COS = new float[17], SIN = new float[17];

    static {
        for (int i = 0; i <= 16; i++) {
            double t = i / 16.0 * Math.PI / 2;
            COS[i] = (float) Math.cos(t);
            SIN[i] = (float) Math.sin(t);
        }
    }

    private static void corner(float cx, float cy, float sx, float sy, float e, boolean down) {
        for (int i = 0; i <= 16; i++) {
            int j = down ? 16 - i : i;
            pt(cx + sx * e * COS[j], cy + sy * e * SIN[j]);
        }
    }

    private static int outline(float top) {
        pn = 0;
        float h = ah - top, rr = Math.min((R + (R_OPEN - R) * aOpen) * radiusK, ah / 2);
        float sw = SH * 1.7f * (1 - aFloat), b = -sw + rr * aFloat;
        float a = SH * (1 - aFloat) + (-top) + rr * aFloat;
        float e = Math.min(rr, Math.min(aw / 2, h / 2));
        a = Math.min(a, Math.max(0, h - e));
        float k = 0.62f + (0.552f - 0.62f) * aFloat;
        cubic(aw - b, top, aw - b * (1 - k), top, aw, top + a * (1 - k), aw, top + a);
        corner(aw - e, ah - e, 1, 1, e, false);
        corner(e, ah - e, -1, 1, e, true);
        cubic(0, top + a, 0, top + a * (1 - k), b * (1 - k), top, b, top);
        return pn;
    }

    private static int mixA(int a, int b, float t) {
        t = clamp01(t);
        int aa = a >>> 24, ba = b >>> 24;
        return Math.round(aa + (ba - aa) * t) << 24 | mix(a, b, t) & 0xFFFFFF;
    }

    private static float lastX0, lastY0, lastTop;
    private static boolean lastOpen, lastVolRow;

    private static void dots(GuiGraphicsExtractor g, float cx, float cy, float progress, boolean playing, float a, long now) {
        float breathe = playing ? 0.12f * (float) Math.sin(now / 420.0) : 0;
        for (int i = 0; i < 3; i++) {
            float lit = clamp01(progress * 3 - i);
            float rad = 2f * (1 + breathe + 0.15f * lit);
            SmoothShapes.disc(g, cx + (i - 1) * 7, cy, rad, alpha(mix(FA, W, lit), a * (0.45f + 0.55f * lit)));
        }
    }

    private static String marqueeText = "";
    private static long marqueeAt;

    private static void marquee(GuiGraphicsExtractor g, Font f, String s, float x, float y, float w, int color, float a, long now) {
        float full = f.width(s), over = full - w;
        if (over <= 0) { text(g, f, s, x, y, 1, color, a); return; }
        if (!s.equals(marqueeText)) { marqueeText = s; marqueeAt = now; }
        float pause = 1500, move = over / 20f * 1000, cycle = 2 * (pause + move), p = (now - marqueeAt) % (long) cycle;
        float off = p < pause ? 0 : p < pause + move ? (p - pause) / move * over : p < 2 * pause + move ? over : over - (p - 2 * pause - move) / move * over;
        g.enableScissor((int) Math.floor(x), 0, (int) Math.ceil(x + w), (int) Math.ceil(HDR));
        text(g, f, s, x - off, y, 1, color, a);
        g.disableScissor();
    }

    private static String lyricText = "";
    private static float lyricOff;
    private static String splitLine;
    private static String[] splitWords;
    private static int[] splitSyl;
    private static int splitSylTotal;

    private static boolean hasLetterOrDigit(String s) {
        for (int i = 0; i < s.length(); ) {
            int cp = s.codePointAt(i);
            if (Character.isLetterOrDigit(cp)) return true;
            i += Character.charCount(cp);
        }
        return false;
    }

    private static int syllables(String word) {
        String w = word.toLowerCase(Locale.ROOT);
        int n = 0;
        boolean vowel = false;
        for (int i = 0; i < w.length(); i++) {
            boolean v = "aeiouy".indexOf(w.charAt(i)) >= 0;
            if (v && !vowel) n++;
            vowel = v;
        }
        if (n > 1 && w.endsWith("e") && !w.endsWith("le")) n--;
        return Math.max(1, n);
    }

    private static int accent(int tint) {
        int r = tint >> 16 & 0xFF, gr = tint >> 8 & 0xFF, b = tint & 0xFF;
        return Math.max(r, Math.max(gr, b)) - Math.min(r, Math.min(gr, b)) < 48 ? 0xFFBD93F9 : tint;
    }

    private static void lyricLine(GuiGraphicsExtractor g, Font f, String line, Lyrics.View v, long pos, float y, boolean playing, float a, float dt) {
        if (!line.equals(splitLine)) {
            String[] split = line.split(" ");
            int[] count = new int[split.length];
            int sum = 0;
            for (int i = 0; i < split.length; i++) { count[i] = syllables(split[i]); sum += count[i]; }
            splitWords = split;
            splitSyl = count;
            splitSylTotal = sum;
            splitLine = line;
        }
        String[] words = splitWords;
        float total = f.width(line), avail = aw - PAD * 2, space = f.width(" ");
        long span = Math.max(400, v.end() - v.start());
        int cur = words.length - 1;
        if (v.words() != null && v.words().length == words.length) {
            cur = 0;
            for (int i = 0; i < words.length; i++) if (v.words()[i] <= pos) cur = i;
        } else {
            int sylTotal = splitSylTotal;
            int[] syl = splitSyl;
            float per = Math.min(0.9f * span / Math.max(1, sylTotal), 420f), elapsed = pos - v.start(), acc = 0;
            for (int i = 0; i < words.length; i++) {
                acc += syl[i] * per;
                if (elapsed < acc) { cur = i; break; }
            }
        }
        boolean scroll = total > avail;
        float off = 0;
        if (scroll) {
            float start = 0;
            for (int i = 0; i < cur; i++) start += f.width(words[i]) + space;
            float target = Math.max(0, Math.min(total - avail, start + f.width(words[cur]) / 2f - avail / 2f));
            if (!line.equals(lyricText)) lyricOff = 0;
            lyricOff = approach(lyricOff, target, dt, 6);
            off = lyricOff;
            g.enableScissor((int) PAD, (int) Math.floor(y - 1), (int) Math.ceil(aw - PAD), (int) Math.ceil(y + 10));
        }
        lyricText = line;
        float x = scroll ? PAD - off : aw / 2f - total / 2f;
        int now = ownAccent ? ACC : accent(NowPlaying.tint());
        for (int i = 0; i < words.length; i++) {
            int c = !playing ? MU : i < cur ? W : i == cur ? now : MU;
            float ww = f.width(words[i]), wa = a;
            if (scroll) wa *= clamp01(Math.min(x + ww / 2f - PAD, aw - PAD - x - ww / 2f) / 18f + 0.15f);
            text(g, f, words[i], x, y, 1, c, wa);
            x += ww + space;
        }
        if (scroll) g.disableScissor();
    }

    private static float packed(float l, float m, float r) {
        int n = (l > 0 ? 1 : 0) + (m > 0 ? 1 : 0) + (r > 0 ? 1 : 0);
        return n == 0 ? 0 : PAD * 2 + l + m + r + GAP * (n - 1);
    }

    private static double[] mouse(Minecraft mc, float x0, float y0) {
        return new double[]{(mc.mouseHandler.getScaledXPos(mc.getWindow()) - x0) / sc, (mc.mouseHandler.getScaledYPos(mc.getWindow()) - y0) / sc};
    }

    private static boolean onBar(double[] m, float y) {
        return m[0] >= curL - 2 && m[0] <= aw - curR + 2 && Math.abs(m[1] - y) <= 5;
    }

    private static boolean onArt(double[] m, float top) {
        return m[0] >= PAD && m[0] <= PAD + BIG_ART && m[1] >= top + 4 && m[1] <= top + 4 + BIG_ART;
    }

    private static int control(double[] m, float top) {
        for (int i = 0; i < 3; i++) {
            if (Math.hypot(m[0] - (aw / 2f + (i - 1) * CTRL_GAP), m[1] - (top + CTRL_Y)) <= CTRL_R) return i;
        }
        return -1;
    }

    public static String time(long ms) {
        long sec = Math.max(0, ms / 1000), h = sec / 3600, m = sec / 60 % 60;
        return h > 0 ? String.format(Locale.ROOT, "%d:%02d:%02d", h, m, sec % 60) : String.format(Locale.ROOT, "%d:%02d", m, sec % 60);
    }

    private static void bars(GuiGraphicsExtractor g, float x, float cy, float max, float bw, float gap, float a, long now) {
        float tt = (now % 100_000) / 1000f;
        int c = alpha(mix(MU, ownAccent ? ACC : NowPlaying.tint(), aWave), a);
        for (int i = 0; i < PHASE.length; i++) {
            float lvl = 0.5f + 0.3f * (float) Math.sin(tt * (5.1f + i * 1.3f) + PHASE[i]) + 0.2f * (float) Math.sin(tt * (8.7f - i) + PHASE[i] * 2);
            float bh = Math.max(bw, max * lvl * aWave);
            float bx = x + i * (bw + gap);
            SmoothShapes.rect(g, bx, cy - bh / 2f, bx + bw, cy + bh / 2f, bw / 2f, c);
        }
    }

    private static int mix(int a, int b, float t) {
        t = clamp01(t);
        int ar = a >> 16 & 0xFF, ag = a >> 8 & 0xFF, ab = a & 0xFF, br = b >> 16 & 0xFF, bg = b >> 8 & 0xFF, bb = b & 0xFF;
        return 0xFF000000 | Math.round(ar + (br - ar) * t) << 16 | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
    }

    private static float aSeekG, aVolG;
    private static float curL = 33, curR = 37, fpsHold, pingHold;
    private static long fpsShrinkAt, pingShrinkAt;

    private static float hold(float want, float cur, long now, boolean ping) {
        long at = ping ? pingShrinkAt : fpsShrinkAt;
        if (want >= cur) { if (ping) pingShrinkAt = 0; else fpsShrinkAt = 0; return want; }
        if (at == 0) { if (ping) pingShrinkAt = now + 2000; else fpsShrinkAt = now + 2000; return cur; }
        if (now < at) return cur;
        if (ping) pingShrinkAt = 0; else fpsShrinkAt = 0;
        return want;
    }

    private static void slider(GuiGraphicsExtractor g, float x0, float x1, float y, float frac, float grow, float a) {
        float bh = 1.5f + 0.5f * grow;
        SmoothShapes.rect(g, x0, y - bh, x1, y + bh, bh, alpha(TRACK, a));
        float kx = x0 + KNOB_I + (x1 - x0 - 2 * KNOB_I) * clamp01(frac);
        int fill = alpha(W, a);
        SmoothShapes.rect(g, x0, y - bh, kx, y + bh, bh, 0, 0, bh, fill, fill, false, 0f);
        float kw = (KNOB_W + 3 * grow) / 2f, kh = (KNOB_H + 2 * grow) / 2f;
        SmoothShapes.halo(g, kx - kw, y - kh + 0.5f, kx + kw, y + kh + 0.5f, kh, 1.5f, alpha(0x59000000, a));
        SmoothShapes.rect(g, kx - kw, y - kh, kx + kw, y + kh, kh, fill);
    }

    private static float barFrac(double mx) {
        return clamp01((float) (mx - curL - KNOB_I) / (aw - curR - curL - 2 * KNOB_I));
    }

    private static void icon(GuiGraphicsExtractor g, int kind, float cx, float cy, int c, int value) {
        switch (kind) {
            case 1 -> playPause(g, cx, cy, false, 0.55f, c);
            case 2 -> playPause(g, cx, cy, true, 0.55f, c);
            case 3 -> skip(g, cx, cy, 1, 0.5f, c);
            case 4 -> skip(g, cx, cy, -1, 0.5f, c);
            case 5 -> speaker(g, cx, cy, value == 0 ? 0 : value < 50 ? 1 : 2, c);
            default -> speaker(g, cx, cy, 0, c);
        }
    }

    private static void playPause(GuiGraphicsExtractor g, float cx, float cy, boolean playing, float k, int c) {
        if (playing) {
            SmoothShapes.rect(g, cx - 6.2f * k, cy - 8 * k, cx - 1.6f * k, cy + 8 * k, 1.3f * k, c);
            SmoothShapes.rect(g, cx + 1.6f * k, cy - 8 * k, cx + 6.2f * k, cy + 8 * k, 1.3f * k, c);
        } else {
            tri(g, cx - 6.4f * k, cy - 8 * k, cx - 6.4f * k, cy + 8 * k, cx + 7.8f * k, cy, 1.4f * k, c);
        }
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
        if (waves == 0) {
            SmoothShapes.line(g, cx + 2.2f, cy - 2, cx + 5.4f, cy + 2, 0.9f, c);
            SmoothShapes.line(g, cx + 5.4f, cy - 2, cx + 2.2f, cy + 2, 0.9f, c);
            return;
        }
        float[] from = {-0.8f}, to = {0.8f};
        int[] col = {c};
        SmoothShapes.ring(g, cx - 1, cy, 3.2f, 4f, from, to, col);
        if (waves > 1) SmoothShapes.ring(g, cx - 1, cy, 5.4f, 6.2f, from, to, col);
    }

    private static boolean click(double x, double y, int button) {
        if (button != InputConstants.MOUSE_BUTTON_LEFT || !st().nowPlaying || !lastOpen) return false;
        NowPlaying.Track t = NowPlaying.track();
        if (t == null) return false;
        double[] m = {(x - lastX0) / sc, (y - lastY0) / sc};
        if (m[0] < 0 || m[0] > aw || m[1] < 0 || m[1] > ah) return false;
        float top = lastTop;
        if (onBar(m, top + SEEK_Y) && t.dur() > 0) {
            scrubbing = true;
            scrub = barFrac(m[0]);
            return true;
        }
        if (lastVolRow && onBar(m, top + VOL_Y)) {
            volDrag = true;
            NowPlaying.setVolume(Math.round(barFrac(m[0]) * 100));
            return true;
        }
        if (lastVolRow && Math.hypot(m[0] - SPK_X, m[1] - (top + VOL_Y)) <= 7) {
            boolean f = st().notchPopups;
            st().notchPopups = false;
            volume(0);
            st().notchPopups = f;
            return true;
        }
        int c = control(m, top);
        if (c >= 0) {
            pressed = c;
            boolean f = st().notchPopups;
            st().notchPopups = false;
            media(c == 0 ? 2 : c == 1 ? 0 : 1);
            st().notchPopups = f;
            return true;
        }
        if (onArt(m, top)) Util.nonCriticalIoPool().execute(() -> SDLMisc.SDL_OpenURL("spotify:"));
        return true;
    }

    private static boolean drag(double x) {
        if (!scrubbing && !volDrag) return false;
        float frac = barFrac((x - lastX0) / sc);
        if (volDrag) NowPlaying.setVolume(Math.round(frac * 100));
        else scrub = frac;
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
        NowPlaying.Track t = NowPlaying.track();
        if (t != null) NowPlaying.seek((long) (scrub * t.dur()));
        return true;
    }
}
