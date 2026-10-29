package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.feature.general.Timer;
import com.system22.util.ChatUtil;
import com.system22.util.TimeParseUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

public class TimerCommand {

    private static final long MAX_DURATION_MS = 24L * 60 * 60 * 1000;

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        ErrorReport.command("E424", "Timer Command", dispatcher.register(
            ClientCommands.literal("timer")
                .executes(ctx -> { usage(); return 1; })
                .then(ClientCommands.literal("set")
                    .executes(ctx -> { usage(); return 1; })
                    .then(ClientCommands.argument("time", StringArgumentType.greedyString())
                        .executes(ctx -> {
                            set(StringArgumentType.getString(ctx, "time"));
                            return 1;
                        })))
                .then(ClientCommands.literal("show")
                    .executes(ctx -> { show(); return 1; }))
                .then(ClientCommands.literal("stop")
                    .executes(ctx -> { stop(); return 1; }))
        ));
    }

    private static void usage() {
        ChatUtil.msg("§cUsage: §f/timer set <time> §7| §f/timer show §7| §f/timer stop §7(e.g. /timer set 5m, /timer set 2m 40s)");
    }

    private static void set(String raw) {
        if (!DataStore.settings.timerDisplay) {
            ChatUtil.msg("§cTimer is off | Turn it on in /22 > General > Timer");
            return;
        }
        long durationMs = TimeParseUtil.parseToMs(raw, 1000L);
        if (durationMs <= 0) {
            ChatUtil.msg("§cInvalid time. Use a number of seconds, or combine h/m/s (e.g. 90, 5m, 2m 40s, 1h30m).");
            return;
        }
        durationMs = Math.min(durationMs, MAX_DURATION_MS);
        Timer.start(durationMs);
        ChatUtil.msg("§aTimer set to " + TimeParseUtil.formatShort(durationMs) + ".");
    }

    private static void show() {
        if (!Timer.isRunning()) {
            ChatUtil.msg("§7No timer running.");
            return;
        }
        ChatUtil.msg("§b" + TimeParseUtil.formatShort(Timer.remainingMs()) + " remaining.");
    }

    private static void stop() {
        if (!Timer.isRunning()) {
            ChatUtil.msg("§7No timer running.");
            return;
        }
        Timer.stop();
        ChatUtil.msg("§aTimer stopped.");
    }
}
