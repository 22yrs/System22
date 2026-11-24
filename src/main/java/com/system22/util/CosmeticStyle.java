package com.system22.util;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.Util;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class CosmeticStyle {

    public static final int STATIC = 0, WAVE = 1, SHIMMER = 2;
    public static final String[] NAMES = {"Static", "Wave", "Shimmer"};

    // remove on release: "&r&r" (Wave) and "&r&r&r" (Shimmer) at the start are the animation flag because 0.0.9 reads them as plain resets; switch to a real code once 0.0.9 is gone
    private static final String WAVE_FLAG = "&r&r";
    private static final String SHIMMER_FLAG = "&r&r&r";

    public static final int MAX_STOPS = 4;
    private static final int STEPS = 120;
    private static final long PERIOD_MS = 3000L;
    private static final float SHIMMER_SWEEP = 0.6f;

    public record Look(String name, int[] stops) {}

    public static final Look[] LOOKS = {
            new Look("Sunset", new int[]{0xFF5F6D, 0xFFC371}),
            new Look("Ocean", new int[]{0x00C6FF, 0x0072FF}),
            new Look("Berry", new int[]{0xC0213A, 0x7B3FE4}),
            new Look("Toxic", new int[]{0xB4EC51, 0x429321}),
            new Look("Fire", new int[]{0xF12711, 0xF5AF19}),
            new Look("Ice", new int[]{0xFFFFFF, 0xA5F3FC, 0x38BDF8}),
            new Look("Royal", new int[]{0x8E2DE2, 0x4A00E0}),
            new Look("Aurora", new int[]{0x43E97B, 0x38F9D7, 0x7B61FF}),
    };

    public record Simple(int anim, String formats, int[] stops, String text) {}

    private static final Pattern SIMPLE = Pattern.compile("((?:&[lomnLOMN])*)((?:&#[0-9a-fA-F]{6},)*&#[0-9a-fA-F]{6})?([^&]*)");

    private CosmeticStyle() {}

    public static int anim(String src) {
        if (src == null) return STATIC;
        if (src.startsWith(SHIMMER_FLAG)) return SHIMMER;
        if (src.startsWith(WAVE_FLAG)) return WAVE;
        return STATIC;
    }

    public static String strip(String src) {
        if (src == null) return "";
        return switch (anim(src)) {
            case SHIMMER -> src.substring(SHIMMER_FLAG.length());
            case WAVE -> src.substring(WAVE_FLAG.length());
            default -> src;
        };
    }

    public static String withAnim(String src, int anim) {
        String body = strip(src);
        return switch (anim) {
            case SHIMMER -> SHIMMER_FLAG + body;
            case WAVE -> WAVE_FLAG + body;
            default -> body;
        };
    }

    private record Seen(String src, boolean visible) {}
    private static volatile Seen lastSeen = new Seen("", false);

    public static boolean visible(String src) {
        if (src == null || src.isEmpty()) return false;
        Seen s = lastSeen;
        if (s.src().equals(src)) return s.visible();
        boolean v = visibleNow(src);
        lastSeen = new Seen(src, v);
        return v;
    }

    public static boolean visibleNow(String src) {
        return src != null && !src.isEmpty() && !CosmeticTextReplacer.buildComponent(src).getString().isBlank();
    }

    public static Simple parse(String src) {
        int a = anim(src);
        Matcher m = SIMPLE.matcher(strip(src));
        if (!m.matches()) return null;
        int[] stops = null;
        if (m.group(2) != null) {
            String[] parts = m.group(2).split(",");
            stops = new int[parts.length];
            for (int i = 0; i < parts.length; i++) stops[i] = Integer.parseInt(parts[i].substring(2), 16);
        }
        return new Simple(a, m.group(1), stops, m.group(3));
    }

    public static String compose(Simple s) {
        StringBuilder sb = new StringBuilder();
        sb.append(s.formats());
        if (s.stops() != null && s.stops().length > 0) {
            for (int i = 0; i < s.stops().length; i++) {
                if (i > 0) sb.append(',');
                sb.append("&#").append(String.format("%06x", s.stops()[i] & 0xFFFFFF));
            }
        }
        sb.append(s.text());
        return withAnim(sb.toString(), s.anim());
    }

    public static Animated animated(String src) {
        int a = anim(src);
        if (a == STATIC) return null;
        List<CosmeticTextReplacer.GlyphInfo> meta = new ArrayList<>();
        Component comp = CosmeticTextReplacer.buildComponent(src, meta);
        List<Style> styles = new ArrayList<>();
        List<Integer> cps = new ArrayList<>();
        comp.getVisualOrderText().accept((pos, style, cp) -> {
            styles.add(style);
            cps.add(cp);
            return true;
        });
        if (styles.size() != meta.size()) {
            ErrorReport.alert("E1618", "Cosmetic Name Animation", "glyphs " + styles.size() + " but gradient info " + meta.size() + " | " + src);
            return null;
        }
        int n = styles.size();
        int[] cpArr = new int[n];
        for (int i = 0; i < n; i++) cpArr[i] = cps.get(i);
        return new Animated(a, styles.toArray(new Style[0]), cpArr, meta.toArray(new CosmeticTextReplacer.GlyphInfo[0]));
    }

    public static final class Animated {
        private final int anim;
        private final Style[] styles;
        private final int[] cps;
        private final CosmeticTextReplacer.GlyphInfo[] info;
        private final int[][] loops;
        private final Map<Style, Style[][]> framesByBase = new ConcurrentHashMap<>();
        private final Map<Style, Style[]> resolvedByBase = new ConcurrentHashMap<>();

        private Animated(int anim, Style[] styles, int[] cps, CosmeticTextReplacer.GlyphInfo[] info) {
            this.anim = anim;
            this.styles = styles;
            this.cps = cps;
            this.info = info;
            this.loops = new int[info.length][];
            for (int i = 0; i < info.length; i++) {
                CosmeticTextReplacer.GlyphInfo g = info[i];
                if (g == null || g.stops().length < 2) continue;
                int k = g.stops().length;
                int[] loop = new int[k + 1];
                System.arraycopy(g.stops(), 0, loop, 0, k);
                loop[k] = g.stops()[0];
                loops[i] = loop;
            }
        }

        public FormattedCharSequence sequence(Style base) {
            int n = styles.length;
            if (framesByBase.size() > 16) { framesByBase.clear(); resolvedByBase.clear(); }
            Style[] resolved = resolvedByBase.computeIfAbsent(base, b -> {
                Style[] r = new Style[n];
                for (int i = 0; i < n; i++) r[i] = styles[i].applyTo(b);
                return r;
            });
            Style[][] frames = framesByBase.computeIfAbsent(base, b -> new Style[STEPS][]);
            return sink -> {
                int step = (int) ((Util.getMillis() % PERIOD_MS) * STEPS / PERIOD_MS);
                Style[] f = frames[step];
                if (f == null) {
                    try {
                        f = frame(resolved, step / (float) STEPS);
                    } catch (Throwable t) {
                        ErrorReport.send("E1617", "Cosmetic Name Animation", t);
                        f = resolved;
                    }
                    frames[step] = f;
                }
                int pos = 0;
                for (int i = 0; i < n; i++) {
                    if (!sink.accept(pos, f[i], cps[i])) return false;
                    pos += Character.charCount(cps[i]);
                }
                return true;
            };
        }

        private Style[] frame(Style[] resolved, float phase) {
            int n = resolved.length;
            Style[] out = new Style[n];
            if (anim == WAVE) {
                for (int i = 0; i < n; i++) {
                    int[] loop = loops[i];
                    if (loop == null) { out[i] = resolved[i]; continue; }
                    int k = loop.length - 1;
                    float u = phase + info[i].t() * (k - 1) / k;
                    u -= (float) Math.floor(u);
                    out[i] = resolved[i].withColor(TextColor.fromRgb(CosmeticTextReplacer.lerpStops(loop, u)));
                }
                return out;
            }
            float center = phase < SHIMMER_SWEEP ? phase / SHIMMER_SWEEP * (n + 8) - 4 : -100f;
            for (int i = 0; i < n; i++) {
                float d = Math.abs(i - center);
                float glow = Math.max(0f, 1f - d / 2.5f);
                if (glow <= 0f) { out[i] = resolved[i]; continue; }
                TextColor tc = resolved[i].getColor();
                int c = tc == null ? 0xFFFFFF : tc.getValue();
                float f = 0.7f * glow;
                int r = Math.round(((c >> 16) & 0xFF) + (255 - ((c >> 16) & 0xFF)) * f);
                int gr = Math.round(((c >> 8) & 0xFF) + (255 - ((c >> 8) & 0xFF)) * f);
                int b = Math.round((c & 0xFF) + (255 - (c & 0xFF)) * f);
                out[i] = resolved[i].withColor(TextColor.fromRgb((r << 16) | (gr << 8) | b));
            }
            return out;
        }
    }
}
