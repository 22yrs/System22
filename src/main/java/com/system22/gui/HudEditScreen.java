package com.system22.gui;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.combat.ExplosiveShot;
import com.system22.feature.dungeon.puzzles.SimonSaysProgressDisplay;
import com.system22.feature.dungeon.puzzles.PuzzleOverlay;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.feature.dungeon.splits.TerminalTracker;
import com.system22.feature.general.ClockOverlay;
import com.system22.feature.general.PetSwapTitle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class HudEditScreen extends Screen {

    private final Screen parent;
    private int dragId     = -1; // -1=none, 0=puzzle, 1=clock, 2=terminal, 3=exploShot, 4=termSplits, 5=simonProgress
    private int selectedId = -1; // stays green until empty space is clicked

    public HudEditScreen(Screen parent) {
        super(Component.literal("HUD Edit"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
            DataStore.saveData();
            Minecraft.getInstance().setScreen(parent);
            return true;
        }
        return true; // swallow all other keys — prevent T/E/etc. from closing the screen
    }

    // ── Render ─────────────────────────────────────────────────────────────

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        Minecraft mc = Minecraft.getInstance();

        g.fill(0, 0, width, height, 0x28000000);

        for (int id = 0; id < 7; id++) if (Elem.isEnabled(id)) drawElement(g, mc, mx, my, id);

        String hint = "Click + hold to drag   |   Scroll to resize   |   ESC to return";
        g.drawString(mc.font, hint, (width - mc.font.width(hint)) / 2, height - 14, 0xFFFFFFFF, false);
    }

    private void drawElement(GuiGraphics g, Minecraft mc, int mx, int my, int id) {
        Elem el      = Elem.of(id, mc);
        boolean drag = dragId == id;
        boolean sel  = selectedId == id;
        boolean hov  = dragId == -1 && el.hit(mx, my);
        int border   = (drag || sel) ? 0xCC4CAF50 : hov ? 0xCCCCCCCC : 0x66666666;

        g.fill(el.x - 3,       el.y - 3,        el.x + el.w + 3, el.y - 1,         border);
        g.fill(el.x - 3,       el.y + el.h + 1, el.x + el.w + 3, el.y + el.h + 3,  border);
        g.fill(el.x - 3,       el.y - 1,        el.x - 1,        el.y + el.h + 1,  border);
        g.fill(el.x + el.w + 1, el.y - 1,       el.x + el.w + 3, el.y + el.h + 1,  border);

        if (hov || drag) {
            int tx = el.x + el.w + 6;
            g.drawString(mc.font, el.label, tx, el.y, 0xFFFFFFFF, false);
            String sc = String.format("%.2fx", el.scale);
            g.drawString(mc.font, sc, tx, el.y + mc.font.lineHeight + 2, 0xFFFFFFFF, false);
        }

        switch (id) {
            case 0 -> PuzzleOverlay.renderForEdit(g, mc);
            case 1 -> ClockOverlay.renderForEdit(g, mc);
            case 2 -> TerminalTracker.renderForEdit(g, mc);
            case 3 -> ExplosiveShot.renderForEdit(g, mc);
            case 4 -> TerminalSplits.renderForEdit(g, mc);
            case 5 -> SimonSaysProgressDisplay.renderForEdit(g, mc);
            case 6 -> PetSwapTitle.renderForEdit(g, mc);
        }
    }

    // ── Input ──────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != 0) return true; // swallow non-left clicks
        Minecraft mc = Minecraft.getInstance();
        for (int id = 0; id < 7; id++) {
            if (Elem.isEnabled(id) && Elem.of(id, mc).hit(event.x(), event.y())) {
                dragId     = id;
                selectedId = id;
                return true;
            }
        }
        selectedId = -1;
        return true; // swallow clicks that miss elements
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double mouseX, double mouseY) {
        if (dragId < 0 || event.button() != 0) return false;
        Elem el = Elem.of(dragId, Minecraft.getInstance());
        float nx = Math.max(0, Math.min(width  - el.w, el.storeX() + (float) mouseX));
        float ny = Math.max(0, Math.min(height - el.h, el.storeY() + (float) mouseY));
        el.setPos(nx, ny);
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (event.button() == 0 && dragId >= 0) { dragId = -1; DataStore.saveData(); }
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        Minecraft mc = Minecraft.getInstance();
        for (int id = 0; id < 7; id++) {
            if (!Elem.isEnabled(id)) continue;
            Elem el = Elem.of(id, mc);
            if (el.hit(mx, my)) {
                el.setScale(Math.max(0.5f, Math.min(3.0f, el.scale + (float)(sy * 0.05f))));
                DataStore.saveData();
                return true;
            }
        }
        return false;
    }

    // ── Element descriptor ─────────────────────────────────────────────────

    private record Elem(int id, String label, float scale, int x, int y, int w, int h) {

        static boolean isEnabled(int id) {
            return switch (id) {
                case 0 -> DataStore.settings.puzzleOverlay;
                case 1 -> DataStore.settings.clockDisplay;
                case 2 -> DataStore.settings.terminalTracker;
                case 3 -> DataStore.settings.explosiveShot;
                case 4 -> DataStore.settings.terminalSplits;
                case 5 -> DataStore.settings.simonSaysProgress;
                case 6 -> DataStore.settings.petSwapTitle;
                default -> false;
            };
        }

        static Elem of(int id, Minecraft mc) {
            return switch (id) {
                case 0 -> {
                    float s = Math.max(0.5f, Math.min(3.0f, DataStore.puzzleScale));
                    yield new Elem(0, "Puzzle Overlay", s,
                            (int) DataStore.puzzleX, (int) DataStore.puzzleY,
                            (int)(PuzzleOverlay.PREVIEW_W * s), (int)(PuzzleOverlay.baseHeight(mc) * s));
                }
                case 1 -> {
                    float s = Math.max(0.5f, Math.min(3.0f, DataStore.clockScale));
                    yield new Elem(1, "Clock", s,
                            (int) DataStore.clockX, (int) DataStore.clockY,
                            (int)(ClockOverlay.baseWidth(mc) * s), (int)(ClockOverlay.baseHeight(mc) * s));
                }
                case 2 -> {
                    float s = Math.max(0.5f, Math.min(3.0f, DataStore.terminalScale));
                    int previewW = (int)(mc.font.width("Terminal (5/7)") * s);
                    yield new Elem(2, "Terminal Tracker", s,
                            (int)(DataStore.terminalX - previewW / 2f), (int) DataStore.terminalY,
                            previewW, (int)(mc.font.lineHeight * s));
                }
                case 3 -> {
                    float s = Math.max(0.5f, Math.min(3.0f, DataStore.exploShotScale));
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
                    float s = Math.max(0.5f, Math.min(3.0f, DataStore.termSplitScale));
                    yield new Elem(4, "Terminal Splits", s,
                            (int) DataStore.termSplitX, (int) DataStore.termSplitY,
                            (int)(TerminalSplits.previewWidth() * s),
                            (int)(TerminalSplits.previewHeight() * s));
                }
                case 5 -> {
                    float s = Math.max(0.5f, Math.min(3.0f, DataStore.simonProgressScale));
                    yield new Elem(5, "SS Progress", s,
                            (int) DataStore.simonProgressX, (int) DataStore.simonProgressY,
                            (int)(SimonSaysProgressDisplay.previewWidth(mc) * s), (int)(mc.font.lineHeight * s));
                }
                case 6 -> {
                    float s = Math.max(0.5f, Math.min(3.0f, DataStore.petSwapScale));
                    int previewW = (int)(PetSwapTitle.previewWidth(mc) * s);
                    yield new Elem(6, "Pet Swap Title", s,
                            (int)(PetSwapTitle.resolvedX(mc) - previewW / 2f), (int) PetSwapTitle.resolvedY(mc),
                            previewW, (int)(mc.font.lineHeight * s));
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
                default -> 0;
            };
        }
        float storeY() {
            return switch (id) {
                case 0 -> DataStore.puzzleY; case 1 -> DataStore.clockY; case 2 -> DataStore.terminalY;
                case 3 -> DataStore.exploShotY < 0 ? Minecraft.getInstance().getWindow().getGuiScaledHeight() / 3f : DataStore.exploShotY;
                case 4 -> DataStore.termSplitY; case 5 -> DataStore.simonProgressY;
                case 6 -> PetSwapTitle.resolvedY(Minecraft.getInstance());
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
            }
        }

        boolean hit(double mx, double my) {
            return mx >= x - 3 && mx < x + w + 3 && my >= y - 3 && my < y + h + 3;
        }
    }
}
