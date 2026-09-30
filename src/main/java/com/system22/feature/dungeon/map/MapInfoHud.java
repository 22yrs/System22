package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

public final class MapInfoHud {

    private MapInfoHud() {}

    public static boolean enabled() {
        return Boolean.TRUE.equals(DataStore.settings.mapInfoEnabled);
    }

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "map_info_hud"), ErrorReport.hud("E754", "Map Info HUD", (g, delta) -> {
            if (!enabled()) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            if (!DungeonState.isInDungeon()) return;
            if (DataStore.settings.mapInfoMapTied) {
                if (!DataStore.settings.mapEnabled) return;
                if (DungeonState.isInBoss() && !MapColors.peeking()) return;
            } else {
                if (DungeonState.isInBoss() && DataStore.settings.mapScoreStandaloneHideInBoss && !MapColors.peeking()) return;
            }
            render(g, mc, false);
        }));
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        render(g, mc, true);
    }

    private static int     lineTick = Integer.MIN_VALUE;
    private static boolean lineExample;
    private static String  cachedL1 = "";
    private static String  cachedL2 = "";

    private static void ensureLines(Minecraft mc, boolean example) {
        int tick = mc.gui == null ? 0 : mc.gui.getGuiTicks();
        if (tick == lineTick && example == lineExample) return;
        lineTick = tick;
        lineExample = example;
        cachedL1 = line1(example);
        cachedL2 = line2(example);
    }

    private static void render(GuiGraphicsExtractor g, Minecraft mc, boolean edit) {
        boolean example = edit && Scan.rooms.isEmpty();
        ensureLines(mc, example);
        String l1 = cachedL1;
        String l2 = cachedL2;
        if (l1.isEmpty() && l2.isEmpty()) return;

        float s = GuiUtil.clampScale(DataStore.mapInfoHud.scale);
        int lh = mc.font.lineHeight;
        var pose = g.pose();

        if (DataStore.settings.mapInfoMapTied) {
            float[] a = MapHud.tiedAnchor();
            pose.pushMatrix();
            pose.translate(a[0], a[1]);
            pose.scale(s, s);
            drawLines(g, mc, l1, l2, 0, lh);
            pose.popMatrix();
            return;
        }

        int blockW = Math.max(mc.font.width(l1), mc.font.width(l2));
        pose.pushMatrix();
        pose.translate(DataStore.mapInfoHud.x, DataStore.mapInfoHud.y);
        pose.scale(s, s);
        drawLines(g, mc, l1, l2, blockW / 2, lh);
        pose.popMatrix();
    }

    private static void drawLines(GuiGraphicsExtractor g, Minecraft mc, String l1, String l2, int cx, int lh) {
        if (!l1.isEmpty() && !l2.isEmpty()) {
            g.centeredText(mc.font, l1, cx, 0, 0xFFFFFFFF);
            g.centeredText(mc.font, l2, cx, lh + 1, 0xFFFFFFFF);
        } else {
            g.centeredText(mc.font, l1.isEmpty() ? l2 : l1, cx, 0, 0xFFFFFFFF);
        }
    }

    private static String join(String... parts) {
        StringBuilder sb = new StringBuilder();
        for (String p : parts) {
            if (p == null || p.isEmpty()) continue;
            if (sb.length() > 0) sb.append("   ");
            sb.append(p);
        }
        return sb.toString();
    }

    private static String line1(boolean example) {
        return join(secretsPiece(example), scorePiece(example));
    }

    private static String line2(boolean example) {
        return join(deathsPiece(example), mimicPiece(example), princePiece(example), batPiece(example),
                cryptsPiece(example));
    }

    private static String secretsPiece(boolean example) {
        if (!DataStore.settings.mapInfoShowSecrets) return "";
        String s;
        if (example) {
            s = "§b0§7-§e0§7-§c0";
        } else {
            int total  = DungeonScore.calculateTotalSecrets();
            int needed = DungeonScore.calculateMinimumSecrets(false, false);
            s = "§b" + DungeonScore.secretsFound + "§7-§e" + needed + "§7-§c" + total;
        }
        return DataStore.settings.mapInfoNoWords ? s : "§fSecrets: " + s;
    }

    private static String scorePiece(boolean example) {
        if (!DataStore.settings.mapInfoShowScore) return "";
        String s;
        if (example) {
            s = "§c123";
        } else {
            int sc = DungeonScore.score;
            s = (sc < 270 ? "§c" : sc < 300 ? "§e" : "§a") + sc;
        }
        return (DataStore.settings.mapInfoNoWords ? "" : "§fScore: ") + s;
    }

    private static String deathsPiece(boolean example) {
        if (!DataStore.settings.mapInfoShowDeaths) return "";
        String d = example ? "§a0" : (DungeonScore.deaths > 0 ? "§c" : "§a") + DungeonScore.deaths;
        return (DataStore.settings.mapInfoNoWords ? "§7D: " : "§fDeaths: ") + d;
    }

    private static String mimicPiece(boolean example) {
        if (!DataStore.settings.mapInfoShowMimic) return "";
        String m = example ? "§c✖" : (DungeonScore.mimicKilled ? "§a✔" : "§c✖");
        return (DataStore.settings.mapInfoNoWords ? "§7M: " : "§fM: ") + m;
    }

    private static String princePiece(boolean example) {
        if (!DataStore.settings.mapInfoShowPrince) return "";
        String p = example ? "§c✖" : (DungeonScore.princeKilled ? "§a✔" : "§c✖");
        return (DataStore.settings.mapInfoNoWords ? "§7P: " : "§fP: ") + p;
    }

    private static String batPiece(boolean example) {
        if (!DataStore.settings.mapInfoShowBat) return "";
        String b = example ? "§c✖" : (DungeonScore.bats() > 0 ? "§a✔" : "§c✖");
        return (DataStore.settings.mapInfoNoWords ? "§7B: " : "§fB: ") + b;
    }

    private static String cryptsPiece(boolean example) {
        if (!DataStore.settings.mapInfoShowCrypts) return "";
        if (example) return DataStore.settings.mapInfoNoWords ? "§c0§7/§a5" : "§fCrypts: §c0";
        int cr = Math.min(DungeonScore.crypts, 5);
        String cc = cr >= 5 ? "§a" : cr >= 3 ? "§e" : "§c";
        return DataStore.settings.mapInfoNoWords ? cc + cr + "§7/§a5" : "§fCrypts: " + cc + cr;
    }

    public static int baseWidth(Minecraft mc) {
        ensureLines(mc, Scan.rooms.isEmpty());
        return Math.max(mc.font.width(cachedL1), mc.font.width(cachedL2));
    }

    public static int baseHeight(Minecraft mc) {
        ensureLines(mc, Scan.rooms.isEmpty());
        boolean twoLines = !cachedL1.isEmpty() && !cachedL2.isEmpty();
        return twoLines ? mc.font.lineHeight * 2 + 1 : mc.font.lineHeight;
    }
}
