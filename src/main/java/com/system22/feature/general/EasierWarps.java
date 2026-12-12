package com.system22.feature.general;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.system22.util.ErrorReport;
import com.system22.data.DataStore;
import com.system22.util.ChatUtil;
import com.system22.util.ItemUtil;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Inventory;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

public class EasierWarps {

    private record Warp(String name, String aliases, String command) {}

    private static final List<Warp> WARPS = List.of(
        new Warp("castle",      "ruin",                      "warp castle"),
        new Warp("museum",      "mu",                        "warp museum"),
        new Warp("wizard",      "wiz,rizz",                  "warp wizard"),
        new Warp("da",          "darkauction",               "warp da"),
        new Warp("crypt",       "",                          "warp crypt"),
        new Warp("barn",        "",                          "warp barn"),
        new Warp("desert",      "",                          "warp desert"),
        new Warp("trapper",     "trap,traphouse",            "warp trapper"),
        new Warp("park",        "",                          "warp park"),
        new Warp("jungle",      "",                          "warp jungle"),
        new Warp("howlingcave", "howl",                      "warp howl"),
        new Warp("goldmine",    "",                          "warp gold"),
        new Warp("dwarf",       "mines,dwarves,dwarven",     "warp mines"),
        new Warp("nucleus",     "nuke,nuc,cn",               "warp nucleus"),
        new Warp("forge",       "",                          "warp forge"),
        new Warp("golem",       "golemforge,gold",           "warp golem"),
        new Warp("spider",      "den",                       "warp spider"),
        new Warp("nest",        "top",                       "warp nest"),
        new Warp("arachne",     "sanctuary,arach,arac,ara",  "warp arachne"),
        new Warp("end",         "",                          "warp end"),
        new Warp("dragon",      "drag",                      "warp drag"),
        new Warp("void",        "sepulture",                 "warp void"),
        new Warp("nether",      "crimson,isle",              "warp isle"),
        new Warp("smold",       "smoldering",                "warp smold"),
        new Warp("kd",          "ku,koodra,kuudra,skull",    "warp kuudra"),
        new Warp("wasteland",   "waste",                     "warp wasteland"),
        new Warp("scarleton",   "scare",                     "warp scarleton"),
        new Warp("dragontail",  "dragont",                   "warp dragontail"),
        new Warp("garden",      "",                          "warp garden"),
        new Warp("deep",        "",                          "warp deep"),
        new Warp("bayou",       "",                          "warp bayou"),
        new Warp("base",        "camp",                      "warp basecamp"),
        new Warp("galatea",     "gal,tea",                   "warp galatea"),
        new Warp("canyon",      "torrhus",                   "warp canyon"),
        new Warp("spring",      "springs",                   "warp spring"),
        new Warp("murk",        "",                          "warp murk"),
        new Warp("restless",    "rest",                      "warp restless"),
        new Warp("safari",      "",                          "warp safari"),
        new Warp("atoll",       "lotus",                     "warp atoll"),
        new Warp("stonks",      "",                          "warp stonks"),
        new Warp("dh",          "deeznutz,d",                "warp dungeon_hub"),
        new Warp("jerry",       "",                          "savethejerrys"),
        new Warp("stash",       "",                          "pickupstash"),
        new Warp("seed",        "",                          "bz seed"),
        new Warp("kis",         "kismet",                    "bz kismet"),
        new Warp("sand",        "redsand",                   "bz enchanted red sand"),
        new Warp("myc",         "mycelium",                  "bz enchanted mycelium"),
        new Warp("ns",          "star",                      "bz nether star"),
        new Warp("tit",         "titanic",                   "bz titanic")
    );

    private static final String CALLS =
        "agatha,alc,alch,alchemist,alda,anita,aranya,archie,bartender,blacksmith,brynmor,build,builder,bulvar,"
        + "ahone,captain,carrolyn,clerk,clerk_seraphine,seraphine,crag,kuudra_gatekeeper,dalir,dean,duncan,"
        + "dusk,einary,community_shop,elizabeth,elle,fan,fann,pet_trainer,fear,fearmongerer,spooky,scott,ted,"
        + "forge_foreman,fred,alex,frozen,frozen_alex,gemma,gem,gemstone,geo,george,pet_collector,hoppity,"
        + "igrupan,jacob,jake,arrow,arrow_forger,jax,drill,drill_fuel_mechanic,jot,jotraeline,joel,junker_joel,"
        + "cat,kat,pet_sitter,kaus,kiara,fusion,fusionmachine,kysha,lumber,lumber_merchant,lumbermerchant,"
        + "engineer,mad_redstone_engineer,redstone,maddox,slayer,malik,marigold,max,maxwell,miria,moby,"
        + "dungeon,gatekeeper,mort,odger,ophelia,oringo,pablo,pesthunter,pesthunter_phillip,philip,phillip,joe,"
        + "plumber,plumberjoe,wind,wynd,mismyla,queen_mismyla,queenmismyla,nyx,queen,queennyx,roddy,rollim,"
        + "rosemary,janitor,rusty,shaggy,shady_bartender,shifty,sirih,sirius,spider_tamer,tamer,st_jerry,"
        + "stjerry,suus,talbot,taylor,terry,fairy,tia,tiathefairy,tomioka,tony,trevor,trinity,tyzzo,vincent,"
        + "vulcan,walter,weaver,wool,woolweaver,zog";

    public static void register(CommandDispatcher<FabricClientCommandSource> dispatcher) {
        for (Warp warp : WARPS) {
            for (String label : labels(warp)) add(dispatcher, label, warp.command(), () -> DataStore.settings.easierWarps);
        }
        for (String label : CALLS.split(",")) add(dispatcher, label, "call " + label, () -> DataStore.settings.easierCalls);
    }

    private static void add(CommandDispatcher<FabricClientCommandSource> dispatcher, String label, String command, BooleanSupplier enabled) {
        ErrorReport.command("E427", "Easier Warps", dispatcher.register(ClientCommands.literal(label)
            .requires(src -> enabled.getAsBoolean() && !Minecraft.getInstance().hasSingleplayerServer())
            .executes(ctx -> { run(command); return 1; })
            .then(ClientCommands.argument("args", StringArgumentType.greedyString())
                .executes(ctx -> {
                    run(command + " " + StringArgumentType.getString(ctx, "args"));
                    return 1;
                }))));
    }

    private static List<String> labels(Warp warp) {
        List<String> out = new ArrayList<>();
        out.add(warp.name());
        for (String alias : warp.aliases().split(",")) {
            String a = alias.trim();
            if (!a.isEmpty()) out.add(a);
        }
        return out;
    }

    private static void run(String command) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            var conn = mc.getConnection();
            if (conn == null || mc.player == null) return;
            if (command.startsWith("call ") && !hasAbiphone(mc.player.getInventory())) {
                ChatUtil.msg("§cYou need an Abiphone in your inventory to use call aliases");
                return;
            }
            conn.sendCommand(command);
        });
    }

    private static boolean hasAbiphone(Inventory inv) {
        for (int i = 0, n = inv.getContainerSize(); i < n; i++) {
            if (ItemUtil.skyblockId(inv.getItem(i)).startsWith("ABIPHONE")) return true;
        }
        return false;
    }
}
