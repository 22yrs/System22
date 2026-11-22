package com.system22.feature.misc.partycommands.dungeons;

import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ErrorReport;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PersonalBest {

    private static final Pattern PB_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD +
        "(?i)pb(?:\\s+(\\S+)(?:\\s+(\\S+)(?:\\s+(\\S+))?)?)?$");

    private static final Pattern FLOOR_ARG = Pattern.compile("^(?:e|entrance|[fm][1-7])$", Pattern.CASE_INSENSITIVE);
    private static final Pattern TIER_ARG  = Pattern.compile("^(?:s\\+?|a\\+?|[b-d])$", Pattern.CASE_INSENSITIVE);

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher pb = PB_CMD.matcher(text);
        if (!pb.matches()) return false;

        String sender = pb.group(1);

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
            String a = args.get(0), b = args.get(1);
            if      (FLOOR_ARG.matcher(a).matches()) { floorArg = a; target = b; }
            else if (FLOOR_ARG.matcher(b).matches()) { target = a;   floorArg = b; }
            else                                     { target = a;   floorArg = null; }
        }

        handlePb(target, floorArg, replyTarget);
        return true;
    }

    private static void handlePb(String ign, String floorArg, String replyTarget) {
        PartyUtil.FloorRef ref = PartyUtil.floorRef(floorArg);
        if (ref == null) { ErrorReport.alert("E1615", "Party Command Personal Best", "unknown floor argument: " + floorArg); PartyUtil.fail(replyTarget, "§cInvalid floor, use e/entrance, f1-f7, or m1-m7", false); return; }
        PartyUtil.fetchProfiles(ign, replyTarget, (uuid, member) -> {
            long[] pb = PartyUtil.extractPb(member, ref.dungeon(), ref.tier());
            String out = pb[0] < 0
                ? ign + " has no " + ref.label() + " PB"
                : ign + " has a " + PartyUtil.formatTime(pb[0]) + PartyUtil.tierSuffix(pb[1]) + " " + ref.label() + " PB";
            PartyUtil.sendDelayed("pc " + out, replyTarget);
        });
    }
}
