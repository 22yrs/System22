package com.system22.util;

import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

import java.util.ArrayList;
import java.util.List;

/**
 * Replaces the player's IGN with a styled cosmetic name (per-char hex gradients + format codes)
 * everywhere the font renderer draws text — nametags, chat, scoreboard, item lore, GUIs.
 * Hooked from {@link com.system22.mixin.FontMixin}.
 *
 * Syntax accepted by {@link #buildComponent(String)}:
 *   &#RRGGBB                    → solid color
 *   &#RRGGBB,&#RRGGBB,...text   → gradient across the text up to the next & code or end of string
 *   &l &o &n &m &k &r and &0–&f → vanilla format/color codes
 */
public class CosmeticTextReplacer {

    /** Set to true while the cosmetic name editor screen is rendering, so the FontMixin
     *  doesn't recursively replace the already-styled preview/legend text with itself. */
    private static final ThreadLocal<Boolean> SUPPRESS = ThreadLocal.withInitial(() -> false);
    public static void setSuppressed(boolean v) { SUPPRESS.set(v); }

    /** Returns the IGN to look for, or null when the feature isn't live. */
    private static String activeIgn() {
        if (SUPPRESS.get()) return null;
        if (!CosmeticName.isActive()) return null;
        var p = Minecraft.getInstance().player;
        if (p == null) return null;
        return p.getGameProfile().name();
    }

    /** Build a Component with per-char TextColor — used when §x legacy hex isn't reliably parsed. */
    public static Component buildComponent(String src) {
        MutableComponent root = Component.empty();
        if (src == null || src.isEmpty()) return root;
        Style baseStyle = Style.EMPTY;
        int i = 0;
        while (i < src.length()) {
            // Collect a chain of &#RRGGBB tokens
            int probe = i;
            java.util.List<Integer> stops = new java.util.ArrayList<>();
            while (probe + 8 <= src.length() && src.charAt(probe) == '&' && src.charAt(probe + 1) == '#'
                   && isHex6(src, probe + 2)) {
                stops.add(Integer.parseInt(src.substring(probe + 2, probe + 8), 16));
                probe += 8;
                if (probe < src.length() && src.charAt(probe) == ',') probe++;
                else break;
            }

            if (stops.size() >= 2) {
                int textStart = probe;
                int textEnd = textStart;
                while (textEnd < src.length() && src.charAt(textEnd) != '&') textEnd++;
                String text = src.substring(textStart, textEnd);
                appendGradient(root, text, stops.stream().mapToInt(Integer::intValue).toArray(), baseStyle);
                i = textEnd;
                continue;
            }
            if (stops.size() == 1) {
                int textStart = probe;
                int textEnd = textStart;
                while (textEnd < src.length() && src.charAt(textEnd) != '&') textEnd++;
                Style s = baseStyle.withColor(TextColor.fromRgb(stops.get(0)));
                root.append(Component.literal(src.substring(textStart, textEnd)).withStyle(s));
                i = textEnd;
                continue;
            }

            char c = src.charAt(i);
            if (c == '&' && i + 1 < src.length()) {
                char code = src.charAt(i + 1);
                ChatFormatting f = ChatFormatting.getByCode(code);
                if (f != null) {
                    if (f == ChatFormatting.RESET) baseStyle = Style.EMPTY;
                    else if (f.isColor()) baseStyle = baseStyle.withColor(TextColor.fromLegacyFormat(f));
                    else baseStyle = baseStyle.applyFormat(f);
                    i += 2;
                    continue;
                }
            }
            // Plain text run up to next '&'. If we're sitting on a literal '&' that didn't match
            // anything above (e.g. incomplete hex like "&#ff33"), consume it as a literal first
            // so we always advance and never spin.
            int textEnd = i;
            if (src.charAt(textEnd) == '&') textEnd++;
            while (textEnd < src.length() && src.charAt(textEnd) != '&') textEnd++;
            root.append(Component.literal(src.substring(i, textEnd)).withStyle(baseStyle));
            i = textEnd;
        }
        return root;
    }

    private static void appendGradient(MutableComponent root, String text, int[] stops, Style baseStyle) {
        if (text.isEmpty()) return;
        int start = 0, end = text.length();
        while (start < end && Character.isWhitespace(text.charAt(start))) start++;
        while (end > start && Character.isWhitespace(text.charAt(end - 1))) end--;
        if (start > 0) root.append(Component.literal(text.substring(0, start)).withStyle(baseStyle));
        String visible = text.substring(start, end);
        int n = visible.codePointCount(0, visible.length());
        int idx = 0;
        for (int ci = 0; ci < visible.length(); ) {
            int cp = visible.codePointAt(ci);
            float t = n <= 1 ? 0f : (float) idx / (n - 1);
            int rgb = lerpStops(stops, t);
            Style s = baseStyle.withColor(TextColor.fromRgb(rgb));
            root.append(Component.literal(new String(Character.toChars(cp))).withStyle(s));
            ci += Character.charCount(cp);
            idx++;
        }
        if (end < text.length()) root.append(Component.literal(text.substring(end)).withStyle(baseStyle));
    }

