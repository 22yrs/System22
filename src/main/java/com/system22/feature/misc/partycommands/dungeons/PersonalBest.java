package com.system22.feature.misc.partycommands.dungeons;

import com.system22.data.DataStore;
import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ChatUtil;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PersonalBest {

    private static final Pattern PB_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD +
        "(?i)pb(?:\\s+(\\S+)(?:\\s+(\\S+)(?:\\s+(\\S+))?)?)?$");

    // Valid floor identifiers: e, f1–f7, m1–m7
    private static final Pattern FLOOR_ARG = Pattern.compile("^(?:e|[fm][1-7])$", Pattern.CASE_INSENSITIVE);
    // Tier words to silently ignore: s+, s, a+, a, b, c, d
    private static final Pattern TIER_ARG  = Pattern.compile("^(?:s\\+?|a\\+?|[b-d])$", Pattern.CASE_INSENSITIVE);

    public static boolean tryHandle(String text) {
        Matcher pb = PB_CMD.matcher(text);
        if (!pb.matches()) return false;

        String apiKey = DataStore.settings.hypixelApiKey;
        if (apiKey == null || apiKey.isBlank()) {
            ChatUtil.msg("§cNo API key — run §e/22 key <key> §cto set one.");
            return true;
        }

        String sender = pb.group(1);

        // Collect non-null args, stripping tier words (s+, s, a, etc.) — order doesn't matter
        List<String> args = new ArrayList<>();
        for (String a : new String[]{ pb.group(2), pb.group(3), pb.group(4) }) {
            if (a != null && !TIER_ARG.matcher(a).matches()) args.add(a);
        }

        String target, floorArg;
        if (args.isEmpty()) {
            target = sender; floorArg = null;
        } else if (args.size() == 1) {
            String a = args.get(0);
            if (FLOOR_ARG.matcher(a).matches()) { target = sender; floorArg = a; }
            else                                { target = a;      floorArg = null; }
        } else {
            // 2 meaningful args — one is floor, one is ign (either order)
            String a = args.get(0), b = args.get(1);
            if      (FLOOR_ARG.matcher(a).matches()) { floorArg = a; target = b; }
            else if (FLOOR_ARG.matcher(b).matches()) { target = a;   floorArg = b; }
            else                                     { target = a;   floorArg = null; } // neither is floor
        }

        handlePb(target, floorArg);
        return true;
    }

    private static void handlePb(String ign, String floorArg) {
        String apiKey = DataStore.settings.hypixelApiKey;
        final String dng, fl, lbl;
        if (floorArg == null) {
            dng = "master_catacombs"; fl = "7"; lbl = "M7";
        } else {
            String f = floorArg.toLowerCase();
            if      (f.equals("e"))                          { dng = "catacombs";        fl = "0"; lbl = "E";  }
            else if (f.length() == 2 && f.charAt(0) == 'f') { dng = "catacombs";        fl = String.valueOf(f.charAt(1)); lbl = "F" + fl; }
            else if (f.length() == 2 && f.charAt(0) == 'm') { dng = "master_catacombs"; fl = String.valueOf(f.charAt(1)); lbl = "M" + fl; }
            else { ChatUtil.msg("§cInvalid floor — use e, f1–f7, or m1–m7"); return; }
        }
        PartyUtil.fetchProfiles(ign, apiKey, (uuid, member) -> {
            long[] pb = PartyUtil.extractPb(member, dng, fl);
            String out = pb[0] < 0
                ? ign + " has no " + lbl + " PB"
                : ign + ": " + PartyUtil.formatTime(pb[0]) + PartyUtil.tierSuffix(pb[1]) + " " + lbl;
            PartyUtil.sendDelayed("pc " + out);
        });
    }
}
