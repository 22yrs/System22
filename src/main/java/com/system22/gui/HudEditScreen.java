package com.system22.gui;

import com.system22.data.DataStore;
import com.system22.feature.general.ClockOverlay;
import com.system22.feature.dungeon.PuzzleOverlay;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

public class HudEditScreen extends Screen {

    private final Screen parent;
    private int dragId = -1; // -1=none, 0=puzzle, 1=clock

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

        for (int id = 0; id < 2; id++) if (Elem.isEnabled(id)) drawElement(g, mc, mx, my, id);

        String hint = "Click + hold to drag   |   Scroll to resize   |   ESC to return";
        g.drawString(mc.font, hint, (width - mc.font.width(hint)) / 2, height - 14, 0xFF555555, false);
    }

    private void drawElement(GuiGraphics g, Minecraft mc, int mx, int my, int id) {
        Elem el      = Elem.of(id, mc);
        boolean drag = dragId == id;
        boolean hov  = dragId == -1 && el.hit(mx, my);
        int border   = drag ? 0xCC4CAF50 : hov ? 0xCCCCCCCC : 0x66666666;

        g.fill(el.x - 3,       el.y - 3,        el.x + el.w + 3, el.y - 1,         border);
        g.fill(el.x - 3,       el.y + el.h + 1, el.x + el.w + 3, el.y + el.h + 3,  border);
        g.fill(el.x - 3,       el.y - 1,        el.x - 1,        el.y + el.h + 1,  border);
        g.fill(el.x + el.w + 1, el.y - 1,       el.x + el.w + 3, el.y + el.h + 1,  border);

        int lc = (drag || hov) ? 0xFFFFFFFF : 0xFF888888;
        g.drawString(mc.font, el.label, el.x, el.y - 12, lc, false);
        String sc = String.format("%.2fx", el.scale);
        g.drawString(mc.font, sc, el.x + el.w - mc.font.width(sc), el.y - 12,
                (drag || hov) ? 0xFFAAAAAA : 0xFF555555, false);

        switch (id) {
            case 0 -> PuzzleOverlay.renderForEdit(g, mc);
            case 1 -> ClockOverlay.renderForEdit(g, mc);
        }
    }

    // ── Input ──────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        if (event.button() != 0) return true; // swallow non-left clicks
        Minecraft mc = Minecraft.getInstance();
        for (int id = 0; id < 2; id++) {
            if (Elem.isEnabled(id) && Elem.of(id, mc).hit(event.x(), event.y())) {
                dragId = id;
                return true;
            }
        }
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
        for (int id = 0; id < 2; id++) {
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
                default -> throw new IllegalArgumentException("Unknown HUD element id: " + id);
            };
        }

        float storeX() {
            return switch (id) { case 0 -> DataStore.puzzleX; case 1 -> DataStore.clockX; default -> 0; };
        }
        float storeY() {
            return switch (id) { case 0 -> DataStore.puzzleY; case 1 -> DataStore.clockY; default -> 0; };
        }

        void setPos(float nx, float ny) {
            switch (id) {
                case 0 -> { DataStore.puzzleX = nx; DataStore.puzzleY = ny; }
                case 1 -> { DataStore.clockX  = nx; DataStore.clockY  = ny; }
            }
        }

        void setScale(float s) {
            switch (id) {
                case 0 -> DataStore.puzzleScale = s;
                case 1 -> DataStore.clockScale  = s;
            }
        }

        boolean hit(double mx, double my) {
            return mx >= x - 3 && mx < x + w + 3 && my >= y - 3 && my < y + h + 3;
        }
    }
}
