package com.system22.feature.dev;

import com.mojang.brigadier.CommandDispatcher;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

public class ComposterCommand {

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        ErrorReport.command("E508", "Composter Command", dispatcher.register(
                ClientCommands.literal("composter")
                        .executes(ctx -> {
                            long omLeft   = ComposterTracker.getTimeLeftOmMs();
                            long fuelLeft = ComposterTracker.getTimeLeftFuelMs();

                            if (omLeft < 0 && fuelLeft < 0) {
                                ChatUtil.msg("Open the Composter to start tracking");
                                return 1;
                            }

                            long omEff   = omLeft   < 0 ? Long.MAX_VALUE : omLeft;
                            long fuelEff = fuelLeft < 0 ? Long.MAX_VALUE : fuelLeft;

                            if (fuelEff <= omEff) {
                                if (fuelLeft <= 0)
                                    ChatUtil.msg("Refill \u00a7aFuel");
                                else
                                    ChatUtil.msg("\u00a7aFuel\u00a7f runs out in " + ComposterTracker.fmtTime(fuelLeft));
                            } else {
                                if (omLeft <= 0)
                                    ChatUtil.msg("Refill \u00a7eOrganic Matter");
                                else
                                    ChatUtil.msg("\u00a7eOrganic Matter\u00a7f runs out in " + ComposterTracker.fmtTime(omLeft));
                            }
                            return 1;
                        })
        ));
    }
}
