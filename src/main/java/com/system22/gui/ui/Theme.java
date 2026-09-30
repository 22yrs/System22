package com.system22.gui.ui;

import com.system22.data.DataStore;

public final class Theme {

    public static final int GLASS_LIQUID = 0, GLASS_TINTED = 1, GLASS_SOLID = 2;
    public static final int MODE_AUTO = 0, MODE_LIGHT = 1, MODE_DARK = 2;
    public static final int AUTO_SUN = 0, AUTO_CUSTOM = 1;

    public static final String[] ACCENT_NAMES = { "Multicolor", "Green", "Cyan", "Orange", "Purple", "Pink", "Graphite" };

    private static final int[] DARK_ACCENTS  = { 0xFF4AF068, 0xFF8BE9FD, 0xFFFFB86C, 0xFFBD93F9, 0xFFFF79C6, 0xFF969AA2 };
    private static final int[] LIGHT_ACCENTS = { 0xFF24A03E, 0xFF128EB6, 0xFFD67818, 0xFF7A4ED2, 0xFFD04092, 0xFF787880 };
    private static final int[] DARK_CATS  = { 0xFF4AF068, 0xFF8BE9FD, 0xFFFFB86C, 0xFFBD93F9, 0xFFFF79C6, 0xFF5FE3D0, 0xFF8C9CFF };
    private static final int[] LIGHT_CATS = { 0xFF24A03E, 0xFF128EB6, 0xFFD67818, 0xFF7A4ED2, 0xFFD04092, 0xFF0E978A, 0xFF4A5AD6 };


    public boolean light;
    public int glass;
    public int main, side, sideBorder, group, sep, line, text, text2, muted, faint, hover, field, swOff, knob, menu, onAccent;
    public int border, borderTop, shadow, sheen, red;
    public int[] accents;

    private static Boolean autoLight;

    private Theme() {}

    public static void refreshAuto() {
        autoLight = daytime();
        if (DataStore.settings.uiTheme == MODE_AUTO && DataStore.settings.uiAutoMode == AUTO_SUN) SunTimes.ensure();
    }

    public static boolean autoLight() {
        if (autoLight == null) refreshAuto();
        return autoLight;
    }

    public static Theme current() {
        Theme t = new Theme();
        int mode = DataStore.settings.uiTheme;
        t.light = mode == MODE_LIGHT || (mode == MODE_AUTO && autoLight());
        t.glass = Math.max(0, Math.min(2, DataStore.settings.uiGlass));
        t.accents = t.light ? LIGHT_ACCENTS : DARK_ACCENTS;
        t.red = t.light ? 0xFFE24038 : 0xFFFF5F56;
        t.knob = 0xFFFFFFFF;
        if (t.light) {
            t.text = 0xFF1D1D1F; t.text2 = 0xFF3A3A3F; t.muted = 0xFF6E6E73; t.faint = 0xFF8E8E93;
            t.sep = 0x12000000; t.line = 0x24000000; t.hover = 0x0D000000; t.field = 0x12000000; t.swOff = 0x24000000;
            t.menu = 0xFCFAFAFC; t.onAccent = 0xFFFFFFFF; t.shadow = 0x59000000;
            t.sideBorder = 0x14000000;
            switch (t.glass) {
                case GLASS_LIQUID -> { t.main = 0x80F4F4F7; t.side = 0x70FFFFFF; t.group = 0x8CFFFFFF; t.field = 0x99FFFFFF;
                                       t.border = 0xB3FFFFFF; t.borderTop = 0xE6FFFFFF; t.sheen = 0x33FFFFFF; }
                case GLASS_SOLID  -> { t.main = 0xFFF5F5F7; t.side = 0xFFE6E6EB; t.group = 0x09000000;
                                       t.border = 0x2E000000; t.borderTop = 0x2E000000; t.sheen = 0; }
                default           -> { t.main = 0xEBF6F6F8; t.side = 0x8CFFFFFF; t.group = 0x09000000;
                                       t.border = 0x2E000000; t.borderTop = 0x40FFFFFF; t.sheen = 0; }
            }
        } else {
            t.text = 0xFFECECEE; t.text2 = 0xFFB8B8BE; t.muted = 0xFF8C8C92; t.faint = 0xFF58585E;
            t.sep = 0x12FFFFFF; t.line = 0x1FFFFFFF; t.hover = 0x0FFFFFFF; t.field = 0x14FFFFFF; t.swOff = 0x29FFFFFF;
            t.menu = 0xFC141417; t.onAccent = 0xFF0B0B0B; t.shadow = 0x8C000000;
            t.sideBorder = 0x12FFFFFF;
            switch (t.glass) {
                case GLASS_LIQUID -> { t.main = 0xD6030305; t.side = 0x73000000; t.group = 0x66000000; t.sep = 0x17FFFFFF; t.field = 0x1AFFFFFF;
                                       t.text = 0xFFF4F4F6; t.text2 = 0xFFD4D4DA; t.muted = 0xFFB0B0B8; t.faint = 0xFF8A8A92;
                                       t.sideBorder = 0x38FFFFFF; t.border = 0x4DFFFFFF; t.borderTop = 0x66FFFFFF; t.sheen = 0x12FFFFFF; }
                case GLASS_SOLID  -> { t.main = 0xFF040406; t.side = 0xFF0A0A0C; t.group = 0x09FFFFFF;
                                       t.border = 0x1AFFFFFF; t.borderTop = 0x1AFFFFFF; t.sheen = 0; }
                default           -> { t.main = 0xF5040406; t.side = 0x99080809; t.group = 0x09FFFFFF;
                                       t.border = 0x1AFFFFFF; t.borderTop = 0x24FFFFFF; t.sheen = 0; }
            }
        }
        return t;
    }

