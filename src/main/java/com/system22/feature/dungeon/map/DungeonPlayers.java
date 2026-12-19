package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.feature.general.tablist.TabListParser;
import com.system22.util.ColorUtil;
import com.system22.util.CosmeticName;
import com.system22.util.ItemUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix3x2fStack;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;

public final class DungeonPlayers {

    private DungeonPlayers() {}

    private static final long SMOOTH_MS = 350L;

    public static final class DungeonPlayer {
        String name;
        String clazz = "Unknown";
        PlayerInfo info;
        Player entity;
        boolean dead = false;

        float mapX = 0f, mapZ = 0f, yaw = 0f;
        private float startX, startZ, startYaw;
        private float targetX, targetZ, targetYaw;
        private long animStart;
        private boolean hasTarget = false;
        private double refX, refZ;
        private boolean ref = false;
        private boolean lost = false;
        private int slot = -1;

        DungeonPlayer(String name) { this.name = name; }

        String getName() { return name; }
        boolean isDead() { return dead; }
        PlayerSkin getSkin() { return info == null ? null : info.getSkin(); }
        Player getEntity() { return entity; }

        void setMapTarget(float tx, float tz, float tyaw) {
            if (!hasTarget) {
                mapX = startX = targetX = tx;
                mapZ = startZ = targetZ = tz;
                yaw = startYaw = targetYaw = tyaw;
                animStart = System.currentTimeMillis();
                hasTarget = true;
                return;
            }
            if (targetX == tx && targetZ == tz && targetYaw == tyaw) return;
            startX = mapX; startZ = mapZ; startYaw = yaw;
            targetX = tx; targetZ = tz; targetYaw = tyaw;
            animStart = System.currentTimeMillis();
        }

        void tickAnimation() {
            if (!hasTarget) return;
            float progress = Math.min(1f, (System.currentTimeMillis() - animStart) / (float) SMOOTH_MS);
            mapX = lerp(startX, targetX, progress);
            mapZ = lerp(startZ, targetZ, progress);
            yaw = interpolateYaw(startYaw, targetYaw, progress);
        }

        private final float[] renderPos = new float[2];

