package com.system22.feature.dungeon.map;

import com.system22.util.ErrorReport;
import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class MapHud {

    private static final String WATERMARK = "System22 map by 22yrs, s22-map-22yrs-0b7e";

    private MapHud() {}

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "dungeon_map"), ErrorReport.hud("E753", "Dungeon Map HUD", (g, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!DataStore.settings.mapEnabled) return;
            if (mc.gui.hud.isHidden()) return;
            if (!DungeonState.isInDungeon()) return;
            if (DungeonState.isInBoss() && !MapColors.peeking()) return;
            if (mc.player != null && DungeonState.hasStarted() && !DungeonState.hasEnded() && !DungeonState.isInBoss()) {
                ErrorReport.run("E1241", "Dungeon Map Own Room", () -> {
                    DungeonMap.walkInto(mc.player.getBlockX(), mc.player.getBlockZ());
                    DungeonPlayers.walkRooms(mc.player.getGameProfile().name());
                });
            }
            renderAt(g, mc, DataStore.dungeonMapHud.x, DataStore.dungeonMapHud.y, DataStore.dungeonMapHud.scale, false);
        }));
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc) {
        renderAt(g, mc, DataStore.dungeonMapHud.x, DataStore.dungeonMapHud.y, DataStore.dungeonMapHud.scale, true);
    }

    private static void renderAt(GuiGraphicsExtractor g, Minecraft mc, float x, float y, float scale, boolean edit) {
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(x, y);
        pose.scale(scale, scale);

        int bg = (int) DataStore.settings.mapBackgroundSize;
        MapVec2i mapSize = DungeonMap.calculateMapSize();
        int roomsX = mapSize.getX() * 16 + (mapSize.getX() - 1) * 4;
        int roomsZ = mapSize.getZ() * 16 + (mapSize.getZ() - 1) * 4;
        int offset = bg * 2;

        int bgW = roomsX + offset, bgH = roomsZ + offset;
        String imgSel = DataStore.settings.mapImageSelection;
        Identifier imgId =
                (imgSel != null && !imgSel.isEmpty() && !imgSel.equals(MapImageLoader.NO_IMAGE))
                        ? MapImageLoader.getImageId(imgSel) : null;
        if (imgId != null) {
            int alpha = Math.max(0, Math.min(255, DataStore.settings.mapImageAlpha));
            int tint = (alpha << 24) | 0xFFFFFF;
            g.blit(RenderPipelines.GUI_TEXTURED, imgId,
                    0, 0, 0f, 0f, bgW, bgH, bgW, bgH, tint);
        } else {
            g.fill(0, 0, bgW, bgH, DataStore.settings.mapBackgroundColor);
        }

        int bw = DataStore.settings.mapBorderWidth, bc = DataStore.settings.mapBorderColor;
        if (bw > 0 && (bc >>> 24) != 0) {
            g.fill(-bw, -bw, bgW + bw, 0, bc);
            g.fill(-bw, bgH, bgW + bw, bgH + bw, bc);
            g.fill(-bw, 0, 0, bgH, bc);
            g.fill(bgW, 0, bgW + bw, bgH, bc);
        }

        pose.pushMatrix();
        pose.translate(bg, bg);

        if (!(edit && Scan.rooms.isEmpty())) {
            boolean legit = MapColors.legit();

            var rooms = Scan.rooms;
            var doors = Scan.doors;

            for (Room room : rooms) {
                room.render(g);
            }
            for (Door door : doors) {
                if (legit && !door.getSeen() && !door.getPrevisited()) {
                    if (!door.shown() && !door.getSighted()) continue;
                    door.renderRoomsBehind(g);
                }
                door.render(g);
            }
            if (legit) GuessColors.marks(g);
            for (Room room : rooms) {
                if (room.getType() == Room.Type.ENTRANCE || room.getType() == Room.Type.BLOOD) continue;
                room.renderName(g);
            }

            if (!DungeonState.isInBoss()) {
                DungeonPlayers.render(g, DungeonPlayers.shouldRenderNames(mc));
            }
        }

        pose.popMatrix();
        pose.popMatrix();
    }

    public static float[] tiedAnchor() {
        float[] b = tiedBounds();
        return new float[]{ b[0] + b[2] / 2f, b[1] + b[3] + 3f * b[4] };
    }

    public static float[] tiedBounds() {
        int bg = (int) DataStore.settings.mapBackgroundSize;
        MapVec2i mapSize = DungeonMap.calculateMapSize();
        int roomsX = mapSize.getX() * 16 + (mapSize.getX() - 1) * 4;
        int roomsZ = mapSize.getZ() * 16 + (mapSize.getZ() - 1) * 4;
        float scale = DataStore.dungeonMapHud.scale;
        return new float[]{ DataStore.dungeonMapHud.x, DataStore.dungeonMapHud.y,
                (roomsX + bg * 2) * scale, (roomsZ + bg * 2) * scale, scale };
    }

    public static int baseSize() {
        return 116 + (int) DataStore.settings.mapBackgroundSize * 2;
    }
}
