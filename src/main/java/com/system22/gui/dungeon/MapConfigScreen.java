package com.system22.gui.dungeon;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.MapImageLoader;
import com.system22.gui.ColorPickerScreen;
import com.system22.gui.HudEditScreen;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.DoubleConsumer;
import java.util.function.DoubleSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public class MapConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;

    private static final int ACC        = 0xFF8BE9FD;
    private static final int ACC_KEY    = 0xFF4AF068;
    private static final int SEC_COLOR  = 0xFF2E2E2E;

    private static final int W       = 540;
    private static final int TITLE_H = 22;
    private static final int PAD     = 10;
    private static final int ROW_H   = 22;
    private static final int SEC_H   = 16;
    private static final int LABEL_X = 18;
    private static final int VAL_X   = 330;
    private static final int VAL_W   = 190;
    private static final int BTN_H   = 16;
    private static final int MAX_BODY_H = 320;

    private static final int DD_W   = 150;
    private static final int DD_H   = 14;
    private static final int OPT_H  = 14;
    private static final int DD_MAX_VIS = 8;

    private final Screen parent;
    private int px, py, panelH, bodyH, bodyY;
    private int scroll = 0;
    private final List<Row> rows = new ArrayList<>();
    private Row draggingSlider = null;

    private Row openDropdown = null;
    private boolean ddDrawnThisFrame = false;
    private int ddBoxX, ddBoxY, ddScroll;

    public MapConfigScreen(Screen parent) {
        super(Component.literal("Dungeon Map"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        rows.clear();

        rows.add(Row.section("general"));
        rows.add(Row.toggle("Map Enabled",
                () -> DataStore.settings.mapEnabled, v -> DataStore.settings.mapEnabled = v, null));
        rows.add(Row.toggle("Legit Mode",
                () -> DataStore.settings.mapLegitMode, v -> DataStore.settings.mapLegitMode = v, null));
        rows.add(Row.toggle("Legit Insight",
                () -> DataStore.settings.mapInsightLegit, v -> DataStore.settings.mapInsightLegit = v, null));
        rows.add(Row.color("Background Color",
                () -> DataStore.settings.mapBackgroundColor, v -> DataStore.settings.mapBackgroundColor = v,
                0x46000000, null));
        rows.add(Row.slider("Background Size",
                () -> DataStore.settings.mapBackgroundSize, v -> DataStore.settings.mapBackgroundSize = (float) v,
                0, 100, 1, null));

        rows.add(Row.section("background image"));
        rows.add(Row.action("Open Images Folder", () -> {
            imageNamesCache = null;
            MapImageLoader.rescan();
            Util.getPlatform().openPath(MapImageLoader.getImagesPath());
        }, null));
        rows.add(Row.dropdown("Image",
                () -> imageIndex(), i -> DataStore.settings.mapImageSelection = imageNames().get(i),
                this::imageNames, null));
        rows.add(Row.slider("Image Alpha",
                () -> DataStore.settings.mapImageAlpha, v -> DataStore.settings.mapImageAlpha = (int) Math.round(v),
                0, 255, 5, null));

        rows.add(Row.section("text"));
        rows.add(Row.slider("Text Scaling",
                () -> DataStore.settings.mapTextScaling, v -> DataStore.settings.mapTextScaling = (float) v,
                0, 1.5, 0.05, null));
        rows.add(Row.toggle("Center Text",
                () -> DataStore.settings.mapTextCenter, v -> DataStore.settings.mapTextCenter = v, null));
        rows.add(Row.toggle("Ugly Question Marks",
                () -> DataStore.settings.mapUglyQuestionMarks, v -> DataStore.settings.mapUglyQuestionMarks = v, null));

        rows.add(Row.section("player heads"));
        rows.add(Row.color("Outline Color",
                () -> DataStore.settings.mapPlayerHeadBackground, v -> DataStore.settings.mapPlayerHeadBackground = v,
                0xB2000000, null));
        rows.add(Row.color("Own Outline Color",
                () -> DataStore.settings.mapPlayerHeadOwnBackground, v -> DataStore.settings.mapPlayerHeadOwnBackground = v,
                0xB2FF0000, null));
        rows.add(Row.slider("Outline Size",
                () -> DataStore.settings.mapPlayerHeadBackgroundSize, v -> DataStore.settings.mapPlayerHeadBackgroundSize = (int) Math.round(v),
                0, 5, 1, null));
        rows.add(Row.toggle("Draw Own Head Last",
                () -> DataStore.settings.mapPlayerHeadDrawOwnLast, v -> DataStore.settings.mapPlayerHeadDrawOwnLast = v, null));
        rows.add(Row.toggle("Ugly Player Pointer",
                () -> DataStore.settings.mapPlayerUglyPointer, v -> DataStore.settings.mapPlayerUglyPointer = v, null));
        rows.add(Row.slider("Player Name Scaling",
                () -> DataStore.settings.mapPlayerNamesScaling, v -> DataStore.settings.mapPlayerNamesScaling = (float) v,
                0, 1.5, 0.05, null));
        rows.add(Row.color("Player Name Color",
                () -> DataStore.settings.mapPlayerNameColor, v -> DataStore.settings.mapPlayerNameColor = v,
                0xFF464646, null));

        rows.add(Row.section("rooms"));
        rows.add(Row.toggle("Render Prince Crown",
                () -> DataStore.settings.mapRoomAdditionsPrince, v -> DataStore.settings.mapRoomAdditionsPrince = v, null));
        rows.add(Row.toggle("Render Mimic Room Color",
                () -> DataStore.settings.mapRoomAdditionsMimic, v -> DataStore.settings.mapRoomAdditionsMimic = v, null));
        rows.add(Row.toggle("Mimic Room on Insight",
                () -> DataStore.settings.mapMimicOnInsight, v -> DataStore.settings.mapMimicOnInsight = v,
                () -> !DataStore.settings.mapInsightLegit));
        rows.add(Row.slider("Darken Multiplier",
                () -> DataStore.settings.mapDarkenMultiplier, v -> DataStore.settings.mapDarkenMultiplier = (float) v,
                0, 1, 0.05, null));
        rows.add(Row.color("Unopened Room",   () -> DataStore.settings.mapUnopenedRoomColor, v -> DataStore.settings.mapUnopenedRoomColor = v, 0xFF1E1E1E, null));
        rows.add(Row.color("Blood Room",      () -> DataStore.settings.mapBloodRoomColor,    v -> DataStore.settings.mapBloodRoomColor = v,    0xFFFF0000, null));
        rows.add(Row.color("Normal Room",     () -> DataStore.settings.mapNormalRoomColor,   v -> DataStore.settings.mapNormalRoomColor = v,   0xFF6B3A11, null));
        rows.add(Row.color("Puzzle Room",     () -> DataStore.settings.mapPuzzleRoomColor,   v -> DataStore.settings.mapPuzzleRoomColor = v,   0xFF750085, null));
        rows.add(Row.color("Champion Room",   () -> DataStore.settings.mapChampionRoomColor, v -> DataStore.settings.mapChampionRoomColor = v, 0xFFFEDF00, null));
        rows.add(Row.color("Trap Room",       () -> DataStore.settings.mapTrapRoomColor,     v -> DataStore.settings.mapTrapRoomColor = v,     0xFFD87F33, null));
        rows.add(Row.color("Entrance Room",   () -> DataStore.settings.mapEntranceRoomColor, v -> DataStore.settings.mapEntranceRoomColor = v, 0xFF148500, null));
        rows.add(Row.color("Fairy Room",      () -> DataStore.settings.mapFairyRoomColor,    v -> DataStore.settings.mapFairyRoomColor = v,    0xFFF4138B, null));
        rows.add(Row.color("Rare Room",       () -> DataStore.settings.mapRareRoomColor,     v -> DataStore.settings.mapRareRoomColor = v,     0xFFFFCB59, null));
        rows.add(Row.color("Mimic Room",      () -> DataStore.settings.mapMimicRoomColor,    v -> DataStore.settings.mapMimicRoomColor = v,    0xFFBA4234, null));

        rows.add(Row.section("doors (map)"));
        rows.add(Row.slider("Door Thickness",
                () -> DataStore.settings.mapDoorThickness, v -> DataStore.settings.mapDoorThickness = (float) v,
                0, 10, 1, null));
        rows.add(Row.toggle("Single Color Door",
                () -> DataStore.settings.mapDoorGay, v -> DataStore.settings.mapDoorGay = v, null));
        rows.add(Row.color("Unopened Door",   () -> DataStore.settings.mapUnopenedDoorColor, v -> DataStore.settings.mapUnopenedDoorColor = v, 0xFF1E1E1E, null));
        rows.add(Row.color("Blood Door",      () -> DataStore.settings.mapBloodDoorColor,    v -> DataStore.settings.mapBloodDoorColor = v,    0xFFFF0000, null));
        rows.add(Row.color("Wither Door",     () -> DataStore.settings.mapWitherDoorColor,   v -> DataStore.settings.mapWitherDoorColor = v,   0xFF000000, null));
        rows.add(Row.color("Normal Door",     () -> DataStore.settings.mapNormalDoorColor,   v -> DataStore.settings.mapNormalDoorColor = v,   0xFF6B3A11, null));
        rows.add(Row.color("Puzzle Door",     () -> DataStore.settings.mapPuzzleDoorColor,   v -> DataStore.settings.mapPuzzleDoorColor = v,   0xFF750085, null));
        rows.add(Row.color("Champion Door",   () -> DataStore.settings.mapChampionDoorColor, v -> DataStore.settings.mapChampionDoorColor = v, 0xFFFEDF00, null));
        rows.add(Row.color("Trap Door",       () -> DataStore.settings.mapTrapDoorColor,     v -> DataStore.settings.mapTrapDoorColor = v,     0xFFD87F33, null));
        rows.add(Row.color("Entrance Door",   () -> DataStore.settings.mapEntranceDoorColor, v -> DataStore.settings.mapEntranceDoorColor = v, 0xFF148500, null));
        rows.add(Row.color("Fairy Door",      () -> DataStore.settings.mapFairyDoorColor,    v -> DataStore.settings.mapFairyDoorColor = v,    0xFFF4138B, null));
        rows.add(Row.color("Rare Door",       () -> DataStore.settings.mapRareDoorColor,     v -> DataStore.settings.mapRareDoorColor = v,     0xFFFFCB59, null));

    }

    private List<String> imageNamesCache;

    private List<String> imageNames() {
        if (imageNamesCache == null) {
            List<String> names = MapImageLoader.getImageNames();
            imageNamesCache = names.isEmpty() ? List.of(MapImageLoader.NO_IMAGE) : names;
        }
        return imageNamesCache;
    }

    private int imageIndex() {
        String sel = DataStore.settings.mapImageSelection;
        List<String> names = imageNames();
        if (sel == null || sel.isEmpty()) return 0;
        int idx = names.indexOf(sel);
        return idx < 0 ? 0 : idx;
    }

    private final List<Row> visibleCache = new ArrayList<>();

    private List<Row> visibleRows() {
        int n = 0;
        boolean same = true;
        for (Row r : rows) {
            if (r.visible != null && !r.visible.getAsBoolean()) continue;
            if (n >= visibleCache.size() || visibleCache.get(n) != r) { same = false; break; }
            n++;
        }
        if (same && n == visibleCache.size()) return visibleCache;
        visibleCache.clear();
        for (Row r : rows) if (r.visible == null || r.visible.getAsBoolean()) visibleCache.add(r);
        return visibleCache;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override protected void init() { imageNamesCache = null; recomputeLayout(); }

    private void recomputeLayout() {
        int contentH = 0;
        for (Row r : visibleRows()) contentH += r.type == Row.Type.SECTION ? SEC_H : ROW_H;
        bodyH = Math.min(MAX_BODY_H, contentH);
        panelH = TITLE_H + PAD + bodyH + PAD + BTN_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
        bodyY = py + TITLE_H + PAD;
        int maxScroll = Math.max(0, contentH - bodyH);
        scroll = Math.max(0, Math.min(maxScroll, scroll));
    }

    private final OpenAnim openAnim = new OpenAnim();

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        recomputeLayout();
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        g.text(font, "// Dungeon Map", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        int bodyBottom = bodyY + bodyH;
        ddDrawnThisFrame = false;
        g.enableScissor(px + 1, bodyY, px + W - 1, bodyBottom);
        List<Row> v = visibleRows();
        int ry = bodyY - scroll;
        for (Row r : v) {
            int rh = r.type == Row.Type.SECTION ? SEC_H : ROW_H;
            if (ry + rh > bodyY && ry < bodyBottom) drawRow(g, r, ry, mx, my, bodyBottom);
            ry += rh;
        }
        g.disableScissor();

        if (openDropdown != null && ddDrawnThisFrame) drawDropdownPopup(g, openDropdown, mx, my);
        else openDropdown = null;

        int contentH = 0;
        for (Row r : v) contentH += r.type == Row.Type.SECTION ? SEC_H : ROW_H;
        int maxScroll = Math.max(0, contentH - bodyH);
        if (maxScroll > 0) {
            int trX = px + W - 3;
            int thH = Math.max(12, bodyH * bodyH / contentH);
            int thY = bodyY + (bodyH - thH) * scroll / maxScroll;
            g.fill(trX, bodyY, trX + 2, bodyBottom, 0xFF1A1A1A);
            g.fill(trX, thY, trX + 2, thY + thH, 0xFF333333);
        }

        int doneY = py + panelH - PAD - BTN_H;
        int hudY  = doneY - PAD - BTN_H;
        GuiUtil.drawButton(g, font, px + PAD, hudY,  W - 2 * PAD, BTN_H, "HUD Editor", mx, my, ACC, C_BORDER, C_VAL_ON);
        GuiUtil.drawButton(g, font, px + PAD, doneY, W - 2 * PAD, BTN_H, "Done",       mx, my, ACC, C_BORDER, C_VAL_ON);
        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    private void drawRow(GuiGraphicsExtractor g, Row r, int ry, int mx, int my, int bodyBottom) {
        if (r.type == Row.Type.SECTION) {
            int ty = ry + (SEC_H - 8) / 2;
            String lbl = "// " + r.label;
            g.text(font, lbl, px + 8, ty, SEC_COLOR, false);
            int lx = px + 8 + font.width(lbl) + 4;
            g.fill(lx, ty + 3, px + W - 8, ty + 4, 0xFF141414);
            return;
        }
        int textY = ry + (ROW_H - 8) / 2;
        boolean rowHov = mx >= px + 2 && mx < px + W - 4 && my >= Math.max(ry, bodyY) && my < Math.min(ry + ROW_H, bodyBottom);
        if (rowHov) g.fill(px + 2, ry, px + W - 4, ry + ROW_H, 0xFF111111);

        g.text(font, "*",     px + PAD,     textY, ACC,     false);
        g.text(font, r.label, px + LABEL_X, textY, ACC_KEY, false);

        switch (r.type) {
            case TOGGLE -> {
                boolean on = r.getBool.getAsBoolean();
                String s = on ? "ON" : "OFF";
                int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                g.text(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
            }
            case COLOR -> {
                int argb = r.getInt.getAsInt();
                int sw = 56, sh = 10;
                int sx = px + VAL_X + (VAL_W - sw) / 2;
                int sy = ry + (ROW_H - sh) / 2;
                GuiUtil.drawCheckerboard(g, sx, sy, sw, sh);
                g.fill(sx, sy, sx + sw, sy + sh, argb);
                boolean hov = mx >= sx - 4 && mx < sx + sw + 4 && my >= ry && my < ry + ROW_H;
                g.outline(sx - 1, sy - 1, sw + 2, sh + 2, hov ? ACC : C_BORDER);
            }
            case SLIDER -> {
                double frac = (r.getDouble.getAsDouble() - r.min) / (r.max - r.min);
                frac = Math.max(0, Math.min(1, frac));
                int tw = 120, th = 4;
                int tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
                int ty = ry + (ROW_H - th) / 2;
                g.fill(tx, ty, tx + tw, ty + th, 0xFF2A2A2A);
                int hx = tx + (int) (tw * frac);
                g.fill(tx, ty, hx, ty + th, ACC);
                g.fill(hx - 2, ty - 3, hx + 3, ty + th + 3, ACC);
                String txt = fmt(r.getDouble.getAsDouble(), r.step);
                g.text(font, txt, tx + tw + 6, textY, C_VAL_ON, false);
            }
            case DROPDOWN -> {
                List<String> opts = r.options.get();
                int idx = Math.max(0, Math.min(opts.size() - 1, r.getInt.getAsInt()));
                String s = opts.isEmpty() ? "-" : opts.get(idx);
                int boxX = px + VAL_X + (VAL_W - DD_W) / 2;
                int boxY = ry + (ROW_H - DD_H) / 2;
                boolean open = openDropdown == r;
                boolean hov = mx >= boxX && mx < boxX + DD_W && my >= Math.max(boxY, bodyY) && my < Math.min(boxY + DD_H, bodyBottom);
                g.fill(boxX, boxY, boxX + DD_W, boxY + DD_H, 0xFF111111);
                g.outline(boxX, boxY, DD_W, DD_H, (hov || open) ? ACC : C_BORDER);
                g.text(font, s, boxX + 6, boxY + (DD_H - 8) / 2, (hov || open) ? ACC : C_VAL_ON, false);
                drawCaret(g, boxX + DD_W - 9, boxY + DD_H / 2 - 1, (hov || open) ? ACC : C_VAL_ON);
                if (open) { ddDrawnThisFrame = true; ddBoxX = boxX; ddBoxY = boxY; }
            }
            case ACTION -> {
                String s = "Open";
                int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                boolean hov = mx >= px + VAL_X && mx < px + VAL_X + VAL_W && my >= ry && my < ry + ROW_H;
                g.text(font, s, sx, textY, hov ? ACC : C_VAL_ON, false);
            }
            default -> {}
        }
    }

    private static String fmt(double v, double step) {
        if (step >= 1) return String.valueOf((int) Math.round(v));
        return String.format(Locale.US, "%.2f", v);
    }

    private void drawDropdownPopup(GuiGraphicsExtractor g, Row r, int mx, int my) {
        List<String> opts = r.options.get();
        int n = opts.size();
        int vis = Math.min(DD_MAX_VIS, n);
        int maxScroll = Math.max(0, n - vis);
        ddScroll = Math.max(0, Math.min(maxScroll, ddScroll));
        int cur = Math.max(0, Math.min(n - 1, r.getInt.getAsInt()));
        int popX = ddBoxX, popY = ddBoxY + DD_H, popH = OPT_H * vis;
        g.fill(popX - 1, popY - 1, popX + DD_W + 1, popY + popH + 1, C_BORDER);
        g.fill(popX, popY, popX + DD_W, popY + popH, 0xFF0D0D0D);
        for (int i = 0; i < vis; i++) {
            int idx = i + ddScroll;
            int oy = popY + i * OPT_H;
            boolean ohov = mx >= popX && mx < popX + DD_W && my >= oy && my < oy + OPT_H;
            if (ohov) g.fill(popX, oy, popX + DD_W, oy + OPT_H, 0xFF1A1A1A);
            int col = (idx == cur) ? ACC : (ohov ? C_VAL_ON : 0xFF9A9A9A);
            g.text(font, opts.get(idx), popX + 6, oy + (OPT_H - 8) / 2, col, false);
        }
        if (maxScroll > 0) {
            int trX = popX + DD_W - 2;
            int thH = Math.max(8, popH * vis / n);
            int thY = popY + (popH - thH) * ddScroll / maxScroll;
            g.fill(trX, popY, trX + 2, popY + popH, 0xFF1A1A1A);
            g.fill(trX, thY, trX + 2, thY + thH, 0xFF333333);
        }
    }

    private static void drawCaret(GuiGraphicsExtractor g, int x, int y, int color) {
        g.fill(x, y, x + 5, y + 1, color);
        g.fill(x + 1, y + 1, x + 4, y + 2, color);
        g.fill(x + 2, y + 2, x + 3, y + 3, color);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() != 0 && event.button() != 1) return super.mouseClicked(event, isDoubleClick);

        if (openDropdown != null) {
            List<String> opts = openDropdown.options.get();
            int vis = Math.min(DD_MAX_VIS, opts.size());
            int popX = ddBoxX, popY = ddBoxY + DD_H, popH = OPT_H * vis;
            if (mx >= popX && mx < popX + DD_W && my >= popY && my < popY + popH) {
                int idx = (my - popY) / OPT_H + ddScroll;
                if (idx >= 0 && idx < opts.size()) {
                    openDropdown.setInt.accept(idx);
                    DataStore.saveSettings();
                    recomputeLayout();
                }
            }
            openDropdown = null;
            return true;
        }

        if (event.button() == 0) {
            int dyc = py + TITLE_H / 2;
            if (my >= dyc - 4 && my <= dyc + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }
            int doneY = py + panelH - PAD - BTN_H;
            int hudY  = doneY - PAD - BTN_H;
            if (mx >= px + PAD && mx < px + W - PAD) {
                if (my >= hudY  && my < hudY  + BTN_H) { Minecraft.getInstance().setScreen(new HudEditScreen(this)); return true; }
                if (my >= doneY && my < doneY + BTN_H) { onClose(); return true; }
            }
            if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }
        }

        int bodyBottom = bodyY + bodyH;
        if (my < bodyY || my >= bodyBottom) return super.mouseClicked(event, isDoubleClick);

        List<Row> v = visibleRows();
        int ry = bodyY - scroll;
        for (Row r : v) {
            int rh = r.type == Row.Type.SECTION ? SEC_H : ROW_H;
            if (r.type != Row.Type.SECTION && my >= ry && my < ry + rh && my >= bodyY && my < bodyBottom) {
                handleRowClick(r, mx, ry, event.button());
                return true;
            }
            ry += rh;
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    private void handleRowClick(Row r, int mx, int ry, int button) {
        switch (r.type) {
            case TOGGLE -> {
                if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                    r.setBool.accept(!r.getBool.getAsBoolean());
                    DataStore.saveSettings();
                }
            }
            case COLOR -> {
                int sw = 56;
                int sx = px + VAL_X + (VAL_W - sw) / 2;
                if (mx >= sx - 6 && mx < sx + sw + 6) {
                    Minecraft.getInstance().setScreen(new ColorPickerScreen(
                            this, r.label, r.getInt, r.setInt, r.defaultColor, false));
                }
            }
            case SLIDER -> {
                int tw = 120;
                int tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
                if (mx >= tx - 4 && mx < tx + tw + 4) {
                    draggingSlider = r;
                    updateSlider(r, mx, tx, tw);
                    DataStore.saveSettings();
                }
            }
            case DROPDOWN -> {
                int boxX = px + VAL_X + (VAL_W - DD_W) / 2;
                if (mx >= boxX && mx < boxX + DD_W) { openDropdown = r; ddScroll = 0; imageNamesCache = null; }
            }
            case ACTION -> {
                if (r.onClick != null) r.onClick.run();
            }
            default -> {}
        }
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double deltaX, double deltaY) {
        if (draggingSlider != null && event.button() == 0) {
            int tw = 120;
            int tx = px + VAL_X + (VAL_W - tw) / 2 - 18;
            updateSlider(draggingSlider, (int) event.x(), tx, tw);
            return true;
        }
        return super.mouseDragged(event, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (draggingSlider != null && event.button() == 0) {
            DataStore.saveSettings();
            draggingSlider = null;
            return true;
        }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (openDropdown != null) { ddScroll -= (int) Math.signum(sy); return true; }
        if (mx >= px && mx < px + W && my >= bodyY && my < bodyY + bodyH) {
            scroll = scroll - GuiUtil.scrollSteps(sy) * 16;
            recomputeLayout();
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    private void updateSlider(Row r, int mouseX, int tx, int tw) {
        double frac = GuiUtil.clamp((mouseX - tx) / (double) tw, 0, 1);
        double raw = r.min + frac * (r.max - r.min);
        double snapped = r.min + Math.round((raw - r.min) / r.step) * r.step;
        r.setDouble.accept(GuiUtil.clamp(snapped, r.min, r.max));
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
            if (openDropdown != null) { openDropdown = null; return true; }
            onClose(); return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        DataStore.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }

    private static final class Row {
        enum Type { SECTION, TOGGLE, COLOR, SLIDER, DROPDOWN, ACTION }
        final Type type;
        final String label;
        final BooleanSupplier visible;
        BooleanSupplier getBool;
        Consumer<Boolean> setBool;
        IntSupplier getInt;
        IntConsumer setInt;
        int defaultColor;
        DoubleSupplier getDouble;
        DoubleConsumer setDouble;
        double min, max, step;
        Supplier<List<String>> options;
        Runnable onClick;

        private Row(Type t, String label, BooleanSupplier visible) {
            this.type = t; this.label = label; this.visible = visible;
        }

        static Row section(String label) { return new Row(Type.SECTION, label, null); }

        static Row toggle(String label, BooleanSupplier g, Consumer<Boolean> s, BooleanSupplier visible) {
            Row r = new Row(Type.TOGGLE, label, visible); r.getBool = g; r.setBool = s; return r;
        }
        static Row color(String label, IntSupplier g, IntConsumer s, int def, BooleanSupplier visible) {
            Row r = new Row(Type.COLOR, label, visible); r.getInt = g; r.setInt = s; r.defaultColor = def; return r;
        }
        static Row slider(String label, DoubleSupplier g, DoubleConsumer s, double min, double max, double step, BooleanSupplier visible) {
            Row r = new Row(Type.SLIDER, label, visible); r.getDouble = g; r.setDouble = s; r.min = min; r.max = max; r.step = step; return r;
        }
        static Row dropdown(String label, IntSupplier g, IntConsumer s, Supplier<List<String>> opts, BooleanSupplier visible) {
            Row r = new Row(Type.DROPDOWN, label, visible); r.getInt = g; r.setInt = s; r.options = opts; return r;
        }
        static Row action(String label, Runnable onClick, BooleanSupplier visible) {
            Row r = new Row(Type.ACTION, label, visible); r.onClick = onClick; return r;
        }
    }
}
