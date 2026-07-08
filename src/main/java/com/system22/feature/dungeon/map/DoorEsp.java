package com.system22.feature.dungeon.map;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.system22.data.DataStore;
import com.system22.util.ColorUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Door ESP — 3D world boxes around locked wither/blood doors (and the fairy-adjacent wither door),
 * the most version-sensitive piece of the map subsystem.
 *
 * Logic ported from Legitcat's 1.21.11 {@code DoorEsp.kt}; the rendering reuses System22's proven
 * 1.21.11 box-ESP recipe (same pipeline/RenderType setup as {@code WaypointTest}/{@code GyroWandOverlay})
 * instead of the source's {@code Render}/{@code RenderLayers} utils (which didn't decompile).
 *
 * Door boxes span (doorX-1, 69, doorZ-1) .. (doorX+2, 73, doorZ+2) in world coords.
 */
public final class DoorEsp {

    private DoorEsp() {}

    private static final RenderPipeline FILL_PIPELINE = RenderPipelines.register(
            RenderPipeline.builder()
                    .withUniform("DynamicTransforms", com.mojang.blaze3d.shaders.UniformType.UNIFORM_BUFFER)
                    .withUniform("Projection", com.mojang.blaze3d.shaders.UniformType.UNIFORM_BUFFER)
                    .withVertexShader("core/position_color")
                    .withFragmentShader("core/position_color")
                    .withBlend(BlendFunction.TRANSLUCENT)
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, VertexFormat.Mode.QUADS)
                    .withLocation(Identifier.fromNamespaceAndPath("system22", "pipeline/door_fill"))
                    .build());

    private static final RenderType FILL = RenderType.create("system22:door_fill",
            RenderSetup.builder(FILL_PIPELINE).setOutputTarget(OutputTarget.MAIN_TARGET).createRenderSetup());


    private static final Pattern WITHER_KEY_CLAIM = Pattern.compile("(?:\\[[A-Za-z+]+] )?([A-Za-z0-9_]+) has obtained Wither Key!");
    private static final Pattern WITHER_DOOR_OPEN = Pattern.compile("([A-Za-z0-9_]+) opened a WITHER door!");
    private static final Pattern BLOOD_KEY_CLAIM  = Pattern.compile("(?:\\[[A-Za-z+]+] )?([A-Za-z0-9_]+) has obtained Blood Key!");

    private static int witherKeys = 0;
    private static boolean bloodKey = false;
    public static boolean bloodOpened = false;

    private static int doorCount = 0;
    private static final Set<BlockPos> doorBlockPositions = new LinkedHashSet<>();

    public static void register() {
        WorldRenderEvents.AFTER_ENTITIES.register(DoorEsp::render);
        ClientTickEvents.END_CLIENT_TICK.register(DoorEsp::tickRefreshDoorBlocks);
    }

    public static void reset() {
        witherKeys = 0;
        bloodKey = false;
        bloodOpened = false;
        doorCount = 0;
        doorBlockPositions.clear();
    }

    /**
     * When new doors get discovered, poke their block region so the client re-meshes that chunk
     * section right away (matches Legitcat). Purely a client-side render refresh — no packets sent.
     */
    private static void tickRefreshDoorBlocks(Minecraft client) {
        if (!DungeonState.isInDungeon()) return;
        if (doorCount >= Scan.doors.size()) return;
        var level = client.level;
        if (level == null) return;

        for (Door door : new ArrayList<>(Scan.doors)) {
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

    /** Chat hook (wired from System22) — tracks wither/blood key availability. */
    public static void onChatMessage(String msg) {
        if (msg == null) return;
        if (!DungeonState.isInDungeon()) return;
        String s = ColorUtil.stripColors(msg);
        if (WITHER_KEY_CLAIM.matcher(s).matches() || s.equals("A Wither Key was picked up!")) {
            witherKeys++;
        } else if (WITHER_DOOR_OPEN.matcher(s).matches()) {
            witherKeys--;
        } else if (BLOOD_KEY_CLAIM.matcher(s).matches() || s.equals("A Blood Key was picked up!")) {
            bloodKey = true;
        } else if (s.equals("The BLOOD DOOR has been opened!")) {
            bloodKey = false;
            bloodOpened = true;
        }
    }

    private static void render(WorldRenderContext ctx) {
        if (!DataStore.settings.doorEsp) return;
        int mode = DataStore.settings.mapDoorEsp;
        if (mode <= 0) mode = 1;
        if (!DungeonState.isInDungeon()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        if (!(ctx.consumers() instanceof MultiBufferSource.BufferSource buffers)) return;

        Room fairyFound = null;
        for (Room r : new ArrayList<>(Scan.rooms)) {
            if (r.getType() == Room.Type.FAIRY) { fairyFound = r; break; }
        }
        final Room fairy = fairyFound;

        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        PoseStack ps = ctx.matrices();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        Matrix4f matrix = ps.last().pose();
        VertexConsumer fill = buffers.getBuffer(FILL);
        float width = DataStore.settings.mapDoorEspWidth;

        for (Door door : new ArrayList<>(Scan.doors)) {
            if (door.getType() == Door.Type.NORMAL) continue;
            if (!door.getLocked()) continue;
            if (mode != 1 && !door.getSeen()) continue;

            if (mode == 2 && fairy != null && door.getRooms().stream().anyMatch(t -> t.getOwner() == fairy)) {
                Door sibling = null;
                for (Door d : new ArrayList<>(Scan.doors)) {
                    if (d == door || d.getType() != Door.Type.WITHER) continue;
                    boolean touchesFairy = d.getRooms().stream()
                            .anyMatch(t -> t.getOwner() != null && t.getOwner().getType() == Room.Type.FAIRY);
                    if (touchesFairy) { sibling = d; break; }
                }
                if (sibling != null && sibling.getLocked()) {
                    drawDoor(fill, matrix, door,
                            DataStore.settings.mapDoorFairyColor, DataStore.settings.mapDoorFairyColorFilled, width);
                    drawDoorAuto(fill, matrix, sibling, width);
                    continue;
                }
            }
            drawDoorAuto(fill, matrix, door, width);
        }

        buffers.endBatch(FILL);
        ps.popPose();
    }

    /** Pick outline/fill colors based on whether the door is currently openable, then draw. */
    private static void drawDoorAuto(VertexConsumer fill, Matrix4f m, Door door, float width) {
        boolean openable = door.getLocked()
                && ((door.getType() == Door.Type.BLOOD && bloodKey)
                 || (door.getType() == Door.Type.WITHER && witherKeys > 0));
        int line = openable ? DataStore.settings.mapDoorOpenableColor : DataStore.settings.mapDoorEspColor;
        int filled = openable ? DataStore.settings.mapDoorOpenableColorFilled : DataStore.settings.mapDoorEspColorFilled;
        drawDoor(fill, m, door, line, filled, width);
    }

    private static void drawDoor(VertexConsumer fill, Matrix4f m,
                                 Door door, int lineColor, int fillColor, float width) {
        double x = door.getPos().getX();
        double z = door.getPos().getZ();
        AABB box = new AABB(x - 1, 69, z - 1, x + 2, 73, z + 2);
        if (alpha(fillColor) > 0) fillBox(fill, m, box, fillColor);
        outlineBox(fill, m, box, lineColor, width);
    }

    private static int alpha(int argb) { return (argb >>> 24) & 0xFF; }
    private static float r(int c) { return ((c >> 16) & 0xFF) / 255f; }
    private static float g(int c) { return ((c >> 8) & 0xFF) / 255f; }
    private static float b(int c) { return (c & 0xFF) / 255f; }
    private static float a(int c) { return ((c >>> 24) & 0xFF) / 255f; }

    private static void fillBox(VertexConsumer vc, Matrix4f m, AABB box, int color) {
        float r = r(color), g = g(color), bl = b(color), al = a(color);
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;
        vc.addVertex(m, x0, y0, z0).setColor(r, g, bl, al);
        vc.addVertex(m, x1, y0, z0).setColor(r, g, bl, al);
        vc.addVertex(m, x1, y0, z1).setColor(r, g, bl, al);
        vc.addVertex(m, x0, y0, z1).setColor(r, g, bl, al);
        vc.addVertex(m, x0, y1, z0).setColor(r, g, bl, al);
        vc.addVertex(m, x0, y1, z1).setColor(r, g, bl, al);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, bl, al);
        vc.addVertex(m, x1, y1, z0).setColor(r, g, bl, al);
        vc.addVertex(m, x0, y0, z0).setColor(r, g, bl, al);
        vc.addVertex(m, x0, y1, z0).setColor(r, g, bl, al);
        vc.addVertex(m, x1, y1, z0).setColor(r, g, bl, al);
        vc.addVertex(m, x1, y0, z0).setColor(r, g, bl, al);
        vc.addVertex(m, x1, y0, z1).setColor(r, g, bl, al);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, bl, al);
        vc.addVertex(m, x0, y1, z1).setColor(r, g, bl, al);
        vc.addVertex(m, x0, y0, z1).setColor(r, g, bl, al);
        vc.addVertex(m, x0, y0, z1).setColor(r, g, bl, al);
        vc.addVertex(m, x0, y1, z1).setColor(r, g, bl, al);
        vc.addVertex(m, x0, y1, z0).setColor(r, g, bl, al);
        vc.addVertex(m, x0, y0, z0).setColor(r, g, bl, al);
        vc.addVertex(m, x1, y0, z0).setColor(r, g, bl, al);
        vc.addVertex(m, x1, y1, z0).setColor(r, g, bl, al);
        vc.addVertex(m, x1, y1, z1).setColor(r, g, bl, al);
        vc.addVertex(m, x1, y0, z1).setColor(r, g, bl, al);
    }

    /**
     * Draws the 12 box edges as thin quad tubes whose cross-section scales with {@code width}
     * (the ESP Line Width slider, 1..10). Each edge becomes a small rectangular prism via
     * {@link #fillBox}, so thickness is GPU-driver-independent (unlike line primitives). Extending
     * every edge by {@code half} also fills the corners solid where three edges meet.
     */
    private static void outlineBox(VertexConsumer vc, Matrix4f m, AABB box, int color, float width) {
        double half = Math.max(0.001, width * 0.005);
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

    /** One outline edge as a rectangular prism: the segment grown by {@code half} in every axis. */
    private static void edgeBox(VertexConsumer vc, Matrix4f m,
                                double x0, double y0, double z0, double x1, double y1, double z1,
                                double half, int color) {
        AABB edge = new AABB(
                Math.min(x0, x1) - half, Math.min(y0, y1) - half, Math.min(z0, z1) - half,
                Math.max(x0, x1) + half, Math.max(y0, y1) + half, Math.max(z0, z1) + half);
        fillBox(vc, m, edge, color);
    }
}
