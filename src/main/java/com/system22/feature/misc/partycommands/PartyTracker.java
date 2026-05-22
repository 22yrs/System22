package com.system22.feature.misc.partycommands;

import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;

import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tracks whether the local player is currently the Hypixel party leader.
 * Updated by parsing chat events — no API calls. Hook from the chat handler.
 */
public final class PartyTracker {

    private static final Pattern STRIP = Pattern.compile("§[0-9a-fk-orA-FK-OR]");

    // Party Leader: [MVP+] Name ●   (from /p list)
    private static final Pattern P_LIST_LEADER =
            Pattern.compile("^Party Leader: (?:\\[[^\\]]+] )?(\\w+) [●⬛]");

    // The party was transferred to [rank] A because [rank] B left
    // The party was transferred to [rank] A by [rank] B
    private static final Pattern P_TRANSFER =
            Pattern.compile("^The party was transferred to (?:\\[[^\\]]+] )?(\\w+)");

    // [rank] Name has promoted you to Party Leader
    private static final Pattern P_PROMOTED_YOU =
            Pattern.compile("(?:\\[[^\\]]+] )?\\w+ has promoted you to Party Leader");

    // [rank] A has promoted [rank] B to Party Leader
    private static final Pattern P_PROMOTED_OTHER =
            Pattern.compile("(?:\\[[^\\]]+] )?\\w+ has promoted (?:\\[[^\\]]+] )?(\\w+) to Party Leader");

    // "You'll be partying with: ..."  (you just created/were dragged into one as leader)
    private static final Pattern P_CREATED_SELF =
            Pattern.compile("^You'll be partying with: ");

    // Disband / leave / kick-you / finder-found
    private static final Pattern P_DISBAND_ANY = Pattern.compile(
            "^(?:You left the party\\.|" +
            "You have been kicked from the party.*|" +
            "(?:\\[[^\\]]+] )?\\w+ has disbanded the party!|" +
            "The party was disbanded.*|" +
            "You are not currently in a party\\.)$");

    // Party Finder "found a party" reset — usually means we're in a fresh party as non-leader,
    // but the join messages handle leader assignment, so we just mark inParty=true here.
    private static final Pattern P_PF_JOIN =
            Pattern.compile("^Party Finder > .* joined the dungeon group!");

    private static volatile String currentLeader = null;
    private static volatile boolean inParty = false;
    private static volatile boolean seededThisSession = false;

    private static final ScheduledExecutorService SCHEDULER =
            Executors.newSingleThreadScheduledExecutor(r -> {
                Thread t = new Thread(r, "System22-PartyTracker");
                t.setDaemon(true);
                return t;
            });

    private PartyTracker() {}

    /** Fires a delayed /p list so we can seed leader state after logging in. */
    public static void onWorldLoad() {
        if (!DataStore.settings.autoKick) return;
        if (seededThisSession) return;
        seededThisSession = true;
        queryPartyList(1);
    }

    /** Called when the player disconnects so the next login re-seeds. */
    public static void onDisconnect() {
        seededThisSession = false;
        currentLeader = null;
        inParty = false;
    }

    /** Manually request a /p list seed (used after toggling AutoKick on, or when leader is unknown). */
    public static void requestSeed(long delaySeconds) {
        if (!DataStore.settings.autoKick) return;
        queryPartyList(delaySeconds);
    }

    private static long lastQueryMs = 0;
    private static void queryPartyList(long delaySeconds) {
        long now = System.currentTimeMillis();
        if (now - lastQueryMs < 3_000) return; // throttle to once per 3s
        lastQueryMs = now;
        SCHEDULER.schedule(() -> {
            var mc = Minecraft.getInstance();
            mc.execute(() -> {
                var conn = mc.getConnection();
                if (conn != null) conn.sendCommand("p list");
            });
        }, delaySeconds, TimeUnit.SECONDS);
    }

    public static void onChatMessage(String raw) {
        String msg = STRIP.matcher(raw).replaceAll("");

        Matcher m;
        if ((m = P_LIST_LEADER.matcher(msg)).find()) {
            setLeader(m.group(1));
            return;
        }
        if ((m = P_TRANSFER.matcher(msg)).find()) {
            setLeader(m.group(1));
            return;
        }
        if (P_PROMOTED_YOU.matcher(msg).find()) {
            setLeader(selfName());
            return;
        }
        if ((m = P_PROMOTED_OTHER.matcher(msg)).find()) {
            setLeader(m.group(1));
            return;
        }
        if (P_CREATED_SELF.matcher(msg).find()) {
            setLeader(selfName());
            return;
        }
        if (P_DISBAND_ANY.matcher(msg).find()) {
            currentLeader = null;
            inParty = false;
            return;
        }
        if (P_PF_JOIN.matcher(msg).find()) {
            inParty = true;
        }
    }

    private static void setLeader(String name) {
        currentLeader = name;
        inParty = true;
    }

    public static boolean isLeader() {
        String self = selfName();
        return self != null && currentLeader != null
                && currentLeader.equalsIgnoreCase(self);
    }

    public static boolean inParty() { return inParty; }

    public static String getLeader() { return currentLeader; }

    private static String selfName() {
        var mc = Minecraft.getInstance();
        if (mc.player != null) return mc.player.getName().getString();
        if (mc.getUser() != null) return mc.getUser().getName();
        return null;
    }
}