        float[] mapRenderPosition() {
            return mapRenderPosition(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        }

        float[] mapRenderPosition(float partial) {
            if (entity != null && entity.isAlive()) {
                Vec3 at = entity.getPosition(partial);
                renderPos[0] = (float) ((at.x + 201.0) / 1.6);
                renderPos[1] = (float) ((at.z + 201.0) / 1.6);
            } else {
                renderPos[0] = mapX;
                renderPos[1] = mapZ;
            }
            return renderPos;
        }

        float mapRenderYaw() {
            return mapRenderYaw(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
        }

        float mapRenderYaw(float partial) {
            return (entity != null && entity.isAlive()) ? entity.getYRot(partial) : yaw;
        }
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    private static float interpolateYaw(float start, float target, float progress) {
        float delta = (target - start) % 360f;
        if (delta > 180f) delta -= 360f;
        if (delta < -180f) delta += 360f;
        return start + delta * progress;
    }

    private static final List<DungeonPlayer> teammates = new ArrayList<>();

    public static void reset() { teammates.clear(); }

    static boolean none() { return teammates.isEmpty(); }

    static boolean anyOtherIn(Room room, String selfName) {
        if (teammates.isEmpty()) return true;
        for (DungeonPlayer p : teammates) {
            if (p.dead || p.name.equals(selfName)) continue;
            double x;
            double z;
            if (p.entity != null && p.entity.isAlive()) {
                x = p.entity.getX();
                z = p.entity.getZ();
            } else if (p.hasTarget) {
                x = p.targetX * 1.6 - 201.0;
                z = p.targetZ * 1.6 - 201.0;
            } else {
                return true;
            }
            Room.Tile tile = DungeonMap.roomIn((int) Math.floor(x), (int) Math.floor(z));
            if (tile != null && tile.getOwner() == room) return true;
        }
        return false;
    }

    static void walkRooms(String selfName) {
        for (DungeonPlayer p : teammates) {
            if (p.dead || p.name.equals(selfName) || p.entity == null || !p.entity.isAlive()) continue;
            Vec3 at = p.entity.getPositionCodec().getBase();
            DungeonMap.walkInto(Mth.floor(at.x), Mth.floor(at.z));
        }
    }

    private static boolean entityNear(float worldX, float worldZ) {
        for (DungeonPlayer p : teammates) {
            if (p.entity == null || !p.entity.isAlive()) continue;
            Vec3 at = p.entity.getPositionCodec().getBase();
            if (Math.hypot(at.x - worldX, at.z - worldZ) < 8) return true;
        }
        return false;
    }

    public static boolean isTeammate(Entity e) {
        for (DungeonPlayer p : teammates) if (p.entity == e) return true;
        return false;
    }

    public static List<Player> alive(String clazz) {
        List<Player> out = new ArrayList<>();
        for (DungeonPlayer p : teammates)
            if (!p.dead && p.entity != null && p.entity.isAlive() && (clazz == null || clazz.equals(p.clazz))) out.add(p.entity);
        return out;
    }

    public static void updateRoster(Minecraft mc) {
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) return;

        Collection<PlayerInfo> infos = conn.getOnlinePlayers();
        if (updateFrom(mc, infos, false)) return;
        List<PlayerInfo> ordered = new ArrayList<>(infos);
        ordered.sort(TabListParser.PLAYER_ORDER);
        updateFrom(mc, ordered, true);
    }

    public static void relink(Minecraft mc) {
        if (mc.level == null || teammates.isEmpty()) return;
        for (DungeonPlayer p : teammates) {
            if (p.entity != null && p.entity.isAlive()) continue;
            p.entity = null;
            for (Player e : mc.level.players()) {
                if (e.getGameProfile().name().equals(p.name)) { p.entity = e; break; }
            }
        }
    }

    private static boolean updateFrom(Minecraft mc, Collection<PlayerInfo> infos, boolean allowAdd) {
        for (PlayerInfo info : infos) {
            Component disp = CosmeticName.rawTabName(info);
            if (disp == null) continue;
            String raw = disp.getString();
            if (raw.indexOf('[') < 0) continue;
            String line = ColorUtil.stripColors(raw);
            Matcher m = DungeonState.TABLIST.matcher(line);
            if (!m.find()) continue;
            String name = m.group(2);
            String clazz = m.group(3);

            DungeonPlayer p = find(name);
            if (p == null) {
                if (!allowAdd) return false;
                p = new DungeonPlayer(name);
                teammates.add(p);
            }
            p.dead = "DEAD".equals(clazz);
            if (!"DEAD".equals(clazz)) p.clazz = clazz;
            p.info = info;
            p.entity = null;
            if (mc.level != null) {
                for (Player e : mc.level.players()) {
                    if (e.getGameProfile().name().equals(name)) { p.entity = e; break; }
                }
            }
        }
        return true;
    }

    public static void updateDecorations(Map<String, MapDecoration> decorations) {
        if (decorations == null || decorations.isEmpty()) return;
        Integer rs = DungeonMap.getRoomSize();
        MapVec2i center = DungeonMap.getMapCenter();
        if (rs == null || center == null) return;

        Minecraft mc = Minecraft.getInstance();
        String selfName = mc.player != null ? mc.player.getGameProfile().name() : null;

        DungeonPlayer self = null;
        List<DungeonPlayer> living = new ArrayList<>();
        for (DungeonPlayer p : teammates) {
            if (selfName != null && selfName.equals(p.name)) { self = p; continue; }
            if (p.isDead()) continue;
            living.add(p);
        }

        double scale = 32.0 / ((rs + 4.0) * 2.0);
        boolean walk = DungeonState.hasStarted() && !DungeonState.isInBoss();
        List<float[]> marks = new ArrayList<>();
        for (MapDecoration decor : decorations.values()) {
            boolean frame = decor.getSpriteLocation().getPath().contains("frame");
            float worldX = (float) (center.getX() + decor.x() * scale);
            float worldZ = (float) (center.getZ() + decor.y() * scale);
            if (walk && !frame && !entityNear(worldX, worldZ)) DungeonMap.walkInto((int) Math.floor(worldX), (int) Math.floor(worldZ), 2);
            float[] m = {worldX, worldZ, decor.rot() * 360f / 16.0f, frame ? -1 : marks.size()};
            if (!frame) marks.add(m);
            else if (self != null) aim(self, m);
        }
        match(living, marks);
    }

    private static void aim(DungeonPlayer p, float[] m) {
        p.setMapTarget((float) ((m[0] + 201.0) / 1.6), (float) ((m[1] + 201.0) / 1.6), m[2]);
        p.refX = m[0];
        p.refZ = m[1];
        p.ref = true;
        p.lost = false;
        p.slot = (int) m[3];
    }

    private static int lastMarks = -1;

    private static void match(List<DungeonPlayer> living, List<float[]> marks) {
        boolean sameSlots = marks.size() == lastMarks;
        lastMarks = marks.size();
        List<DungeonPlayer> left = new ArrayList<>(living);
        List<DungeonPlayer> near = new ArrayList<>();
        List<float[]> free = new ArrayList<>(marks);
        for (DungeonPlayer p : living) {
            if (p.entity == null || !p.entity.isAlive()) continue;
            Vec3 at = p.entity.getPositionCodec().getBase();
            p.refX = at.x;
            p.refZ = at.z;
            p.ref = true;
            near.add(p);
        }
        for (DungeonPlayer p : near) {
            float[] m = sameSlots ? slotIn(free, p.slot) : null;
            if (m != null && Math.hypot(m[0] - p.refX, m[1] - p.refZ) < 8) take(p, m, left, free);
        }
        closest(near, left, free, true);
        for (DungeonPlayer p : new ArrayList<>(left)) {
            float[] m = sameSlots ? slotIn(free, p.slot) : null;
            if (m != null) take(p, m, left, free);
        }
        closest(left, left, free, true);
        if (sameSlots && left.size() == 1 && free.size() == 1) { aim(left.get(0), free.get(0)); return; }
        for (DungeonPlayer p : left) {
            p.lost = true;
            if (p.entity == null || !p.entity.isAlive()) { p.ref = false; p.slot = -1; }
        }
    }

    private static float[] slotIn(List<float[]> free, int slot) {
        if (slot < 0) return null;
        for (float[] m : free) if ((int) m[3] == slot) return m;
        return null;
    }

    private static void take(DungeonPlayer p, float[] m, List<DungeonPlayer> left, List<float[]> free) {
        aim(p, m);
        left.remove(p);
        free.remove(m);
    }

    private static void closest(List<DungeonPlayer> who, List<DungeonPlayer> left, List<float[]> free, boolean strict) {
        List<DungeonPlayer> unsure = new ArrayList<>();
        while (true) {
            DungeonPlayer bp = null;
            float[] bm = null;
            double best = 8;
            for (DungeonPlayer p : who) {
                if (!p.ref || !left.contains(p) || unsure.contains(p)) continue;
                for (float[] m : free) {
                    double d = Math.hypot(m[0] - p.refX, m[1] - p.refZ);
                    if (d < best) { best = d; bp = p; bm = m; }
                }
            }
            if (bp == null) return;
            boolean sure = true;
            if (strict) {
                for (float[] m : free) if (m != bm && Math.hypot(m[0] - bp.refX, m[1] - bp.refZ) < best + 3) sure = false;
                for (DungeonPlayer q : who) if (q != bp && q.ref && left.contains(q) && Math.hypot(bm[0] - q.refX, bm[1] - q.refZ) < best + 3) sure = false;
            }
            if (sure) take(bp, bm, left, free);
            else unsure.add(bp);
        }
    }

    public static void render(GuiGraphicsExtractor g, boolean renderNames) {
        Minecraft mc = Minecraft.getInstance();
        var matrices = g.pose();
        List<DungeonPlayer> list = teammates;
        for (DungeonPlayer p : list) p.tickAnimation();
        for (DungeonPlayer p : list) if (!isSelf(mc, p)) renderHead(g, matrices, mc, p, renderNames);
        for (DungeonPlayer p : list) if (isSelf(mc, p)) renderHead(g, matrices, mc, p, renderNames);
    }

    private static boolean isSelf(Minecraft mc, DungeonPlayer p) {
        return mc.player != null && p.getEntity() == mc.player;
    }

    private static void renderHead(GuiGraphicsExtractor g, Matrix3x2fStack matrices,
                                   Minecraft mc, DungeonPlayer player, boolean renderNames) {
        if (player.isDead()) return;
        if (player.lost && (player.entity == null || !player.entity.isAlive())) return;
        float[] pos = player.mapRenderPosition();
        matrices.pushMatrix();
        matrices.translate(pos[0] - 2, pos[1] - 2);

        if (renderNames) {
            matrices.pushMatrix();
            matrices.scale(DataStore.settings.mapPlayerNamesScaling);
            int nameColor = DataStore.settings.mapPlayerNameClassColors ? classColor(player.clazz, DataStore.settings.mapPlayerNameColor) : DataStore.settings.mapPlayerNameColor;
            g.centeredText(mc.font, player.getName(), 0, 8, nameColor);
            matrices.popMatrix();
        }

        matrices.rotate((float) Math.toRadians(180.0 + player.mapRenderYaw()));
        float hs = Math.max(0.5f, Math.min(2f, DataStore.settings.mapPlayerHeadScale));
        if (hs != 1f) matrices.scale(hs);
        boolean self = isSelf(mc, player);
        int bg = self ? DataStore.settings.mapPlayerHeadOwnBackground : DataStore.settings.mapPlayerHeadBackground;
        if (DataStore.settings.mapPlayerClassColors) bg = classColor(player.clazz, bg);
        int bgAlpha = (bg >>> 24) & 0xFF;
        boolean uglyPointer = DataStore.settings.mapPlayerUglyPointer;

        if (!(DataStore.settings.mapPlayerHeadBackgroundSize == 0 || bgAlpha == 0 || (self && uglyPointer))) {
            int size = 5 + DataStore.settings.mapPlayerHeadBackgroundSize;
            g.fill(-size, -size, size, size, bg);
        }

        if (self && uglyPointer) {
            g.blit(RenderPipelines.GUI_TEXTURED, MapTextures.SELF_MARKER,
                    5, 5, 10f, 10f, -10, -10, 10, 10, -1);
        } else if (player.getSkin() != null) {
            PlayerFaceExtractor.extractRenderState(g, player.getSkin(), -5, -5, 10);
        }
        matrices.popMatrix();
    }

    static int classColor(String clazz, int fallback) {
        if (clazz == null) return fallback;
        return switch (clazz) {
            case "Archer" -> 0xFFFFAA00;
            case "Berserk" -> 0xFFAA0000;
            case "Healer" -> 0xFFFF55FF;
            case "Mage" -> 0xFF55FFFF;
            case "Tank" -> 0xFF00AA00;
            default -> fallback;
        };
    }

    private static DungeonPlayer find(String name) {
        for (DungeonPlayer p : teammates) if (p.name.equals(name)) return p;
        return null;
    }

    public static String classOf(String name) {
        DungeonPlayer p = find(name);
        return p == null ? null : p.clazz;
    }

    public static boolean shouldRenderNames(Minecraft mc) {
        if (mc.player == null) return false;
        if (MapColors.peeking()) return true;
        if (isHoldingLeap(mc)) return true;
        if (mc.gui.screen() != null && mc.gui.screen().getTitle() != null) {
            String title = mc.gui.screen().getTitle().getString();
            return "Spirit Leap".equals(title) || "Teleport to Player".equals(title);
        }
        return false;
    }

    private static boolean isHoldingLeap(Minecraft mc) {
        String id = ItemUtil.skyblockId(mc.player.getMainHandItem());
        return "SPIRIT_LEAP".equals(id) || "INFINITE_SPIRIT_LEAP".equals(id);
    }
}
