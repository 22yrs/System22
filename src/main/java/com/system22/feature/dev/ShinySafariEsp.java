package com.system22.feature.dev;

/* Sparkling name tag and WAX_ON particle rule are from tmap (TeslaMaps). Critter Safari name tag rule is from critterMod: https://github.com/MrCloudy2/critterMod (MIT) */

import com.mojang.blaze3d.vertex.PoseStack;
import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import com.system22.util.ColorUtil;
import com.system22.util.DevMode;
import com.system22.util.ErrorReport;
import com.system22.util.Location;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

public final class ShinySafariEsp {

    private ShinySafariEsp() {}

    private static final List<Entity> shiny = new ArrayList<>();
    private static final Set<UUID> waxed = new HashSet<>(), told = new HashSet<>();

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E792", "Shiny Safari ESP", ShinySafariEsp::tick));
        LevelRenderEvents.COLLECT_SUBMITS.register(ErrorReport.collectSubmits("E793", "Shiny Safari ESP Render", ShinySafariEsp::render));
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, world) -> {
            shiny.clear();
            waxed.clear();
            told.clear();
        });
    }

    private static boolean active() {
        return DevMode.isActive() && DataStore.settings.shinySafariEsp && "Safari".equals(Location.island());
    }

    public static void onParticle(ClientboundLevelParticlesPacket p) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || p.particle().getType() != ParticleTypes.WAX_ON || !active()) return;
        for (ArmorStand a : mc.level.getEntitiesOfClass(ArmorStand.class, AABB.ofSize(new Vec3(p.x(), p.y(), p.z()), 2, 2, 2))) waxed.add(a.getUUID());
    }

    private static void tick(Minecraft mc) {
        shiny.clear();
        if (!active() || mc.level == null) return;
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof ArmorStand tag)) continue;
            String name = tag.getCustomName() == null ? "" : ColorUtil.stripColors(tag.getCustomName().getString());
            if (!name.contains("SPARKLING") && !waxed.contains(tag.getUUID())) continue;
            Entity mob = mc.level.getEntity(tag.getId() - 1);
            shiny.add(mob instanceof LivingEntity && !(mob instanceof ArmorStand) && !(mob instanceof Player pl && pl.getUUID().version() == 4) ? mob : tag);
            if (told.add(tag.getUUID())) alert(mc, name);
        }
    }

    private static void alert(Minecraft mc, String name) {
        ChatUtil.msg("§6Sparkling critter §7" + (name.isEmpty() ? "nearby" : name));
        mc.gui.hud.setTimes(5, 50, 10);
        mc.gui.hud.setTitle(Component.literal("§6Sparkling!"));
        mc.gui.hud.setSubtitle(Component.literal("§7" + name));
    }

    private static void render(LevelRenderContext ctx) {
        if (!active() || shiny.isEmpty()) return;
        SubmitNodeCollector out = ctx.submitNodeCollector();
        if (out == null) return;
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        List<AABB> boxes = new ArrayList<>();
        for (Entity e : shiny) if (!e.isRemoved()) boxes.add(e.getBoundingBox().move(e.getPosition(partial).subtract(e.position())));
        if (boxes.isEmpty()) return;

        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 cam = camera.position();
        Vector3fc fwd = camera.forwardVector();
        Vec3 crosshair = cam.add(fwd.x(), fwd.y(), fwd.z());
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        var s = DataStore.settings;
        RenderUtil.submit(out, ps, TrapperEsp.FILL, "E793", "Shiny Safari ESP Render", (pose, fill) -> {
            for (AABB box : boxes) RenderUtil.fillBox(fill, pose.pose(), box, s.shinySafariBoxColor);
        });
        if (s.shinySafariLine) RenderUtil.submit(out, ps, TrapperEsp.LINE, "E793", "Shiny Safari ESP Render", (pose, line) -> {
            for (AABB box : boxes) TrapperEsp.drawLine(line, pose, crosshair, box.getCenter(), s.shinySafariLineColor);
        });
        ps.popPose();
    }
}
