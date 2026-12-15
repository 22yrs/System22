package com.system22.feature.misc.partycommands.dungeons;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.system22.feature.misc.partycommands.IrcCommands;
import com.system22.feature.misc.partycommands.PartyUtil;
import com.system22.util.ErrorReport;
import com.system22.util.Http;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class DungeonStats {

    private static final Pattern STATS_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + PartyUtil.SENDER + ": " + PartyUtil.CMD + "(?i)stats(?:\\s+(\\S+))?$");

    public static boolean tryHandle(String text, String replyTarget) {
        Matcher st = STATS_CMD.matcher(text);
        if (!st.matches()) return false;

        String target = st.group(2) != null ? st.group(2) : st.group(1);
        handleStats(target, replyTarget);
        return true;
    }

    private static void handleStats(String ign, String replyTarget) {
        PartyUtil.fetchProfiles(ign, replyTarget, (uuid, member) -> {
            String cata  = PartyUtil.formatCataLevel(member);
            String spr   = PartyUtil.formatSecretsPerRun(member);
            String mp    = PartyUtil.formatMagicPower(member);
            long[] pb    = PartyUtil.extractPb(member, "master_catacombs", "7");
            String pbStr = pb[0] < 0 ? "no M7 PB" : "a PB of " + PartyUtil.formatTime(pb[0]) + PartyUtil.tierSuffix(pb[1]);
            String text  = ign + " is " + cata + " with " + spr + " S/R, " + mp + " MP, with " + pbStr;
            if (IrcCommands.isIrc(replyTarget)) IrcCommands.answer(replyTarget, text, false, card(ign, member));
            else PartyUtil.sendDelayed("pc " + text, replyTarget);
        });
    }

    private static JsonArray card(String ign, JsonObject member) {
        try {
            JsonArray card = new JsonArray();
            String name = Http.mojangCasedName(ign);
            row(card, name == null ? ign : name);
            String mp = PartyUtil.formatMagicPower(member);
            mp = mp.equals("?") ? "-" : String.format(Locale.US, "%,d", Integer.parseInt(mp));
            String cata = PartyUtil.formatCataLevel(member);
            if (cata.equals("C?")) {
                row(card, "No Catacombs data");
                row(card, "Magical Power", mp);
                return card;
            }
            JsonObject dungeons = member.getAsJsonObject("dungeons");
            long runs = PartyUtil.totalRuns(member);
            row(card, "Catacombs", cata.substring(1), "Class Average", classAverage(member));
            row(card, "Secrets", dungeons.has("secrets")
                ? String.format(Locale.US, "%,d", dungeons.get("secrets").getAsLong()) + " (" + PartyUtil.formatSecretsPerRun(member) + " per run)" : "-");
            row(card, "Magical Power", mp, "Runs", runs == 0 ? "-" : String.format(Locale.US, "%,d", runs));
            row(card, "Personal Best F7", best(member, "catacombs"), "M7", best(member, "master_catacombs"));
            return card;
        } catch (Throwable t) {
            ErrorReport.send("E1936", "IRC Stats Card", t);
            return null;
        }
    }

    private static void row(JsonArray card, String... parts) {
        JsonArray line = new JsonArray();
        for (String p : parts) line.add(p);
        card.add(line);
    }

    private static String classAverage(JsonObject member) {
        if (!member.getAsJsonObject("dungeons").has("player_classes")) return "-";
        double sum = 0;
        for (String key : PartyUtil.CLASS_KEYS) sum += PartyUtil.classLevel(PartyUtil.classXp(member, key));
        return String.format(Locale.US, "%.2f", sum / PartyUtil.CLASS_KEYS.length);
    }

    private static String best(JsonObject member, String dungeon) {
        long[] pb = PartyUtil.extractPb(member, dungeon, "7");
        return pb[0] < 0 ? "-" : PartyUtil.formatTime(pb[0]) + PartyUtil.tierSuffix(pb[1]);
    }
}
