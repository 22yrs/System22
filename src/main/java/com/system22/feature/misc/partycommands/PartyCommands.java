package com.system22.feature.misc.partycommands;

import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.dungeons.*;
import com.system22.util.ChatUtil;
import java.util.regex.Pattern;

public class PartyCommands {

    private static final Pattern DUNGEON_ENTRY = Pattern.compile("entered (?:MM? )?The Catacombs, Floor");
    private static final Pattern KUUDRA_ENTRY  = Pattern.compile("entered Kuudra's Hollow");
    private static final Pattern WHISPER_FROM  = Pattern.compile("^From (?:\\[.*?] )?(\\w+): (.+)$");

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.chatCommands) return;
        String text = ChatUtil.stripColor(raw);

        if (DUNGEON_ENTRY.matcher(text).find() || KUUDRA_ENTRY.matcher(text).find()) {
            PartyUtil.cooldownStart = System.currentTimeMillis();
            return;
        }

        java.util.regex.Matcher wm = WHISPER_FROM.matcher(text);
        if (wm.matches()) {
            String ign = wm.group(1);
            String msg = wm.group(2);
            String normalized = "Party > " + ign + ": " + msg;
            dispatch(normalized, ign, true);
            return;
        }

        if (!text.contains("Party > ")) return;
        dispatch(text, null, false);
    }

    private static boolean en(boolean priv, boolean partyFlag, boolean privFlag) {
        return priv ? privFlag : partyFlag;
    }

    private static void dispatch(String text, String replyTarget, boolean priv) {
        var s = DataStore.settings;
        if (en(priv, s.partyTime,         s.privTime)         && Clock.tryHandle(text, replyTarget))               return;
        if (en(priv, s.partyInstance,     s.privInstance)     && Instances.tryHandle(text, replyTarget))           return;
        if (en(priv, s.partyAllInvite,    s.privAllInvite)    && AllInvite.tryHandle(text, replyTarget))           return;
        if (en(priv, s.partyDisband,      s.privDisband)      && Disband.tryHandle(text, replyTarget))             return;
        if (en(priv, s.partyKick,         s.privKick)         && Kick.tryHandle(text, replyTarget))                return;
        if (en(priv, s.partyInvite,       s.privInvite)       && Invite.tryHandle(text, replyTarget))              return;
        if (en(priv, s.partyPb,           s.privPb)           && PersonalBest.tryHandle(text, replyTarget))        return;
        if (en(priv, s.partyStats,        s.privStats)        && DungeonStats.tryHandle(text, replyTarget))        return;
        if (en(priv, s.partyCata,         s.privCata)         && CatacombsLevel.tryHandle(text, replyTarget))      return;
        if (en(priv, s.partyRtc,          s.privRtc)          && RunsTilCata.tryHandle(text, replyTarget))         return;
        if (en(priv, s.partyRtca,         s.privRtca)         && RunsTilClassAverage.tryHandle(text, replyTarget)) return;
        if (en(priv, s.partySecrets,      s.privSecrets)      && Secrets.tryHandle(text, replyTarget))             return;
        if (en(priv, s.partyMp,           s.privMp)           && MagicPower.tryHandle(text, replyTarget))          return;
        if (en(priv, s.partyClassAverage, s.privClassAverage) && ClassAverage.tryHandle(text, replyTarget))        return;
        if (en(priv, s.partyRuns,         s.privRuns)         && Runs.tryHandle(text, replyTarget))                return;
        if (en(priv, s.partyFps,          s.privFps)          && FPS.tryHandle(text, replyTarget))                 return;
        if (en(priv, s.partyTps,          s.privTps)          && TPS.tryHandle(text, replyTarget))                 return;
        if (en(priv, s.partyPing,         s.privPing)         && Ping.tryHandle(text, replyTarget))                return;
        if (en(priv, s.partyGay,          s.privGay)          && Gay.tryHandle(text, replyTarget))                 return;
        if (en(priv, s.partyCookie,       s.privCookie)       && Cookie.tryHandle(text, replyTarget))              return;
        if (en(priv, s.partyRacism,       s.privRacism)       && Racism.tryHandle(text, replyTarget))              return;
    }
}
