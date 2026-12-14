/* Custom ESP and its mob list are from kittycat by TurtleOnFire2: https://github.com/TurtleOnFire2/kittycat (CC0 1.0) */
/* Nametag to mob link, mob name filter, island names, Special Zealot, Shiny Pig and Moonglade Marsh / Torrhus Canyon critter rules are from SkyHanni: https://github.com/hannibal002/SkyHanni (LGPL 2.1) */
/* Mob names are from the Hypixel SkyBlock Wiki Bestiary: https://hypixelskyblock.minecraft.wiki/w/Bestiary */
/* Lotus Atoll critter and Hideyho rules are from GanKura: https://github.com/GanKuraDee/GanKura (LGPL 3.0) */
/* Critter Safari name tag rule is from critterMod: https://github.com/MrCloudy2/critterMod (MIT) */
/* Sparkling critter tag word is from Skyblocker: https://github.com/SkyblockerMod/Skyblocker (LGPL 3.0) */
package com.system22.feature.dev;

import com.mojang.authlib.properties.Property;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.system22.data.DataStore;
import com.system22.data.Settings;
import com.system22.util.ColorUtil;
import com.system22.util.DevMode;
import com.system22.util.ErrorReport;
import com.system22.util.Location;
import com.system22.util.RenderUtil;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLevelEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderContext;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.util.ARGB;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.axolotl.Axolotl;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.dolphin.Dolphin;
import net.minecraft.world.entity.animal.fish.Cod;
import net.minecraft.world.entity.animal.fish.Salmon;
import net.minecraft.world.entity.animal.fish.TropicalFish;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.frog.FrogVariants;
import net.minecraft.world.entity.animal.frog.Tadpole;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.entity.animal.squid.GlowSquid;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.entity.monster.Shulker;
import net.minecraft.world.entity.monster.cubemob.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3fc;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

public final class CustomEsp {

    private CustomEsp() {}

    private record Mob(String beName, String name, String texture, float... hp) {}

    private static final int SCAN_TICKS = 10;
    private static final int NO_AREA_SCANS = 20;
    private static final double HOLD = 1;
    private static final int FLICK_TICKS = 10;
    private static final double BUG_RANGE = 5;
    private static final double LABEL_SIZE = 0.8;
    private static final float LOTUM_WIDTH = 0.7f;
    private static final double BEEHEEMOTH_HP = 1_000_000;

    public record Area(String name, List<Group> groups) {}

    public record Group(String name, List<String> mobs) {}

