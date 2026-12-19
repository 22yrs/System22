package com.system22.feature.general;

import com.mojang.blaze3d.platform.InputConstants;
import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.gui.ui.Theme;
import com.system22.util.ChatUtil;
import com.system22.util.ColorUtil;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import com.system22.util.Location;
import com.system22.util.SmoothShapes;
import com.system22.util.TimeParseUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

public final class DailyReminders {

    private DailyReminders() {}

    private static final ZoneId HYPIXEL_ZONE = ZoneId.of("America/New_York");
    private static final long DAY_MS = 86_400_000L;
    private static final int CHECK_TICKS = 100;

    private static final Pattern EXPERIMENT = Pattern.compile("^You claimed the (?:Superpairs|Chronomatron|Ultrasequencer) rewards!$");
    private static final Pattern COMMISSION = Pattern.compile("^[A-Z0-9][A-Z0-9' ]+ Commission Complete! Visit the King to claim your rewards!$");
    private static final Pattern COMMISSION_HOTF = Pattern.compile("^\\+[\\d,.]+ HOTF Exp \\(Daily Bonus\\)$");
    private static final Pattern PEARL = Pattern.compile("^(?:Your Matriarch Cubs attribute has granted you \\d+ additional Heavy Pearls?!|Find a way to reach the top of the stomach!)$");
    private static final Pattern CAKE = Pattern.compile("^(?:Big )?Yum! You (?:gain|refresh) \\+[\\d,.]+\\S*\\s.+ for 48 hours!$");

    private enum Task {
        EXPERIMENTS("experiments", "Experimentation Table", DAY_MS, 0),
        COMMISSIONS("commissions", "Commission Bonus (HOTM)", 0, 4),
        COMMISSIONS_HOTF("commissionsHotf", "Commission Bonus (HOTF)", 0, 3),
        PEARLS("pearls", "Heavy Pearls", DAY_MS, 0),
        CAKES("cakes", "Century Cakes", 2 * DAY_MS, 0),
        FETCHUR("fetchur", "Fetchur", 0, 1);

        final String id;
        final String label;
        final long rolling;
        final int perDay;

        Task(String id, String label, long rolling, int perDay) {
            this.id = id;
            this.label = label;
            this.rolling = rolling;
            this.perDay = perDay;
        }

        boolean on(Settings s) {
            return switch (this) {
                case EXPERIMENTS -> s.dailyRemindExperiments;
                case COMMISSIONS, COMMISSIONS_HOTF -> s.dailyRemindCommissions;
                case PEARLS -> s.dailyRemindPearls;
                case CAKES -> s.dailyRemindCakes;
                case FETCHUR -> s.dailyRemindFetchur;
            };
        }
    }

    private static final long HOUR_MS = 3_600_000L;
    private static final long DA_OFFSET_MS = 55 * 60_000L;
    private static final String DA_ID = "darkauction";
    private static final int HUD_TICKS = 20;
    private static final float PAD = 6, ROW = 11, HEAD = 13, R = 6;
    private static final int READY = 0xFF55FF55;

    private record Row(String label, String status, boolean ready) {}

    private static final List<Row> EXAMPLE = List.of(
            new Row("Experimentation Table", "Ready", true),
            new Row("Commission Bonus (HOTM)", "2/4", false),
            new Row("Century Cakes", "31h 12m", false),
            new Row("Dark Auction", "in 23m", false));

    private static final long REPEAT_MIN_MS = 60_000L;
    private static final long REPEAT_DEFAULT_MS = 5 * 60_000L;

