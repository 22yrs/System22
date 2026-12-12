package com.system22.feature.dev.streamchat;

import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.DevMode;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicLong;

public final class StreamChat {

    private StreamChat() {}

    public static final String TOKEN_PREFIX = "s22e:";

    private static final int TOKEN_CAP = 4096;

    private static final int EMOTE_PADDING = 2;

    private static final EmoteStore.Emote TWITCH_LOGO =
            EmoteStore.adhoc("logo_twitch", "[T]", "/assets/system22/textures/streamchat/twitch.png");
    private static final EmoteStore.Emote YOUTUBE_LOGO =
            EmoteStore.adhoc("logo_youtube", "[YT]", "/assets/system22/textures/streamchat/youtube.png");

    private static final Map<String, EmoteStore.Emote> TOKENS =
            Collections.synchronizedMap(new LinkedHashMap<>(256, 0.75f, false) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<String, EmoteStore.Emote> eldest) {
                    return size() > TOKEN_CAP;
                }
            });

    private static final ConcurrentLinkedQueue<Component> QUEUE = new ConcurrentLinkedQueue<>();

    private static TwitchChatClient  twitch;
    private static YouTubeChatClient youtube;

    private static final AtomicLong tokenCounter = new AtomicLong();
    private static long windowStart  = 0;
    private static int  windowCount  = 0;
    private static int  dropped      = 0;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E704", "Stream Chat", client -> drain()));
    }

    public static boolean isRunning() {
        return (twitch != null && twitch.isRunning()) || (youtube != null && youtube.isRunning());
    }

    public static boolean twitchRunning()  { return twitch  != null && twitch.isRunning(); }
    public static boolean youtubeRunning() { return youtube != null && youtube.isRunning(); }

    public static void start() {
        if (!DevMode.isActive()) {
            ChatUtil.msg("§cStream chat is a dev feature");
            return;
        }
        StreamChatConfig cfg = StreamChatConfig.get();
        stop(true);

        boolean any = false;
        if (cfg.twitchEnabled && !cfg.twitchChannel.isBlank()) {
            twitch = new TwitchChatClient(cfg.twitchChannel, StreamChat::onMessage, StreamChat::onStatus);
            twitch.start();
            any = true;
        }
        if (cfg.youtubeEnabled && !cfg.youtubeVideo.isBlank()) {
            youtube = new YouTubeChatClient(cfg.youtubeVideo, StreamChat::onMessage, StreamChat::onStatus);
            youtube.start();
            any = true;
        }
        if (!any) ChatUtil.msg("§cNothing to connect to | Set a Twitch channel or YouTube video first");
    }

    public static void stop() { stop(false); }

    private static void stop(boolean quiet) {
        if (twitch != null)  { twitch.stop();  twitch = null;  }
        if (youtube != null) { youtube.stop(); youtube = null; }
        QUEUE.clear();
        EmoteStore.clearSets();
        if (!quiet) ChatUtil.msg("§7Stream chat disconnected");
    }

    public static void reload() {
        StreamChatConfig.save();
        if (StreamChatConfig.get().enabled && DevMode.isActive()) start();
        else stop(true);
    }

    private static void onStatus(String message) {
        QUEUE.add(Component.literal(ChatUtil.prefix() + message));
    }

    private static void onMessage(StreamMessage msg) {
        StreamChatConfig cfg = StreamChatConfig.get();
        if (!rateLimitOk(cfg)) return;
        QUEUE.add(build(msg, cfg));
    }

    private static synchronized boolean rateLimitOk(StreamChatConfig cfg) {
        long now = System.currentTimeMillis();
        if (now - windowStart >= 1000) {
            if (dropped > 0) {
                QUEUE.add(Component.literal(ChatUtil.prefix() + "§8" + dropped + (dropped == 1 ? " chat line skipped" : " chat lines skipped")));
                dropped = 0;
            }
            windowStart = now;
            windowCount = 0;
        }
        if (windowCount >= Math.max(1, cfg.rateLimitPerSecond)) {
            dropped++;
            return false;
        }
        windowCount++;
        return true;
    }

    private static Component build(StreamMessage msg, StreamChatConfig cfg) {
        MutableComponent line = Component.empty();

        Style body = Style.EMPTY.withColor(TextColor.fromRgb(cfg.messageColor & 0xFFFFFF));
        int emoteHeight = emoteHeight(cfg);

        if (cfg.showPrefix) {
            boolean tw = msg.platform() == StreamMessage.Platform.TWITCH;
            String prefix = tw ? cfg.twitchPrefix : cfg.youtubePrefix;
            if (cfg.showEmotes) {
                line.append(emoteGap(tw ? TWITCH_LOGO : YOUTUBE_LOGO, emoteHeight, body));
                line.append(Component.literal(" "));
            } else {
                line.append(Component.literal(prefix + " "));
            }
        }

        line.append(Component.literal(msg.author())
                .withStyle(s -> s.withColor(TextColor.fromRgb(msg.nameColor() & 0xFFFFFF))));
        line.append(Component.literal("§7: "));

        for (StreamMessage.Segment seg : msg.segments()) {
            if (seg.isEmote()) {
                line.append(emoteGap(seg.emote(), emoteHeight, body));
            } else {
                line.append(Component.literal(seg.text()).withStyle(body));
            }
        }
        return line;
    }

    public static String sanitize(String s) {
        if (s == null || s.isEmpty()) return "";
        StringBuilder sb = new StringBuilder(s.length());
        s.codePoints().forEach(cp -> {
            if (cp == 0x034F) return;
            if (cp == 0xFEFF || cp == 0x2060) return;
            if (cp >= 0x200B && cp <= 0x200F) return;
            if (cp >= 0xFE00 && cp <= 0xFE0F) return;
            if (cp >= 0xE0000 && cp <= 0xE007F) return;
            if (cp == 0xA7) return;
            sb.appendCodePoint(cp);
        });
        return sb.toString();
    }

    public static int emoteHeight(StreamChatConfig cfg) {
        return Math.max(6, Math.min(24, Math.round(9 * cfg.emoteScale)));
    }

    private static Component emoteGap(EmoteStore.Emote emote, int height, Style body) {
        EmoteStore.request(emote);
        if (EmoteStore.isFailed(emote)) {
            String name = emote.name();
            return Component.literal(name.isEmpty() ? "?" : name).withStyle(body);
        }
        int w = EmoteStore.widthAt(emote, height);
        if (w <= 0) w = height;
        int spaces = Math.max(2, Math.round((w + EMOTE_PADDING * 2) / 4.0f));

        String token = TOKEN_PREFIX + Long.toString(tokenCounter.getAndIncrement(), 36);
        EmoteStore.Emote prev = TOKENS.put(token, emote);
        if (prev != null && prev != emote) {
            ErrorReport.alert("E1730", "Stream Chat Emote Token", "token=" + token + " old=" + prev.key() + " new=" + emote.key());
        }

        return Component.literal(" ".repeat(spaces))
                .withStyle(body.withInsertion(token));
    }

    public static EmoteStore.Emote emoteForToken(String token) {
        return TOKENS.get(token);
    }

    public static boolean hasEmotes() {
        return !TOKENS.isEmpty();
    }

    private static void drain() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.gui == null) return;
        Component c;
        int budget = 16;
        while (budget-- > 0 && (c = QUEUE.poll()) != null) {
            mc.gui.hud.getChat().addClientSystemMessage(c);
        }
    }

    public static String statusLine() {
        StreamChatConfig cfg = StreamChatConfig.get();
        StringBuilder sb = new StringBuilder();
        sb.append(twitchRunning() ? "§aTwitch §f" + twitch.channel() : "§8Twitch off");
        sb.append(" §7| ");
        sb.append(youtubeRunning() ? "§aYouTube §f" + youtube.videoId() : "§8YouTube off");
        int emotes = EmoteStore.indexedCount(), sets = EmoteStore.setCount();
        sb.append(" §7| §f").append(emotes).append(emotes == 1 ? "§7 emote in " : "§7 emotes in ")
          .append(sets).append(sets == 1 ? " set" : " sets");
        if (!cfg.showEmotes) sb.append(" §8(emotes off)");
        return sb.toString();
    }
}
