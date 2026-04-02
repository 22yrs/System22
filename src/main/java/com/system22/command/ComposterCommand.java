package com.system22.command;

import com.mojang.brigadier.CommandDispatcher;
import com.system22.feature.general.ComposterTracker;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

public class ComposterCommand {

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(
                ClientCommandManager.literal("composter")
                        .executes(ctx -> {
                            long omLeft   = ComposterTracker.getTimeLeftOmMs();
                            long fuelLeft = ComposterTracker.getTimeLeftFuelMs();

                            if (omLeft < 0 && fuelLeft < 0) {
                                ChatUtil.msg("No data — open your Composter first.");
                                return 1;
                            }

                            // Pick whichever runs out sooner (treat missing data as infinite)
                            long omEff   = omLeft   < 0 ? Long.MAX_VALUE : omLeft;
                            long fuelEff = fuelLeft < 0 ? Long.MAX_VALUE : fuelLeft;

                            if (fuelEff <= omEff) {
                                if (fuelLeft <= 0)
                                    ChatUtil.msg("§aFuel§f is empty — refill now");
                                else
                                    ChatUtil.msg("§aFuel§f runs out in " + ComposterTracker.fmtTime(fuelLeft));
                            } else {
                                if (omLeft <= 0)
                                    ChatUtil.msg("§eOrganic Matter§f is empty — refill now");
                                else
                                    ChatUtil.msg("§eOrganic Matter§f runs out in " + ComposterTracker.fmtTime(omLeft));
                            }
                            return 1;
                        })
        );
    }
}
