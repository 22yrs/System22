package com.system22.feature.dungeon.map;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.QuadInstance;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.SectionPos;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class SeeThroughDoors {

    private SeeThroughDoors() {}

    public record Cell(Block block) {}
    private record Snap(Map<BlockPos, Cell> cells) {}

    private static final Snap EMPTY = new Snap(Map.of());
    private static volatile Snap snap = EMPTY;

    public static final BlockState AIR = Blocks.AIR.defaultBlockState();
    private static final int MIN_Y = 69, MAX_Y = 72, HEAD_Y = 70;
    private static final Block ENTRANCE_BLOCK = Blocks.INFESTED_CHISELED_STONE_BRICKS;
    private static final Direction[] FACES = Direction.values();

    private static final Map<Block, List<BakedQuad>> QUADS = new HashMap<>();
    private static Object modelSet;
    private static final QuadInstance QI = new QuadInstance();

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E1246", "See-Through Doors", SeeThroughDoors::tick));
        LevelRenderEvents.COLLECT_SUBMITS.register(ErrorReport.collectSubmits("E1247", "See-Through Doors Render", SeeThroughDoors::render));
    }

    public static Map<BlockPos, Cell> cells() {
        return snap.cells();
    }

    public static boolean hides(BlockPos pos, BlockState real) {
        Map<BlockPos, Cell> c = snap.cells();
        if (c.isEmpty() || real == null) return false;
        int y = pos.getY();
        if (y < MIN_Y || y > MAX_Y) return false;
        Cell cell = c.get(pos);
        return cell != null && real.getBlock() == cell.block();
    }

    private static boolean wanted() {
        var s = DataStore.settings;
        return s.seeThroughDoors && !com.system22.feature.dev.LegitToggle.on() && DungeonState.isInDungeon() && !DungeonState.isInBoss();
    }

    private static void tick(Minecraft mc) {
        Snap old = snap;
        Snap next = mc.level != null && wanted() ? build(mc.level) : EMPTY;
        if (next.cells().equals(old.cells())) return;
        snap = next;
        if (mc.level == null) return;
        Set<Long> sections = new HashSet<>();
        for (var e : old.cells().entrySet()) {
            Cell n = next.cells().get(e.getKey());
            if (n == null || n.block() != e.getValue().block()) addSections(sections, e.getKey());
        }
        for (BlockPos p : next.cells().keySet()) if (!old.cells().containsKey(p)) addSections(sections, p);
        for (long l : sections) mc.levelExtractor.setSectionDirty(SectionPos.x(l), SectionPos.y(l), SectionPos.z(l));
    }

    private static void addSections(Set<Long> out, BlockPos p) {
        for (int x = (p.getX() - 1) >> 4; x <= (p.getX() + 1) >> 4; x++)
            for (int y = (p.getY() - 1) >> 4; y <= (p.getY() + 1) >> 4; y++)
                for (int z = (p.getZ() - 1) >> 4; z <= (p.getZ() + 1) >> 4; z++)
                    out.add(SectionPos.asLong(x, y, z));
    }

    private static Snap build(Level level) {
        var s = DataStore.settings;
        Map<BlockPos, Cell> cells = new HashMap<>();
        for (Door d : Scan.doors) {
            Block block;
            switch (d.getType()) {
                case WITHER -> {
                    if (!s.seeThroughWither) continue;
                    block = Blocks.COAL_BLOCK;
                }
                case BLOOD -> {
                    if (!s.seeThroughBlood) continue;
                    block = Blocks.DYED_TERRACOTTA.red();
                }
                default -> {
                    if (!s.seeThroughEntrance || !touchesEntrance(d)) continue;
                    block = ENTRANCE_BLOCK;
                }
            }
            Cell cell = new Cell(block);
            int px = d.getPos().getX(), pz = d.getPos().getZ();
            for (int x = px - 1; x <= px + 1; x++) {
                for (int z = pz - 1; z <= pz + 1; z++) {
                    for (int y = MIN_Y; y <= MAX_Y; y++) {
                        BlockPos p = new BlockPos(x, y, z);
                        if (level.getBlockState(p).getBlock() == block) cells.put(p, cell);
                    }
                }
            }
        }
        return cells.isEmpty() ? EMPTY : new Snap(Map.copyOf(cells));
    }

    private static boolean touchesEntrance(Door d) {
        for (Room.Tile t : d.getRooms()) {
            Room r = t.getOwner();
            if (r != null && r.getType() == Room.Type.ENTRANCE) return true;
        }
        return false;
    }

    private static void render(LevelRenderContext ctx) {
        Snap sn = snap;
        if (sn.cells().isEmpty()) return;
        SubmitNodeCollector out = ctx.submitNodeCollector();
        if (out == null) return;
        var s = DataStore.settings;
        int whole = alpha(s.seeThroughOpacity);
        int head = s.seeThroughHeadFollows ? whole : alpha(s.seeThroughHeadOpacity);
        Vec3 cam = Minecraft.getInstance().gameRenderer.mainCamera().position();
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        RenderUtil.submit(out, ps, RenderTypes.translucentMovingBlock(), "E1247", "See-Through Doors Render", (pose, vc) -> draw(vc, pose.pose(), cam, sn, whole, head));
        ps.popPose();
    }

    private static int alpha(int percent) {
        return Math.round(Math.max(0, Math.min(100, percent)) * 2.55f);
    }

    private static List<BakedQuad> quads(Block block) {
        Minecraft mc = Minecraft.getInstance();
        Object set = mc.getModelManager().getBlockStateModelSet();
        if (set != modelSet) {
            modelSet = set;
            QUADS.clear();
        }
        List<BakedQuad> q = QUADS.get(block);
        if (q != null) return q;
        q = new ArrayList<>();
        BlockStateModel model = mc.getModelManager().getBlockStateModelSet().get(block.defaultBlockState());
        List<BlockStateModelPart> parts = new ArrayList<>();
        model.collectParts(RandomSource.create(42L), parts);
        for (BlockStateModelPart part : parts) {
            q.addAll(part.getQuads(null));
            for (Direction d : FACES) q.addAll(part.getQuads(d));
        }
        QUADS.put(block, q);
        return q;
    }

    private static int cellAlpha(Map<BlockPos, Cell> cells, BlockPos p, int whole, int head) {
        return cells.containsKey(p) ? (p.getY() == HEAD_Y ? head : whole) : -1;
    }

    private static int lightAt(ClientLevel level, Map<BlockPos, Cell> cells, BlockPos p) {
        int light = 0;
        for (Direction d : FACES) {
            BlockPos n = p.relative(d);
            if (cells.containsKey(n)) continue;
            light = LightCoordsUtil.max(light, LightCoordsUtil.getLightCoords(level, n));
        }
        return light;
    }

    private static void draw(VertexConsumer vc, Matrix4f m, Vec3 cam, Snap sn, int whole, int head) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        Map<BlockPos, Cell> cells = sn.cells();
        PoseStack.Pose base = new PoseStack.Pose();
        base.mulPose(m);
        PoseStack.Pose cur = new PoseStack.Pose();
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (Map.Entry<BlockPos, Cell> e : cells.entrySet()) {
            BlockPos p = e.getKey();
            int a = p.getY() == HEAD_Y ? head : whole;
            if (a == 0) continue;
            int light = lightAt(level, cells, p);
            cur.set(base);
            cur.translate(p.getX(), p.getY(), p.getZ());
            for (BakedQuad q : quads(e.getValue().block())) {
                Direction dir = q.direction();
                n.setWithOffset(p, dir);
                int na = cellAlpha(cells, n, whole, head);
                if (na > 0 || (na < 0 && level.getBlockState(n).isSolidRender())) continue;
                int shade = Math.round(level.cardinalLighting().byFace(dir) * 255f);
                QI.setColor((a << 24) | (shade << 16) | (shade << 8) | shade);
                QI.setLightCoords(light);
                vc.putBakedQuad(cur, q, QI);
            }
        }
    }
}
