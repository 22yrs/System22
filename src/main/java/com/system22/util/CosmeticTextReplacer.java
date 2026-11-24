package com.system22.util;

import com.system22.auth.CoreLoader;
import com.system22.feature.misc.CosmeticNameRegistry.NeedleSet;
import com.system22.feature.misc.CosmeticNameRegistry;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;
import net.minecraft.util.StringDecomposer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

public class CosmeticTextReplacer {

    private static final ThreadLocal<Boolean> SUPPRESS = ThreadLocal.withInitial(() -> false);

    public static void setSuppressed(boolean v) {
        SUPPRESS.set(v);
    }

    public static boolean isSuppressed() {
        return SUPPRESS.get();
    }

    private static NeedleSet activeNeedles() {
        NeedleSet set = CosmeticNameRegistry.needles();
        if (set == null || !CoreLoader.isLoaded() || SUPPRESS.get()) return null;
        return set;
    }

    record GlyphInfo(int[] stops, float t) {}

    public static Component buildComponent(String src) {
        return buildComponent(src, null);
    }

    static Component buildComponent(String src, List<GlyphInfo> meta) {
        MutableComponent root = Component.empty();
        if (src == null || src.isEmpty()) return root;
        Style baseStyle = Style.EMPTY;
        int i = 0;
        List<Integer> stops = new ArrayList<>();
        while (i < src.length()) {
            int probe = i;
            stops.clear();
            while (probe + 8 <= src.length() && src.charAt(probe) == '&' && src.charAt(probe + 1) == '#'
                   && isHex6(src, probe + 2)) {
                stops.add(Integer.parseInt(src.substring(probe + 2, probe + 8), 16));
                probe += 8;
                if (probe < src.length() && src.charAt(probe) == ',') probe++;
                else break;
            }

            if (!stops.isEmpty()) {
                int textEnd = nextAmp(src, probe);
                String text = src.substring(probe, textEnd);
                if (stops.size() >= 2) {
                    appendGradient(root, text, stops.stream().mapToInt(Integer::intValue).toArray(), baseStyle, meta);
                } else {
                    root.append(Component.literal(text).withStyle(baseStyle.withColor(TextColor.fromRgb(stops.get(0)))));
                    plainMeta(meta, text);
                }
                i = textEnd;
                continue;
            }

            if (src.charAt(i) == '&' && i + 1 < src.length()) {
                ChatFormatting f = ChatFormatting.getByCode(src.charAt(i + 1));
                if (f != null) {
                    if (f == ChatFormatting.RESET) baseStyle = Style.EMPTY;
                    else if (TextColor.fromLegacyFormat(f) != null) baseStyle = baseStyle.withColor(TextColor.fromLegacyFormat(f));
                    else baseStyle = baseStyle.applyFormat(f);
                    i += 2;
                    continue;
                }
            }
            int textEnd = nextAmp(src, i + 1);
            root.append(Component.literal(src.substring(i, textEnd)).withStyle(baseStyle));
            plainMeta(meta, src.substring(i, textEnd));
            i = textEnd;
        }
        return root;
    }

    private static void plainMeta(List<GlyphInfo> meta, String text) {
        if (meta == null) return;
        int n = glyphCount(text);
        for (int k = 0; k < n; k++) meta.add(null);
    }

    private static int glyphCount(String text) {
        int[] n = {0};
        StringDecomposer.iterateFormatted(text, Style.EMPTY, (pos, style, cp) -> {
            n[0]++;
            return true;
        });
        return n[0];
    }

    private static int nextAmp(String s, int from) {
        int at = s.indexOf('&', from);
        return at < 0 ? s.length() : at;
    }