    public static final List<Area> AREAS = areas("""
            Private Island: Bat, Creeper, Enderman, Skeleton, Slime, Spider, Witch, Zombie
            Hub: Crypt Ghoul, Golden Ghoul, Graveyard Zombie, Old Wolf, Shiny Pig, Wolf, Zombie Villager
            The Farming Islands: Chicken, Cow, Mushroom Cow, Pig, Rabbit, Sheep
            The Garden: Beetle, Cricket, Dragonfly, Earthworm, Field Mouse, Firefly, Fly, Locust, Lunar Moth, Mite, Mosquito, Moth, Praying Mantis,
                Rat, Slug, Timestalk Clone, Zombuddy
            Spider's Den: Arachne, Arachne's Brood, Arachne's Keeper, Broodmother, Dasher Spider, Flint Skeleton, Rain Slime, Silverfish,
                Slimey Slime, Spider Jockey, Splitter Spider, Toxic Rain Slime, Voracious Spider, Weaver Spider
            The End: Dragons, End Stone Protector, Enderman, Endermite, Nest Endermite, Obsidian Defender, Seer, Special Zealot, Voidling Extremist,
                Voidling Fanatic, Zealot, Zealot Bruiser
            Crimson Isle: Ashfang, Barbarian Duke X, Bezal, Bladesoul, Blaze, Dive Ghast, Flaming Spider, Flare, Ghast, Hellwisp, Kada Knight,
                Mage Outlaw, Magma Boss, Magma Cube, Magma Cube Rider, Matcho, Millennia-Aged Blaze, Mushroom Bull, Mutated Blaze, Pack Magma Cube,
                Smoldering Blaze, Vanquisher, Wither Skeleton, Wither Spectre
            Deep Caverns: Emerald Slime, Lapis Zombie, Miner Skeleton, Miner Zombie, Redstone Piglin, Sneaky Creeper
            Dwarven Mines: Creeper, Creeperlobber, Diamond Goblin, Fireslinger, Ghost, Glacite Bowman, Glacite Caver, Glacite Mage, Glacite Mutt,
                Glacite Walker, Goblin, Goblin Flamethrower, Golden Goblin, Knifethrower, Littlefoot, Murderlover, Pitfighter, Powder Ghast,
                Star Sentry, Superprotectron, Treasure Hoarder, Weakling
            Crystal Hollows: Automaton, Bal, Boss Corleone, Butterfly, Executive Sebastian, Executive Viper, Executive Wendy, Grunt, Key Guardian,
                Scatha, Sludge, Stoneworm, Thyst, Yog
            The Park: Howling Spirit, Pack Spirit, Soul of the Alpha
            Moonglade Marsh: Azure, Bambuleaf, Birries, Bogged, Chillblade, Chillshot, Cod, Coralot, Dreadwing, Ent, Follower Soul, Hewver,
                Hideonleaf, Honeyhog, Honeymite, Hydrospear, Invisibug, Joydive, Lumisquid, Mochibear, Mossybit, Murkbat, Nessie, Phanflare,
                Phanpyre, Poochtergeist, Restless Spirit, Salmon, Seacurse, Shellwise, Spike, Stag Beetle, Stridersurfer, Tadgang,
                The Loch Emperor, Tidetot, Verdant, Wetwing, Woodlouse
            Torrhus Canyon: Ant, Beeheemoth, Blue Jay, Brineling, Bunbun, Cheeky Tiki, Drybark, Dustybit, Ember, Firefox, Giant Isopod, Goldolot,
                Grizzly Bear, Groundhog, Haggard, Hideonsun, Hivethief, Honeybuzz, Mountain Goat, Pangolin, Parched, Pollendart, Puck, Queen Ant,
                Sepialot, Shrieky Tiki, Silkbreeze, Sneaky Tiki, Solar, Sprawl, Timil, Torrid, Water Snake
            Critter Safari / Cavern: Cavernfish, Chuckwalla, Driftling, Flitter, Gemzie, Rockmite, Scrappy, Shyworm, Snoozle
            Critter Safari / Forest: Bluebird, Fluffling, Foxtrot, Hideonfloor, Honeybug, Macaw, Parakeet, Treefrog, Woodchucker
            Critter Safari / Haunted: Areita, Bloodbat, Doomspiral, Duplico, Gazer, Gimmiegold, Hideonwall, Hideyho, Litterbug, Solsnatcher
            Critter Safari / Icy: Billygoat, Mantis Shrimp, Nozzlenose, Polaris, Shuddersquid, Strongarm, Tepid, Troodon, Wumpa
            Spooky Festival: Crazy Witch, Headless Horseman, Phantom Spirit, Scary Jerry, Trick or Treater, Wither Gourd, Wraith
            The Catacombs: Angry Archaeologist, Bat, Cellar Spider, Crypt Dreadlord, Crypt Lurker, Crypt Souleater, Fels, Frozen Adventurer, Golem,
                King Midas, Lonely Spider, Lost Adventurer, Mimic, Scared Skeleton, Shadow Assassin, Skeleton Grunt, Skeleton Lord, Skeleton Master,
                Skeleton Soldier, Skeletor, Skeletor Prime, Sniper, Super Archer, Super Tank Zombie, Tank Zombie, Terracotta, Undead,
                Undead Skeleton, Wither Guard, Wither Husk, Wither Miner, Withermancer, Zombie Commander, Zombie Grunt, Zombie Knight, Zombie Lord,
                Zombie Soldier
            Fishing / Water: Abyssal Miner, Agarimoo, Blue Ringed Octopus, Carrot King, Catfish, Deep Sea Protector, Frog Man, Guardian Defender,
                Inkling, Manta Ray, Mithril Grubber, Oasis Rabbit, Oasis Sheep, Poisoned Water Worm, Rider of the Deep, Sea Archer, Sea Leech,
                Sea Walker, Sea Witch, Snapping Turtle, Squid, Water Hydra, Water Worm, Wiki Tiki
            Fishing / Lava: Fiery Scuttler, Fire Eel, Fireproof Witch, Flaming Worm, Fried Chicken, Lava Blaze, Lava Flame, Lava Leech, Lava Pigman,
                Lord Jawbus, Magma Pillar, Magma Slug, Moogma, Plhlegblast, Pyroclastic Worm, Ragnarok, Taurus, Thunder, Volcanic Snail
            Fishing / Spooky Festival: Grim Reaper, Jumpin' Jack, Nightmare, Phantom Fisher, Scarecrow, Werewolf
            Fishing / Fishing Festival: Blue Shark, Great White Shark, Nurse Shark, Tiger Shark
            Fishing / Winter: Frosty, Frozen Steve, Grinch, Nutcracker, Reindrake, Yeti
            Fishing / Backwater Bayou: Alligator, Banshee, Bayou Sludge, Dumpster Diver, Titanoboa, Trash Gobbler
            Mythological Creatures: Cretan Bull, Gaia Construct, Harpy, King Minos, Manticore, Minos Champion, Minos Hunter, Minos Inquisitor,
                Minotaur, Siamese Lynx, Sphinx, Stranded Nymph
            Jerry: Blue Jerry, Golden Jerry, Green Jerry, Purple Jerry
            Kuudra: Blazing Golem, Blight, Dropship, Explosive Imp, Inferno Magma Cube, Kuudra Berserker, Kuudra Follower, Kuudra Knocker,
                Kuudra Landmine, Kuudra Slasher, Magma Follower, Wandering Blaze, Wither Sentry
            Lotus Atoll: Atoll Croaker, Drowned Captain, Flipflopper, Frog Prince, gorF, Lotum, Lotus Guardian, Lotusfish, Puddle Jumper, Seashine,
                Tewtil
            """);

    public static final List<String> NAMES = AREAS.stream().flatMap(a -> a.groups().stream()).flatMap(g -> g.mobs().stream()).distinct().toList();

    private static final Map<String, String> ALIASES = Map.of(
            "Endstone Protector", "End Stone Protector",
            "Siamese Lynxes", "Siamese Lynx",
            "Bagheera", "Siamese Lynx",
            "Azrael", "Siamese Lynx",
            "Crypt Undead", "Undead");

