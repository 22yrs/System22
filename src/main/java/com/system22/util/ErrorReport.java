package com.system22.util;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.tree.CommandNode;
import com.system22.System22;
import com.system22.feature.misc.ErrorUploader;
import com.system22.feature.performance.PerfCost;
import com.system22.feature.performance.PerfReadout;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

public final class ErrorReport {

    private static final Logger LOG = LoggerFactory.getLogger("System22");
    private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();
    private static final List<Component> PENDING = new ArrayList<>();
    private static final List<String> REPORTS = new ArrayList<>();
    private static final List<Object[]> RECENT = new ArrayList<>();
    private static final Map<String, String> AUTO = new ConcurrentHashMap<>();
    private static final Field COMMAND = commandField();

    public static final int GRAY = 0x8E8E93;
    public static final int DIM = 0x555555;
    public static final int BLUE = 0x409CFF;
    public static final int WHITE = 0xFFFFFF;

    static {
        ClientPlayConnectionEvents.JOIN.register((h, s, client) -> {
            if (client.player == null) return;
            for (Component line : PENDING) client.player.sendSystemMessage(line);
            PENDING.clear();
        });
    }

    private ErrorReport() {}

    public static void send(String code, String feature, Throwable t) {
        if (!SEEN.add(code + feature)) return;
        String report = report(code, feature, t);
        LOG.error("[{}] {} failed\n{}", code, feature, report, t);
        show(code, feature, where(t), report);
        upload(code, feature, report);
    }

    public static void alert(String code, String feature, String detail) {
        if (!SEEN.add(code + feature)) return;
        String report = header(code, feature).append('\n').append(detail.length() > 400 ? detail.substring(0, 400) + "..." : detail).toString();
        LOG.error("[{}] {} failed\n{}", code, feature, report);
        show(code, feature, detail.length() > 60 ? detail.substring(0, 60) + "..." : detail, report);
        upload(code, feature, report);
    }

    private static void upload(String code, String feature, String report) {
        String head = report.lines().findFirst().orElse("");
        ErrorUploader.send(code, feature, report, id -> AUTO.put(head, id));
    }

    public static String autoId(String text) {
        if (text == null || AUTO.isEmpty()) return null;
        for (Map.Entry<String, String> e : AUTO.entrySet()) {
            if (!e.getKey().isEmpty() && text.contains(e.getKey())) return e.getValue();
        }
        return null;
    }

    public static String recent(long withinMs) {
        long now = System.currentTimeMillis();
        StringBuilder sb = new StringBuilder();
        synchronized (RECENT) {
            for (int i = RECENT.size() - 1, n = 0; i >= 0 && n < 5; i--) {
                Object[] r = RECENT.get(i);
                long age = now - (long) r[0];
                if (age > withinMs) break;
                if (sb.length() > 0) sb.append(", ");
                sb.append(r[1]).append(' ').append(r[2]).append(" (").append(Math.max(1, age / 60000)).append("m ago)");
                n++;
            }
        }
        return sb.toString();
    }

    private static void remember(String code, String feature) {
        synchronized (RECENT) {
            RECENT.add(new Object[]{System.currentTimeMillis(), code, feature});
            if (RECENT.size() > 20) RECENT.remove(0);
        }
    }

    private static void show(String code, String feature, String where, String report) {
        remember(code, feature);
        Minecraft mc = Minecraft.getInstance();
        if (mc == null) return;
        mc.execute(() -> {
            Component line = line(code, feature, where, report);
            if (mc.player != null) mc.player.sendSystemMessage(line);
            else PENDING.add(line);
        });
    }

    public static void logOnce(String code, String feature, String detail) {
        if (SEEN.add(code + feature)) LOG.warn("[{}] {}: {}", code, feature, detail);
    }

    public static void textMissed(String code, String feature, String detail) {
        LOG.warn("[{}] {} missed its game text\n{}", code, feature, detail);
    }

    public static void alpha(String code, String feature, String detail) {
        LOG.warn("[{}] {} (alpha or not Hypixel, nothing saved): {}", code, feature, detail);
    }

    public static void check(String code, String feature, String detail) {
        LOG.warn("[{}] {} check failed: {}", code, feature, detail);
    }