    private static void appendGradient(MutableComponent root, String text, int[] stops, Style baseStyle, List<GlyphInfo> meta) {
        if (text.isEmpty()) return;
        int start = 0, end = text.length();
        while (start < end && Character.isWhitespace(text.charAt(start))) start++;
        while (end > start && Character.isWhitespace(text.charAt(end - 1))) end--;
        if (start > 0) {
            root.append(Component.literal(text.substring(0, start)).withStyle(baseStyle));
            plainMeta(meta, text.substring(0, start));
        }
        String visible = text.substring(start, end);
        int n = visible.codePointCount(0, visible.length());
        int idx = 0;
        for (int ci = 0; ci < visible.length(); ) {
            int cp = visible.codePointAt(ci);
            float t = n <= 1 ? 0f : (float) idx / (n - 1);
            Style s = baseStyle.withColor(TextColor.fromRgb(lerpStops(stops, t)));
            String glyph = new String(Character.toChars(cp));
            root.append(Component.literal(glyph).withStyle(s));
            if (meta != null) for (int k = glyphCount(glyph); k > 0; k--) meta.add(new GlyphInfo(stops, t));
            ci += Character.charCount(cp);
            idx++;
        }
        if (end < text.length()) {
            root.append(Component.literal(text.substring(end)).withStyle(baseStyle));
            plainMeta(meta, text.substring(end));
        }
    }

    static boolean isHex6(String s, int start) {
        if (start + 6 > s.length()) return false;
        for (int k = 0; k < 6; k++) {
            char ch = s.charAt(start + k);
            boolean ok = (ch >= '0' && ch <= '9') || (ch >= 'a' && ch <= 'f') || (ch >= 'A' && ch <= 'F');
            if (!ok) return false;
        }
        return true;
    }

    static int lerpStops(int[] stops, float t) {
        if (stops.length == 1) return stops[0];
        float scaled = t * (stops.length - 1);
        int lo = (int) Math.floor(scaled);
        int hi = Math.min(stops.length - 1, lo + 1);
        float f = scaled - lo;
        int a = stops[lo], b = stops[hi];
        int r  = lerp((a >> 16) & 0xFF, (b >> 16) & 0xFF, f);
        int g  = lerp((a >> 8)  & 0xFF, (b >> 8)  & 0xFF, f);
        int bl = lerp( a        & 0xFF,  b        & 0xFF, f);
        return (r << 16) | (g << 8) | bl;
    }

    private static int lerp(int a, int b, float f) {
        return Math.round(a + (b - a) * f);
    }

    public static Component handleComponent(Component component) {
        NeedleSet set = activeNeedles();
        if (set == null || component == null) return component;
        if (!containsNeedle(component, set)) return component;
        return rebuildComponent(component, set);
    }

    private static boolean containsNeedle(Component src, NeedleSet set) {
        if (src.getContents() instanceof PlainTextContents ptc && set.find(ptc.text(), 0) != null) return true;
        for (Component sib : src.getSiblings()) if (containsNeedle(sib, set)) return true;
        return false;
    }

    private static MutableComponent rebuildComponent(Component src, NeedleSet set) {
        List<Component> newSiblings = new ArrayList<>();
        for (Component sib : src.getSiblings()) newSiblings.add(rebuildComponent(sib, set));

        if (src.getContents() instanceof PlainTextContents ptc && set.find(ptc.text(), 0) != null) {
            MutableComponent root = Component.empty().setStyle(src.getStyle());
            splitLiteral(root, ptc.text(), set, src.getStyle());
            for (Component s : newSiblings) root.append(s);
            return root;
        }
        MutableComponent copy = src.copy();
        copy.getSiblings().clear();
        for (Component s : newSiblings) copy.append(s);
        return copy;
    }

    private static void splitLiteral(MutableComponent out, String text, NeedleSet set, Style style) {
        int from = 0;
        while (true) {
            NeedleSet.Match m = set.find(text, from);
            if (m == null) {
                if (from < text.length()) out.append(Component.literal(text.substring(from)).setStyle(style));
                return;
            }
            if (m.index() > from) out.append(Component.literal(text.substring(from, m.index())).setStyle(style));
            out.append(m.text());
            from = m.index() + m.name().length();
        }
    }

    private record Glyph(Style style, int cp) {}