    private static final Map<String, List<String>> ISLANDS = Map.ofEntries(
            Map.entry("Private Island", List.of("Private Island")),
            Map.entry("Hub", List.of("Hub")),
            Map.entry("The Farming Islands", List.of("The Farming Islands")),
            Map.entry("The Garden", List.of("Garden")),
            Map.entry("Spider's Den", List.of("Spider's Den")),
            Map.entry("The End", List.of("The End")),
            Map.entry("Crimson Isle", List.of("Crimson Isle")),
            Map.entry("Deep Caverns", List.of("Deep Caverns")),
            Map.entry("Dwarven Mines", List.of("Dwarven Mines", "Mineshaft", "Crystal Hollows")),
            Map.entry("Crystal Hollows", List.of("Crystal Hollows")),
            Map.entry("The Park", List.of("The Park")),
            Map.entry("Moonglade Marsh", List.of("Moonglade Marsh")),
            Map.entry("Torrhus Canyon", List.of("Torrhus Canyon")),
            Map.entry("Critter Safari", List.of("Safari")),
            Map.entry("The Catacombs", List.of("Catacombs")),
            Map.entry("Fishing / Winter", List.of("Jerry's Workshop")),
            Map.entry("Fishing / Backwater Bayou", List.of("Backwater Bayou")),
            Map.entry("Mythological Creatures", List.of("Hub")),
            Map.entry("Kuudra", List.of("Kuudra")),
            Map.entry("Lotus Atoll", List.of("Lotus Atoll")));

    private static final Set<String> KNOWN_ISLANDS = Set.of("Private Island", "Private Island Guest", "Hub", "Dark Auction", "Jerry's Workshop",
            "The Farming Islands", "Garden", "Garden Guest", "Gold Mine", "Golemforge", "Deep Caverns", "Dwarven Mines", "Crystal Hollows", "Mineshaft",
            "Backwater Bayou", "Lotus Atoll", "The Park", "Moonglade Marsh", "Torrhus Canyon", "Spider's Den", "The End", "Crimson Isle",
            "Dungeon Hub", "Catacombs", "Kuudra", "The Rift", "Safari");

    private static final Map<String, Set<String>> WHERE = where();

    private static final Set<String> ROWS = Set.copyOf(NAMES);

    private static final Set<String> CRITTERS = rows("Critter Safari");
    private static final Set<String> RIDDEN = Set.of("Kada Knight", "Magma Cube Rider");

    private static final Set<String> BARE = rows("Torrhus Canyon", "Critter Safari", "Lotus Atoll");

    private static final Pattern NAME = Pattern.compile("(?:\\[Lv\\d+\\]|[^A-Za-z])*(.+?)(?:(?: ᛤ)? ([\\d█]).*)?");

    private static final Pattern PREFIX = Pattern.compile("(?:Flaming|Stormy|Speedy|Fortified|Healthy|Healing|Boomer|Golden|Stealth"
            + "|Blessed|Default|Empyrean|Exalted|Runic|Stalwart|Venerable|SPARKLING) .+");

    private static final Pattern JERRY = Pattern.compile("\\w+'s (\\w+ Jerry)a?");

    private static final Pattern SUMMON = Pattern.compile("^\\w+'s ");

    private static final Pattern CORRUPTED = Pattern.compile("(?<![^ ])\\SCorrupted (.+?)\\S(?= [\\d█])");

