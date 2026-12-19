package com.system22.feature.dungeon.combat;

import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonPlayers;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.util.ErrorReport;
import com.system22.util.GuiUtil;
import com.system22.util.PacketClock;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.phys.Vec3;

import java.util.Arrays;

public final class VenomousStacks {

    private VenomousStacks() {}

    private static final int    MAX = 40;
    private static final long   LAST_MS = 5_000;
    private static final long   RESET_MS = 4_900;
    private static final long   FEROCITY_MS = 600;
    private static final long   MATCH_MS = 60;
    private static final double SOUND_RANGE = 2.5;
    private static final double TRAIL_RANGE = 4;
    private static final int    RED_TENTHS = 20;
    private static final long   NEVER = Long.MIN_VALUE / 2;
    private static final String PREVIEW = text(23, 42);

    private static boolean active;
    private static int     stacks;
    private static long    hitAt = NEVER;
    private static long    soundAt = NEVER;
    private static long    trailStart = NEVER;
    private static long    trailAt = NEVER;
    private static boolean trailUsed;
    private static final Vec3[] spots = new Vec3[6];
    private static int     spotAt;

    private static int     cachedKey = -1;
    private static String  cachedText = "";

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "venomous_stacks"), ErrorReport.hud("E1430", "Venomous Stacks HUD", (g, delta) -> {
            if (!on() || stacks == 0) return;
            long left = hitAt + LAST_MS - PacketClock.ms();
            if (left <= 0) {
                stacks = 0;
                return;
            }
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden()) return;
            String text = currentText((int) ((left + 99) / 100));
            GuiUtil.drawScaled(g, mc, text, DataStore.venomousStacksHud.lineX(previewWidth(mc), mc.font.width(text)), DataStore.venomousStacksHud.y, DataStore.venomousStacksHud.scale, 0xFFFFFFFF, true);
        }));
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E1433", "Venomous Stacks Position", mc -> {
            if (!on() || mc.player == null) return;
            spots[spotAt] = mc.player.position();
            spotAt = (spotAt + 1) % spots.length;
        }));
    }

    private static boolean on() { return active && DataStore.settings.venomousStacks; }

    public static void onChatMessage(String msg) {
        if (!DataStore.settings.venomousStacks || msg == null || !msg.contains("[BOSS] ")) return;
        if (msg.contains("Storm: Pathetic Maxor") || msg.contains("Necron: Finally, I heard so much about you")
                || msg.contains("Necron: You went further than any human")) {
            active = DungeonState.floorNumber() == 7;
        } else if (msg.contains("Storm: I should have known that I stood no chance") || msg.contains("Necron: All this, for nothing")
                || msg.contains("Wither King: You... again?")) {
            reset();
        }
    }

    public static void onSound(ClientboundSoundPacket packet) {
        if (!on()) return;
        if (packet.getSound().value() == SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR) {
            ferocity(packet);
            return;
        }
        if (packet.getSound().value() != SoundEvents.WITHER_HURT) return;
        if (Math.abs(packet.getVolume() - 1) > 1e-3f || Math.abs(packet.getPitch() - 1) > 1e-3f) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || closestSqr(packet.getX(), packet.getY(), packet.getZ()) > SOUND_RANGE * SOUND_RANGE) return;
        soundAt = PacketClock.ms();
        if (!trailUsed && soundAt - trailAt <= MATCH_MS) hit(player);
    }

    public static void onParticle(ClientboundLevelParticlesPacket packet) {
        if (!on() || packet.particle().getType() != ParticleTypes.FIREWORK || packet.count() != 1) return;
        if (packet.xDist() != 0 || packet.yDist() != 0 || packet.zDist() != 0) return;
        if (packet.xMaxSpeed() != 0 || packet.yMaxSpeed() != 0 || packet.zMaxSpeed() != 0) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || closestSqr(packet.x(), packet.y() - player.getEyeHeight(), packet.z()) > TRAIL_RANGE * TRAIL_RANGE) return;
        trailAt = PacketClock.ms();
        if (trailAt - trailStart > MATCH_MS) {
            trailStart = trailAt;
            trailUsed = false;
        }
        if (!trailUsed && trailAt - soundAt <= MATCH_MS) hit(player);
    }

    private static void ferocity(ClientboundSoundPacket packet) {
        if (!DataStore.settings.venomousFerocity || stacks == 0 || PacketClock.ms() - hitAt > FEROCITY_MS) return;
        if (Math.abs(packet.getVolume() - 0.25f) > 1e-3f || Math.abs(packet.getPitch() - 4 / 3f) > 1e-2f) return;
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || closestSqr(packet.getX(), packet.getY(), packet.getZ()) > SOUND_RANGE * SOUND_RANGE) return;
        if (!holdsVenomous(player) || !"Mage".equals(DungeonPlayers.classOf(player.getGameProfile().name()))) return;
        stacks = Math.min(MAX, stacks + 1);
    }

    private static double closestSqr(double x, double y, double z) {
        double best = Double.MAX_VALUE;
        for (Vec3 spot : spots) if (spot != null) best = Math.min(best, spot.distanceToSqr(x, y, z));
        return best;
    }

    private static void hit(LocalPlayer player) {
        long at = soundAt;
        soundAt = NEVER;
        trailUsed = true;
        if (!holdsVenomous(player) || !"Mage".equals(DungeonPlayers.classOf(player.getGameProfile().name()))) return;
        if (at - hitAt >= RESET_MS) stacks = 0;
        stacks = Math.min(MAX, stacks + 1);
        hitAt = at;
    }

    private static boolean holdsVenomous(LocalPlayer player) {
        CustomData data = player.getMainHandItem().get(DataComponents.CUSTOM_DATA);
        return data != null && data.copyTag().getCompound("enchantments").map(e -> e.contains("venomous")).orElse(false);
    }

    public static void reset() {
        active = false;
        stacks = 0;
        hitAt = soundAt = trailStart = trailAt = NEVER;
        trailUsed = false;
        Arrays.fill(spots, null);
    }

    private static String currentText(int tenths) {
        int key = stacks * 100 + tenths;
        if (key != cachedKey) {
            cachedKey = key;
            cachedText = text(stacks, tenths);
        }
        return cachedText;
    }

    private static String text(int count, int tenths) {
        return "§fVenomous: " + (count == MAX ? "§a" : "") + count + "/" + MAX + "§f | " + (tenths < RED_TENTHS ? "§c" : "") + tenths / 10 + "." + tenths % 10 + "s";
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        GuiUtil.drawScaled(g, mc, PREVIEW, DataStore.venomousStacksHud.lineX(previewWidth(mc)), DataStore.venomousStacksHud.y, DataStore.venomousStacksHud.scale, 0xFFFFFFFF, true);
    }

    public static int previewWidth(Minecraft mc) { return mc.font.width(PREVIEW); }
}
