package com.system22.auth;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public class LockoutScreen extends Screen {

    public LockoutScreen() {
        super(Component.literal("System22 Access Denied"));
    }

    @Override
    protected void init() {
        // No widgets — nothing clickable.
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        g.fill(0, 0, this.width, this.height, 0xFF000000);

        String title = "ACCESS DENIED";
        String sub1  = "System22 is not authorized for this account.";
        String sub2  = "Contact 22yrs to be added to the whitelist.";
        int cx = this.width / 2;
        int cy = this.height / 2;
        g.drawCenteredString(this.font, Component.literal(title).withStyle(s -> s.withBold(true)), cx, cy - 20, 0xFFFF5555);
        g.drawCenteredString(this.font, Component.literal(sub1), cx, cy + 4,  0xFFFFFFFF);
        g.drawCenteredString(this.font, Component.literal(sub2), cx, cy + 18, 0xFFAAAAAA);

        try {
            String uuidLine = "UUID: " + Minecraft.getInstance().getUser().getProfileId();
            g.drawCenteredString(this.font, Component.literal(uuidLine), cx, this.height - 14, 0xFF555555);
        } catch (Throwable ignored) {}
    }

    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return false; }
}
