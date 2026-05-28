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

    private static String fmt(long ms) {
        if (ms <= 0) return "--";
        long totalSec = ms / 1000;
        long min      = totalSec / 60;
        long sec      = totalSec % 60;
        long cs       = (ms % 1000) / 10;
        return min + "m " + sec + "." + (cs < 10 ? "0" : "") + cs + "s";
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
            if (real > 0) { totalReal += real; anyReal = true; }
            if (tick > 0) { totalTick += tick; anyTick = true; }
            String padded = name + ":";
            while (padded.length() < maxLen + 2) padded += " ";
            ChatUtil.msg("§7  " + padded + " §a" + fmt(real) + " §8(§7" + fmt(tick) + "§8)");
        }
        String padded = "Total:";
        while (padded.length() < maxLen + 2) padded += " ";
        ChatUtil.msg("§7  " + padded + " §e" + fmt(anyReal ? totalReal : 0) + " §8(§7" + fmt(anyTick ? totalTick : 0) + "§8)");
    }
}
