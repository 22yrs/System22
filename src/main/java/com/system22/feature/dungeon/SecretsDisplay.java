package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonMap;
import com.system22.feature.dungeon.map.Room;
import com.system22.feature.dungeon.map.RoomData;
import com.system22.util.ErrorReport;
import com.system22.util.ColorUtil;
import com.system22.util.CosmeticTextReplacer;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class SecretsDisplay {

    private SecretsDisplay() {}

    private static final Pattern COUNT_RE = Pattern.compile("(\\d+)\\s*/\\s*(\\d+)\\s+Secrets");
    private static final Pattern STRIP_RE = Pattern.compile(
        "\\s*(?:§[0-9a-fk-orA-FK-OR])*\\d+(?:§[0-9a-fk-orA-FK-OR])*\\s*/\\s*(?:§[0-9a-fk-orA-FK-OR])*\\d+\\s+Secrets");

    private static final long FRESH_MS = 1500L;

    private static int  found     = -1;
    private static int  parsedMax = -1;
    private static long lastSeen  = 0L;

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "secrets_display"), ErrorReport.hud("E759", "Secrets Display HUD", (g, delta) -> {
            if (!DataStore.settings.secretDisplay) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden() || mc.player == null) return;
            render(g, mc);
        }));
    }

    public static void onWorldLoad() {
        found = -1;
        parsedMax = -1;
        lastSeen = 0L;
    }

    public static Component handleActionbar(Component msg, String text) {
        if (!DataStore.settings.secretDisplay || msg == null) return msg;
        if (DataStore.settings.actionbarParser) return msg;
        if (!DataStore.settings.abHideSecrets)  return msg;
        if (text.indexOf("Secrets") < 0) return msg;
        String stripped = STRIP_RE.matcher(text).replaceFirst("");
        return stripped.equals(text) ? msg : Component.literal(stripped);
    }

    public static void captureFrom(String text) {
        if (!(DataStore.settings.secretDisplay || DataStore.settings.roomSecretsTimer || DataStore.settings.partialSecretsMsg || DataStore.settings.mapRoomText != 0)
                || text == null || text.indexOf("Secrets") < 0) return;
        Matcher m = COUNT_RE.matcher(ColorUtil.stripColors(text));
        if (m.find()) {
            try {
                found     = Integer.parseInt(m.group(1));
                parsedMax = Integer.parseInt(m.group(2));
                lastSeen  = System.currentTimeMillis();
            } catch (NumberFormatException e) {
                ErrorReport.alert("E1401", "Secrets Display", "secret count not read from action bar=" + text);
            }
        }
    }

    public static int getFoundThisRoom(Room room) {
        if (System.currentTimeMillis() - lastSeen > FRESH_MS) return -1;
        RoomData data = room != null ? room.getData() : null;
        if (data == null || data.getSecrets() <= 0) return Math.min(found, parsedMax);
        if (parsedMax != data.getSecrets()) return -1;
        return Math.min(found, data.getFindableSecrets());
    }

    public static long lastSeenMs() { return lastSeen; }

    private static String colorHexFor(int f, int total) {
        int argb;
        if (total <= 0)         argb = DataStore.settings.secretColorLow;
        else if (f >= total)    argb = DataStore.settings.secretColorFull;
        else if (f * 2 < total) argb = DataStore.settings.secretColorLow;
        else                    argb = DataStore.settings.secretColorMid;
        return String.format(Locale.US, "&#%06X", argb & 0xFFFFFF);
    }

    private static Component cachedComponent = null;
    private static int    cachedFound = Integer.MIN_VALUE;
    private static int    cachedTotal = Integer.MIN_VALUE;
    private static String cachedRaw   = null;
    private static int    cachedLow, cachedMid, cachedFull;

    private static Component build(int f, int total) {
        var st = DataStore.settings;
        String raw = st.secretDisplayText;
        if (raw == null || raw.isEmpty()) raw = "<color><found>&f/&a<total>";

        if (cachedComponent != null && f == cachedFound && total == cachedTotal
                && raw.equals(cachedRaw)
                && st.secretColorLow == cachedLow
                && st.secretColorMid == cachedMid
                && st.secretColorFull == cachedFull) {
            return cachedComponent;
        }

        String text = raw.replace("<color>", colorHexFor(f, total))
                         .replace("<found>", Integer.toString(f))
                         .replace("<total>", Integer.toString(total));
        cachedComponent = CosmeticTextReplacer.buildComponent(text);
        cachedFound = f;
        cachedTotal = total;
        cachedRaw   = raw;
        cachedLow   = st.secretColorLow;
        cachedMid   = st.secretColorMid;
        cachedFull  = st.secretColorFull;
        return cachedComponent;
    }

    private static void render(GuiGraphicsExtractor g, Minecraft mc) {
        int f = found, pmax = parsedMax;
        if (f < 0 || pmax < 0) return;
        if (System.currentTimeMillis() - lastSeen > FRESH_MS) return;

        Room.Tile tile = DungeonMap.roomPlayerIn();
        RoomData data = tile != null && tile.getOwner() != null ? tile.getOwner().getData() : null;
        int total = pmax;
        int cap = pmax;
        if (data != null && data.getSecrets() > 0) {
            if (pmax != data.getSecrets()) return;
            cap = data.getFindableSecrets();
        }

        GuiUtil.drawScaledComponent(g, mc, build(Math.min(f, cap), total),
            DataStore.secretDisplayHud.x, DataStore.secretDisplayHud.y, DataStore.secretDisplayHud.scale, true);
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        GuiUtil.drawScaledComponent(g, mc, build(3, 4),
            DataStore.secretDisplayHud.x, DataStore.secretDisplayHud.y, DataStore.secretDisplayHud.scale, true);
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width(build(3, 4));
    }
}