    public static void run(String code, String feature, Runnable body) {
        long s0 = PerfReadout.on ? System.nanoTime() : 0;
        try { body.run(); } catch (Throwable t) { send(code, feature, t); }
        if (s0 != 0) PerfCost.add(code, feature, PerfCost.OTHER, s0);
    }

    public static void chat(String code, String feature, Consumer<String> handler, String msg) {
        long s0 = PerfReadout.on ? System.nanoTime() : 0;
        try { handler.accept(msg); } catch (Throwable t) { send(code, feature, t); }
        if (s0 != 0) PerfCost.add(code, feature, PerfCost.OTHER, s0);
    }

    public static ClientTickEvents.StartTick startTick(String code, String feature, ClientTickEvents.StartTick body) {
        return mc -> { long s0 = PerfReadout.on ? System.nanoTime() : 0; try { body.onStartTick(mc); } catch (Throwable t) { send(code, feature, t); } if (s0 != 0) PerfCost.add(code, feature, PerfCost.TICK, s0); };
    }

    public static ClientTickEvents.EndTick endTick(String code, String feature, ClientTickEvents.EndTick body) {
        return mc -> { long s0 = PerfReadout.on ? System.nanoTime() : 0; try { body.onEndTick(mc); } catch (Throwable t) { send(code, feature, t); } if (s0 != 0) PerfCost.add(code, feature, PerfCost.TICK, s0); };
    }

    public static ClientTickEvents.EndLevelTick levelTick(String code, String feature, ClientTickEvents.EndLevelTick body) {
        return level -> { long s0 = PerfReadout.on ? System.nanoTime() : 0; try { body.onEndTick(level); } catch (Throwable t) { send(code, feature, t); } if (s0 != 0) PerfCost.add(code, feature, PerfCost.TICK, s0); };
    }

    public static LevelRenderEvents.BeforeGizmos beforeGizmos(String code, String feature, LevelRenderEvents.BeforeGizmos body) {
        return ctx -> { long s0 = PerfReadout.on ? System.nanoTime() : 0; try { body.beforeGizmos(ctx); } catch (Throwable t) { send(code, feature, t); } if (s0 != 0) PerfCost.add(code, feature, PerfCost.FRAME, s0); };
    }

    public static LevelRenderEvents.CollectSubmits collectSubmits(String code, String feature, LevelRenderEvents.CollectSubmits body) {
        return ctx -> { long s0 = PerfReadout.on ? System.nanoTime() : 0; try { body.collectSubmits(ctx); } catch (Throwable t) { send(code, feature, t); } if (s0 != 0) PerfCost.add(code, feature, PerfCost.FRAME, s0); };
    }

    public static HudElement hud(String code, String feature, HudElement body) {
        return (g, delta) -> { long s0 = PerfReadout.on ? System.nanoTime() : 0; try { body.extractRenderState(g, delta); } catch (Throwable t) { send(code, feature, t); } if (s0 != 0) PerfCost.add(code, feature, PerfCost.FRAME, s0); };
    }

    @SuppressWarnings("unchecked")
    public static <S> void command(String code, String feature, CommandNode<S> node) {
        Command<S> body = node.getCommand();
        if (body != null && COMMAND != null) {
            try {
                COMMAND.set(node, (Command<S>) ctx -> {
                    try { return body.run(ctx); }
                    catch (CommandSyntaxException e) { throw e; }
                    catch (Throwable t) { send(code, feature, t); return 0; }
                });
            } catch (Throwable t) { Warn.once("ErrorReport.command", t); }
        }
        for (CommandNode<S> child : node.getChildren()) command(code, feature, child);
    }

    private static Field commandField() {
        try {
            Field f = CommandNode.class.getDeclaredField("command");
            f.setAccessible(true);
            return f;
        } catch (Throwable t) {
            Warn.once("ErrorReport.commandField", t);
            return null;
        }
    }

    public static boolean ours(Screen s) {
        return s != null && s.getClass().getName().startsWith("com.system22.");
    }

