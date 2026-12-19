package com.system22.feature.dungeon;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.CosmeticName;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class CoreTimes {

    private static final int MAX_PARTY_SIZE = 5;

    private static final double MIN_X = 39, MAX_X = 71;
    private static final double MIN_Y = 112, MAX_Y = 155.5;
    private static final double MIN_Z = 54, MAX_Z = 118;

    static final Pattern PARTY_LINE = Pattern.compile(
        "(\\w{2,16})(?: [^\\s()]+)? \\((Healer|Mage|Berserk|Berserker|Tank|Archer)\\b");

    private static final Pattern NECRON_RESET = Pattern.compile(
        "\\[BOSS] Necron: (Finally, I heard so much about you\\.|You went further than any human before).*");

    private static boolean p3Done = false;
    private static boolean sentMsg = false;
    private static long timeSinceP3Done = 0L;
    private static Long allPlayersInCoreTime = null;
    private static String lastPlayerIn = null;
    private static double lastPlayerTime = 0;
    private static double delayBetweenScanAndStart = 0;
    private static boolean accountForTpsDifference = false;
    private static final Map<String, Double> playerTimes = new LinkedHashMap<>();

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(ErrorReport.startTick("E711", "Core Times", CoreTimes::tick));
    }

    public static boolean inCore(net.minecraft.world.entity.player.Player p) {
        double x = p.getX(), y = p.getY(), z = p.getZ();
        return x >= MIN_X && x < MAX_X && y >= MIN_Y && y < MAX_Y && z >= MIN_Z && z < MAX_Z;
    }

    public static void onWorldLoad() { resetState(); }
    public static void onDisconnect() { resetState(); }

    public static void onChatMessage(String msg) {
        if (!DataStore.settings.coreTimes) return;

        if (msg.contains("The Core entrance is opening")) {
            resetState();
            timeSinceP3Done = System.currentTimeMillis();
            p3Done = true;
            accountForTpsDifference = true;
            return;
        }
        if (msg.contains("[BOSS] Goldor: ....")
            || (msg.contains("[BOSS] Necron:") && NECRON_RESET.matcher(msg).find())) {
            if (p3Done && !sentMsg) flushAndPrint();
            resetState();
        }
    }

    private static void tick(Minecraft mc) {
        if (!p3Done || !DataStore.settings.coreTimes) return;
        if (mc.level == null || mc.player == null) return;

        long now = System.currentTimeMillis();

        if (accountForTpsDifference) {
            accountForTpsDifference = false;
            delayBetweenScanAndStart = ((now - timeSinceP3Done) / 1000.0) + 0.001;
        }

        if (party == null || ++tabTicks >= TAB_REFRESH_TICKS) {
            tabTicks = 0;
            if (party == null || party.isEmpty() || ghost || !refreshAlive()) snapshotParty(mc.getConnection());
        }
        int expected = alive <= 0 ? 1 : Math.min(MAX_PARTY_SIZE, alive);

        String localName = mc.player.getGameProfile().name();

        for (AbstractClientPlayer p : mc.level.players()) {
            if (p.isInvisible()) continue;

            String name = p.getGameProfile().name();

            if (!name.equals(localName) && !partyNames.contains(name)) continue;

            if (!inCore(p)) continue;

            if (playerTimes.containsKey(name)) continue;

            double time = ((now - timeSinceP3Done) / 1000.0) - delayBetweenScanAndStart;
            if (time < 0) time = 0;
            time = Math.round(time * 1000.0) / 1000.0;
            playerTimes.put(name, time);
            lastPlayerIn = name;
            lastPlayerTime = time;
        }

        if (playerTimes.size() >= expected && allPlayersInCoreTime == null) {
            allPlayersInCoreTime = now;
        }

        if (allPlayersInCoreTime != null && now - allPlayersInCoreTime >= 1000 && !sentMsg) {
            flushAndPrint();
            p3Done = false;
        }
    }

    private static void flushAndPrint() {
        if (sentMsg || playerTimes.isEmpty()) return;
        sentMsg = true;

        boolean solo = playerTimes.size() == 1;
        playerTimes.forEach((name, t) -> {
            if (t == 0) ChatUtil.msg("§b" + name + " §fwas already in core");
            else if (solo || !name.equals(lastPlayerIn)) ChatUtil.msg(String.format(Locale.US, "§b%s §fentered core in §b%.3fs", name, t));
        });
        if (!solo && lastPlayerTime > 0) {
            ChatUtil.msg(String.format(Locale.US, "§b%s §fwas last to enter core at §b%.3fs",
                lastPlayerIn, lastPlayerTime));
        }
    }

    private record PartyEntry(String name, PlayerInfo info) {}

    private static final int TAB_REFRESH_TICKS = 10;
    private static List<PartyEntry> party = null;
    private static Set<String> partyNames = Set.of();
    private static int alive = 0;
    private static int tabTicks = 0;
    private static boolean ghost = false;

    static String partyText(PlayerInfo info) {
        var disp = CosmeticName.rawTabName(info);
        return disp == null ? null : ChatUtil.stripColor(disp.getString());
    }

    private static void snapshotParty(ClientPacketListener conn) {
        if (conn == null) return;
        List<PartyEntry> entries = new ArrayList<>(MAX_PARTY_SIZE);
        Set<String> names = new HashSet<>(8);
        int count = 0;
        boolean dead = false;
        for (PlayerInfo info : conn.getOnlinePlayers()) {
            String txt = partyText(info);
            if (txt == null) continue;
            Matcher m = PARTY_LINE.matcher(txt);
            if (!m.find()) {
                dead |= txt.contains("(DEAD)");
                continue;
            }
            entries.add(new PartyEntry(m.group(1), info));
            names.add(m.group(1));
            if (!txt.contains("DEAD")) count++;
        }
        if (entries.isEmpty() && !dead && DungeonState.hasStarted())
            ErrorReport.alert("E1412", "Core Times", "no party members found in the tab list");
        party = entries;
        partyNames = names;
        alive = count;
        ghost = dead;
    }

    private static boolean refreshAlive() {
        int count = 0;
        for (PartyEntry e : party) {
            String txt = partyText(e.info());
            if (txt == null) return false;
            Matcher m = PARTY_LINE.matcher(txt);
            if (!m.find() || !m.group(1).equals(e.name())) return false;
            if (!txt.contains("DEAD")) count++;
        }
        alive = count;
        return true;
    }

    private static void resetState() {
        party = null;
        partyNames = Set.of();
        alive = 0;
        tabTicks = 0;
        p3Done = false;
        sentMsg = false;
        playerTimes.clear();
        allPlayersInCoreTime = null;
        lastPlayerIn = null;
        lastPlayerTime = 0;
        delayBetweenScanAndStart = 0;
        accountForTpsDifference = false;
    }
}
