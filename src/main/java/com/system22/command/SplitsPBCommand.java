package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

public class SplitsPBCommand {

    private static final String TOTAL_ROW = "Best Splits";
    private static final int SPACE_W = 4;
    private static final int BOLD_SPACE_W = 5;
    private static final int COL_GAP = 12;

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(
            ClientCommands.literal("splitspb")
                .executes(ctx -> { show("M7"); return 1; })
                .then(ClientCommands.literal("reset")
                    .executes(ctx -> { resetUsage(); return 1; })
                    .then(ClientCommands.literal("all")
                        .executes(ctx -> { resetAll(); return 1; }))
                    .then(ClientCommands.argument("floor", StringArgumentType.word())
                        .executes(ctx -> {
                            resetFloor(StringArgumentType.getString(ctx, "floor"));
                            return 1;
                        })
                        .then(ClientCommands.argument("split", StringArgumentType.greedyString())
                            .executes(ctx -> {
                                resetSplit(StringArgumentType.getString(ctx, "floor"),
                                           StringArgumentType.getString(ctx, "split"));
                                return 1;
                            }))))
                .then(ClientCommands.argument("floor", StringArgumentType.word())
                    .executes(ctx -> {
                        show(StringArgumentType.getString(ctx, "floor"));
                        return 1;
                    }))
        );
    }

    private static void resetUsage() {
        ChatUtil.msg("§cUsage: §f/splitspb reset <floor> [split] §7| §f/splitspb reset all");
    }

    private static void resetAll() {
        int n = DataStore.clearSplitPBs();
        ChatUtil.msg("§aCleared §f" + n + "§a split PB" + (n == 1 ? "" : "s") + " across all floors.");
    }

    private static void resetFloor(String rawFloor) {
        String floor = DungeonState.normalizeFloor(rawFloor);
        if (floor == null) { ChatUtil.msg("§cInvalid floor. Use F1–F7 or M1–M7 (e.g. /splitspb reset m7)."); return; }
        int n = DataStore.clearSplitPBs(floor);
        if (n == 0) ChatUtil.msg("§7No " + floor + " split PBs to clear.");
        else ChatUtil.msg("§aCleared §f" + n + "§a " + floor + " split PB" + (n == 1 ? "" : "s") + ".");
    }

    private static void resetSplit(String rawFloor, String rawSplit) {
        String floor = DungeonState.normalizeFloor(rawFloor);
        if (floor == null) { ChatUtil.msg("§cInvalid floor. Use F1–F7 or M1–M7 (e.g. /splitspb reset m7 necron)."); return; }

        String match = null;
        for (String name : pbSplits(floor)) {
            if (name.equalsIgnoreCase(rawSplit.trim())) { match = name; break; }
        }
        if (match == null) {
            ChatUtil.msg("§cNo split called \"" + rawSplit.trim() + "\" on " + floor + ".");
            ChatUtil.msg("§7Splits: §f" + String.join("§7, §f", pbSplits(floor)));
            return;
        }

        if (DataStore.clearSplitPB(floor, match))
            ChatUtil.msg("§aCleared the §f" + floor + " " + match + "§a PB.");
        else
            ChatUtil.msg("§7No " + floor + " " + match + " PB to clear.");
    }

    private static List<String> pbSplits(String floor) {
        List<String> out = DungeonSplits.splitNames(floor);
        out.add(out.indexOf("Portal") + 1, "Boss Entry");
        return out;
    }

    private static int w(String s) {
        return Minecraft.getInstance().font.width(ChatUtil.stripColor(s));
    }

    private static String filler(int px) {
        if (px < SPACE_W) return "";
        int n = px / SPACE_W;
        int bold = Math.min(px - n * SPACE_W, n * (BOLD_SPACE_W - SPACE_W));
        return "§l" + " ".repeat(bold) + "§r" + " ".repeat(n - bold);
    }

    private static String cellLeft(String color, String text, int targetPx) {
        return color + text + filler(targetPx - w(text));
    }

    private static String cellRight(String color, String text, int targetPx) {
        return filler(targetPx - w(text)) + color + text;
    }

    private static void show(String rawFloor) {
        String floor = DungeonState.normalizeFloor(rawFloor);
        if (floor == null) {
            ChatUtil.msg("§cInvalid floor. Use F1–F7 or M1–M7 (e.g. /splitspb m4).");
            return;
        }

        List<String> rows = pbSplits(floor);
        List<String> realCol = new ArrayList<>();
        List<String> tickCol = new ArrayList<>();

        long totalReal = 0, totalTick = 0;
        boolean anyReal = false, anyTick = false;
        for (String name : rows) {
            long[] pb = DataStore.getSplitPB(floor, name);
            long real = pb != null ? pb[0] : 0;
            long tick = pb != null ? pb[1] : 0;
            if (!name.equals("Boss Entry")) {
                if (real > 0) { totalReal += real; anyReal = true; }
                if (tick > 0) { totalTick += tick; anyTick = true; }
            }
            realCol.add(TrackerSplits.fmt(real));
            tickCol.add(TrackerSplits.fmt(tick));
        }
        rows = new ArrayList<>(rows);
        rows.add(TOTAL_ROW);
        realCol.add(TrackerSplits.fmt(anyReal ? totalReal : 0));
        tickCol.add(TrackerSplits.fmt(anyTick ? totalTick : 0));

        String title = floor + " Splits PBs";
        int nameW = w(title);
        for (String s : rows) nameW = Math.max(nameW, w(s));
        nameW += COL_GAP;

        int realW = w("Real");
        for (String s : realCol) realW = Math.max(realW, w(s));
        realW += COL_GAP;

        int tickW = w("Tick");
        for (String s : tickCol) tickW = Math.max(tickW, w(s));
        tickW += COL_GAP;

        ChatUtil.msg(cellLeft("§b", title, nameW)
                + cellRight("§a", "Real", realW)
                + cellRight("§7", "Tick", tickW));

        String indent = filler(w(ChatUtil.prefix()));
        for (int i = 0; i < rows.size(); i++) {
            String name = rows.get(i);
            String color = name.equals(TOTAL_ROW) ? "§b" : DungeonSplits.chatColorFor(name);
            ChatUtil.raw(indent + cellLeft(color, name, nameW)
                    + cellRight("§a", realCol.get(i), realW)
                    + cellRight("§7", tickCol.get(i), tickW));
        }
    }
}
