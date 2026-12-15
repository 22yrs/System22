package com.system22.feature.misc;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.feature.general.ChatTabs;
import com.system22.feature.misc.partycommands.IrcCommands;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.PacketClock;
import com.system22.util.SoundUtil;
import com.system22.util.TimeParseUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

public final class IrcChat {

    public static final String LINE_PREFIX = "IRC » ";
    public static final String BRIDGE_PREFIX = "Bridge » ";

    private static final int MAX_TEXT = 256;
    private static final int MAX_SEEN = 2000;
    private static final int PREFIX_COLOR = 0x8BE9FD;
    private static final int SYS_COLOR = 0xFFB86C;
    private static final int NAME_COLOR = 0xFFFFFF;
    private static final int SEP_COLOR = 0x8C8C92;
    private static final int TEXT_COLOR = 0xD4D4DA;
    private static final int DISCORD_COLOR = 0x8EA1F7;
    private static final int JOIN_COLOR = 0xFFFF55;
    private static final int[] PALETTE = {0x4AF068, 0x8BE9FD, 0xBD93F9, 0xFFB86C, 0xFF79C6, 0xF1FA8C, 0x8C9CFF, 0x50FA7B, 0xFF6E6E, 0x6EE7D2};
    private static final double MIN_LUMINANCE = 0.25;
    private static final long COLOR_SETTLE_MS = 1_500L;
    private static final String OFFLINE = "§cIRC offline §7| §cNot sent";
    private static final String OFF = "§fIRC is off §7| §fTurn it on in /22 > Chat";
    private static final int NOT_CHAT = 0;
    private static final int CHAT_OTHER = 1;
    private static final int CHAT_IRC = 2;

    private static boolean channel;
    private static ScheduledFuture<?> colorTask;
    private static volatile String sentColor;
    private static final long PING_COOLDOWN_MS = 2_000L;
    private static long lastPing;
    public static final String REPLY_CLICK = "/irc reply:";
    private static String replyId;
    private static String replyName;

