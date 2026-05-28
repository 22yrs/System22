package com.system22.feature.dev;

import com.mojang.brigadier.CommandDispatcher;
import com.system22.util.ChatUtil;
import com.system22.util.DevMode;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;

public class ComposterCommand {

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        dispatcher.register(
                ClientCommandManager.literal("composter")
                        .executes(ctx -> {
                            if (!DevMode.isActive()) return 1;
                            long omLeft   = ComposterTracker.getTimeLeftOmMs();
                            long fuelLeft = ComposterTracker.getTimeLeftFuelMs();

                            if (omLeft < 0 && fuelLeft < 0) {
                                ChatUtil.msg("Open Composter to start Tracking");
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
        );
    }
}
