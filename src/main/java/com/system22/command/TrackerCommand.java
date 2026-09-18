package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.system22.data.DataStore;
import com.system22.data.TrackerPlayer;
import com.system22.data.TrackerStore;
import com.system22.feature.dungeon.map.DungeonState;
import com.system22.feature.dungeon.tracker.TrackerHooks;
import com.system22.feature.dungeon.tracker.TrackerSplits;
import com.system22.util.Background;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;

import java.util.Arrays;
import java.util.Locale;
import java.util.regex.Pattern;

public class TrackerCommand {

    private static final Pattern ARGS_SPLIT = Pattern.compile(" +");

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(
            ClientCommands.literal("tracker")
                .executes(ctx -> { OpenGuiCommand.openTracker(); return 1; })
                .then(ClientCommands.argument("args", StringArgumentType.greedyString())
                    .suggests((ctx, builder) -> {
                        String input = builder.getRemaining().toLowerCase(Locale.ROOT);
                        for (String s : new String[]{"note", "forget", "session", "stats", "show", "reload"}) {
                            if (s.startsWith(input)) builder.suggest(s);
                        }
                        for (String n : TrackerStore.players.keySet()) {
                            if (n.startsWith(input)) builder.suggest(n);
                        }
                        return builder.buildFuture();
                    })
                    .executes(ctx -> {
                        handle(ARGS_SPLIT.split(StringArgumentType.getString(ctx, "args")));
                        return 1;
                    }))
        );

