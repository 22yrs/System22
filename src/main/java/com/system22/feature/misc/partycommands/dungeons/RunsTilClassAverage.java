package com.system22.feature.misc.partycommands.dungeons;

import com.system22.feature.misc.partycommands.PartyUtil;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class RunsTilClassAverage {

    private static final Pattern RTCA_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD +
        "(?i)rtca(?:\\s+(\\S+)(?:\\s+(\\S+)(?:\\s+(\\S+))?)?)?$");

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher rt = RTCA_CMD.matcher(text);
        if (!rt.matches()) return false;

        PartyUtil.TargetArgs a = PartyUtil.parseTargetArgs(rt.group(1), rt.group(2), rt.group(3), rt.group(4));
        int targetCa = a.level() == null ? 50 : a.level();
        if (targetCa > 1000) return true;

        int floorIdx = a.floorIdx() < 0 ? PartyUtil.M7_IDX : a.floorIdx();
        if (!PartyUtil.hasTrackedXp(floorIdx, "Active", replyTarget)) return true;

        handleRtca(a.ign(), targetCa, floorIdx, replyTarget);
        return true;
    }

    private static void handleRtca(String ign, int targetCa, int floorIdx, String replyTarget) {
        final int ca = Math.max(0, targetCa);
        final double activeXp  = PartyUtil.activeClassXpPerRun(floorIdx);
        final double passiveXp = PartyUtil.passiveClassXpPerRun(floorIdx);
        PartyUtil.fetchProfiles(ign, replyTarget, (uuid, member) -> {
            double targetXp = PartyUtil.classLevelToXp(ca);

            double diffXp    = activeXp - passiveXp;

            double[] deficits = new double[PartyUtil.CLASS_KEYS.length];
            for (int i = 0; i < PartyUtil.CLASS_KEYS.length; i++) {
                double classXp = PartyUtil.classXp(member, PartyUtil.CLASS_KEYS[i]);
                deficits[i] = Math.max(0, targetXp - classXp);
            }

            boolean[] active = new boolean[PartyUtil.CLASS_KEYS.length];
            for (int i = 0; i < PartyUtil.CLASS_KEYS.length; i++) active[i] = deficits[i] > 0;

            double T = 0;
            for (;;) {
                double sumDef = 0; int k = 0;
                for (int i = 0; i < PartyUtil.CLASS_KEYS.length; i++) if (active[i]) { sumDef += deficits[i]; k++; }
                if (k == 0) { T = 0; break; }
                T = sumDef / (diffXp + k * passiveXp);
                boolean changed = false;
                for (int i = 0; i < PartyUtil.CLASS_KEYS.length; i++) {
                    if (active[i] && deficits[i] <= passiveXp * T) {
                        active[i] = false; changed = true;
                    }
                }
                if (!changed) break;
            }

            long totalRuns = 0;
            StringBuilder parts = new StringBuilder();
            for (int i = 0; i < PartyUtil.CLASS_KEYS.length; i++) {
                if (!active[i]) continue;
                long n = (long) Math.ceil((deficits[i] - passiveXp * T) / diffXp);
                totalRuns += n;
                if (parts.length() > 0) parts.append(" | ");
                parts.append(PartyUtil.CLASS_NAMES[i]).append(' ').append(String.format(Locale.US, "%,d", n));
            }

            if (totalRuns == 0) {
                PartyUtil.sendDelayed("pc " + ign + " has Class Average " + ca, replyTarget);
                return;
            }
            PartyUtil.sendDelayed("pc " + ign + " is " + String.format(Locale.US, "%,d", totalRuns)
                + " " + PartyUtil.floorLabel(floorIdx) + " runs away from CA " + ca + " (" + parts + ")", replyTarget);
        });
    }
}
