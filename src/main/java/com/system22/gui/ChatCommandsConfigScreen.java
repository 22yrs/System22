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

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

public class ChatCommandsConfigScreen extends Screen {

    private static final int C_BG       = 0xFF0D0D0D;
    private static final int C_BORDER   = 0xFF1C1C1C;
    private static final int C_TITLEBAR = 0xFF141414;
    private static final int C_VAL_ON   = 0xFFD8D8D8;
    private static final int C_VAL_OFF  = 0xFF3A1818;

    private static final int ACC      = 0xFFBD93F9;
    private static final int ACC_KEY  = 0xFF8BE9FD;

    private static final int W        = 460;
    private static final int TITLE_H  = 22;
    private static final int PAD      = 10;
    private static final int ROW_H    = 18;
    private static final int HEADER_H = 12;
    private static final int LABEL_X  = 18;
    private static final int PARTY_X  = 240;
    private static final int PRIV_X   = 350;
    private static final int VAL_W    = 90;
    private static final int BTN_H    = 16;

    private final Screen parent;
    private int px, py, panelH, bodyTop, bodyH, maxScroll;
    private int scroll = 0;

    private static final class CmdRow {
        final String label;
        final BooleanSupplier getParty; final Consumer<Boolean> setParty;
        final BooleanSupplier getPriv;  final Consumer<Boolean> setPriv;
        CmdRow(String label,
               BooleanSupplier getParty, Consumer<Boolean> setParty,
               BooleanSupplier getPriv,  Consumer<Boolean> setPriv) {
            this.label = label;
            this.getParty = getParty; this.setParty = setParty;
            this.getPriv = getPriv;   this.setPriv = setPriv;
        }
    }

    private final CmdRow[] rows = {
        row("All Invite",
            () -> DataStore.settings.partyAllInvite,    v -> DataStore.settings.partyAllInvite = v,
            () -> DataStore.settings.privAllInvite,     v -> DataStore.settings.privAllInvite = v),
        row("Disband",
            () -> DataStore.settings.partyDisband,      v -> DataStore.settings.partyDisband = v,
            () -> DataStore.settings.privDisband,       v -> DataStore.settings.privDisband = v),
        row("Kick",
            () -> DataStore.settings.partyKick,         v -> DataStore.settings.partyKick = v,
            () -> DataStore.settings.privKick,          v -> DataStore.settings.privKick = v),
        row("Invite",
            () -> DataStore.settings.partyInvite,       v -> DataStore.settings.partyInvite = v,
            () -> DataStore.settings.privInvite,        v -> DataStore.settings.privInvite = v),
        row("Instance Commands",
            () -> DataStore.settings.partyInstance,     v -> DataStore.settings.partyInstance = v,
            () -> DataStore.settings.privInstance,      v -> DataStore.settings.privInstance = v),
        row("Time / Clock",
            () -> DataStore.settings.partyTime,         v -> DataStore.settings.partyTime = v,
            () -> DataStore.settings.privTime,          v -> DataStore.settings.privTime = v),
        row("FPS",
            () -> DataStore.settings.partyFps,          v -> DataStore.settings.partyFps = v,
            () -> DataStore.settings.privFps,           v -> DataStore.settings.privFps = v),
        row("TPS",
            () -> DataStore.settings.partyTps,          v -> DataStore.settings.partyTps = v,
            () -> DataStore.settings.privTps,           v -> DataStore.settings.privTps = v),
        row("Ping",
            () -> DataStore.settings.partyPing,         v -> DataStore.settings.partyPing = v,
            () -> DataStore.settings.privPing,          v -> DataStore.settings.privPing = v),
        row("Personal Best",
            () -> DataStore.settings.partyPb,           v -> DataStore.settings.partyPb = v,
            () -> DataStore.settings.privPb,            v -> DataStore.settings.privPb = v),
        row("Stats",
            () -> DataStore.settings.partyStats,        v -> DataStore.settings.partyStats = v,
            () -> DataStore.settings.privStats,         v -> DataStore.settings.privStats = v),
        row("Cata Level",
            () -> DataStore.settings.partyCata,         v -> DataStore.settings.partyCata = v,
            () -> DataStore.settings.privCata,          v -> DataStore.settings.privCata = v),
        row("Runs Til Cata",
            () -> DataStore.settings.partyRtc,          v -> DataStore.settings.partyRtc = v,
            () -> DataStore.settings.privRtc,           v -> DataStore.settings.privRtc = v),
        row("Runs Til Class Average",
            () -> DataStore.settings.partyRtca,         v -> DataStore.settings.partyRtca = v,
            () -> DataStore.settings.privRtca,          v -> DataStore.settings.privRtca = v),
        row("Class Levels",
            () -> DataStore.settings.partyClassAverage, v -> DataStore.settings.partyClassAverage = v,
            () -> DataStore.settings.privClassAverage,  v -> DataStore.settings.privClassAverage = v),
        row("Secrets",
            () -> DataStore.settings.partySecrets,      v -> DataStore.settings.partySecrets = v,
            () -> DataStore.settings.privSecrets,       v -> DataStore.settings.privSecrets = v),
        row("Magic Power",
            () -> DataStore.settings.partyMp,           v -> DataStore.settings.partyMp = v,
            () -> DataStore.settings.privMp,            v -> DataStore.settings.privMp = v),
        row("Runs",
            () -> DataStore.settings.partyRuns,         v -> DataStore.settings.partyRuns = v,
            () -> DataStore.settings.privRuns,          v -> DataStore.settings.privRuns = v),
        row("Gay",
            () -> DataStore.settings.partyGay,          v -> DataStore.settings.partyGay = v,
            () -> DataStore.settings.privGay,           v -> DataStore.settings.privGay = v),
        row("Cookie",
            () -> DataStore.settings.partyCookie,       v -> DataStore.settings.partyCookie = v,
            () -> DataStore.settings.privCookie,        v -> DataStore.settings.privCookie = v),
        row("Racism",
            () -> DataStore.settings.partyRacism,       v -> DataStore.settings.partyRacism = v,
            () -> DataStore.settings.privRacism,        v -> DataStore.settings.privRacism = v)
    };

