package com.system22.gui;

import com.system22.data.DataStore;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * Config screen for the "Map Info" HUD (HUD element id 11). Reached via "Configure Map Info" on the
 * dungeons tab. Holds every option that shapes what the Map Info box shows:
 *
 *  - <b>Words / No Words</b> ({@code mapInfoWords} / {@code mapInfoNoWords}) — a style radio: exactly
 *    one is always selected (clicking selects, never clears). Words shows {@code Secrets:/Deaths:/Crypts:}
 *    labels; No Words is the compact {@code 0-0-0  123} / {@code D: M: P: 0/5} style. The box's
 *    on/off is the master {@code mapInfoEnabled} toggle on the dungeon tab, not these.
 *  - <b>Map Tied</b> ({@code mapInfoMapTied}) — draw the info centered just below the dungeon map
 *    (follows the map, hides in boss unless peeking) instead of as a standalone movable box. Either
 *    way it still scales with {@code mapInfoScale}, so scroll-to-resize works in both modes.
 *  - <b>Hide in Boss</b> ({@code mapScoreStandaloneHideInBoss}) — for the standalone box, drop it once
 *    the boss starts (the Map peek key still reveals it).
 *  - <b>Paul Bonus</b> ({@code mapScorePaul}) — whether the +10 Paul mayor bonus counts toward the
 *    shown Score AND the secrets-needed number (Auto detects the mayor, Enable/Disable force it).
 *  - <b>Max Bonus for Missing/Needed</b> ({@code mapScoreMaxBonusMissing}) — assume max secret bonus
 *    when figuring the secrets-needed number.
 *  - <b>Replace Missing with Needed</b> ({@code mapScoreNeededInsteadOfMissing}) — show secrets still
 *    needed for S+ instead of how many are missing from the room total.
 *  - <b>Show: Secrets/Score/Deaths/Mimic/Prince/Crypts</b> ({@code mapInfoShow*}) — per-stat toggles
 *    for which pieces appear in the box. A line collapses when all its pieces are hidden.
 *
 * Built on the {@link MapConfigScreen} row pattern (sections, toggles, click-open dropdown), trimmed
 * to a fixed (non-scrolling) list with a HUD Editor + Done footer. Reached from the dungeon tab of
 * {@link SettingsScreen}.
 */
public class MapInfoConfigScreen extends Screen {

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

    private static final int DD_W   = 150;
    private static final int DD_H   = 14;
    private static final int OPT_H  = 14;

    private final Screen parent;
    private int px, py, panelH, contentH;
    private final List<Row> rows = new ArrayList<>();

    private Row openDropdown = null;
    private boolean ddDrawnThisFrame = false;
    private int ddBoxX, ddBoxY;

