package com.system22.feature.misc.partycommands;

import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.dungeons.*;
import java.util.regex.Pattern;

public class PartyCommands {

    private static final Pattern STRIP         = Pattern.compile("§[0-9a-fk-orA-FK-OR]");
    private static final Pattern DUNGEON_ENTRY = Pattern.compile("entered (?:MM? )?The Catacombs, Floor");
    private static final Pattern KUUDRA_ENTRY  = Pattern.compile("entered Kuudra's Hollow");
    // "From [RANK] IGN: message" — incoming whispers only
    private static final Pattern WHISPER_FROM  = Pattern.compile("^From (?:\\[.*?] )?(\\w+): (.+)$");

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.chatCommands) return;
        String text = STRIP.matcher(raw).replaceAll("");

        if (DUNGEON_ENTRY.matcher(text).find() || KUUDRA_ENTRY.matcher(text).find()) {
            PartyUtil.cooldownStart = System.currentTimeMillis();
            return;
        }

        // ── Whisper handling ─────────────────────────────────────────────────
        if (DataStore.settings.partyPrivateMessages) {
            java.util.regex.Matcher wm = WHISPER_FROM.matcher(text);
            if (wm.matches()) {
                String ign = wm.group(1);
                String msg = wm.group(2);
                String normalized = "Party > " + ign + ": " + msg;
                dispatch(normalized, ign);
                return;
            }
        }

        // ── Party chat handling ──────────────────────────────────────────────
        if (!DataStore.settings.partyCommands) return;
        if (!text.contains("Party > ")) return;
        dispatch(text, null);
    }

    private static void dispatch(String text, String replyTarget) {
        if (DataStore.settings.partyTime      && Clock.tryHandle(text, replyTarget))               return;
        if (DataStore.settings.partyInstance  && Instances.tryHandle(text, replyTarget))            return;
        if (DataStore.settings.partyAllInvite && AllInvite.tryHandle(text, replyTarget))            return;
        if (DataStore.settings.partyDisband   && Disband.tryHandle(text, replyTarget))              return;
        if (DataStore.settings.partyKick      && Kick.tryHandle(text, replyTarget))                 return;
        if (DataStore.settings.partyInvite    && Invite.tryHandle(text, replyTarget))               return;
        if (DataStore.settings.partyPb        && PersonalBest.tryHandle(text, replyTarget))         return;
        if (DataStore.settings.partyStats     && DungeonStats.tryHandle(text, replyTarget))         return;
        if (DataStore.settings.partyCata      && CatacombsLevel.tryHandle(text, replyTarget))       return;
        if (DataStore.settings.partyRtc       && RunsTilCata.tryHandle(text, replyTarget))          return;
        if (DataStore.settings.partyRtca      && RunsTilClassAverage.tryHandle(text, replyTarget))  return;
        if (DataStore.settings.partySecrets   && Secrets.tryHandle(text, replyTarget))              return;
        if (DataStore.settings.partyMp           && MagicPower.tryHandle(text, replyTarget))          return;
        if (DataStore.settings.partyClassAverage && ClassAverage.tryHandle(text, replyTarget))       return;
        if (DataStore.settings.partyRuns         && Runs.tryHandle(text, replyTarget))               return;
        if (DataStore.settings.partyFps        && FPS.tryHandle(text, replyTarget))                  return;
        if (DataStore.settings.partyTps        && TPS.tryHandle(text, replyTarget))                  return;
        if (DataStore.settings.partyPing       && Ping.tryHandle(text, replyTarget))                 return;
    }
}
