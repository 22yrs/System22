package com.system22.auth;

import com.system22.util.Warn;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class LockoutScreen extends Screen {

    private final Component title;
    private final Component sub1;
    private final Component sub2;
    private final Component uuidLine;

    public LockoutScreen() {
        super(Component.literal("System22 Access Denied"));
        String reason = CoreLoader.failureReason();
        this.title = Component.literal("ACCESS DENIED").withStyle(s -> s.withBold(true));
        this.sub1  = Component.literal(reason != null ? reason : "System22 is not authorized for this account.");
        this.sub2  = Component.literal("Contact 22yrs to be added to the whitelist.");
        Component uuid = null;
        try {
            uuid = Component.literal("UUID: " + Minecraft.getInstance().getUser().getProfileId());
        } catch (Throwable t) {
            Warn.once("LockoutScreen.uuid", t);
        }
        this.uuidLine = uuid;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0xFF000000);

        int cx = this.width / 2;
        int cy = this.height / 2;
        g.centeredText(this.font, title, cx, cy - 20, 0xFFFF5555);
        g.centeredText(this.font, sub1, cx, cy + 4,  0xFFFFFFFF);
        g.centeredText(this.font, sub2, cx, cy + 18, 0xFFAAAAAA);

        if (uuidLine != null) g.centeredText(this.font, uuidLine, cx, this.height - 14, 0xFF555555);
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return false; }
}
