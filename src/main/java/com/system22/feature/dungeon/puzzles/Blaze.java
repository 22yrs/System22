package com.system22.feature.dungeon.puzzles;

import com.system22.util.WallClock;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.feature.dungeon.map.DungeonMap;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.map.Room;
import com.system22.feature.dungeon.map.RoomData;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.LayeringTransform;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Blaze {

    private Blaze() {}

    private static final Pattern BLAZE_HEALTH =
        Pattern.compile("^\\[Lv\\d+] \\S Blaze ([\\d,]+)/([\\d,]+)❤$");

    private static final RenderType FILL = RenderType.create(
        "system22:blaze_filled",
        RenderSetup.builder(RenderPipelines.DEBUG_FILLED_BOX)
            .setOitPipelines(RenderPipelines.OIT_DEBUG_FILLED_BOX)
            .sortOnUpload()
            .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
            .createRenderSetup()
    );

    private static final RenderType LINE = RenderType.create(
        "system22:blaze_line",
        RenderSetup.builder(RenderPipelines.LINES_TRANSLUCENT)
            .setOitPipelines(RenderPipelines.OIT_LINES_TRANSLUCENT)
            .setLayeringTransform(LayeringTransform.VIEW_OFFSET_Z_LAYERING)
            .createRenderSetup()
    );

    private static final List<ArmorStand> blazes = new ArrayList<>();
    private static final List<ArmorStand> lastOrder = new ArrayList<>();
    private static final Set<Integer> aliveIds = new HashSet<>();
    private static final Set<Integer> deathEvents = new HashSet<>();
    private static LivingEntity lastMob;
    private static boolean failed;
    private static boolean chatFailed;
    private static int lastAlive;
    private static int liveTags;
    private static int mismatch;
    private static long blazeEntered;
    private static long firstKill;
    private static boolean isLowerBlaze;
    private static boolean inBlazeRoom;

    public static void register() {
        ClientTickEvents.START_CLIENT_TICK.register(ErrorReport.startTick("E721", "Blaze Solver", Blaze::tick));
        LevelRenderEvents.COLLECT_SUBMITS.register(ErrorReport.collectSubmits("E722", "Blaze Solver Render", Blaze::render));
    }

    public static void reset() {
        blazes.clear();
        lastOrder.clear();
        aliveIds.clear();
        deathEvents.clear();
        lastMob = null;
        failed = false;
        chatFailed = false;
        lastAlive = 0;
        liveTags = 0;
        mismatch = 0;
        blazeEntered = 0L;
        firstKill = 0L;
        isLowerBlaze = false;
        inBlazeRoom = false;
    }

    public static void onChatMessage(String msg) {
        if (msg.contains("PUZZLE FAIL!") && msg.contains("killed a Blaze in the wrong order")) chatFailed = true;
        else if (msg.contains("to reset Higher Or Lower")) { chatFailed = false; failed = false; firstKill = 0L; }
    }

    public static void onDeathEvent(Entity entity) {
        if (inBlazeRoom && entity instanceof net.minecraft.world.entity.monster.Blaze) deathEvents.add(entity.getId());
    }

    private static Room room() {
        Room.Tile tile = DungeonMap.roomPlayerIn();
        return tile == null ? null : tile.getOwner();
    }

    public static boolean shouldHide(Entity entity) {
        if (!inBlazeRoom || !DataStore.settings.blazeNoRender) return false;
        if (entity instanceof net.minecraft.world.entity.monster.Blaze) return true;
        return entity instanceof ArmorStand stand && blazes.contains(stand);
    }

    private static void tick(Minecraft mc) {
        if (!DataStore.settings.blazeEnabled || (!DataStore.settings.puzzleSolver && !DataStore.settings.blazeNoRender)) {
            inBlazeRoom = false;
            return;
        }
        Room room = room();
        RoomData data = room == null ? null : room.getData();
        String name = data == null ? null : data.getName();
        boolean in = !DungeonState.isInBoss() && ("Lower Blaze".equals(name) || "Higher Blaze".equals(name));

        if (in && !inBlazeRoom) {
            isLowerBlaze = "Lower Blaze".equals(name);
            lastAlive = 0;
            mismatch = 0;
            if (blazeEntered == 0L) blazeEntered = WallClock.ms();
        }
        inBlazeRoom = in;

        if (in) {
            updateBlazes(mc);
            if (DataStore.settings.puzzleSolver) checkCompletion(mc, room);
        }
    }

    private static final Map<ArmorStand, Integer> HP_MAP = new HashMap<>();
    private static final Comparator<ArmorStand> BY_HP = Comparator.comparingInt(HP_MAP::get);
    private static final Comparator<ArmorStand> BY_HP_DESC = BY_HP.reversed();
    private static AABB[] frameBoxes = new AABB[8];

    private static void updateBlazes(Minecraft mc) {
        blazes.clear();
        ClientLevel level = mc.level;
        if (level == null) return;

        HP_MAP.clear();
        liveTags = 0;
        Map<ArmorStand, Integer> hpMap = HP_MAP;
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof ArmorStand stand)) continue;
            Component name = stand.getCustomName();
            if (name == null) continue;
            Matcher m = BLAZE_HEALTH.matcher(name.getString());
            if (!m.find()) continue;
            int hp = parseHp(m.group(2));
            if (hp < 0) continue;
            hpMap.put(stand, hp);
            blazes.add(stand);
            if (!"0".equals(m.group(1)) && !(level.getEntity(stand.getId() - 1) instanceof LivingEntity mob && mob.isDeadOrDying())) liveTags++;
        }

        blazes.sort(isLowerBlaze ? BY_HP_DESC : BY_HP);

        boolean appeared = false;
        for (ArmorStand b : blazes) if (!lastOrder.contains(b)) { appeared = true; break; }
        if (appeared) {
            failed = false;
        } else {
            int killed = lastOrder.size() - blazes.size();
            for (int i = killed; i < lastOrder.size(); i++) {
                if (!blazes.contains(lastOrder.get(i))) { failed = true; break; }
            }
        }
        lastOrder.clear();
        lastOrder.addAll(blazes);
    }

    private static int parseHp(String group) {
        try {
            return Integer.parseInt(group.replace(",", ""));
        } catch (NumberFormatException e) {
            ErrorReport.send("E1308", "Blaze Solver", e);
            return -1;
        }
    }

    private static void checkCompletion(Minecraft mc, Room room) {
        ClientLevel level = mc.level;
        if (level == null) return;

        int alive = 0;
        boolean died = false;
        for (Entity entity : level.entitiesForRendering()) {
            if (!(entity instanceof net.minecraft.world.entity.monster.Blaze mob)) continue;
            Room.Tile at = DungeonMap.roomIn(mob.getBlockX(), mob.getBlockZ());
            if (at == null || at.getOwner() != room) continue;
            if (!dead(level, mob)) { alive++; aliveIds.add(mob.getId()); lastMob = mob; }
            else if (aliveIds.remove(mob.getId())) died = true;
        }
        if (aliveIds.removeAll(deathEvents)) died = true;
        deathEvents.clear();
        int before = lastAlive;
        lastAlive = alive;
        if (died && firstKill == 0L) firstKill = WallClock.ms();

        mismatch = liveTags > 0 && alive == 0 ? mismatch + 1 : 0;
        if (mismatch == 40) ErrorReport.alert("E1327", "Blaze Solver", liveTags + " blaze nametags show health but no living blaze is in the room");

        if (alive > 0 || before == 0 || failed || chatFailed) return;
        if (!died) {
            if (!com.system22.feature.dungeon.map.DungeonState.onDungeonSim()) ErrorReport.alert("E1328", "Blaze Solver", "the last " + before + " blazes in the room went away without dying, so no solve was sent | last one: health " + Math.round(lastMob.getHealth()) + ", " + Math.round(lastMob.distanceTo(mc.player)) + " blocks away");
            return;
        }

        long now = WallClock.ms();
        long kill = firstKill == 0L ? now : firstKill;
        long took = now - blazeEntered;
        if (took <= 0) ErrorReport.alert("E1309", "Blaze Solver", "solve time=" + took + "ms entered=" + blazeEntered + " now=" + now);
        long prev = DataStore.blazePB;
        boolean isPb = took > 0 && (prev <= 0 || took < prev);
        if (isPb && DungeonState.noSave())
            ErrorReport.alpha("E1011", "Blaze Solver", "personal best " + took + "ms shown but not saved (saved: " + prev + "ms)");
        else if (isPb) { DataStore.blazePB = took; DataStore.savePbs(); }
        String line = String.format(Locale.US, "Blaze solved in §b%.2fs§r | First killed at §b%.2fs",
            took / 1000.0, (kill - blazeEntered) / 1000.0);
        ChatUtil.msgHover(isPb ? line + " §d§lPB!" : line, PuzzlePb.hover(took, prev, isPb));
        String announce = DataStore.settings.blazeCompleteMessage;
        if (DataStore.settings.blazeSendComplete && announce != null && !announce.isBlank()
                && mc.player != null) {
            ChatUtil.partyChat(announce);
        }
    }

    private static boolean dead(ClientLevel level, LivingEntity mob) {
        if (mob.isDeadOrDying()) return true;
        if (!(level.getEntity(mob.getId() + 1) instanceof ArmorStand tag) || tag.getCustomName() == null) return false;
        Matcher m = BLAZE_HEALTH.matcher(tag.getCustomName().getString());
        return m.find() && "0".equals(m.group(1));
    }

    private static void render(LevelRenderContext ctx) {
        if (!inBlazeRoom || !DataStore.settings.puzzleSolver || !DataStore.settings.blazeEnabled) return;

        Minecraft mc = Minecraft.getInstance();
        if (blazes.isEmpty()) return;

        var s = DataStore.settings;
        SubmitNodeCollector out = ctx.submitNodeCollector();
        Vec3 cam = ctx.gameRenderer().mainCamera().position();

        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);

        int count = blazes.size();
        if (frameBoxes.length < count) frameBoxes = new AABB[count];
        for (int i = 0; i < count; i++) frameBoxes[i] = boxOf(i, s);
        AABB[] boxes = frameBoxes;

        RenderUtil.submit(out, ps, FILL, "E722", "Blaze Solver Render", (pose, fill) -> {
            for (int i = 0; i < count; i++) RenderUtil.fillBox(fill, pose.pose(), boxes[i], colorOf(i, s));
        });

        if (count > 1 && s.blazeShowLines && s.blazeLineWidth > 0f) {
            float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
            Vec3[] from = new Vec3[Math.min(3, count)];
            for (int i = 1; i < from.length; i++) from[i] = blazes.get(i - 1).getPosition(partial);
            RenderUtil.submit(out, ps, LINE, "E722", "Blaze Solver Render", (pose, line) -> {
                for (int i = 1; i < from.length; i++) {
                    drawLine(line, pose, from[i], boxes[i].getCenter(), colorOf(i, s), s.blazeLineWidth);
                }
            });
        }

        ps.popPose();
    }

    private static int colorOf(int index, Settings s) {
        return switch (index) {
            case 0 -> s.blazeFirstColor;
            case 1 -> s.blazeSecondColor;
            case 2 -> s.blazeThirdColor;
            default -> s.blazeOtherColor;
        };
    }

    private static AABB boxOf(int index, Settings s) {
        double w = index < s.blazeFirstWidthCount ? s.blazeFirstWidth : s.blazeOtherWidth;
        AABB bb = blazes.get(index).getBoundingBox();
        return new AABB(bb.minX - w, bb.minY - 2.0, bb.minZ - w,
                        bb.maxX + w, bb.maxY,       bb.maxZ + w);
    }

    private static void drawLine(VertexConsumer vc, PoseStack.Pose pose,
                                 Vec3 from, Vec3 to, int argb, float width) {
        float nx = (float) (to.x - from.x);
        float ny = (float) (to.y - from.y);
        float nz = (float) (to.z - from.z);
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len < 1.0E-4f) return;
        nx /= len; ny /= len; nz /= len;

        vc.addVertex(pose, (float) from.x, (float) from.y, (float) from.z)
          .setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(width);
        vc.addVertex(pose, (float) to.x, (float) to.y, (float) to.z)
          .setColor(argb).setNormal(pose, nx, ny, nz).setLineWidth(width);
    }
}