    private static boolean isHex6(String s, int start) {
        if (start + 6 > s.length()) return false;
        for (int k = 0; k < 6; k++) {
            char ch = s.charAt(start + k);
            boolean ok = (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F');
            if (!ok) return false;
        }
        return true;
    }

    /** Linear interpolation across an arbitrary number of stops, t in [0, 1]. */
    private static int lerpStops(int[] stops, float t) {
        if (stops.length == 1) return stops[0];
        float scaled = t * (stops.length - 1);
        int lo = (int) Math.floor(scaled);
        int hi = Math.min(stops.length - 1, lo + 1);
        float f = scaled - lo;
        int a = stops[lo], b = stops[hi];
        int r = lerp((a >> 16) & 0xFF, (b >> 16) & 0xFF, f);
        int g = lerp((a >> 8)  & 0xFF, (b >> 8)  & 0xFF, f);
        int bl= lerp( a        & 0xFF,  b        & 0xFF, f);
        return (r << 16) | (g << 8) | bl;
    }

    private static int lerp(int a, int b, float f) {
        return Math.round(a + (b - a) * f);
    }

    // ── String path ───────────────────────────────────────────────────────────
    // No-op: §x legacy hex codes don't render on this MC version's String path.
    // The FCS path picks up the same draw call and handles the replacement with proper Components.
    public static String handleString(String text) {
        return text;
    }

    // ── Component path ────────────────────────────────────────────────────────
    public static Component handleComponent(Component component) {
        String ign = activeIgn();
        if (ign == null || component == null) return component;
        return rebuildComponent(component, ign);
    }

    private static MutableComponent rebuildComponent(Component src, String needle) {
        ComponentContents contents = src.getContents();
        List<Component> newSiblings = new ArrayList<>();
        for (Component sib : src.getSiblings()) newSiblings.add(rebuildComponent(sib, needle));

        if (contents instanceof PlainTextContents ptc && ptc.text().contains(needle)) {
            MutableComponent root = Component.empty().setStyle(src.getStyle());
            splitLiteral(root, ptc.text(), needle, src.getStyle());
            for (Component s : newSiblings) root.append(s);
            return root;
        }
        MutableComponent copy = src.copy();
        copy.getSiblings().clear();
        for (Component s : newSiblings) copy.append(s);
        return copy;
    }

    private static void splitLiteral(MutableComponent out, String text, String needle, Style style) {
        int from = 0;
        while (true) {
            int idx = text.indexOf(needle, from);
            if (idx < 0) {
                if (from < text.length()) out.append(Component.literal(text.substring(from)).setStyle(style));
                return;
            }
            if (idx > from) out.append(Component.literal(text.substring(from, idx)).setStyle(style));
            out.append(buildComponent(com.system22.data.DataStore.settings.cosmeticNameText));
            from = idx + needle.length();
        }
    }

    // ── FormattedCharSequence path ────────────────────────────────────────────
    private record Glyph(Style style, int cp) {}

    public static FormattedCharSequence handleCharSequence(FormattedCharSequence seq) {
        String ign = activeIgn();
        if (ign == null || seq == null) return seq;

        // Capture every glyph in render order. We ignore the source `idx` and reassign
        // sequential positions when emitting — matches what FormattedCharSequence.forward does.
        List<Glyph> glyphs = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        seq.accept((charPos, style, cp) -> {
            glyphs.add(new Glyph(style, cp));
            sb.appendCodePoint(cp);
            return true;
        });

        String plain = sb.toString();
        if (!plain.contains(ign)) return seq;

        // Build a parallel int[] mapping each char in `plain` back to the glyph that produced it
        // (supplementary code points produce 2 chars from one glyph).
        int[] charToGlyph = new int[plain.length()];
        {
            int charI = 0;
            for (int gi = 0; gi < glyphs.size(); gi++) {
                int cp = glyphs.get(gi).cp;
                int n = Character.charCount(cp);
                for (int k = 0; k < n && charI < charToGlyph.length; k++) charToGlyph[charI++] = gi;
            }
        }

        // Build the cosmetic as a Component (per-char TextColor, not legacy §x).
        Component cosmetic = buildComponent(com.system22.data.DataStore.settings.cosmeticNameText);

        List<FormattedCharSequence> parts = new ArrayList<>();
        int from = 0;
        while (true) {
            int idx = plain.indexOf(ign, from);
            if (idx < 0) {
                if (from < plain.length()) parts.add(glyphSlice(glyphs, charToGlyph, from, plain.length()));
                break;
            }
            if (idx > from) parts.add(glyphSlice(glyphs, charToGlyph, from, idx));
            // Reuse the style of the first replaced glyph as the base so click/hover events survive.
            Style base = glyphs.get(charToGlyph[idx]).style;
            parts.add(Component.empty().withStyle(base).append(cosmetic).getVisualOrderText());
            from = idx + ign.length();
        }
        return FormattedCharSequence.composite(parts);
    }

    /** Build a FCS from a contiguous slice of captured glyphs [charStart, charEnd). */
    private static FormattedCharSequence glyphSlice(List<Glyph> glyphs, int[] charToGlyph, int charStart, int charEnd) {
        int gStart = charToGlyph[charStart];
        int gEnd   = charEnd >= charToGlyph.length ? glyphs.size() : charToGlyph[charEnd - 1] + 1;
        final int gs = gStart, ge = gEnd;
        return (FormattedCharSink sink) -> {
            int pos = 0;
            for (int i = gs; i < ge; i++) {
                Glyph g = glyphs.get(i);
                if (!sink.accept(pos, g.style, g.cp)) return false;
                pos += Character.charCount(g.cp);
            }
            return true;
        };
    }
}
