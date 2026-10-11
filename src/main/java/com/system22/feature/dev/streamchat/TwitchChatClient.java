package com.system22.feature.dev.streamchat;

import com.system22.util.ErrorReport;

import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

public final class TwitchChatClient {

    private static final String HOST = "irc.chat.twitch.tv";
    private static final int    PORT = 6697;

    private static final int READ_TIMEOUT_MS = 360_000;

    private final String channel;
    private final Consumer<StreamMessage> sink;
    private final Consumer<String> status;

    private volatile boolean started = false;
    private volatile Thread  thread;
    private volatile Socket  socket;
    private volatile BufferedWriter out;

    private volatile String  roomId;
    private volatile boolean setsRequested = false;
    private volatile boolean joined = false;

    public TwitchChatClient(String channel, Consumer<StreamMessage> sink, Consumer<String> status) {
        this.channel = channel.toLowerCase(Locale.ROOT).replace("#", "").replace("@", "").trim();
        this.sink    = sink;
        this.status  = status;
    }

    public boolean isRunning() { return started; }
    public String  channel()   { return channel; }

    public synchronized void start() {
        if (channel.isEmpty()) {
            status.accept("§cTwitch: no channel set.");
            return;
        }
        if (started) return;
        started = true;
        Thread t = new Thread(this::runLoop, "System22-TwitchChat");
        t.setDaemon(true);
        thread = t;
        t.start();
    }

    public synchronized void stop() {
        started = false;
        closeQuietly();
        Thread t = thread;
        if (t != null) t.interrupt();
        thread = null;
    }

    private void closeQuietly() {
        Socket s = socket;
        socket = null;
        out = null;
        if (s != null) {
            try { s.close(); } catch (IOException ignored) {}
        }
    }

