package com.system22.feature.dungeon.map;

import com.system22.data.DataStore;
import com.system22.util.ColorUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.PlayerFaceRenderer;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.saveddata.maps.MapDecoration;
import net.minecraft.world.scores.PlayerTeam;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Dungeon teammate roster + map player-head markers.
 *
 * The roster (name, class, skin, dead) is parsed from the tab list. A teammate in render distance
 * renders at their real (vanilla-interpolated) entity position; once out of render distance the
 * entity is gone, so the head falls back to the map-item decoration position — smoothly eased
 * between updates ({@link DungeonPlayer#setMapTarget}) since decorations only refresh a few times a
 * second. Both position sources resolve to the same map-pixel space, so the hand-off is seamless.
 *
 * Roster/render ported from Legitcat's {@code Scoreboard.DungeonPlayer} + {@code MapRenderer};
 * the decoration matching and ease are ported from NoammAddons's {@code MapUpdater}.
 */
public final class DungeonPlayers {

    private DungeonPlayers() {}

    /** Tablist row: [lvl] (rank) Name (Class Lvl) — captures name(2), class(3). */
    private static final Pattern TABLIST =
            Pattern.compile("^\\[(\\d+)] (?:\\[\\w+] )*(\\w+) .*?\\((\\w+)(?: (\\w+))*\\)$");

    /** How long an off-render head eases from its old map position to a new decoration target. */
    private static final long SMOOTH_MS = 350L;

    public static final class DungeonPlayer {
        String name;
        String clazz = "Unknown";
        PlayerSkin skin;
        Player entity;
        boolean dead = false;

        float mapX = 0f, mapZ = 0f, yaw = 0f;
        private float startX, startZ, startYaw;
        private float targetX, targetZ, targetYaw;
        private long animStart;
        private boolean hasTarget = false;

        DungeonPlayer(String name) { this.name = name; }

        String getName() { return name; }
        boolean isDead() { return dead; }
        PlayerSkin getSkin() { return skin; }
        Player getEntity() { return entity; }

        /**
         * Push a new decoration-derived map target. The first sample snaps (no slide in from the
         * 0,0 origin); afterwards the head eases from its current position over {@link #SMOOTH_MS}.
         * Ported from NoammAddons's {@code MapUpdater.smoothUpdatePlayer}.
         */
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

        /** Advance the ease toward the current target. Called once per frame before rendering. */
        void tickAnimation() {
            if (!hasTarget) return;
            float progress = Math.min(1f, (System.currentTimeMillis() - animStart) / (float) SMOOTH_MS);
            mapX = lerp(startX, targetX, progress);
            mapZ = lerp(startZ, targetZ, progress);
            yaw = interpolateYaw(startYaw, targetYaw, progress);
        }

        /**
         * Map-space render position. A loaded, alive entity uses its real (vanilla-interpolated)
         * world position; otherwise the smoothed decoration position. Both land in the same pixel
         * space — {@code (world + 201) / 1.6} == tile-grid * 20 — so the hand-off across the
         * render-distance boundary is seamless.
         */
        float[] mapRenderPosition() {
            if (entity != null && entity.isAlive()) {
                float x = (float) ((entity.getX() + 201.0) / 1.6);
                float z = (float) ((entity.getZ() + 201.0) / 1.6);
                return new float[]{ x, z };
            }
            return new float[]{ mapX, mapZ };
        }

        float mapRenderYaw() {
            return (entity != null && entity.isAlive()) ? entity.getYRot() : yaw;
        }
    }

    private static float lerp(float a, float b, float t) { return a + (b - a) * t; }

    /** Shortest-arc yaw interpolation (NoammAddons's {@code MathUtils.interpolateYaw}). */
    private static float interpolateYaw(float start, float target, float progress) {
        float delta = (target - start) % 360f;
        if (delta > 180f) delta -= 360f;
        if (delta < -180f) delta += 360f;
        return start + delta * progress;
    }

    private static final List<DungeonPlayer> teammates = new ArrayList<>();

    public static void reset() { teammates.clear(); }

    /** Refresh roster from the tab list (called each tick alongside the score parse). */
    public static void updateRoster(Minecraft mc) {
        ClientPacketListener conn = mc.getConnection();
        if (conn == null) return;

        List<PlayerInfo> ordered = new ArrayList<>(conn.getOnlinePlayers());
        ordered.sort(playerInfoOrder());

        for (PlayerInfo info : ordered) {
            Component disp = info.getTabListDisplayName();
            if (disp == null) continue;
            String line = ColorUtil.stripColors(disp.getString());
            Matcher m = TABLIST.matcher(line);
            if (!m.find()) continue;
            String name = m.group(2);
            String clazz = m.group(3);

            DungeonPlayer p = find(name);
            if (p == null) { p = new DungeonPlayer(name); teammates.add(p); }
            p.dead = "DEAD".equals(clazz);
            if (!"DEAD".equals(clazz)) p.clazz = clazz;
            if (p.skin == null) p.skin = info.getSkin();
            p.entity = null;
            if (mc.level != null) {
                for (Player e : mc.level.players()) {
                    if (e.getName().getString().equals(name)) { p.entity = e; break; }
                }
            }
        }
    }

    /** Vanilla {@code PlayerTabOverlay.PLAYER_COMPARATOR}: spectators last, then team name, then name. */
    private static Comparator<PlayerInfo> playerInfoOrder() {
        return Comparator
                .comparingInt((PlayerInfo i) -> isSpectator(i) ? 1 : 0)
                .thenComparing(DungeonPlayers::teamName)
                .thenComparing(i -> i.getProfile().name(), String.CASE_INSENSITIVE_ORDER);
    }

    private static boolean isSpectator(PlayerInfo info) {
        return info != null && info.getGameMode() == GameType.SPECTATOR;
    }

    private static String teamName(PlayerInfo info) {
        PlayerTeam team = info != null ? info.getTeam() : null;
        return team != null ? team.getName() : "";
    }

    /**
     * Position off-render teammate heads from the map decorations.
     *
     * Decorations arrive in Hypixel's party order ({@code icon-0}, {@code icon-1}, …). We walk them
     * in that order: the FRAME marker is always self; every other marker feeds the next living
     * (non-self, non-dead) teammate via a shared cursor. The cursor — rather than the raw key digit
     * — keeps the assignment contiguous no matter where the self/FRAME marker sits in the list, and
     * dead players (which get no marker) never consume a slot because they're pre-filtered out.
     *
     * Each marker becomes a smoothed target ({@link DungeonPlayer#setMapTarget}); the conversion is
     * the float form of the old {@code MapVec2i} math, done without integer truncation:
     * decoration coord → world ({@code center + decor * scale}) → render pixel ({@code (world + 201) / 1.6}).
     */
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
        int cursor = 0;
        for (MapDecoration decor : decorations.values()) {
            boolean frame = decor.getSpriteLocation().getPath().contains("frame");
            DungeonPlayer target;
            if (frame) {
                target = self;
            } else {
                target = cursor < living.size() ? living.get(cursor++) : null;
            }
            if (target == null) continue;

            float worldX = (float) (center.getX() + decor.x() * scale);
            float worldZ = (float) (center.getZ() + decor.y() * scale);
            float mx = (float) ((worldX + 201.0) / 1.6);
            float mz = (float) ((worldZ + 201.0) / 1.6);
            float markerYaw = decor.rot() * 360f / 16.0f;
            target.setMapTarget(mx, mz, markerYaw);
        }
    }

    /** Render all teammate heads onto the map (origin already translated to map content). */
    public static void render(GuiGraphics g, boolean renderNames) {
        Minecraft mc = Minecraft.getInstance();
        var matrices = g.pose();
        List<DungeonPlayer> list = new ArrayList<>(teammates);
        for (DungeonPlayer p : list) p.tickAnimation();
        boolean ownLast = DataStore.settings.mapPlayerHeadDrawOwnLast;
        if (ownLast) {
            for (DungeonPlayer p : list) if (!isSelf(mc, p)) renderHead(g, matrices, mc, p, renderNames);
            for (DungeonPlayer p : list) if (isSelf(mc, p)) renderHead(g, matrices, mc, p, renderNames);
        } else {
            for (DungeonPlayer p : list) renderHead(g, matrices, mc, p, renderNames);
        }
    }

    private static boolean isSelf(Minecraft mc, DungeonPlayer p) {
        return mc.player != null && p.getEntity() == mc.player;
    }

    private static void renderHead(GuiGraphics g, org.joml.Matrix3x2fStack matrices,
                                   Minecraft mc, DungeonPlayer player, boolean renderNames) {
        if (player.isDead()) return;
        float[] pos = player.mapRenderPosition();
        matrices.pushMatrix();
        matrices.translate(pos[0] - 2, pos[1] - 2);

        if (renderNames) {
            matrices.pushMatrix();
            matrices.scale(DataStore.settings.mapPlayerNamesScaling);
            g.drawCenteredString(mc.font, player.getName(), 0, 8, DataStore.settings.mapPlayerNameColor);
            matrices.popMatrix();
        }

        matrices.rotate((float) Math.toRadians(180.0 + player.mapRenderYaw()));
        boolean self = isSelf(mc, player);
        int bg = self ? DataStore.settings.mapPlayerHeadOwnBackground : DataStore.settings.mapPlayerHeadBackground;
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
            PlayerFaceRenderer.draw(g, player.getSkin(), -5, -5, 10);
        }
        matrices.popMatrix();
    }

    private static DungeonPlayer find(String name) {
        for (DungeonPlayer p : teammates) if (p.name.equals(name)) return p;
        return null;
    }

    /**
     * Whether player-name labels should show, matching the source:
     * holding Spirit Leap or Infinileap, or the Spirit-Leap / Teleport-to-Player menu is open.
     * (System22 has no Leap feature, so this is a small self-contained check.)
     */
    public static boolean shouldRenderNames(Minecraft mc) {
        if (mc.player == null) return false;
        if (MapColors.peeking()) return true;
        if (isHoldingLeap(mc)) return true;
        if (mc.screen != null && mc.screen.getTitle() != null) {
            String title = mc.screen.getTitle().getString();
            return "Spirit Leap".equals(title) || "Teleport to Player".equals(title);
        }
        return false;
    }

    private static boolean isHoldingLeap(Minecraft mc) {
        ItemStack stack = mc.player.getMainHandItem();
        CustomData cd = stack.get(DataComponents.CUSTOM_DATA);
        if (cd == null) return false;
        var tag = cd.copyTag();
        String id = tag.getString("id")
                .or(() -> tag.getCompound("ExtraAttributes").flatMap(e -> e.getString("id")))
                .orElse("");
        return "SPIRIT_LEAP".equals(id) || "INFINITE_SPIRIT_LEAP".equals(id);
    }
}
