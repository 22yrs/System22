package com.system22.feature.misc.partycommands.dungeons;

import com.google.gson.JsonObject;
import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ChatUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Runs {

    private static final Pattern RUNS_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD +
        "(?i)runs(?:\\s+(\\S+)(?:\\s+(\\S+))?)?$");

    private static final Pattern FLOOR_ARG   = Pattern.compile("^(?:e|[fm][1-7])$", Pattern.CASE_INSENSITIVE);
    private static final Pattern KUUDRA_ARG  = Pattern.compile("^t[1-5]$", Pattern.CASE_INSENSITIVE);

    // t1–t5 → Kuudra API key + display label
    private static final String[] KUUDRA_KEYS   = { "none", "hot", "burning", "fiery", "infernal" };
    private static final String[] KUUDRA_LABELS  = { "T1", "T2", "T3", "T4", "T5" };

    public static boolean tryHandle(String text) {
        Matcher m = RUNS_CMD.matcher(text);
        if (!m.matches()) return false;

        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one.");
            return true;
        }

        String sender = m.group(1);

        List<String> args = new ArrayList<>();
        for (String a : new String[]{ m.group(2), m.group(3) })
            if (a != null) args.add(a);

        String target, floorArg;
        if (args.isEmpty()) {
            target = sender; floorArg = null;
        } else if (args.size() == 1) {
            String a = args.get(0);
            if (FLOOR_ARG.matcher(a).matches() || KUUDRA_ARG.matcher(a).matches()) { target = sender; floorArg = a; }
            else                                                                    { target = a;      floorArg = null; }
        } else {
            String a = args.get(0), b = args.get(1);
            boolean aIsFloor = FLOOR_ARG.matcher(a).matches() || KUUDRA_ARG.matcher(a).matches();
            boolean bIsFloor = FLOOR_ARG.matcher(b).matches() || KUUDRA_ARG.matcher(b).matches();
            if      (aIsFloor) { floorArg = a; target = b; }
            else if (bIsFloor) { target = a;   floorArg = b; }
            else               { target = a;   floorArg = null; }
        }

        handleRuns(target, floorArg);
        return true;
    }

    private static void handleRuns(String ign, String floorArg) {
        String apiKey = DataStore.settings.hypixelApiKey;

        // Kuudra tier
        if (floorArg != null && KUUDRA_ARG.matcher(floorArg).matches()) {
            int tier = Character.getNumericValue(floorArg.charAt(1)) - 1; // t1=0, t5=4
            String key = KUUDRA_KEYS[tier];
            String lbl = KUUDRA_LABELS[tier];
            PartyUtil.fetchProfiles(ign, apiKey, (uuid, member) -> {
                long count = extractKuudraRuns(member, key);
                String out = count < 0
                    ? ign + " has no " + lbl + " Kuudra runs"
                    : ign + " has " + count + " " + lbl + " Kuudra Runs";
                PartyUtil.sendDelayed("pc " + out);
            });
            return;
        }

        // Dungeon floor
        final String dng, fl, lbl;
        if (floorArg == null) {
            dng = "master_catacombs"; fl = "7"; lbl = "M7";
        } else {
            String f = floorArg.toLowerCase();
            if      (f.equals("e"))                          { dng = "catacombs";        fl = "0"; lbl = "Entrance"; }
            else if (f.length() == 2 && f.charAt(0) == 'f') { dng = "catacombs";        fl = String.valueOf(f.charAt(1)); lbl = "F" + fl; }
            else if (f.length() == 2 && f.charAt(0) == 'm') { dng = "master_catacombs"; fl = String.valueOf(f.charAt(1)); lbl = "M" + fl; }
            else { ChatUtil.msg("§cInvalid — use e, f1–f7, m1–m7, or t1–t5"); return; }
        }

        PartyUtil.fetchProfiles(ign, apiKey, (uuid, member) -> {
            long count = extractDungeonRuns(member, dng, fl);
            String out = count < 0
                ? ign + " has no " + lbl + " runs"
                : ign + " has " + count + " " + lbl + " Runs";
            PartyUtil.sendDelayed("pc " + out);
        });
    }

    private static long extractDungeonRuns(JsonObject member, String dng, String fl) {
        try {
            JsonObject types = member.getAsJsonObject("dungeons").getAsJsonObject("dungeon_types");
            if (!types.has(dng)) return -1;
            JsonObject floorData = types.getAsJsonObject(dng);
            if (!floorData.has("tier_completions")) return -1;
            JsonObject completions = floorData.getAsJsonObject("tier_completions");
            if (!completions.has(fl)) return 0;
            return completions.get(fl).getAsLong();
        } catch (Exception e) { return -1; }
    }

    private static long extractKuudraRuns(JsonObject member, String tierKey) {
        try {
            JsonObject kuudra = member.getAsJsonObject("nether_island_player_data")
                                      .getAsJsonObject("kuudra_completed_tiers");
            if (!kuudra.has(tierKey)) return 0;
            return kuudra.get(tierKey).getAsLong();
        } catch (Exception e) { return -1; }
    }
}