    private static int ticks;
    private static volatile List<Row> rows = List.of();
    private static boolean keyHeld;
    private static String repeatText;
    private static long repeatMs = REPEAT_DEFAULT_MS;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E1520", "Daily Reminders", DailyReminders::tick));
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "daily_reminders"), ErrorReport.hud("E1521", "Daily Reminders HUD", (g, delta) -> {
            Settings s = DataStore.settings;
            if (!s.dailyReminders || !s.dailyRemindHud || rows.isEmpty()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            draw(g, mc, rows);
        }));
    }

    private static List<Row> buildRows(Settings s, long now) {
        List<Row> out = new ArrayList<>();
        for (Task t : Task.values()) {
            if (!t.on(s)) continue;
            long[] v = DataStore.daily.get(t.id);
            if (t.perDay > 0) {
                int done = v != null && v[2] == dayOf(now) ? (int) v[1] : 0;
                if (done >= t.perDay) out.add(new Row(t.label, "Done", false));
                else if (t.perDay == 1) out.add(new Row(t.label, "Ready", true));
                else out.add(new Row(t.label, done + "/" + t.perDay, done == 0));
                continue;
            }
            if (v == null || v[0] <= 0) {
                out.add(new Row(t.label, "Not seen", false));
                continue;
            }
            long left = v[0] + t.rolling - now;
            out.add(left <= 0 ? new Row(t.label, "Ready", true) : new Row(t.label, duration(left), false));
        }
        if (s.dailyRemindDarkAuction) {
            long start = nextDarkAuction(now);
            long left = start - now;
            out.add(left > HOUR_MS - 5 * 60_000L ? new Row("Dark Auction", "Now", true) : new Row("Dark Auction", "in " + duration(left), false));
        }
        return out;
    }

    private static long nextDarkAuction(long now) {
        long da = now - Math.floorMod(now, HOUR_MS) + DA_OFFSET_MS;
        return now >= da ? da + HOUR_MS : da;
    }

    private static String duration(long ms) {
        long m = Math.max(1, (ms + 59_999) / 60_000);
        if (m < 60) return m + "m";
        long h = m / 60;
        return h + "h " + (m % 60) + "m";
    }

    private static float width(Minecraft mc, List<Row> list) {
        float w = mc.font.width("Daily Tasks") + 2 * PAD;
        for (Row r : list) w = Math.max(w, mc.font.width(r.label) + 12 + mc.font.width(r.status) + 2 * PAD);
        return (float) Math.ceil(w);
    }

    private static float height(int n) {
        return PAD + HEAD + n * ROW + PAD - 2;
    }

    private static void draw(GuiGraphicsExtractor g, Minecraft mc, List<Row> list) {
        Theme T = Theme.current();
        float w = width(mc, list), h = height(list.size());
        float sc = GuiUtil.clampScale(DataStore.dailyHud.scale);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(DataStore.dailyHud.x, DataStore.dailyHud.y);
        pose.scale(sc, sc);
        SmoothShapes.rect(g, 0, 0, w, h, R, T.light ? 0xD9F6F6F9 : 0xB80E0E12);
        SmoothShapes.stroke(g, 0, 0, w, h, R, 0.5f, T.light ? 0x26000000 : 0x26FFFFFF, T.light ? 0x14000000 : 0x14FFFFFF, 0.5f);
        g.text(mc.font, "Daily Tasks", Math.round(PAD), Math.round(PAD), T.text, false);
        int y = Math.round(PAD + HEAD);
        for (Row r : list) {
            g.text(mc.font, r.label, Math.round(PAD), y, T.muted, false);
            int sx = Math.round(w - PAD - mc.font.width(r.status));
            g.text(mc.font, r.status, sx, y, r.ready ? READY : T.text, false);
            y += Math.round(ROW);
        }
        pose.popMatrix();
    }

    private static List<Row> preview() {
        return rows.isEmpty() ? EXAMPLE : rows;
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        ErrorReport.run("E1522", "Daily Reminders HUD", () -> draw(g, mc, preview()));
    }

    public static int previewWidth(Minecraft mc) {
        return (int) width(mc, preview());
    }

    public static int previewHeight() {
        return (int) height(preview().size());
    }

    public static void onChatMessage(String msg) {
        if (!CoreLoader.isLoaded() || !DataStore.settings.dailyReminders || msg == null) return;
        String plain = ColorUtil.stripColors(msg).trim();
        if (plain.isEmpty()) return;
        long now = System.currentTimeMillis();
        if (EXPERIMENT.matcher(plain).matches()) markDone(Task.EXPERIMENTS.id, now);
        else if (PEARL.matcher(plain).matches()) markDone(Task.PEARLS.id, now);
        else if (CAKE.matcher(plain).matches()) markDone(Task.CAKES.id, now);
        else if (COMMISSION.matcher(plain).matches()) markDone(Task.COMMISSIONS.id, now);
        else if (COMMISSION_HOTF.matcher(plain).matches()) markDone(Task.COMMISSIONS_HOTF.id, now);
        else if (plain.startsWith("[NPC] Fetchur: ") && (plain.contains("thanks thats probably what i needed") || plain.contains("take some gifts!"))) markDone(Task.FETCHUR.id, now);
    }

    private static void markDone(String id, long at) {
        long[] v = DataStore.daily.computeIfAbsent(id, k -> new long[4]);
        long day = dayOf(at);
        if (v[2] != day) {
            v[1] = 0;
            v[2] = day;
        }
        v[0] = at;
        v[1]++;
        DataStore.saveDaily();
    }

    private static void tick(Minecraft mc) {
        Settings s = DataStore.settings;
        if (!CoreLoader.isLoaded() || !s.dailyReminders || mc.player == null) {
            rows = List.of();
            keyHeld = false;
            return;
        }
        int key = s.dailyRemindHudKey;
        boolean down = key >= 0 && mc.gui.screen() == null && InputConstants.isKeyDown(key);
        if (down && !keyHeld) ErrorReport.run("E1532", "Daily Reminders Toggle Key", () -> toggleHud(s));
        keyHeld = down;
        ++ticks;
        if (ticks % HUD_TICKS != 0) return;
        if (!Location.skyBlockTab()) {
            rows = List.of();
            return;
        }
        long now = System.currentTimeMillis();
        rows = s.dailyRemindHud ? buildRows(s, now) : List.of();
        if (s.dailyRemindDarkAuction) darkAuction(s, now);
        if (ticks % CHECK_TICKS != 0) return;

        List<String> ready = new ArrayList<>();
        long repeat = s.dailyRemindRepeat ? repeatInterval(s) : 0;
        for (Task t : Task.values()) {
            if (!t.on(s)) continue;
            long at = readyAt(t, now);
            if (at <= 0 || now < at) continue;
            long[] v = DataStore.daily.computeIfAbsent(t.id, k -> new long[4]);
            if (v[3] >= at && (repeat <= 0 || now - v[3] < repeat)) continue;
            v[3] = now;
            ready.add(t.label);
        }
        if (ready.isEmpty()) return;
        DataStore.saveDaily();
        String names = String.join("§7, §b", ready);
        notify(s, "§b" + names + " §7" + (ready.size() == 1 ? "is" : "are") + " ready again",
                ready.size() == 1 ? "§b" + ready.get(0) : "§b" + ready.size() + " Daily Tasks", "§7Ready again");
    }

    private static void toggleHud(Settings s) {
        s.dailyRemindHud = !s.dailyRemindHud;
        DataStore.saveSettings();
        ChatUtil.msg("Daily Tasks " + (s.dailyRemindHud ? "§ashown" : "§chidden"));
        rows = s.dailyRemindHud && Location.skyBlockTab() ? buildRows(s, System.currentTimeMillis()) : List.of();
    }

    private static long repeatInterval(Settings s) {
        try {
            String text = s.dailyRemindRepeatEvery;
            if (!Objects.equals(text, repeatText)) {
                repeatText = text;
                long ms = TimeParseUtil.parseToMs(text);
                repeatMs = ms <= 0 ? REPEAT_DEFAULT_MS : Math.max(ms, REPEAT_MIN_MS);
                if (ms < REPEAT_MIN_MS) ErrorReport.alert("E1534", "Daily Reminders Repeat", "\"" + text + "\" is not a time of 1m or more, using " + repeatMs / 60_000L + "m");
            }
            return repeatMs;
        } catch (RuntimeException t) {
            ErrorReport.send("E1533", "Daily Reminders Repeat", t);
            return 0;
        }
    }

    private static void darkAuction(Settings s, long now) {
        long start = nextDarkAuction(now - 30_000L);
        long lead = Math.round(Math.max(0, Math.min(10, s.dailyDarkAuctionLead)) * 60_000L);
        if (now < start - lead) return;
        long[] v = DataStore.daily.computeIfAbsent(DA_ID, k -> new long[4]);
        if (v[3] >= start) return;
        v[3] = start;
        DataStore.saveDaily();
        long left = start - now;
        notify(s, left < 30_000L ? "§bDark Auction §7is starting" : "§bDark Auction §7starts in " + duration(left),
                "§bDark Auction", left < 30_000L ? "§7Starting" : "§7In " + duration(left));
    }

    private static void notify(Settings s, String chat, String title, String sub) {
        ChatUtil.msg(chat);
        if (!s.dailyRemindTitle) return;
        var hud = Minecraft.getInstance().gui.hud;
        hud.setTimes(10, 60, 10);
        hud.setTitle(Component.literal(title));
        hud.setSubtitle(Component.literal(sub));
    }

    private static long readyAt(Task t, long now) {
        long[] v = DataStore.daily.get(t.id);
        if (t.rolling > 0) return v == null || v[0] <= 0 ? -1 : v[0] + t.rolling;
        long today = dayOf(now);
        if (v != null && v[2] == today && v[1] >= t.perDay) return -1;
        return LocalDate.ofEpochDay(today).atStartOfDay(HYPIXEL_ZONE).toInstant().toEpochMilli();
    }

    private static long dayOf(long ms) {
        return Instant.ofEpochMilli(ms).atZone(HYPIXEL_ZONE).toLocalDate().toEpochDay();
    }
}
