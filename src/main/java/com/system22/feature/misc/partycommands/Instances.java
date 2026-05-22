package com.system22.feature.misc.partycommands;

import com.system22.util.ChatUtil;

import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class Instances {

    private static final Pattern FLOOR_CMD    = Pattern.compile(
        PartyUtil.PARTY_PFX + "(.+?): " + PartyUtil.CMD + "(?i)f([1-7])$");
    private static final Pattern ENTRANCE_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + "(.+?): " + PartyUtil.CMD + "(?i)e$");
    private static final Pattern MASTER_CMD   = Pattern.compile(
        PartyUtil.PARTY_PFX + "(.+?): " + PartyUtil.CMD + "(?i)m([1-7])$");
    private static final Pattern KUUDRA_CMD   = Pattern.compile(
        PartyUtil.PARTY_PFX + "(.+?): " + PartyUtil.CMD + "(?i)t([1-5])$");

    private static final Map<String, String> FLOOR_CMDS = Map.of(
        "1", "CATACOMBS_FLOOR_ONE",   "2", "CATACOMBS_FLOOR_TWO",
        "3", "CATACOMBS_FLOOR_THREE", "4", "CATACOMBS_FLOOR_FOUR",
        "5", "CATACOMBS_FLOOR_FIVE",  "6", "CATACOMBS_FLOOR_SIX",
        "7", "CATACOMBS_FLOOR_SEVEN"
    );

    private static final Map<String, String> MASTER_CMDS = Map.of(
        "1", "MASTER_CATACOMBS_FLOOR_ONE",   "2", "MASTER_CATACOMBS_FLOOR_TWO",
        "3", "MASTER_CATACOMBS_FLOOR_THREE", "4", "MASTER_CATACOMBS_FLOOR_FOUR",
        "5", "MASTER_CATACOMBS_FLOOR_FIVE",  "6", "MASTER_CATACOMBS_FLOOR_SIX",
        "7", "MASTER_CATACOMBS_FLOOR_SEVEN"
    );

    private static final Map<String, String> KUUDRA_CMDS = Map.of(
        "1", "KUUDRA_NORMAL", "2", "KUUDRA_HOT",   "3", "KUUDRA_BURNING",
        "4", "KUUDRA_FIERY",  "5", "KUUDRA_INFERNAL"
    );

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher f = FLOOR_CMD.matcher(text);
        if (f.matches()) { handleInstance(FLOOR_CMDS.get(f.group(2)), replyTarget); return true; }
        if (ENTRANCE_CMD.matcher(text).matches()) { handleInstance("CATACOMBS_ENTRANCE", replyTarget); return true; }
        Matcher m = MASTER_CMD.matcher(text);
        if (m.matches()) { handleInstance(MASTER_CMDS.get(m.group(2)), replyTarget); return true; }
        Matcher k = KUUDRA_CMD.matcher(text);
        if (k.matches()) { handleInstance(KUUDRA_CMDS.get(k.group(2)), replyTarget); return true; }
        return false;
    }

    private static void handleInstance(String code, String replyTarget) {
        if (code == null) return;
        if (PartyUtil.isOnCooldown()) {
            long rem = (PartyUtil.COOLDOWN_MS - (System.currentTimeMillis() - PartyUtil.cooldownStart)) / 1000;
            ChatUtil.msg("§cInstance cooldown active §7(" + rem + "s)");
            return;
        }
        PartyUtil.sendDelayed("joininstance " + code, replyTarget);
    }
}
