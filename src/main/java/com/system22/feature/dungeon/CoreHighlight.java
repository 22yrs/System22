package com.system22.feature.dungeon;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.splits.TerminalSplits;
import com.system22.util.ChatUtil;
import com.system22.util.ErrorReport;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;

public final class CoreHighlight {

    private static final int IDLE = 0, PHASE3 = 1, OPEN = 2, DONE = 3;
    private static final int INSIDE_TICKS = 5;
    private static final int OUTSIDE_TICKS = 10;
    private static final int SELF_DONE_TICKS = 20;
    private static final int TAB_REFRESH_TICKS = 10;
    private static final int GLOW_SIZE = 128;

    private static final Map<String, String> classes = new HashMap<>();
    private static final Set<String> alive = new HashSet<>();
    private static final Map<String, Integer> inside = new HashMap<>();
    private static final int[] corners = new int[4];
    private static final Identifier[] glow = new Identifier[2];
    private static int stage = IDLE;
    private static int tabTicks, selfIn, selfOut;

    private static boolean odinChecked;
    private static Object odinListener, odinMenu;
    private static Method odinOrder, odinSorting, odinName;

    private CoreHighlight() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E1434", "Core Highlight", CoreHighlight::tick));
        HudElementRegistry.attachElementAfter(VanillaHudElements.MISC_OVERLAYS, Identifier.fromNamespaceAndPath("system22", "core_highlight"),
            ErrorReport.hud("E1435", "Core Highlight HUD", (g, delta) -> {
                if (!DataStore.settings.coreHighlight || inside.isEmpty() || Minecraft.getInstance().gui.hud.isHidden()) return;
                for (int i = 0; i < corners.length; i++) if (corners[i] != 0) draw(g, i, corners[i]);
            }));
    }

    public static void onChatMessage(String raw) {
        if (!DataStore.settings.coreHighlight) return;
        String msg = ChatUtil.stripColor(raw);
        if (msg.contains(TerminalSplits.GOLDOR_LINE)) {
            reset();
            stage = PHASE3;
        } else if (stage != DONE && msg.contains("The Core entrance is opening")) {
            stage = OPEN;
        } else if (msg.contains("[BOSS] Necron:")) {
            reset();
            stage = DONE;
        }
    }

    public static void reset() {
        stage = IDLE;
        tabTicks = 0;
        selfIn = 0;
        selfOut = INSIDE_TICKS;
        classes.clear();
        alive.clear();
        inside.clear();
        Arrays.fill(corners, 0);
    }

    private static void tick(Minecraft mc) {
        if (stage == IDLE || stage == DONE || mc.level == null || mc.player == null) return;
        String self = mc.player.getGameProfile().name();
        if (--tabTicks <= 0) {
            tabTicks = TAB_REFRESH_TICKS;
            scanParty(mc, self);
        }
        if (stage == PHASE3 && TerminalSplits.getCurrentSection() != 3) return;
        if (CoreTimes.inCore(mc.player)) {
            selfOut = 0;
            if (++selfIn >= SELF_DONE_TICKS || stage == OPEN) {
                reset();
                stage = DONE;
                return;
            }
        } else {
            selfIn = 0;
            selfOut++;
        }

        inside.keySet().retainAll(alive);
        for (AbstractClientPlayer p : mc.level.players()) {
            String name = p.getGameProfile().name();
            if (p.isInvisible() || !alive.contains(name)) continue;
            int ticks = inside.getOrDefault(name, 0);
            if (CoreTimes.inCore(p)) inside.put(name, ticks + 1 < INSIDE_TICKS ? ticks + 1 : INSIDE_TICKS + OUTSIDE_TICKS - 1);
            else if (ticks > INSIDE_TICKS) inside.put(name, ticks - 1);
            else inside.remove(name);
        }
        Arrays.fill(corners, 0);
        if (inside.isEmpty() || selfOut < INSIDE_TICKS) return;

        List<String> order = odinOrder();
        if (order == null) order = classOrder();
        for (var e : inside.entrySet()) {
            int i = order.indexOf(e.getKey());
            if (e.getValue() < INSIDE_TICKS || i < 0 || i >= corners.length) continue;
            corners[i] = 0xFF000000 | DataStore.settings.coreHighlightColor;
        }
    }

    private static void scanParty(Minecraft mc, String self) {
        if (mc.getConnection() == null) return;
        alive.clear();
        boolean found = false;
        for (PlayerInfo info : mc.getConnection().getOnlinePlayers()) {
            String txt = CoreTimes.partyText(info);
            if (txt == null) continue;
            Matcher m = CoreTimes.PARTY_LINE.matcher(txt);
            if (!m.find()) {
                found |= txt.contains("(DEAD)");
                continue;
            }
            found = true;
            if (m.group(1).equals(self)) continue;
            classes.put(m.group(1), m.group(2));
            if (!txt.contains("DEAD")) alive.add(m.group(1));
        }
        if (!found && DungeonState.hasStarted())
            ErrorReport.alert("E1440", "Core Highlight", "no party members found in the tab list");
    }

    private static List<String> classOrder() {
        return classes.entrySet().stream()
            .sorted(Map.Entry.<String, String>comparingByValue().thenComparing(Map.Entry.comparingByKey()))
            .map(Map.Entry::getKey).toList();
    }

    private static List<String> odinOrder() {
        try {
            if (!odinChecked) {
                odinChecked = true;
                Class<?> listener = Class.forName("com.odtheking.odin.utils.skyblock.dungeon.DungeonListener");
                Class<?> menu = Class.forName("com.odtheking.odin.features.impl.dungeon.LeapMenu");
                odinListener = listener.getField("INSTANCE").get(null);
                odinMenu = menu.getField("INSTANCE").get(null);
                odinOrder = listener.getMethod("getLeapTeammates");
                odinSorting = menu.getMethod("getType");
                odinName = Class.forName("com.odtheking.odin.utils.skyblock.dungeon.DungeonPlayer").getMethod("getName");
            }
            if (odinName == null) return null;
            List<String> order = new ArrayList<>(4);
            if (((Enum<?>) odinSorting.invoke(odinMenu)).name().equals("NONE")) return order;
            for (Object p : (List<?>) odinOrder.invoke(odinListener)) order.add((String) odinName.invoke(p));
            return order;
        } catch (Throwable t) {
            odinName = null;
            if (FabricLoader.getInstance().isModLoaded("odin")) ErrorReport.send("E1439", "Core Highlight", t);
            return null;
        }
    }

    private static void draw(GuiGraphicsExtractor g, int corner, int color) {
        int w = g.guiWidth() / 2, h = g.guiHeight() / 2;
        boolean right = corner % 2 == 1, low = corner > 1;
        g.blit(RenderPipelines.GUI_TEXTURED, glow(DataStore.settings.coreHighlightEdge ? 1 : 0),
            right ? g.guiWidth() - w : 0, low ? g.guiHeight() - h : 0,
            right ? GLOW_SIZE : 0f, low ? GLOW_SIZE : 0f, w, h,
            right ? -GLOW_SIZE : GLOW_SIZE, low ? -GLOW_SIZE : GLOW_SIZE, GLOW_SIZE, GLOW_SIZE, color);
    }

    private static Identifier glow(int look) {
        if (glow[look] != null) return glow[look];
        NativeImage img = new NativeImage(GLOW_SIZE, GLOW_SIZE, false);
        for (int y = 0; y < GLOW_SIZE; y++) {
            for (int x = 0; x < GLOW_SIZE; x++) {
                float u = (x + 0.5f) / GLOW_SIZE, v = (y + 0.5f) / GLOW_SIZE;
                float r = (float) Math.sqrt(u * u + v * v);
                float a = look == 1 ? edge(u, v) : corner(r);
                int gray = look == 1 || a == 0f ? 255 : Math.round(255 * Math.min(0.43f, 0.8f * (1f - r)) / a);
                img.setPixel(x, y, Math.round(a * 255) << 24 | gray * 0x010101);
            }
        }
        Identifier id = Identifier.fromNamespaceAndPath("system22", "core_highlight_" + look);
        Minecraft.getInstance().getTextureManager().register(id, new DynamicTexture(id::toString, img) {{
            sampler = RenderSystem.getSamplerCache().getClampToEdge(FilterMode.LINEAR);
        }});
        return glow[look] = id;
    }

    private static float corner(float r) {
        return r < 0.5f ? 0.85f - 0.7f * r : Math.max(0f, 1f - r);
    }

    private static float edge(float u, float v) {
        float side = 0.85f * Math.max(0f, 1f - u / 0.144f) * Math.min(1f, (1f - v) / 0.15f);
        float end = 0.85f * Math.max(0f, 1f - v / 0.222f) * Math.min(1f, (1f - u) / 0.15f);
        return 1f - (1f - side) * (1f - end);
    }
}
