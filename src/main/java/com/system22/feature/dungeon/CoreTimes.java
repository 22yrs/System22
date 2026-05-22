package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * F7/M7 P3 Core entry timer. Ported 1:1 from System22 1.8.9 (CoreTimes.js).
 * Times each party member's arrival into the Core room after the entrance opens.
 *
 * Trigger: "The Core entrance is opening!"
 * Stop:    Goldor "...." dialogue, Necron intro lines, or world unload.
 */
public class CoreTimes {

    private static final int MAX_PARTY_SIZE = 5;

    // Matches a dungeon party tab entry, e.g. "[254] 22yrs (Healer L)".
    private static final Pattern PARTY_TAB = Pattern.compile("\\s*\\[\\d+]\\s+\\S+\\s+\\(.*");

    // Core room AABB (world coords — unchanged across 1.8.9 → 1.21).
    private static final double MIN_X = 39, MAX_X = 71;
    private static final double MIN_Y = 112, MAX_Y = 155.5;
    private static final double MIN_Z = 54, MAX_Z = 118;

    private static final Pattern NECRON_RESET = Pattern.compile(
        "\\[BOSS] Necron: (Finally, I heard so much about you\\.|You went further than any human before).*");

    private static boolean p3done = false;
    private static boolean sentmsg = false;
    private static long timesincep3done = 0L;
    private static Long allPlayersInCoreTime = null;
    private static String lastPlayerIn = null;
    private static double lastPlayerTime = 0;
    private static double delaybetweenscanandstart = 0;
    private static boolean accountfortpsdifference = false;
    private static final Map<String, Double> playerTimes = new LinkedHashMap<>();

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(CoreTimes::tick);
    }

    public static void onWorldLoad() {
        resetState();
    }

    public static void onDisconnect() { onWorldLoad(); }

    public static void onChatMessage(String msg) {
        if (!DataStore.settings.coreTimes) return;

        if (msg.contains("The Core entrance is opening")) {
            resetState();
            timesincep3done = System.currentTimeMillis();
            p3done = true;
            accountfortpsdifference = true;
            return;
        }
        if (msg.contains("[BOSS] Goldor: ....") || NECRON_RESET.matcher(msg).find()) {
            resetState();
        }
    }

    private static void tick(Minecraft mc) {
        if (!p3done || !DataStore.settings.coreTimes) return;
        if (mc.level == null || mc.player == null) return;

        long now = System.currentTimeMillis();

        if (accountfortpsdifference) {
            accountfortpsdifference = false;
            delaybetweenscanandstart = ((now - timesincep3done) / 1000.0) + 0.001;
        }

        ClientPacketListener conn = mc.getConnection();

        for (AbstractClientPlayer p : mc.level.players()) {
            if (p.isInvisible()) continue;

            // Filter NPCs / fake entities — Hypixel marks them with ping = 1.
            // Only drop when we positively confirm latency == 1; if PlayerInfo
            // is missing, keep the player rather than silently dropping them.
            if (conn != null) {
                PlayerInfo info = conn.getPlayerInfo(p.getUUID());
                if (info != null && info.getLatency() == 1) continue;
            }

            double x = p.getX(), y = p.getY(), z = p.getZ();
            if (x < MIN_X || x >= MAX_X) continue;
            if (y < MIN_Y || y >= MAX_Y) continue;
            if (z < MIN_Z || z >= MAX_Z) continue;

            String name = p.getGameProfile().name();
            if (playerTimes.containsKey(name)) continue;

            double time = ((now - timesincep3done) / 1000.0) - delaybetweenscanandstart;
            if (time < 0) time = 0;
            time = Math.round(time * 1000.0) / 1000.0;
            playerTimes.put(name, time);
            lastPlayerIn = name;
            lastPlayerTime = time;
        }

        int expected = aliveCount(mc);
        if (playerTimes.size() >= expected && allPlayersInCoreTime == null) {
            allPlayersInCoreTime = now;
        }

        if (allPlayersInCoreTime != null && now - allPlayersInCoreTime >= 1000 && !sentmsg) {
            flushAndPrint();
            p3done = false;
        }
    }

    private static void flushAndPrint() {
        if (sentmsg || playerTimes.isEmpty()) return;
        sentmsg = true;

        // Solo / single-entrant: print just the "entered core" line so we don't
        // duplicate the same name on both lines.
        if (playerTimes.size() == 1) {
            playerTimes.forEach((name, t) -> {
                String color = t < 1.0 ? "§a" : t < 2.0 ? "§e" : "§c";
                ChatUtil.msg(String.format("§b%s §fentered core in %s%.3f §fseconds.",
                    name, color, t));
            });
            return;
        }

        playerTimes.forEach((name, t) -> {
            if (name.equals(lastPlayerIn)) return; // printed separately below
            String color = t < 1.0 ? "§a" : t < 2.0 ? "§e" : "§c";
            ChatUtil.msg(String.format("§b%s §fentered core in %s%.3f §fseconds.",
                name, color, t));
        });
        if (lastPlayerIn != null) {
            ChatUtil.msg(String.format("§b%s §fwas last to enter core at §c%.3fs§f.",
                lastPlayerIn, lastPlayerTime));
        }
    }

    /** Count alive party members from the tab list. Dead players show "(DEAD)". */
    private static int aliveCount(Minecraft mc) {
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) return MAX_PARTY_SIZE;
        int alive = 0;
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            var disp = info.getTabListDisplayName();
            String txt = disp != null ? disp.getString() : info.getProfile().name();
            if (!PARTY_TAB.matcher(txt).matches()) continue;
            if (txt.contains("(DEAD)")) continue;
            alive++;
        }
        if (alive <= 0) return MAX_PARTY_SIZE;
        return Math.min(MAX_PARTY_SIZE, alive);
    }

    private static void resetState() {
        p3done = false;
        sentmsg = false;
        playerTimes.clear();
        allPlayersInCoreTime = null;
        lastPlayerIn = null;
        lastPlayerTime = 0;
        delaybetweenscanandstart = 0;
        accountfortpsdifference = false;
    }
}
