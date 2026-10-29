package com.system22.feature.dungeon.map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.ColorUtil;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class DoorEsp {

    private DoorEsp() {}

    private static final RenderType FILL = RenderType.create("system22:door_fill",
            RenderSetup.builder(RenderUtil.ESP_FILL_PIPELINE).setOitPipelines(RenderUtil.ESP_FILL_OIT).createRenderSetup());

    static final Pattern WITHER_KEY_CLAIM = Pattern.compile("(?:\\[[A-Za-z+]+] )?([A-Za-z0-9_]+) has obtained Wither Key!");
    static final Pattern WITHER_DOOR_OPEN = Pattern.compile("([A-Za-z0-9_]+) opened a WITHER door!");
    static final Pattern BLOOD_KEY_CLAIM  = Pattern.compile("(?:\\[[A-Za-z+]+] )?([A-Za-z0-9_]+) has obtained Blood Key!");

    private static int witherKeys = 0;
    private static boolean bloodKey = false;
    public static boolean bloodOpened = false;

    private static int doorCount = 0;
    private static final Set<BlockPos> doorBlockPositions = new LinkedHashSet<>();

    public static void register() {
        LevelRenderEvents.COLLECT_SUBMITS.register(ErrorReport.collectSubmits("E713", "Door ESP Render", DoorEsp::render));
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E714", "Door ESP", DoorEsp::tickRefreshDoorBlocks));
    }

    public static void reset() {
        witherKeys = 0;
        bloodKey = false;
        bloodOpened = false;
        doorCount = 0;
        doorBlockPositions.clear();
    }

    private static void tickRefreshDoorBlocks(Minecraft client) {
        if (!DataStore.settings.doorEsp && !DataStore.settings.mapDoorEspNormal) return;
        var level = client.level;
        if (level == null) return;
        if (!DungeonState.isInDungeon()) return;
        if (!bloodOpened) checkBloodOpened(level);
        if (doorCount >= Scan.doors.size()) return;

        for (Door door : Scan.doors) {
            if (door.getType() == Door.Type.NORMAL || !door.getLocked()) {
                boolean touchesEntrance = false;
                for (Room.Tile t : door.getRooms()) {
                    Room r = t.getOwner();
                    if (r != null && r.getType() == Room.Type.ENTRANCE) { touchesEntrance = true; break; }
                }
                if (!touchesEntrance) continue;
            }
            int px = door.getPos().getX();
            int pz = door.getPos().getZ();
            for (int x = px - 1; x <= px + 1; x++) {
                for (int z = pz - 1; z <= pz + 1; z++) {
                    for (int y = 69; y < 73; y++) {
                        BlockPos pos = new BlockPos(x, y, z);
                        if (!doorBlockPositions.add(pos)) continue;
                        BlockState state = level.getBlockState(pos);
                        level.sendBlockUpdated(pos, state, state, 2);
                    }
                }
            }
        }
        doorCount = Scan.doors.size();
    }

    private static void checkBloodOpened(net.minecraft.world.level.Level level) {
        for (Door door : Scan.doors) {
            if (door.getType() != Door.Type.BLOOD || !door.getLocked()) continue;
            BlockPos pos = new BlockPos(door.getPos().getX(), 69, door.getPos().getZ());
            if (!level.isLoaded(pos) || !level.getBlockState(pos).isAir()) continue;
            bloodOpened = true;
            door.setLocked(false);
        }
    }

    public static void onChatMessage(String msg) {
        if (msg == null) return;
        if (msg.indexOf("Key") < 0 && msg.indexOf("door") < 0 && msg.indexOf("DOOR") < 0) return;
        if (!DataStore.settings.doorEsp && !DataStore.settings.mapDoorEspNormal
                && !DataStore.settings.mapEnabled) return;
        if (!DungeonState.isInDungeon()) return;
        String s = ColorUtil.stripColors(msg);
        if (WITHER_KEY_CLAIM.matcher(s).matches() || s.equals("A Wither Key was picked up!")) {
            witherKeys++;
        } else if (WITHER_DOOR_OPEN.matcher(s).matches()) {
            if (witherKeys > 0) witherKeys--;
        } else if (BLOOD_KEY_CLAIM.matcher(s).matches() || s.equals("A Blood Key was picked up!")) {
            bloodKey = true;
        } else if (s.equals("The BLOOD DOOR has been opened!")) {
            bloodKey = false;
            bloodOpened = true;
        }
    }

    private static void render(LevelRenderContext ctx) {
        boolean witherBloodOn = DataStore.settings.doorEsp;
        boolean normalOn = DataStore.settings.mapDoorEspNormal;
        if (!witherBloodOn && !normalOn) return;
        if (!DungeonState.isInDungeon() || DungeonState.isInBoss()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        SubmitNodeCollector out = ctx.submitNodeCollector();
        if (out == null) {
            ErrorReport.alert("E1215", "Door ESP", "render collector is missing");
            return;
        }

        Vec3 cam = mc.gameRenderer.mainCamera().position();
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Room.Tile playerTile = DungeonMap.roomPlayerIn();
        Room playerRoom = playerTile != null ? playerTile.getOwner() : null;
        RenderUtil.submit(out, ps, FILL, "E713", "Door ESP Render", (pose, fill) -> draw(fill, pose.pose(), cam, playerRoom, witherBloodOn, normalOn));
        ps.popPose();
    }

    private static void draw(VertexConsumer fill, Matrix4f matrix, Vec3 cam, Room playerRoom, boolean witherBloodOn, boolean normalOn) {

        if (witherBloodOn) {
            int mode = DataStore.settings.mapDoorEsp;
            if (mode <= 0) mode = 1;
            float width = DataStore.settings.mapDoorEspWidth;

            List<Door> doors = Scan.doors;
            List<Door> fairyWither = new ArrayList<>(2);
            if (mode == 2) {
                for (Door d : doors) if (d.getType() == Door.Type.WITHER && touchesFairy(d)) fairyWither.add(d);
            }

            for (Door door : doors) {
                if (door.getType() == Door.Type.NORMAL) continue;
                if (!door.getLocked()) continue;
                if (mode != 1 && !door.getSeen()) continue;

                if (mode == 2 && touchesFairy(door)) {
                    Door sibling = null;
                    for (Door d : fairyWither) {
                        if (d != door) { sibling = d; break; }
                    }
                    if (sibling != null && sibling.getLocked()) {
                        drawDoor(fill, matrix, cam, door,
                                DataStore.settings.mapDoorFairyColor, DataStore.settings.mapDoorFairyColorFilled, width);
                        drawDoorAuto(fill, matrix, cam, sibling, width);
                        continue;
                    }
                }
                drawDoorAuto(fill, matrix, cam, door, width);
            }
        }

        if (normalOn) {
            float normalWidth = DataStore.settings.mapDoorEspNormalWidth;
            if (playerRoom != null && playerRoom.getType() != Room.Type.ENTRANCE) {
                for (Door door : new ArrayList<>(playerRoom.getDoors())) {
                    if (door.getType() != Door.Type.NORMAL && door.getLocked()) continue;
                    drawDoor(fill, matrix, cam, door,
                            DataStore.settings.mapDoorEspNormalColor, DataStore.settings.mapDoorEspNormalColorFilled, normalWidth);
                }
            }
        }
    }

    private static boolean touchesFairy(Door d) {
        for (Room.Tile t : d.getRooms()) {
            if (t.getOwner() != null && t.getOwner().getType() == Room.Type.FAIRY) return true;
        }
        return false;
    }

    private static void drawDoorAuto(VertexConsumer fill, Matrix4f m, Vec3 cam, Door door, float width) {
        boolean openable = door.getLocked()
                && ((door.getType() == Door.Type.BLOOD && bloodKey)
                 || (door.getType() == Door.Type.WITHER && witherKeys > 0));
        int line = openable ? DataStore.settings.mapDoorOpenableColor : DataStore.settings.mapDoorEspColor;
        int filled = openable ? DataStore.settings.mapDoorOpenableColorFilled : DataStore.settings.mapDoorEspColorFilled;
        drawDoor(fill, m, cam, door, line, filled, width);
    }

    private static void drawDoor(VertexConsumer fill, Matrix4f m, Vec3 cam,
                                 Door door, int lineColor, int fillColor, float width) {
        double x = door.getPos().getX();
        double z = door.getPos().getZ();
        AABB box = new AABB(x - 1, 69, z - 1, x + 2, 73, z + 2);
        if (alpha(fillColor) > 0) RenderUtil.fillBox(fill, m, box, fillColor);
        outlineBox(fill, m, box, cam, lineColor, width);
    }

    private static int alpha(int argb) { return (argb >>> 24) & 0xFF; }

    private static final double OUTLINE_REF_DISTANCE = 12.0;
    private static final double OUTLINE_MAX_SCALE = 6.0;

    private static void outlineBox(VertexConsumer vc, Matrix4f m, AABB box, Vec3 cam, int color, float width) {
        double half = Math.max(0.001, width * 0.005);
        double dist = cam.distanceTo(box.getCenter());
        double scale = Math.max(1.0, Math.min(OUTLINE_MAX_SCALE, dist / OUTLINE_REF_DISTANCE));
        half *= scale;
        double x0 = box.minX, y0 = box.minY, z0 = box.minZ;
        double x1 = box.maxX, y1 = box.maxY, z1 = box.maxZ;
        edgeBox(vc, m, x0,y0,z0, x1,y0,z0, half, color);
        edgeBox(vc, m, x1,y0,z0, x1,y0,z1, half, color);
        edgeBox(vc, m, x1,y0,z1, x0,y0,z1, half, color);
        edgeBox(vc, m, x0,y0,z1, x0,y0,z0, half, color);
        edgeBox(vc, m, x0,y1,z0, x1,y1,z0, half, color);
        edgeBox(vc, m, x1,y1,z0, x1,y1,z1, half, color);
        edgeBox(vc, m, x1,y1,z1, x0,y1,z1, half, color);
        edgeBox(vc, m, x0,y1,z1, x0,y1,z0, half, color);
        edgeBox(vc, m, x0,y0,z0, x0,y1,z0, half, color);
        edgeBox(vc, m, x1,y0,z0, x1,y1,z0, half, color);
        edgeBox(vc, m, x1,y0,z1, x1,y1,z1, half, color);
        edgeBox(vc, m, x0,y0,z1, x0,y1,z1, half, color);
    }

    private static void edgeBox(VertexConsumer vc, Matrix4f m,
                                double x0, double y0, double z0, double x1, double y1, double z1,
                                double half, int color) {
        AABB edge = new AABB(
                Math.min(x0, x1) - half, Math.min(y0, y1) - half, Math.min(z0, z1) - half,
                Math.max(x0, x1) + half, Math.max(y0, y1) + half, Math.max(z0, z1) + half);
        RenderUtil.fillBox(vc, m, edge, color);
    }
}
