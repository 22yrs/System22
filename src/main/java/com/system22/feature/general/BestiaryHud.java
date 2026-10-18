/* Bestiary HUD is from kittycat by TurtleOnFire2: https://github.com/TurtleOnFire2/kittycat (CC0 1.0) */
package com.system22.feature.general;

import com.system22.data.DataStore;
import com.system22.util.ColorUtil;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class BestiaryHud {

    private BestiaryHud() {}

    private static final Pattern LINE = Pattern.compile("(.+) (\\d+): ([\\d,]+)/([\\d,]+)");
    private static final String EXAMPLE = "Golden Goblin 9: §b97/100 §7(97.00%) §6| 1,200/h §a| ETA 2m";
    private static final int SCAN_TICKS = 20;
    private static final int LINE_H = 10;

    private static final class Bestiary {
        int level;
        long progress, next, start, last, ticks, idle;
        boolean active;
    }

    private static final Map<String, Bestiary> bestiaries = new LinkedHashMap<>();
    private static List<String> lines = List.of();
    private static int tick;

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "bestiary_hud"), ErrorReport.hud("E777", "Bestiary HUD", (g, delta) -> {
            if (!DataStore.settings.bestiaryHud || lines.isEmpty()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            draw(g, mc, lines);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E778", "Bestiary HUD", BestiaryHud::tick));
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, world) -> {
            if (!DataStore.settings.bestiaryHudResetOnWorld) return;
            bestiaries.clear();
            lines = List.of();
        });
    }

    private static void tick(Minecraft mc) {
        if (!DataStore.settings.bestiaryHud) return;
        long timeout = (long) (DataStore.settings.bestiaryHudTimeout * 1200);
        for (Bestiary b : bestiaries.values()) {
            if (b.active) b.ticks++;
            if (++b.idle > timeout) b.active = false;
        }
        if (tick++ % SCAN_TICKS != 0 || mc.getConnection() == null) return;
        for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
            Component name = info.getTabListDisplayName();
            if (name == null) continue;
            Matcher m = LINE.matcher(ColorUtil.stripColors(name.getString()));
            if (m.find()) read(m);
        }
        lines = build();
    }

    private static void read(Matcher m) {
        long progress, next;
        int level;
        try {
            level = Integer.parseInt(m.group(2));
            progress = Long.parseLong(m.group(3).replace(",", ""));
            next = Long.parseLong(m.group(4).replace(",", ""));
        } catch (NumberFormatException e) {
            ErrorReport.alert("E1608", "Bestiary HUD", "numbers in the tab line didn't parse: " + m.group());
            return;
        }
        String name = m.group(1).trim();
        Bestiary b = bestiaries.get(name);
        if (b == null) {
            b = new Bestiary();
            b.start = progress;
            bestiaries.put(name, b);
        } else if (progress != b.last) {
            b.active = true;
            b.idle = 0;
            if (b.ticks == 0) b.start = progress;
        }
        b.level = level;
        b.progress = progress;
        b.next = next;
        b.last = progress;
    }

    private static List<String> build() {
        List<String> out = new ArrayList<>();
        for (var en : bestiaries.entrySet()) {
            Bestiary b = en.getValue();
            if (!b.active && DataStore.settings.bestiaryHudActiveOnly) continue;
            double pct = b.next > 0 ? b.progress * 100.0 / b.next : 0;
            out.add(String.format(Locale.US, "%s %d: §b%,d/%,d §7(%.2f%%)%s", en.getKey(), b.level, b.progress, b.next, pct, rate(b)));
        }
        return out;
    }

    private static String rate(Bestiary b) {
        long gained = b.progress - b.start;
        if (b.ticks == 0 || gained <= 0) return "";
        long perHour = (long) (gained * 72000.0 / b.ticks);
        if (perHour <= 0) return "";
        double eta = (b.next - b.progress) / (double) perHour;
        String etaText = eta < 1 / 60.0 ? (int) (eta * 3600) + "s" : eta < 1 ? (int) (eta * 60) + "m" : String.format(Locale.US, "%.1fh", eta);
        return String.format(Locale.US, " §6| %,d/h §a| ETA %s", perHour, etaText);
    }

    public static void resetSession() {
        for (Bestiary b : bestiaries.values()) {
            b.ticks = 0;
            b.idle = 0;
            b.active = false;
        }
        lines = build();
    }

    private static void draw(GuiGraphicsExtractor g, Minecraft mc, List<String> text) {
        float s = GuiUtil.clampScale(DataStore.bestiaryHud.scale);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(DataStore.bestiaryHud.x, DataStore.bestiaryHud.y);
        pose.scale(s, s);
        for (int i = 0; i < text.size(); i++) g.text(mc.font, text.get(i), 0, i * LINE_H, 0xFFFFFFFF, true);
        pose.popMatrix();
    }

    private static List<String> preview() {
        return lines.isEmpty() ? List.of(EXAMPLE) : lines;
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        draw(g, mc, preview());
    }

    public static int previewWidth(Minecraft mc) {
        int w = 0;
        for (String l : preview()) w = Math.max(w, mc.font.width(l));
        return w;
    }

    public static int previewHeight() {
        return preview().size() * LINE_H;
    }
}
