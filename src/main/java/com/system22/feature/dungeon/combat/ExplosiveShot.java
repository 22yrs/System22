package com.system22.feature.dungeon.combat;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class ExplosiveShot {

    private static boolean inPhase     = false;
    private static String  displayText = "";
    private static long    shownAt     = -1L;
    private static final long DISPLAY_MS = 3000L;

    private static final Pattern PAT = Pattern.compile(
            "Your Explosive Shot hit (\\d{1,4}) enem(?:y|ies) for ([\\d,\\.]+) damage\\.");

    public static void onDisconnect() { onWorldLoad(); }

    public static void onWorldLoad() {
        inPhase     = false;
        displayText = "";
        shownAt     = -1L;
    }

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "explosive_shot"), ErrorReport.hud("E751", "Explosive Shot HUD", (g, delta) -> {
            if (!DataStore.settings.explosiveShot) return;
            Minecraft mc = Minecraft.getInstance();
            if (displayText.isEmpty()) return;
            if (shownAt > 0 && System.currentTimeMillis() - shownAt > DISPLAY_MS) {
                displayText = "";
                shownAt = -1L;
                return;
            }
            if (mc.gui.hud.isHidden()) return;
            renderAt(g, mc, displayText, resolvedX(mc), resolvedY(mc), DataStore.explosiveShotHud.scale);
        }));
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        String preview = DataStore.settings.explosiveShotShowTotal
                ? "32,502,983,688 | 4 Enemies"
                : "8,125,745,922";
        renderAt(g, mc, preview, resolvedX(mc), resolvedY(mc), DataStore.explosiveShotHud.scale);
    }

    public static float resolvedX(Minecraft mc) {
        return DataStore.explosiveShotHud.x < 0 ? mc.getWindow().getGuiScaledWidth()  / 2f : DataStore.explosiveShotHud.x;
    }

    public static float resolvedY(Minecraft mc) {
        return DataStore.explosiveShotHud.y < 0 ? mc.getWindow().getGuiScaledHeight() / 3f : DataStore.explosiveShotHud.y;
    }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc, String text, float x, float y, float scale) {
        if (text.isEmpty()) return;
        GuiUtil.drawScaled(g, mc, text, x, y, scale, DataStore.settings.explosiveShotColor, true);
    }

    public static void onChatMessage(String raw) {
        String msg = ChatUtil.stripColor(raw).trim();
        if (ChatUtil.isPlayerChat(msg)) return;
        if (msg.startsWith("[BOSS] Maxor:")) {
            inPhase = DungeonState.isInDungeon();
            return;
        }
        if (msg.contains("[BOSS] Storm: I should have known that I stood no chance")) {
            inPhase = false;
            return;
        }

        if (!inPhase) return;
        if (!DataStore.settings.explosiveShot) return;

        Matcher m = PAT.matcher(msg);
        if (!m.find()) return;

        int enemies = Integer.parseInt(m.group(1));
        String rawStr = m.group(2).replace(",", "");
        long totalDmg;
        try { totalDmg = (long) Double.parseDouble(rawStr); } catch (NumberFormatException e) {
            ErrorReport.alert("E1402", "Explosive Shot", "damage=" + rawStr + " not read from line=" + msg);
            return;
        }

        long perEnemy = enemies > 0 ? totalDmg / enemies : totalDmg;

        if (DataStore.settings.explosiveShotShowTotal) {
            displayText = formatCommas(totalDmg) + " | " + enemies + " Enemies";
        } else {
            displayText = formatCommas(perEnemy);
        }
        shownAt = System.currentTimeMillis();

        if (DataStore.settings.explosiveShotChat) announce(perEnemy);
    }

    private static void announce(long perEnemy) {
        String  key  = DungeonState.isMasterMode() ? "M7" : "F7";
        long    prev = getPb(key);
        boolean isPb = perEnemy > 0 && perEnemy > prev;
        if (isPb && DungeonState.noSave())
            ErrorReport.alpha("E1013", "Explosive Shot", key + " personal best " + perEnemy + " shown but not saved (saved: " + prev + ")");
        else if (isPb) setPb(key, perEnemy);

        String line = "§fExplosive Shot §b" + formatCommas(perEnemy) + " §7per enemy";
        if (isPb) line += " §d§lPB!";

        StringBuilder hover = new StringBuilder("§bPersonal Best §7(per enemy)");
        hover.append('\n').append(pbRow("F7", key));
        hover.append('\n').append(pbRow("M7", key));
        if (isPb && prev > 0) {
            hover.append("\n§7Previous §c").append(formatCommas(prev))
                 .append(" §8(+").append(formatCommas(perEnemy - prev)).append(")");
        }

        ChatUtil.msgHover(line, hover.toString());
    }

    private static String pbRow(String key, String current) {
        long pb = getPb(key);
        return (key.equals(current) ? "§b" : "§7") + key + " "
             + (pb > 0 ? "§a" + formatCommas(pb) : "§8--");
    }

    private static long getPb(String key) {
        return "M7".equals(key) ? DataStore.exploShotPbM7 : DataStore.exploShotPbF7;
    }

    private static void setPb(String key, long dmg) {
        if ("M7".equals(key)) DataStore.exploShotPbM7 = dmg;
        else                  DataStore.exploShotPbF7 = dmg;
        DataStore.savePbs();
    }

    private static String formatCommas(long n) {
        return String.format(Locale.US, "%,d", n);
    }
}
