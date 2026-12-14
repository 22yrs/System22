package com.system22.gui.misc;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.cursor.CursorType;
import com.mojang.blaze3d.platform.cursor.CursorTypes;
import com.system22.data.DataStore;
import com.system22.feature.general.InventoryButtons;
import com.system22.feature.general.InventoryButtons.Button;
import com.system22.feature.general.InventoryButtons.Icon;
import com.system22.feature.general.InventoryButtons.Spot;
import com.system22.feature.general.ItemIcons;
import com.system22.feature.general.ItemIcons.Entry;
import com.system22.gui.settings.Model;
import com.system22.gui.ui.Icons;
import com.system22.gui.ui.TextInput;
import com.system22.gui.ui.Theme;
import com.system22.gui.ui.UiText;
import com.system22.gui.ui.UiText.Font;
import com.system22.util.CosmeticTextReplacer;
import com.system22.util.ErrorReport;
import com.system22.util.SmoothShapes;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class InventoryButtonsScreen extends Screen {

    private static final int INV_W = 176, INV_H = 166, EDGE = 24, SCENE_W = INV_W + 2 * EDGE, GAP = 44;
    private static final float PW = 292, HEAD = 34, PAD = 14, ROW = 24, BOX = PW - 2 * PAD - 2, OFF_H = 32, BASE_H = 262;
    private static final int MIN_W = 580, MIN_H = 340;
    private static final int COLS = 11, STEP = 21, SECTION = 13, GRID_H = 93, GRID_PAD = 6, PREVIEW = 4 * COLS;
    private static final float SNAP = 15, DRAG_FROM = 4;
    private static final int MAX_COMMAND = 100;
    private static final long ARM_MS = 2600;
    private static final int[] LOGO = {0xFF4AF068, 0xFF8BE9FD, 0xFFBD93F9, 0xFFFFB86C, 0xFF4AF068};
    private static final String[] TABS = {"All", "Vanilla", "SkyBlock", "NPCs"}, TITLES = {"Vanilla", "SkyBlock", "NPC Heads"};
    private static final Icon HEAD_ICON = new Icon("minecraft:player_head", "", "", "", -1, false);

    private static final int DASHES = 14;
    private static final float[] DASH_X = new float[DASHES * 4], DASH_Y = new float[DASHES * 4];

    static {
        float r = InventoryButtons.R - 0.5f, side = InventoryButtons.SIZE - 1 - 2 * r, arc = (float) Math.PI * r / 2, all = 4 * (side + arc);
        for (int i = 0; i < DASH_X.length; i++) {
            float at = all * (i / 2) / (DASHES * 2) + (i % 2 == 0 ? 0.005f : all / (DASHES * 2) - 0.005f);
            int corner = (int) (at / (side + arc));
            float in = at - corner * (side + arc), x, y;
            if (in < side) { x = r + in; y = 0; }
            else {
                double a = (in - side) / r;
                x = r + side + r * (float) Math.sin(a);
                y = r - r * (float) Math.cos(a);
            }
            float size = side + 2 * r;
            for (int n = 0; n < corner; n++) { float t = x; x = size - y; y = t; }
            DASH_X[i] = x + 0.5f;
            DASH_Y[i] = y + 0.5f;
        }
    }

    private record Hit(float x, float y, float w, float h, CursorType cursor, Runnable left, Runnable right) {
        boolean has(float mx, float my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    private record Section(String title, List<Entry> items) {}

    private final Screen parent;
    private final TextInput name = new TextInput("", 32, false), command = new TextInput("", MAX_COMMAND + 1, false), search = new TextInput("", 64, false);
    private final List<Hit> hits = new ArrayList<>(), frame = new ArrayList<>();

    private Theme T;
    private float k = 1, unit = 1, vw, vh, mx, my, dt;
    private long lastNs, armedAt;
    private boolean textInputOn, moved;
    private Spot sel, drag, hover;
    private float pressX, pressY;
    private TextInput focus, marking;
    private float markX;
    private int tab;
    private List<Section> sections = List.of();
    private List<Entry> loaded;
    private boolean waiting;
    private Entry entry;
    private Icon entryOf;
    private float scroll, scrollTo, gridH = GRID_H, barGrab = -1, barTop;

    public InventoryButtonsScreen(Screen parent) {
        super(Component.literal("Inventory Buttons"));
        this.parent = parent;
        Theme.refreshAuto();
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        super.init();
        drag = null;
        barGrab = -1;
        marking = null;
        ItemIcons.open();
        fill();
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(parent);
    }

    @Override
    public void removed() {
        commit();
        syncTextInput();
        ItemIcons.release();
        InventoryButtons.BUTTONS.replaceAll(b -> new Button(b.spot, b.name, b.command, b.icon));
        super.removed();
    }

    private void syncTextInput() {
        boolean want = focus != null;
        if (want == textInputOn) return;
        textInputOn = want;
        minecraft.onTextInputFocusChange(this, want);
    }

    private Button button() {
        return sel == null ? null : InventoryButtons.get(sel);
    }

    private static void save() {
        ErrorReport.run("E1544", "Inventory Buttons Save", DataStore::saveButtons);
    }

    private static void put(Button b) {
        InventoryButtons.BUTTONS.removeIf(o -> o.spot == b.spot);
        InventoryButtons.BUTTONS.add(b);
    }

    private void fields() {
        Button b = button();
        name.set(b == null ? "" : b.name);
        command.set(b == null || b.command.isEmpty() ? "" : "/" + b.command);
    }

    private static String clean(String s) {
        return s.replaceAll("\\p{Cs}", "").trim();
    }

    private void commit() {
        TextInput f = focus;
        focus = null;
        marking = null;
        Button b = button();
        if (b == null || f == null || f == search) return;
        String n = f == name ? clean(name.value) : b.name, c = b.command;
        if (f == command) {
            c = clean(command.value);
            if (c.startsWith("/")) c = c.substring(1).trim();
            if (c.length() > MAX_COMMAND) c = c.substring(0, MAX_COMMAND);
        }
        if (!n.equals(b.name) || !c.equals(b.command)) {
            put(new Button(b.spot, n, c, b.icon));
            save();
        }
        fields();
    }

    private void focus(TextInput in) {
        if (focus != in) commit();
        focus = in;
        in.blink = System.currentTimeMillis();
    }

    private void select(Spot s) {
        sel = s;
        fields();
    }

    private void add(Spot s) {
        put(new Button(s, "", "", HEAD_ICON));
        save();
        select(s);
        focus(command);
    }

    private void remove(Spot s) {
        InventoryButtons.BUTTONS.removeIf(b -> b.spot == s);
        save();
        if (sel == s) { focus = null; select(null); }
    }

    private void pick(Icon icon) {
        Button b = button();
        if (b == null) return;
        put(new Button(b.spot, b.name, b.command, icon));
        save();
        if (b.command.isEmpty()) focus(command);
    }

    private void drop(float x, float y) {
        Spot from = drag;
        drag = null;
        Button a = InventoryButtons.get(from);
        if (a == null) return;
        if (!moved) { select(from); return; }
        Spot to = near(x, y);
        if (to == null || to == from) return;
        Button o = InventoryButtons.get(to);
        InventoryButtons.BUTTONS.remove(a);
        put(new Button(to, a.name, a.command, a.icon));
        if (o != null) put(new Button(from, o.name, o.command, o.icon));
        save();
        select(to);
    }

    private Spot near(float x, float y) {
        Spot best = null;
        float d = SNAP * SNAP;
        for (Spot s : InventoryButtons.SPOTS.values()) {
            float dx = invX() + s.x() + 9 - x, dy = invY() + s.y() + 9 - y, at = dx * dx + dy * dy;
            if (at < d) { d = at; best = s; }
        }
        return best;
    }

    private void fill() {
        loaded = ItemIcons.list(ItemIcons.SKYBLOCK);
        waiting = ItemIcons.loading();
        String q = search.value.trim();
        List<Section> out = new ArrayList<>();
        for (int cat = 0; cat < TITLES.length; cat++) {
            if (tab != 0 && tab != cat + 1) continue;
            List<Entry> found = ItemIcons.find(cat, q);
            if (found == null) { out.add(new Section(TITLES[cat] + " | " + (waiting ? "Loading" : "Not available"), List.of())); continue; }
            if (!found.isEmpty()) out.add(new Section(TITLES[cat] + " | " + found.size(), tab == 0 && q.isEmpty() ? found.subList(0, Math.min(PREVIEW, found.size())) : found));
        }
        sections = out;
        entryOf = null;
    }

    private void refill() {
        fill();
        scroll = scrollTo = 0;
    }

    private Entry entry(Button b) {
        if (entryOf != b.icon) {
            entryOf = b.icon;
            entry = ItemIcons.of(b.icon);
        }
        return entry;
    }

    private String itemName(Button b) {
        Entry e = entry(b);
        return e != null ? e.name : !b.icon.skin().isEmpty() && b.icon.skyblock().isEmpty() ? "Player Head" : b.icon.skyblock().isEmpty() ? b.stack().getHoverName().getString()
                : Model.title(b.icon.skyblock().toLowerCase(java.util.Locale.ROOT).replace('_', ' '));
    }

    private static String spotName(Spot s) {
        int n = s.id().charAt(1) - '0' + 1;
        return switch (s.id().charAt(0)) {
            case 'M' -> "Model Column " + n;
            case 'S' -> "Shield Slot";
            case 'N' -> "Right of Shield " + n;
            case 'C' -> "Crafting " + n;
            case 'O' -> "Crafting Output";
            case 'U' -> "Top Right " + n;
            case 'D' -> "Bottom Right " + n;
            case 'T' -> "Above " + n;
            case 'L' -> "Left Side " + n;
            case 'R' -> "Right Side " + n;
            default  -> "Below " + n;
        };
    }

    private void computeScale() {
        var win = minecraft.getWindow();
        float pw = win.getWidth(), ph = win.getHeight();
        float u = Math.max(1f, Math.min(4f, (float) Math.ceil(ph / 600f)));
        while (u > 1f && (pw / u < MIN_W || ph / u < MIN_H)) u -= 1f;
        u *= Math.min(1f, Math.min(pw / MIN_W, ph / MIN_H));
        unit = u;
        UiText.setUnit(u);
        k = (float) (u / win.getGuiScale());
        vw = width / k;
        vh = height / k;
    }

    private int left() { return Math.round((vw - SCENE_W - GAP - PW) / 2f); }
    private int invX() { return left() + EDGE; }
    private int invY() { return Math.round((vh - INV_H) / 2f); }

    private boolean over(float x, float y, float w, float h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private void hit(float x, float y, float w, float h, CursorType cursor, Runnable left, Runnable right) {
        frame.add(new Hit(x, y, w, h, cursor, left, right));
    }

    private void text(GuiGraphicsExtractor g, String s, float x, float cy, int c, Font f) { UiText.drawMid(g, s, x, cy, c, f); }

    private int acc() { return T.accent(0); }

    private int itemColor(int c) {
        return c == 0xFFFFFFFF ? T.text : T.light ? Theme.mix(c, 0xFF000000, 0.38f) : c;
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        Theme t = T != null ? T : Theme.current();
        if (t.blurs()) g.blurBeforeThisStratum();
        g.fill(0, 0, width, height, t.light ? 0x1A000000 : 0x55000000);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int gmx, int gmy, float delta) {
        long now = System.nanoTime();
        dt = lastNs == 0 ? 0.016f : Math.max(0.001f, Math.min(0.05f, (now - lastNs) / 1e9f));
        lastNs = now;
        syncTextInput();
        T = Theme.current();
        computeScale();
        mx = gmx / k;
        my = gmy / k;
        if (drag != null && InventoryButtons.get(drag) == null) drag = null;
        if (loaded != ItemIcons.list(ItemIcons.SKYBLOCK) || waiting != ItemIcons.loading()) fill();

        super.extractRenderState(g, gmx, gmy, delta);
        boolean wasSuppressed = CosmeticTextReplacer.isSuppressed();
        CosmeticTextReplacer.setSuppressed(true);
        frame.clear();
        hover = null;
        var pose = g.pose();
        pose.pushMatrix();
        pose.scale(k, k);
        drawScene(g);
        drawPanel(g);
        if (drag != null && moved) drawDragged(g);
        pose.popMatrix();
        CosmeticTextReplacer.setSuppressed(wasSuppressed);
        hits.clear();
        hits.addAll(frame);

        if (hover != null) g.setComponentTooltipForNextFrame(minecraft.font, tip(InventoryButtons.get(hover)), gmx, gmy);
        if (drag != null && moved) g.requestCursor(CursorTypes.RESIZE_ALL);
        else {
            Hit h = hitAt(mx, my);
            if (h != null && h.cursor != null) g.requestCursor(h.cursor);
        }
    }

    private static List<Component> tip(Button b) {
        if (b == null) return List.of(Component.literal("Add a button").withStyle(ChatFormatting.GRAY));
        List<Component> out = new ArrayList<>();
        if (!b.name.isEmpty()) out.add(Component.literal(b.name));
        out.add(b.command.isEmpty() ? Component.literal("No command").withStyle(ChatFormatting.RED)
                : Component.literal("/" + b.command).withStyle(b.name.isEmpty() ? ChatFormatting.WHITE : ChatFormatting.GRAY));
        return out;
    }

    private void drawScene(GuiGraphicsExtractor g) {
        int x0 = invX(), y0 = invY();
        g.blit(RenderPipelines.GUI_TEXTURED, AbstractContainerScreen.INVENTORY_LOCATION, x0, y0, 0f, 0f, INV_W, INV_H, 256, 256);
        hit(x0, y0, INV_W, INV_H, null, () -> select(null), null);
        var player = minecraft.player;
        if (player != null) {
            for (Slot s : player.inventoryMenu.slots) {
                ItemStack item = s.getItem();
                if (!item.isEmpty()) {
                    g.item(item, x0 + s.x, y0 + s.y);
                    g.itemDecorations(minecraft.font, item, x0 + s.x, y0 + s.y);
                } else if (s.getNoItemIcon() != null) g.blitSprite(RenderPipelines.GUI_TEXTURED, s.getNoItemIcon(), x0 + s.x, y0 + s.y, 16, 16);
            }
            InventoryScreen.extractEntityInInventoryFollowsMouse(g, Math.round((x0 + 26) * k), Math.round((y0 + 8) * k), Math.round((x0 + 75) * k), Math.round((y0 + 78) * k),
                    Math.round(30 * k), 0.0625f, mx * k, my * k, player);
        }
        Spot to = drag != null && moved ? near(mx, my) : null;
        for (Button b : InventoryButtons.BUTTONS) if (b.spot != drag || !moved) InventoryButtons.shadow(g, x0 + b.spot.x(), y0 + b.spot.y(), 1f / unit, T);
        for (Spot s : InventoryButtons.SPOTS.values()) {
            Button b = InventoryButtons.get(s);
            float x = x0 + s.x(), y = y0 + s.y();
            boolean on = !(drag != null && moved) && over(x, y, InventoryButtons.SIZE, InventoryButtons.SIZE), target = s == to && s != drag;
            if (on) hover = s;
            if (b == null || s == drag && moved) drawEmpty(g, x, y, s.x() > 0 && s.x() < INV_W && s.y() > 0 && s.y() < INV_H, on || target);
            else {
                InventoryButtons.tile(g, x, y, 1f / unit, T, on);
                g.item(b.stack(), x0 + s.x() + 1, y0 + s.y() + 1);
                if (target || s == sel) SmoothShapes.stroke(g, x - 2.5f, y - 2.5f, x + 20.5f, y + 20.5f, InventoryButtons.R + 2.5f, 1f, acc());
            }
            if (b == null) hit(x, y, 18, 18, CursorTypes.POINTING_HAND, () -> add(s), null);
            else hit(x, y, 18, 18, CursorTypes.POINTING_HAND, () -> { drag = s; moved = false; pressX = mx; pressY = my; }, () -> remove(s));
        }
    }

    private void drawEmpty(GuiGraphicsExtractor g, float x, float y, boolean inside, boolean on) {
        int line = on ? acc() : inside ? 0x80000000 : 0x6BFFFFFF, plus = on ? acc() : inside ? 0x8C000000 : 0x9EFFFFFF;
        SmoothShapes.rect(g, x, y, x + 18, y + 18, InventoryButtons.R, on ? Theme.alpha(acc(), 0.24f) : inside ? 0x24000000 : 0x3D000000);
        if (on) SmoothShapes.stroke(g, x, y, x + 18, y + 18, InventoryButtons.R, 1f, line);
        else {
            int[] c = new int[DASH_X.length];
            for (int i = 0; i < c.length; i++) c[i] = i / 2 % 2 == 0 ? line : line & 0xFFFFFF;
            var pose = g.pose();
            pose.pushMatrix();
            pose.translate(x, y);
            SmoothShapes.polyStroke(g, DASH_X, DASH_Y, c, c.length, true, Math.max(0.001f, 1f - 1f / unit));
            pose.popMatrix();
        }
        Icons.plus(g, x + 9, y + 9, 8, plus, 1.4f);
    }

    private void drawDragged(GuiGraphicsExtractor g) {
        Button b = InventoryButtons.get(drag);
        g.nextStratum();
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(invX() + drag.x() + 9 + mx - pressX, invY() + drag.y() + 9 + my - pressY);
        pose.scale(1.15f, 1.15f);
        InventoryButtons.shadow(g, -9, -9, 1f / unit, T);
        InventoryButtons.tile(g, -9, -9, 1f / unit, T, false);
        g.item(b.stack(), -8, -8);
        pose.popMatrix();
    }

    private void drawPanel(GuiGraphicsExtractor g) {
        Button b = button();
        boolean off = !DataStore.settings.inventoryButtons;
        List<String> how = wrap("Click an empty spot around the inventory to add a button"), more = wrap("Click a button to change it | Drag one onto another spot to move it");
        float introH = 8 + 12 * (how.size() + more.size()), extra = off ? OFF_H : 0;
        gridH = Math.min(GRID_H, vh - 16 - BASE_H - extra);
        float h = b != null ? BASE_H + extra + gridH : HEAD + extra + introH + 27 + ROW + PAD;
        float px = left() + SCENE_W + GAP, py = Math.round((vh - h) / 2f), x = px + 1 + PAD, right = x + BOX;

        SmoothShapes.halo(g, px, py, px + PW, py + h, 13, 34, Theme.alpha(T.shadow, 0.55f));
        SmoothShapes.halo(g, px, py, px + PW, py + h, 13, 6, Theme.alpha(T.shadow, 0.35f));
        SmoothShapes.rect(g, px, py, px + PW, py + h, 13, T.main);
        if (T.sheen != 0) {
            SmoothShapes.gradient(g, px, py, px + PW, py + h, 13, T.sheen, T.sheen & 0x00FFFFFF, false, 0.42f);
            SmoothShapes.gradient(g, px, py, px + PW * 0.4f, py + h, 13, Theme.alpha(T.sheen, 0.45f), T.sheen & 0x00FFFFFF, true);
        }
        SmoothShapes.stroke(g, px, py, px + PW, py + h, 13, 1f, T.borderTop, T.border, 0.5f);
        hit(px, py, PW, h, null, () -> {}, null);

        float cy = py + HEAD / 2f + 1, rx = px + PW - 12;
        text(g, "Inventory Buttons", px + 12, cy, T.text, Font.SB10);
        boolean theme = over(rx - 20, cy - 10, 20, 20);
        SmoothShapes.disc(g, rx - 10, cy, 10, theme ? T.line : T.field);
        if (T.light) Icons.moon(g, rx - 10, cy, 11, theme ? T.text : T.text2); else Icons.sun(g, rx - 10, cy, 11, theme ? T.text : T.text2);
        hit(rx - 20, cy - 10, 20, 20, CursorTypes.POINTING_HAND, () -> {
            DataStore.settings.uiTheme = T.light ? Theme.MODE_DARK : Theme.MODE_LIGHT;
            DataStore.saveSettings();
        }, null);
        float donePill = pill(g, "Done", rx - 29, cy, T.text, this::onClose);
        UiText.drawMidRight(g, InventoryButtons.BUTTONS.size() + " of " + InventoryButtons.SPOTS.size(), donePill - 9, cy, T.muted, Font.R10);

        float y = py + HEAD;
        if (off) {
            SmoothShapes.rect(g, x, y, right, y + ROW, 11, T.group);
            text(g, "Inventory Buttons are off", x + 12, y + ROW / 2, T.text, Font.R10);
            pill(g, "Turn On", right - 12, y + ROW / 2, acc(), () -> {
                DataStore.settings.inventoryButtons = true;
                DataStore.saveSettings();
            });
            y += OFF_H;
        }
        if (b != null) y = drawButton(g, b, x, y, right);
        else {
            SmoothShapes.rect(g, x, y, right, y + introH, 11, T.group);
            float ly = y + 10, ty = y + introH / 2;
            SmoothShapes.conic(g, x + 26, ty, 14, LOGO);
            UiText.drawMidCentered(g, "22", x + 26, ty + 0.5f, 0xFF0B0B0B, Font.SB10);
            for (String s : how) { text(g, s, x + 50, ly, T.text, Font.R10); ly += 12; }
            for (String s : more) { text(g, s, x + 50, ly, T.muted, Font.R10); ly += 12; }
            y += introH;
        }

        text(g, "All Buttons", x + 4, y + 16, T.text, Font.R10);
        y += 27;
        SmoothShapes.rect(g, x, y, right, y + ROW, 11, T.group);
        text(g, "Remove All Buttons", x + 12, y + ROW / 2, T.text, Font.R10);
        boolean armed = System.currentTimeMillis() - armedAt < ARM_MS, none = InventoryButtons.BUTTONS.isEmpty();
        pill(g, armed ? "Click Again" : "Clear", right - 12, y + ROW / 2, none ? T.faint : armed ? T.red : T.text, none ? null : () -> {
            if (!armed) { armedAt = System.currentTimeMillis(); return; }
            armedAt = 0;
            InventoryButtons.BUTTONS.clear();
            select(null);
            save();
        });
    }

    private float drawButton(GuiGraphicsExtractor g, Button b, float x, float y, float right) {
        SmoothShapes.rect(g, x, y, right, y + 30, 9, T.group);
        SmoothShapes.rect(g, x + 6, y + 5, x + 26, y + 25, 6, T.field);
        g.item(b.stack(), Math.round(x) + 8, Math.round(y) + 7);
        float textRight = pill(g, "Remove", right - 8, y + 15, T.red, () -> remove(b.spot)) - 8;
        Entry e = entry(b);
        String shown = focus == name ? name.value.trim() : b.name, run = focus == command ? command.value.trim() : b.command.isEmpty() ? "" : "/" + b.command;
        text(g, UiText.ellipsize(shown.isEmpty() ? itemName(b) : shown, textRight - x - 34, Font.SB10), x + 34, y + 10, shown.isEmpty() && e != null ? itemColor(e.color) : T.text, Font.SB10);
        text(g, UiText.ellipsize(spotName(b.spot) + " | " + (run.isEmpty() ? "No command yet" : run), textRight - x - 34, Font.R10), x + 34, y + 21, T.muted, Font.R10);
        y += 38;

        SmoothShapes.rect(g, x, y, right, y + 2 * ROW, 11, T.group);
        text(g, "Name", x + 12, y + ROW / 2, T.text, Font.R10);
        field(g, name, right - 170, y + 3, 158, "Pets");
        SmoothShapes.rect(g, x + 12, y + ROW, right - 12, y + ROW + 1, 0, T.sep);
        text(g, "Command", x + 12, y + ROW * 1.5f, T.text, Font.R10);
        field(g, command, right - 170, y + ROW + 3, 158, "/pets");
        y += 2 * ROW;

        text(g, "Icon", x + 4, y + 19, T.text, Font.R10);
        drawTabs(g, right, y + 19);
        y += 33;

        SmoothShapes.rect(g, x, y, right, y + ROW + gridH + 18, 11, T.group);
        field(g, search, x + 12, y + 3, BOX - 24, "Search items");
        y += ROW;
        SmoothShapes.rect(g, x + 12, y, right - 12, y + 1, 0, T.sep);
        Entry on = drawGrid(g, b, x + 12, y + 1, right);
        y += gridH;
        Entry show = on != null ? on : e;
        String label = show != null ? show.name : itemName(b);
        label = UiText.ellipsize(label, BOX - 90, Font.R10);
        text(g, label, x + 12, y + 7, show != null ? itemColor(show.color) : T.text, Font.R10);
        if (tab == 0 && show != null) text(g, TITLES[show.cat], x + 18 + UiText.width(label, Font.R10), y + 7, T.faint, Font.R10);
        return y + 18;
    }

    private void drawTabs(GuiGraphicsExtractor g, float right, float cy) {
        float w = 2 + TABS.length - 1;
        for (String t : TABS) w += UiText.width(t, Font.R10) - 1 + 14;
        float x = right - w;
        SmoothShapes.rect(g, x, cy - 9, right, cy + 9, 7, T.field);
        x++;
        for (int i = 0; i < TABS.length; i++) {
            int at = i;
            float tw = UiText.width(TABS[i], Font.R10) - 1 + 14;
            boolean on = tab == i;
            if (on) SmoothShapes.rect(g, x, cy - 8, x + tw, cy + 8, 6, acc());
            text(g, TABS[i], x + 7, cy, on ? T.onAccent : over(x, cy - 8, tw, 16) ? T.text : T.text2, Font.R10);
            hit(x, cy - 9, tw + 1, 18, CursorTypes.POINTING_HAND, () -> {
                tab = at;
                ItemIcons.open();
                refill();
            }, null);
            x += tw + 1;
        }
    }

    private float pill(GuiGraphicsExtractor g, String label, float right, float cy, int color, Runnable click) {
        float w = UiText.width(label, Font.R10) - 1 + 20, x = right - w;
        boolean on = click != null && over(x, cy - 9, w, 18);
        SmoothShapes.rect(g, x, cy - 9, right, cy + 9, 9, on ? T.line : T.field);
        text(g, label, x + 10, cy, color, Font.R10);
        if (click != null) hit(x, cy - 9, w, 18, CursorTypes.POINTING_HAND, click, null);
        return x;
    }

    private void field(GuiGraphicsExtractor g, TextInput in, float x, float y, float w, String hint) {
        boolean on = focus == in;
        float h = 18, cy = y + h / 2, tx = x + 8, tw = w - 16;
        SmoothShapes.rect(g, x, y, x + w, y + h, 7, T.field);
        if (on) SmoothShapes.stroke(g, x - 1.5f, y - 1.5f, x + w + 1.5f, y + h + 1.5f, 8.5f, 1.5f, Theme.alpha(acc(), 0.75f));
        String v = in.value;
        float caret = UiText.width(v.substring(0, in.cursor), Font.R10);
        if (!on) in.scroll = 0;
        else if (caret - in.scroll > tw - 2) in.scroll = caret - tw + 2;
        else if (caret < in.scroll) in.scroll = caret;
        float bx = tx - in.scroll;
        g.enableScissor(Math.round(tx - 1), Math.round(y), Math.round(tx + tw + 1), Math.round(y + h));
        if (v.isEmpty()) text(g, hint, tx, cy, T.faint, Font.R10);
        if (on && in.hasSel()) SmoothShapes.rect(g, bx + UiText.width(v.substring(0, in.selStart()), Font.R10), cy - 6,
                bx + UiText.width(v.substring(0, in.selEnd()), Font.R10), cy + 6, 1, Theme.alpha(acc(), 0.35f));
        text(g, on ? v : UiText.ellipsize(v, tw, Font.R10), bx, cy, T.text, Font.R10);
        if (on && (System.currentTimeMillis() - in.blink) % 1000 < 530) SmoothShapes.rect(g, bx + caret, cy - 6, bx + caret + 1, cy + 6, 0, acc());
        g.disableScissor();
        hit(x, y, w, h, CursorTypes.IBEAM, () -> {
            boolean again = focus == in;
            focus(in);
            in.clickTo(in.indexAt(in.value, mx - bx, Font.R10), again && minecraft.hasShiftDown());
            marking = in;
            markX = bx;
        }, in != search ? null : () -> {
            search.set("");
            refill();
        });
    }

    private float contentH() {
        float h = 2 * GRID_PAD - 3;
        for (Section s : sections) h += SECTION + rows(s) * STEP;
        return h;
    }

    private static int rows(Section s) {
        return (s.items.size() + COLS - 1) / COLS;
    }

    private Entry drawGrid(GuiGraphicsExtractor g, Button b, float x, float y, float right) {
        float h = gridH - 1, max = Math.max(0, contentH() - h);
        scrollTo = Math.max(0, Math.min(max, scrollTo));
        scroll = Math.abs(scrollTo - scroll) < 0.5f ? scrollTo : scroll + (scrollTo - scroll) * (1f - (float) Math.exp(-22f * dt));
        float at = Math.round((GRID_PAD - scroll) * unit) / unit;
        boolean inGrid = over(x, y, right - x, h);
        Entry on = null;
        g.enableScissor(Math.round(x - 1), Math.round(y), Math.round(right), Math.round(y + h));
        for (Section s : sections) {
            if (at > -SECTION && at < h) text(g, s.title, x, y + at + 5, T.faint, Font.R10);
            at += SECTION;
            for (int row = Math.max(0, (int) Math.floor(-at / STEP)), n = rows(s); row < n && at + row * STEP < h; row++) {
                for (int i = row * COLS; i < Math.min(s.items.size(), (row + 1) * COLS); i++) {
                    Entry e = s.items.get(i);
                    float cx = x + i % COLS * STEP, cy = y + at + row * STEP;
                    boolean over = inGrid && barGrab < 0 && over(cx, cy, 18, 18), picked = ItemIcons.same(e.icon, b.icon);
                    if (over) on = e;
                    SmoothShapes.rect(g, cx, cy, cx + 18, cy + 18, 5, picked ? Theme.alpha(acc(), 0.24f) : over ? T.hover : T.field);
                    if (picked || over) SmoothShapes.stroke(g, cx, cy, cx + 18, cy + 18, 5, 1f, picked ? acc() : T.line);
                    var pose = g.pose();
                    pose.pushMatrix();
                    pose.translate(cx + 1, cy + 1);
                    g.item(e.stack(), 0, 0);
                    pose.popMatrix();
                    if (over) hit(cx, cy, 18, 18, CursorTypes.POINTING_HAND, () -> pick(e.icon), null);
                }
            }
            at += rows(s) * STEP;
        }
        if (sections.isEmpty()) text(g, "No items match", x, y + GRID_PAD + 5, T.faint, Font.R10);
        g.disableScissor();
        if (max <= 0) return on;
        float track = h - 8, thumb = Math.max(14, track * h / (max + h)), ty = y + 4 + (track - thumb) * scroll / max;
        barTop = y + 4;
        boolean bar = barGrab >= 0 || over(right - 9, y, 9, h);
        SmoothShapes.rect(g, right - 6, ty, right - 3, ty + thumb, 1.5f, bar ? T.muted : T.line);
        hit(right - 9, y, 9, h, CursorTypes.POINTING_HAND, () -> {
            barGrab = my >= ty && my < ty + thumb ? my - ty : thumb / 2;
            dragBar();
        }, null);
        return on;
    }

    private void dragBar() {
        float h = gridH - 1, max = Math.max(0, contentH() - h), track = h - 8, thumb = Math.max(14, track * h / (max + h));
        scroll = scrollTo = Math.max(0, Math.min(max, (my - barGrab - barTop) / (track - thumb) * max));
    }

    private static List<String> wrap(String s) {
        List<String> out = new ArrayList<>();
        for (int[] ln : TextInput.wrap(s, BOX - 62, Font.R10)) out.add(s.substring(ln[0], ln[1]).strip());
        return out;
    }

    private Hit hitAt(float x, float y) {
        for (int i = hits.size() - 1; i >= 0; i--) if (hits.get(i).has(x, y)) return hits.get(i);
        return null;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean dbl) {
        mx = (float) event.x() / k;
        my = (float) event.y() / k;
        if (drag != null) return true;
        Hit h = hitAt(mx, my);
        boolean right = event.button() == InputConstants.MOUSE_BUTTON_RIGHT;
        if (!right && event.button() != InputConstants.MOUSE_BUTTON_LEFT) return true;
        Runnable run = h == null ? null : right ? h.right : h.left;
        TextInput was = focus;
        if (h == null || h.cursor != CursorTypes.IBEAM) commit();
        long armed = armedAt;
        if (run != null) run.run();
        if (armed == armedAt) armedAt = 0;
        if (dbl && !right && focus != null && focus == was && marking == focus) {
            focus.selectWord(focus.cursor);
            marking = null;
        }
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        mx = (float) event.x() / k;
        my = (float) event.y() / k;
        if (barGrab >= 0) dragBar();
        else if (marking != null && marking == focus) marking.clickTo(marking.indexAt(marking.value, mx - markX, Font.R10), true);
        else if (drag != null && Math.hypot(mx - pressX, my - pressY) >= DRAG_FROM) moved = true;
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return true;
        barGrab = -1;
        marking = null;
        if (drag != null) drop((float) event.x() / k, (float) event.y() / k);
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double sx, double sy) {
        if (button() != null && barGrab < 0) scrollTo -= (float) sy * STEP * 2;
        return true;
    }

    @Override
    public boolean keyPressed(KeyEvent e) {
        int key = e.key();
        boolean esc = key == InputConstants.KEY_ESCAPE;
        if (drag != null) {
            if (esc) drag = null;
            return true;
        }
        if (focus != null) {
            if (esc) {
                if (focus == search) { search.set(""); refill(); }
                focus = null;
                marking = null;
                fields();
            } else if (focus.keyPressed(e)) {
                if (focus == search) refill();
            } else if (key == InputConstants.KEY_TAB && focus != search) focus(focus == name ? command : name);
            else if (key == InputConstants.KEY_RETURN || key == InputConstants.KEY_NUMPADENTER || key == InputConstants.KEY_TAB) commit();
            return true;
        }
        if (esc && sel != null) select(null);
        else if (esc || key == InputConstants.KEY_E) onClose();
        else if (sel != null && (key == InputConstants.KEY_DELETE || key == InputConstants.KEY_BACKSPACE)) remove(sel);
        return true;
    }

    @Override
    public boolean charTyped(CharacterEvent e) {
        if (focus == null || !focus.charTyped(e)) return false;
        if (focus == search) refill();
        return true;
    }
}