    private static CmdRow row(String label,
                              BooleanSupplier gp, Consumer<Boolean> sp,
                              BooleanSupplier gv, Consumer<Boolean> sv) {
        return new CmdRow(label, gp, sp, gv, sv);
    }

    public ChatCommandsConfigScreen(Screen parent) {
        super(Component.literal("Chat Commands"));
        this.parent = parent;
    }

    @Override public boolean isPauseScreen()    { return false; }
    @Override public boolean shouldCloseOnEsc() { return false; }

    @Override
    protected void init() { recomputeLayout(); }

    private void recomputeLayout() {
        int fullBody = rows.length * ROW_H;
        int chrome   = TITLE_H + PAD + HEADER_H + PAD + BTN_H + PAD;
        int maxBody  = height - chrome - 40;
        bodyH    = Math.min(fullBody, Math.max(ROW_H, maxBody));
        maxScroll = Math.max(0, fullBody - bodyH);
        scroll   = Math.max(0, Math.min(maxScroll, scroll));
        panelH   = chrome + bodyH;
        px = (width  - W) / 2;
        py = (height - panelH) / 2;
        bodyTop = py + TITLE_H + PAD + HEADER_H;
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
        g.drawString(font, "// Chat Commands", px + 54, py + (TITLE_H - 8) / 2, ACC, false);

        int headerY = py + TITLE_H + PAD;
        g.drawString(font, "Party",
                px + PARTY_X + (VAL_W - font.width("Party")) / 2, headerY, 0xFF666666, false);
        g.drawString(font, "Private",
                px + PRIV_X + (VAL_W - font.width("Private")) / 2, headerY, 0xFF666666, false);

        g.enableScissor(px + 1, bodyTop, px + W - 1, bodyTop + bodyH);
        for (int i = 0; i < rows.length; i++) {
            var rw  = rows[i];
            int ry  = bodyTop - scroll + i * ROW_H;
            if (ry + ROW_H <= bodyTop || ry >= bodyTop + bodyH) continue;
            int textY = ry + (ROW_H - 8) / 2;

            boolean rowHov = mx >= px + 2 && mx < px + W - 2 && my >= ry && my < ry + ROW_H
                          && my >= bodyTop && my < bodyTop + bodyH;
            if (rowHov) g.fill(px + 2, ry, px + W - 2, ry + ROW_H, 0xFF111111);

            g.drawString(font, "*",       px + PAD,     textY, ACC,     false);
            g.drawString(font, rw.label,  px + LABEL_X, textY, ACC_KEY, false);

            drawToggle(g, px + PARTY_X, ry, textY, rw.getParty.getAsBoolean(), mx, my);
            drawToggle(g, px + PRIV_X,  ry, textY, rw.getPriv.getAsBoolean(),  mx, my);
        }
        g.disableScissor();

        if (maxScroll > 0) {
            int trX  = px + W - 3;
            int thH  = Math.max(12, bodyH * bodyH / (rows.length * ROW_H));
            int thY  = bodyTop + (bodyH - thH) * scroll / maxScroll;
            g.fill(trX, bodyTop, trX + 2, bodyTop + bodyH, 0xFF1A1A1A);
            g.fill(trX, thY,     trX + 2, thY + thH,       0xFF333333);
        }

        int doneY = py + panelH - PAD - BTN_H;
        drawButton(g, px + PAD, doneY, W - 2 * PAD, BTN_H, "Done", mx, my);
        openAnim.pop(g);
        super.render(g, mx, my, delta);
    }

