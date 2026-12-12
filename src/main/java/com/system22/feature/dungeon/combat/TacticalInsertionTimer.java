package com.system22.feature.dungeon.combat;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import com.system22.util.ItemUtil;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;

public class TacticalInsertionTimer {

    public static final Identifier SOUND_ID = Identifier.fromNamespaceAndPath("minecraft", "item.flintandsteel.use");
    private static final float   SOUND_PITCH = 0.74603176f;
    private static final int     CLICK_WINDOW_TICKS = 10;
    private static final int     TIMER_TICKS = 60;
    private static final int     TICK_MS = 50;

    private static final AtomicInteger globalTick    = new AtomicInteger();
    private static final AtomicInteger lastClickTick = new AtomicInteger(-1);
    private static final AtomicInteger timerEndTick  = new AtomicInteger();

    public static void register() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!DataStore.settings.tacticalInsertionTimer) return InteractionResult.PASS;
            ErrorReport.run("E741", "Tactical Insertion Timer Click", () -> {
                if (isTacticalInsertion(player.getItemInHand(hand))) lastClickTick.set(globalTick.get());
            });
            return InteractionResult.PASS;
        });

        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "tactical_insertion_timer"), ErrorReport.hud("E752", "Tactical Insertion Timer HUD", (g, delta) -> {
            if (!DataStore.settings.tacticalInsertionTimer) return;
            if (timerEndTick.get() == 0) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            renderAt(g, mc, DataStore.tacticalInsertionHud.lineX(previewWidth(mc)), DataStore.tacticalInsertionHud.y, DataStore.tacticalInsertionHud.scale, false);
        }));
    }

    public static void onServerTick() {
        int tick = globalTick.incrementAndGet();
        int end = timerEndTick.get();
        if (end != 0 && tick >= end) timerEndTick.compareAndSet(end, 0);
    }

    public static void onSound(float pitch) {
        if (!DataStore.settings.tacticalInsertionTimer) return;
        if (Math.abs(pitch - SOUND_PITCH) > 1e-4f) return;
        int click = lastClickTick.get();
        if (click == -1) return;
        int tick = globalTick.get();
        if (tick - click > CLICK_WINDOW_TICKS) return;
        timerEndTick.compareAndSet(0, tick + TIMER_TICKS);
    }

    public static void onWorldLoad() {
        lastClickTick.set(-1);
        timerEndTick.set(0);
    }

    public static void onDisconnect() { onWorldLoad(); }

    private static boolean isTacticalInsertion(ItemStack stack) {
        return "TACTICAL_INSERTION".equals(ItemUtil.skyblockId(stack));
    }

    private static String cachedText = "";
    private static int cachedRemaining = Integer.MIN_VALUE;

    private static int remainingTicks() {
        return Math.max(0, timerEndTick.get() - globalTick.get());
    }

    private static String currentText() {
        int remaining = remainingTicks();
        if (remaining != cachedRemaining) {
            cachedRemaining = remaining;
            cachedText = String.format(Locale.US, "%.2f", remaining * TICK_MS / 1000.0);
        }
        return cachedText;
    }

    private static int currentColor() {
        double seconds = remainingTicks() * TICK_MS / 1000.0;
        if (seconds > 1.5) return 0xFF55FF55;
        if (seconds > 0.5) return 0xFFFFFF55;
        return 0xFFFF5555;
    }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc,
                                  float x, float y, float scale, boolean editMode) {
        String txt = editMode ? "3.00" : currentText();
        int col   = editMode ? 0xFF55FF55 : currentColor();
        GuiUtil.drawScaled(g, mc, txt, x, y, scale, col, true);
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        renderAt(g, mc, DataStore.tacticalInsertionHud.lineX(previewWidth(mc)), DataStore.tacticalInsertionHud.y, DataStore.tacticalInsertionHud.scale, true);
    }

    public static int previewWidth(Minecraft mc) { return mc.font.width("3.00"); }
}
