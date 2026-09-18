package com.system22.gui.misc;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.M7BlockOverlay;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class M7BlockConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_INFO     = 0xFF888888;
    private static final int C_BAD      = 0xFFFF6E6E;

    private static final int ACC        = 0xFF4AF068;
    private static final int ACC_KEY    = 0xFF8BE9FD;

    private static final int TITLE_H    = 22;
    private static final int PAD        = 10;
    private static final int BTN_H      = 16;

    private static final int COL_GAP    = 12;
    private static final int SEARCH_H   = 18;
    private static final int ROW_H      = 14;
    private static final int LIST_W     = 200;

    private static final int GRID_TOP   = TITLE_H + PAD;
    private static final int LIST_TOP   = GRID_TOP + SEARCH_H + 4;

    private static final int RESET_W    = 140;

    private final Screen parent;
    private int px, py;

    private int cell, grid, w, h, listRows;
    private int selected = -1;
    private int hovered  = -1;

    private EditBox searchBox;
    private List<String> allBlockIds;
    private final List<String> matches = new ArrayList<>();
    private int listScroll = 0;

    private final Map<String, Tile> tileCache = new HashMap<>();

    private final OpenAnim openAnim = new OpenAnim();

    private record Tile(TextureAtlasSprite sprite, int tint) {
        static final Tile NONE = new Tile(null, 0);
    }

    public M7BlockConfigScreen(Screen parent) {
        super(Component.literal("3x3 Blocks"));
        this.parent = parent;
    }

    private String effectiveId(int i) {
        String[] configured = DataStore.settings.m7BlockIds;
        String id = (configured != null && i < configured.length) ? configured[i] : null;
        return id != null && !id.isBlank() ? id : M7BlockOverlay.DEFAULT_BLOCK_IDS[i];
    }

    private void recomputeMatches(String query) {
        if (allBlockIds == null) {
            allBlockIds = BuiltInRegistries.BLOCK.keySet().stream().map(Object::toString).sorted().toList();
        }
        matches.clear();
        listScroll = 0;
        String q = query.toLowerCase(Locale.ROOT).trim();
        for (String id : allBlockIds) {
            if (id.contains(q)) matches.add(id);
        }
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() {
        recomputeLayout();
        searchBox = new EditBox(font, 0, 0, 10, 10, Component.empty());
        searchBox.setBordered(false);
        searchBox.setMaxLength(128);
        searchBox.setResponder(this::recomputeMatches);
        addWidget(searchBox);
        recomputeMatches("");
    }

    private Tile lookupTile(String id) {
        Block block = M7BlockOverlay.resolveBlockId(id);
        if (block == null) return Tile.NONE;
        try {
            BlockState state = block.defaultBlockState();
            BlockStateModel model = Minecraft.getInstance().getModelManager().getBlockStateModelSet().get(state);
            List<BlockStateModelPart> parts = new ArrayList<>();
            model.collectParts(RandomSource.create(42L), parts);

            for (BlockStateModelPart part : parts) {
                Tile tile = fromQuads(state, part.getQuads(Direction.UP));
                if (tile != null) return tile;
            }
            for (BlockStateModelPart part : parts) {
                Tile tile = fromQuads(state, part.getQuads(null));
                if (tile != null) return tile;
            }

            Material.Baked particle = model.particleMaterial();
            return particle == null ? Tile.NONE : new Tile(particle.sprite(), 0xFFFFFFFF);
        } catch (Throwable t) {
            return Tile.NONE;
        }
    }

    private Tile fromQuads(BlockState state, List<BakedQuad> quads) {
        for (BakedQuad quad : quads) {
            BakedQuad.MaterialInfo info = quad.materialInfo();
            if (info.sprite() == null) continue;
            int tint = 0xFFFFFFFF;
            if (info.isTinted()) {
                int c = Minecraft.getInstance().getBlockColors().getTintSource(state, info.tintIndex()).color(state);
                tint = 0xFF000000 | (c & 0x00FFFFFF);
            }
            return new Tile(info.sprite(), tint);
        }
        return null;
    }

    private Tile tile(String id) {
        Tile cached = tileCache.get(id);
        if (cached != null) return cached;
        Tile tile = lookupTile(id);
        if (tile.sprite() != null) tileCache.put(id, tile);
        return tile;
    }

    private void selectCell(int i) {
        selected = i;
        recomputeLayout();
        searchBox.setValue(effectiveId(i));
        searchBox.setFocused(true);
        setFocused(searchBox);
        searchBox.moveCursorToEnd(false);
        searchBox.setHighlightPos(0);
        recomputeMatches(searchBox.getValue());
    }

    private void blurSearch() {
        searchBox.setFocused(false);
        if (getFocused() == searchBox) setFocused(null);
    }

    private void deselect() {
        blurSearch();
        selected = -1;
        recomputeLayout();
    }

    private void commitTyped() {
        if (selected < 0) return;
        String typed = searchBox.getValue();
        if (M7BlockOverlay.resolveBlockId(typed) != null) {
            applyToSelected(typed);
        }
    }

    private void applyToSelected(String id) {
        if (selected < 0) return;
        String[] configured = DataStore.settings.m7BlockIds;
        if (configured == null || configured.length != 9) {
            configured = new String[9];
            DataStore.settings.m7BlockIds = configured;
        }
        configured[selected] = id;
        DataStore.saveSettings();
        M7BlockOverlay.onBlocksChanged();
    }

    private void resetSelected() {
        if (selected < 0) return;
        String[] configured = DataStore.settings.m7BlockIds;
        if (configured != null && selected < configured.length) configured[selected] = null;
        DataStore.saveSettings();
        M7BlockOverlay.onBlocksChanged();
        searchBox.setValue(effectiveId(selected));
    }

    private static int openW(int cell)  { return PAD + 3 * cell + COL_GAP + LIST_W + PAD; }
    private static int panelH(int cell) { return GRID_TOP + 3 * cell + 9 + 8 + PAD + BTN_H + PAD; }

    private void recomputeLayout() {
        cell = openW(64) <= width - 8 && panelH(64) <= height - 8 ? 64 : 48;
        grid = 3 * cell;
        listRows = (grid - SEARCH_H - 4 - 2) / ROW_H;
        w = selected < 0 ? PAD + grid + PAD : openW(cell);
        h = panelH(cell);
        px = (width  - w) / 2;
        py = (height - h) / 2;
    }

    private int cellX(int col) { return px + PAD + col * cell; }
    private int cellY(int row) { return py + GRID_TOP + row * cell; }

    private int searchX()  { return px + PAD + grid + COL_GAP; }
    private int searchY()  { return py + GRID_TOP; }
    private int listY()    { return py + LIST_TOP; }
    private int listH()    { return listRows * ROW_H + 2; }
    private int readoutY() { return py + GRID_TOP + grid + 9; }
    private int btnY()     { return readoutY() + 8 + PAD; }
    private int doneX()    { return selected >= 0 ? px + PAD + RESET_W + PAD : px + PAD; }

    private int cellAt(int mx, int my) {
        int gx = px + PAD, gy = py + GRID_TOP;
        if (mx < gx || mx >= gx + grid || my < gy || my >= gy + grid) return -1;
        return ((my - gy) / cell) * 3 + ((mx - gx) / cell);
    }

    private int maxScroll() { return Math.max(0, matches.size() - listRows); }

    private String fit(String s, int maxW) {
        if (font.width(s) <= maxW) return s;
        String suffix = "...";
        return font.plainSubstrByWidth(s, Math.max(0, maxW - font.width(suffix))) + suffix;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        recomputeLayout();
        hovered = cellAt(mx, my);

        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + w / 2f, py + h / 2f);
        GuiUtil.drawPanelChrome(g, px, py, w, h, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        g.text(font, "// 3x3 Blocks", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        drawFloor(g);
        if (selected >= 0) {
            drawSearch(g, mx, my, delta);
            drawList(g, mx, my);
            GuiUtil.drawButton(g, font, px + PAD, btnY(), RESET_W, BTN_H, "Reset Selected", mx, my, ACC, C_BORDER, C_VAL_ON);
        }
        drawReadout(g);
        GuiUtil.drawButton(g, font, doneX(), btnY(), px + w - PAD - doneX(), BTN_H, "Done", mx, my, ACC, C_BORDER, C_VAL_ON);

        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    private void drawFloor(GuiGraphicsExtractor g) {
        boolean typing = searchBox.isFocused();
        for (int i = 0; i < 9; i++) {
            int cx = cellX(i % 3), cy = cellY(i / 3);

            String preview = (i == selected && typing) ? searchBox.getValue() : null;
            Tile tile = tile(preview != null ? preview : effectiveId(i));

            if (tile.sprite() == null) {
                g.fill(cx, cy, cx + cell, cy + cell, 0xFF111111);
                int tw = font.width("?");
                g.text(font, "?", cx + (cell - tw) / 2, cy + (cell - 8) / 2, C_BAD, false);
            } else {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, tile.sprite(), cx, cy, cell, cell, tile.tint());
            }
        }

        g.outline(px + PAD, py + GRID_TOP, grid, grid, C_BORDER);

        if (hovered >= 0 && hovered != selected) {
            int cx = cellX(hovered % 3), cy = cellY(hovered / 3);
            g.fill(cx, cy, cx + cell, cy + cell, 0x1A4AF068);
            g.outline(cx, cy, cell, cell, 0x804AF068);
        }
        if (selected >= 0) {
            int cx = cellX(selected % 3), cy = cellY(selected / 3);
            g.outline(cx, cy, cell, cell, ACC);
        }
    }

    private void drawSearch(GuiGraphicsExtractor g, int mx, int my, float delta) {
        int bx = searchX(), by = searchY();
        g.fill(bx, by, bx + LIST_W, by + SEARCH_H, 0xFF111111);
        g.outline(bx, by, LIST_W, SEARCH_H, searchBox.isFocused() ? ACC : C_BORDER);

        String count = matches.size() + (matches.size() == 1 ? " hit" : " hits");
        int countW = font.width(count);
        g.text(font, count, bx + LIST_W - 4 - countW, by + (SEARCH_H - 8) / 2, C_INFO, false);

        searchBox.setX(bx + 4);
        searchBox.setY(by + (SEARCH_H - 8) / 2);
        searchBox.setWidth(LIST_W - 12 - countW);
        searchBox.extractRenderState(g, mx, my, delta);
    }

    private void drawList(GuiGraphicsExtractor g, int mx, int my) {
        int dx = searchX(), dy = listY(), listH = listH();
        g.fill(dx, dy, dx + LIST_W, dy + listH, 0xFF0A0A0A);
        g.outline(dx, dy, LIST_W, listH, C_BORDER);

        if (matches.isEmpty()) {
            g.text(font, "no blocks match", dx + 4, dy + 5, C_INFO, false);
            return;
        }

        int maxScroll = maxScroll();
        listScroll = GuiUtil.clamp(listScroll, 0, maxScroll);
        int visible = Math.min(listRows, matches.size() - listScroll);
        String currentId = effectiveId(selected);

        g.enableScissor(dx + 1, dy + 1, dx + LIST_W - 1, dy + listH - 1);
        int textRightPad = (maxScroll > 0) ? 8 : 4;
        for (int i = 0; i < visible; i++) {
            int iy = dy + 1 + i * ROW_H;
            String id = matches.get(i + listScroll);
            boolean rowHov = mx >= dx && mx < dx + LIST_W && my >= iy && my < iy + ROW_H;

            if (rowHov) g.fill(dx + 1, iy, dx + LIST_W - 1, iy + ROW_H, 0xFF181818);

            int color = rowHov ? ACC : (id.equals(currentId) ? ACC_KEY : C_VAL_ON);
            g.text(font, fit(id, LIST_W - 8 - textRightPad), dx + 4, iy + (ROW_H - 8) / 2, color, false);
        }
        g.disableScissor();

        if (maxScroll > 0) {
            int trX = dx + LIST_W - 3;
            int trH = listH - 4;
            int thumbH = Math.max(10, trH * listRows / matches.size());
            int thumbY = dy + 2 + (trH - thumbH) * listScroll / maxScroll;
            g.fill(trX, dy + 2, trX + 2, dy + 2 + trH, 0xFF1A1A1A);
            g.fill(trX, thumbY,  trX + 2, thumbY + thumbH, 0xFF333333);
        }
    }

    private void drawReadout(GuiGraphicsExtractor g) {
        int x = px + PAD, y = readoutY(), maxW = w - 2 * PAD;
        int shown = selected >= 0 ? selected : hovered;
        if (shown < 0) {
            g.text(font, fit("Click a block to change it", maxW), x, y, C_INFO, false);
            return;
        }

        String tag = "Slot " + (shown + 1);
        g.text(font, tag, x, y, ACC, false);
        int idX = x + font.width(tag) + 6;
        String id = effectiveId(shown);
        if (id.startsWith("minecraft:")) id = id.substring("minecraft:".length());
        g.text(font, fit(id, maxW - (idX - x)), idX, y, C_VAL_ON, false);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() != 0) return super.mouseClicked(event, isDoubleClick);

        int dy = py + TITLE_H / 2;
        if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) {
            onClose(); return true;
        }
        if (mx < px || mx >= px + w || my < py || my >= py + h) {
            onClose(); return true;
        }

        int slot = cellAt(mx, my);
        if (slot >= 0) {
            selectCell(slot);
            return true;
        }

        int bx = searchX(), by = searchY(), ly = listY();
        if (selected >= 0 && mx >= bx && mx < bx + LIST_W && my >= by && my < by + SEARCH_H) {
            searchBox.setFocused(true);
            setFocused(searchBox);
            return true;
        }

        if (selected >= 0 && mx >= bx && mx < bx + LIST_W && my >= ly && my < ly + listH()) {
            int idx = (my - ly - 1) / ROW_H + listScroll;
            if (idx >= 0 && idx < matches.size()) {
                applyToSelected(matches.get(idx));
                searchBox.setValue(matches.get(idx));
                searchBox.moveCursorToEnd(false);
            }
            return true;
        }

        if (my >= btnY() && my < btnY() + BTN_H) {
            if (selected >= 0 && mx >= px + PAD && mx < px + PAD + RESET_W) { resetSelected(); return true; }
            if (mx >= doneX() && mx < px + w - PAD) { onClose(); return true; }
        }

        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        int bx = searchX(), ly = listY();
        if (selected >= 0 && mx >= bx && mx < bx + LIST_W && my >= ly && my < ly + listH()) {
            listScroll = GuiUtil.clamp(listScroll - GuiUtil.scrollSteps(sy), 0, maxScroll());
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (searchBox.isFocused()) {
            if (event.key() == GLFW.GLFW_KEY_ENTER) {
                commitTyped();
                blurSearch();
                return true;
            }
            if (event.key() == GLFW.GLFW_KEY_ESCAPE) {
                blurSearch();
                return true;
            }
            return super.keyPressed(event);
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE && selected >= 0) {
            deselect(); return true;
        }
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
            onClose(); return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        if (searchBox.isFocused()) commitTyped();
        Minecraft.getInstance().setScreen(parent);
    }
}