    private void drawToggle(GuiGraphics g, int colX, int ry, int textY, boolean on, int mx, int my) {
        String s = on ? "ON" : "OFF";
        int    sx = colX + (VAL_W - font.width(s)) / 2;
        boolean hov = mx >= colX && mx < colX + VAL_W && my >= ry && my < ry + ROW_H
                   && my >= bodyTop && my < bodyTop + bodyH;
        g.drawString(font, s, sx, textY, on ? C_VAL_ON : C_VAL_OFF, false);
        if (hov) g.fill(colX, ry + ROW_H - 2, colX + VAL_W, ry + ROW_H - 1, ACC);
    }

    private void drawButton(GuiGraphics g, int x, int y, int w, int h, String txt, int mx, int my) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + h;
        g.fill(x, y, x + w, y + h, hov ? 0xFF1A1A1A : 0xFF111111);
        g.renderOutline(x, y, w, h, hov ? ACC : C_BORDER);
        int tw = font.width(txt);
        g.drawString(font, txt, x + (w - tw) / 2, y + (h - 8) / 2, hov ? ACC : C_VAL_ON, false);
    }

    private static void drawCircle(GuiGraphics g, int cx, int cy, int color) {
        g.fill(cx - 2, cy - 1, cx + 3, cy + 2, color);
        g.fill(cx - 1, cy - 2, cx + 2, cy + 3, color);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double sx, double sy) {
        if (mx >= px && mx < px + W && my >= bodyTop && my < bodyTop + bodyH) {
            scroll = (int) Math.max(0, Math.min(maxScroll, scroll - sy * 16));
            return true;
        }
        return super.mouseScrolled(mx, my, sx, sy);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean isDoubleClick) {
        int mx = (int) event.x(), my = (int) event.y();
        if (event.button() == 0) {
            int dy = py + TITLE_H / 2;
            if (my >= dy - 4 && my <= dy + 4 && mx >= px + 8 && mx <= px + 17) { onClose(); return true; }

            int doneY = py + panelH - PAD - BTN_H;
            if (mx >= px + PAD && mx < px + W - PAD && my >= doneY && my < doneY + BTN_H) {
                onClose(); return true;
            }

            if (my >= bodyTop && my < bodyTop + bodyH) {
                for (int i = 0; i < rows.length; i++) {
                    int ry = bodyTop - scroll + i * ROW_H;
                    if (my < ry || my >= ry + ROW_H) continue;
                    var rw = rows[i];
                    if (mx >= px + PARTY_X && mx < px + PARTY_X + VAL_W) {
                        rw.setParty.accept(!rw.getParty.getAsBoolean());
                        DataStore.saveSettings();
                        return true;
                    }
                    if (mx >= px + PRIV_X && mx < px + PRIV_X + VAL_W) {
                        rw.setPriv.accept(!rw.getPriv.getAsBoolean());
                        DataStore.saveSettings();
                        return true;
                    }
                    return true;
                }
                return true;
            }

            if (mx < px || mx >= px + W || my < py || my >= py + panelH) { onClose(); return true; }
        }
        return super.mouseClicked(event, isDoubleClick);
    }

    @Override
    public boolean keyPressed(KeyEvent event) {
        if (event.key() == GLFW.GLFW_KEY_ESCAPE || event.key() == GLFW.GLFW_KEY_ENTER) {
            onClose(); return true;
        }
        return super.keyPressed(event);
    }

    @Override
    public void onClose() {
        DataStore.saveSettings();
        Minecraft.getInstance().setScreen(parent);
    }
}
