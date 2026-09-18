package com.system22.feature.misc.partycommands;

import com.system22.data.DataStore;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class PartyTracker {

    private static final Pattern JOINED_SELF    = Pattern.compile("^You have joined (?:\\[[^\\]]+] )?(\\w{1,16})'s? party!$");
    private static final Pattern JOINED_OTHER   = Pattern.compile("^(?:\\[[^\\]]+] )?(\\w{1,16}) joined the party\\.$");
    private static final Pattern LEFT_PARTY     = Pattern.compile("^(?:\\[[^\\]]+] )?(\\w{1,16}) has left the party\\.$");
    private static final Pattern KICKED_PARTY   = Pattern.compile("^(?:\\[[^\\]]+] )?(\\w{1,16}) has been removed from the party\\.$");
    private static final Pattern KICKED_OFFLINE = Pattern.compile("^Kicked (?:\\[[^\\]]+] )?(\\w{1,16}) because they were offline\\.$");
    private static final Pattern KICKED_DC      = Pattern.compile("^(?:\\[[^\\]]+] )?(\\w{1,16}) was removed from your party because they disconnected\\.$");
    private static final Pattern TRANSFER_LEAVE = Pattern.compile("^The party was transferred to (?:\\[[^\\]]+] )?(\\w{1,16}) because (?:\\[[^\\]]+] )?(\\w{1,16}) left$");
    private static final Pattern TRANSFER_BY    = Pattern.compile("^The party was transferred to (?:\\[[^\\]]+] )?(\\w{1,16}) by (?:\\[[^\\]]+] )?(\\w{1,16})$");
    private static final Pattern PARTY_CHAT     = Pattern.compile("^Party > (?:\\[[^\\]]+] )?(\\w{1,16}): (.+)$");
    private static final Pattern PARTY_INVITE   = Pattern.compile("^(?:\\[[^\\]]+] )?(\\w{1,16}) invited (?:\\[[^\\]]+] )?(\\w{1,16}) to the party! They have 60 seconds to accept\\.$");
    private static final Pattern LEADER_DC      = Pattern.compile("^The party leader, (?:\\[[^\\]]+] )?(\\w{1,16}) has disconnected, they have 5 minutes to rejoin before the party is disbanded\\.$");
    private static final Pattern LEADER_REJOIN  = Pattern.compile("^The party leader (?:\\[[^\\]]+] )?(\\w{1,16}) has rejoined\\.$");
    private static final Pattern PROMOTED_YOU   = Pattern.compile("^(?:\\[[^\\]]+] )?\\w{1,16} has promoted you to Party Leader$");
    private static final Pattern PROMOTED_OTHER = Pattern.compile("^(?:\\[[^\\]]+] )?\\w{1,16} has promoted (?:\\[[^\\]]+] )?(\\w{1,16}) to Party Leader$");
    private static final Pattern PARTY_WITH     = Pattern.compile("^You'll be partying with: (.+)$");
    private static final Pattern MEMBER_FORMAT  = Pattern.compile("^(?:\\[[^\\]]+] )?(\\w{1,16})$");
    private static final Pattern MEMBERS_LIST   = Pattern.compile("^Party (Leader|Moderators|Members): (.+)$");
    private static final Pattern PF_DUNGEON     = Pattern.compile("^Party Finder > (\\w{1,16}) joined the dungeon group!");
    private static final Pattern PF_KUUDRA      = Pattern.compile("^Party Finder > (?:\\[[^\\]]+] )?(\\w{1,16}) joined the group!");
    private static final Pattern PF_QUEUED      = Pattern.compile("^Party Finder > Your party has been queued in the dungeon finder!$");

    private static final Pattern[] DISBAND = {
        Pattern.compile("^(?:\\[[^\\]]+] )?\\w{1,16} has disbanded the party!$"),
        Pattern.compile("^You have been kicked from the party by (?:\\[[^\\]]+] )?\\w{1,16}$"),
        Pattern.compile("^The party was disbanded because all invites expired and the party was empty\\.$"),
        Pattern.compile("^The party was disbanded because the party leader disconnected\\.$"),
        Pattern.compile("^You left the party\\.$"),
        Pattern.compile("^You are not currently in a party\\.$")
    };

    private static final List<String> MEMBERS = new ArrayList<>();
    private static String partyLeader = null;
    private static boolean seededThisSession = false;
    private static long lastQueryMs = 0L;

    private PartyTracker() {}

    public static void onWorldLoad() {
        if (seededThisSession || !rosterNeeded()) return;
        seededThisSession = true;
        queryPartyListMs(ThreadLocalRandom.current().nextLong(1250, 1751));
    }

    private static boolean rosterNeeded() {
        var s = DataStore.settings;
        return s.autoKick || s.chatCommands || (s.partyFinderJoinSound && s.partyFinderFullPartySound);
    }

    public static String partyFinderJoiner(String plain) {
        Matcher m = PF_DUNGEON.matcher(plain);
        return m.find() ? m.group(1) : null;
    }

    public static void onDisconnect() {
        MEMBERS.clear();
        partyLeader = null;
        seededThisSession = false;
    }

    public static void requestSeed(long delaySeconds) {
        queryPartyListMs(delaySeconds * 1000L);
    }

    private static void queryPartyListMs(long delayMs) {
        long now = System.currentTimeMillis();
        if (now - lastQueryMs < 3_000) return;
        lastQueryMs = now;
        Background.SCHEDULER.schedule(() -> {
            var mc = Minecraft.getInstance();
            mc.execute(() -> {
                var conn = mc.getConnection();
                if (conn != null) conn.sendCommand("p list");
            });
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    public static void onChatMessage(String raw) {
        if (!rosterNeeded()) return;
        if (!seededThisSession) {
            seededThisSession = true;
            queryPartyListMs(ThreadLocalRandom.current().nextLong(1250, 1751));
        }
        if (raw.indexOf("arty") < 0 && raw.indexOf("Kicked") < 0) return;
        String msg = ChatUtil.stripColor(raw);
        Matcher m;

        if ((m = JOINED_OTHER.matcher(msg)).matches())   { addMember(m.group(1)); return; }
        if ((m = JOINED_SELF.matcher(msg)).matches()) {
            addMember(m.group(1));
            partyLeader = m.group(1);
            String self = selfName();
            if (self != null) addMember(self);
            return;
        }
        if ((m = LEFT_PARTY.matcher(msg)).matches())     { removeMember(m.group(1)); return; }
        if ((m = KICKED_PARTY.matcher(msg)).matches())   { removeMember(m.group(1)); return; }
        if ((m = KICKED_OFFLINE.matcher(msg)).matches()) { removeMember(m.group(1)); return; }
        if ((m = KICKED_DC.matcher(msg)).matches())      { removeMember(m.group(1)); return; }

        if ((m = TRANSFER_BY.matcher(msg)).matches()) {
            addMember(m.group(1)); addMember(m.group(2));
            partyLeader = m.group(1);
            return;
        }
        if ((m = TRANSFER_LEAVE.matcher(msg)).matches()) {
            addMember(m.group(1));
            partyLeader = m.group(1);
            removeMember(m.group(2));
            return;
        }
        if (PROMOTED_YOU.matcher(msg).matches()) {
            String self = selfName();
            if (self != null) partyLeader = self;
            return;
        }
        if ((m = PROMOTED_OTHER.matcher(msg)).matches()) { partyLeader = m.group(1); return; }
        if ((m = LEADER_DC.matcher(msg)).matches())      { partyLeader = m.group(1); return; }
        if ((m = LEADER_REJOIN.matcher(msg)).matches())  { partyLeader = m.group(1); return; }

        if ((m = PARTY_CHAT.matcher(msg)).matches())     { addMember(m.group(1)); return; }
        if ((m = PARTY_INVITE.matcher(msg)).matches()) {
            addMember(m.group(2));
            if (partyLeader == null) partyLeader = m.group(1);
            return;
        }

        if (PF_QUEUED.matcher(msg).matches()) {
            String self = selfName();
            if (self != null) {
                addMember(self);
                if (partyLeader == null) partyLeader = self;
            }
            return;
        }
        String joiner = partyFinderJoiner(msg);
        if (joiner != null) { addMember(joiner); return; }
        if ((m = PF_KUUDRA.matcher(msg)).find())  { addMember(m.group(1)); return; }

        for (Pattern p : DISBAND) {
            if (p.matcher(msg).find()) { disband(); return; }
        }

        if ((m = MEMBERS_LIST.matcher(msg)).matches()) {
            String type = m.group(1);
            for (String seg : m.group(2).split(" ●")) {
                Matcher mm = MEMBER_FORMAT.matcher(seg.trim());
                if (!mm.matches()) continue;
                String name = mm.group(1);
                addMember(name);
                if ("Leader".equals(type)) partyLeader = name;
            }
            return;
        }

        if ((m = PARTY_WITH.matcher(msg)).matches()) {
            for (String part : m.group(1).split(", ")) {
                Matcher mm = MEMBER_FORMAT.matcher(part.trim());
                if (mm.matches()) addMember(mm.group(1));
            }
        }
    }

    private static void addMember(String name) {
        if (name == null) return;
        for (String existing : MEMBERS) if (existing.equalsIgnoreCase(name)) return;
        MEMBERS.add(name);
    }

    private static void removeMember(String name) {
        if (name == null) return;
        MEMBERS.removeIf(n -> n.equalsIgnoreCase(name));
        if (MEMBERS.isEmpty()) partyLeader = null;
    }

    private static void disband() {
        MEMBERS.clear();
        partyLeader = null;
    }

    public static boolean isLeader() {
        String self = selfName();
        return self != null && partyLeader != null && partyLeader.equalsIgnoreCase(self);
    }

    public static int size() {
        return MEMBERS.size();
    }

    public static String getLeader() {
        return partyLeader;
    }

    public static List<String> findMembers(String partial) {
        List<String> out = new ArrayList<>();
        if (partial == null) return out;
        for (String n : MEMBERS) if (n.equalsIgnoreCase(partial)) { out.add(n); return out; }
        for (String n : MEMBERS) if (n.toLowerCase(Locale.ROOT).contains(partial.toLowerCase(Locale.ROOT))) out.add(n);
        return out;
    }

    static String selfName() {
        var mc = Minecraft.getInstance();
        if (mc.player != null) return mc.player.getName().getString();
        if (mc.getUser() != null) return mc.getUser().getName();
        return null;
    }
}
