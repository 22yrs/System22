package com.system22.feature.misc.partycommands;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.system22.data.DataStore;
import com.system22.feature.misc.LiveSocket;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;

import java.util.Locale;
import java.util.Set;

public final class IrcCommands {

    private static final String MARK = "\u0001irc:";
    private static final Set<String> ANY = Set.of(
        "c", "cata", "class", "classaverage", "ca", "cl", "stats", "mp", "pb", "runs", "rtc", "rtca",
        "secrets", "s/r", "s", "gay", "racism", "time", "clock");
    private static final Set<String> SELF = Set.of("fps", "tps", "ping", "cookie", "playing");
    private static final Set<String> BARE = Set.of("gay", "racism", "time", "clock");

    private static String current;
    private static boolean currentHit;

    private IrcCommands() {}

    public static boolean isIrc(String replyTarget) {
        return replyTarget != null && replyTarget.startsWith(MARK);
    }

    public static void ask(JsonObject ask) {
        String id = str(ask.get("id"));
        String cmd = str(ask.get("cmd"));
        if (id == null || cmd == null) return;
        String args = str(ask.get("args"));
        String from = str(ask.get("from"));
        Minecraft.getInstance().execute(() -> ErrorReport.run("E1927", "IRC Command Ask", () -> run(id, cmd.toLowerCase(Locale.ROOT), args, from)));
    }

    private static void run(String id, String cmd, String args, String from) {
        boolean self = SELF.contains(cmd);
        if (!self && !ANY.contains(cmd)) {
            send(id, "Unknown command", true, null);
            return;
        }
        if (!DataStore.settings.ircCommands) {
            send(id, null, false, "off");
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (self && (mc.level == null || mc.player == null)) {
            send(id, null, false, "noworld");
            return;
        }
        String sender = from == null || from.isBlank() ? "?" : from.trim();
        String rest = args == null || BARE.contains(cmd) ? "" : args.replaceAll("\\s+", " ").trim();
        String text = "Party > " + sender + ": ." + cmd + (rest.isEmpty() ? "" : " " + rest);
        current = id;
        currentHit = false;
        try {
            PartyCommands.dispatchIrc(text, MARK + id);
        } finally {
            current = null;
        }
        if (!currentHit) send(id, "Invalid usage", false, null);
    }

    public static void touch(String replyTarget) {
        String c = current;
        if (c != null && isIrc(replyTarget) && replyTarget.substring(MARK.length()).equals(c)) currentHit = true;
    }

    public static void answer(String replyTarget, String text, boolean retry) {
        answer(replyTarget, text, retry, null);
    }

    public static void answer(String replyTarget, String text, boolean retry, JsonArray card) {
        touch(replyTarget);
        String plain = text.replaceAll("§.", "").trim();
        send(replyTarget.substring(MARK.length()), plain, retry, null, card);
    }

    private static void send(String id, String text, boolean retry, String err) {
        send(id, text, retry, err, null);
    }

    private static void send(String id, String text, boolean retry, String err, JsonArray card) {
        ErrorReport.run("E1928", "IRC Command Answer", () -> {
            JsonObject o = new JsonObject();
            o.addProperty("t", "answer");
            o.addProperty("id", id);
            if (err != null) o.addProperty("err", err);
            else {
                o.addProperty("text", text);
                if (retry) o.addProperty("retry", true);
                if (card != null) o.add("card", card);
            }
            LiveSocket.send(o.toString(), null);
        });
    }

    private static String str(JsonElement e) {
        return e != null && e.isJsonPrimitive() ? e.getAsString() : null;
    }
}
