package com.system22.feature.general.tablist;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class TabText {

    private TabText() {}

    public static List<Component> splitLines(Component src) {
        List<Component> out = new ArrayList<>();
        MutableComponent[] current = { Component.empty() };

        FormattedText.StyledContentConsumer<Object> consumer = (style, text) -> {
            int start = 0;
            int nl;
            while ((nl = text.indexOf('\n', start)) >= 0) {
                if (nl > start) current[0].append(Component.literal(text.substring(start, nl)).setStyle(style));
                out.add(current[0]);
                current[0] = Component.empty();
                start = nl + 1;
            }
            if (start < text.length()) {
                current[0].append(Component.literal(text.substring(start)).setStyle(style));
            }
            return Optional.empty();
        };

        src.visit(consumer, Style.EMPTY);
        out.add(current[0]);
        return out;
    }

    public static String trimmed(Component c) {
        return c.getString().trim();
    }

    public static boolean isBlank(Component c) {
        return trimmed(c).isEmpty();
    }

    public static boolean isBold(Component c) {
        FormattedText.StyledContentConsumer<Boolean> consumer =
                (style, text) -> style.isBold() && !text.isBlank() ? Optional.of(Boolean.TRUE) : Optional.empty();
        return c.visit(consumer, Style.EMPTY).isPresent();
    }

    public static Component slice(Component src, int begin, int end) {
        MutableComponent out = Component.empty();
        int[] cursor = { 0 };

        FormattedText.StyledContentConsumer<Object> consumer = (style, text) -> {
            int runStart = cursor[0];
            int runEnd = runStart + text.length();
            cursor[0] = runEnd;
            int from = Math.max(begin, runStart);
            int to = Math.min(end, runEnd);
            if (from < to) {
                out.append(Component.literal(text.substring(from - runStart, to - runStart)).setStyle(style));
            }
            return Optional.empty();
        };

        src.visit(consumer, Style.EMPTY);
        return out;
    }

    public static Component indent(Component c) {
        return Component.literal(" ").append(c);
    }
}
