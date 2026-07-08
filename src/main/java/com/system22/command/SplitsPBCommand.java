package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

import java.util.ArrayList;
import java.util.List;

public class SplitsPBCommand {

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(
            ClientCommandManager.literal("splitspb")
                .executes(ctx -> { show("M7"); return 1; })
                .then(ClientCommandManager.argument("floor", StringArgumentType.word())
                    .executes(ctx -> {
                        show(StringArgumentType.getString(ctx, "floor"));
                        return 1;
                    }))
        );
    }

    private static String normalizeFloor(String input) {
        if (input == null) return null;
        String s = input.trim().toUpperCase();
        if (s.length() == 1 && Character.isDigit(s.charAt(0))) s = "F" + s;
        if (s.length() != 2) return null;
        char p = s.charAt(0), n = s.charAt(1);
        if ((p != 'F' && p != 'M') || n < '1' || n > '7') return null;
        return s;
    }

    private static List<String> splitsFor(String floor) {
        String n = floor.substring(1);
        List<String> out = new ArrayList<>();
        out.add("Blood Open");
        out.add("Blood Clear");
        out.add("Portal");
        out.add("Boss Entry");
        switch (n) {
            case "1" -> out.add("Bonzo");
            case "2" -> out.add("Scarf");
            case "3" -> out.add("Professor");
            case "4" -> out.add("Thorn");
            case "5" -> out.add("Livid");
            case "6" -> { out.add("Terracottas"); out.add("Giants"); out.add("Sadan"); }
            case "7" -> {
                out.add("Maxor"); out.add("Storm"); out.add("Terminals");
                out.add("Goldor"); out.add("Necron");
                if (floor.equals("M7")) out.add("Dragons");
            }
        }
        return out;
    }

    /** Matches the Dungeon Splits HUD format: bare seconds under a minute, "M:SS.cc" above. */
    private static String fmt(long ms) {
        if (ms <= 0) return "--";
        double s = ms / 1000.0;
        if (s < 60) return String.format(java.util.Locale.US, "%.2f", s);
        int m = (int) (s / 60);
        return m + ":" + String.format(java.util.Locale.US, "%05.2f", s % 60);
    }

    /** Per-split name color, matching Blade's splits.json colors (mapped to vanilla codes). */
    private static String colorFor(String name) {
        return switch (name) {
            case "Blood Open", "Dragons"  -> "§4";
            case "Blood Clear", "Necron"  -> "§c";
            case "Boss Entry"             -> "§9";
            case "Portal"                 -> "§d";
            case "Terracottas", "Terminals" -> "§e";
            case "Giants", "Goldor"       -> "§6";
            case "Maxor"                  -> "§5";
            default                       -> "§3";
        };
    }

    private static void show(String rawFloor) {
        String floor = normalizeFloor(rawFloor);
        if (floor == null) {
            ChatUtil.msg("§cInvalid floor. Use F1–F7 or M1–M7 (e.g. /splitspb m4).");
            return;
        }
        List<String> names = splitsFor(floor);
        int maxLen = 0;
        for (String s : names) if (s.length() > maxLen) maxLen = s.length();

        ChatUtil.msg("§b" + floor + " Splits PBs:");
        long totalReal = 0, totalTick = 0;
        boolean anyReal = false, anyTick = false;
        for (String name : names) {
            long[] pb = DataStore.getSplitPB(floor, name);
            long real = pb != null ? pb[0] : 0;
            long tick = pb != null ? pb[1] : 0;
            if (!name.equals("Boss Entry")) {
                if (real > 0) { totalReal += real; anyReal = true; }
                if (tick > 0) { totalTick += tick; anyTick = true; }
            }
            String padded = name;
            while (padded.length() < maxLen + 2) padded += " ";
            ChatUtil.msg("  " + colorFor(name) + padded + " §a" + fmt(real) + "  §7" + fmt(tick));
        }
        ChatUtil.msg("  §bBest Splits: §a" + fmt(anyReal ? totalReal : 0) + "  §7" + fmt(anyTick ? totalTick : 0));
    }
}
