package com.system22.feature.misc.partycommands;

import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.feature.general.ClientStatsTracker;
import com.system22.feature.general.PingTracker;
import com.system22.feature.general.TpsTracker;
import com.system22.feature.general.tablist.TabListParser;
import com.system22.feature.misc.Notch;
import com.system22.feature.misc.NowPlaying;
import com.system22.feature.misc.partycommands.dungeons.*;
import com.system22.mixin.PlayerTabOverlayAccessor;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.time.LocalTime;
import java.util.Locale;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class PartyCommands {

    private static final Pattern DUNGEON_ENTRY = Pattern.compile("entered (?:MM? )?The Catacombs, Floor");
    private static final Pattern KUUDRA_ENTRY  = Pattern.compile("entered Kuudra's Hollow");
    private static final Pattern WHISPER_FROM  = Pattern.compile("^From (?:\\[.*?] )?(\\w+): (.+)$");

    private static final Pattern ANY_CMD = Pattern.compile(
        PartyUtil.PARTY_PFX + "(\\S+): " + PartyUtil.CMD + "(\\w+)");
    private static final Pattern IGN = Pattern.compile("\\w{1,16}");

    private static final long PING_REPLY_DELAY_MS = PingTracker.BURST_MS + 100L;

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.chatCommands) return;
        String text = ChatUtil.stripColor(raw);

        if (text.contains("entered ") && !ChatUtil.isPlayerChat(text) && (DUNGEON_ENTRY.matcher(text).find() || KUUDRA_ENTRY.matcher(text).find())) {
            PartyUtil.startCooldown();
            return;
        }

        if (text.startsWith("From ")) {
            Matcher wm = WHISPER_FROM.matcher(text);
            if (wm.matches()) {
                String ign = wm.group(1);
                String msg = wm.group(2);
                String normalized = "Party > " + ign + ": " + msg;
                dispatch(normalized, ign, true, false);
                return;
            }
        }

        if (!text.contains("Party > ")) return;
        dispatch(text, null, false, false);
    }

    private static boolean en(boolean irc, boolean priv, boolean partyFlag, boolean privFlag) {
        return irc || (priv ? privFlag : partyFlag);
    }

    public static void dispatchIrc(String text, String replyTarget) {
        dispatch(text, replyTarget, false, true);
    }

    private static void dispatch(String text, String replyTarget, boolean priv, boolean irc) {
        Matcher cm = ANY_CMD.matcher(text);
        if (!cm.find()) return;
        String sender = cm.group(1);
        String word   = cm.group(2).toLowerCase(Locale.ROOT);
        String rest   = text.substring(cm.end()).trim();
        boolean bare  = rest.isEmpty();
        Settings s = DataStore.settings;
        switch (word) {
            case "time", "clock" -> { if (bare && en(irc, priv, s.partyTime, s.privTime)) sendTime(replyTarget); }
            case "ai", "allinv" -> {
                if (bare && en(irc, priv, s.partyAllInvite, s.privAllInvite) && PartyTracker.mayLead(priv)) PartyUtil.sendDelayed("p setting allinvite", replyTarget);
            }
            case "disband", "d", "dis" -> {
                if (bare && en(irc, priv, s.partyDisband, s.privDisband) && PartyTracker.mayLead(priv)) PartyUtil.sendDelayed("p disband", replyTarget);
            }
            case "kick", "k" -> { if (en(irc, priv, s.partyKick, s.privKick)) Kick.tryHandle(text, replyTarget); }
            case "inv" -> {
                if (IGN.matcher(rest).matches() && en(irc, priv, s.partyInvite, s.privInvite) && PartyTracker.mayLead(priv)) PartyUtil.sendDelayed("p invite " + rest, replyTarget);
            }
            case "fps" -> {
                if (bare && en(irc, priv, s.partyFps, s.privFps)) {
                    if (ClientStatsTracker.getCurrentFps() <= 0) ErrorReport.alert("E1514", "Client Stats", "FPS read as 0 for the fps command");
                    PartyUtil.sendDelayed("pc FPS: " + ClientStatsTracker.getCurrentFps()
                            + ", Avg: " + ClientStatsTracker.getAvgFps(), replyTarget);
                }
            }
            case "tps" -> {
                if (bare && en(irc, priv, s.partyTps, s.privTps)) {
                    if (TpsTracker.none()) ErrorReport.alert("E1515", "TPS Tracker", "no server tick has been counted, 20.0 sent for the tps command");
                    PartyUtil.sendDelayed(String.format(Locale.US, "pc TPS: %.1f, Avg: %.1f",
                            TpsTracker.getCurrentTps(), TpsTracker.getAvgTps()), replyTarget);
                }
            }
            case "ping" -> { if (bare && en(irc, priv, s.partyPing, s.privPing)) sendPing(replyTarget); }
            case "gay" -> {
                if (bare && en(irc, priv, s.partyGay, s.privGay)) {
                    PartyUtil.sendDelayed("pc " + sender + " is " + randomPct() + "% gay", replyTarget);
                }
            }
            case "cookie" -> {
                if (bare && en(irc, priv, s.partyCookie, s.privCookie)) ErrorReport.run("E422", "Cookie Command", () -> sendCookie(replyTarget));
            }
            case "playing" -> { if (bare && irc) sendPlaying(replyTarget); }
            case "racism" -> {
                if (bare && en(irc, priv, s.partyRacism, s.privRacism)) {
                    PartyUtil.sendDelayed("pc " + sender + " is " + randomPct() + "% racist. Racism is not allowed!", replyTarget);
                }
            }
            default -> dispatchApi(text, replyTarget, priv, irc, s);
        }
    }

    private static int randomPct() {
        return ThreadLocalRandom.current().nextInt(1, 101);
    }

    private static void sendTime(String replyTarget) {
        LocalTime t = LocalTime.now();
        int h = t.getHour() % 12;
        if (h == 0) h = 12;
        PartyUtil.sendDelayed(String.format(Locale.US, "pc %d:%02d:%02d %s",
                h, t.getMinute(), t.getSecond(), t.getHour() >= 12 ? "PM" : "AM"), replyTarget);
    }

    private static void sendPlaying(String replyTarget) {
        NowPlaying.Track t = NowPlaying.track();
        if (t == null || !t.playing()) {
            PartyUtil.sendDelayed("pc Not playing anything", replyTarget);
            return;
        }
        String time = t.dur() > 0 ? " (" + Notch.time(t.position(System.currentTimeMillis())) + "/" + Notch.time(t.dur()) + ")" : "";
        PartyUtil.sendDelayed("pc " + t.title() + (t.artist().isEmpty() ? "" : " - " + t.artist()) + time, replyTarget);
    }

    private static void sendCookie(String replyTarget) {
        Component footer = ((PlayerTabOverlayAccessor) Minecraft.getInstance().gui.hud.getTabList()).getFooter();
        String buff = TabListParser.cookieBuff(footer);
        String ign = Minecraft.getInstance().getUser().getName();
        PartyUtil.sendDelayed(buff == null ? "pc Cookie Buff: N/A"
                : buff.equals("Not Active") ? "pc " + ign + " does not have an active Cookie Buff"
                : "pc " + ign + " has " + buff + " of Cookie Buff", replyTarget);
    }

    private static void sendPing(String replyTarget) {
        IrcCommands.touch(replyTarget);
        PingTracker.request();
        Background.SCHEDULER.schedule(() -> Minecraft.getInstance().execute(() -> {
            int cur = PingTracker.getCurrentPing();
            int avg = PingTracker.getAvgPing();
            if (cur < 0) ErrorReport.alert("E1516", "Ping Tracker", "no reply from the server within " + PING_REPLY_DELAY_MS + " ms, N/A sent for the ping command");
            PartyUtil.sendDelayed(cur < 0 ? "pc Ping: N/A" : "pc Ping: " + cur + "ms, Avg: " + avg + "ms", replyTarget);
        }), PING_REPLY_DELAY_MS, TimeUnit.MILLISECONDS);
    }

    private static void dispatchApi(String text, String replyTarget, boolean priv, boolean irc, Settings s) {
        if (en(irc, priv, s.partyInstance,     s.privInstance)     && Instances.tryHandle(text, replyTarget))           return;
        if (en(irc, priv, s.partyPb,           s.privPb)           && PersonalBest.tryHandle(text, replyTarget))        return;
        if (en(irc, priv, s.partyStats,        s.privStats)        && DungeonStats.tryHandle(text, replyTarget))        return;
        if (en(irc, priv, s.partyCata,         s.privCata)         && CatacombsLevel.tryHandle(text, replyTarget))      return;
        if (en(irc, priv, s.partyRtc,          s.privRtc)          && RunsTilCata.tryHandle(text, replyTarget))         return;
        if (en(irc, priv, s.partyRtca,         s.privRtca)         && RunsTilClassAverage.tryHandle(text, replyTarget)) return;
        if (en(irc, priv, s.partySecrets,      s.privSecrets)      && Secrets.tryHandle(text, replyTarget))             return;
        if (en(irc, priv, s.partyMp,           s.privMp)           && MagicPower.tryHandle(text, replyTarget))          return;
        if (en(irc, priv, s.partyClassAverage, s.privClassAverage) && ClassAverage.tryHandle(text, replyTarget))        return;
        if (en(irc, priv, s.partyRuns,         s.privRuns)         && Runs.tryHandle(text, replyTarget))                return;
    }
}