    private static final List<Mob> MOBS = List.of(
            new Mob("Bat", "Bat", null, 100f),

            new Mob("Crypt Ghoul", "Zombie", null, 2000f),
            new Mob("Golden Ghoul", "Zombie", null, 45000f),
            new Mob("Graveyard Zombie", "Zombie", null, 100f),
            new Mob("Old Wolf", "Wolf", null, 15000f),
            new Mob("Wolf", "Wolf", null, 250f),
            new Mob("Zombie Villager", "Zombie Villager", null, 120f),

            new Mob("Chicken", "Chicken", null, 20f),
            new Mob("Cow", "Cow", null, 50f),
            new Mob("Mushroom Cow", "Mooshroom", null, 50f),
            new Mob("Pig", "Pig", null, 50f),
            new Mob("Rabbit", "Rabbit", null, 130f),
            new Mob("Sheep", "Sheep", null, 50f),

            new Mob("Arachne's Keeper", "Spider", null, 3000f),
            new Mob("Broodmother", "Spider", null, 6000f),
            new Mob("Dasher Spider", "Spider", null, 170f, 210f, 900f, 1100f, 1400f),
            new Mob("Flint Skeleton", "Skeleton", null, 100f),
            new Mob("Rain Slime", "Slime", null, 400f, 1500f, 1000f),
            new Mob("Silverfish", "Silverfish", null, 50f),
            new Mob("Spider Jockey", "Skeleton", null, 220f, 280f, 1000f),
            new Mob("Splitter Spider", "Spider", null, 180f, 220f, 260f, 800f, 1100f, 1450f),
            new Mob("Voracious Spider", "Spider", null, 300f, 750f, 1150f, 1450f),
            new Mob("Weaver Spider", "Spider", null, 160f, 180f, 200f, 220f, 800f, 1200f, 1500f),

            new Mob("Enderman", "Enderman", null, 4500f, 6000f, 9000f),
            new Mob("Obsidian Defender", "Wither Skeleton", null, 10000f),
            new Mob("Seer", "Skeleton", null, 9500f),
            new Mob("Voidling Extremist", "Enderman", null, 8000000f),
            new Mob("Voidling Fanatic", "Enderman", null, 750000f),
            new Mob("Zealot", "Enderman", null, 13000f),
            new Mob("Zealot Bruiser", "Enderman", null, 65000f),

            new Mob("Blaze", "Blaze", null, 1200f, 250000f, 300000f, 500000f),
            new Mob("Flaming Spider", "Spider", null, 1000000f),
            new Mob("Flare", "Blaze", null, 5000000f),
            new Mob("Ghast", "Ghast", null, 100000f),
            new Mob("Kada Knight", "Zombified Piglin", null, 800000f),
            new Mob("Magma Cube", "Magma Cube", null, 400000f, 600000f),
            new Mob("Magma Cube Rider", "Zombified Piglin", null, 750000f),
            new Mob("Mage Outlaw", "Mage Outlaw", null, 70000000f),
            new Mob("Matcho", "matcho ", "ef2daabb78a1f7aa12d145d88c0ca46b9e856f5534e9286e555faf0c291f4fd5", 750000f),
            new Mob("Millennia-Aged Blaze", "Blaze", null, 12000000f),
            new Mob("Mushroom Bull", "Mooshroom", null, 1000000f),
            new Mob("Smoldering Blaze", "Blaze", null, 2000000f),
            new Mob("Hellwisp", "Zombie", null, 2500000f),
            new Mob("Wither Skeleton", "Wither Skeleton", null, 300000f),
            new Mob("Wither Spectre", "Wither Skeleton", null, 300000f),

            new Mob("Emerald Slime", "Slime", null, 80f, 150f),
            new Mob("Lapis Zombie", "Zombie", null, 200f),
            new Mob("Miner Skeleton", "Skeleton", null, 250f, 300f),
            new Mob("Miner Zombie", "Zombie", null, 250f, 300f),
            new Mob("Redstone Piglin", "Zombified Piglin", null, 250f),
            new Mob("Sneaky Creeper", "Creeper", null, 120f),

            new Mob("Ghost", "Creeper", null, 1000000f),
            new Mob("Glacite Bowman", "Glacite Bowman", "3e1cef33161ec42226aa8220f1b1cc02e8ede6dea7cdd487402f559f3c8fdab6", 750000f),
            new Mob("Glacite Caver", "Glacite Caver", "ef3178fb4bd2c629c218ec03fd4a96bfdc846b1f5625743c49eb205b873ae0d5", 800000f),
            new Mob("Glacite Mage", "Glacite Mage", "f941d0e9413b50507919e2679a02a034a37cd0661b7c2de646a076d636033f42", 825000f),
            new Mob("Glacite Mutt", "Wolf", null, 750000f),
            new Mob("Glacite Walker", "Ice Walker", "b2b12a814ced8af02cddf29a37e7f3011e430e8a18b38b706f27c6bd31650b65", 888f),
            new Mob("Goblin", "Goblin ", "3af28fbf046e5ddc735756836f62e798cc69a3816b4b4ccc86200da88e4963de", 800f),
            new Mob("Littlefoot", "Littlefoot ", "f2b33640bfb71557e0e1d852287263ceafc9bec205301acf046b7c29fe8cb37b", 2.5E7f),
            new Mob("Ghast", "Ghast", null, 50f),
            new Mob("Star Sentry", "Crystal Sentry", "d87b8f3cf1c1014883276f230501d5af1397699071bfab1ee294c861722cc2f", 10f),
            new Mob("Treasure Hoarder", "Treasuer Hunter", "b2b12a814ced8af02cddf29a37e7f3011e430e8a18b38b706f27c6bd31650b65", 15000f),

            new Mob("Automaton", "Iron Golem", null, 15000f, 20000f),
            new Mob("Grunt", "Team Treasurite", "4c85bdda8ffc233e738fb3ca7715e947a8e62a351031682da1ef6efcecf48f79", 18000f),
            new Mob("Grunt", "Team Treasurite", "83a4985545a3318293e7362b05293116063a6de86fbd45df5cce6662f4728133", 15000f),
            new Mob("Grunt", "Team Treasurite", "eaf2a8dfe1f8b21c446008a5c2a76b9dcc7ec202c2e08bbe4b5c29a898895451", 15000f),
            new Mob("Grunt", "Team Treasurite", "8030adf55b9f8a5acc8aca9488df08c3f3bf630926b347a755fd7e1b44e3ad60", 18000f),
            new Mob("Sludge", "Slime", null, 5000f, 10000f, 25000f),
            new Mob("Thyst", "Endermite", null, 5000f),
            new Mob("Yog", "Magma Cube", null, 35000f),

            new Mob("Howling Spirit", "Wolf", null, 7000f),
            new Mob("Pack Spirit", "Wolf", null, 6000f),
            new Mob("Soul of the Alpha", "Wolf", null, 31150f),

            new Mob("Tidetot", "Drowned", null, 4000f),
            new Mob("Seacurse", "Drowned", null, 5000f),
            new Mob("Hydrospear", "Drowned", null, 6000f),
            new Mob("Restless Spirit", "Wolf", null, 125000f),
            new Mob("Poochtergeist", "Wolf", null, 500000f),
            new Mob("Follower Soul", "Wolf", null, 3000000f),

            new Mob("Blue Jay", "Parrot", null, 1000f));

    private static final RenderType FILL = RenderType.create("system22:custom_esp_fill",
            RenderSetup.builder(RenderUtil.ESP_FILL_PIPELINE).setOitPipelines(RenderUtil.ESP_FILL_OIT).createRenderSetup());

