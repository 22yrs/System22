package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.feature.dev.P3Sim;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import com.system22.util.SoundUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PositionalAlerts {

    private static final class Spot {
        final String name;
        final AABB box;
        final int firstSec, lastSec;
        final boolean safe;
        final LinkedHashMap<String, Integer> present = new LinkedHashMap<>();
        boolean mine, owned;
        String holder, owner;
        Spot parent;
        Line line;

        Spot(String name, int firstSec, int lastSec, double x1, double y1, double z1, double x2, double y2, double z2) {
            this.name = name;
            this.firstSec = firstSec;
            this.lastSec = lastSec;
            this.box = new AABB(x1, y1, z1, x2, y2, z2);
            this.safe = name.endsWith(SAFE_SPOT);
        }

        void clear() { present.clear(); mine = false; holder = null; owner = null; line = null; }
    }

    private record Line(String who, String cls, String spot) {}

    private record Seen(String name, Vec3 pos) {}

    private static final List<Spot> SPOTS = List.of(
        new Spot("At Simon Says",              0, 0, 107, 120, 93, 110, 121, 95),
        new Spot("At Early Enter 2",           1, 1, 58, 131, 138, 62, 133, 140),
        new Spot("At Early Enter 2 Safe Spot", 1, 1, 55, 129, 146, 66, 137, 147),
        new Spot("At Split Early Enter 2",     1, 1, 59, 120, 124, 60, 121, 127),
        new Spot("At Early Enter 3",           2, 2, 1, 108, 101, 3, 110, 106),
        new Spot("At Early Enter 3 Safe Spot", 2, 2, -7, 109, 95, -6, 110, 106),
        new Spot("At Core",                    3, 3, 53, 115, 50, 56, 116, 52),
        new Spot("At 1",                       3, 3, 40, 108, 32, 42, 110, 34),
        new Spot("At 2",                       3, 3, 43, 120, 30, 45, 122, 32),
        new Spot("Inside Core",                4, 4, 50, 115, 55, 59, 116, 59)
    );

    private static final List<Line> PREVIEW = List.of(new Line("22yrs", "Archer", "At Early Enter 2 Safe Spot"));

    private static final Pattern SIM_START   = Pattern.compile("^Starting S([1-4]) on next tick");
    private static final String  ENRAGE_KEY  = "Storm is enraged!";
    private static final String  CORE_LINE   = "The Core entrance is opening";
    private static final String  SAFE_SPOT   = "Safe Spot";
    private static final int     TAB_REFRESH_TICKS = 20;
    private static final int     LEAVE_GRACE_TICKS = 10;
    private static final int     TEXT_COLOR  = 0xFFFFFFFF;
    private static final int     SAFE_COLOR  = 0xFFFF5555;

    // "X Safe Spot" belongs to spot "X": whoever reaches X first owns both for the section
    static {
        for (Spot s : SPOTS) for (Spot p : SPOTS)
            if (s.name.equals(p.name + " " + SAFE_SPOT)) { s.parent = p; p.owned = true; }
    }

    private static final List<Line> lines = new ArrayList<>();
    private static final List<Seen> seen = new ArrayList<>();
    private static Map<String, String> party = Map.of();
    private static boolean armed;
    private static int simSection = -1;
    private static int tabTicks;

    private PositionalAlerts() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E720", "Positional Alerts", PositionalAlerts::tick));
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "positional_alerts"),
            ErrorReport.hud("E756", "Positional Alerts HUD", (g, delta) -> {
                Minecraft mc = Minecraft.getInstance();
                if (!lines.isEmpty() && !mc.options.hideGui) renderLines(g, mc, lines);
            }));
    }

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.positionalAlerts) return;
        String msg = ChatUtil.stripColor(raw);
        if (msg.contains(ENRAGE_KEY)) {
            armed = true;
        } else if (msg.contains(CORE_LINE)) {
            reset();
        } else if (P3Sim.isActive()) {
            Matcher m = SIM_START.matcher(msg);
            if (!m.find()) return;
            reset();
            armed = true;
            simSection = Integer.parseInt(m.group(1));
        }
    }

    public static void reset() {
        armed = false;
        simSection = -1;
        party = Map.of();
        tabTicks = 0;
        lines.clear();
        for (Spot spot : SPOTS) spot.clear();
    }

    private static void tick(Minecraft mc) {
        lines.clear();
        if (!armed || !DataStore.settings.positionalAlerts || mc.level == null || mc.player == null) return;
        if (--tabTicks <= 0) {
            tabTicks = TAB_REFRESH_TICKS;
            party = scanParty(mc.getConnection());
        }

        String self = mc.player.getGameProfile().name();
        seen.clear();
        for (AbstractClientPlayer p : mc.level.players()) {
            String name = p.getGameProfile().name();
            if (!p.isInvisible() && (name.equals(self) || party.containsKey(name))) seen.add(new Seen(name, p.position()));
        }

        int sec = simSection >= 0 ? simSection : TerminalSplits.getCurrentSection() + 1;
        for (Spot spot : SPOTS) {
            if (sec < spot.firstSec || sec > spot.lastSec || DataStore.settings.positionalAlertsOff.contains(spot.name)) {
                spot.clear();
                continue;
            }
            if (spot.mine) continue;

            String only = spot.parent != null ? spot.parent.owner : spot.owner;
            spot.present.replaceAll((name, out) -> out + 1);
            for (Seen p : seen) if (spot.box.contains(p.pos())) spot.present.put(p.name(), 0);
            if (only != null) spot.present.keySet().removeIf(name -> !name.equals(only));
            spot.present.values().removeIf(out -> out > LEAVE_GRACE_TICKS);
            if (spot.present.isEmpty()) {
                spot.holder = null;
                spot.line = null;
                continue;
            }

            String first = spot.present.keySet().iterator().next();
            if (spot.owned && spot.owner == null) spot.owner = first;
            if (first.equals(self)) {
                spot.mine = true;
                spot.line = null;
                continue;
            }
            if (!first.equals(spot.holder)) {
                String cls = party.get(first);
                spot.holder = first;
                spot.line = new Line(DataStore.settings.positionalAlertsClass && cls != null ? cls : first, cls, spot.name);
                playSound(spot.safe);
            }
            lines.add(spot.line);
        }
    }

    private static Map<String, String> scanParty(ClientPacketListener conn) {
        Map<String, String> out = new HashMap<>();
        if (conn == null) return out;
        boolean dead = false;
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            String txt = CoreTimes.partyText(info);
            if (txt == null) continue;
            Matcher m = CoreTimes.PARTY_LINE.matcher(txt);
            if (m.find()) out.put(m.group(1), m.group(2));
            else dead |= txt.contains("(DEAD)");
        }
        if (out.isEmpty() && !dead && DungeonState.hasStarted())
            ErrorReport.alert("E1413", "Positional Alerts", "no party members found in the tab list");
        return out;
    }

    public static void playSound(boolean safe) {
        var s = DataStore.settings;
        safe &= s.positionalAlertsSafeSound;
        String id   = safe ? s.positionalAlertsSafeSoundId : s.positionalAlertsSoundId;
        float vol   = safe ? s.positionalAlertsSafeVolume : s.positionalAlertsVolume;
        float pitch = safe ? s.positionalAlertsSafePitch : s.positionalAlertsPitch;
        int reps    = Math.max(1, Math.min(10, safe ? s.positionalAlertsSafeRepeats : s.positionalAlertsRepeats));
        float gap   = Math.max(0.05f, Math.min(2.0f, safe ? s.positionalAlertsSafeRepeatDelay : s.positionalAlertsRepeatDelay));
        SoundUtil.playRepeated(id, vol, pitch, reps, (long) (gap * 1000f), SoundEvents.NOTE_BLOCK_PLING.value());
    }

    private static void renderLines(GuiGraphicsExtractor g, Minecraft mc, List<Line> list) {
        float scale = GuiUtil.clampScale(DataStore.positionalAlertsHud.scale);
        float x = resolvedX(mc), y = resolvedY(mc);
        for (Line line : list) {
            GuiUtil.drawScaledComponent(g, mc, text(line), x, y, scale, true);
            y += mc.font.lineHeight * scale;
        }
    }

    private static Component text(Line line) {
        MutableComponent c = Component.literal(line.who()).withColor(classColor(line.cls()));
        String spot = line.spot();
        if (spot.endsWith(SAFE_SPOT)) {
            c.append(Component.literal(" is " + spot.substring(0, spot.length() - SAFE_SPOT.length())).withColor(TEXT_COLOR))
             .append(Component.literal(SAFE_SPOT).withColor(SAFE_COLOR));
        } else {
            c.append(Component.literal(" is " + spot).withColor(TEXT_COLOR));
        }
        return c.append(Component.literal("!").withColor(TEXT_COLOR));
    }

    private static int classColor(String cls) {
        if (cls == null) return TEXT_COLOR;
        return switch (cls) {
            case "Archer"               -> 0xFFFF5555;
            case "Berserk", "Berserker" -> 0xFFFFAA00;
            case "Healer"               -> 0xFFFF55FF;
            case "Mage"                 -> 0xFF55FFFF;
            case "Tank"                 -> 0xFF55FF55;
            default                     -> TEXT_COLOR;
        };
    }

    private static List<Line> shown() {
        return lines.isEmpty() ? PREVIEW : lines;
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        renderLines(g, mc, shown());
    }

    public static int previewWidth(Minecraft mc) {
        int w = 0;
        for (Line line : shown()) w = Math.max(w, mc.font.width(text(line)));
        return w;
    }

    public static int previewLines() {
        return shown().size();
    }

    public static float resolvedX(Minecraft mc) {
        return DataStore.positionalAlertsHud.x < 0 ? mc.getWindow().getGuiScaledWidth() / 2f : DataStore.positionalAlertsHud.x;
    }

    public static float resolvedY(Minecraft mc) {
        return DataStore.positionalAlertsHud.y < 0 ? mc.getWindow().getGuiScaledHeight() / 3f : DataStore.positionalAlertsHud.y;
    }

    public static String[] spotNames() {
        return SPOTS.stream().map(s -> s.name).toArray(String[]::new);
    }
}
