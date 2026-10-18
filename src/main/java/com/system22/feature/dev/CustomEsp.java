/* Custom ESP and its mob list are from kittycat by TurtleOnFire2: https://github.com/TurtleOnFire2/kittycat (CC0 1.0) */
package com.system22.feature.dev;

import com.mojang.authlib.properties.Property;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.util.DevMode;
import com.system22.util.ErrorReport;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.OutputTarget;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CustomEsp {

    private CustomEsp() {}

    private record Mob(String beName, String name, String texture, float... hp) {}

    private record Shown(String beName, boolean box, boolean line) {}

    public static final int BOX_COLOR  = 0x66FFFFFF;
    public static final int LINE_COLOR = 0xFFFFFFFF;

    private static final int SCAN_TICKS = 10;

    private static final List<Mob> MOBS = List.of(
            new Mob("Crypt Ghoul", "Zombie", null, 2000f),
            new Mob("Golden Ghoul", "Zombie", null, 45000f),
            new Mob("Graveyard Zombie", "Zombie", null, 100f),
            new Mob("Old Wolf", "Wolf", null, 15000f),
            new Mob("Wolf", "Wolf", null, 250f),
            new Mob("Zombie Villager", "Zombie Villager", null, 120f),

            new Mob("Chicken", "Chicken", null, 20f),
            new Mob("Cow", "Cow", null, 50f),
            new Mob("Mushroom Cow", "Mooshroom", null, 50f),
            new Mob("Pig", "Pig", null, 50f),
            new Mob("Rabbit", "Rabbit", null, 130f),
            new Mob("Sheep", "Sheep", null, 50f),

            new Mob("Arachne's Keeper", "Spider", null, 3000f),
            new Mob("Broodmother", "Spider", null, 6000f),
            new Mob("Dasher Spider", "Spider", null, 170f, 210f, 900f, 1100f, 1400f),
            new Mob("Flint Skeleton", "Skeleton", null, 100f),
            new Mob("Rain Slime", "Slime", null, 400f, 1500f, 1000f),
            new Mob("Silverfish", "Silverfish", null, 50f),
            new Mob("Spider Jockey", "Skeleton", null, 220f, 280f, 1000f),
            new Mob("Splitter Spider", "Spider", null, 180f, 220f, 260f, 800f, 1100f, 1450f),
            new Mob("Voracious Spider", "Spider", null, 300f, 750f, 1150f, 1450f),
            new Mob("Weaver Spider", "Spider", null, 160f, 180f, 200f, 220f, 800f, 1200f, 1500f),

            new Mob("Enderman", "Enderman", null, 4500f, 6000f, 9000f),
            new Mob("Obsidian Defender", "Wither Skeleton", null, 10000f),
            new Mob("Seer", "Skeleton", null, 9500f),
            new Mob("Voidling Extremist", "Enderman", null, 8000000f),
            new Mob("Voidling Fanatic", "Enderman", null, 750000f),
            new Mob("Zealot", "Enderman", null, 13000f),
            new Mob("Zealot Bruiser", "Enderman", null, 65000f),

            new Mob("Blaze", "Blaze", null, 1200f, 250000f, 300000f, 500000f),
            new Mob("Flaming Spider", "Spider", null, 1000000f),
            new Mob("Flare", "Blaze", null, 5000000f),
            new Mob("Ghast", "Ghast", null, 100000f),
            new Mob("Kada Knight", "Zombified Piglin", null, 800000f),
            new Mob("Magma Cube", "Magma Cube", null, 400000f, 600000f),
            new Mob("Magma Cube Rider", "Zombified Piglin", null, 1200000f),
            new Mob("Matcho", "matcho ", "ef2daabb78a1f7aa12d145d88c0ca46b9e856f5534e9286e555faf0c291f4fd5", 750000f),
            new Mob("Millennia-Aged Blaze", "Blaze", null, 12000000f),
            new Mob("Mushroom Bull", "Mooshroom", null, 1000000f),
            new Mob("Smoldering Blaze", "Blaze", null, 2000000f),
            new Mob("Tentacle", "Zombie", null, 2500000f),
            new Mob("Wither Skeleton", "Wither Skeleton", null, 300000f),
            new Mob("Wither Spectre", "Wither Skeleton", null, 300000f),

            new Mob("Emerald Slime", "Slime", null, 80f, 150f),
            new Mob("Lapis Zombie", "Zombie", null, 200f),
            new Mob("Miner Skeleton", "Skeleton", null, 250f, 300f),
            new Mob("Miner Zombie", "Zombie", null, 250f, 300f),
            new Mob("Redstone Pigman", "Zombified Piglin", null, 250f),
            new Mob("Sneaky Creeper", "Creeper", null, 120f),

            new Mob("Ghost", "Creeper", null, 1000000f),
            new Mob("Glacite Bowman", "Glacite Bowman", "3e1cef33161ec42226aa8220f1b1cc02e8ede6dea7cdd487402f559f3c8fdab6", 750000f),
            new Mob("Glacite Caver", "Glacite Caver", "ef3178fb4bd2c629c218ec03fd4a96bfdc846b1f5625743c49eb205b873ae0d5", 800000f),
            new Mob("Glacite Mage", "Glacite Mage", "f941d0e9413b50507919e2679a02a034a37cd0661b7c2de646a076d636033f42", 825000f),
            new Mob("Glacite Mutt", "Wolf", null, 750000f),
            new Mob("Glacite Walker", "Ice Walker", "b2b12a814ced8af02cddf29a37e7f3011e430e8a18b38b706f27c6bd31650b65", 888f),
            new Mob("Goblin", "Goblin ", "3af28fbf046e5ddc735756836f62e798cc69a3816b4b4ccc86200da88e4963de", 800f),
            new Mob("Littlefoot", "Littlefoot ", "f2b33640bfb71557e0e1d852287263ceafc9bec205301acf046b7c29fe8cb37b", 2.5E7f),
            new Mob("Ghast", "Ghast", null, 50f),
            new Mob("Star Sentry", "Crystal Sentry", "d87b8f3cf1c1014883276f230501d5af1397699071bfab1ee294c861722cc2f", 10f),
            new Mob("Treasure Hoarder", "Treasuer Hunter", "b2b12a814ced8af02cddf29a37e7f3011e430e8a18b38b706f27c6bd31650b65", 15000f),

            new Mob("Automaton", "Iron Golem", null, 15000f, 20000f),
            new Mob("Grunt", "Team Treasurite", "4c85bdda8ffc233e738fb3ca7715e947a8e62a351031682da1ef6efcecf48f79", 18000f),
            new Mob("Grunt", "Team Treasurite", "83a4985545a3318293e7362b05293116063a6de86fbd45df5cce6662f4728133", 15000f),
            new Mob("Grunt", "Team Treasurite", "eaf2a8dfe1f8b21c446008a5c2a76b9dcc7ec202c2e08bbe4b5c29a898895451", 15000f),
            new Mob("Grunt", "Team Treasurite", "8030adf55b9f8a5acc8aca9488df08c3f3bf630926b347a755fd7e1b44e3ad60", 18000f),
            new Mob("Sludge", "Slime", null, 5000f, 10000f, 25000f),
            new Mob("Thyst", "Endermite", null, 5000f),
            new Mob("Yog", "Magma Cube", null, 35000f),

            new Mob("Howling Spirit", "Wolf", null, 7000f),
            new Mob("Pack Spirit", "Wolf", null, 6000f),
            new Mob("Soul of the Alpha", "Wolf", null, 31150f),

            new Mob("Chill", "Stray", null, 400f),
            new Mob("Tidedot", "Drowned", null, 4000f, 5000f, 6000f));

    public static final List<String> NAMES = MOBS.stream().map(Mob::beName).distinct().toList();

    private static final RenderType FILL = RenderType.create("system22:custom_esp_fill",
            RenderSetup.builder(RenderUtil.ESP_FILL_PIPELINE).setOutputTarget(OutputTarget.MAIN_TARGET).createRenderSetup());

    private static final Map<LivingEntity, Shown> shown = new LinkedHashMap<>();
    private static final Map<String, String> skins = new HashMap<>();
    private static int ticks;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E749", "Custom ESP", CustomEsp::tick));
        LevelRenderEvents.END_MAIN.register(ErrorReport.endMain("E750", "Custom ESP Render", CustomEsp::render));
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, world) -> { shown.clear(); skins.clear(); });
    }

    private static void tick(Minecraft mc) {
        Settings s = DataStore.settings;
        if (mc.level == null || !s.customEsp || !DevMode.isActive()) {
            shown.clear();
            return;
        }
        shown.keySet().removeIf(e -> !e.isAlive());
        if (ticks++ % SCAN_TICKS != 0) return;

        shown.clear();
        Map<String, List<Mob>> byName = new HashMap<>();
        List<Mob> textured = new ArrayList<>();
        for (Mob m : MOBS) {
            if (!s.customEspBoxMobs.contains(m.beName) && !s.customEspLineMobs.contains(m.beName)) continue;
            if (m.texture != null) textured.add(m);
            byName.computeIfAbsent(m.name, k -> new ArrayList<>()).add(m);
        }
        for (String n : s.customEspBoxMobs) if (!NAMES.contains(n)) ErrorReport.alert("E1714", "Custom ESP", "saved mob \"" + n + "\" is not in the mob list");
        for (String n : s.customEspLineMobs) if (!NAMES.contains(n)) ErrorReport.alert("E1714", "Custom ESP", "saved mob \"" + n + "\" is not in the mob list");
        if (byName.isEmpty()) return;

        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity mob) || !mob.isAlive()) continue;
            Mob m = match(mob, textured, byName);
            if (m != null) shown.put(mob, new Shown(m.beName, s.customEspBoxMobs.contains(m.beName), s.customEspLineMobs.contains(m.beName)));
        }
    }

    private static Mob match(LivingEntity e, List<Mob> textured, Map<String, List<Mob>> byName) {
        if (!textured.isEmpty() && e instanceof Player p) {
            String skin = skin(p);
            if (skin != null) for (Mob m : textured) if (skin.contains(m.texture)) return m;
        }
        List<Mob> named = byName.get(e.getName().getString());
        if (named == null) return null;
        float hp = (float) e.getAttributeBaseValue(Attributes.MAX_HEALTH);
        for (Mob m : named) for (float h : m.hp) if (h == hp) return m;
        return null;
    }

    private static String skin(Player p) {
        for (Property prop : p.getGameProfile().properties().get("textures")) {
            return skins.computeIfAbsent(prop.value(), v -> {
                try {
                    return new String(Base64.getDecoder().decode(v), StandardCharsets.UTF_8);
                } catch (IllegalArgumentException ex) {
                    ErrorReport.alert("E1713", "Custom ESP", "skin texture of " + p.getName().getString() + " is not base64");
                    return "";
                }
            });
        }
        return null;
    }

    private static void render(LevelRenderContext ctx) {
        if (shown.isEmpty()) return;
        if (!(ctx.bufferSource() instanceof MultiBufferSource.BufferSource buffers)) {
            ErrorReport.alert("E1712", "Custom ESP", "render buffers are " + ctx.bufferSource());
            return;
        }

        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Camera camera = mc.gameRenderer.getMainCamera();
        Vec3 cam = camera.position();
        Vector3fc fwd = camera.forwardVector();
        Vec3 crosshair = cam.add(fwd.x(), fwd.y(), fwd.z());

        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);
        PoseStack.Pose pose = ps.last();
        Settings s = DataStore.settings;

        VertexConsumer fill = buffers.getBuffer(FILL);
        for (var en : shown.entrySet()) {
            if (en.getValue().box() && !en.getKey().isRemoved()) {
                RenderUtil.fillBox(fill, pose.pose(), box(en.getKey(), partial), s.customEspBoxColors.getOrDefault(en.getValue().beName(), BOX_COLOR));
            }
        }
        buffers.endBatch(FILL);

        VertexConsumer line = buffers.getBuffer(TrapperEsp.LINE);
        for (var en : shown.entrySet()) {
            if (en.getValue().line() && !en.getKey().isRemoved()) {
                TrapperEsp.drawLine(line, pose, crosshair, box(en.getKey(), partial).getCenter(), s.customEspLineColors.getOrDefault(en.getValue().beName(), LINE_COLOR));
            }
        }
        buffers.endBatch(TrapperEsp.LINE);

        ps.popPose();
    }

    private static AABB box(Entity e, float partial) {
        return e.getBoundingBox().move(e.getPosition(partial).subtract(e.position()));
    }
}
