package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

public final class StormDeathTime {

    private StormDeathTime() {}

    private static final String START_KEY  = "Pathetic Maxor";
    private static final String ENRAGE_KEY = "Storm is enraged!";
    private static final String END_KEY    = "Who dares trespass";
    private static final long   TICK_MS    = 50L;
    private static final String PREVIEW    = "35.25";
    private static final long   DISPLAY_MS = 2000L;

    private static volatile boolean counting = false;
    private static boolean announced = false;
    private static final AtomicInteger ticks = new AtomicInteger();
    private static long    deathMs   = -1;
    private static long    shownAt   = 0;
    private static String  floor     = null;

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "storm_death_time"), ErrorReport.hud("E763", "Storm Death Time HUD", (g, delta) -> {
            if (!hudEnabled() || !showing()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            renderAt(g, mc, DataStore.stormDeathTimerHud.x, DataStore.stormDeathTimerHud.y, DataStore.stormDeathTimerHud.scale, false);
        }));
    }

    public static boolean hudEnabled() {
        return DataStore.settings.stormDeathTime && DataStore.settings.stormDeathTimeHud;
    }

    private static boolean showing() {
        return deathMs >= 0 && System.currentTimeMillis() - shownAt < DISPLAY_MS;
    }

    public static void onServerTick() {
        if (counting) ticks.incrementAndGet();
    }

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.stormDeathTime) return;
        if (raw == null || raw.isEmpty()) return;

        String msg = ChatUtil.stripColor(raw);

        if (msg.contains(START_KEY)) {
            ticks.set(0);
            deathMs   = -1;
            shownAt   = 0;
            counting  = true;
            announced = false;
            floor     = DungeonState.isMasterMode() ? "M7" : "F7";
            return;
        }

        if (msg.contains(END_KEY)) {
            counting = false;
            return;
        }

        if (!counting || announced) return;
        if (!msg.contains(ENRAGE_KEY)) return;

        counting  = false;
        announced = true;
        deathMs   = (long) ticks.get() * TICK_MS;
        if (deathMs <= 0) ErrorReport.alert("E1411", "Storm Death Time", "no server ticks counted before the enrage line, floor=" + floor);
        shownAt   = System.currentTimeMillis();
        announce(deathMs);
    }

    public static void onWorldLoad()  { reset(); }
    public static void onDisconnect() { reset(); }

    private static void reset() {
        counting  = false;
        announced = false;
        ticks.set(0);
        deathMs   = -1;
        shownAt   = 0;
        floor     = null;
    }

    private static void announce(long ms) {
        String  key  = floor != null ? floor : "F7";
        long    prev = getPb(key);
        boolean real = TrackerSplits.plausible(TrackerSplits.STORM_KILL, ms);
        if (ms > 0 && !real)
            ErrorReport.alert("E1418", "Storm Death Time", key + " Storm died " + ms + "ms after the start line, under the "
                    + TrackerSplits.minMs(TrackerSplits.STORM_KILL) + "ms minimum, not saved as a personal best");
        boolean isPb = real && (prev <= 0 || ms < prev);
        if (isPb && DungeonState.noSave())
            ErrorReport.alpha("E1012", "Storm Death Time", key + " personal best " + ms + "ms shown but not saved (saved: " + prev + "ms)");
        else if (isPb) setPb(key, ms);

        String line = "§fStorm died in §b" + TrackerSplits.fmtTime(ms) + "s§f.";
        if (isPb) line += " §d§lPB!";

        StringBuilder hover = new StringBuilder("§bPersonal Best");
        hover.append('\n').append(pbRow("F7", key));
        hover.append('\n').append(pbRow("M7", key));
        if (isPb && prev > 0) {
            hover.append("\n§7Previous §c").append(TrackerSplits.fmtTime(prev)).append("s")
                 .append(" §8(").append(String.format(Locale.US, "%+.2f", (ms - prev) / 1000.0)).append(")");
        }

        ChatUtil.msgHover(line, hover.toString());
    }

    private static String pbRow(String key, String current) {
        long pb = getPb(key);
        return (key.equals(current) ? "§b" : "§7") + key + " " + (pb > 0 ? "§a" + TrackerSplits.fmtTime(pb) + "s" : "§8--");
    }

    private static long getPb(String key) {
        return "M7".equals(key) ? DataStore.stormDeathPbM7 : DataStore.stormDeathPbF7;
    }

    private static void setPb(String key, long ms) {
        if ("M7".equals(key)) DataStore.stormDeathPbM7 = ms;
        else                  DataStore.stormDeathPbF7 = ms;
        DataStore.savePbs();
    }

    private static String currentText() {
        return TrackerSplits.fmtTime(Math.max(0, deathMs));
    }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc,
                                 float x, float y, float scale, boolean editMode) {
        String txt = editMode ? PREVIEW : currentText();
        GuiUtil.drawScaled(g, mc, txt, x, y, scale, DataStore.settings.stormDeathTimeColor, false);
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        renderAt(g, mc, DataStore.stormDeathTimerHud.x, DataStore.stormDeathTimerHud.y, DataStore.stormDeathTimerHud.scale, true);
    }

    public static int previewWidth(Minecraft mc) { return mc.font.width(PREVIEW); }
}
