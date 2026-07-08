package com.system22.gui;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.SecretsDisplay;
import com.system22.feature.dungeon.combat.ExplosiveShot;
import com.system22.feature.dungeon.combat.TacticalInsertionTimer;
import com.system22.feature.dungeon.puzzles.SimonSaysProgressDisplay;
import com.system22.feature.dungeon.puzzles.PuzzleOverlay;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.feature.dungeon.splits.TerminalTracker;
import com.system22.feature.general.ClockOverlay;
import com.system22.feature.general.PetSwapTitle;
import com.system22.feature.general.actionbar.ActionbarParser;
import com.system22.feature.dungeon.map.MapHud;
import com.system22.feature.dungeon.map.MapInfoHud;
import com.system22.feature.dungeon.map.ScoreMessages;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;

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

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    public boolean keyPressed(KeyEvent event) {
        int k = event.key();
        if (k == GLFW.GLFW_KEY_ESCAPE) {
            DataStore.saveData();
            Minecraft.getInstance().setScreen(parent);
            return true;
        }
        long win = Minecraft.getInstance().getWindow().handle();
        boolean ctrl = GLFW.glfwGetKey(win, GLFW.GLFW_KEY_LEFT_CONTROL)  == GLFW.GLFW_PRESS
                    || GLFW.glfwGetKey(win, GLFW.GLFW_KEY_RIGHT_CONTROL) == GLFW.GLFW_PRESS;
        if (ctrl && k == GLFW.GLFW_KEY_H) { centerSelected(true, false); return true; }
        if (ctrl && k == GLFW.GLFW_KEY_V) { centerSelected(false, true); return true; }
        int dx = 0, dy = 0;
        if (k == GLFW.GLFW_KEY_LEFT)  dx = -1;
        if (k == GLFW.GLFW_KEY_RIGHT) dx =  1;
        if (k == GLFW.GLFW_KEY_UP)    dy = -1;
        if (k == GLFW.GLFW_KEY_DOWN)  dy =  1;
        if (dx != 0 || dy != 0) { nudgeSelected(dx, dy); return true; }
        return true;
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
            DataStore.saveData();
        } else if (abSelectedIdx >= 0) {
            var st = ActionbarParser.STATS.get(abSelectedIdx);
            float[] p = DataStore.getActionbarPos(st.id);
            int[] b = abBox(abSelectedIdx, mc);
            if (horiz) p[0] = width / 2f;
            if (vert)  p[1] = Math.max(0, Math.min(height - b[3], height / 2f - b[3] / 2f));
            DataStore.saveData();
        }
    }

    private void nudgeSelected(int dx, int dy) {
        Minecraft mc = Minecraft.getInstance();
        if (selectedId >= 0 && Elem.isEnabled(selectedId)) {
            Elem el = Elem.of(selectedId, mc);
            float[] c = clampStore(el, el.storeX() + dx, el.storeY() + dy);
            el.setPos(c[0], c[1]);
            DataStore.saveData();
        } else if (abSelectedIdx >= 0) {
            var st = ActionbarParser.STATS.get(abSelectedIdx);
            float[] p = DataStore.getActionbarPos(st.id);
            int[] b = abBox(abSelectedIdx, mc);
            p[0] = Math.max(b[2] / 2f, Math.min(width  - b[2] / 2f, p[0] + dx));
            p[1] = Math.max(0, Math.min(height - b[3], p[1] + dy));
            DataStore.saveData();
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        Minecraft mc = Minecraft.getInstance();

        g.fill(0, 0, width, height, 0x28000000);

        int cx = width / 2, cy = height / 2;
        int crossColor = 0x55BBBBBB;
        g.fill(0, cy, width, cy + 1, crossColor);
        g.fill(cx, 0, cx + 1, height, crossColor);
        int chColor = 0x99CCCCCC;
        g.fill(cx - 4, cy, cx + 5, cy + 1, chColor);
        g.fill(cx, cy - 4, cx + 1, cy + 5, chColor);

        for (int id = 0; id < 13; id++) if (Elem.isEnabled(id)) drawElement(g, mc, mx, my, id);
        drawActionbarHuds(g, mc, mx, my);

        String[] hints = {
            "Drag to Move",
            "Scroll to Resize",
            "Arrows for Precision Move",
            "Ctrl+H to Center Horizontally",
            "Ctrl+V to Center Vertically"
        };
        int lh = mc.font.lineHeight + 1;
        int bottomY = height - mc.font.lineHeight - 2;
        for (int i = 0; i < hints.length; i++) {
            int y = bottomY - (hints.length - 1 - i) * lh;
            g.drawString(mc.font, hints[i], 4, y, 0xFFFFFFFF, false);
        }
    }

    private void drawElement(GuiGraphics g, Minecraft mc, int mx, int my, int id) {
        Elem el      = Elem.of(id, mc);
        boolean drag = dragId == id;
        boolean sel  = selectedId == id;
        boolean hov  = dragId == -1 && el.hit(mx, my);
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
        }

        g.fill(el.x - 3,       el.y - 3,        el.x + el.w + 3, el.y - 1,         border);
        g.fill(el.x - 3,       el.y + el.h + 1, el.x + el.w + 3, el.y + el.h + 3,  border);
        g.fill(el.x - 3,       el.y - 1,        el.x - 1,        el.y + el.h + 1,  border);
        g.fill(el.x + el.w + 1, el.y - 1,       el.x + el.w + 3, el.y + el.h + 1,  border);

        if (hov || drag) {
            String sc = String.format("%.2fx", el.scale);
            drawHudLabel(g, mc, el.x, el.y, el.w, el.h, el.label, sc, "e" + id);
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

    private void drawHudLabel(GuiGraphics g, Minecraft mc, int ex, int ey, int ew, int eh, String name, String scale, String selfKey) {
        int lh = mc.font.lineHeight;
        int labelW = Math.max(mc.font.width(name), mc.font.width(scale));
        int labelH = lh * 2 + 2;
        List<int[]> others = collectOtherRects(mc, selfKey);

        int[][] candidates = {
            { ex + ew + 6,        ey                  },
            { ex,                 ey + eh + 4         },
            { ex,                 ey - 4 - labelH     },
            { ex - 6 - labelW,    ey                  }
        };
        int tx = -1, ty = -1;
        for (int[] p : candidates) {
            int x = p[0], y = p[1];
            if (x < 2 || y < 0 || x + labelW > width - 2 || y + labelH > height) continue;
            if (overlapsAny(x, y, labelW, labelH, others)) continue;
            tx = x; ty = y; break;
        }
        if (tx < 0) {
            int rx = ex + ew + 6;
            if (rx + labelW > width - 2) { tx = ex; ty = ey + eh + 4; }
            else                          { tx = rx; ty = ey; }
        }
        g.drawString(mc.font, name,  tx, ty,          0xFFFFFFFF, false);
        g.drawString(mc.font, scale, tx, ty + lh + 2, 0xFFFFFFFF, false);
    }

    private static boolean overlapsAny(int x, int y, int w, int h, List<int[]> rects) {
        for (int[] r : rects) {
            if (x < r[0] + r[2] && x + w > r[0] && y < r[1] + r[3] && y + h > r[1]) return true;
        }
        return false;
    }

    private List<int[]> collectOtherRects(Minecraft mc, String selfKey) {
        List<int[]> out = new ArrayList<>();
        for (int id = 0; id < 13; id++) {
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
        float[] p = DataStore.getActionbarPos(st.id);
        float s = Math.max(0.5f, Math.min(20.0f, p[2]));
        int w = (int)(ActionbarParser.previewWidth(mc, st) * s);
        int h = (int)(mc.font.lineHeight * s);
        return new int[]{ (int)(p[0] - w / 2f), (int) p[1], w, h };
    }

    private static boolean abHit(int idx, double mx, double my, Minecraft mc) {
        int[] b = abBox(idx, mc);
        return mx >= b[0] - 3 && mx < b[0] + b[2] + 3 && my >= b[1] - 3 && my < b[1] + b[3] + 3;
    }

    private void drawActionbarHuds(GuiGraphics g, Minecraft mc, int mx, int my) {
        for (int i = 0; i < ActionbarParser.STATS.size(); i++) {
            if (!abEnabled(i)) continue;
            int[] b = abBox(i, mc);
            boolean drag = abDragIdx == i;
            boolean sel  = abSelectedIdx == i;
            boolean hov  = abDragIdx == -1 && dragId == -1 && abHit(i, mx, my, mc);
            int border = (drag || sel) ? 0xCC4CAF50 : hov ? 0xCCCCCCCC : 0x66666666;
            g.fill(b[0] - 3,         b[1] - 3,        b[0] + b[2] + 3, b[1] - 1,        border);
            g.fill(b[0] - 3,         b[1] + b[3] + 1, b[0] + b[2] + 3, b[1] + b[3] + 3, border);
            g.fill(b[0] - 3,         b[1] - 1,        b[0] - 1,        b[1] + b[3] + 1, border);
            g.fill(b[0] + b[2] + 1,  b[1] - 1,        b[0] + b[2] + 3, b[1] + b[3] + 1, border);
            var st = ActionbarParser.STATS.get(i);
            ActionbarParser.renderForEdit(g, mc, st);
            if (hov || drag) {
                float[] p = DataStore.getActionbarPos(st.id);
                drawHudLabel(g, mc, b[0], b[1], b[2], b[3], st.label, String.format("%.2fx", p[2]), "a" + i);
            }
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != 0) return true;
        Minecraft mc = Minecraft.getInstance();
        for (int id = 0; id < 13; id++) {
            if (Elem.isEnabled(id) && Elem.of(id, mc).hit(event.x(), event.y())) {
                dragId     = id;
                selectedId = id;
                return true;
            }
        }
        for (int i = 0; i < ActionbarParser.STATS.size(); i++) {
            if (abEnabled(i) && abHit(i, event.x(), event.y(), mc)) {
                abDragIdx = i;
                abSelectedIdx = i;
                return true;
            }
        }
        selectedId = -1;
        abSelectedIdx = -1;
        return true;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double mouseX, double mouseY) {
        if (event.button() != 0) return false;
        if (dragId >= 0) {
            Elem el = Elem.of(dragId, Minecraft.getInstance());
            float[] c = clampStore(el, el.storeX() + (float) mouseX, el.storeY() + (float) mouseY);
            el.setPos(c[0], c[1]);
            return true;
        }
        if (abDragIdx >= 0) {
            Minecraft mc = Minecraft.getInstance();
            var st = ActionbarParser.STATS.get(abDragIdx);
            float[] p = DataStore.getActionbarPos(st.id);
            int[] b = abBox(abDragIdx, mc);
            float nx = Math.max(b[2] / 2f, Math.min(width  - b[2] / 2f, p[0] + (float) mouseX));
            float ny = Math.max(0, Math.min(height - b[3], p[1] + (float) mouseY));
            p[0] = nx; p[1] = ny;
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && dragId >= 0) { dragId = -1; DataStore.saveData(); }
        if (event.button() == 0 && abDragIdx >= 0) { abDragIdx = -1; DataStore.saveData(); }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        Minecraft mc = Minecraft.getInstance();
        for (int id = 0; id < 13; id++) {
            if (!Elem.isEnabled(id)) continue;
            Elem el = Elem.of(id, mc);
            if (el.hit(mx, my)) {
                el.setScale(Math.max(0.5f, Math.min(20.0f, el.scale + (float)(sy * 0.05f))));
                DataStore.saveData();
                return true;
            }
        }
        for (int i = 0; i < ActionbarParser.STATS.size(); i++) {
            if (!abEnabled(i)) continue;
            if (abHit(i, mx, my, mc)) {
                var st = ActionbarParser.STATS.get(i);
                float[] p = DataStore.getActionbarPos(st.id);
                p[2] = Math.max(0.5f, Math.min(20.0f, p[2] + (float)(sy * 0.05f)));
                DataStore.saveData();
                return true;
            }
        }
        return false;
    }

    private record Elem(int id, String label, float scale, int x, int y, int w, int h) {

        static boolean isEnabled(int id) {
            return switch (id) {
                case 0 -> DataStore.settings.puzzleOverlay;
                case 1 -> DataStore.settings.clockDisplay;
                case 2 -> DataStore.settings.terminalTracker;
                case 3 -> DataStore.settings.explosiveShot;
                case 4 -> false;
                case 5 -> DataStore.settings.simonSaysProgress;
                case 6 -> DataStore.settings.petSwapTitle;
                case 7 -> DataStore.settings.tacticalInsertionTimer;
                case 8 -> DataStore.settings.mapEnabled;
                case 9 -> DataStore.settings.mapScoreMessages;
                case 10 -> DataStore.settings.secretDisplay;
                case 11 -> MapInfoHud.enabled();
                case 12 -> DataStore.settings.dungeonSplits;
                default -> false;
            };
        }

        static Elem of(int id, Minecraft mc) {
            return switch (id) {
                case 0 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.puzzleScale));
                    yield new Elem(0, "Puzzle Overlay", s,
                            (int) DataStore.puzzleX, (int) DataStore.puzzleY,
                            (int)(PuzzleOverlay.baseWidth(mc) * s), (int)(PuzzleOverlay.baseHeight(mc) * s));
                }
                case 1 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.clockScale));
                    yield new Elem(1, "Clock", s,
                            (int) DataStore.clockX, (int) DataStore.clockY,
                            (int)(ClockOverlay.baseWidth(mc) * s), (int)(ClockOverlay.baseHeight(mc) * s));
                }
                case 2 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.terminalScale));
                    int previewW = (int)(mc.font.width("Terminal (5/7)") * s);
                    yield new Elem(2, "Terminal Tracker", s,
                            (int)(DataStore.terminalX - previewW / 2f), (int) DataStore.terminalY,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 3 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.exploShotScale));
                    String preview = DataStore.settings.explosiveShotShowTotal
                            ? "13,984,571,544 | 4 Enemies"
                            : "721,654,186";
                    int previewW = (int)(mc.font.width(preview) * s);
                    float ex = DataStore.exploShotX < 0 ? mc.getWindow().getGuiScaledWidth()  / 2f : DataStore.exploShotX;
                    float ey = DataStore.exploShotY < 0 ? mc.getWindow().getGuiScaledHeight() / 3f : DataStore.exploShotY;
                    yield new Elem(3, "Explosive Shot", s,
                            (int)(ex - previewW / 2f), (int) ey,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 4 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.termSplitScale));
                    yield new Elem(4, "Terminal Splits", s,
                            (int) DataStore.termSplitX, (int) DataStore.termSplitY,
                            (int)(TerminalSplits.previewWidth() * s),
                            (int)(TerminalSplits.previewHeight() * s));
                }
                case 5 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.simonProgressScale));
                    int w = (int)(SimonSaysProgressDisplay.previewWidth(mc) * s);
                    yield new Elem(5, "SS Progress", s,
                            (int)(DataStore.simonProgressX - w / 2f), (int) DataStore.simonProgressY,
                            w, (int)(mc.font.lineHeight * s));
                }
                case 6 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.petSwapScale));
                    int previewW = (int)(PetSwapTitle.previewWidth(mc) * s);
                    yield new Elem(6, "Pet Swap Title", s,
                            (int)(PetSwapTitle.resolvedX(mc) - previewW / 2f), (int) PetSwapTitle.resolvedY(mc),
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 7 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.tacticalScale));
                    int previewW = (int)(TacticalInsertionTimer.previewWidth(mc) * s);
                    yield new Elem(7, "Tactical Insertion", s,
                            (int) DataStore.tacticalX, (int) DataStore.tacticalY,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 8 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.mapScale));
                    yield new Elem(8, "Dungeon Map", s,
                            (int) DataStore.mapX, (int) DataStore.mapY,
                            (int)(MapHud.baseWidth(mc) * s), (int)(MapHud.baseHeight(mc) * s));
                }
                case 9 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.scoreTitleScale));
                    int previewW = (int)(ScoreMessages.previewWidth(mc) * s);
                    yield new Elem(9, "Score Title", s,
                            (int)(ScoreMessages.resolvedX(mc) - previewW / 2f), (int) ScoreMessages.resolvedY(mc),
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 10 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.secretsScale));
                    int previewW = (int)(SecretsDisplay.previewWidth(mc) * s);
                    yield new Elem(10, "Secrets Display", s,
                            (int)(DataStore.secretsX - previewW / 2f), (int) DataStore.secretsY,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 11 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.mapInfoScale));
                    int w = (int)(MapInfoHud.baseWidth(mc) * s);
                    int h = (int)(MapInfoHud.baseHeight(mc) * s);
                    float x, y;
                    if (DataStore.settings.mapInfoMapTied) {
                        float[] a = MapHud.tiedAnchor();
                        x = a[0] - w / 2f; y = a[1];
                    } else {
                        x = DataStore.mapInfoX; y = DataStore.mapInfoY;
                    }
                    yield new Elem(11, "Map Info", s, (int) x, (int) y, w, h);
                }
                case 12 -> {
                    float s = Math.max(0.5f, Math.min(20.0f, DataStore.splitsScale));
                    yield new Elem(12, "Dungeon Splits", s,
                            (int) DataStore.splitsX, (int) DataStore.splitsY,
                            (int)(DungeonSplits.previewWidth() * s),
                            (int)(DungeonSplits.previewHeight() * s));
                }
                default -> throw new IllegalArgumentException("Unknown HUD element id: " + id);
            };
        }

        float storeX() {
            return switch (id) {
                case 0 -> DataStore.puzzleX; case 1 -> DataStore.clockX; case 2 -> DataStore.terminalX;
                case 3 -> DataStore.exploShotX < 0 ? Minecraft.getInstance().getWindow().getGuiScaledWidth()  / 2f : DataStore.exploShotX;
                case 4 -> DataStore.termSplitX; case 5 -> DataStore.simonProgressX;
                case 6 -> PetSwapTitle.resolvedX(Minecraft.getInstance());
                case 7 -> DataStore.tacticalX;
                case 8 -> DataStore.mapX;
                case 9 -> ScoreMessages.resolvedX(Minecraft.getInstance());
                case 10 -> DataStore.secretsX;
                case 11 -> DataStore.mapInfoX;
                case 12 -> DataStore.splitsX;
                default -> 0;
            };
        }
        float storeY() {
            return switch (id) {
                case 0 -> DataStore.puzzleY; case 1 -> DataStore.clockY; case 2 -> DataStore.terminalY;
                case 3 -> DataStore.exploShotY < 0 ? Minecraft.getInstance().getWindow().getGuiScaledHeight() / 3f : DataStore.exploShotY;
                case 4 -> DataStore.termSplitY; case 5 -> DataStore.simonProgressY;
                case 6 -> PetSwapTitle.resolvedY(Minecraft.getInstance());
                case 7 -> DataStore.tacticalY;
                case 8 -> DataStore.mapY;
                case 9 -> ScoreMessages.resolvedY(Minecraft.getInstance());
                case 10 -> DataStore.secretsY;
                case 11 -> DataStore.mapInfoY;
                case 12 -> DataStore.splitsY;
                default -> 0;
            };
        }

        void setPos(float nx, float ny) {
            switch (id) {
                case 0 -> { DataStore.puzzleX        = nx; DataStore.puzzleY        = ny; }
                case 1 -> { DataStore.clockX          = nx; DataStore.clockY          = ny; }
                case 2 -> { DataStore.terminalX       = nx; DataStore.terminalY       = ny; }
                case 3 -> { DataStore.exploShotX      = nx; DataStore.exploShotY      = ny; }
                case 4 -> { DataStore.termSplitX      = nx; DataStore.termSplitY      = ny; }
                case 5 -> { DataStore.simonProgressX  = nx; DataStore.simonProgressY  = ny; }
                case 6 -> { DataStore.petSwapX = nx; DataStore.petSwapY = ny; }
                case 7 -> { DataStore.tacticalX = nx; DataStore.tacticalY = ny; }
                case 8 -> { DataStore.mapX = nx; DataStore.mapY = ny; }
                case 9 -> { DataStore.scoreTitleX = nx; DataStore.scoreTitleY = ny; }
                case 10 -> { DataStore.secretsX = nx; DataStore.secretsY = ny; }
                case 11 -> { if (!DataStore.settings.mapInfoMapTied) { DataStore.mapInfoX = nx; DataStore.mapInfoY = ny; } }
                case 12 -> { DataStore.splitsX = nx; DataStore.splitsY = ny; }
            }
        }

        void setScale(float s) {
            switch (id) {
                case 0 -> DataStore.puzzleScale       = s;
                case 1 -> DataStore.clockScale        = s;
                case 2 -> DataStore.terminalScale     = s;
                case 3 -> DataStore.exploShotScale    = s;
                case 4 -> DataStore.termSplitScale    = s;
                case 5 -> DataStore.simonProgressScale = s;
                case 6 -> DataStore.petSwapScale      = s;
                case 7 -> DataStore.tacticalScale     = s;
                case 8 -> DataStore.mapScale          = s;
                case 9 -> DataStore.scoreTitleScale   = s;
                case 10 -> DataStore.secretsScale     = s;
                case 11 -> DataStore.mapInfoScale     = s;
                case 12 -> DataStore.splitsScale      = s;
            }
        }

        boolean hit(double mx, double my) {
            return mx >= x - 3 && mx < x + w + 3 && my >= y - 3 && my < y + h + 3;
        }
    }
}
