package com.system22.feature.misc.partycommands.dungeons;

import com.google.gson.JsonObject;
import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ChatUtil;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Secrets {

    private static final Pattern SECRETS_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)(?:secrets|s/r|s)(?:\\s+(\\S+))?$");

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher sc = SECRETS_CMD.matcher(text);
        if (!sc.matches()) return false;

        String ign = sc.group(2) != null ? sc.group(2) : sc.group(1);
        handleSecrets(ign, replyTarget);
        return true;
    }

    private static void handleSecrets(String ign, String replyTarget) {
        PartyUtil.fetchProfiles(ign, replyTarget, (uuid, member) -> {
            try {
                JsonObject dungeons = member.getAsJsonObject("dungeons");
                long secrets = dungeons.has("secrets") ? dungeons.get("secrets").getAsLong() : 0;
                String spr = PartyUtil.formatSecretsPerRun(member);
                PartyUtil.sendDelayed("pc " + ign + " has " + String.format(Locale.US, "%,d", secrets) + " secrets. " + spr + " S/R", replyTarget);
            } catch (Exception ignored) {
                PartyUtil.mc(() -> ChatUtil.msg("§c" + ign + " has no dungeon data"));
            }
        });
    }
}
