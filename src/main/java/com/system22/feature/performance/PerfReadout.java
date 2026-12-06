package com.system22.feature.performance;

import com.system22.data.DataStore;
import com.system22.util.Background;
import com.system22.util.DevMode;
import com.system22.util.ErrorReport;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.Locale;

public final class PerfReadout {

    public static final int TICK = 0, WORLD = 1, GUI = 2, PRESENT = 3, LIMITER = 4;
    public static final int ENTITIES_CULLED = 0, STANDS_SKIPPED = 1, ARROWS_HIDDEN = 2, PLAYERS_REDUCED = 3, NAMES_HIDDEN = 4;
    private static final String[] PHASES = {"Tick", "World", "GUI", "Submit/Present", "Limiter"};
    private static final int N = PHASES.length;
    private static final DateTimeFormatter FILE = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
    private static final DateTimeFormatter ROW = DateTimeFormatter.ofPattern("HH:mm:ss");

    public static volatile boolean on;
    public static int roomsDrawn, roomsTotal, sectionsCulled;
    public static final int[] counters = new int[5];

    private static final long[] start = new long[N], frame = new long[N], sum = new long[N], max = new long[N];
    private static long[] frames = new long[512], sorted = new long[512];
    private static int frameCount, frameSections, ticks;
    private static long lastFrame, secondStart;
    private static String[] lines = {};
    private static Path csv;