    public MapInfoConfigScreen(Screen parent) {
        super(Component.literal("Map Info"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        rows.clear();

        rows.add(Row.section("display"));
        rows.add(Row.toggle("Words",
                () -> DataStore.settings.mapInfoWords,
                v -> { DataStore.settings.mapInfoWords = true; DataStore.settings.mapInfoNoWords = false; }));
        rows.add(Row.toggle("No Words",
                () -> DataStore.settings.mapInfoNoWords,
                v -> { DataStore.settings.mapInfoNoWords = true; DataStore.settings.mapInfoWords = false; }));

        rows.add(Row.section("general"));
        rows.add(Row.toggle("Map Tied",
                () -> DataStore.settings.mapInfoMapTied,
                v -> DataStore.settings.mapInfoMapTied = v));
        rows.add(Row.toggle("Hide in Boss",
                () -> DataStore.settings.mapScoreStandaloneHideInBoss,
                v -> DataStore.settings.mapScoreStandaloneHideInBoss = v));

        rows.add(Row.section("score"));
        rows.add(Row.dropdown("Paul Bonus",
                () -> DataStore.settings.mapScorePaul, i -> DataStore.settings.mapScorePaul = i,
                () -> List.of("Auto", "Enable", "Disable")));
        rows.add(Row.toggle("Max Bonus for Missing/Needed",
                () -> DataStore.settings.mapScoreMaxBonusMissing, v -> DataStore.settings.mapScoreMaxBonusMissing = v));
        rows.add(Row.toggle("Replace Missing with Needed",
                () -> DataStore.settings.mapScoreNeededInsteadOfMissing, v -> DataStore.settings.mapScoreNeededInsteadOfMissing = v));

        rows.add(Row.section("show"));
        rows.add(Row.toggle("Secrets",
                () -> DataStore.settings.mapInfoShowSecrets, v -> DataStore.settings.mapInfoShowSecrets = v));
        rows.add(Row.toggle("Score",
                () -> DataStore.settings.mapInfoShowScore, v -> DataStore.settings.mapInfoShowScore = v));
        rows.add(Row.toggle("Deaths",
                () -> DataStore.settings.mapInfoShowDeaths, v -> DataStore.settings.mapInfoShowDeaths = v));
        rows.add(Row.toggle("Mimic",
                () -> DataStore.settings.mapInfoShowMimic, v -> DataStore.settings.mapInfoShowMimic = v));
        rows.add(Row.toggle("Prince",
                () -> DataStore.settings.mapInfoShowPrince, v -> DataStore.settings.mapInfoShowPrince = v));
        rows.add(Row.toggle("Crypts",
                () -> DataStore.settings.mapInfoShowCrypts, v -> DataStore.settings.mapInfoShowCrypts = v));
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override protected void init() { recomputeLayout(); }

    private void recomputeLayout() {
        contentH = 0;
        for (Row r : rows) contentH += r.type == Row.Type.SECTION ? SEC_H : ROW_H;
        panelH = TITLE_H + PAD + contentH + PAD + BTN_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

    private final OpenAnim openAnim = new OpenAnim();

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        recomputeLayout();
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.fillRounded(g, px - 1, py - 1, px + W + 1, py + panelH + 1, 11, C_BORDER);
        GuiUtil.fillRounded(g, px, py, px + W, py + panelH, 10, C_BG);

        GuiUtil.fillRoundedTop(g, px, py, px + W, py + TITLE_H, 10, C_TITLEBAR);
        int dy = py + TITLE_H / 2;
        drawCircle(g, px + 12, dy, 0xFFFF5F56);
        drawCircle(g, px + 26, dy, 0xFFFFBD2E);
        drawCircle(g, px + 40, dy, 0xFF27C93F);
        g.drawString(font, "// Map Info", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        ddDrawnThisFrame = false;
        int ry = py + TITLE_H + PAD;
        for (Row r : rows) {
            int rh = r.type == Row.Type.SECTION ? SEC_H : ROW_H;
            drawRow(g, r, ry, mx, my);
            ry += rh;
        }

        int doneY = py + panelH - PAD - BTN_H;
        int hudY  = doneY - PAD - BTN_H;
        drawButton(g, px + PAD, hudY,  W - 2 * PAD, BTN_H, "HUD Editor", mx, my);
        drawButton(g, px + PAD, doneY, W - 2 * PAD, BTN_H, "Done",       mx, my);

        if (openDropdown != null && ddDrawnThisFrame) drawDropdownPopup(g, openDropdown, mx, my);
        else openDropdown = null;

        openAnim.pop(g);
        super.render(g, mx, my, delta);
    }

    private void drawRow(GuiGraphics g, Row r, int ry, int mx, int my) {
        if (r.type == Row.Type.SECTION) {
            int ty = ry + (SEC_H - 8) / 2;
            String lbl = "// " + r.label;
            g.drawString(font, lbl, px + 8, ty, SEC_COLOR, false);
            int lx = px + 8 + font.width(lbl) + 4;
            g.fill(lx, ty + 3, px + W - 8, ty + 4, 0xFF141414);
            return;
        }
        int textY = ry + (ROW_H - 8) / 2;
        boolean rowHov = mx >= px + 2 && mx < px + W - 4 && my >= ry && my < ry + ROW_H;
        if (rowHov) g.fill(px + 2, ry, px + W - 4, ry + ROW_H, 0xFF111111);

        g.drawString(font, "*",     px + PAD,     textY, ACC,     false);
        g.drawString(font, r.label, px + LABEL_X, textY, ACC_KEY, false);

        switch (r.type) {
            case TOGGLE -> {
                boolean on = r.getBool.getAsBoolean();
                String s = on ? "ON" : "OFF";
                int sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                g.drawString(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
            }
            case DROPDOWN -> {
                List<String> opts = r.options.get();
                int idx = Math.max(0, Math.min(opts.size() - 1, r.getInt.getAsInt()));
                String s = opts.isEmpty() ? "-" : opts.get(idx);
                int boxX = px + VAL_X + (VAL_W - DD_W) / 2;
                int boxY = ry + (ROW_H - DD_H) / 2;
                boolean open = openDropdown == r;
                boolean hov = mx >= boxX && mx < boxX + DD_W && my >= boxY && my < boxY + DD_H;
                g.fill(boxX, boxY, boxX + DD_W, boxY + DD_H, 0xFF111111);
                g.renderOutline(boxX, boxY, DD_W, DD_H, (hov || open) ? ACC : C_BORDER);
                g.drawString(font, s, boxX + 6, boxY + (DD_H - 8) / 2, (hov || open) ? ACC : C_VAL_ON, false);
                drawCaret(g, boxX + DD_W - 9, boxY + DD_H / 2 - 1, (hov || open) ? ACC : C_VAL_ON);
                if (open) { ddDrawnThisFrame = true; ddBoxX = boxX; ddBoxY = boxY; }
            }
            default -> {}
        }
    }

    private void drawDropdownPopup(GuiGraphics g, Row r, int mx, int my) {
        List<String> opts = r.options.get();
        int cur = Math.max(0, Math.min(opts.size() - 1, r.getInt.getAsInt()));
        int popX = ddBoxX, popY = ddBoxY + DD_H, popH = OPT_H * opts.size();
        g.fill(popX - 1, popY - 1, popX + DD_W + 1, popY + popH + 1, C_BORDER);
        g.fill(popX, popY, popX + DD_W, popY + popH, 0xFF0D0D0D);
        for (int i = 0; i < opts.size(); i++) {
            int oy = popY + i * OPT_H;
            boolean ohov = mx >= popX && mx < popX + DD_W && my >= oy && my < oy + OPT_H;
            if (ohov) g.fill(popX, oy, popX + DD_W, oy + OPT_H, 0xFF1A1A1A);
            int col = (i == cur) ? ACC : (ohov ? C_VAL_ON : 0xFF9A9A9A);
            g.drawString(font, opts.get(i), popX + 6, oy + (OPT_H - 8) / 2, col, false);
        }
    }

    private static void drawCaret(GuiGraphics g, int x, int y, int color) {
        g.fill(x, y, x + 5, y + 1, color);
        g.fill(x + 1, y + 1, x + 4, y + 2, color);
        g.fill(x + 2, y + 2, x + 3, y + 3, color);
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h, String txt, int mx, int my) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF1A1A1A : 0xFF111111);
        g.renderOutline(x, y, w, h, hov ? ACC : C_BORDER);
        g.drawString(font, txt, x + (w - font.width(txt)) / 2, y + (h - 8) / 2, hov ? ACC : C_VAL_ON, false);
    }

    private static void drawCircle(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, color);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, color);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() != 0 && event.button() != 1) return super.mouseClicked(event, isDoubleClick);

        if (openDropdown != null) {
            List<String> opts = openDropdown.options.get();
            int popX = ddBoxX, popY = ddBoxY + DD_H, popH = OPT_H * opts.size();
            if (mx >= popX && mx < popX + DD_W && my >= popY && my < popY + popH) {
                int idx = (my - popY) / OPT_H;
                if (idx >= 0 && idx < opts.size()) {
                    openDropdown.setInt.accept(idx);
                    DataStore.saveSettings();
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
                if (my >= hudY && my < hudY + BTN_H) { Minecraft.getInstance().setScreen(new HudEditScreen(this)); return true; }
                if (my >= doneY && my < doneY + BTN_H) { onClose(); return true; }
            }
            if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }
        }

        int ry = py + TITLE_H + PAD;
        for (Row r : rows) {
            int rh = r.type == Row.Type.SECTION ? SEC_H : ROW_H;
            if (r.type != Row.Type.SECTION && my >= ry && my < ry + rh) {
                handleRowClick(r, mx, event.button());
                return true;
            }
            ry += rh;
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    private void handleRowClick(Row r, int mx, int button) {
        switch (r.type) {
            case TOGGLE -> {
                if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                    r.setBool.accept(!r.getBool.getAsBoolean());
                    DataStore.saveSettings();
                }
            }
            case DROPDOWN -> {
                int boxX = px + VAL_X + (VAL_W - DD_W) / 2;
                if (mx >= boxX && mx < boxX + DD_W) openDropdown = r;
            }
            default -> {}
        }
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
        enum Type { SECTION, TOGGLE, DROPDOWN }
        final Type type;
        final String label;
        BooleanSupplier getBool;
        Consumer<Boolean> setBool;
        IntSupplier getInt;
        IntConsumer setInt;
        Supplier<List<String>> options;

        private Row(Type t, String label) { this.type = t; this.label = label; }

        static Row section(String label) { return new Row(Type.SECTION, label); }
        static Row toggle(String label, BooleanSupplier g, Consumer<Boolean> s) {
            Row r = new Row(Type.TOGGLE, label); r.getBool = g; r.setBool = s; return r;
        }
        static Row dropdown(String label, IntSupplier g, IntConsumer s, Supplier<List<String>> opts) {
            Row r = new Row(Type.DROPDOWN, label); r.getInt = g; r.setInt = s; r.options = opts; return r;
        }
    }
}
