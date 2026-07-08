package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientWorldEvents;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;

/**
 * The dungeon map HUD element. Renders the decoded {@link Scan} state (rooms, doors, room
 * names/checkmarks) into {@link GuiGraphics} at the stored position/scale, draggable/scalable
 * via {@code HudEditScreen} (element id 8).
 *
 * Ported from Legitcat's {@code MapRenderer}. Milestone 2 covers rooms/doors/names. Player
 * heads + score overlay arrive in later milestones.
 */
public final class MapHud {

    private MapHud() {}

    @SuppressWarnings("deprecation")
    public static void register() {
        ClientWorldEvents.AFTER_CLIENT_WORLD_CHANGE.register((client, world) -> DungeonMap.reset());

        HudRenderCallback.EVENT.register((g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!DataStore.settings.mapEnabled) return;
            if (mc.options.hideGui) return;
            if (!DungeonState.isInDungeon()) return;
            if (DungeonState.isInBoss() && !MapColors.peeking()) return;
            renderAt(g, mc, DataStore.mapX, DataStore.mapY, DataStore.mapScale, false);
        });
    }

    /** HUD-edit preview: render even outside a dungeon so the box is positionable. */
    public static void renderForEdit(GuiGraphics g, Minecraft mc) {
        renderAt(g, mc, DataStore.mapX, DataStore.mapY, DataStore.mapScale, true);
    }

    private static void renderAt(GuiGraphics g, Minecraft mc, float x, float y, float scale, boolean edit) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);

        float bg = DataStore.settings.mapBackgroundSize;
        MapVec2i mapSize = DungeonMap.calculateMapSize();
        int roomsX = mapSize.getX() * 16 + (mapSize.getX() - 1) * 4;
        int roomsZ = mapSize.getZ() * 16 + (mapSize.getZ() - 1) * 4;
        int offset = (int) bg * 2;

        int bgW = roomsX + offset, bgH = roomsZ + offset;
        String imgSel = DataStore.settings.mapImageSelection;
        net.minecraft.resources.Identifier imgId =
                (imgSel != null && !imgSel.isEmpty() && !imgSel.equals(MapImageLoader.NO_IMAGE))
                        ? MapImageLoader.getImageId(imgSel) : null;
        if (imgId != null) {
            int alpha = Math.max(0, Math.min(255, DataStore.settings.mapImageAlpha));
            int tint = (alpha << 24) | 0xFFFFFF;
            g.blit(net.minecraft.client.renderer.RenderPipelines.GUI_TEXTURED, imgId,
                    0, 0, 0f, 0f, bgW, bgH, bgW, bgH, tint);
        } else {
            g.fill(0, 0, bgW, bgH, DataStore.settings.mapBackgroundColor);
        }

        pose.pushMatrix();
        pose.translate(bg, bg);

        if (edit && Scan.rooms.isEmpty()) {
            String label = "MAP";
            g.drawCenteredString(mc.font, label, roomsX / 2, roomsZ / 2 - mc.font.lineHeight / 2, 0xFFFFFFFF);
        } else {
            float textFactor = 1.0f / Math.max(0.01f, DataStore.settings.mapTextScaling);
            boolean legit = MapColors.legit();

            for (Room room : new ArrayList<>(Scan.rooms)) {
                room.render(g);
            }
            for (Door door : new ArrayList<>(Scan.doors)) {
                if (legit && !door.getSeen()) continue;
                door.render(g);
            }
            pose.pushMatrix();
            for (Room room : new ArrayList<>(Scan.rooms)) {
                if (room.getType() == Room.Type.ENTRANCE || room.getType() == Room.Type.BLOOD) continue;
                room.renderName(g, textFactor);
            }
            pose.popMatrix();

            if (!DungeonState.isInBoss()) {
                DungeonPlayers.render(g, DungeonPlayers.shouldRenderNames(mc));
            }
        }


        pose.popMatrix();
        pose.popMatrix();
    }

    /**
     * Top-center screen anchor just below the map panel — where the map-tied Map Info attaches.
     * Mirrors the geometry in {@link #renderAt}: rooms span + background, scaled by the map scale.
     */
    public static float[] tiedAnchor() {
        float bg = DataStore.settings.mapBackgroundSize;
        MapVec2i mapSize = DungeonMap.calculateMapSize();
        int roomsX = mapSize.getX() * 16 + (mapSize.getX() - 1) * 4;
        int roomsZ = mapSize.getZ() * 16 + (mapSize.getZ() - 1) * 4;
        float bgW = roomsX + bg * 2;
        float bgH = roomsZ + bg * 2;
        float scale = DataStore.mapScale;
        float cx   = DataStore.mapX + (bgW / 2f) * scale;
        float topY = DataStore.mapY + (bgH + 3f) * scale;
        return new float[]{ cx, topY };
    }

    /** Unscaled width of the map box (matches Legitcat's bounds: 116 + 2*background). */
    public static int baseWidth(Minecraft mc) {
        return 116 + (int) DataStore.settings.mapBackgroundSize * 2;
    }

    public static int baseHeight(Minecraft mc) {
        return 116 + (int) DataStore.settings.mapBackgroundSize * 2;
    }
}
