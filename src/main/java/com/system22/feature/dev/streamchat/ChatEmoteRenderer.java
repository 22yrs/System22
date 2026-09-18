package com.system22.feature.dev.streamchat;

import com.system22.util.DevMode;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public final class ChatEmoteRenderer {

    private ChatEmoteRenderer() {}

    private record Gap(EmoteStore.Emote emote, int x, int width) {}

    private static final List<Gap> NONE = List.of();

    private static final Map<FormattedCharSequence, List<Gap>> CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());

    public static void draw(GuiGraphicsExtractor graphics, Font font,
                            int textTop, float opacity, FormattedCharSequence message) {
        if (!StreamChat.hasEmotes() || !DevMode.isActive()) return;
        StreamChatConfig cfg = StreamChatConfig.get();
        if (!cfg.showEmotes) return;

        List<Gap> gaps = collect(font, message);
        if (gaps.isEmpty()) return;

        int alpha = Math.round(opacity * 255);
        if (alpha <= 4) return;
        if (alpha > 255) alpha = 255;

        int height = StreamChat.emoteHeight(cfg);
        int tint   = ARGB.color(alpha, 0xFFFFFF);
        int y = textTop + (8 - height) / 2;

        for (Gap gap : gaps) {
            EmoteStore.Emote emote = gap.emote();
            Identifier frame = EmoteStore.frameFor(emote);
            if (frame == null) {
                if (EmoteStore.isFailed(emote)) {
                    drawFallbackName(graphics, font, cfg, gap, textTop, alpha);
                }
                continue;
            }
            int w = EmoteStore.widthAt(emote, height);
            if (w <= 0) w = height;
            int x = gap.x() + Math.max(0, (gap.width() - w) / 2);
            graphics.blit(RenderPipelines.GUI_TEXTURED, frame, x, y, 0f, 0f, w, height, w, height, tint);
        }
    }

    private static void drawFallbackName(GuiGraphicsExtractor graphics, Font font,
                                         StreamChatConfig cfg, Gap gap, int textTop, int alpha) {
        String name = gap.emote().name();
        if (name == null || name.isEmpty()) return;

        int textWidth = font.width(name);
        if (textWidth <= 0) return;
        float squash = textWidth > gap.width() ? gap.width() / (float) textWidth : 1f;
        int color = ARGB.color(alpha, cfg.messageColor & 0xFFFFFF);

        var pose = graphics.pose();
        pose.pushMatrix();
        pose.translate(gap.x(), (float) textTop);
        pose.scale(squash, 1f);
        graphics.text(font, name, 0, 0, color, false);
        pose.popMatrix();
    }

    private static List<Gap> collect(Font font, FormattedCharSequence message) {
        List<Gap> cached = CACHE.get(message);
        if (cached != null) return cached;

        Walker walker = new Walker(font);
        message.accept(walker);
        walker.close();

        List<Gap> result = walker.out == null ? NONE : List.copyOf(walker.out);
        CACHE.put(message, result);
        return result;
    }

    private static final class Walker implements FormattedCharSink {
        private final Font font;
        private List<Gap> out;
        private float x = 0;

        private String openToken;
        private float  openStart;

        Walker(Font font) {
            this.font = font;
        }

        @Override
        public boolean accept(int index, Style style, int codePoint) {
            String insertion = style.getInsertion();
            String token = (insertion != null && insertion.startsWith(StreamChat.TOKEN_PREFIX))
                    ? insertion : null;

            if (token == null ? openToken != null : !token.equals(openToken)) {
                close();
                if (token != null) {
                    openToken = token;
                    openStart = x;
                }
            }

            x += advance(codePoint, style);
            return true;
        }

        void close() {
            if (openToken == null) return;
            EmoteStore.Emote e = StreamChat.emoteForToken(openToken);
            if (e != null) {
                if (out == null) out = new ArrayList<>(2);
                out.add(new Gap(e, Math.round(openStart), Math.round(x - openStart)));
            }
            openToken = null;
        }

        private final char[] one = new char[1];

        private float advance(int codePoint, Style style) {
            float w;
            if (Character.isSupplementaryCodePoint(codePoint)) {
                w = font.width(new String(Character.toChars(codePoint)));
            } else {
                one[0] = (char) codePoint;
                w = font.width(new String(one));
            }
            if (style.isBold()) w += 1;
            return w;
        }
    }
}