        dispatcher.register(
            ClientCommands.literal("track")
                .executes(ctx -> { OpenGuiCommand.openTracker(); return 1; })
                .then(ClientCommands.argument("ign", StringArgumentType.word())
                    .suggests((ctx, builder) -> {
                        String input = builder.getRemaining().toLowerCase(Locale.ROOT);
                        for (String n : TrackerStore.players.keySet()) {
                            if (n.startsWith(input)) builder.suggest(n);
                        }
                        return builder.buildFuture();
                    })
                    .executes(ctx -> {
                        track(StringArgumentType.getString(ctx, "ign"));
                        return 1;
                    }))
        );
    }

    private static void track(String ign) {
        if (ign == null || ign.isBlank()) { OpenGuiCommand.openTracker(); return; }
        String name = ign.trim().toLowerCase(Locale.ROOT);
        if (TrackerStore.get(name) == null) {
            ChatUtil.msg("§cNo tracked runs with §f" + name + "§c yet.");
        }
        OpenGuiCommand.openTracker(name);
    }

    private static void handle(String[] a) {
        if (a.length == 0 || a[0].isBlank()) { OpenGuiCommand.openTracker(); return; }
        switch (a[0].toLowerCase(Locale.ROOT)) {
            case "note"    -> note(a);
            case "forget"  -> forget(a);
            case "session" -> session(a);
            case "stats"   -> stats();
            case "reload"  -> reload();
            case "show"    -> {
                if (a.length < 2) ChatUtil.msg("§cUsage: /tracker show <name> [floor]");
                else              show(a[1], a.length > 2 ? a[2] : null);
            }
            default        -> track(a[0]);
        }
    }

    private static void note(String[] a) {
        if (a.length < 2) { ChatUtil.msg("§cUsage: /tracker note <name> [text]"); return; }
        TrackerPlayer p = TrackerStore.get(a[1]);
        if (p == null) { ChatUtil.msg("§cNo tracked player named §f" + a[1]); return; }
        if (a.length < 3) {
            p.note = null;
            ChatUtil.msg("§7Cleared note for §f" + p.name);
        } else {
            p.note = String.join(" ", Arrays.copyOfRange(a, 2, a.length));
            ChatUtil.msg("§7Note for §f" + p.name + "§7: §d" + p.note);
        }
        TrackerStore.markPlayersDirty();
    }

    private static void forget(String[] a) {
        if (a.length < 2) { ChatUtil.msg("§cUsage: /tracker forget <name>"); return; }
        if (TrackerStore.players.remove(a[1].toLowerCase(Locale.ROOT)) == null) {
            ChatUtil.msg("§cNo tracked player named §f" + a[1]);
            return;
        }
        TrackerStore.markPlayersDirty();
        ChatUtil.msg("§7Forgot §f" + a[1].toLowerCase(Locale.ROOT));
    }

    private static void session(String[] a) {
        String sub = a.length > 1 ? a[1].toLowerCase(Locale.ROOT) : "";
        switch (sub) {
            case "start" -> {
                TrackerHooks.startSession();
                ChatUtil.msg("§aSession started.");
            }
            case "end" -> {
                if (TrackerHooks.session == null) { ChatUtil.msg("§cNo session running."); return; }
                String f = TrackerHooks.endSession();
                TrackerStore.flushNow();
                ChatUtil.msg(f == null ? "§7Session discarded (no runs)." : "§aSession saved.");
            }
            default -> {
                var s = TrackerHooks.session;
                if (s == null) { ChatUtil.msg("§7No session running. §8/tracker session start"); return; }
                ChatUtil.msg("§bSession §f" + s.runs + " runs §8| §f"
                        + TrackerSplits.fmtLong(s.elapsedSecs()) + " §8| §f"
                        + (s.scored == 0 ? "--" : Math.round(s.sPlusRate() * 100) + "% S+"));
            }
        }
    }

    private static void reload() {
        TrackerStore.reload(() -> ChatUtil.msg("§aReloaded §f" + TrackerStore.players.size()
                + " §aplayers and §f" + TrackerStore.floors.size() + " §afloors from disk."));
    }

    private static void stats() {
        int players = TrackerStore.players.size();
        Background.IO.execute(() -> {
            long bytes = TrackerStore.playersFileSize();
            int sessions = TrackerStore.listSessionFiles().size();
            Minecraft.getInstance().execute(() ->
                ChatUtil.msg("§bTracker §f" + players
                        + " §7players §8| §f" + sessions
                        + " §7sessions §8| §f"
                        + (bytes < 1024 ? bytes + "B" : Math.round(bytes / 1024.0) + "KB") + " §7on disk"));
        });
        ChatUtil.msg("§7Roster keeps players for §f" + DataStore.settings.trackerKeepDays
                + " §7days after their last run.");
    }

    private static void show(String name, String floorArg) {
        TrackerPlayer p = TrackerStore.get(name);
        if (p == null) { ChatUtil.msg("§cNo tracked player named §f" + name); return; }
        String floor = DungeonState.normalizeFloor(floorArg);
        if (floor == null) floor = "M7";

        ChatUtil.msg("§b" + p.name + " §7[§f" + floor + "§7] §8| §f"
                + (p.clazz == null ? "--" : p.clazz) + " §8| §f" + p.runsOn(floor) + " runs");
        if (p.note != null && !p.note.isBlank()) ChatUtil.raw("  §dnote §f" + p.note);

        for (String split : TrackerSplits.splitsFor(floor)) {
            TrackerPlayer.Agg agg = p.agg(floor, split);
            if (agg == null || agg.n == 0) continue;
            ChatUtil.raw("  §b" + split + " §7avg §a" + TrackerSplits.fmt(agg.median())
                    + " §7pb §a" + TrackerSplits.fmt(agg.pb())
                    + " §8x" + agg.n);
        }
        if (p.pre4Total > 0) {
            ChatUtil.raw("  §bPre4 §f" + p.pre4Hit + "/" + p.pre4Total
                    + " §8(" + Math.round((double) p.pre4Hit / p.pre4Total * 100) + "%)");
        }
        if (p.runs > 0) {
            ChatUtil.raw("  §bDPR §f" + String.format(Locale.US, "%.2f", (double) p.deaths / p.runs));
        }
    }
}
