package com.system22.feature.misc.partycommands.dungeons;

import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ChatUtil;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MagicPower {

    private static final Pattern MP_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)mp(?:\\s+(\\S+))?$");

    public static boolean tryHandle(String text) {
        Matcher mp = MP_CMD.matcher(text);
        if (!mp.matches()) return false;

        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one.");
            return true;
        }

        String ign = mp.group(2) != null ? mp.group(2) : mp.group(1);
        handleMp(ign, apiKey);
        return true;
    }

    private static void handleMp(String ign, String apiKey) {
        PartyUtil.fetchProfiles(ign, apiKey, (uuid, member) -> {
            String mp = PartyUtil.formatMagicPower(member);
            PartyUtil.sendDelayed("pc " + ign + " has " + mp + " highest mp");
        });
    }
}
