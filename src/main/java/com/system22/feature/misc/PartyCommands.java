package com.system22.feature.misc;

import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.*;
import com.system22.feature.misc.partycommands.dungeons.*;
import java.util.regex.Pattern;

public class PartyCommands {

    private static final Pattern STRIP         = Pattern.compile("§[0-9a-fk-orA-FK-OR]");
    private static final Pattern DUNGEON_ENTRY = Pattern.compile("entered (?:MM? )?The Catacombs, Floor");
    private static final Pattern KUUDRA_ENTRY  = Pattern.compile("entered Kuudra's Hollow");

    public static void onChatMessage(String raw) {
        String text = STRIP.matcher(raw).replaceAll("");

        if (DUNGEON_ENTRY.matcher(text).find() || KUUDRA_ENTRY.matcher(text).find()) {
            PartyUtil.cooldownStart = System.currentTimeMillis();
            return;
        }

        if (!text.contains("Party > ") || !DataStore.settings.partyCommands) return;

        if (DataStore.settings.partyTime      && Clock.tryHandle(text))               return;
        if (DataStore.settings.partyInstance  && Instances.tryHandle(text))            return;
        if (DataStore.settings.partyAllInvite && AllInvite.tryHandle(text))            return;
        if (DataStore.settings.partyDisband   && Disband.tryHandle(text))              return;
        if (DataStore.settings.partyInvite    && Invite.tryHandle(text))               return;
        if (DataStore.settings.partyPb        && PersonalBest.tryHandle(text))         return;
        if (DataStore.settings.partyStats     && DungeonStats.tryHandle(text))         return;
        if (DataStore.settings.partyCata      && CatacombsLevel.tryHandle(text))       return;
        if (DataStore.settings.partyRtc       && RunsTilCata.tryHandle(text))          return;
        if (DataStore.settings.partyRtca      && RunsTilClassAverage.tryHandle(text))  return;
        if (DataStore.settings.partySecrets   && Secrets.tryHandle(text))              return;
        if (DataStore.settings.partyFps       && FPS.tryHandle(text))                  return;
    }
}
