package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.system22.util.ErrorReport;
import com.system22.data.DataStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.splits.ThornSplits;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

import java.util.ArrayList;
import java.util.List;

public class SplitsPBCommand {

    private static final String TOTAL_ROW = "Best Splits";
    private static final int COL_GAP = 12;
    private static final List<String> SECTIONS = List.of("S1", "S2", "S3", "S4");

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        ErrorReport.command("E423", "Splits Personal Best Command", dispatcher.register(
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
        ));
    }

    private static void resetUsage() {
        ChatUtil.msg("§cUsage: §f/splitspb reset <floor> [split] §7| §f/splitspb reset all");
    }

    private static void resetAll() {
        int n = DataStore.clearSplitPBs();
        ChatUtil.msg("§aCleared §f" + n + "§a split personal best" + (n == 1 ? "" : "s") + " on all floors");
    }

    private static void resetFloor(String rawFloor) {
        String floor = DungeonState.normalizeFloor(rawFloor);
        if (floor == null) { ChatUtil.msg("§cInvalid floor | Use E, F1-F7 or M1-M7, like /splitspb reset m7"); return; }
        int n = DataStore.clearSplitPBs(floor);
        if (n == 0) ChatUtil.msg("§7No " + floor + " split personal bests to clear");
        else ChatUtil.msg("§aCleared §f" + n + "§a " + floor + " split personal best" + (n == 1 ? "" : "s"));
    }

    private static void resetSplit(String rawFloor, String rawSplit) {
        String floor = DungeonState.normalizeFloor(rawFloor);
        if (floor == null) { ChatUtil.msg("§cInvalid floor | Use E, F1-F7 or M1-M7, like /splitspb reset m7 necron"); return; }

        String match = null;
        for (String name : pbSplits(floor)) {
            if (name.equalsIgnoreCase(rawSplit.trim())) { match = name; break; }
        }
        if (match == null) {
            ChatUtil.msg("§cNo split called \"" + rawSplit.trim() + "\" on " + floor);
            ChatUtil.msg("§7Splits: §f" + String.join("§7, §f", pbSplits(floor)));
            return;
        }

        if (DataStore.clearSplitPB(floor, match))
            ChatUtil.msg("§aCleared the §f" + floor + " " + match + "§a personal best");
        else
            ChatUtil.msg("§7No " + floor + " " + match + " personal best to clear");
    }

    private static List<String> pbSplits(String floor) {
        List<String> out = DungeonSplits.pbRows(floor);
        int t = out.indexOf("Terminals");
        if (t >= 0) out.addAll(t + 1, SECTIONS);
        int k = out.indexOf(ThornSplits.TOP);
        if (k >= 0) out.addAll(k + 1, ThornSplits.names(floor));
        return out;
    }

    private static String cellLeft(String color, String text, int targetPx) {
        return color + text + ChatUtil.filler(targetPx - ChatUtil.width(text));
    }

    private static String cellRight(String color, String text, int targetPx) {
        return ChatUtil.filler(targetPx - ChatUtil.width(text)) + color + text;
    }

    private static void show(String rawFloor) {
        String floor = DungeonState.normalizeFloor(rawFloor);
        if (floor == null) {
            ChatUtil.msg("§cInvalid floor | Use E, F1-F7 or M1-M7, like /splitspb m4");
            return;
        }

        List<String> rows = pbSplits(floor);
        DungeonSplits.addSumRows(rows);
        List<String> realCol = new ArrayList<>();
        List<String> tickCol = new ArrayList<>();

        long totalReal = 0, totalTick = 0;
        boolean anyReal = false, anyTick = false;
        for (String name : rows) {
            long[] pb = DungeonSplits.splitPb(floor, name);
            long real = pb != null ? pb[0] : 0;
            long tick = pb != null ? pb[1] : 0;
            if (DungeonSplits.inBestSplits(name) && !SECTIONS.contains(name) && !ThornSplits.ALL.contains(name)) {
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

        String title = floor + " Personal Bests";
        int nameW = ChatUtil.width(title);
        for (String s : rows) nameW = Math.max(nameW, ChatUtil.width(s));
        nameW += COL_GAP;

        int realW = ChatUtil.width("Real");
        for (String s : realCol) realW = Math.max(realW, ChatUtil.width(s));
        realW += COL_GAP;

        int tickW = ChatUtil.width("Tick");
        for (String s : tickCol) tickW = Math.max(tickW, ChatUtil.width(s));
        tickW += COL_GAP;

        ChatUtil.msg(cellLeft("§b", title, nameW)
                + cellRight("§a", "Real", realW)
                + cellRight("§7", "Tick", tickW));

        String indent = ChatUtil.filler(ChatUtil.width(ChatUtil.prefix()));
        for (int i = 0; i < rows.size(); i++) {
            String name = rows.get(i);
            String color = name.equals(TOTAL_ROW) ? "§b" : DungeonSplits.chatColorFor(name);
            ChatUtil.raw(indent + cellLeft(color, name, nameW)
                    + cellRight("§a", realCol.get(i), realW)
                    + cellRight("§7", tickCol.get(i), tickW));
        }
    }
}