    public static void screen(String code, Screen s, Throwable t) {
        String name = s.getClass().getSimpleName().replaceAll("(?<=[a-z])(?=[A-Z])", " ");
        send(code, name.isEmpty() ? "System22 Menu" : name, t);
    }

    public static int copy(int id) {
        if (id < 0 || id >= REPORTS.size()) {
            alert("E438", "Copy Report", "id=" + id + " reports=" + REPORTS.size());
            return 0;
        }
        Minecraft.getInstance().keyboardHandler.setClipboard(REPORTS.get(id));
        ChatUtil.msg("Report copied | Paste it in the Suggestion tab");
        return 1;
    }

    private static Component line(String code, String feature, String where, String report) {
        REPORTS.add(report);
        String copy = "/22 copyreport " + (REPORTS.size() - 1);
        String title = feature + " Hit a Bug";
        String error = "Error " + code.substring(1);
        Component hover = Component.empty()
                .append(Component.literal(title + " | " + error + "\n").withColor(WHITE))
                .append(Component.literal(where + "\n\n").withColor(GRAY))
                .append(Component.literal("Click to copy the report, then open /22,\n").withColor(GRAY))
                .append(Component.literal("go to the Suggestion tab, pick Bug Report and paste it").withColor(GRAY));
        String divider = divider();
        return Component.empty()
                .append(Component.literal(divider).withStyle(s -> s.withStrikethrough(true).withColor(DIM)))
                .append(Component.literal("\n  " + title + "\n").withColor(WHITE))
                .append(Component.literal("  " + error).withColor(GRAY))
                .append(Component.literal(" | ").withColor(DIM))
                .append(Component.literal("Paste in Suggestion Tab\n").withColor(GRAY))
                .append(Component.literal("  [ Copy Report ]\n").withColor(BLUE))
                .append(Component.literal(divider).withStyle(s -> s.withStrikethrough(true).withColor(DIM)))
                .withStyle(s -> s.withHoverEvent(new HoverEvent.ShowText(hover))
                        .withClickEvent(new ClickEvent.RunCommand(copy)));
    }

    public static String divider() {
        var o = Minecraft.getInstance().options;
        int px = (int) (ChatComponent.getWidth(o.chatWidth().get()) / Math.max(0.1, o.chatScale().get()));
        return " ".repeat(Math.max(8, (px - 8) / 4));
    }

    private static String where(Throwable t) {
        StackTraceElement top = firstOwnFrame(t);
        String name = t.getClass().getSimpleName();
        return top == null ? name : name + " at " + top.getFileName() + ":" + top.getLineNumber();
    }

    private static StringBuilder header(String code, String feature) {
        return new StringBuilder("Error ").append(code.substring(1)).append(" | ").append(feature).append(" Hit a Bug")
                .append("\nSystem22 ").append(code).append(" | v").append(System22.MOD_VERSION).append(" | MC ").append(System22.MC_VERSION);
    }

    static String report(String code, String feature, Throwable t) {
        StringBuilder sb = header(code, feature);
        int depth = 0;
        for (Throwable c = t; c != null && depth++ < 3; c = c.getCause()) {
            String msg = c.getMessage() == null ? "" : c.getMessage().strip().lines().findFirst().orElse("");
            if (c != t && !msg.isEmpty() && sb.indexOf(msg) >= 0) continue;
            sb.append(c == t ? "\n" : "\nCaused by ").append(c.getClass().getSimpleName());
            if (!msg.isEmpty()) sb.append(": ").append(msg.length() > 200 ? msg.substring(0, 200) + "..." : msg);
            int frames = 0;
            for (StackTraceElement e : c.getStackTrace()) {
                if (!e.getClassName().startsWith("com.system22.")) continue;
                sb.append(frames == 0 ? "\nat " : " < ")
                  .append(e.getClassName().substring(e.getClassName().lastIndexOf('.') + 1))
                  .append('.').append(e.getMethodName()).append(':').append(e.getLineNumber());
                if (++frames == 3) break;
            }
        }
        return sb.toString();
    }

    private static StackTraceElement firstOwnFrame(Throwable t) {
        for (StackTraceElement e : t.getStackTrace()) {
            if (e.getClassName().startsWith("com.system22.")) return e;
        }
        return null;
    }
}