    private static final class CandidateScan implements FormattedCharSink {
        private NeedleSet set;
        private boolean hit;

        @Override
        public boolean accept(int charPos, Style style, int cp) {
            if (set.couldStart(cp)) {
                hit = true;
                return false;
            }
            return true;
        }
    }

    private static final ThreadLocal<CandidateScan> SCAN = ThreadLocal.withInitial(CandidateScan::new);

    private static final Map<FormattedCharSequence, FormattedCharSequence> CACHE =
            Collections.synchronizedMap(new WeakHashMap<>());
    private static volatile NeedleSet cacheSet = null;

    private static final int MISS_CAP = 2048;
    private static final Map<FormattedCharSequence, Boolean> MISSES =
            Collections.synchronizedMap(new LinkedHashMap<>(256, 0.75f, true) {
                @Override
                protected boolean removeEldestEntry(Map.Entry<FormattedCharSequence, Boolean> e) {
                    return size() > MISS_CAP;
                }
            });
    private static int missChecks = 0;

    public static FormattedCharSequence handleCharSequence(FormattedCharSequence seq) {
        NeedleSet set = activeNeedles();
        if (set == null || seq == null) return seq;

        boolean recheck = false;
        if (set != cacheSet) {
            CACHE.clear();
            MISSES.clear();
            cacheSet = set;
        } else {
            FormattedCharSequence hit = CACHE.get(seq);
            if (hit != null) return hit;
            if (MISSES.get(seq) != null) {
                if ((++missChecks & 255) != 0) return seq;
                recheck = true;
            }
        }

        CandidateScan scan = SCAN.get();
        scan.set = set;
        scan.hit = false;
        seq.accept(scan);
        if (!scan.hit) {
            if (cacheSet == set) MISSES.put(seq, Boolean.TRUE);
            return seq;
        }

        StringBuilder sb = new StringBuilder();
        seq.accept((charPos, style, cp) -> {
            sb.appendCodePoint(cp);
            return true;
        });

        String plain = sb.toString();
        NeedleSet.Match first = set.find(plain, 0);
        if (first == null) {
            if (cacheSet == set) MISSES.put(seq, Boolean.TRUE);
            return seq;
        }
        if (recheck) {
            MISSES.remove(seq);
            ErrorReport.logOnce("E1817", "Cosmetic Name Cache", "a text cached as having no names now has " + first.name() + ", entry dropped");
        }

        List<Glyph> glyphs = new ArrayList<>();
        seq.accept((charPos, style, cp) -> {
            glyphs.add(new Glyph(style, cp));
            return true;
        });

        int[] charToGlyph = new int[plain.length()];
        int charI = 0;
        for (int gi = 0; gi < glyphs.size(); gi++) {
            int n = Character.charCount(glyphs.get(gi).cp);
            for (int k = 0; k < n && charI < charToGlyph.length; k++) charToGlyph[charI++] = gi;
        }

        List<FormattedCharSequence> parts = new ArrayList<>();
        int from = 0;
        for (NeedleSet.Match m = first; m != null; m = set.find(plain, from)) {
            if (m.index() > from) parts.add(glyphSlice(glyphs, charToGlyph, from, m.index()));
            Style base = glyphs.get(charToGlyph[m.index()]).style;
            parts.add(m.anim() != null ? m.anim().sequence(base) : Component.empty().withStyle(base).append(m.text()).getVisualOrderText());
            from = m.index() + m.name().length();
        }
        if (from < plain.length()) parts.add(glyphSlice(glyphs, charToGlyph, from, plain.length()));
        FormattedCharSequence result = FormattedCharSequence.composite(parts);
        CACHE.put(seq, result);
        return result;
    }

    private static FormattedCharSequence glyphSlice(List<Glyph> glyphs, int[] charToGlyph, int charStart, int charEnd) {
        int gs = charToGlyph[charStart];
        int ge = charEnd >= charToGlyph.length ? glyphs.size() : charToGlyph[charEnd - 1] + 1;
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
