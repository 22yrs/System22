package com.system22.gui.misc;

import com.mojang.blaze3d.platform.InputConstants;
import com.system22.feature.dev.streamchat.StreamChat;
import com.system22.feature.dev.streamchat.StreamChatConfig;
import com.system22.util.GuiUtil;
import com.system22.util.OpenAnim;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

public class StreamChatConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;
    private static final int C_INFO     = 0xFF888888;

    private static final int ACC        = 0xFFA970FF;
    private static final int ACC_KEY    = 0xFF8BE9FD;

    private static final int W          = 540;
    private static final int TITLE_H    = 22;
    private static final int PAD        = 10;
    private static final int ROW_H      = 22;
    private static final int LABEL_X    = 18;
    private static final int VAL_X      = 330;
    private static final int VAL_W      = 190;
    private static final int BTN_H      = 16;

    private final Screen parent;
    private int px, py, panelH;
    private final List<Row> rows = new ArrayList<>();

    private EditBox twitchBox;
    private EditBox youtubeBox;

    private final OpenAnim openAnim = new OpenAnim();

    public StreamChatConfigScreen(Screen parent) {
        super(Component.literal("Stream Chat"));
        this.parent = parent;
        buildRows();
    }

    private void buildRows() {
        StreamChatConfig c = StreamChatConfig.get();
        rows.clear();

        rows.add(Row.toggle("Stream Chat", () -> c.enabled, v -> { c.enabled = v; StreamChat.reload(); }, null));

        rows.add(Row.header("twitch"));
        rows.add(Row.toggle("Read Twitch Chat", () -> c.twitchEnabled, v -> c.twitchEnabled = v, null));
        rows.add(Row.text("Channel", Field.TWITCH, () -> c.twitchEnabled));

        rows.add(Row.header("youtube"));
        rows.add(Row.toggle("Read YouTube Chat", () -> c.youtubeEnabled, v -> c.youtubeEnabled = v, null));
        rows.add(Row.text("Video / Channel", Field.YOUTUBE, () -> c.youtubeEnabled));
        rows.add(Row.info("Video id, watch link, /live link or @handle", () -> c.youtubeEnabled));

        rows.add(Row.header("emotes"));
        rows.add(Row.toggle("Show Emotes", () -> c.showEmotes,    v -> c.showEmotes = v, null));
        rows.add(Row.toggle("Animate",     () -> c.animateEmotes, v -> c.animateEmotes = v, () -> c.showEmotes));
        rows.add(Row.number("Emote Size",
                () -> String.format(Locale.ROOT, "%.2fx", c.emoteScale),
                d -> c.emoteScale = clamp(c.emoteScale + d * 0.05f, 0.6f, 2.5f),
                () -> c.showEmotes));

        rows.add(Row.header("chat line"));
        rows.add(Row.toggle("Platform Tag",    () -> c.showPrefix,   v -> c.showPrefix = v, null));
        rows.add(Row.toggle("Hide ! Commands", () -> c.hideCommands, v -> c.hideCommands = v, null));
        rows.add(Row.toggle("Filter Swearing", () -> c.filterProfanity, v -> c.filterProfanity = v, null));
        rows.add(Row.info("Slurs are always removed, filter or not", null));
        rows.add(Row.number("Lines / Second",
                () -> String.valueOf(c.rateLimitPerSecond),
                d -> c.rateLimitPerSecond = (int) clamp(c.rateLimitPerSecond + d, 1, 40),
                null));

        rows.add(Row.header("connection"));
        rows.add(Row.action(() -> StreamChat.isRunning() ? "Disconnect" : "Connect",
                () -> { if (StreamChat.isRunning()) StreamChat.stop(); else StreamChat.start(); }));
        rows.add(Row.status());
    }

    private static float clamp(float v, float lo, float hi) { return Math.max(lo, Math.min(hi, v)); }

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

    @Override
    protected void init() {
        StreamChatConfig c = StreamChatConfig.get();
        recomputeLayout();

        twitchBox = makeBox(c.twitchChannel, s -> c.twitchChannel = s.trim());
        youtubeBox = makeBox(c.youtubeVideo, s -> c.youtubeVideo = s.trim());
    }

    private EditBox makeBox(String value, Consumer<String> onType) {
        EditBox box = new EditBox(font, 0, 0, 10, 10, Component.empty());
        box.setBordered(false);
        box.setMaxLength(120);
        box.setValue(value == null ? "" : value);
        box.moveCursorToStart(false);
        box.setResponder(onType::accept);
        addWidget(box);
        return box;
    }

    private void focus(EditBox box) {
        blurAll();
        box.setFocused(true);
        setFocused(box);
        box.moveCursorToEnd(false);
    }

    private void blurAll() {
        if (twitchBox != null)  twitchBox.setFocused(false);
        if (youtubeBox != null) youtubeBox.setFocused(false);
        setFocused(null);
    }

    private void recomputeLayout() {
        List<Row> v = visibleRows();
        panelH = TITLE_H + PAD + v.size() * ROW_H + PAD + BTN_H + PAD;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        recomputeLayout();
        g.fill(0, 0, width, height, 0x80000000);
        openAnim.push(g, px + W / 2f, py + panelH / 2f);
        GuiUtil.drawPanelChrome(g, px, py, W, panelH, TITLE_H, C_BORDER, C_BG, C_TITLEBAR);
        g.text(font, "// Stream Chat", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        List<Row> v = visibleRows();
        for (int i = 0; i < v.size(); i++) {
            Row r = v.get(i);
            int ry = py + TITLE_H + PAD + i * ROW_H;
            int textY = ry + (ROW_H - 8) / 2;

            boolean interactive = r.type != Row.Type.INFO && r.type != Row.Type.HEADER
                                && r.type != Row.Type.STATUS;
            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H;
            if (rowHov && interactive) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            switch (r.type) {
                case HEADER -> g.text(font, "// " + r.label, px + PAD, textY, 0xFF4A4A4A, false);

                case TOGGLE -> {
                    g.text(font, "*",     px + PAD,     textY, ACC,     false);
                    g.text(font, r.label, px + LABEL_X, textY, ACC_KEY, false);
                    boolean on = r.getBool.getAsBoolean();
                    String  s  = on ? "ON" : "OFF";
                    int     sx = px + VAL_X + (VAL_W - font.width(s)) / 2;
                    g.text(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
                    if (hoverVal(mx, my, ry)) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
                }

                case NUMBER -> {
                    g.text(font, "*",     px + PAD,     textY, ACC,     false);
                    g.text(font, r.label, px + LABEL_X, textY, ACC_KEY, false);
                    String s = r.getText.get();
                    g.text(font, "-", px + VAL_X + 6, textY, C_INFO, false);
                    g.text(font, "+", px + VAL_X + VAL_W - 12, textY, C_INFO, false);
                    g.text(font, s, px + VAL_X + (VAL_W - font.width(s)) / 2, textY, C_VAL_ON, false);
                    if (hoverVal(mx, my, ry)) g.fill(px + VAL_X, ry + ROW_H - 2, px + VAL_X + VAL_W, ry + ROW_H - 1, ACC);
                }

                case TEXT -> {
                    EditBox box = boxFor(r.field);
                    g.text(font, "*",     px + PAD,     textY, ACC,     false);
                    g.text(font, r.label, px + LABEL_X, textY, ACC_KEY, false);
                    int bx = px + VAL_X, bw = VAL_W, bh = ROW_H - 4, by = ry + 2;
                    boolean focused = box != null && box.isFocused();
                    g.fill(bx, by, bx + bw, by + bh, 0xFF111111);
                    g.outline(bx, by, bw, bh, focused ? ACC : C_BORDER);
                    if (box != null) {
                        box.setX(bx + 4);
                        box.setY(by + (bh - 8) / 2);
                        box.setWidth(bw - 8);
                        box.extractRenderState(g, mx, my, delta);
                    }
                }

                case ACTION -> {
                    String s = r.getText.get();
                    GuiUtil.drawButton(g, font, px + LABEL_X, ry + 3, VAL_W, ROW_H - 6,
                            s, mx, my, ACC, C_BORDER, C_VAL_ON);
                }

                case STATUS -> g.text(font, StreamChat.statusLine(), px + LABEL_X, textY, C_INFO, false);

                case INFO -> g.text(font, r.label, px + LABEL_X, textY, C_INFO, false);
            }
        }

        int btnY = py + panelH - PAD - BTN_H;
        GuiUtil.drawButton(g, font, px + PAD, btnY, W - 2 * PAD, BTN_H, "Done", mx, my, ACC, C_BORDER, C_VAL_ON);

        openAnim.pop(g);
        super.extractRenderState(g, mx, my, delta);
    }

    private boolean hoverVal(int mx, int my, int ry) {
        return mx >= px + VAL_X && mx < px + VAL_X + VAL_W && my >= ry && my < ry + ROW_H;
    }

    private EditBox boxFor(Field f) {
        return f == Field.TWITCH ? twitchBox : youtubeBox;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) return super.mouseClicked(event, isDoubleClick);

        int dy = py + TITLE_H / 2;
        if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }
        if (mx < px || mx >= px + W || my < py || my >= py + panelH)       { onClose(); return true; }

        List<Row> v = visibleRows();
        for (int i = 0; i < v.size(); i++) {
            Row r = v.get(i);
            int ry = py + TITLE_H + PAD + i * ROW_H;
            if (my < ry || my >= ry + ROW_H) continue;

            switch (r.type) {
                case TEXT -> {
                    if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                        EditBox box = boxFor(r.field);
                        if (box != null) focus(box);
                        return true;
                    }
                }
                case TOGGLE -> {
                    blurAll();
                    if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                        r.setBool.accept(!r.getBool.getAsBoolean());
                        StreamChatConfig.save();
                        return true;
                    }
                }
                case NUMBER -> {
                    blurAll();
                    if (mx >= px + VAL_X && mx < px + VAL_X + VAL_W) {
                        r.step.accept(mx < px + VAL_X + VAL_W / 2 ? -1 : 1);
                        StreamChatConfig.save();
                        return true;
                    }
                }
                case ACTION -> {
                    blurAll();
                    if (mx >= px + LABEL_X && mx < px + LABEL_X + VAL_W) {
                        StreamChatConfig.save();
                        r.onClick.run();
                        return true;
                    }
                }
                default -> { }
            }
        }

        blurAll();
        int btnY = py + panelH - PAD - BTN_H;
        if (my >= btnY && my < btnY + BTN_H && mx >= px + PAD && mx < px + W - PAD) { onClose(); return true; }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        boolean typing = (twitchBox != null && twitchBox.isFocused())
                      || (youtubeBox != null && youtubeBox.isFocused());
        if (typing) {
            if (event.key() == InputConstants.KEY_RETURN || event.key() == InputConstants.KEY_ESCAPE) {
                StreamChatConfig.save();
                blurAll();
                return true;
            }
            return super.keyPressed(event);
        }
        if (event.key() == InputConstants.KEY_ESCAPE || event.key() == InputConstants.KEY_RETURN) {
            onClose(); return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        StreamChatConfig.save();
        Minecraft.getInstance().gui.setScreen(parent);
    }

    private enum Field { TWITCH, YOUTUBE }

    private static final class Row {
        enum Type { TOGGLE, TEXT, NUMBER, ACTION, HEADER, INFO, STATUS }

        final Type type;
        final String label;
        final BooleanSupplier visible;
        BooleanSupplier getBool;
        Consumer<Boolean> setBool;
        Supplier<String> getText;
        IntConsumer step;
        Runnable onClick;
        Field field;

        private Row(Type t, String label, BooleanSupplier visible) {
            this.type = t; this.label = label; this.visible = visible;
        }

        static Row toggle(String label, BooleanSupplier g, Consumer<Boolean> s, BooleanSupplier vis) {
            Row r = new Row(Type.TOGGLE, label, vis);
            r.getBool = g; r.setBool = s;
            return r;
        }

        static Row text(String label, Field field, BooleanSupplier vis) {
            Row r = new Row(Type.TEXT, label, vis);
            r.field = field;
            return r;
        }

        static Row number(String label, Supplier<String> get,
                          IntConsumer step, BooleanSupplier vis) {
            Row r = new Row(Type.NUMBER, label, vis);
            r.getText = get; r.step = step;
            return r;
        }

        static Row action(Supplier<String> label, Runnable onClick) {
            Row r = new Row(Type.ACTION, "", null);
            r.getText = label; r.onClick = onClick;
            return r;
        }

        static Row header(String label)  { return new Row(Type.HEADER, label, null); }
        static Row status()              { return new Row(Type.STATUS, "", null); }
        static Row info(String label, BooleanSupplier vis) { return new Row(Type.INFO, label, vis); }
    }
}