    private PerfReadout() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(mc -> { if (on) ticks++; });
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "perf_readout"),
            ErrorReport.hud("E2000", "Performance Readout HUD", (g, delta) -> {
                if (!on) return;
                Minecraft mc = Minecraft.getInstance();
                if (mc.gui.hud.isHidden() || lines.length == 0) return;
                int w = 0;
                for (String l : lines) w = Math.max(w, mc.font.width(l));
                g.fill(2, 2, 8 + w, 6 + lines.length * 10, 0xA0000000);
                for (int i = 0; i < lines.length; i++) g.text(mc.font, lines[i], 5, 5 + i * 10, i == 0 ? 0xFFFFFFFF : 0xFFC8C8C8, false);
            }));
    }

    public static void begin(int phase) {
        start[phase] = System.nanoTime();
    }

    public static void end(int phase) {
        if (start[phase] == 0) return;
        frame[phase] += System.nanoTime() - start[phase];
        start[phase] = 0;
    }

    public static void sectionCulled() {
        frameSections++;
    }

    public static void frameStart() {
        boolean want = DataStore.settings.perfReadout && DevMode.isActive();
        if (want != on) {
            on = want;
            reset();
            PerfCost.clear();
            csv = null;
            if (!on) lines = new String[0];
        }
        if (!on) return;
        long now = System.nanoTime();
        if (lastFrame != 0) {
            if (frameCount == frames.length) {
                frames = Arrays.copyOf(frames, frameCount * 2);
                sorted = new long[frameCount * 2];
            }
            frames[frameCount++] = now - lastFrame;
            for (int i = 0; i < N; i++) {
                sum[i] += frame[i];
                if (frame[i] > max[i]) max[i] = frame[i];
            }
        }
        Arrays.fill(frame, 0);
        if (frameSections > 0) sectionsCulled = frameSections;
        frameSections = 0;
        lastFrame = now;
        if (secondStart == 0) secondStart = now;
        if (now - secondStart >= 1_000_000_000L && frameCount > 0) {
            publish(now - secondStart);
            reset();
            secondStart = now;
        }
    }

    private static void reset() {
        Arrays.fill(sum, 0);
        Arrays.fill(max, 0);
        Arrays.fill(counters, 0);
        frameCount = 0;
        ticks = 0;
        if (!on) {
            lastFrame = 0;
            secondStart = 0;
        }
    }

    private static void publish(long windowNs) {
        int n = frameCount;
        System.arraycopy(frames, 0, sorted, 0, n);
        Arrays.sort(sorted, 0, n);
        long total = 0;
        for (int i = 0; i < n; i++) total += sorted[i];
        int slow = Math.max(1, n / 100);
        long slowSum = 0;
        for (int i = n - slow; i < n; i++) slowSum += sorted[i];
        double fps = n * 1e9 / windowNs;
        double low = slow * 1e9 / slowSum;
        double avg = total / (double) n / 1e6, worst = sorted[n - 1] / 1e6;

        StringBuilder cell = DataStore.settings.perfReadoutCsv ? new StringBuilder() : null;
        String[] cost = PerfCost.publish(windowNs, n, ticks, cell);
        String[] out = new String[N + 8 + cost.length];
        out[0] = String.format(Locale.US, "%.0f FPS | 1%% low %.0f | frame %.2f ms (worst %.2f)", fps, low, avg, worst);
        for (int i = 0; i < N; i++)
            out[i + 1] = String.format(Locale.US, "%s %.2f ms (worst %.2f)", PHASES[i], sum[i] / (double) n / 1e6, max[i] / 1e6);
        out[N + 1] = "Rooms drawn " + roomsDrawn + "/" + roomsTotal;
        out[N + 2] = "Sections culled " + sectionsCulled;
        out[N + 3] = String.format(Locale.US, "Entities culled %.1f per frame", counters[ENTITIES_CULLED] / (double) n);
        out[N + 4] = "Armour stands skipped " + counters[STANDS_SKIPPED] + "/s";
        out[N + 5] = String.format(Locale.US, "Arrows hidden %.1f per frame", counters[ARROWS_HIDDEN] / (double) n);
        out[N + 6] = String.format(Locale.US, "Far players reduced %.1f per frame", counters[PLAYERS_REDUCED] / (double) n);
        out[N + 7] = String.format(Locale.US, "Names hidden %.1f per frame", counters[NAMES_HIDDEN] / (double) n);
        System.arraycopy(cost, 0, out, N + 8, cost.length);
        lines = out;

        if (cell != null) writeCsv(fps, low, avg, worst, n, cell);
        else csv = null;
    }

    private static void writeCsv(double fps, double low, double avg, double worst, int n, StringBuilder cost) {
        StringBuilder row = new StringBuilder();
        boolean header = csv == null;
        if (header) {
            csv = FabricLoader.getInstance().getConfigDir().resolve("System22").resolve("perf")
                .resolve("perf-" + LocalDateTime.now().format(FILE) + ".csv");
            row.append("time,fps,low1,frame_avg_ms,frame_worst_ms");
            for (String p : PHASES) {
                String k = p.toLowerCase(Locale.ROOT).replace('/', '_');
                row.append(',').append(k).append("_avg_ms,").append(k).append("_worst_ms");
            }
            row.append(",rooms_drawn,rooms_total,sections_culled,entities_culled_per_frame,stands_skipped_per_s,arrows_hidden_per_frame,far_players_reduced_per_frame,names_hidden_per_frame,hooks_ms_per_s,hooks_ms_per_s_by_code\n");
        }
        row.append(LocalDateTime.now().format(ROW));
        row.append(String.format(Locale.US, ",%.1f,%.1f,%.3f,%.3f", fps, low, avg, worst));
        for (int i = 0; i < N; i++) row.append(String.format(Locale.US, ",%.3f,%.3f", sum[i] / (double) n / 1e6, max[i] / 1e6));
        row.append(',').append(roomsDrawn).append(',').append(roomsTotal).append(',').append(sectionsCulled)
            .append(String.format(Locale.US, ",%.1f,%d,%.1f,%.1f,%.1f,", counters[ENTITIES_CULLED] / (double) n, counters[STANDS_SKIPPED], counters[ARROWS_HIDDEN] / (double) n,
                counters[PLAYERS_REDUCED] / (double) n, counters[NAMES_HIDDEN] / (double) n)).append(cost).append('\n');
        Path file = csv;
        String text = row.toString();
        Background.IO.execute(() -> {
            try {
                Files.createDirectories(file.getParent());
                Files.writeString(file, text, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Throwable t) {
                ErrorReport.send("E2003", "Performance Readout CSV", t);
            }
        });
    }
}