    public int accent(int category) {
        int a = DataStore.settings.uiAccent;
        if (a >= 1 && a <= accents.length) return accents[a - 1];
        int[] cats = light ? LIGHT_CATS : DARK_CATS;
        return cats[Math.floorMod(category, cats.length)];
    }

    public int accentChoice(int idx) {
        return idx >= 1 && idx <= accents.length ? accents[idx - 1] : 0;
    }

    public boolean blurs() { return glass != GLASS_SOLID; }

    public static int[] schedule() {
        var s = DataStore.settings;
        if (s.uiAutoMode == AUTO_CUSTOM) return new int[]{s.uiLightAt * 30, s.uiDarkAt * 30};
        int[] sun = SunTimes.today();
        return sun != null ? sun : new int[]{7 * 60, 19 * 60};
    }

    private static boolean daytime() {
        int[] t = schedule();
        int now = java.time.LocalTime.now().toSecondOfDay() / 60;
        return t[0] <= t[1] ? now >= t[0] && now < t[1] : now >= t[0] || now < t[1];
    }

    public static int alpha(int color, float a) {
        int al = Math.round((color >>> 24) * Math.max(0f, Math.min(1f, a)));
        return al << 24 | (color & 0xFFFFFF);
    }

    public static int withAlpha(int color, int a) {
        return (a & 0xFF) << 24 | (color & 0xFFFFFF);
    }

    public static int mix(int a, int b, float t) {
        t = Math.max(0f, Math.min(1f, t));
        int aa = a >>> 24, ar = a >> 16 & 0xFF, ag = a >> 8 & 0xFF, ab = a & 0xFF;
        int ba = b >>> 24, br = b >> 16 & 0xFF, bg = b >> 8 & 0xFF, bb = b & 0xFF;
        return Math.round(aa + (ba - aa) * t) << 24 | Math.round(ar + (br - ar) * t) << 16
                | Math.round(ag + (bg - ag) * t) << 8 | Math.round(ab + (bb - ab) * t);
    }

    public static int lighten(int c, float t) { return mix(c, 0xFF000000 | 0xFFFFFF, t) & 0xFFFFFF | (c & 0xFF000000); }

    public static int darken(int c, float t) { return mix(c, 0xFF000000, t) & 0xFFFFFF | (c & 0xFF000000); }
}
