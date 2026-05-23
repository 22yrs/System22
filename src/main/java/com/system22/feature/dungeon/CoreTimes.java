package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * F7/M7 P3 Core entry timer. Ported from System22 1.8.9 (CoreTimes.js).
 * Times each party member's arrival into the Core room after the entrance opens.
 */
public class CoreTimes {

    private static final int MAX_PARTY_SIZE = 5;

    private static final double MIN_X = 39, MAX_X = 71;
    private static final double MIN_Y = 100, MAX_Y = 155.5;
    private static final double MIN_Z = 54, MAX_Z = 135;

    // Matches the class suffix on a dungeon tab line: "(Healer L)", "(Mage VI)", etc.
    // Tolerates rank icons/colors between the name and the suffix.
    private static final Pattern CLASS_SUFFIX = Pattern.compile(
        "\\((Healer|Mage|Berserk|Tank|Archer)\\s+\\S+\\)");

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

    public static void onWorldLoad() { resetState(); }
    public static void onDisconnect() { resetState(); }

    public static void onChatMessage(String msg) {
        if (!DataStore.settings.coreTimes) return;

        if (msg.contains("The Core entrance is opening") || msg.contains("P3 Complete")) {
            resetState();
            timesincep3done = System.currentTimeMillis();
            p3done = true;
            accountfortpsdifference = true;
            return;
        }
        if (msg.contains("[BOSS] Wither King: You... again?")
            || msg.contains("[BOSS] Goldor: ....")
            || (msg.contains("[BOSS] Necron:") && NECRON_RESET.matcher(msg).find())) {
            flushAndPrint();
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

        // Scan the tab list once per tick: collect alive party names.
        TabSnapshot tab = snapshotTab(mc.getConnection());
        int expected = tab.alive <= 0 ? 1 : Math.min(MAX_PARTY_SIZE, tab.alive);

        java.util.UUID localId = mc.player.getUUID();

        for (AbstractClientPlayer p : mc.level.players()) {
            if (p.isInvisible()) continue;

            String name = p.getGameProfile().name();

            // Allow local player always (solo / testing). Otherwise require
            // membership in the dungeon party tab to filter out disguised mobs.
            if (!p.getUUID().equals(localId) && !tab.names.contains(name)) continue;

            double x = p.getX(), y = p.getY(), z = p.getZ();
            if (x < MIN_X || x >= MAX_X) continue;
            if (y < MIN_Y || y >= MAX_Y) continue;
            if (z < MIN_Z || z >= MAX_Z) continue;

            if (playerTimes.containsKey(name)) continue;

            double time = ((now - timesincep3done) / 1000.0) - delaybetweenscanandstart;
            if (time < 0) time = 0;
            time = Math.round(time * 1000.0) / 1000.0;
            playerTimes.put(name, time);
            lastPlayerIn = name;
            lastPlayerTime = time;
        }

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

        boolean solo = playerTimes.size() == 1;
        playerTimes.forEach((name, t) -> {
            if (!solo && name.equals(lastPlayerIn)) return; // printed separately below
            String color = t < 1.0 ? "§a" : t < 2.0 ? "§e" : "§c";
            ChatUtil.msg(String.format("§b%s §fentered core in %s%.3f §fseconds.", name, color, t));
        });
        if (!solo && lastPlayerIn != null) {
            ChatUtil.msg(String.format("§b%s §fwas last to enter core at §c%.3fs§f.",
                lastPlayerIn, lastPlayerTime));
        }
    }

    /** One pass over the tab list: extract alive party member names. */
    private static TabSnapshot snapshotTab(ClientPacketListener conn) {
        Set<String> names = new HashSet<>(8);
        int alive = 0;
        if (conn == null) return new TabSnapshot(names, 0);
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            var disp = info.getTabListDisplayName();
            String txt = disp != null ? disp.getString() : info.getProfile().name();
            if (!CLASS_SUFFIX.matcher(txt).find()) continue;
            names.add(info.getProfile().name());
            if (!txt.contains("(DEAD)")) alive++;
        }
        return new TabSnapshot(names, alive);
    }

    private record TabSnapshot(Set<String> names, int alive) {}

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
