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
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CoreTimes {

    private static final int MAX_PARTY_SIZE = 5;

    private static final double MIN_X = 39, MAX_X = 71;
    private static final double MIN_Y = 112, MAX_Y = 155.5;
    private static final double MIN_Z = 54, MAX_Z = 118;

    private static final Pattern PARTY_LINE = Pattern.compile(
        "(\\w{2,16})(?: [^\\s()]+)? \\((Healer|Mage|Berserk|Berserker|Tank|Archer)\\b");

    private static final Pattern COLOR_CODES = Pattern.compile("§.");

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

        if (msg.contains("The Core entrance is opening")) {
            resetState();
            timesincep3done = System.currentTimeMillis();
            p3done = true;
            accountfortpsdifference = true;
            return;
        }
        if (msg.contains("[BOSS] Goldor: ....")
            || (msg.contains("[BOSS] Necron:") && NECRON_RESET.matcher(msg).find())) {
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

        TabSnapshot tab = snapshotTab(mc.getConnection());
        int expected = tab.alive <= 0 ? 1 : Math.min(MAX_PARTY_SIZE, tab.alive);

        String localName = mc.player.getGameProfile().name();

        for (AbstractClientPlayer p : mc.level.players()) {
            if (p.isInvisible()) continue;

            String name = p.getGameProfile().name();

            if (!name.equals(localName) && !tab.names.contains(name)) continue;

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
            if (!solo && name.equals(lastPlayerIn)) return;
            ChatUtil.msg(String.format("§b%s §fentered core in §b%.3f §fseconds.", name, t));
        });
        if (!solo && lastPlayerIn != null) {
            ChatUtil.msg(String.format("§b%s §fwas last to enter core at §b%.3fs§f.",
                lastPlayerIn, lastPlayerTime));
        }
    }

    private static TabSnapshot snapshotTab(ClientPacketListener conn) {
        Set<String> names = new HashSet<>(8);
        int alive = 0;
        if (conn == null) return new TabSnapshot(names, 0);
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            var disp = info.getTabListDisplayName();
            if (disp == null) continue;
            String txt = COLOR_CODES.matcher(disp.getString()).replaceAll("");
            Matcher m = PARTY_LINE.matcher(txt);
            if (!m.find()) continue;
            names.add(m.group(1));
            if (!txt.contains("DEAD")) alive++;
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