    private static final Set<LivingEntity> shown = new HashSet<>();
    private static final Map<String, String> skins = new HashMap<>();
    private static final Map<LivingEntity, Integer> tiers = new HashMap<>();
    private static final Set<ArmorStand> bugs = new HashSet<>();
    private static final Set<ArmorStand> tags = new HashSet<>();
    private static final Set<LivingEntity> ridden = new HashSet<>();
    private static volatile Map<Entity, Integer> glow = Map.of();
    private static LivingEntity nearest;
    private static long nearestSince;
    private static int ticks;
    private static int noArea;

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E749", "Custom ESP", CustomEsp::tick));
        LevelRenderEvents.COLLECT_SUBMITS.register(ErrorReport.collectSubmits("E750", "Custom ESP Render", CustomEsp::render));
        ClientLevelEvents.AFTER_CLIENT_LEVEL_CHANGE.register((client, world) -> {
            shown.clear();
            tags.clear();
            ridden.clear();
            skins.clear();
            tiers.clear();
            bugs.clear();
            glow = Map.of();
            nearest = null;
            noArea = 0;
        });
    }

    private static void tick(Minecraft mc) {
        Settings s = DataStore.settings;
        if (mc.level == null || !s.customEsp || !DevMode.isActive()) {
            shown.clear();
            tags.clear();
            ridden.clear();
            return;
        }
        shown.removeIf(e -> !e.isAlive());
        bugs.removeIf(e -> !e.isAlive());
        if (ticks++ % SCAN_TICKS != 0) return;

        shown.clear();
        tags.clear();
        ridden.clear();
        for (String n : s.customEspMobs) if (n == null || !ROWS.contains(n)) ErrorReport.logOnce("E1714", "Custom ESP", "saved mob \"" + n + "\" is not in the mob list");
        if (s.customEspRenderType < 0 || s.customEspRenderType > 3) ErrorReport.logOnce("E1723", "Custom ESP", "render type " + s.customEspRenderType + " is not 0 (Outline), 1 (Box), 2 (Box Outline) or 3 (Filled Outline), drawing outlines");
        if (s.customEspMobs.isEmpty()) return;

        String island = Location.island();
        noArea = island.isEmpty() && Location.skyBlockTab() ? noArea + 1 : 0;
        if (noArea >= NO_AREA_SCANS) {
            for (String n : s.customEspMobs) {
                if (WHERE.containsKey(n)) {
                    ErrorReport.logOnce("E1716", "Custom ESP", "the SkyBlock tab list has had no Area line for 10s, so " + n + " can't be found");
                    break;
                }
            }
        }
        if (!island.isEmpty() && !KNOWN_ISLANDS.contains(island))
            ErrorReport.logOnce("E1726", "Custom ESP", "the tab list area \"" + island + "\" is not a known island, so mobs tied to an island are not drawn there");
        Set<String> picked = new HashSet<>();
        for (String n : s.customEspMobs) if (here(n, island)) picked.add(n);
        if (picked.isEmpty()) return;

        Map<String, List<Mob>> byName = new HashMap<>();
        List<Mob> textured = new ArrayList<>();
        for (Mob m : MOBS) {
            if (!picked.contains(m.beName)) continue;
            if (m.texture != null) textured.add(m);
            byName.computeIfAbsent(m.name, k -> new ArrayList<>()).add(m);
        }

        Map<LivingEntity, String> tagRows = new HashMap<>();
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof ArmorStand tag)) continue;
            String n = tagged(tag);
            LivingEntity mob = n == null ? null : under(mc.level, tag, n);
            if (mob == null || !mob.isAlive()) continue;
            tagRows.put(mob, n);
            if (picked.contains(n)) { shown.add(mob); tags.add(tag); }
            if (picked.contains(n) && RIDDEN.contains(n) && mob.getVehicle() instanceof LivingEntity) ridden.add(mob);
        }
        for (Entity e : mc.level.entitiesForRendering()) {
            if (!(e instanceof LivingEntity mob) || e instanceof ArmorStand || !mob.isAlive()) continue;
            String n = special(mc.level, mob, island);
            if (!picked.contains(n)) {
                Mob m = match(mob, textured, byName);
                String row = tagRows.get(mob);
                if (m != null && row != null && !m.beName.equals(row)) {
                    ErrorReport.logOnce("E1725", "Custom ESP", "\"" + row + "\" tag on " + mob.getName().getString() + " "
                            + (int) mob.getAttributeBaseValue(Attributes.MAX_HEALTH) + " also fits the " + m.beName + " health row, the tag wins");
                    m = null;
                }
                n = m == null ? null : m.beName;
            }
            if (picked.contains(n)) shown.add(mob);
            if (picked.contains(n) && RIDDEN.contains(n) && mob.getVehicle() instanceof LivingEntity) ridden.add(mob);
        }
        if (picked.contains("Invisibug")) shown.addAll(bugs);
    }

    public static void onParticle(ClientboundLevelParticlesPacket p) {
        Settings s = DataStore.settings;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !s.customEsp || !DevMode.isActive() || !s.customEspMobs.contains("Invisibug")
                || p.particle().getType() != ParticleTypes.CRIT || !"Moonglade Marsh".equals(Location.island())) return;
        Vec3 at = new Vec3(p.x(), p.y(), p.z());
        for (ArmorStand b : bugs) if (b.position().distanceTo(at) < BUG_RANGE) return;
        ArmorStand bug = null;
        double best = Double.MAX_VALUE;
        for (ArmorStand a : mc.level.getEntitiesOfClass(ArmorStand.class, AABB.ofSize(at, BUG_RANGE * 2, BUG_RANGE * 2, BUG_RANGE * 2))) {
            double d = a.distanceToSqr(at);
            if (d < best) {
                bug = a;
                best = d;
            }
        }
        if (bug == null || !bug.isAlive() || bug.hasCustomName()) return;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (!bug.getItemBySlot(slot).isEmpty()) return;
        }
        bugs.add(bug);
        shown.add(bug);
    }

    public static boolean marked(Entity e) {
        return !shown.isEmpty() && (shown.contains(e) || tags.contains(e));
    }

    public static int outline(Entity e) {
        Map<Entity, Integer> g = glow;
        return g.isEmpty() ? 0 : g.getOrDefault(e, 0);
    }

    private static Set<String> rows(String... areas) {
        Set<String> names = Set.of(areas);
        return AREAS.stream().filter(a -> names.contains(a.name()))
                .flatMap(a -> a.groups().stream()).flatMap(g -> g.mobs().stream()).collect(Collectors.toUnmodifiableSet());
    }

    private static List<Area> areas(String text) {
        Map<String, List<Group>> out = new LinkedHashMap<>();
        for (String line : text.strip().replaceAll(",\\s*\\n\\s*", ", ").split("\n")) {
            String[] kv = line.split(": ", 2), key = kv[0].split(" / ", 2);
            out.computeIfAbsent(key[0], k -> new ArrayList<>()).add(new Group(key.length > 1 ? key[1] : "", List.of(kv[1].split(", "))));
        }
        List<Area> list = new ArrayList<>();
        out.forEach((k, v) -> list.add(new Area(k, List.copyOf(v))));
        return List.copyOf(list);
    }

    private static String clean(ArmorStand tag) {
        if (tag.getCustomName() == null) return null;
        return CORRUPTED.matcher(ColorUtil.stripColors(tag.getCustomName().getString())).replaceFirst("$1");
    }

    private static String tagged(ArmorStand tag) {
        String t = clean(tag);
        if (t == null) return null;
        if (t.equals("SHINY PIG")) return "Shiny Pig";
        if (SUMMON.matcher(t).find()) return null;
        Matcher m = NAME.matcher(t);
        if (!m.matches()) return null;
        String n = m.group(1);
        Matcher jerry = JERRY.matcher(n);
        if (jerry.matches()) n = jerry.group(1);
        while (row(n) == null && PREFIX.matcher(n).matches()) n = n.substring(n.indexOf(' ') + 1);
        n = row(n);
        if (n == null || m.group(2) == null && !BARE.contains(n)) return null;
        if (n.equals("Rat") && t.startsWith("[Lv")) return null;
        return n;
    }

    private static String row(String name) {
        String n = ALIASES.getOrDefault(name, name);
        return ROWS.contains(n) ? n : null;
    }

    private static Map<String, Set<String>> where() {
        Map<String, Set<String>> out = new HashMap<>();
        Set<String> anywhere = new HashSet<>();
        for (Area a : AREAS) {
            for (Group g : a.groups()) {
                List<String> at = ISLANDS.getOrDefault(a.name() + " / " + g.name(), ISLANDS.get(a.name()));
                for (String n : g.mobs()) {
                    if (at == null) anywhere.add(n);
                    else out.computeIfAbsent(n, k -> new HashSet<>()).addAll(at);
                }
            }
        }
        anywhere.forEach(out::remove);
        return Map.copyOf(out);
    }

    static boolean here(String row, String island) {
        Set<String> at = WHERE.get(row);
        return at == null || at.contains(island);
    }


    private static LivingEntity under(ClientLevel level, ArmorStand tag, String row) {
        if (CRITTERS.contains(row)) return critter(level, tag, row);
        if (row.equals("Butterfly")) {
            if (level.getEntity(tag.getId() - 1) instanceof ArmorStand a && a.getItemBySlot(EquipmentSlot.HEAD).is(Items.PLAYER_HEAD)) return a;
            ErrorReport.logOnce("E1733", "Custom ESP Butterfly", "tag has no armor stand wearing a player head right before it");
            return null;
        }
        for (int id = tag.getId() - 1; ; id--) {
            Entity e = level.getEntity(id);
            if (e instanceof ArmorStand) continue;
            if (e instanceof Player p && p.getUUID().version() == 4) {
                ErrorReport.logOnce("E1715", "Custom ESP", "nametag \"" + ColorUtil.stripColors(tag.getCustomName().getString()) + "\" follows real player " + p.getName().getString());
                return null;
            }
            if (RIDDEN.contains(row) && e != null && e.getFirstPassenger() instanceof LivingEntity rider && !(rider instanceof ArmorStand)) return rider;
            return e instanceof LivingEntity mob ? head(level, mob, row) : null;
        }
    }

    private static LivingEntity critter(ClientLevel level, ArmorStand tag, String row) {
        Entity e = level.getEntity(tag.getId() - 1);
        if (e instanceof LivingEntity mob && !(e instanceof ArmorStand) && !(e instanceof Player p && p.getUUID().version() == 4)) return mob;
        ErrorReport.logOnce("E1728", "Custom ESP " + row, "tag has no living mob right before it (" + (e == null ? "nothing" : e.getName().getString()) + "), box drawn at the tag");
        return tag;
    }

    private static LivingEntity head(ClientLevel level, LivingEntity mob, String row) {
        if (!hitbox(mob)) return mob;
        LivingEntity head = mob;
        int parts = 1;
        for (int id = mob.getId() - 1; ; id--) {
            Entity e = level.getEntity(id);
            if (e instanceof ArmorStand a && (a.getCustomName() == null || "Armor Stand".equals(clean(a)))) continue;
            if (!(e instanceof LivingEntity l) || !hitbox(l)) break;
            head = l;
            parts++;
        }
        if (parts > 1) ErrorReport.logOnce("E1727", "Custom ESP " + row, "tag sits on " + parts + " hitbox slimes, drawn on the head (id " + head.getId() + ") not the tail (id " + mob.getId() + ")");
        return head;
    }

    private static boolean hitbox(LivingEntity e) {
        return e instanceof Slime && e.getAttributeBaseValue(Attributes.MAX_HEALTH) >= Integer.MAX_VALUE;
    }

    private static String special(ClientLevel level, LivingEntity e, String island) {
        if (e instanceof EnderDragon) return "Dragons";
        if (e instanceof Enderman m) {
            BlockState held = m.getCarriedBlock();
            return held != null && held.is(Blocks.END_PORTAL_FRAME) ? "Special Zealot" : null;
        }
        if (e instanceof Bee && e.getAttributeBaseValue(Attributes.MAX_HEALTH) == BEEHEEMOTH_HP) {
            if (island.equals("Torrhus Canyon")) return "Beeheemoth";
            if (!island.isEmpty()) ErrorReport.logOnce("E1729", "Custom ESP", "a 1,000,000 health Bee is in \"" + island + "\", not Torrhus Canyon, so it is not drawn as Beeheemoth");
            return null;
        }
        if (island.equals("Torrhus Canyon")) return e instanceof Shulker ? "Hideonsun" : null;
        if (island.equals("Safari")) return e instanceof Player && e.getUUID().version() != 4 && e.getName().getString().equals("Hideyho") ? "Hideyho" : null;
        if (island.equals("Lotus Atoll")) return switch (e) {
            case TropicalFish _ -> "Lotusfish";
            case Turtle _ -> "Tewtil";
            case Dolphin _ -> "Flipflopper";
            case GlowSquid _ -> "Seashine";
            case Frog f when f.getBbWidth() <= LOTUM_WIDTH && !f.getVariant().is(FrogVariants.COLD) -> "Lotum";
            default -> null;
        };
        if (!island.equals("Moonglade Marsh")) return null;
        boolean tagged = level.getEntity(e.getId() + 1) instanceof ArmorStand;
        return switch (e) {
            case Tadpole _ when !tagged -> "Birries";
            case Frog f when !tagged && f.getAttributeBaseValue(Attributes.MAX_HEALTH) == 500 -> "Mossybit";
            case Panda p when p.isBrown() -> "Mochibear";
            case Panda p when p.getVariant() == Panda.Gene.NORMAL -> "Bambuleaf";
            case Axolotl _ -> "Coralot";
            case Cod _ -> "Cod";
            case Salmon _ -> "Salmon";
            case TropicalFish f when f.getPatternColor() == DyeColor.LIGHT_BLUE -> "Azure";
            case TropicalFish f when f.getPatternColor() == DyeColor.GREEN -> "Verdant";
            case Shulker h when h.getColor() == DyeColor.GREEN -> "Hideonleaf";
            default -> null;
        };
    }

    private static Mob match(LivingEntity e, List<Mob> textured, Map<String, List<Mob>> byName) {
        if (!textured.isEmpty() && e instanceof Player p) {
            String skin = skin(p);
            if (skin != null) for (Mob m : textured) if (skin.contains(m.texture)) return m;
        }
        List<Mob> named = byName.get(e.getName().getString());
        if (named == null) return null;
        float hp = (float) e.getAttributeBaseValue(Attributes.MAX_HEALTH);
        for (Mob m : named) for (float h : m.hp) if (h == hp) return m;
        return null;
    }

    private static String skin(Player p) {
        for (Property prop : p.getGameProfile().properties().get("textures")) {
            return skins.computeIfAbsent(prop.value(), v -> {
                try {
                    return new String(Base64.getDecoder().decode(v), StandardCharsets.UTF_8);
                } catch (IllegalArgumentException ex) {
                    ErrorReport.logOnce("E1713", "Custom ESP", "skin texture of " + p.getName().getString() + " is not base64");
                    return "";
                }
            });
        }
        return null;
    }

    private static void render(LevelRenderContext ctx) {
        glow = Map.of();
        if (shown.isEmpty()) return;

        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 cam = camera.position();
        Vector3fc fwd = camera.forwardVector();
        Vec3 crosshair = cam.add(fwd.x(), fwd.y(), fwd.z());

        Settings s = DataStore.settings;
        Map<LivingEntity, Double> key = new HashMap<>();
        for (LivingEntity e : shown) if (!e.isRemoved()) key.put(e, box(e, partial).getCenter().distanceTo(cam) - HOLD * tiers.getOrDefault(e, 0));
        List<Map.Entry<LivingEntity, Double>> byKey = new ArrayList<>(key.entrySet());
        byKey.sort(Map.Entry.comparingByValue());
        List<LivingEntity> order = new ArrayList<>(byKey.size());
        for (Map.Entry<LivingEntity, Double> k : byKey) order.add(k.getKey());
        hold(mc, order);
        int n = s.customEspMaxMobs > 20 ? order.size() : Math.min(order.size(), s.customEspMaxMobs);
        int lines = s.customEspShowLine ? (s.customEspMaxLines > 20 ? n : Math.min(n, s.customEspMaxLines)) : 0;
        tiers.clear();
        for (int i = 0; i < n; i++) tiers.put(order.get(i), (i == 0 ? 1 : 0) + (lines > 1 && i < lines ? 1 : 0) + (n > Math.max(lines, 1) ? 1 : 0));
        if (n == 0) return;
        int type = s.customEspRenderType >= 0 && s.customEspRenderType <= 3 ? s.customEspRenderType : 0;
        boolean outline = type == 0;
        boolean edges = type == 2 || type == 3;
        boolean fillAll = type == 1 || type == 3;
        if (outline) {
            Map<Entity, Integer> next = new HashMap<>();
            for (int i = 0; i < n; i++) {
                if (!(order.get(i) instanceof ArmorStand)) next.put(order.get(i), ARGB.opaque(i == 0 ? s.customEspNearOutlineColor : s.customEspOutlineColor));
                if (ridden.contains(order.get(i)) && order.get(i).getVehicle() != null) next.put(order.get(i).getVehicle(), ARGB.opaque(i == 0 ? s.customEspNearOutlineColor : s.customEspOutlineColor));
            }
            glow = next;
        }

        SubmitNodeCollector out = ctx.submitNodeCollector();
        if (out == null) {
            ErrorReport.logOnce("E1712", "Custom ESP", "render collector is missing");
            return;
        }
        PoseStack ps = ctx.poseStack();
        ps.pushPose();
        ps.translate(-cam.x, -cam.y, -cam.z);

        boolean anyFill = fillAll, anyEdges = edges;
        for (int i = 0; i < n && outline; i++) {
            if (boxOutlined(order.get(i))) anyEdges = true;
            else if (order.get(i) instanceof ArmorStand) anyFill = true;
        }
        if (anyFill) {
            RenderUtil.submit(out, ps, FILL, "E750", "Custom ESP Render", (pose, fill) -> {
                for (int i = 0; i < n; i++) {
                    LivingEntity e = order.get(i);
                    if (!fillAll && (!(e instanceof ArmorStand) || boxOutlined(e))) continue;
                    RenderUtil.fillBox(fill, pose.pose(), box(e, partial), i == 0 ? s.customEspNearBoxColor : s.customEspBoxColor);
                }
            });
        }

        if (lines > 0 || anyEdges) {
            RenderUtil.submit(out, ps, TrapperEsp.LINE, "E750", "Custom ESP Render", (pose, line) -> {
                for (int i = 0; i < n; i++) if (edges || outline && boxOutlined(order.get(i))) boxEdges(line, pose, box(order.get(i), partial), ARGB.opaque(i == 0 ? s.customEspNearOutlineColor : s.customEspOutlineColor));
                for (int i = 0; i < lines; i++) TrapperEsp.drawLine(line, pose, crosshair, box(order.get(i), partial).getCenter(), i == 0 ? s.customEspNearLineColor : s.customEspLineColor);
            });
        }

        ps.popPose();
    }

    private static void hold(Minecraft mc, List<LivingEntity> order) {
        if (order.isEmpty() || order.get(0) == nearest) return;
        long now = mc.level.getGameTime();
        if (now - nearestSince < FLICK_TICKS && order.remove(nearest)) {
            order.add(0, nearest);
            return;
        }
        nearest = order.get(0);
        nearestSince = now;
    }

    private static void boxEdges(VertexConsumer vc, PoseStack.Pose pose, AABB b, int argb) {
        Vec3[] c = {
                new Vec3(b.minX, b.minY, b.minZ), new Vec3(b.maxX, b.minY, b.minZ), new Vec3(b.maxX, b.minY, b.maxZ), new Vec3(b.minX, b.minY, b.maxZ),
                new Vec3(b.minX, b.maxY, b.minZ), new Vec3(b.maxX, b.maxY, b.minZ), new Vec3(b.maxX, b.maxY, b.maxZ), new Vec3(b.minX, b.maxY, b.maxZ)};
        for (int k = 0; k < 4; k++) {
            TrapperEsp.drawLine(vc, pose, c[k], c[(k + 1) % 4], argb);
            TrapperEsp.drawLine(vc, pose, c[k + 4], c[(k + 1) % 4 + 4], argb);
            TrapperEsp.drawLine(vc, pose, c[k], c[k + 4], argb);
        }
    }

    private static boolean boxOutlined(Entity e) {
        return bugs.contains(e) || e instanceof ArmorStand a && a.getItemBySlot(EquipmentSlot.HEAD).is(Items.PLAYER_HEAD);
    }

    private static AABB box(Entity e, float partial) {
        Vec3 p = e.getPosition(partial);
        if (bugs.contains(e)) return new AABB(p.x - 0.2, p.y + 0.4, p.z - 0.2, p.x + 0.4, p.y + 1, p.z + 0.4);
        if (e instanceof ArmorStand a && a.getItemBySlot(EquipmentSlot.HEAD).is(Items.PLAYER_HEAD)) {
            double k = a.isSmall() ? 0.5 : 1, r = Math.toRadians(a.getYRot()), w = 0.6 * k * (Math.abs(Math.cos(r)) + Math.abs(Math.sin(r)));
            return AABB.ofSize(p.add(0, 1.74 * k, 0), w, 0.6 * k, w);
        }
        if (e instanceof ArmorStand) return AABB.ofSize(p, LABEL_SIZE, LABEL_SIZE, LABEL_SIZE);
        AABB own = e.getBoundingBox().move(p.subtract(e.position()));
        return ridden.contains(e) && e.getVehicle() != null ? own.minmax(box(e.getVehicle(), partial)) : own;
    }
}
