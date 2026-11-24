package com.system22.feature.general;

import com.system22.auth.CoreLoader;
import com.system22.data.DataStore;
import com.system22.mixin.ContainerScreenAccessor;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import com.system22.util.SmoothShapes;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents;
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
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;
import com.mojang.blaze3d.platform.InputConstants;

import java.text.DecimalFormat;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class InventorySearch {

    private InventorySearch() {}

    public static final int W = 124, H = 15;
    private static final float R = 4.5f;
    private static final int MAX_LEN = 64;
    private static final int CACHE_MAX = 1024;
    private static final Pattern MATH = Pattern.compile("[0-9.,+\\-*/x^%()\\skmbKMB]+");
    private static final Pattern HAS_OP = Pattern.compile("\\d[kmbKMB]?\\s*[+\\-*/x^%]\\s*[\\d(.]|\\(");
    private static final DecimalFormat NUM = new DecimalFormat("#,##0.##");

    private static final int GLASS = 0xE6141418, RIM = 0x33FFFFFF, TEXT = 0xFFF2F2F5, FAINT = 0xFF8A8A93,
            ACCENT = 0xFF0A84FF, CLEAR = 0x40FFFFFF;

    private static String text = "";
    private static boolean focused;
    private static int cursor;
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
        return screen instanceof AbstractContainerScreen<?> && !(screen instanceof CreativeModeInventoryScreen);
    }

    private static boolean on() {
        return CoreLoader.isLoaded() && DataStore.settings.inventorySearch;
    }

    private static void attach(Screen screen) {
        if (!applies(screen)) return;
        focused = false;
        HAY.clear();
        ScreenEvents.afterExtract(screen).register((s, g, mx, my, delta) -> {
            if (on()) ErrorReport.run("E1525", "Inventory Search Bar", () -> draw(g, Minecraft.getInstance(), x(s), y(s), text, focused, math));
        });
        ScreenMouseEvents.allowMouseClick(screen).register((s, e) -> !on() || guard("E1526", "Inventory Search Click", () -> click(s, e), true));
        ScreenKeyboardEvents.allowKeyPress(screen).register((s, e) -> !on() || guard("E1527", "Inventory Search Key", () -> key(e), true));
        ScreenKeyboardEvents.allowCharType(screen).register((s, e) -> !on() || guard("E1528", "Inventory Search Key", () -> character(e), true));
    }

    public static int x(Screen screen) {
        if (DataStore.searchBarHud.x >= 0) return (int) DataStore.searchBarHud.x;
        ContainerScreenAccessor a = (ContainerScreenAccessor) screen;
        return a.system22$leftPos() + a.system22$imageWidth() / 2 - Math.round(W * scale() / 2f);
    }

    public static int y(Screen screen) {
        if (DataStore.searchBarHud.y >= 0) return (int) DataStore.searchBarHud.y;
        ContainerScreenAccessor a = (ContainerScreenAccessor) screen;
        return Math.max(2, a.system22$topPos() - Math.round(H * scale()) - 4);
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
            focused = false;
            return true;
        }
        if (!text.isEmpty() && e.x() >= x(screen) + (W - 15) * scale()) set("");
        focused = true;
        cursor = text.length();
        return false;
    }

    private static boolean key(KeyEvent e) {
        if (!focused) return true;
        int k = e.key();
        if (k == InputConstants.KEY_ESCAPE || k == InputConstants.KEY_RETURN || k == InputConstants.KEY_NUMPADENTER) {
            focused = false;
            return false;
        }
        if (k == InputConstants.KEY_BACKSPACE && cursor > 0) {
            int from = e.hasControlDown() ? wordStart(cursor) : cursor - 1;
            text = text.substring(0, from) + text.substring(cursor);
            cursor = from;
            changed();
        } else if (k == InputConstants.KEY_DELETE && cursor < text.length()) {
            text = text.substring(0, cursor) + text.substring(cursor + 1);
            changed();
        } else if (k == InputConstants.KEY_LEFT) {
            cursor = Math.max(0, cursor - 1);
        } else if (k == InputConstants.KEY_RIGHT) {
            cursor = Math.min(text.length(), cursor + 1);
        } else if (k == InputConstants.KEY_HOME) {
            cursor = 0;
        } else if (k == InputConstants.KEY_END) {
            cursor = text.length();
        } else if (e.isSelectAll()) {
            set("");
        } else if (e.isPaste()) {
            String clip = Minecraft.getInstance().keyboardHandler.getClipboard();
            if (clip != null) insert(ChatFormatting.stripFormatting(clip).replaceAll("[\\r\\n\\t]", " "));
        }
        return false;
    }

    private static boolean character(CharacterEvent e) {
        if (!focused) return true;
        if (e.isAllowedChatCharacter()) insert(e.codepointAsString());
        return false;
    }

    private static int wordStart(int from) {
        int i = from;
        while (i > 0 && text.charAt(i - 1) == ' ') i--;
        while (i > 0 && text.charAt(i - 1) != ' ') i--;
        return i;
    }

    private static void insert(String s) {
        if (s == null || s.isEmpty()) return;
        int room = MAX_LEN - text.length();
        if (room <= 0) return;
        if (s.length() > room) s = s.substring(0, room);
        text = text.substring(0, cursor) + s + text.substring(cursor);
        cursor += s.length();
        changed();
    }

    public static void set(String s) {
        text = s == null ? "" : s.length() > MAX_LEN ? s.substring(0, MAX_LEN) : s;
        cursor = text.length();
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
            ItemLore lore = stack.get(DataComponents.LORE);
            if (lore != null) for (Component line : lore.lines()) sb.append('\n').append(ChatFormatting.stripFormatting(line.getString()));
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    public static void afterSlot(GuiGraphicsExtractor g, Slot slot) {
        if (terms.length == 0 || matches(slot.getItem())) return;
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
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(s, s);
        SmoothShapes.halo(g, 0, 2, W, H + 2, R, 6, 0x59000000);
        if (focus) SmoothShapes.rect(g, -1.5f, -1.5f, W + 1.5f, H + 1.5f, R + 1.5f, 0x730A84FF);
        SmoothShapes.rect(g, 0, 0, W, H, R, GLASS);
        SmoothShapes.stroke(g, 0, 0, W, H, R, 0.5f, RIM, RIM, 0.5f);

        float cy = H / 2f;
        SmoothShapes.ring(g, 7.6f, cy - 0.6f, 2.3f, 3.3f, FAINT);
        SmoothShapes.line(g, 9.9f, cy + 1.7f, 11.6f, cy + 3.4f, 1.1f, FAINT);

        int tx = 15, ty = Math.round(cy - 4);
        int right = W - 5;
        if (!value.isEmpty()) {
            right = W - 16;
            SmoothShapes.disc(g, W - 8.5f, cy, 4.2f, CLEAR);
            SmoothShapes.line(g, W - 10.2f, cy - 1.7f, W - 6.8f, cy + 1.7f, 0.9f, TEXT);
            SmoothShapes.line(g, W - 10.2f, cy + 1.7f, W - 6.8f, cy - 1.7f, 0.9f, TEXT);
        }
        String shown = answer == null ? null : "= " + answer;
        if (shown != null) {
            int aw = font.width(shown);
            g.text(font, shown, right - aw, ty, ACCENT, false);
            right -= aw + 4;
        }
        if (value.isEmpty()) {
            g.text(font, "Search", tx, ty, FAINT, false);
            if (focus && (System.currentTimeMillis() / 500) % 2 == 0) g.fill(tx, ty - 1, tx + 1, ty + 9, ACCENT);
        } else {
            int room = right - tx;
            int start = 0;
            while (start < cursor && font.width(value.substring(start, cursor)) > room) start++;
            String vis = font.plainSubstrByWidth(value.substring(start), room);
            g.text(font, vis, tx, ty, TEXT, false);
            if (focus && (System.currentTimeMillis() / 500) % 2 == 0) {
                int cx = tx + font.width(value.substring(start, Math.max(start, Math.min(cursor, start + vis.length()))));
                g.fill(cx, ty - 1, cx + 1, ty + 9, ACCENT);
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
