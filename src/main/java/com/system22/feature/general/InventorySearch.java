package com.system22.feature.general;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.splits.TerminalPatterns;
import com.system22.gui.ui.Theme;
import com.system22.mixin.ContainerScreenAccessor;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import com.system22.util.Location;
import com.system22.util.SmoothShapes;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import com.mojang.blaze3d.platform.InputConstants;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class InventorySearch {

    private InventorySearch() {}

    public static final int W = 176, H = 18;
    private static final float R = 5.5f;
    private static final int MAX_LEN = 64;
    private static final int CACHE_MAX = 1024;
    private static final Pattern MATH = Pattern.compile("[0-9.,+\\-*/x^%()\\skmbKMB]+");
    private static final Pattern HAS_OP = Pattern.compile("\\d[kmbKMB]?\\s*[+\\-*/x^%]\\s*[\\d(.]|\\(");
    private static final DecimalFormat NUM = new DecimalFormat("#,##0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

    private static final int[] DARK = {0xFF1E1E1E, 0x19FFFFFF, 0x8CFFFFFF, 0x3FFFFFFF, 0xD8FFFFFF, 0xFF0A84FF, 0x7F1AA9FF, 0xFF3F638B};
    private static final int[] LIGHT = {0xFFFFFFFF, 0x19000000, 0x7F000000, 0x3F000000, 0xD8000000, 0xFF007AFF, 0x7F0067F4, 0xFFB3D7FF};
    private static final int FILL = 0, BORDER = 1, GLYPH = 2, HINT = 3, TEXT = 4, ACCENT = 5, FOCUS = 6, SELECT = 7;

    private static String text = "";
    private static boolean focused, dragging, noBar;
    private static int cursor, anchor, scroll;
    private static String[] terms = new String[0];
    private static String math;
    private static final Map<ItemStack, String> HAY = new IdentityHashMap<>();
    private static boolean hayLore;

    public static void register() {
        ScreenEvents.AFTER_INIT.register((mc, screen, w, h) -> ErrorReport.run("E1524", "Inventory Search", () -> attach(screen)));
    }

    private static boolean guard(String code, String feature, java.util.function.BooleanSupplier body, boolean fallback) {
        try {
            return body.getAsBoolean();
        } catch (Throwable t) {
            ErrorReport.send(code, feature, t);
            return fallback;
        }
    }

    private static boolean applies(Screen screen) {
        return screen instanceof AbstractContainerScreen<?> && !(screen instanceof CreativeModeInventoryScreen) && !noBar(screen);
    }

    private static boolean noBar(Screen screen) {
        String title = ChatUtil.stripColor(screen.getTitle().getString());
        return switch (title) {
            case "Spirit Leap", "Teleport to Player", "Ready Up" -> true;
            case "Chest", "Large Chest" -> Location.inDungeon();
            default -> TerminalPatterns.MENU.matcher(title).matches();
        };
    }

    private static boolean on() {
        return CoreLoader.isLoaded() && DataStore.settings.inventorySearch;
    }

    private static void attach(Screen screen) {
        noBar = noBar(screen);
        if (!applies(screen)) return;
        focus(false);
        dragging = false;
        anchor = cursor = text.length();
        scroll = 0;
        HAY.clear();
        ScreenEvents.afterForeground(screen).register((s, g, mx, my, delta) -> {
            if (on()) ErrorReport.run("E1525", "Inventory Search Bar", () -> draw(g, Minecraft.getInstance(), x(s), y(s), text, focused, math));
        });
        ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !on() || guard("E1526", "Inventory Search Click", () -> click(s, e), true));
        ScreenMouseEvents.allowMouseDrag(screen).register((s, e, dx, dy) -> !on() || guard("E1530", "Inventory Search Drag", () -> drag(s, e), true));
        ScreenMouseEvents.allowMouseRelease(screen).register((s, e) -> !on() || guard("E1530", "Inventory Search Drag", () -> release(), true));
        ScreenEvents.remove(screen).register(s -> ErrorReport.run("E1531", "Inventory Search Close", () -> focus(false)));
    }

    private static final Object TEXT_OWNER = new Object();

    private static void focus(boolean f) {
        focused = f;
        var input = Minecraft.getInstance().textInputManager();
        if (f) input.startTextInput(TEXT_OWNER);
        else input.stopTextInput(TEXT_OWNER);
    }

    private static Screen current() {
        Screen s = Minecraft.getInstance().gui.screen();
        return on() && applies(s) ? s : null;
    }

    public static boolean typing() {
        return focused && current() != null;
    }

    public static boolean takeKey(int action, KeyEvent e) {
        if (action == InputConstants.RELEASE || !focused || current() == null) return false;
        int k = e.key();
        if (k >= InputConstants.KEY_F1 && k <= InputConstants.KEY_F12 || k >= InputConstants.KEY_F13 && k <= InputConstants.KEY_F24) return false;
        return !guard("E1527", "Inventory Search Key", () -> key(e), true);
    }

    public static boolean takeChar(CharacterEvent e) {
        if (!focused || current() == null) return false;
        return !guard("E1528", "Inventory Search Key", () -> character(e), true);
    }

    public static void takeClick(MouseButtonInfo info, int action) {
        Screen s = current();
        if (s == null || action != InputConstants.PRESS) return;
        Minecraft mc = Minecraft.getInstance();
        MouseButtonEvent e = new MouseButtonEvent(mc.mouseHandler.getScaledXPos(mc.getWindow()), mc.mouseHandler.getScaledYPos(mc.getWindow()), info);
        guard("E1526", "Inventory Search Click", () -> click(s, e), true);
    }

    public static int x(Screen screen) {
        if (DataStore.searchBarHud.x >= 0) return (int) DataStore.searchBarHud.x;
        ContainerScreenAccessor a = (ContainerScreenAccessor) screen;
        return a.system22$leftPos() + a.system22$imageWidth() / 2 - Math.round(W * scale() / 2f);
    }

    public static int y(Screen screen) {
        if (DataStore.searchBarHud.y >= 0) return (int) DataStore.searchBarHud.y;
        ContainerScreenAccessor a = (ContainerScreenAccessor) screen;
        return Math.max(2, a.system22$topPos() - Math.round(H * scale()) - 4 - (InventoryButtons.above(screen) ? 20 : 0));
    }

    public static int resolvedX(Minecraft mc) {
        return DataStore.searchBarHud.x >= 0 ? (int) DataStore.searchBarHud.x : mc.getWindow().getGuiScaledWidth() / 2 - Math.round(W * scale() / 2f);
    }

    public static int resolvedY(Minecraft mc) {
        return DataStore.searchBarHud.y >= 0 ? (int) DataStore.searchBarHud.y : Math.max(2, mc.getWindow().getGuiScaledHeight() / 2 - 105);
    }

    private static float scale() {
        return GuiUtil.clampScale(DataStore.searchBarHud.scale);
    }

    private static boolean inside(Screen screen, double mx, double my) {
        float s = scale();
        int x = x(screen), y = y(screen);
        return mx >= x && mx < x + W * s && my >= y && my < y + H * s;
    }

    private static boolean click(Screen screen, MouseButtonEvent e) {
        if (!inside(screen, e.x(), e.y())) {
            focus(false);
            anchor = cursor;
            return true;
        }
        focus(true);
        if (!text.isEmpty() && e.x() >= x(screen) + (W - 15) * scale()) {
            set("");
            return false;
        }
        cursor = indexAt(screen, e.x());
        if (!e.hasShiftDown()) anchor = cursor;
        dragging = true;
        return false;
    }

    private static boolean drag(Screen screen, MouseButtonEvent e) {
        if (!dragging) return true;
        cursor = indexAt(screen, e.x());
        return false;
    }

    private static boolean release() {
        if (!dragging) return true;
        dragging = false;
        return false;
    }

    private static int indexAt(Screen screen, double mx) {
        Font font = Minecraft.getInstance().font;
        double local = (mx - x(screen)) / scale() - 15;
        int i = Math.min(scroll, text.length());
        while (i < text.length()) {
            int w = font.width(text.substring(scroll, i + 1));
            if (local < w - font.width(text.substring(i, i + 1)) / 2.0) break;
            i++;
        }
        return i;
    }

    private static boolean key(KeyEvent e) {
        if (!focused) return true;
        int k = e.key();
        boolean shift = e.hasShiftDown(), ctrl = e.hasControlDown();
        if ((k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) && math != null) {
            set(math.replace(",", ""));
        } else if (k == InputConstants.KEY_ESCAPE || k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
            focus(false);
            anchor = cursor;
        } else if (e.isSelectAll()) {
            anchor = 0;
            cursor = text.length();
        } else if (e.isCopy()) {
            if (anchor != cursor) Minecraft.getInstance().keyboardHandler.setClipboard(selected());
        } else if (e.isCut()) {
            if (anchor != cursor) {
                Minecraft.getInstance().keyboardHandler.setClipboard(selected());
                insert("");
            }
        } else if (e.isPaste()) {
            String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
            if (clip != null) insert(ChatFormatting.stripFormatting(clip).replaceAll("[\\r\\n\\t]", " "));
        } else if (k == InputConstants.KEY_BACKSPACE) {
            if (anchor == cursor) anchor = ctrl ? wordStart(cursor) : Math.max(0, cursor - 1);
            insert("");
        } else if (k == InputConstants.KEY_DELETE) {
            if (anchor == cursor) anchor = ctrl ? wordEnd(cursor) : Math.min(text.length(), cursor + 1);
            insert("");
        } else if (k == InputConstants.KEY_LEFT || k == InputConstants.KEY_RIGHT) {
            boolean left = k == InputConstants.KEY_LEFT;
            if (!shift && anchor != cursor && !ctrl) cursor = left ? Math.min(anchor, cursor) : Math.max(anchor, cursor);
            else if (ctrl) cursor = left ? wordStart(cursor) : wordEnd(cursor);
            else cursor = left ? Math.max(0, cursor - 1) : Math.min(text.length(), cursor + 1);
            if (!shift) anchor = cursor;
        } else if (k == InputConstants.KEY_HOME || k == InputConstants.KEY_END) {
            cursor = k == InputConstants.KEY_HOME ? 0 : text.length();
            if (!shift) anchor = cursor;
        }
        return false;
    }

    private static boolean character(CharacterEvent e) {
        if (!focused) return true;
        if (e.isAllowedChatCharacter()) insert(e.codepointAsString());
        return false;
    }

    private static String selected() {
        return text.substring(Math.min(anchor, cursor), Math.max(anchor, cursor));
    }

    private static int wordStart(int from) {
        int i = from;
        while (i > 0 && text.charAt(i - 1) == ' ') i--;
        while (i > 0 && text.charAt(i - 1) != ' ') i--;
        return i;
    }

    private static int wordEnd(int from) {
        int i = from;
        while (i < text.length() && text.charAt(i) == ' ') i++;
        while (i < text.length() && text.charAt(i) != ' ') i++;
        return i;
    }

    private static void insert(String s) {
        if (s == null) return;
        int a = Math.min(anchor, cursor), b = Math.max(anchor, cursor);
        int room = MAX_LEN - (text.length() - (b - a));
        if (s.length() > room) s = s.substring(0, Math.max(0, room));
        if (s.isEmpty() && a == b) return;
        text = text.substring(0, a) + s + text.substring(b);
        anchor = cursor = a + s.length();
        changed();
    }

    public static void set(String s) {
        text = s == null ? "" : s.length() > MAX_LEN ? s.substring(0, MAX_LEN) : s;
        anchor = cursor = text.length();
        changed();
    }

    private static void changed() {
        String q = text.trim();
        math = DataStore.settings.inventorySearchMath ? math(q) : null;
        if (math != null || q.isEmpty()) {
            terms = new String[0];
            return;
        }
        List<String> out = new ArrayList<>();
        for (String t : q.toLowerCase(Locale.ROOT).split(",")) {
            t = t.trim();
            if (!t.isEmpty()) out.add(t);
        }
        terms = out.toArray(new String[0]);
    }

    public static boolean matches(ItemStack stack) {
        if (terms.length == 0) return true;
        if (stack == null || stack.isEmpty()) return false;
        if (hayLore != DataStore.settings.inventorySearchLore) {
            HAY.clear();
            hayLore = DataStore.settings.inventorySearchLore;
        }
        String hay = HAY.get(stack);
        if (hay == null) {
            if (HAY.size() > CACHE_MAX) HAY.clear();
            hay = hay(stack);
            HAY.put(stack, hay);
        }
        for (String t : terms) if (hay.contains(t)) return true;
        return false;
    }

    private static String hay(ItemStack stack) {
        StringBuilder sb = new StringBuilder(ChatFormatting.stripFormatting(stack.getHoverName().getString()));
        if (DataStore.settings.inventorySearchLore) {
            Minecraft mc = Minecraft.getInstance();
            for (Component line : stack.getTooltipLines(Item.TooltipContext.of(mc.level), mc.player, TooltipFlag.NORMAL)) sb.append('\n').append(ChatFormatting.stripFormatting(line.getString()));
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    public static void afterSlot(GuiGraphicsExtractor g, Slot slot) {
        if (noBar || terms.length == 0 || matches(slot.getItem())) return;
        int a = Math.round(Math.max(0, Math.min(95, DataStore.settings.inventorySearchDim)) * 2.55f);
        g.fill(slot.x, slot.y, slot.x + 16, slot.y + 16, a << 24 | 0x0A0A0E);
    }

    static String math(String q) {
        if (q.isEmpty() || !MATH.matcher(q).matches() || !HAS_OP.matcher(q).find()) return null;
        try {
            double v = new Expr(q.replace(",", "").replace('x', '*').toLowerCase(Locale.ROOT)).parse();
            if (Double.isNaN(v) || Double.isInfinite(v)) return null;
            return NUM.format(v);
        } catch (RuntimeException e) {
            return null;
        }
    }

    private static final class Expr {
        private final String s;
        private int p;

        Expr(String s) {
            this.s = s.replace(" ", "");
        }

        double parse() {
            double v = sum();
            if (p != s.length()) throw new IllegalArgumentException("trailing");
            return v;
        }

        private double sum() {
            double v = product();
            while (p < s.length()) {
                char c = s.charAt(p);
                if (c == '+') { p++; v += product(); }
                else if (c == '-') { p++; v -= product(); }
                else break;
            }
            return v;
        }

        private double product() {
            double v = power();
            while (p < s.length()) {
                char c = s.charAt(p);
                if (c == '*') { p++; v *= power(); }
                else if (c == '/') { p++; v /= power(); }
                else if (c == '%') { p++; v %= power(); }
                else break;
            }
            return v;
        }

        private double power() {
            double v = unary();
            if (p < s.length() && s.charAt(p) == '^') {
                p++;
                v = Math.pow(v, power());
            }
            return v;
        }

        private double unary() {
            if (p < s.length() && s.charAt(p) == '-') { p++; return -unary(); }
            if (p < s.length() && s.charAt(p) == '+') { p++; return unary(); }
            if (p < s.length() && s.charAt(p) == '(') {
                p++;
                double v = sum();
                if (p >= s.length() || s.charAt(p) != ')') throw new IllegalArgumentException(")");
                p++;
                return v;
            }
            int start = p;
            while (p < s.length() && (Character.isDigit(s.charAt(p)) || s.charAt(p) == '.')) p++;
            if (start == p) throw new IllegalArgumentException("number");
            double v = Double.parseDouble(s.substring(start, p));
            if (p < s.length()) {
                char c = s.charAt(p);
                if (c == 'k') { p++; v *= 1e3; }
                else if (c == 'm') { p++; v *= 1e6; }
                else if (c == 'b') { p++; v *= 1e9; }
            }
            return v;
        }
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        ErrorReport.run("E1529", "Inventory Search Bar", () -> draw(g, mc, resolvedX(mc), resolvedY(mc), "", false, null));
    }

    private static void draw(GuiGraphicsExtractor g, Minecraft mc, int x, int y, String value, boolean focus, String answer) {
        Font font = mc.font;
        float s = scale();
        int mode = DataStore.settings.uiTheme;
        int[] c = mode == Theme.MODE_LIGHT || (mode == Theme.MODE_AUTO && Theme.autoLight()) ? LIGHT : DARK;
        float px = 1f / (float) (mc.getWindow().getGuiScale() * s);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);
        if (focus) {
            float f = Math.max(1, Math.round(1.5f / px)) * px;
            SmoothShapes.rect(g, -f, -f, W + f, H + f, R + f, c[FOCUS]);
        }
        SmoothShapes.rect(g, 0, 0, W, H, R, c[FILL]);
        SmoothShapes.stroke(g, 0, 0, W, H, R, px, c[BORDER]);

        float cy = H / 2f;
        SmoothShapes.ring(g, 7.6f, cy - 0.6f, 2.3f, 3.3f, c[GLYPH]);
        SmoothShapes.line(g, 9.9f, cy + 1.7f, 11.6f, cy + 3.4f, 1.1f, c[GLYPH]);

        int tx = 15, ty = Math.round(cy - 4);
        int right = W - 5;
        if (!value.isEmpty()) {
            right = W - 16;
            SmoothShapes.disc(g, W - 8.5f, cy, 4.2f, c[GLYPH]);
            SmoothShapes.line(g, W - 10.2f, cy - 1.7f, W - 6.8f, cy + 1.7f, 0.9f, c[FILL]);
            SmoothShapes.line(g, W - 10.2f, cy + 1.7f, W - 6.8f, cy - 1.7f, 0.9f, c[FILL]);
        }
        String shown = answer == null ? null : "= " + answer;
        if (shown != null) {
            int aw = font.width(shown);
            g.text(font, shown, right - aw, ty, c[ACCENT], false);
            right -= aw + 4;
        }
        boolean blink = focus && (System.currentTimeMillis() / 500) % 2 == 0;
        if (value.isEmpty()) {
            g.text(font, "Search", tx, ty, c[HINT], false);
            if (blink) g.fill(tx - 1, ty - 1, tx, ty + 8, c[ACCENT]);
        } else {
            int room = right - tx;
            scroll = Math.max(0, Math.min(scroll, Math.min(cursor, value.length())));
            while (scroll > 0 && font.width(value.substring(scroll - 1)) <= room) scroll--;
            while (scroll < cursor && font.width(value.substring(scroll, cursor)) > room) scroll++;
            String vis = font.plainSubstrByWidth(value.substring(scroll), room);
            int end = scroll + vis.length();
            int a = Math.max(scroll, Math.min(anchor, cursor)), b = Math.min(end, Math.max(anchor, cursor));
            if (focus && a < b) g.fill(tx + font.width(value.substring(scroll, a)), ty - 1, tx + font.width(value.substring(scroll, b)), ty + 8, c[SELECT]);
            g.text(font, vis, tx, ty, c[TEXT], false);
            if (blink && anchor == cursor) {
                int cx = tx + font.width(value.substring(scroll, Math.max(scroll, Math.min(cursor, end))));
                g.fill(cx - 1, ty - 1, cx, ty + 8, c[ACCENT]);
            }
        }
        pose.popMatrix();
    }

    public static int previewWidth() {
        return Math.round(W * scale());
    }

    public static int previewHeight() {
        return Math.round(H * scale());
    }
}
