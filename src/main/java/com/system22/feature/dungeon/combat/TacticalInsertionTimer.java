package com.system22.feature.dungeon.combat;

import com.system22.data.DataStore;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

public class TacticalInsertionTimer {

    private static final String  SOUND_ID    = "minecraft:item.flintandsteel.use";
    private static final float   SOUND_PITCH = 0.74603176f;
    private static final int     CLICK_WINDOW_TICKS = 10;
    private static final int     TIMER_TICKS = 60;
    private static final int     TICK_MS = 50;

    private static volatile int globalTick = 0;
    private static int lastClickTick = -1;
    private static int timerEndTick  = 0;

    public static void register() {
        UseItemCallback.EVENT.register((player, world, hand) -> {
            if (!DataStore.settings.tacticalInsertionTimer) return InteractionResult.PASS;
            ItemStack stack = player.getItemInHand(hand);
            if (isTacticalInsertion(stack)) lastClickTick = globalTick;
            return InteractionResult.PASS;
        });

        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.tacticalInsertionTimer) return;
            if (timerEndTick == 0) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui) return;
            renderAt(g, mc, DataStore.tacticalX, DataStore.tacticalY, DataStore.tacticalScale, false);
        });
    }

    public static void onServerTick() {
        globalTick++;
        if (timerEndTick != 0 && globalTick >= timerEndTick) timerEndTick = 0;
    }

    public static void onSound(String id, float pitch) {
        if (!DataStore.settings.tacticalInsertionTimer) return;
        if (!SOUND_ID.equals(id)) return;
        if (Math.abs(pitch - SOUND_PITCH) > 1e-4f) return;
        if (timerEndTick != 0 || lastClickTick == -1) return;
        if (globalTick - lastClickTick > CLICK_WINDOW_TICKS) return;
        timerEndTick = globalTick + TIMER_TICKS;
    }

    public static void onWorldLoad() {
        lastClickTick = -1;
        timerEndTick  = 0;
    }

    public static void onDisconnect() { onWorldLoad(); }

    private static boolean isTacticalInsertion(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return false;
        CompoundTag tag = cd.copyTag();
        return tag.getString("id")
            .or(() -> tag.getCompound("ExtraAttributes").flatMap(e -> e.getString("id")))
            .map("TACTICAL_INSERTION"::equals)
            .orElse(false);
    }

    private static String currentText() {
        int remaining = Math.max(0, timerEndTick - globalTick);
        double seconds = remaining * TICK_MS / 1000.0;
        return String.format("%.2f", seconds);
    }

    private static int currentColor() {
        double seconds = Math.max(0, timerEndTick - globalTick) * TICK_MS / 1000.0;
        if (seconds > 1.5) return 0xFF55FF55;
        if (seconds > 0.5) return 0xFFFFFF55;
        return 0xFFFF5555;
    }

    private static void renderAt(GuiGraphics g, Minecraft mc,
                                  float x, float y, float scale, boolean editMode) {
        String txt = editMode ? "3.00" : currentText();
        int col   = editMode ? 0xFF55FF55 : currentColor();
        GuiUtil.drawScaled(g, mc, txt, x, y, scale, col, false);
    }

    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        renderAt(g, mc, DataStore.tacticalX, DataStore.tacticalY, DataStore.tacticalScale, true);
    }

    public static int previewWidth(Minecraft mc) { return mc.font.width("3.00"); }
}