    private void runLoop() {
        int attempt = 0;
        while (started) {
            try {
                connectAndListen();
                attempt = 0;
            } catch (IOException e) {
                if (!started) break;
                attempt++;
                long delay = Math.min(30_000L, 2_000L * (1L << Math.min(attempt - 1, 4)));
                status.accept("§eTwitch: lost connection (" + e.getMessage()
                        + ") - retrying in " + (delay / 1000) + "s");
                try { Thread.sleep(delay); } catch (InterruptedException ie) { break; }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
    }

    private void connectAndListen() throws IOException, InterruptedException {
        joined = false;
        status.accept("§7Twitch: connecting to §f" + channel + "§7...");

        Socket s = SSLSocketFactory.getDefault().createSocket(HOST, PORT);
        s.setSoTimeout(READ_TIMEOUT_MS);
        socket = s;

        BufferedWriter w = new BufferedWriter(
                new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8));
        BufferedReader r = new BufferedReader(
                new InputStreamReader(s.getInputStream(), StandardCharsets.UTF_8));
        out = w;

        String nick = "justinfan" + ThreadLocalRandom.current().nextInt(10_000, 99_999);
        send("CAP REQ :twitch.tv/tags twitch.tv/commands");
        send("NICK " + nick);
        send("JOIN #" + channel);

        try {
            String line;
            while (started && (line = r.readLine()) != null) {
                if (line.isEmpty()) continue;
                try {
                    handleLine(line);
                } catch (RuntimeException e) {
                    ErrorReport.send("E1705", "Twitch Chat Message", e);
                }
            }
        } finally {
            closeQuietly();
        }
        if (started) throw new IOException("stream ended");
    }

    private void send(String line) throws IOException {
        BufferedWriter w = out;
        if (w == null) return;
        synchronized (this) {
            w.write(line);
            w.write("\r\n");
            w.flush();
        }
    }

    private void handleLine(String line) throws IOException {
        if (line.startsWith("PING")) {
            send("PONG :tmi.twitch.tv");
            return;
        }

        Map<String, String> tags = new HashMap<>();
        String rest = line;
        if (rest.startsWith("@")) {
            int sp = rest.indexOf(' ');
            if (sp < 0) return;
            parseTags(rest.substring(1, sp), tags);
            rest = rest.substring(sp + 1);
        }

        String prefix = "";
        if (rest.startsWith(":")) {
            int sp = rest.indexOf(' ');
            if (sp < 0) return;
            prefix = rest.substring(1, sp);
            rest = rest.substring(sp + 1);
        }

        int sp = rest.indexOf(' ');
        String command = sp < 0 ? rest : rest.substring(0, sp);
        String args    = sp < 0 ? ""   : rest.substring(sp + 1);

        switch (command) {
            case "001"  -> status.accept("§7Twitch: logged in, joining §f" + channel + "§7...");
            case "JOIN" -> {
                if (!joined) {
                    joined = true;
                    status.accept("§aTwitch: reading §f#" + channel);
                }
            }
            case "RECONNECT" -> {
                status.accept("§eTwitch: server asked us to reconnect.");
                closeQuietly();
            }
            case "ROOMSTATE" -> {
                String id = tags.get("room-id");
                if (id != null && !id.equals(roomId)) {
                    roomId = id;
                    if (!setsRequested) {
                        setsRequested = true;
                        EmoteStore.loadTwitchSets(channel, roomId, count ->
                                status.accept("§7Twitch: loaded §f" + count + "§7 emotes."));
                    }
                }
            }
            case "PRIVMSG" -> handlePrivmsg(tags, prefix, args);
            default -> { }
        }
    }

    private void handlePrivmsg(Map<String, String> tags, String prefix, String args) {
        int colon = args.indexOf(" :");
        if (colon < 0) return;
        String text = StreamChat.sanitize(args.substring(colon + 2)).stripTrailing();
        if (text.isEmpty()) return;

        String login = prefix.contains("!") ? prefix.substring(0, prefix.indexOf('!')) : prefix;
        String display = StreamChat.sanitize(tags.getOrDefault("display-name", login));
        if (display.isBlank()) display = login;

        StreamChatConfig cfg = StreamChatConfig.get();
        if (cfg.isBlocked(login)) return;
        if (cfg.hideCommands && text.startsWith("!")) return;
        if (ChatFilter.blocks(text) || ChatFilter.blocks(display)) return;
        text = ChatFilter.mask(text);

        int color = parseColor(tags.get("color"), cfg);
        List<StreamMessage.Segment> segments = buildSegments(text, tags.get("emotes"), cfg);

        sink.accept(new StreamMessage(StreamMessage.Platform.TWITCH, display, color, segments));
    }

    private List<StreamMessage.Segment> buildSegments(String text, String emoteTag, StreamChatConfig cfg) {
        List<StreamMessage.Segment> out = new ArrayList<>();
        if (!cfg.showEmotes) {
            out.add(StreamMessage.Segment.text(text));
            return out;
        }

        int[] cps = text.codePoints().toArray();
        String[] twitchAt = new String[cps.length];
        if (cfg.useTwitchEmotes && emoteTag != null && !emoteTag.isEmpty()) {
            for (String part : emoteTag.split("/")) {
                int c = part.indexOf(':');
                if (c < 0) continue;
                String id = part.substring(0, c);
                for (String range : part.substring(c + 1).split(",")) {
                    int dash = range.indexOf('-');
                    if (dash < 0) continue;
                    try {
                        int s = Integer.parseInt(range.substring(0, dash));
                        int e = Integer.parseInt(range.substring(dash + 1));
                        if (s >= 0 && e < cps.length && s <= e) {
                            twitchAt[s] = id;
                            for (int i = s + 1; i <= e; i++) twitchAt[i] = "";
                        }
                    } catch (NumberFormatException ignored) {}
                }
            }
        }

        StringBuilder run = new StringBuilder();
        StringBuilder word = new StringBuilder();

        for (int i = 0; i < cps.length; i++) {
            String tw = twitchAt[i];
            if (tw != null) {
                flushWord(out, run, word, cfg);
                if (!tw.isEmpty()) {
                    StringBuilder name = new StringBuilder();
                    int j = i;
                    do { name.appendCodePoint(cps[j]); j++; }
                    while (j < cps.length && "".equals(twitchAt[j]));
                    flushRun(out, run);
                    String url = "https://static-cdn.jtvnw.net/emoticons/v2/" + tw + "/default/dark/2.0";
                    out.add(StreamMessage.Segment.emote(
                            EmoteStore.adhoc("twitch_" + tw, name.toString(), url)));
                }
                continue;
            }

            int cp = cps[i];
            if (cp == ' ') {
                flushWord(out, run, word, cfg);
                run.append(' ');
            } else {
                word.appendCodePoint(cp);
            }
        }
        flushWord(out, run, word, cfg);
        flushRun(out, run);
        if (out.isEmpty()) out.add(StreamMessage.Segment.text(text));
        return out;
    }

    private static void flushWord(List<StreamMessage.Segment> out, StringBuilder run,
                                  StringBuilder word, StreamChatConfig cfg) {
        if (word.length() == 0) return;
        String w = word.toString();
        word.setLength(0);
        EmoteStore.Emote e = cfg.showEmotes ? EmoteStore.resolve(w) : null;
        if (e != null) {
            flushRun(out, run);
            out.add(StreamMessage.Segment.emote(e));
        } else {
            run.append(w);
        }
    }

    private static void flushRun(List<StreamMessage.Segment> out, StringBuilder run) {
        if (run.length() == 0) return;
        out.add(StreamMessage.Segment.text(run.toString()));
        run.setLength(0);
    }

    private static int parseColor(String hex, StreamChatConfig cfg) {
        if (!cfg.useAuthorColor || hex == null || hex.length() != 7 || hex.charAt(0) != '#') {
            return cfg.defaultNameColor;
        }
        try {
            return 0xFF000000 | Integer.parseInt(hex.substring(1), 16);
        } catch (NumberFormatException e) {
            return cfg.defaultNameColor;
        }
    }

    private static void parseTags(String raw, Map<String, String> out) {
        for (String pair : raw.split(";")) {
            int eq = pair.indexOf('=');
            if (eq < 0) { out.put(pair, ""); continue; }
            out.put(pair.substring(0, eq), unescapeTag(pair.substring(eq + 1)));
        }
    }

    private static String unescapeTag(String s) {
        if (s.indexOf('\\') < 0) return s;
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\' && i + 1 < s.length()) {
                char n = s.charAt(++i);
                switch (n) {
                    case 's'  -> sb.append(' ');
                    case 'n'  -> sb.append('\n');
                    case 'r'  -> sb.append('\r');
                    case ':'  -> sb.append(';');
                    case '\\' -> sb.append('\\');
                    default   -> sb.append(n);
                }
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }
}
