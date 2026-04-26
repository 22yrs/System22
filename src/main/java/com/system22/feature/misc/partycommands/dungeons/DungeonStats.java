package com.system22.feature.misc.partycommands.dungeons;

import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ChatUtil;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DungeonStats {

    private static final Pattern STATS_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)stats(?:\\s+(\\S+))?$");

    public static boolean tryHandle(String text) {
        Matcher st = STATS_CMD.matcher(text);
        if (!st.matches()) return false;

        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one.");
            return true;
        }

        String target = st.group(2) != null ? st.group(2) : st.group(1);
        handleStats(target, apiKey);
        return true;
    }

    private static void handleStats(String ign, String apiKey) {
        PartyUtil.fetchProfiles(ign, apiKey, (uuid, member) -> {
            String cata  = PartyUtil.formatCataLevel(member);
            String spr   = PartyUtil.formatSecretsPerRun(member);
            String mp    = PartyUtil.formatMagicPower(member);
            long[] pb    = PartyUtil.extractPb(member, "master_catacombs", "7");
            String pbStr = pb[0] < 0 ? "No M7 PB" : PartyUtil.formatTime(pb[0]) + PartyUtil.tierSuffix(pb[1]) + " M7";
            PartyUtil.sendDelayed("pc " + cata + ", " + spr + " S/R, " + mp + " MP, " + pbStr);
        });
    }
}
