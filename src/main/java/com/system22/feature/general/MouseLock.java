package com.system22.feature.general;

import com.mojang.brigadier.CommandDispatcher;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.Location;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;

import java.util.regex.Pattern;

public class MouseLock {

    private static final String SPAWN_SET = "Your spawn location has been set!";
    private static final String LABEL     = "Mouse Locked";
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private static final int OUT_GRACE_TICKS = 20;

    private static boolean locked = false;
    private static int outTicks = 0;

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "mouse_lock"), ErrorReport.hud("E766", "Mouse Lock HUD", (g, delta) -> {
            if (!locked || !DataStore.settings.mouseLockIndicator) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            renderForEdit(g, mc);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E732", "Mouse Lock", client -> tick()));
    }

    public static void registerCommand(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        ErrorReport.command("E428", "Mouse Lock Command", dispatcher.register(ClientCommands.literal("mouselock").executes(ctx -> { toggle(); return 1; })));
    }

    public static boolean isLocked() {
        return locked;
    }

    private static boolean isWarpGarden(String command) {
        String[] parts = WHITESPACE.split(command.trim());
        return parts.length == 2 && parts[0].equalsIgnoreCase("warp") && parts[1].equalsIgnoreCase("garden");
    }

    public static void onCommand(String command) {
        if (locked || !DataStore.settings.mouseLock) return;
        if (!isWarpGarden(command)) return;
        if (Location.inGarden()) setLocked(true);
    }

    public static void onChatMessage(String msg) {
        if (!locked) return;
        String plain = ChatFormatting.stripFormatting(msg).trim();
        if (SPAWN_SET.equals(plain)) setLocked(false);
        else if (plain.startsWith("Your spawn location")) ErrorReport.alert("E1508", "Mouse Lock", "unlock line not understood: " + plain);
    }

    private static void tick() {
        if (!locked) {
            outTicks = 0;
            return;
        }
        if (!DataStore.settings.mouseLock) {
            setLocked(false);
            return;
        }
        if (Location.inGarden()) {
            outTicks = 0;
            return;
        }
        if (++outTicks >= OUT_GRACE_TICKS) setLocked(false);
    }

    private static void toggle() {
        if (!DataStore.settings.mouseLock) {
            ChatUtil.msg("§cMouse Lock is off | Turn it on in /22");
            return;
        }
        if (!locked && !Location.inGarden()) {
            ChatUtil.msg("§cMouse Lock only works on the Garden");
            return;
        }
        setLocked(!locked);
    }

    private static void setLocked(boolean value) {
        locked = value;
        ChatUtil.msg(value ? "§aMouse locked" : "§eMouse unlocked");
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        GuiUtil.drawScaled(g, mc, LABEL, DataStore.mouseLockHud.lineX(previewWidth(mc)), DataStore.mouseLockHud.y, DataStore.mouseLockHud.scale,
                DataStore.settings.mouseLockColor, true);
    }

    public static int previewWidth(Minecraft mc) {
        return mc.font.width(LABEL);
    }
}
