package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * Dungeon-info HUD (HUD element id 11). On/off is the master {@code mapInfoEnabled} toggle on the
 * dungeons tab. Look is picked by a mutually-exclusive style radio — {@code mapInfoWords}
 * (Secrets:/Deaths:/Crypts: labels) vs {@code mapInfoNoWords} (compact, like the old under-map
 * line) — where exactly one is always selected.
 *
 * Placement is independent of style via {@code mapInfoMapTied}: ON anchors it centered just below
 * the map (following the map, hidden in boss unless peeking); OFF makes it a standalone movable box.
 * Either way it scales with {@code mapInfoScale}, so scroll-to-resize works in both modes.
 *
 * Layout is secrets + score on the top row, deaths / mimic / prince / crypts on the bottom. Each
 * piece has its own show toggle ({@code mapInfoShow*}); only enabled pieces are drawn, and a row
 * collapses (the other moves up) when all of its pieces are hidden. Stats are read live from
 * {@link DungeonScore}; the editor preview uses example values when no dungeon is scanned so the
 * box stays positionable anywhere.
 */
public final class MapInfoHud {

    private MapInfoHud() {}

    /** Map Info is on when its master toggle is on (style picks the look, not on/off). */
    public static boolean enabled() {
        return Boolean.TRUE.equals(DataStore.settings.mapInfoEnabled);
    }

    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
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
        });
    }

    /** HUD-edit preview: render even outside a dungeon so the box is positionable. */
    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        render(g, mc, true);
    }

    private static void render(GuiGraphics g, Minecraft mc, boolean edit) {
        boolean example = edit && Scan.rooms.isEmpty();
        String l1 = line1(example);
        String l2 = line2(example);
        if (l1.isEmpty() && l2.isEmpty()) return;

        float s = Math.max(0.5f, Math.min(20.0f, DataStore.mapInfoScale));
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
        pose.translate(DataStore.mapInfoX, DataStore.mapInfoY);
        pose.scale(s, s);
        drawLines(g, mc, l1, l2, blockW / 2, lh);
        pose.popMatrix();
    }

    /** Draw 1 or 2 lines centered at cx; a hidden line collapses so the other moves to the top. */
    private static void drawLines(GuiGraphics g, Minecraft mc, String l1, String l2, int cx, int lh) {
        if (!l1.isEmpty() && !l2.isEmpty()) {
            g.drawCenteredString(mc.font, l1, cx, 0, 0xFFFFFFFF);
            g.drawCenteredString(mc.font, l2, cx, lh + 1, 0xFFFFFFFF);
        } else {
            g.drawCenteredString(mc.font, l1.isEmpty() ? l2 : l1, cx, 0, 0xFFFFFFFF);
        }
    }

    /** "No Words" compact style (like the map-tied line under the map) vs. labelled style. */
    private static boolean noWords() { return DataStore.settings.mapInfoNoWords; }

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
        return join(deathsPiece(example), mimicPiece(example), princePiece(example), cryptsPiece(example));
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
        return noWords() ? s : "§fSecrets: " + s;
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
        return (noWords() ? "" : "§fScore: ") + s;
    }

    private static String deathsPiece(boolean example) {
        if (!DataStore.settings.mapInfoShowDeaths) return "";
        String d = example ? "§a0" : (DungeonScore.deaths > 0 ? "§c" : "§a") + DungeonScore.deaths;
        return (noWords() ? "§7D: " : "§fDeaths: ") + d;
    }

    private static String mimicPiece(boolean example) {
        if (!DataStore.settings.mapInfoShowMimic) return "";
        String m = example ? "§c✖" : (DungeonScore.mimicKilled ? "§a✔" : "§c✖");
        return (noWords() ? "§7M: " : "§fM: ") + m;
    }

    private static String princePiece(boolean example) {
        if (!DataStore.settings.mapInfoShowPrince) return "";
        String p = example ? "§c✖" : (DungeonScore.princeKilled ? "§a✔" : "§c✖");
        return (noWords() ? "§7P: " : "§fP: ") + p;
    }

    private static String cryptsPiece(boolean example) {
        if (!DataStore.settings.mapInfoShowCrypts) return "";
        if (example) return noWords() ? "§c0§7/§a5" : "§fCrypts: §c0";
        int cr = Math.min(DungeonScore.crypts, 5);
        String cc = cr >= 5 ? "§a" : cr >= 3 ? "§e" : "§c";
        return noWords() ? cc + cr + "§7/§a5" : "§fCrypts: " + cc + cr;
    }

    public static int baseWidth(Minecraft mc) {
        boolean example = Scan.rooms.isEmpty();
        return Math.max(mc.font.width(line1(example)), mc.font.width(line2(example)));
    }

    public static int baseHeight(Minecraft mc) {
        boolean example = Scan.rooms.isEmpty();
        boolean twoLines = !line1(example).isEmpty() && !line2(example).isEmpty();
        return twoLines ? mc.font.lineHeight * 2 + 1 : mc.font.lineHeight;
    }
}
