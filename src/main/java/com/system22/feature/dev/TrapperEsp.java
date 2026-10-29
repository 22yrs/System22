package com.system22.feature.dev;

import com.mojang.renderpearl.api.pipeline.BlendFunction;
import com.mojang.renderpearl.api.pipeline.ColorTargetState;
import com.mojang.renderpearl.api.pipeline.DepthStencilState;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.CompareOp;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.ColorUtil;
import com.system22.util.DevMode;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class TrapperEsp {

    private TrapperEsp() {}

    private static final Pattern TREVOR = Pattern.compile("\\[NPC] Trevor: You can find your (\\w+) animal near");
    private static final Pattern KILLED = Pattern.compile("Killing the animal rewarded you [\\d,]+ pelts?");

    private static final float LINE_WIDTH = 3f;

    private static final RenderType FILL = RenderType.create("system22:trapper_fill",
            RenderSetup.builder(RenderUtil.ESP_FILL_PIPELINE).setOitPipelines(RenderUtil.ESP_FILL_OIT).createRenderSetup());

    public static final RenderType LINE = RenderType.create("system22:trapper_line",
            RenderSetup.builder(RenderPipelines.register(RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
                    .withLocation(Identifier.fromNamespaceAndPath("system22", "pipeline/trapper_line"))
                    .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
                    .withDepthStencilState(new DepthStencilState(CompareOp.ALWAYS_PASS, false))
                    .build()))
                .setOitPipelines(RenderUtil.oitLines("system22_trapper_line", false))
                .createRenderSetup());

    private static Pattern target;
    private static final List<Entity> mobs = new ArrayList<>();
    private static AABB lastSeen;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E705", "Trapper ESP", TrapperEsp::tick));
        LevelRenderEvents.COLLECT_SUBMITS.register(ErrorReport.collectSubmits("E706", "Trapper ESP Render", TrapperEsp::render));
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, world) -> lastSeen = null);
    }

    public static void onChatMessage(String raw) {
        if (!DevMode.isActive() || !DataStore.settings.trapperEsp) return;
        if (raw.indexOf("Trevor") < 0 && raw.indexOf("pelt") < 0) return;
        String s = ColorUtil.stripColors(raw);
        Matcher m = TREVOR.matcher(s);
        if (m.find()) {
            target = Pattern.compile("\\b" + m.group(1) + "\\b", Pattern.CASE_INSENSITIVE);
            lastSeen = null;
        } else if (KILLED.matcher(s).find()) {
            target = null;
            lastSeen = null;
        }
    }

    private static void tick(Minecraft mc) {
        mobs.clear();
        if (!active(mc) || mc.level == null) return;

        for (Entity e : mc.level.entitiesForRendering()) {
            Component name = e.getCustomName();
            if (name == null || !target.matcher(ColorUtil.stripColors(name.getString())).find()) continue;
            mobs.add(e instanceof ArmorStand stand ? mobUnder(mc, stand) : e);
        }
        if (!mobs.isEmpty()) lastSeen = mobs.get(0).getBoundingBox();
    }

    private static boolean active(Minecraft mc) {
        return target != null && DevMode.isActive() && DataStore.settings.trapperEsp && onFarmingIslands(mc);
    }

    private static boolean onFarmingIslands(Minecraft mc) {
        if (mc.getConnection() == null) return false;
        for (PlayerInfo info : mc.getConnection().getListedOnlinePlayers()) {
            Component display = info.getTabListDisplayName();
            if (display != null && display.getString().contains("Farming Islands")) return true;
        }
        return false;
    }

    private static Entity mobUnder(Minecraft mc, ArmorStand stand) {
        return mc.level.getEntitiesOfClass(LivingEntity.class, stand.getBoundingBox().inflate(1.5, 3, 1.5),
                        e -> !(e instanceof ArmorStand) && !(e instanceof Player))
                .stream()
                .min(Comparator.comparingDouble(e -> e.distanceToSqr(stand)))
                .map(e -> (Entity) e)
                .orElse(stand);
    }

    private static void render(LevelRenderContext ctx) {
        Minecraft mc = Minecraft.getInstance();
        if (!active(mc)) return;
        SubmitNodeCollector out = ctx.submitNodeCollector();
        if (out == null) {
            ErrorReport.alert("E1707", "Trapper ESP", "render collector is missing");
            return;
        }

        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);

        List<AABB> boxes = new ArrayList<>();
        for (Entity e : mobs) {
            if (!e.isRemoved()) boxes.add(e.getBoundingBox().move(e.getPosition(partial).subtract(e.position())));
        }
        boolean live = !boxes.isEmpty();
        if (!live && lastSeen != null) boxes.add(lastSeen);
        if (boxes.isEmpty()) return;

        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 cam = camera.position();
        Vector3fc fwd = camera.forwardVector();
        Vec3 crosshair = cam.add(fwd.x(), fwd.y(), fwd.z());

        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);

        var s = DataStore.settings;
        int boxColor = live ? s.trapperBoxColor : s.trapperLastBoxColor;
        int lineColor = live ? s.trapperLineColor : s.trapperLastLineColor;
        RenderUtil.submit(out, ps, FILL, "E706", "Trapper ESP Render", (pose, fill) -> {
            for (AABB box : boxes) RenderUtil.fillBox(fill, pose.pose(), box, boxColor);
        });
        RenderUtil.submit(out, ps, LINE, "E706", "Trapper ESP Render", (pose, line) -> {
            for (AABB box : boxes) drawLine(line, pose, crosshair, box.getCenter(), lineColor);
        });

        ps.popPose();
    }

    public static void drawLine(VertexConsumer vc, PoseStack.Pose pose, Vec3 from, Vec3 to, int argb) {
        drawLine(vc, pose, from, to, argb, LINE_WIDTH);
    }

    public static void drawLine(VertexConsumer vc, PoseStack.Pose pose, Vec3 from, Vec3 to, int argb, float width) {
        Vec3 n = to.subtract(from).normalize();
        vc.addVertex(pose, (float) from.x, (float) from.y, (float) from.z)
          .setColor(argb).setNormal(pose, (float) n.x, (float) n.y, (float) n.z).setLineWidth(width);
        vc.addVertex(pose, (float) to.x, (float) to.y, (float) to.z)
          .setColor(argb).setNormal(pose, (float) n.x, (float) n.y, (float) n.z).setLineWidth(width);
    }
}
