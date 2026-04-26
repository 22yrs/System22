package com.system22.feature.misc.partycommands.dungeons;

import com.google.gson.JsonObject;
import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ChatUtil;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Secrets {

    private static final Pattern SECRETS_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)(?:secrets|s/r|s)(?:\\s+(\\S+))?$");

    public static boolean tryHandle(String text) {
        Matcher sc = SECRETS_CMD.matcher(text);
        if (!sc.matches()) return false;

        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one.");
            return true;
        }

        String ign = sc.group(2) != null ? sc.group(2) : sc.group(1);
        handleSecrets(ign, apiKey);
        return true;
    }

    private static void handleSecrets(String ign, String apiKey) {
        PartyUtil.fetchProfiles(ign, apiKey, (uuid, member) -> {
            try {
                JsonObject dungeons = member.getAsJsonObject("dungeons");
                JsonObject types    = dungeons.getAsJsonObject("dungeon_types");
                long secrets = dungeons.has("secrets") ? dungeons.get("secrets").getAsLong() : 0;
                long runs = 0;
                for (String dng : new String[]{"catacombs", "master_catacombs"}) {
                    if (!types.has(dng)) continue;
                    JsonObject d = types.getAsJsonObject(dng);
                    if (!d.has("tier_completions")) continue;
                    for (var e : d.getAsJsonObject("tier_completions").entrySet())
                        if (e.getKey().chars().allMatch(Character::isDigit))
                            runs += e.getValue().getAsLong();
                }
                String spr = runs == 0 ? "0" : String.format("%.1f", (double) secrets / runs);
                PartyUtil.sendDelayed("pc " + ign + " has " + secrets + " secrets. " + spr + " S/R");
            } catch (Exception ignored) {
                PartyUtil.mc(() -> ChatUtil.msg("§c" + ign + " has no dungeon data"));
            }
        });
    }
}
