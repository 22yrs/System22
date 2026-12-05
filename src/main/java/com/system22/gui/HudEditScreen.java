package com.system22.gui;

import com.mojang.blaze3d.platform.InputConstants;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.PositionalAlerts;
import com.system22.feature.dungeon.SecretsDisplay;
import com.system22.feature.dungeon.StormDeathTime;
import com.system22.feature.dungeon.combat.ExplosiveShot;
import com.system22.feature.dungeon.combat.TacticalInsertionTimer;
import com.system22.feature.dungeon.map.MapHud;
import com.system22.feature.dungeon.map.MapInfoHud;
import com.system22.feature.dungeon.map.ScoreMessages;
import com.system22.feature.dungeon.puzzles.PuzzleOverlay;
import com.system22.feature.dungeon.puzzles.SimonSaysProgressDisplay;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.feature.dungeon.splits.TerminalTracker;
import com.system22.feature.dungeon.map.BloodRushSplits;
import com.system22.feature.general.BestiaryHud;
import com.system22.feature.general.DailyReminders;
import com.system22.feature.general.InventorySearch;
import com.system22.feature.general.ClockOverlay;
import com.system22.feature.general.MouseLock;
import com.system22.feature.misc.Notch;
import com.system22.feature.misc.ScreenOverlay;
import com.system22.feature.general.PestTimer;
import com.system22.feature.general.PetSwapTitle;
import com.system22.feature.general.Timer;
import com.system22.feature.general.actionbar.ActionbarParser;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class HudEditScreen extends Screen {

    private final Screen parent;
    private int dragId     = -1;
    private int selectedId = -1;
    private int abDragIdx  = -1;
    private int abSelectedIdx = -1;

    public HudEditScreen(Screen parent) {
        super(Component.literal("HUD Edit"));
        this.parent = parent;
    }

    private boolean posDirty = false;

    private void flushPositions() {
        if (!posDirty) return;
        posDirty = false;
        DataStore.saveData();
        if (DataStore.settings.nowPlaying) DataStore.saveSettings();
    }

    @Override
    public void onClose() {
        flushPositions();
        super.onClose();
    }

    private static final String[] HINTS = {
        "Drag to move",
        "Scroll to resize",
        "Tab to swap the selected HUD",
        "Arrow keys to nudge",
        "Ctrl+H to center horizontally",
        "Ctrl+V to center vertically"
    };

    @Override
    protected void init() {
        super.init();
        if (Elem.POS.length != Elem.COUNT) ErrorReport.check("E1113", "HUD Editor Slots", "POS has " + Elem.POS.length + " slots, COUNT is " + Elem.COUNT);
        Minecraft mc = Minecraft.getInstance();
        for (int id = 0; id < Elem.COUNT; id++) {
            if (!Elem.isEnabled(id) || Elem.POS[id] != null && (Elem.POS[id].x < 0 || Elem.POS[id].y < 0)) continue;
            Elem el = Elem.of(id, mc);
            float[] c = clampStore(el, el.storeX(), el.storeY());
            if (c[0] == el.storeX() && c[1] == el.storeY()) continue;
            el.setPos(c[0], c[1]);
            posDirty = true;
        }
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        if (k == InputConstants.KEY_ESCAPE) {
            posDirty = true;
            flushPositions();
            Minecraft.getInstance().gui.setScreen(parent);
            return true;
        }
        boolean ctrl = InputConstants.isKeyDown(InputConstants.KEY_LCONTROL)
                    || InputConstants.isKeyDown(InputConstants.KEY_RCONTROL);
        if (ctrl && k == InputConstants.KEY_H) { centerSelected(true, false); return true; }
        if (ctrl && k == InputConstants.KEY_V) { centerSelected(false, true); return true; }
        if (k == InputConstants.KEY_TAB) { cycleSelected(Minecraft.getInstance().hasShiftDown() ? -1 : 1); return true; }
        int dx = 0, dy = 0;
        if (k == InputConstants.KEY_LEFT)  dx = -1;
        if (k == InputConstants.KEY_RIGHT) dx =  1;
        if (k == InputConstants.KEY_UP)    dy = -1;
        if (k == InputConstants.KEY_DOWN)  dy =  1;
        if (dx != 0 || dy != 0) { nudgeSelected(dx, dy); return true; }
        return true;
    }

    private void cycleSelected(int dir) {
        int n = Elem.COUNT + ActionbarParser.STATS.size();
        int cur = selectedId >= 0 ? selectedId : abSelectedIdx >= 0 ? Elem.COUNT + abSelectedIdx : dir > 0 ? -1 : n;
        for (int s = 1; s <= n; s++) {
            int k = Math.floorMod(cur + dir * s, n);
            if (k < Elem.COUNT ? Elem.isEnabled(k) : abEnabled(k - Elem.COUNT)) {
                selectedId    = k < Elem.COUNT ? k : -1;
                abSelectedIdx = k < Elem.COUNT ? -1 : k - Elem.COUNT;
                return;
            }
        }
    }

    private final List<Elem> elemBuf = new ArrayList<>();

    private List<Elem> buildElems(Minecraft mc) {
        elemBuf.clear();
        for (int id = 0; id < Elem.COUNT; id++) if (Elem.isEnabled(id)) elemBuf.add(Elem.of(id, mc));
        return elemBuf;
    }

    private int pick(double mx, double my, Minecraft mc) {
        return pick(mx, my, mc, buildElems(mc));
    }

    private int pick(double mx, double my, Minecraft mc, List<Elem> els) {
        if (selectedId >= 0 && Elem.isEnabled(selectedId) && Elem.of(selectedId, mc).hit(mx, my)) return selectedId;
        if (abSelectedIdx >= 0 && abEnabled(abSelectedIdx) && abHit(abSelectedIdx, mx, my, mc)) return Elem.COUNT + abSelectedIdx;
        int best = -1;
        long bestA = Long.MAX_VALUE;
        for (Elem el : els) {
            long a = (long) el.w * el.h;
            if (a < bestA && el.hit(mx, my)) { best = el.id; bestA = a; }
        }
        for (int i = 0; i < ActionbarParser.STATS.size(); i++) {
            if (!abEnabled(i)) continue;
            int[] b = abBox(i, mc);
            long a = (long) b[2] * b[3];
            if (a < bestA && abHit(i, mx, my, mc)) { best = Elem.COUNT + i; bestA = a; }
        }
        return best;
    }

    private void centerSelected(boolean horiz, boolean vert) {
        Minecraft mc = Minecraft.getInstance();
        if (selectedId >= 0 && Elem.isEnabled(selectedId)) {
            Elem el = Elem.of(selectedId, mc);
            float curCenterX = el.x + el.w / 2f;
            float curCenterY = el.y + el.h / 2f;
            float nx = el.storeX() + (horiz ? (width  / 2f - curCenterX) : 0);
            float ny = el.storeY() + (vert  ? (height / 2f - curCenterY) : 0);
            float[] c = clampStore(el, nx, ny);
            el.setPos(c[0], c[1]);
            posDirty = true;
        } else if (abSelectedIdx >= 0) {
            var st = ActionbarParser.STATS.get(abSelectedIdx);
            DataStore.HudPos p = DataStore.getActionbarPos(st.id);
            int[] b = abBox(abSelectedIdx, mc);
            if (horiz) p.x = width / 2f;
            if (vert)  p.y = Math.max(0, Math.min(height - b[3], height / 2f - b[3] / 2f));
            posDirty = true;
        }
    }

    private void nudgeSelected(int dx, int dy) {
        Minecraft mc = Minecraft.getInstance();
        if (selectedId >= 0 && Elem.isEnabled(selectedId)) {
            Elem el = Elem.of(selectedId, mc);
            float[] c = clampStore(el, el.storeX() + dx, el.storeY() + dy);
            el.setPos(c[0], c[1]);
            posDirty = true;
        } else if (abSelectedIdx >= 0) {
            var st = ActionbarParser.STATS.get(abSelectedIdx);
            DataStore.HudPos p = DataStore.getActionbarPos(st.id);
            int[] b = abBox(abSelectedIdx, mc);
            p.x = Math.max(b[2] / 2f, Math.min(width  - b[2] / 2f, p.x + dx));
            p.y = Math.max(0, Math.min(height - b[3], p.y + dy));
            posDirty = true;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        super.extractRenderState(g, mx, my, delta);
        Minecraft mc = Minecraft.getInstance();

        g.fill(0, 0, width, height, 0x28000000);

        int cx = width / 2, cy = height / 2;
        int crossColor = 0x55BBBBBB;
        g.fill(0, cy, width, cy + 1, crossColor);
        g.fill(cx, 0, cx + 1, height, crossColor);
        int chColor = 0x99CCCCCC;
        g.fill(cx - 4, cy, cx + 5, cy + 1, chColor);
        g.fill(cx, cy - 4, cx + 1, cy + 5, chColor);

        List<Elem> els = buildElems(mc);
        int hover = dragId == -1 && abDragIdx == -1 ? pick(mx, my, mc, els) : -1;
        els.sort((a, b) -> a.id == selectedId ? 1 : b.id == selectedId ? -1 : Integer.compare(b.w * b.h, a.w * a.h));
        for (Elem el : els) drawElement(g, mc, el, hover == el.id);
        drawActionbarHuds(g, mc, hover);

        String[] hints = HINTS;
        int lh = mc.font.lineHeight + 1;
        int bottomY = height - mc.font.lineHeight - 2;
        for (int i = 0; i < hints.length; i++) {
            int y = bottomY - (hints.length - 1 - i) * lh;
            g.text(mc.font, hints[i], 4, y, 0xFFFFFFFF, false);
        }
    }

    private void drawElement(GuiGraphicsExtractor g, Minecraft mc, Elem el, boolean hov) {
        int id       = el.id;
        boolean drag = dragId == id;
        boolean sel  = selectedId == id;
        int border   = (drag || sel) ? 0xCC4CAF50 : hov ? 0xCCCCCCCC : 0x66666666;

        switch (id) {
            case 0 -> PuzzleOverlay.renderForEdit(g, mc);
            case 1 -> ClockOverlay.renderForEdit(g, mc);
            case 2 -> TerminalTracker.renderForEdit(g, mc);
            case 3 -> ExplosiveShot.renderForEdit(g, mc);
            case 4 -> TerminalSplits.renderForEdit(g, mc);
            case 5 -> SimonSaysProgressDisplay.renderForEdit(g, mc);
            case 6 -> PetSwapTitle.renderForEdit(g, mc);
            case 7 -> TacticalInsertionTimer.renderForEdit(g, mc);
            case 8 -> MapHud.renderForEdit(g, mc);
            case 9 -> ScoreMessages.renderForEdit(g, mc);
            case 10 -> SecretsDisplay.renderForEdit(g, mc);
            case 11 -> MapInfoHud.renderForEdit(g, mc);
            case 12 -> DungeonSplits.renderForEdit(g, mc);
            case 13 -> StormDeathTime.renderForEdit(g, mc);
            case 14 -> Timer.renderForEdit(g, mc);
            case 15 -> Timer.renderPopupForEdit(g, mc);
            case 16 -> PestTimer.renderForEdit(g, mc);
            case 17 -> MouseLock.renderForEdit(g, mc);
            case 18 -> PositionalAlerts.renderForEdit(g, mc);
            case 19 -> ScreenOverlay.renderImageForEdit(g, mc);
            case 20 -> ScreenOverlay.renderTextForEdit(g, mc);
            case 21 -> BestiaryHud.renderForEdit(g, mc);
            case 22 -> BloodRushSplits.renderForEdit(g, mc);
            case 23 -> DailyReminders.renderForEdit(g, mc);
            case 24 -> InventorySearch.renderForEdit(g, mc);
            case 25 -> Notch.renderForEdit(g, mc);
        }

        g.fill(el.x - 3,       el.y - 3,        el.x + el.w + 3, el.y - 1,         border);
        g.fill(el.x - 3,       el.y + el.h + 1, el.x + el.w + 3, el.y + el.h + 3,  border);
        g.fill(el.x - 3,       el.y - 1,        el.x - 1,        el.y + el.h + 1,  border);
        g.fill(el.x + el.w + 1, el.y - 1,       el.x + el.w + 3, el.y + el.h + 1,  border);

        if (hov || drag || sel) {
            String sc = String.format(Locale.US, "%.2fx", el.scale);
            drawHudLabel(g, mc, el.x, el.y, el.w, el.h, el.label, sc, "e" + id, id == 8);
        }
    }

    private float[] clampStore(Elem el, float newStoreX, float newStoreY) {
        float offsetX = el.x - el.storeX();
        float offsetY = el.y - el.storeY();
        float left = newStoreX + offsetX;
        float top  = newStoreY + offsetY;
        left = Math.max(0, Math.min(width  - el.w, left));
        top  = Math.max(0, Math.min(height - el.h, top));
        return new float[]{ left - offsetX, top - offsetY };
    }

    private void drawHudLabel(GuiGraphicsExtractor g, Minecraft mc, int ex, int ey, int ew, int eh, String name, String scale, String selfKey, boolean preferVertical) {
        int lh = mc.font.lineHeight;
        int labelW = Math.max(mc.font.width(name), mc.font.width(scale));
        int labelH = lh * 2 + 2;
        List<int[]> others = collectOtherRects(mc, selfKey);

        int[] below = { ex,              ey + eh + 4     };
        int[] above = { ex,              ey - 4 - labelH };
        int[] right = { ex + ew + 6,     ey              };
        int[] left  = { ex - 6 - labelW, ey              };
        int[][] candidates = preferVertical
                ? new int[][]{ below, above, right, left }
                : new int[][]{ right, below, above, left };
        int tx = -1, ty = -1;
        for (int[] p : candidates) {
            int x = p[0], y = p[1];
            if (x < 2 || y < 0 || x + labelW > width - 2 || y + labelH > height) continue;
            if (overlapsAny(x, y, labelW, labelH, others)) continue;
            tx = x; ty = y; break;
        }
        if (tx < 0) {
            int[] fb = preferVertical
                    ? (ey + eh + 4 + labelH > height ? above : below)
                    : (ex + ew + 6 + labelW > width - 2 ? below : right);
            tx = fb[0]; ty = fb[1];
        }
        g.text(mc.font, name,  tx, ty,          0xFFFFFFFF, false);
        g.text(mc.font, scale, tx, ty + lh + 2, 0xFFFFFFFF, false);
    }

    private static boolean overlapsAny(int x, int y, int w, int h, List<int[]> rects) {
        for (int[] r : rects) {
            if (x < r[0] + r[2] && x + w > r[0] && y < r[1] + r[3] && y + h > r[1]) return true;
        }
        return false;
    }

    private List<int[]> collectOtherRects(Minecraft mc, String selfKey) {
        List<int[]> out = new ArrayList<>();
        for (int id = 0; id < Elem.COUNT; id++) {
            if (!Elem.isEnabled(id)) continue;
            if (("e" + id).equals(selfKey)) continue;
            Elem e = Elem.of(id, mc);
            out.add(new int[]{ e.x, e.y, e.w, e.h });
        }
        for (int i = 0; i < ActionbarParser.STATS.size(); i++) {
            if (!abEnabled(i)) continue;
            if (("a" + i).equals(selfKey)) continue;
            out.add(abBox(i, mc));
        }
        return out;
    }

    private static boolean abEnabled(int idx) {
        if (!DataStore.settings.actionbarParser) return false;
        var st = ActionbarParser.STATS.get(idx);
        return st.isCustom();
    }

    private static int[] abBox(int idx, Minecraft mc) {
        var st = ActionbarParser.STATS.get(idx);
        DataStore.HudPos p = DataStore.getActionbarPos(st.id);
        float s = GuiUtil.clampScale(p.scale);
        int w = (int)(ActionbarParser.previewWidth(mc, st) * s);
        int h = (int)(mc.font.lineHeight * s);
        return new int[]{ (int)(p.x - w / 2f), (int) p.y, w, h };
    }

    private static boolean abHit(int idx, double mx, double my, Minecraft mc) {
        int[] b = abBox(idx, mc);
        return mx >= b[0] - 3 && mx < b[0] + b[2] + 3 && my >= b[1] - 3 && my < b[1] + b[3] + 3;
    }

    private void drawActionbarHuds(GuiGraphicsExtractor g, Minecraft mc, int hover) {
        for (int i = 0; i < ActionbarParser.STATS.size(); i++) {
            if (!abEnabled(i)) continue;
            int[] b = abBox(i, mc);
            boolean drag = abDragIdx == i;
            boolean sel  = abSelectedIdx == i;
            boolean hov  = hover == Elem.COUNT + i;
            int border = (drag || sel) ? 0xCC4CAF50 : hov ? 0xCCCCCCCC : 0x66666666;
            g.fill(b[0] - 3,         b[1] - 3,        b[0] + b[2] + 3, b[1] - 1,        border);
            g.fill(b[0] - 3,         b[1] + b[3] + 1, b[0] + b[2] + 3, b[1] + b[3] + 3, border);
            g.fill(b[0] - 3,         b[1] - 1,        b[0] - 1,        b[1] + b[3] + 1, border);
            g.fill(b[0] + b[2] + 1,  b[1] - 1,        b[0] + b[2] + 3, b[1] + b[3] + 1, border);
            var st = ActionbarParser.STATS.get(i);
            ActionbarParser.renderForEdit(g, mc, st);
            if (hov || drag || sel) {
                drawHudLabel(g, mc, b[0], b[1], b[2], b[3], st.label, String.format(Locale.US, "%.2fx", DataStore.getActionbarPos(st.id).scale), "a" + i, false);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return true;
        int p = pick(event.x(), event.y(), Minecraft.getInstance());
        selectedId    = p >= 0 && p < Elem.COUNT ? p : -1;
        abSelectedIdx = p >= Elem.COUNT ? p - Elem.COUNT : -1;
        dragId    = selectedId;
        abDragIdx = abSelectedIdx;
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double mouseX, double mouseY) {
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return false;
        if (dragId >= 0) {
            Elem el = Elem.of(dragId, Minecraft.getInstance());
            float[] c = clampStore(el, el.storeX() + (float) mouseX, el.storeY() + (float) mouseY);
            el.setPos(c[0], c[1]);
            return true;
        }
        if (abDragIdx >= 0) {
            Minecraft mc = Minecraft.getInstance();
            var st = ActionbarParser.STATS.get(abDragIdx);
            DataStore.HudPos p = DataStore.getActionbarPos(st.id);
            int[] b = abBox(abDragIdx, mc);
            p.x = Math.max(b[2] / 2f, Math.min(width  - b[2] / 2f, p.x + (float) mouseX));
            p.y = Math.max(0, Math.min(height - b[3], p.y + (float) mouseY));
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && dragId >= 0) { dragId = -1; posDirty = true; }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && abDragIdx >= 0) { abDragIdx = -1; posDirty = true; }
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT) flushPositions();
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        Minecraft mc = Minecraft.getInstance();
        int k = pick(mx, my, mc);
        if (k < 0) return false;
        if (k < Elem.COUNT) {
            Elem el = Elem.of(k, mc);
            el.setScale(k == 25 ? Math.max(0.5f, Math.min(2f, DataStore.settings.notchScale + (sy > 0 ? 0.5f : -0.5f))) : stepScale(el.scale, sy));
        } else {
            DataStore.HudPos p = DataStore.getActionbarPos(ActionbarParser.STATS.get(k - Elem.COUNT).id);
            p.scale = stepScale(p.scale, sy);
        }
        posDirty = true;
        return true;
    }

    private static float stepScale(float scale, double sy) {
        return GuiUtil.clampScale(Math.round((scale + sy * 0.05) * 20) / 20f);
    }

    private record Elem(int id, String label, float scale, int x, int y, int w, int h) {

        static final int COUNT = 26;

        static final DataStore.HudPos[] POS = {
            DataStore.puzzleOverlayHud, DataStore.clockHud, DataStore.terminalTrackerHud, DataStore.explosiveShotHud,
            DataStore.terminalSplitsHud, DataStore.simonSaysProgressHud, DataStore.petSwapTitleHud, DataStore.tacticalInsertionHud,
            DataStore.dungeonMapHud, DataStore.scoreTitleHud, DataStore.secretDisplayHud, DataStore.mapInfoHud,
            DataStore.dungeonSplitsHud, DataStore.stormDeathTimerHud, DataStore.timerHud, DataStore.timerPopupHud,
            DataStore.pestTimerHud, DataStore.mouseLockHud, DataStore.positionalAlertsHud,
            DataStore.screenImageHud, DataStore.screenTextHud, DataStore.bestiaryHud, DataStore.bloodRushHud,
            DataStore.dailyHud, DataStore.searchBarHud, null
        };

        static boolean isEnabled(int id) {
            return switch (id) {
                case 0 -> DataStore.settings.puzzleOverlay;
                case 1 -> DataStore.settings.clockDisplay;
                case 2 -> DataStore.settings.terminalTracker;
                case 3 -> DataStore.settings.explosiveShot;
                case 4 -> DataStore.settings.terminalSplits;
                case 5 -> DataStore.settings.simonSaysProgress;
                case 6 -> DataStore.settings.petSwapTitle;
                case 7 -> DataStore.settings.tacticalInsertionTimer;
                case 8 -> DataStore.settings.mapEnabled;
                case 9 -> DataStore.settings.mapScoreMessages;
                case 10 -> DataStore.settings.secretDisplay;
                case 11 -> MapInfoHud.enabled();
                case 12 -> DataStore.settings.dungeonSplits;
                case 13 -> StormDeathTime.hudEnabled();
                case 14, 15 -> DataStore.settings.timerDisplay;
                case 16 -> DataStore.settings.pestTimer;
                case 17 -> DataStore.settings.mouseLock && DataStore.settings.mouseLockIndicator;
                case 18 -> DataStore.settings.positionalAlerts;
                case 19 -> ScreenOverlay.imageEnabled();
                case 20 -> ScreenOverlay.textEnabled();
                case 21 -> DataStore.settings.bestiaryHud;
                case 22 -> DataStore.settings.bloodRushSplits;
                case 23 -> DataStore.settings.dailyReminders && DataStore.settings.dailyRemindHud;
                case 24 -> DataStore.settings.inventorySearch;
                case 25 -> DataStore.settings.nowPlaying;
                default -> false;
            };
        }

        static Elem of(int id, Minecraft mc) {
            return switch (id) {
                case 0 -> {
                    float s = GuiUtil.clampScale(DataStore.puzzleOverlayHud.scale);
                    int w = (int)(PuzzleOverlay.baseWidth(mc) * s);
                    int h = (int)(PuzzleOverlay.baseHeight(mc) * s);
                    float x, y;
                    if (DataStore.settings.puzzleMapTied) {
                        float[] p = PuzzleOverlay.tiedPos(w, h);
                        x = p[0]; y = p[1];
                    } else {
                        x = DataStore.puzzleOverlayHud.x; y = DataStore.puzzleOverlayHud.y;
                    }
                    yield new Elem(0, "Puzzle Overlay", s, (int) x, (int) y, w, h);
                }
                case 1 -> {
                    float s = GuiUtil.clampScale(DataStore.clockHud.scale);
                    yield new Elem(1, "Clock Display", s,
                            (int) DataStore.clockHud.x, (int) DataStore.clockHud.y,
                            (int)(ClockOverlay.baseWidth(mc) * s), (int)(ClockOverlay.baseHeight(mc) * s));
                }
                case 2 -> {
                    float s = GuiUtil.clampScale(DataStore.terminalTrackerHud.scale);
                    int previewW = (int)(TerminalTracker.previewWidth(mc) * s);
                    yield new Elem(2, "Terminal Tracker", s,
                            (int)(DataStore.terminalTrackerHud.x - previewW / 2f), (int) DataStore.terminalTrackerHud.y,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 3 -> {
                    float s = GuiUtil.clampScale(DataStore.explosiveShotHud.scale);
                    String preview = DataStore.settings.explosiveShotShowTotal
                            ? "32,502,983,688 | 4 Enemies"
                            : "8,125,745,922";
                    int previewW = (int)(mc.font.width(preview) * s);
                    float ex = ExplosiveShot.resolvedX(mc);
                    float ey = ExplosiveShot.resolvedY(mc);
                    yield new Elem(3, "Explosive Shot Tracker", s,
                            (int)(ex - previewW / 2f), (int) ey,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 4 -> {
                    float s = GuiUtil.clampScale(DataStore.terminalSplitsHud.scale);
                    yield new Elem(4, "Terminal Splits", s,
                            (int) DataStore.terminalSplitsHud.x, (int) DataStore.terminalSplitsHud.y,
                            (int)(TerminalSplits.previewWidth() * s),
                            (int)(TerminalSplits.previewHeight() * s));
                }
                case 5 -> {
                    float s = GuiUtil.clampScale(DataStore.simonSaysProgressHud.scale);
                    int w = (int)(SimonSaysProgressDisplay.previewWidth(mc) * s);
                    yield new Elem(5, "Simon Says Progress", s,
                            (int)(DataStore.simonSaysProgressHud.x - w / 2f), (int) DataStore.simonSaysProgressHud.y,
                            w, (int)(mc.font.lineHeight * s));
                }
                case 6 -> {
                    float s = GuiUtil.clampScale(DataStore.petSwapTitleHud.scale);
                    int previewW = (int)(PetSwapTitle.previewWidth(mc) * s);
                    yield new Elem(6, "Pet Swap Title", s,
                            (int)(PetSwapTitle.resolvedX(mc) - previewW / 2f), (int) PetSwapTitle.resolvedY(mc),
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 7 -> {
                    float s = GuiUtil.clampScale(DataStore.tacticalInsertionHud.scale);
                    int previewW = (int)(TacticalInsertionTimer.previewWidth(mc) * s);
                    yield new Elem(7, "Tactical Insertion Timer", s,
                            (int) DataStore.tacticalInsertionHud.x, (int) DataStore.tacticalInsertionHud.y,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 8 -> {
                    float s = GuiUtil.clampScale(DataStore.dungeonMapHud.scale);
                    yield new Elem(8, "Dungeon Map", s,
                            (int) DataStore.dungeonMapHud.x, (int) DataStore.dungeonMapHud.y,
                            (int)(MapHud.baseSize() * s), (int)(MapHud.baseSize() * s));
                }
                case 9 -> {
                    float s = GuiUtil.clampScale(DataStore.scoreTitleHud.scale);
                    int previewW = (int)(ScoreMessages.previewWidth(mc) * s);
                    yield new Elem(9, "270/300 Score", s,
                            (int)(ScoreMessages.resolvedX(mc) - previewW / 2f), (int) ScoreMessages.resolvedY(mc),
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 10 -> {
                    float s = GuiUtil.clampScale(DataStore.secretDisplayHud.scale);
                    int previewW = (int)(SecretsDisplay.previewWidth(mc) * s);
                    yield new Elem(10, "Secret Display", s,
                            (int)(DataStore.secretDisplayHud.x - previewW / 2f), (int) DataStore.secretDisplayHud.y,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 11 -> {
                    float s = GuiUtil.clampScale(DataStore.mapInfoHud.scale);
                    int w = (int)(MapInfoHud.baseWidth(mc) * s);
                    int h = (int)(MapInfoHud.baseHeight(mc) * s);
                    float x, y;
                    if (DataStore.settings.mapInfoMapTied) {
                        float[] a = MapHud.tiedAnchor();
                        x = a[0] - w / 2f; y = a[1];
                    } else {
                        x = DataStore.mapInfoHud.x; y = DataStore.mapInfoHud.y;
                    }
                    yield new Elem(11, "Map Info", s, (int) x, (int) y, w, h);
                }
                case 12 -> {
                    float s = GuiUtil.clampScale(DataStore.dungeonSplitsHud.scale);
                    yield new Elem(12, "Dungeon Splits", s,
                            (int) DataStore.dungeonSplitsHud.x, (int) DataStore.dungeonSplitsHud.y,
                            (int)(DungeonSplits.previewWidth() * s),
                            (int)(DungeonSplits.previewHeight() * s));
                }
                case 13 -> {
                    float s = GuiUtil.clampScale(DataStore.stormDeathTimerHud.scale);
                    yield new Elem(13, "Storm Death Time", s,
                            (int) DataStore.stormDeathTimerHud.x, (int) DataStore.stormDeathTimerHud.y,
                            (int)(StormDeathTime.previewWidth(mc) * s), (int)(mc.font.lineHeight * s));
                }
                case 14 -> {
                    float s = GuiUtil.clampScale(DataStore.timerHud.scale);
                    yield new Elem(14, "Timer", s,
                            (int) DataStore.timerHud.x, (int) DataStore.timerHud.y,
                            (int)(Timer.previewWidth(mc) * s), (int)(mc.font.lineHeight * s));
                }
                case 15 -> {
                    float s = GuiUtil.clampScale(DataStore.timerPopupHud.scale);
                    int previewW = (int)(Timer.popupPreviewWidth(mc) * s);
                    yield new Elem(15, "Timer Popup", s,
                            (int)(Timer.resolvedPopupX(mc) - previewW / 2f), (int) Timer.resolvedPopupY(mc),
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 16 -> {
                    float s = GuiUtil.clampScale(DataStore.pestTimerHud.scale);
                    int previewW = (int)(PestTimer.previewWidth(mc) * s);
                    yield new Elem(16, "Pest Timer", s,
                            (int)(PestTimer.resolvedX(mc) - previewW / 2f), (int) PestTimer.resolvedY(mc),
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 17 -> {
                    float s = GuiUtil.clampScale(DataStore.mouseLockHud.scale);
                    yield new Elem(17, "Mouse Lock", s,
                            (int) DataStore.mouseLockHud.x, (int) DataStore.mouseLockHud.y,
                            (int)(MouseLock.previewWidth(mc) * s), (int)(mc.font.lineHeight * s));
                }
                case 18 -> {
                    float s = GuiUtil.clampScale(DataStore.positionalAlertsHud.scale);
                    int previewW = (int)(PositionalAlerts.previewWidth(mc) * s);
                    yield new Elem(18, "Positional Alerts", s,
                            (int)(PositionalAlerts.resolvedX(mc) - previewW / 2f), (int) PositionalAlerts.resolvedY(mc),
                            previewW, (int)(mc.font.lineHeight * s * PositionalAlerts.previewLines()));
                }
                case 19 -> {
                    float s = GuiUtil.clampScale(DataStore.screenImageHud.scale);
                    yield new Elem(19, "Screen Image", s,
                            (int) DataStore.screenImageHud.x, (int) DataStore.screenImageHud.y,
                            ScreenOverlay.imageWidth(s), ScreenOverlay.imageHeight(s));
                }
                case 20 -> {
                    float s = GuiUtil.clampScale(DataStore.screenTextHud.scale);
                    yield new Elem(20, "Screen Text", s,
                            (int) DataStore.screenTextHud.x, (int) DataStore.screenTextHud.y,
                            (int)(ScreenOverlay.textWidth(mc) * s), (int)(mc.font.lineHeight * s));
                }
                case 21 -> {
                    float s = GuiUtil.clampScale(DataStore.bestiaryHud.scale);
                    yield new Elem(21, "Bestiary HUD", s,
                            (int) DataStore.bestiaryHud.x, (int) DataStore.bestiaryHud.y,
                            (int)(BestiaryHud.previewWidth(mc) * s), (int)(BestiaryHud.previewHeight() * s));
                }
                case 22 -> {
                    float s = GuiUtil.clampScale(DataStore.bloodRushHud.scale);
                    yield new Elem(22, "Blood Rush Splits", s,
                            (int) DataStore.bloodRushHud.x, (int) DataStore.bloodRushHud.y,
                            (int)(BloodRushSplits.previewWidth(mc) * s), (int)(BloodRushSplits.previewHeight() * s));
                }
                case 23 -> {
                    float s = GuiUtil.clampScale(DataStore.dailyHud.scale);
                    yield new Elem(23, "Daily Tasks", s,
                            (int) DataStore.dailyHud.x, (int) DataStore.dailyHud.y,
                            (int)(DailyReminders.previewWidth(mc) * s), (int)(DailyReminders.previewHeight() * s));
                }
                case 24 -> {
                    float s = GuiUtil.clampScale(DataStore.searchBarHud.scale);
                    yield new Elem(24, "Inventory Search", s,
                            InventorySearch.resolvedX(mc),
                            InventorySearch.resolvedY(mc),
                            InventorySearch.previewWidth(), InventorySearch.previewHeight());
                }
                case 25 -> {
                    int[] b = Notch.editBox(mc);
                    yield new Elem(25, "Notch", DataStore.settings.notchScale, b[0], b[1], b[2], b[3]);
                }
                default -> throw new IllegalArgumentException("Unknown HUD element id: " + id);
            };
        }

        float storeX() {
            Minecraft mc = Minecraft.getInstance();
            return switch (id) {
                case 3 -> ExplosiveShot.resolvedX(mc);
                case 6 -> PetSwapTitle.resolvedX(mc);
                case 9 -> ScoreMessages.resolvedX(mc);
                case 15 -> Timer.resolvedPopupX(mc);
                case 16 -> PestTimer.resolvedX(mc);
                case 18 -> PositionalAlerts.resolvedX(mc);
                case 24 -> DataStore.searchBarHud.x >= 0 ? DataStore.searchBarHud.x : InventorySearch.resolvedX(mc);
                case 25 -> DataStore.settings.notchOffsetX;
                default -> POS[id].x;
            };
        }
        float storeY() {
            Minecraft mc = Minecraft.getInstance();
            return switch (id) {
                case 3 -> ExplosiveShot.resolvedY(mc);
                case 6 -> PetSwapTitle.resolvedY(mc);
                case 9 -> ScoreMessages.resolvedY(mc);
                case 15 -> Timer.resolvedPopupY(mc);
                case 16 -> PestTimer.resolvedY(mc);
                case 18 -> PositionalAlerts.resolvedY(mc);
                case 24 -> DataStore.searchBarHud.y >= 0 ? DataStore.searchBarHud.y : InventorySearch.resolvedY(mc);
                case 25 -> DataStore.settings.notchOffsetY;
                default -> POS[id].y;
            };
        }

        void setPos(float nx, float ny) {
            if (id == 11 && DataStore.settings.mapInfoMapTied) return;
            if (id == 0 && DataStore.settings.puzzleMapTied) return;
            if (id == 25) { DataStore.settings.notchOffsetX = nx; DataStore.settings.notchOffsetY = ny < 0.5f ? 0 : ny; return; }
            POS[id].x = nx;
            POS[id].y = ny;
        }

        void setScale(float s) {
            if (id == 25) { DataStore.settings.notchScale = s; return; }
            POS[id].scale = s;
        }

        boolean hit(double mx, double my) {
            return mx >= x - 3 && mx < x + w + 3 && my >= y - 3 && my < y + h + 3;
        }
    }
}
