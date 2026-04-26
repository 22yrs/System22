package com.system22.gui;

import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;

public class AutoKickScreen extends Screen {

    private static final int PANEL_W      = 190;
    private static final int ITEMS_PER_PAGE = 10;
    private static final int ITEM_H       = 13;
    private static final int PAD          = 8;

    private final Screen parent;
    private int page = 0;

    // Recomputed each frame
    private int px, py, panelH;
    private List<String> pageUuids = new ArrayList<>();
    private int totalPages = 1;

    public AutoKickScreen(Screen parent) {
        super(Component.literal("Auto-Kick List"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    // ── Render ─────────────────────────────────────────────────────────────

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        Minecraft mc = Minecraft.getInstance();

        // Snapshot the list so it doesn't change mid-render
        List<String> allUuids = new ArrayList<>(DataStore.settings.kickList.keySet());
        totalPages = Math.max(1, (allUuids.size() + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE);
        page = Math.min(page, totalPages - 1);

        int from = page * ITEMS_PER_PAGE;
        int to   = Math.min(from + ITEMS_PER_PAGE, allUuids.size());
        pageUuids = allUuids.subList(from, to);

        // Panel height: title + items + nav
        panelH = PAD + 14 + PAD + (pageUuids.size() * ITEM_H) + PAD + 12 + PAD;
        px = (width  - PANEL_W) / 2;
        py = (height - panelH) / 2;

        // Background
        g.fill(px, py, px + PANEL_W, py + panelH, 0xFF000000);

        // Border
        g.fill(px,              py,              px + PANEL_W, py + 1,           0xFF2D2D2D);
        g.fill(px,              py + panelH - 1, px + PANEL_W, py + panelH,      0xFF2D2D2D);
        g.fill(px,              py,              px + 1,        py + panelH,      0xFF2D2D2D);
        g.fill(px + PANEL_W - 1, py,             px + PANEL_W, py + panelH,      0xFF2D2D2D);

        // Title
        String title = "Auto-Kick List (" + allUuids.size() + ")";
        g.drawString(mc.font, title, px + PAD, py + PAD, 0xFFFFFFFF, false);

        // Divider under title
        g.fill(px + PAD, py + PAD + 12, px + PANEL_W - PAD, py + PAD + 13, 0xFF2D2D2D);

        // Names + [x] buttons
        int namesY = py + PAD + 14 + PAD;
        for (int i = 0; i < pageUuids.size(); i++) {
            String uuid = pageUuids.get(i);
            String name = DataStore.settings.kickList.getOrDefault(uuid, uuid);
            int iy = namesY + i * ITEM_H;

            g.drawString(mc.font, name, px + PAD, iy + 2, 0xFFFF5555, false);

            // [x] hover highlight
            boolean xHov = mx >= px + PANEL_W - PAD - 12 && mx < px + PANEL_W - PAD
                        && my >= iy && my < iy + ITEM_H;
            g.drawString(mc.font, "[x]", px + PANEL_W - PAD - 12, iy + 2,
                    xHov ? 0xFFFF3333 : 0xFF882222, false);
        }

        // Navigation arrows + page indicator
        int navY = py + panelH - PAD - 12;
        String pageStr = (page + 1) + " / " + totalPages;
        int pageStrW = mc.font.width(pageStr);

        boolean prevHov = page > 0
                && mx >= px + PAD && mx < px + PAD + 8
                && my >= navY && my < navY + 12;
        boolean nextHov = page < totalPages - 1
                && mx >= px + PANEL_W - PAD - 8 && mx < px + PANEL_W - PAD
                && my >= navY && my < navY + 12;

        g.drawString(mc.font, "<", px + PAD, navY,
                page > 0 ? (prevHov ? 0xFFFFFFFF : 0xFF888888) : 0xFF333333, false);
        g.drawString(mc.font, pageStr, (width - pageStrW) / 2, navY, 0xFF666666, false);
        g.drawString(mc.font, ">", px + PANEL_W - PAD - mc.font.width(">"), navY,
                page < totalPages - 1 ? (nextHov ? 0xFFFFFFFF : 0xFF888888) : 0xFF333333, false);
    }

    // ── Input ──────────────────────────────────────────────────────────────

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        double mx = event.x();
        double my = event.y();
        Minecraft mc = Minecraft.getInstance();

        // Click outside panel → close
        if (mx < px || mx >= px + PANEL_W || my < py || my >= py + panelH) {
            DataStore.saveSettings();
            mc.setScreen(parent);
            return true;
        }

        int namesY = py + PAD + 14 + PAD;
        for (int i = 0; i < pageUuids.size(); i++) {
            int iy = namesY + i * ITEM_H;
            if (mx >= px + PANEL_W - PAD - 12 && mx < px + PANEL_W - PAD
                    && my >= iy && my < iy + ITEM_H) {
                DataStore.settings.kickList.remove(pageUuids.get(i));
                DataStore.saveSettings();
                // clamp page if last item on last page removed
                int remaining = DataStore.settings.kickList.size();
                int newTotal  = Math.max(1, (remaining + ITEMS_PER_PAGE - 1) / ITEMS_PER_PAGE);
                page = Math.min(page, newTotal - 1);
                return true;
            }
        }

        // Arrow navigation
        int navY = py + panelH - PAD - 12;
        if (my >= navY && my < navY + 12) {
            if (mx >= px + PAD && mx < px + PAD + 8 && page > 0) {
                page--;
                return true;
            }
            if (mx >= px + PANEL_W - PAD - 8 && mx < px + PANEL_W - PAD && page < totalPages - 1) {
                page++;
                return true;
            }
        }

        return true;
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        if (event.key() == org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
            DataStore.saveSettings();
            Minecraft.getInstance().setScreen(parent);
            return true;
        }
        return true;
    }
}