    private static final Set<String> SEEN = Collections.newSetFromMap(new LinkedHashMap<>() {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Boolean> e) {
            return size() > MAX_SEEN;
        }
    });

    private record Msg(String id, String ign, String text, boolean sys, boolean cmd, boolean discord, boolean join, boolean leave, String color, String to, String toColor, List<IrcMedia.Media> media, List<List<String>> card) {}

    private IrcChat() {}

    public static boolean channelOn() {
        if (channel && !DataStore.settings.ircChat) channel = false;
        return channel;
    }

    static void settingChanged() {
        if (!DataStore.settings.ircChat) channel = false;
    }

    public static boolean allowCommand(String command) {
        int kind = NOT_CHAT;
        try {
            kind = chatCommand(command);
            if (kind == CHAT_IRC) joinChannel();
            else if (kind == CHAT_OTHER && channel) {
                channel = false;
                ChatUtil.msg("§fIRC off");
            }
        } catch (Throwable t) {
            ErrorReport.send("E1922", "IRC Channel Command", t);
        }
        return kind != CHAT_IRC;
    }

    private static int chatCommand(String command) {
        if (command == null) return NOT_CHAT;
        String c = command.trim();
        if (c.length() < 4 || !c.regionMatches(true, 0, "chat", 0, 4)) return NOT_CHAT;
        if (c.length() > 4 && !Character.isWhitespace(c.charAt(4))) return NOT_CHAT;
        return c.substring(4).trim().equals("22") ? CHAT_IRC : CHAT_OTHER;
    }

    private static void joinChannel() {
        if (!DataStore.settings.ircChat) {
            channel = false;
            ChatUtil.msg(OFF);
        } else if (channel) {
            ChatUtil.msg("§fAlready in IRC");
        } else {
            channel = true;
            ChatUtil.send(Component.literal(ChatUtil.prefix()).append(Component.literal("IRC on").withColor(PREFIX_COLOR)));
        }
    }

    public static void registerCommand(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        ErrorReport.command("E1919", "IRC Command", dispatcher.register(
            ClientCommands.literal("irc")
                .executes(ctx -> { status(); return 1; })
                .then(ClientCommands.argument("message", StringArgumentType.greedyString())
                    .executes(ctx -> {
                        send(StringArgumentType.getString(ctx, "message"));
                        return 1;
                    }))
        ));
    }

    static String hello(boolean on) {
        JsonObject o = new JsonObject();
        o.addProperty("t", "hello");
        o.addProperty("irc", on);
        o.addProperty("cmds", true);
        if (on) {
            if (DataStore.settings.ircVoice) o.addProperty("vc", true);
            sentColor = ownColor();
            o.addProperty("color", sentColor);
        }
        return o.toString();
    }

    public static synchronized void colorChanged() {
        if (colorTask != null) colorTask.cancel(false);
        colorTask = Background.SCHEDULER.schedule(
            () -> ErrorReport.run("E1925", "IRC Name Color", IrcChat::sendColor), COLOR_SETTLE_MS, TimeUnit.MILLISECONDS);
    }

    private static void sendColor() {
        String c = ownColor();
        if (!DataStore.settings.ircChat || Objects.equals(c, sentColor)) return;
        JsonObject o = new JsonObject();
        o.addProperty("t", "color");
        o.addProperty("color", c);
        if (LiveSocket.send(o.toString(), null)) sentColor = c;
    }

    private static String ownColor() {
        Settings s = DataStore.settings;
        return s.ircNameColorCustom ? String.format(Locale.ROOT, "#%06x", s.ircNameColor & 0xFFFFFF) : null;
    }

    static int nameColor(String name, String custom) {
        if (custom != null && custom.length() == 7 && custom.charAt(0) == '#') {
            try {
                return readable(Integer.parseInt(custom.substring(1), 16));
            } catch (NumberFormatException ignored) {
            }
        }
        String key = name == null ? "" : name.toLowerCase(Locale.ROOT);
        return PALETTE[Math.floorMod(key.hashCode(), PALETTE.length)];
    }

    static int readable(int rgb) {
        rgb &= 0xFFFFFF;
        if (luminance(rgb) >= MIN_LUMINANCE) return rgb;
        double lo = 0, hi = 1;
        for (int i = 0; i < 16; i++) {
            double t = (lo + hi) / 2;
            if (luminance(mix(rgb, t)) >= MIN_LUMINANCE) hi = t;
            else lo = t;
        }
        return mix(rgb, hi);
    }

    private static int mix(int rgb, double t) {
        int r = (rgb >> 16) & 0xFF, g = (rgb >> 8) & 0xFF, b = rgb & 0xFF;
        r = (int) Math.round(r + (255 - r) * t);
        g = (int) Math.round(g + (255 - g) * t);
        b = (int) Math.round(b + (255 - b) * t);
        return (r << 16) | (g << 8) | b;
    }

    private static double luminance(int rgb) {
        return 0.2126 * linear((rgb >> 16) & 0xFF) + 0.7152 * linear((rgb >> 8) & 0xFF) + 0.0722 * linear(rgb & 0xFF);
    }

    private static double linear(int c) {
        double v = c / 255.0;
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    public static void send(String text) {
        if (!DataStore.settings.ircChat) {
            ChatUtil.msg(OFF);
            return;
        }
        String t = text == null ? "" : text.trim();
        String re = null;
        if (replyId != null) {
            String at = "@" + replyName;
            if (t.regionMatches(true, 0, at, 0, at.length()) && (t.length() == at.length() || t.charAt(at.length()) == ' ')) {
                re = replyId;
                t = t.substring(at.length()).trim();
            }
            replyId = null;
            replyName = null;
        }
        if (t.isEmpty()) {
            ChatUtil.msg("§cIRC message is empty");
            return;
        }
        if (t.length() > MAX_TEXT) t = t.substring(0, Character.isHighSurrogate(t.charAt(MAX_TEXT - 1)) ? MAX_TEXT - 1 : MAX_TEXT);
        JsonObject o = new JsonObject();
        o.addProperty("t", "irc");
        o.addProperty("text", t);
        if (re != null) o.addProperty("re", re);
        if (!LiveSocket.send(o.toString(), IrcChat::sendFailed)) ChatUtil.msg(OFFLINE);
    }

    public static String reply(String click) {
        if (!DataStore.settings.ircChat || !click.startsWith(REPLY_CLICK)) return null;
        String rest = click.substring(REPLY_CLICK.length());
        int cut = rest.indexOf(':');
        if (cut <= 0 || cut == rest.length() - 1) return null;
        replyId = rest.substring(0, cut);
        replyName = rest.substring(cut + 1);
        String at = "@" + replyName + " ";
        return channelOn() || ChatTabs.ircTyping() ? at : "/irc " + at;
    }

    private static void sendFailed() {
        Minecraft.getInstance().execute(() -> ErrorReport.run("E1921", "IRC Chat Line", () -> ChatUtil.msg(OFFLINE)));
    }

    private static void status() {
        if (!DataStore.settings.ircChat) ChatUtil.msg(OFF);
        else if (LiveSocket.isOpen()) ChatUtil.msg("§fIRC online");
        else ChatUtil.msg("§fIRC offline §7| §fReconnecting");
    }

    static void pushed(String frame) {
        if (!frame.contains("\"irc\"")) return;
        JsonObject root = JsonParser.parseString(frame).getAsJsonObject();
        JsonElement el = root.get("irc");
        if (el == null || !el.isJsonObject() || !DataStore.settings.ircChat) return;
        JsonObject irc = el.getAsJsonObject();
        JsonElement ask = irc.get("ask");
        if (ask != null && ask.isJsonObject()) {
            IrcCommands.ask(ask.getAsJsonObject());
            return;
        }
        ErrorReport.run("E1935", "IRC Voice Message", () -> voice(irc.get("vc")));
        List<Msg> live = msgs(irc.get("msgs"));
        String error = string(irc.get("error"));
        JsonElement u = irc.get("until");
        long until = u != null && u.isJsonPrimitive() && u.getAsJsonPrimitive().isNumber() ? u.getAsLong() : 0L;
        if (live == null && error == null) return;
        Minecraft.getInstance().execute(() -> ErrorReport.run("E1921", "IRC Chat Line", () -> {
            if (!DataStore.settings.ircChat) return;
            if (live != null) for (Msg m : live) if (m.id == null || SEEN.add(m.id)) {
                show(m);
                ErrorReport.run("E1933", "IRC Ping", () -> ping(m));
            }
            if (error != null) ChatUtil.msg("§c" + errorText(error, until));
        }));
    }

    private static void voice(JsonElement el) {
        if (el == null || !el.isJsonObject() || !DataStore.settings.ircVoice) return;
        String name = string(el.getAsJsonObject().get("name"));
        JsonElement join = el.getAsJsonObject().get("join");
        if (name == null || clean(name).isBlank() || join == null || !join.isJsonPrimitive() || !join.getAsJsonPrimitive().isBoolean()) return;
        String what = join.getAsBoolean() ? " joined marxist vc" : " left marxist vc";
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> ErrorReport.run("E1935", "IRC Voice Message", () -> {
            if (mc.gui != null && DataStore.settings.ircChat && DataStore.settings.ircVoice) joinLeave(name, nameColor(name, null), what);
        }));
    }

    private static void joinLeave(String name, int color, String what) {
        Minecraft.getInstance().gui.hud.getChat().addClientSystemMessage(Component.literal(LINE_PREFIX).withColor(PREFIX_COLOR)
            .append(Component.literal(clean(name)).withColor(color))
            .append(Component.literal(what).withColor(JOIN_COLOR)));
    }

    private static List<Msg> msgs(JsonElement el) {
        if (el == null || !el.isJsonArray()) return null;
        List<Msg> out = new ArrayList<>();
        for (JsonElement e : el.getAsJsonArray()) {
            if (!e.isJsonObject()) continue;
            JsonObject o = e.getAsJsonObject();
            String text = string(o.get("text"));
            if (text == null) continue;
            JsonElement sys = o.get("sys");
            boolean isSys = sys != null && sys.isJsonPrimitive() && sys.getAsJsonPrimitive().isBoolean() && sys.getAsBoolean();
            String ign = string(o.get("ign"));
            if (ign == null || ign.isEmpty()) ign = isSys ? "System22" : "?";
            out.add(new Msg(string(o.get("id")), ign, text, isSys, flag(o.get("cmd")), "discord".equals(string(o.get("src"))), flag(o.get("join")), flag(o.get("leave")), string(o.get("color")), string(o.get("to")), string(o.get("toColor")), IrcMedia.parse(o.get("media")), card(o.get("card"))));
        }
        return out;
    }

    private static List<List<String>> card(JsonElement el) {
        if (el == null || !el.isJsonArray()) return List.of();
        List<List<String>> out = new ArrayList<>();
        for (JsonElement e : el.getAsJsonArray()) {
            if (!e.isJsonArray()) return List.of();
            List<String> line = new ArrayList<>();
            for (JsonElement p : e.getAsJsonArray()) {
                String s = string(p);
                if (s == null) return List.of();
                line.add(s);
            }
            if (line.size() != 1 && line.size() % 2 != 0) return List.of();
            out.add(line);
        }
        return out;
    }

    private static boolean flag(JsonElement e) {
        return e != null && e.isJsonPrimitive() && e.getAsJsonPrimitive().isBoolean() && e.getAsBoolean();
    }

    private static String string(JsonElement e) {
        return e != null && e.isJsonPrimitive() ? e.getAsString() : null;
    }

    private static void show(Msg m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui == null) return;
        int name = m.sys ? SYS_COLOR : nameColor(m.ign, m.discord ? null : m.color);
        if (m.cmd) {
            MutableComponent out = Component.literal(LINE_PREFIX).withColor(SYS_COLOR);
            if (m.card.isEmpty()) out.append(part(m.text, NAME_COLOR));
            else addCard(out, m.card);
            mc.gui.hud.getChat().addClientSystemMessage(out);
            return;
        }
        if (m.join || m.leave) {
            if (DataStore.settings.ircJoinLeave) joinLeave(m.ign, name, m.join ? " joined" : " left");
            return;
        }
        MutableComponent line = m.discord
            ? Component.literal(BRIDGE_PREFIX).withColor(DISCORD_COLOR)
            : Component.literal(LINE_PREFIX).withColor(m.sys ? SYS_COLOR : PREFIX_COLOR);
        boolean replyable = !m.sys && m.id != null && !m.id.isBlank() && m.id.indexOf(':') < 0;
        MutableComponent who = Component.literal(clean(m.ign)).withColor(name);
        if (replyable) {
            who.withStyle(s -> s.withHoverEvent(new HoverEvent.ShowText(Component.literal("Click to reply").withColor(SEP_COLOR))));
            line.withStyle(s -> s.withClickEvent(new ClickEvent.SuggestCommand(REPLY_CLICK + m.id + ":" + clean(m.ign))));
        }
        line.append(who);
        if (m.to != null && !m.to.isBlank()) {
            line.append(Component.literal(" → ").withColor(SEP_COLOR));
            line.append(Component.literal(clean(m.to)).withColor(nameColor(m.to, m.toColor)));
        }
        line.append(Component.literal(": ").withColor(SEP_COLOR));
        if (m.sys || m.media.isEmpty()) line.append(Component.literal(m.sys ? clean(m.text) : filtered(clean(m.text))).withColor(m.sys ? NAME_COLOR : TEXT_COLOR));
        else line.append(withMedia(m.text, m.media));
        mc.gui.hud.getChat().addClientSystemMessage(line);
    }

    private static void addCard(MutableComponent out, List<List<String>> card) {
        for (int i = 0; i < card.size(); i++) {
            List<String> line = card.get(i);
            if (i > 0) out.append(Component.literal("\n  ").withColor(SEP_COLOR));
            if (line.size() == 1) out.append(part(line.get(0), i == 0 ? NAME_COLOR : TEXT_COLOR));
            else for (int j = 0; j < line.size(); j += 2) {
                if (j > 0) out.append(Component.literal(" | ").withColor(SEP_COLOR));
                out.append(part(line.get(j) + " ", TEXT_COLOR)).append(part(line.get(j + 1), PREFIX_COLOR));
            }
        }
    }

    private static MutableComponent part(String s, int color) {
        return Component.literal(filtered(clean(s))).withColor(color);
    }

    private static void ping(Msg m) {
        if (!DataStore.settings.ircPingSound || m.sys || m.cmd || m.join || m.leave) return;
        String me = Minecraft.getInstance().getUser().getName();
        if (!m.discord && me.equalsIgnoreCase(m.ign)) return;
        boolean mention = me.equalsIgnoreCase(m.to)
            || Pattern.compile("(?<![A-Za-z0-9_])" + Pattern.quote(me) + "(?![A-Za-z0-9_])", Pattern.CASE_INSENSITIVE).matcher(m.text).find();
        if (!mention) return;
        long now = PacketClock.nowMs();
        if (now - lastPing < PING_COOLDOWN_MS) return;
        lastPing = now;
        playPingSound();
    }

    public static void playPingSound() {
        SoundUtil.play(DataStore.settings.ircPingSoundId, DataStore.settings.ircPingVolume,
                DataStore.settings.ircPingPitch, SoundEvents.NOTE_BLOCK_PLING.value());
    }

    private static MutableComponent withMedia(String text, List<IrcMedia.Media> media) {
        MutableComponent out = Component.empty();
        int at = 0;
        for (IrcMedia.Media x : media) {
            int i = text.indexOf(x.tag(), at);
            if (i < 0) continue;
            if (i > at) out.append(Component.literal(filtered(clean(text.substring(at, i)))).withColor(TEXT_COLOR));
            out.append(IrcMedia.tag(x, filtered(clean(x.tag()))));
            at = i + x.tag().length();
        }
        if (at < text.length()) out.append(Component.literal(filtered(clean(text.substring(at)))).withColor(TEXT_COLOR));
        return out;
    }

    private static String filtered(String text) {
        if (!DataStore.settings.ircSwearFilter) return text;
        try {
            return SwearFilter.mask(text);
        } catch (Throwable t) {
            ErrorReport.send("E1926", "IRC Swear Filter", t);
            return text.replaceAll("\\S", "*");
        }
    }

    private static String clean(String s) {
        return s.indexOf('§') < 0 ? s : s.replace("§", "");
    }

    private static String errorText(String error, long until) {
        long left = until - System.currentTimeMillis();
        return switch (error) {
            case "muted" -> until > 0 && left > 0 ? "Muted §7| §c" + TimeParseUtil.formatShort(left) : "Muted";
            case "rate" -> until > 0 && left > 0
                ? "Slow down §7| §c" + TimeParseUtil.formatShort(Math.max(1000L, left + 999L))
                : "Slow down";
            case "filtered" -> "Blocked word";
            case "empty" -> "IRC message is empty";
            case "noname" -> "Try again in a minute";
            default -> "Not sent";
        };
    }
}
