package com.system22.gui.settings;

import com.mojang.blaze3d.Blaze3D;
import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.data.Settings;
import com.system22.feature.dev.streamchat.StreamChat;
import com.system22.feature.dev.streamchat.StreamChatConfig;
import com.system22.feature.dungeon.ClassMessage;
import com.system22.feature.dungeon.CoreHighlight;
import com.system22.feature.dungeon.PositionalAlerts;
import com.system22.feature.dungeon.combat.VenomousStacks;
import com.system22.feature.dungeon.splits.DungeonSplits;
import com.system22.feature.dungeon.splits.TerminalTracker;
import com.system22.feature.dungeon.splits.ThornSplits;
import com.system22.feature.dungeon.map.MapImageLoader;
import com.system22.feature.dungeon.map.ScoreMessages;
import com.system22.feature.dungeon.map.predict.MapGuess;
import com.system22.feature.dungeon.puzzles.PuzzleOverlay;
import com.system22.feature.dungeon.puzzles.SimonSaysPractice;
import com.system22.feature.general.BestiaryHud;
import com.system22.feature.general.PestTimer;
import com.system22.feature.general.PetSwapTitle;
import com.system22.feature.general.Timer;
import com.system22.feature.general.actionbar.ActionbarParser;
import com.system22.feature.general.tablist.CompactTabList;
import com.system22.feature.misc.CosmeticNameRegistry;
import com.system22.feature.misc.FluidColors;
import com.system22.feature.misc.IrcChat;
import com.system22.feature.misc.LiveSocket;
import com.system22.feature.performance.RoomCulling;
import com.system22.gui.HudEditScreen;
import com.system22.gui.dungeon.TrackerScreen;
import com.system22.gui.misc.InventoryButtonsScreen;
import com.system22.gui.settings.Model.Button;
import com.system22.gui.settings.Model.Category;
import com.system22.gui.settings.Model.Choice;
import com.system22.gui.settings.Model.Color;
import com.system22.gui.settings.Model.Custom;
import com.system22.gui.settings.Model.Dual;
import com.system22.gui.settings.Model.Feature;
import com.system22.gui.settings.Model.Group;
import com.system22.gui.settings.Model.Info;
import com.system22.gui.settings.Model.Key;
import com.system22.gui.settings.Model.Num;
import com.system22.gui.settings.Model.Opt;
import com.system22.gui.settings.Model.Section;
import com.system22.gui.settings.Model.Text;
import com.system22.gui.settings.Model.Toggle;
import com.system22.util.DevMode;
import com.system22.util.SoundUtil;
import com.system22.util.TimeParseUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.ObjDoubleConsumer;
import java.util.function.ObjIntConsumer;
import java.util.function.ToDoubleFunction;
import java.util.function.ToIntFunction;
import java.util.stream.Stream;

public final class Catalog {

    public interface Nav {
        Screen self();
        void openPage(String id);
    }

    public static boolean splitsResetArmed;

    private Catalog() {}

    public static List<Category> build(Nav nav) {
        List<Category> out = new ArrayList<>();
        out.add(new Category("General", "general", 0, general(nav)));
        out.add(new Category("Dungeon", "dungeon", 1, dungeon(nav)));
        out.add(new Category("F7/M7", "boss", 2, f7m7(nav)));
        out.add(new Category("Party", "party", 5, party()));
        out.add(new Category("Chat", "chat", 6, chat()));
        out.add(new Category("Miscellaneous", "misc", 3, misc(nav)));
        out.add(new Category("Performance", "gauge", 7, performance()));
        if (DevMode.isActive()) out.add(new Category("Developer", "dev", 4, dev().stream().filter(g -> !g.features().isEmpty()).toList()));
        for (Category c : out) for (Feature f : c.features()) f.icon = ICONS.get(f.name);
        return out;
    }

    private static final java.util.Map<String, String> ICONS = java.util.Map.ofEntries(
        java.util.Map.entry("Clock Display", "clock"), java.util.Map.entry("Action Bar Customizer", "hud"),
        java.util.Map.entry("Timer", "stopwatch"), java.util.Map.entry("Pet Swap Title", "title"),
        java.util.Map.entry("Hide XP Bar", "eyeSlash"), java.util.Map.entry("Hide Absorption Hearts", "eyeSlash"),
        java.util.Map.entry("Hide Mounting Health Bar", "eyeSlash"), java.util.Map.entry("Compact Tab List", "list"),
        java.util.Map.entry("Easier Warps", "prompt"), java.util.Map.entry("Easier Calls", "prompt"),
        java.util.Map.entry("Old Master Star", "star"), java.util.Map.entry("Old Gemstones", "gem"),
        java.util.Map.entry("Dungeon Map", "map"), java.util.Map.entry("Map Info", "bars"),
        java.util.Map.entry("Box Wither and Blood Doors", "door"), java.util.Map.entry("Normal Door Outline", "door"),
        java.util.Map.entry("Mimic Highlight", "eye"), java.util.Map.entry("Secret Display", "key"),
        java.util.Map.entry("Room Secrets Timer", "stopwatch"), java.util.Map.entry("Puzzle Overlay", "grid"),
        java.util.Map.entry("Puzzle Solver", "grid"), java.util.Map.entry("Dungeon Splits", "stopwatch"),
        java.util.Map.entry("270/300 Score", "flag"), java.util.Map.entry("Core Entry Times", "clock"),
        java.util.Map.entry("Custom Death Message", "bubble"), java.util.Map.entry("Dungeon Tracker", "list"),
        java.util.Map.entry("Track Runs", "list"), java.util.Map.entry("Track Croesus Loot", "coins"),
        java.util.Map.entry("Potion Tracker", "flask"), java.util.Map.entry("Auto Kick", "personMinus"),
        java.util.Map.entry("Join Sound", "bell"), java.util.Map.entry("Join Message", "bubble"),
        java.util.Map.entry("Explosive Shot Tracker", "target"), java.util.Map.entry("Storm Death Time", "clock"),
        java.util.Map.entry("Storm Pad Predictor", "target"),
        java.util.Map.entry("Terminal Tracker", "bars"), java.util.Map.entry("Positional Alerts", "bell"),
        java.util.Map.entry("Simon Says Practice", "play"), java.util.Map.entry("Simon Says Progress", "bars"),
        java.util.Map.entry("Simon Says Chat Announce", "bubble"), java.util.Map.entry("Simon Says Reset Message", "bubble"),
        java.util.Map.entry("3x3 Blocks", "grid"), java.util.Map.entry("Chat Commands", "prompt"),
        java.util.Map.entry("Chat Peek", "eye"), java.util.Map.entry("Chat Stacking", "bubble"),
        java.util.Map.entry("Hide Boss Dialogue", "eyeSlash"), java.util.Map.entry("Chat Filters", "funnel"),
        java.util.Map.entry("Pest Timer", "stopwatch"), java.util.Map.entry("Mouse Lock", "lock"),
        java.util.Map.entry("Daily Reminders", "bell"),
        java.util.Map.entry("Gyro Wand Overlay", "target"), java.util.Map.entry("Tactical Insertion Timer", "stopwatch"),
        java.util.Map.entry("Notch", "note"), java.util.Map.entry("Lava Color", "drop"),
        java.util.Map.entry("Water Color", "drop"), java.util.Map.entry("Clear Swamp Water", "drop"),
        java.util.Map.entry("Screen Image", "hud"), java.util.Map.entry("Screen Text", "title"),
        java.util.Map.entry("Cosmetic Name Changer", "person"), java.util.Map.entry("Composter Tracker", "list"),
        java.util.Map.entry("Prevent Mining Secrets", "lock"), java.util.Map.entry("Trapper Mob ESP", "eye"),
        java.util.Map.entry("Pest ESP", "eye"), java.util.Map.entry("Custom ESP", "eye"),
        java.util.Map.entry("Bestiary HUD", "bars"),
        java.util.Map.entry("Stream Chat", "bubble"));

    private static Toggle tog(String l, Function<Settings, Boolean> g, BiConsumer<Settings, Boolean> s) { return new Toggle(l, g, s); }

    private static Choice choice(String l, List<String> o, ToIntFunction<Settings> g, ObjIntConsumer<Settings> s) {
        List<String> t = o.stream().map(Model::title).toList();
        return new Choice(l, () -> t, g, s);
    }

    private static Num num(String l, double min, double max, double step, ToDoubleFunction<Settings> g,
                           ObjDoubleConsumer<Settings> s, int dec, String unit) {
        return new Num(l, min, max, step, g, s, v -> String.format(Locale.US, "%." + dec + "f", v) + unit);
    }

    private static Num vol(ToDoubleFunction<Settings> g, ObjDoubleConsumer<Settings> s) {
        return new Num("Volume", 0, 1, 0.1, g, s, v -> Math.round(v * 100) + "%");
    }

    private static Num pitch(ToDoubleFunction<Settings> g, ObjDoubleConsumer<Settings> s) {
        return num("Pitch", 0.5, 2, 0.1, g, s, 1, "");
    }

    private static Color col(String l, ToIntFunction<Settings> g, ObjIntConsumer<Settings> s, boolean alpha) { return new Color(l, g, s, alpha); }

    private static Color nameCol(String n) { return nameCol(n, n); }

    private static Color nameCol(String l, String n) {
        return col(l, s -> s.splitsNameColors.getOrDefault(n, DungeonSplits.defaultNameColor(n)), (s, v) -> s.splitsNameColors.put(n, v), false);
    }

    private static Opt[] splitColors() {
        return Stream.concat(Stream.of("Blood Open", "Blood Clear", "Portal", "Boss Entry", "Run Time").map(Catalog::nameCol),
            Stream.of(
                nameCol("Pace", "Estimated Run Time"),
                col("Personal best", s -> s.splitsPbColor, (s, v) -> s.splitsPbColor = v, false)))
            .toArray(Opt[]::new);
    }

    private static Section floorColors(String title, String... names) {
        return sec(title, Stream.of(names).map(Catalog::nameCol).toArray(Opt[]::new));
    }

    private static Section thornColors() {
        return sec("Floor 4 | Thorn", Stream.concat(Stream.of("Dialogue", "Thorn Kill").map(Catalog::nameCol),
                ThornSplits.ALL.stream().map(n -> nameCol(n).<Opt>when(s -> s.splitsShowThornBows || s.splitsThornBowAnnounce || s.splitsThornBowAnnouncePb)))
            .toArray(Opt[]::new));
    }

    private static Section necronColors() {
        return sec("Floor 7 | Necron", Stream.of(
                Stream.of("Maxor", "Storm", "Terminals").<Opt>map(Catalog::nameCol),
                Stream.of("S1", "S2", "S3", "S4").map(n -> nameCol(n).<Opt>when(s -> s.terminalSplits || s.splitsShowTermSections)),
                Stream.of("Goldor", "Necron", "Dragons").<Opt>map(Catalog::nameCol),
                Stream.of(nameCol("Terminal Time"), nameCol("Terminal Pace", "Estimated Terminal Time")).map(c -> c.<Opt>when(s -> s.terminalSplits)))
            .flatMap(Function.identity()).toArray(Opt[]::new));
    }

    private static Text text(String l, Function<Settings, String> g, BiConsumer<Settings, String> s, int max) { return new Text(l, g, s, max); }

    private static Text sound(Function<Settings, String> g, BiConsumer<Settings, String> s) {
        return new Text("Sound", g, s, 128).sound().valid(Catalog::isSoundId);
    }

    private static List<String> customSounds = List.of();
    private static long customSoundsAt;

    public static boolean isSoundId(String v) {
        if (v == null || v.isBlank()) return false;
        long now = System.currentTimeMillis();
        if (now - customSoundsAt > 5000) { customSounds = SoundUtil.customSoundFiles(); customSoundsAt = now; }
        if (customSounds.contains(v)) return true;
        net.minecraft.resources.Identifier id = net.minecraft.resources.Identifier.tryParse(v);
        return id != null && net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.containsKey(id);
    }

    private static Button btn(String l, String t, Runnable r) { return new Button(l, () -> t, r); }

    private static Info info(String t) { return new Info(() -> t, s -> false); }

    private static Section sec(String title, Opt... opts) { return new Section(title, List.of(opts)); }

    private static Feature feat(String name, String desc, Toggle master, Section... sections) {
        Feature f = new Feature(name, desc);
        f.master = master;
        f.sections.addAll(Arrays.asList(sections));
        return f;
    }

    private static Toggle m(Function<Settings, Boolean> g, BiConsumer<Settings, Boolean> s) { return tog("", g, s); }

    private static Button move(Nav nav, int id) {
        return btn("Position on screen", "Move", () -> Minecraft.getInstance().gui.setScreen(new HudEditScreen(nav.self(), id)));
    }

    private static Button test(String l, Runnable r) { return btn(l, "Play", r); }

    private static List<Group> general(Nav nav) {
        List<Opt> ab = new ArrayList<>();
        for (ActionbarParser.Stat st : ActionbarParser.STATS) {
            if (st.id.equals("secrets")) continue;
            ab.add(new Dual(st.label, "Hide", "Custom HUD",
                    s -> st.isHide(), (s, v) -> st.setHide(v),
                    s -> st.isCustom(), (s, v) -> st.setCustom(v)).noReset());
        }
        ab.add(move(nav, 27));

        return List.of(
            new Group("HUD", List.of(
                feat("Clock display", "Shows the real time on your HUD",
                    m(s -> s.clockDisplay, (s, v) -> s.clockDisplay = v),
                    sec(null,
                        tog("24 hour clock", s -> s.clock24Hour, (s, v) -> s.clock24Hour = v),
                        col("Color", s -> s.clockColor, (s, v) -> s.clockColor = v, false),
                        move(nav, 1))),
                feat("Action bar customizer", "Hides action bar stats or moves them to their own HUD",
                    m(s -> s.actionbarParser, (s, v) -> s.actionbarParser = v),
                    new Section("Stats", ab)),
                feat("Timer", "A HUD timer with a popup when it ends | Start it with /timer",
                    m(s -> s.timerDisplay, (s, v) -> s.timerDisplay = v),
                    sec(null,
                        col("HUD color", s -> s.timerColor, (s, v) -> s.timerColor = v, false),
                        move(nav, 14)),
                    sec("Popup",
                        text("Popup text", s -> s.timerPopupText, (s, v) -> s.timerPopupText = v, 64),
                        num("Popup display time", 0.5, 10, 0.5, s -> s.timerPopupTime, (s, v) -> s.timerPopupTime = (float) v, 1, "s"),
                        col("Popup color", s -> s.timerPopupColor, (s, v) -> s.timerPopupColor = v, false)),
                    sec("Sound",
                        tog("Play sound", s -> s.timerPopupSound, (s, v) -> s.timerPopupSound = v),
                        sound(s -> s.timerPopupSoundId, (s, v) -> s.timerPopupSoundId = v).when(s -> s.timerPopupSound),
                        vol(s -> s.timerPopupVolume, (s, v) -> s.timerPopupVolume = (float) v).when(s -> s.timerPopupSound),
                        pitch(s -> s.timerPopupPitch, (s, v) -> s.timerPopupPitch = (float) v).when(s -> s.timerPopupSound),
                        test("Test sound", Timer::playConfiguredSound).when(s -> s.timerPopupSound))),
                feat("Daily reminders", "A chat line when a daily task is ready again",
                    m(s -> s.dailyReminders, (s, v) -> s.dailyReminders = v),
                    sec("Tasks",
                        tog("Experimentation table", s -> s.dailyRemindExperiments, (s, v) -> s.dailyRemindExperiments = v),
                        tog("Commission daily bonus", s -> s.dailyRemindCommissions, (s, v) -> s.dailyRemindCommissions = v),
                        tog("Heavy pearls", s -> s.dailyRemindPearls, (s, v) -> s.dailyRemindPearls = v),
                        tog("Century cakes", s -> s.dailyRemindCakes, (s, v) -> s.dailyRemindCakes = v),
                        tog("Fetchur", s -> s.dailyRemindFetchur, (s, v) -> s.dailyRemindFetchur = v),
                        tog("Dark Auction (every hour at :55)", s -> s.dailyRemindDarkAuction, (s, v) -> s.dailyRemindDarkAuction = v),
                        num("Notify before it starts", 0, 10, 1, s -> s.dailyDarkAuctionLead, (s, v) -> s.dailyDarkAuctionLead = (float) v, 0, "m").when(s -> s.dailyRemindDarkAuction)),
                    sec(null,
                        tog("Show a title too", s -> s.dailyRemindTitle, (s, v) -> s.dailyRemindTitle = v),
                        tog("Repeat until done", s -> s.dailyRemindRepeat, (s, v) -> s.dailyRemindRepeat = v),
                        text("Remind every", s -> s.dailyRemindRepeatEvery, (s, v) -> s.dailyRemindRepeatEvery = v, 32)
                            .valid(v -> TimeParseUtil.parseToMs(v) >= 60_000).hint("5m").when(s -> s.dailyRemindRepeat)),
                    sec("HUD",
                        tog("Show a list of the timers", s -> s.dailyRemindHud, (s, v) -> s.dailyRemindHud = v),
                        new Key("Toggle key", s -> s.dailyRemindHudKey, (s, v) -> s.dailyRemindHudKey = v),
                        move(nav, 23).when(s -> s.dailyRemindHud))),
                feat("Inventory search", "A search bar on every chest and menu that dims the items that don't match | Commas mean or",
                    m(s -> s.inventorySearch, (s, v) -> s.inventorySearch = v),
                    sec(null,
                        tog("Search item lore too", s -> s.inventorySearchLore, (s, v) -> s.inventorySearchLore = v),
                        tog("Show math answers", s -> s.inventorySearchMath, (s, v) -> s.inventorySearchMath = v),
                        num("Dim strength", 20, 95, 5, s -> s.inventorySearchDim, (s, v) -> s.inventorySearchDim = (float) v, 0, "%"),
                        move(nav, 24))),
                feat("Inventory buttons", "Buttons in and around your inventory that run a command | Only on SkyBlock",
                    m(s -> s.inventoryButtons, (s, v) -> s.inventoryButtons = v),
                    sec(null,
                        btn("Buttons", "Edit", () -> Minecraft.getInstance().gui.setScreen(new InventoryButtonsScreen(nav.self()))))),
                feat("Pet swap title", "Title with the pet name when you swap pets",
                    m(s -> s.petSwapTitle, (s, v) -> s.petSwapTitle = v),
                    sec(null,
                        num("Display time", 0.1, 2, 0.1, s -> s.petSwapTitleTime, (s, v) -> s.petSwapTitleTime = (float) v, 1, "s"),
                        tog("Use rarity color", s -> s.petSwapTitleUseRarity, (s, v) -> s.petSwapTitleUseRarity = v),
                        col("Title color", s -> s.petSwapTitleColor, (s, v) -> s.petSwapTitleColor = v, false).when(s -> !s.petSwapTitleUseRarity),
                        move(nav, 6)),
                    sec("Sound",
                        tog("Play sound", s -> s.petSwapTitleSound, (s, v) -> s.petSwapTitleSound = v),
                        sound(s -> s.petSwapTitleSoundId, (s, v) -> s.petSwapTitleSoundId = v).when(s -> s.petSwapTitleSound),
                        vol(s -> s.petSwapTitleVolume, (s, v) -> s.petSwapTitleVolume = (float) v).when(s -> s.petSwapTitleSound),
                        pitch(s -> s.petSwapTitlePitch, (s, v) -> s.petSwapTitlePitch = (float) v).when(s -> s.petSwapTitleSound),
                        test("Test sound", PetSwapTitle::playConfiguredSound).when(s -> s.petSwapTitleSound))),
                feat("Bestiary HUD", "Bestiary progress from your tab list with the gain per hour and the time to max or the next level",
                    m(s -> s.bestiaryHud, (s, v) -> s.bestiaryHud = v),
                    sec(null,
                        num("Idle timeout", 0.1, 60, 0.1, s -> s.bestiaryHudTimeout, (s, v) -> s.bestiaryHudTimeout = (float) v, 1, "m"),
                        tog("Show active only", s -> s.bestiaryHudActiveOnly, (s, v) -> s.bestiaryHudActiveOnly = v),
                        tog("Reset on world change", s -> s.bestiaryHudResetOnWorld, (s, v) -> s.bestiaryHudResetOnWorld = v),
                        tog("Count to max", s -> s.bestiaryHudMax, (s, v) -> s.bestiaryHudMax = v),
                        tog("Show level", s -> s.bestiaryHudLevel, (s, v) -> s.bestiaryHudLevel = v),
                        tog("Show count", s -> s.bestiaryHudCount, (s, v) -> s.bestiaryHudCount = v),
                        tog("Show percent", s -> s.bestiaryHudPercent, (s, v) -> s.bestiaryHudPercent = v),
                        tog("Show rate", s -> s.bestiaryHudRate, (s, v) -> s.bestiaryHudRate = v),
                        tog("Show ETA", s -> s.bestiaryHudEta, (s, v) -> s.bestiaryHudEta = v),
                        btn("Session", "Reset", BestiaryHud::resetSession),
                        move(nav, 21))))),
            new Group("Hide HUD elements", List.of(
                feat("Hide XP bar", "Removes the experience bar above the hotbar",
                    m(s -> s.hideXpBar, (s, v) -> s.hideXpBar = v)),
                feat("Hide absorption hearts", "Hides the golden hearts from absorption",
                    m(s -> s.hideAbsorption, (s, v) -> s.hideAbsorption = v)),
                feat("Hide mounting health bar", "Hides the health bar of whatever you are riding",
                    m(s -> s.hideMountHealth, (s, v) -> s.hideMountHealth = v)))),
            new Group("Tab list and commands", List.of(
                feat("Compact tab list", "Smaller tab list without the empty lines",
                    m(s -> s.compactTabList, (s, v) -> { s.compactTabList = v; CompactTabList.reset(); }),
                    sec(null, tog("Show player heads", s -> s.compactTabPlayerHeads, (s, v) -> { s.compactTabPlayerHeads = v; CompactTabList.reset(); }))),
                feat("Easier warps", "Short commands for warps",
                    m(s -> s.easierWarps, (s, v) -> s.easierWarps = v)),
                feat("Easier calls", "Short /call commands for abiphone contacts",
                    m(s -> s.easierCalls, (s, v) -> s.easierCalls = v)))),
            new Group("Item tooltips", List.of(
                feat("Old master star", "Master stars show the old way in item names",
                    m(s -> s.oldMasterStar, (s, v) -> s.oldMasterStar = v)),
                feat("Old gemstones", "Gemstone slots show the old way in tooltips",
                    m(s -> s.oldGemstones, (s, v) -> s.oldGemstones = v))))
        );
    }

    private static List<String> mapImages() {
        List<String> n = MapImageLoader.getImageNames();
        return n == null || n.isEmpty() ? List.of("No image") : n;
    }

    private static Choice imageChoice(Function<Settings, String> g, BiConsumer<Settings, String> set) {
        return new Choice("Image", () -> mapImages().stream().map(n -> n.equals("No image") ? "No Image" : n).toList(),
            s -> Math.max(0, mapImages().indexOf(g.apply(s))),
            (s, i) -> { List<String> n = mapImages(); set.accept(s, n.get(Math.max(0, Math.min(n.size() - 1, i)))); });
    }

    private static Button imagesFolder() {
        return btn("Images folder", "Open", () -> { MapImageLoader.rescan(); Blaze3D.openPath(MapImageLoader.getImagesPath()); });
    }

    private static List<Group> dungeon(Nav nav) {
        return List.of(
            new Group("Map", List.of(
                feat("Dungeon map", "Live map with rooms, doors and players",
                    m(s -> s.mapEnabled, (s, v) -> s.mapEnabled = v),
                    sec(null,
                        tog("Legit mode", s -> s.mapLegitMode, (s, v) -> s.mapLegitMode = v).when(s -> s.legitSaved == null),
                        tog("Legit insight", s -> s.mapInsightLegit, (s, v) -> s.mapInsightLegit = v).when(s -> s.legitSaved == null),
                        tog("Seen rooms", s -> s.mapSeenRooms, (s, v) -> s.mapSeenRooms = v).when(s -> s.mapLegitMode),
                        tog("Guess special rooms", s -> s.mapGuessSpecial, (s, v) -> { s.mapGuessSpecial = v; if (!MapGuess.wanted()) MapGuess.reset(); }).when(s -> s.mapLegitMode),
                        num("Show guess at", 1, 99, 1, s -> s.mapGuessSpecialFrom, (s, v) -> s.mapGuessSpecialFrom = (int) Math.round(v), 0, "%").when(s -> s.mapLegitMode && s.mapGuessSpecial),
                        tog("Guess Blood", s -> s.mapGuessBlood, (s, v) -> { s.mapGuessBlood = v; if (!MapGuess.wanted()) MapGuess.reset(); }).when(s -> s.mapLegitMode),
                        num("Show guess at", 1, 99, 1, s -> s.mapGuessBloodFrom, (s, v) -> s.mapGuessBloodFrom = (int) Math.round(v), 0, "%").when(s -> s.mapLegitMode && s.mapGuessBlood),
                        tog("Guess fairy room", s -> s.mapGuessFairy, (s, v) -> { s.mapGuessFairy = v; if (!MapGuess.wanted()) MapGuess.reset(); }).when(s -> s.mapLegitMode),
                        num("Show guess at", 1, 99, 1, s -> s.mapGuessFairyFrom, (s, v) -> s.mapGuessFairyFrom = (int) Math.round(v), 0, "%").when(s -> s.mapLegitMode && s.mapGuessFairy),
                        tog("Guess next wither door", s -> s.mapGuessDoor, (s, v) -> { s.mapGuessDoor = v; if (!MapGuess.wanted()) MapGuess.reset(); }).when(s -> s.mapLegitMode),
                        num("Show guess at", 1, 99, 1, s -> s.mapGuessDoorFrom, (s, v) -> s.mapGuessDoorFrom = (int) Math.round(v), 0, "%").when(s -> s.mapLegitMode && s.mapGuessDoor),
                        tog("Show %", s -> s.mapGuessChances, (s, v) -> s.mapGuessChances = v).when(s -> s.mapLegitMode && (s.mapGuessSpecial || s.mapGuessBlood || s.mapGuessFairy || s.mapGuessDoor)),
                        tog("Guess dashes", s -> s.mapGuessDashes, (s, v) -> s.mapGuessDashes = v).when(s -> s.mapLegitMode && (s.mapGuessSpecial || s.mapGuessBlood || s.mapGuessFairy)),
                        num("Guess dash opacity", 0, 100, 1, s -> s.mapGuessDashOpacity, (s, v) -> s.mapGuessDashOpacity = (int) Math.round(v), 0, "%").when(s -> s.mapLegitMode && s.mapGuessDashes && (s.mapGuessSpecial || s.mapGuessBlood || s.mapGuessFairy)),
                        col("Background color", s -> s.mapBackgroundColor, (s, v) -> s.mapBackgroundColor = v, true),
                        num("Background size", 0, 100, 1, s -> s.mapBackgroundSize, (s, v) -> s.mapBackgroundSize = (float) Math.round(v), 0, "px"),
                        col("Border color", s -> s.mapBorderColor, (s, v) -> s.mapBorderColor = v, true),
                        num("Border thickness", 0, 10, 1, s -> s.mapBorderWidth, (s, v) -> s.mapBorderWidth = (int) Math.round(v), 0, "px"),
                        move(nav, 8)),
                    sec("Background image",
                        imageChoice(s -> s.mapImageSelection, (s, v) -> s.mapImageSelection = v),
                        new Custom("mapImage")
                            .when(s -> s.mapImageSelection != null && !s.mapImageSelection.isEmpty() && !s.mapImageSelection.equals("No image")),
                        num("Image opacity", 0, 255, 5, s -> s.mapImageAlpha, (s, v) -> s.mapImageAlpha = (int) Math.round(v), 0, "")
                            .when(s -> s.mapImageSelection != null && !s.mapImageSelection.isEmpty() && !s.mapImageSelection.equals("No image")),
                        imagesFolder()),
                    sec("Text",
                        num("Text scale", 0, 1.5, 0.05, s -> s.mapTextScaling, (s, v) -> s.mapTextScaling = (float) v, 2, "x"),
                        tog("Crisp text (size moves in steps)", s -> s.mapCrispText, (s, v) -> s.mapCrispText = v),
                        tog("Outline room names", s -> s.mapNameOutline, (s, v) -> s.mapNameOutline = v),
                        choice("Room text", List.of("Names", "Secrets", "Names and secrets"), s -> s.mapRoomText, (s, v) -> s.mapRoomText = v),
                        tog("Center text", s -> s.mapTextCenter, (s, v) -> s.mapTextCenter = v),
                        tog("Question marks on unopened rooms", s -> s.mapUglyQuestionMarks, (s, v) -> s.mapUglyQuestionMarks = v),
                        tog("Checkmarks on cleared rooms", s -> s.mapCheckmarks, (s, v) -> s.mapCheckmarks = v)),
                    sec("Player heads",
                        num("Head scale", 0.5, 2, 0.05, s -> s.mapPlayerHeadScale, (s, v) -> s.mapPlayerHeadScale = (float) v, 2, "x"),
                        tog("Class color outlines", s -> s.mapPlayerClassColors, (s, v) -> s.mapPlayerClassColors = v),
                        tog("Class color names", s -> s.mapPlayerNameClassColors, (s, v) -> s.mapPlayerNameClassColors = v),
                        col("Outline color", s -> s.mapPlayerHeadBackground, (s, v) -> s.mapPlayerHeadBackground = v, true).when(s -> !s.mapPlayerUglyPointer),
                        col("Own outline color", s -> s.mapPlayerHeadOwnBackground, (s, v) -> s.mapPlayerHeadOwnBackground = v, true).when(s -> !s.mapPlayerUglyPointer),
                        num("Outline size", 0, 5, 1, s -> s.mapPlayerHeadBackgroundSize, (s, v) -> s.mapPlayerHeadBackgroundSize = (int) Math.round(v), 0, "px").when(s -> !s.mapPlayerUglyPointer),
                        tog("Arrow player pointer", s -> s.mapPlayerUglyPointer, (s, v) -> s.mapPlayerUglyPointer = v),
                        num("Player name scale", 0, 1.5, 0.05, s -> s.mapPlayerNamesScaling, (s, v) -> s.mapPlayerNamesScaling = (float) v, 2, "x"),
                        col("Player name color", s -> s.mapPlayerNameColor, (s, v) -> s.mapPlayerNameColor = v, true)),
                    sec("Rooms",
                        tog("Show prince icon", s -> s.mapRoomAdditionsPrince, (s, v) -> s.mapRoomAdditionsPrince = v),
                        tog("Render mimic room color", s -> s.mapRoomAdditionsMimic, (s, v) -> s.mapRoomAdditionsMimic = v).when(s -> s.legitSaved == null),
                        tog("Mimic room on insight", s -> s.mapMimicOnInsight, (s, v) -> s.mapMimicOnInsight = v).when(s -> s.legitSaved == null && s.mapLegitMode && s.mapInsightLegit),
                        num("Darken multiplier", 0, 1, 0.05, s -> s.mapDarkenMultiplier, (s, v) -> s.mapDarkenMultiplier = (float) v, 2, "")),
                    sec("Room colors",
                        col("Unopened room", s -> s.mapUnopenedRoomColor, (s, v) -> s.mapUnopenedRoomColor = v, true),
                        col("Normal room", s -> s.mapNormalRoomColor, (s, v) -> s.mapNormalRoomColor = v, true),
                        col("Puzzle room", s -> s.mapPuzzleRoomColor, (s, v) -> s.mapPuzzleRoomColor = v, true),
                        col("Trap room", s -> s.mapTrapRoomColor, (s, v) -> s.mapTrapRoomColor = v, true),
                        col("Blood room", s -> s.mapBloodRoomColor, (s, v) -> s.mapBloodRoomColor = v, true),
                        col("Champion room", s -> s.mapChampionRoomColor, (s, v) -> s.mapChampionRoomColor = v, true),
                        col("Fairy room", s -> s.mapFairyRoomColor, (s, v) -> s.mapFairyRoomColor = v, true),
                        col("Entrance room", s -> s.mapEntranceRoomColor, (s, v) -> s.mapEntranceRoomColor = v, true),
                        col("Rare room", s -> s.mapRareRoomColor, (s, v) -> s.mapRareRoomColor = v, true),
                        col("Mimic room", s -> s.mapMimicRoomColor, (s, v) -> s.mapMimicRoomColor = v, true)),
                    sec("Map doors",
                        num("Door thickness", 0, 10, 1, s -> s.mapDoorThickness, (s, v) -> s.mapDoorThickness = (float) Math.round(v), 0, "px"),
                        tog("Single color door", s -> s.mapDoorGay, (s, v) -> s.mapDoorGay = v),
                        col("Door color", s -> s.mapNormalDoorColor, (s, v) -> s.mapNormalDoorColor = v, true).when(s -> s.mapDoorGay),
                        col("Unopened door", s -> s.mapUnopenedDoorColor, (s, v) -> s.mapUnopenedDoorColor = v, true),
                        col("Normal door", s -> s.mapNormalDoorColor, (s, v) -> s.mapNormalDoorColor = v, true).when(s -> !s.mapDoorGay),
                        col("Wither door", s -> s.mapWitherDoorColor, (s, v) -> s.mapWitherDoorColor = v, true).when(s -> !s.mapDoorGay),
                        col("Blood door", s -> s.mapBloodDoorColor, (s, v) -> s.mapBloodDoorColor = v, true).when(s -> !s.mapDoorGay),
                        col("Puzzle door", s -> s.mapPuzzleDoorColor, (s, v) -> s.mapPuzzleDoorColor = v, true).when(s -> !s.mapDoorGay),
                        col("Champion door", s -> s.mapChampionDoorColor, (s, v) -> s.mapChampionDoorColor = v, true).when(s -> !s.mapDoorGay),
                        col("Trap door", s -> s.mapTrapDoorColor, (s, v) -> s.mapTrapDoorColor = v, true).when(s -> !s.mapDoorGay),
                        col("Entrance door", s -> s.mapEntranceDoorColor, (s, v) -> s.mapEntranceDoorColor = v, true).when(s -> !s.mapDoorGay),
                        col("Fairy door", s -> s.mapFairyDoorColor, (s, v) -> s.mapFairyDoorColor = v, true).when(s -> !s.mapDoorGay),
                        col("Rare door", s -> s.mapRareDoorColor, (s, v) -> s.mapRareDoorColor = v, true).when(s -> !s.mapDoorGay))),
                feat("Map info", "Score, secrets, deaths and crypts",
                    m(s -> Boolean.TRUE.equals(s.mapInfoEnabled), (s, v) -> s.mapInfoEnabled = v),
                    sec(null,
                        choice("Style", List.of("Words", "No words"), s -> s.mapInfoNoWords ? 1 : 0,
                            (s, i) -> { s.mapInfoNoWords = i == 1; s.mapInfoWords = i == 0; }),
                        tog("Tie to map", s -> s.mapInfoMapTied, (s, v) -> s.mapInfoMapTied = v),
                        tog("Hide in boss", s -> s.mapScoreStandaloneHideInBoss, (s, v) -> s.mapScoreStandaloneHideInBoss = v).when(s -> !s.mapInfoMapTied),
                        move(nav, 11).when(s -> !s.mapInfoMapTied)),
                    sec("Score",
                        choice("Paul bonus", List.of("Auto", "Always", "Never"), s -> s.mapScorePaul, (s, i) -> s.mapScorePaul = i),
                        tog("Max bonus for missing or needed", s -> s.mapScoreMaxBonusMissing, (s, v) -> s.mapScoreMaxBonusMissing = v),
                        tog("Show needed instead of missing", s -> s.mapScoreNeededInsteadOfMissing, (s, v) -> s.mapScoreNeededInsteadOfMissing = v)),
                    sec("Show",
                        tog("Secrets", s -> s.mapInfoShowSecrets, (s, v) -> s.mapInfoShowSecrets = v),
                        tog("Score", s -> s.mapInfoShowScore, (s, v) -> s.mapInfoShowScore = v),
                        tog("Deaths", s -> s.mapInfoShowDeaths, (s, v) -> s.mapInfoShowDeaths = v),
                        tog("Mimic", s -> s.mapInfoShowMimic, (s, v) -> s.mapInfoShowMimic = v),
                        tog("Prince", s -> s.mapInfoShowPrince, (s, v) -> s.mapInfoShowPrince = v),
                        tog("Bat", s -> s.mapInfoShowBat, (s, v) -> s.mapInfoShowBat = v),
                        tog("Crypts", s -> s.mapInfoShowCrypts, (s, v) -> s.mapInfoShowCrypts = v))),
                feat("Box wither and blood doors", "Boxes the locked wither and blood doors and marks the fairy room door",
                    m(s -> s.doorEsp, (s, v) -> s.doorEsp = v),
                    sec(null,
                        choice("Mode", List.of("Full ESP", "Highlight and fairy ESP", "Legit"),
                            s -> Math.max(0, Math.min(2, s.mapDoorEsp - 1)), (s, i) -> s.mapDoorEsp = i + 1).when(s -> s.legitSaved == null),
                        num("Line width", 0.5, 5, 0.5, s -> s.mapDoorEspWidth, (s, v) -> s.mapDoorEspWidth = (float) v, 1, "px")),
                    sec("Colors",
                        col("Locked outline", s -> s.mapDoorEspColor, (s, v) -> s.mapDoorEspColor = v, true),
                        col("Locked fill", s -> s.mapDoorEspColorFilled, (s, v) -> s.mapDoorEspColorFilled = v, true),
                        col("Openable outline", s -> s.mapDoorOpenableColor, (s, v) -> s.mapDoorOpenableColor = v, true),
                        col("Openable fill", s -> s.mapDoorOpenableColorFilled, (s, v) -> s.mapDoorOpenableColorFilled = v, true),
                        col("Fairy room outline", s -> s.mapDoorFairyColor, (s, v) -> s.mapDoorFairyColor = v, true).when(s -> s.mapDoorEsp == 2),
                        col("Fairy room fill", s -> s.mapDoorFairyColorFilled, (s, v) -> s.mapDoorFairyColorFilled = v, true).when(s -> s.mapDoorEsp == 2))),
                feat("Normal door outline", "Outlines the normal doors in a dungeon",
                    m(s -> s.mapDoorEspNormal, (s, v) -> s.mapDoorEspNormal = v),
                    sec(null,
                        num("Line width", 0.5, 5, 0.5, s -> s.mapDoorEspNormalWidth, (s, v) -> s.mapDoorEspNormalWidth = (float) v, 1, "px"),
                        col("Outline", s -> s.mapDoorEspNormalColor, (s, v) -> s.mapDoorEspNormalColor = v, true),
                        col("Fill", s -> s.mapDoorEspNormalColorFilled, (s, v) -> s.mapDoorEspNormalColorFilled = v, true))),
                feat("See-through doors", "Shows wither, blood and Entrance doors in their color so you see the room behind | off in Legit mode",
                    m(s -> s.seeThroughDoors, (s, v) -> s.seeThroughDoors = v),
                    sec(null,
                        tog("Wither", s -> s.seeThroughWither, (s, v) -> s.seeThroughWither = v),
                        tog("Blood", s -> s.seeThroughBlood, (s, v) -> s.seeThroughBlood = v),
                        tog("Entrance", s -> s.seeThroughEntrance, (s, v) -> s.seeThroughEntrance = v),
                        num("Whole door opacity", 0, 100, 1, s -> s.seeThroughOpacity, (s, v) -> s.seeThroughOpacity = (int) Math.round(v), 0, "%"),
                        tog("Head level follows whole door", s -> s.seeThroughHeadFollows, (s, v) -> s.seeThroughHeadFollows = v),
                        num("Head level opacity", 0, 100, 1, s -> s.seeThroughHeadOpacity, (s, v) -> s.seeThroughHeadOpacity = (int) Math.round(v), 0, "%").when(s -> !s.seeThroughHeadFollows))),
                feat("Mimic highlight", "Marks the mimic chest and the mimic once it spawns",
                    m(s -> s.mimicEsp, (s, v) -> s.mimicEsp = v),
                    sec(null,
                        choice("Mode", List.of("Highlight", "Through walls"), s -> s.mimicEspThroughWalls ? 1 : 0, (s, i) -> s.mimicEspThroughWalls = i == 1).when(s -> s.legitSaved == null),
                        tog("Highlight mimic mob", s -> s.mimicEspMob, (s, v) -> s.mimicEspMob = v),
                        tog("Outline", s -> s.mimicEspOutline, (s, v) -> s.mimicEspOutline = v),
                        col("Outline color", s -> s.mimicEspOutlineColor, (s, v) -> s.mimicEspOutlineColor = v, true).when(s -> s.mimicEspOutline),
                        tog("Fill", s -> s.mimicEspFill, (s, v) -> s.mimicEspFill = v),
                        col("Fill color", s -> s.mimicEspFillColor, (s, v) -> s.mimicEspFillColor = v, true).when(s -> s.mimicEspFill),
                        tog("Line", s -> s.mimicEspLine, (s, v) -> s.mimicEspLine = v).when(s -> s.mimicEspThroughWalls),
                        col("Line color", s -> s.mimicEspLineColor, (s, v) -> s.mimicEspLineColor = v, true).when(s -> s.mimicEspThroughWalls && (s.mimicEspLine || s.mimicEspMob && s.mimicEspMobLine)),
                        tog("Mob line", s -> s.mimicEspMobLine, (s, v) -> s.mimicEspMobLine = v).when(s -> s.mimicEspThroughWalls && s.mimicEspMob))))),
            new Group("Rooms and puzzles", List.of(
                feat("Secret display", "Found and total secrets for the room you are in",
                    m(s -> s.secretDisplay, (s, v) -> s.secretDisplay = v),
                    sec(null,
                        text("Display text", s -> s.secretDisplayText, (s, v) -> s.secretDisplayText = v, 128).hint("<color><found>&f/&a<total>"),
                        info("Tokens <found> <total> <color> | & for colors | blank uses the default"),
                        col("Under 50%", s -> s.secretColorLow, (s, v) -> s.secretColorLow = v, false),
                        col("50% to 99%", s -> s.secretColorMid, (s, v) -> s.secretColorMid = v, false),
                        col("Complete", s -> s.secretColorFull, (s, v) -> s.secretColorFull = v, false),
                        tog("Hide from action bar", s -> s.abHideSecrets, (s, v) -> s.abHideSecrets = v),
                        move(nav, 10))),
                feat("Room secrets timer", "Times each room from entry to the last secret and shows the time in chat",
                    m(s -> s.roomSecretsTimer, (s, v) -> s.roomSecretsTimer = v),
                    sec(null,
                        choice("Chat message", List.of("Every room", "Personal bests only"),
                            s -> s.roomSecretsAnnouncePbOnly ? 1 : 0, (s, i) -> s.roomSecretsAnnouncePbOnly = i == 1),
                        btn("Room personal bests", "View", () -> nav.openPage("roompbs")))),
                feat("Partial secrets message", "Tells your party the count when you leave a room after some of its secrets were found but not all, like Default: 3/5",
                    m(s -> s.partialSecretsMsg, (s, v) -> s.partialSecretsMsg = v)),
                feat("Puzzle overlay", "Lists the puzzles and whether they are done",
                    m(s -> s.puzzleOverlay, (s, v) -> s.puzzleOverlay = v),
                    sec(null,
                        choice("Show", List.of("Always", "Before start", "After start"),
                            s -> s.puzzleOverlayBeforeMort ? 1 : s.puzzleOverlayAfterMort ? 2 : 0,
                            (s, i) -> { s.puzzleOverlayBeforeMort = i == 1; s.puzzleOverlayAfterMort = i == 2; }),
                        tog("Tie to map", s -> s.puzzleMapTied, (s, v) -> s.puzzleMapTied = v),
                        choice("Dock position", PuzzleOverlay.ANCHORS, s -> s.puzzleMapAnchor, (s, i) -> s.puzzleMapAnchor = i).when(s -> s.puzzleMapTied),
                        tog("Unload on boss enter", s -> s.puzzleUnloadOnBoss, (s, v) -> s.puzzleUnloadOnBoss = v),
                        tog("Hold insight for boss puzzles", s -> s.puzzleOverlayBossHold, (s, v) -> s.puzzleOverlayBossHold = v).when(s -> s.puzzleUnloadOnBoss),
                        move(nav, 0).when(s -> !s.puzzleMapTied))),
                feat("Puzzle solver", "Solves blaze and tic tac toe as you reach them",
                    m(s -> s.puzzleSolver, (s, v) -> s.puzzleSolver = v),
                    sec("Blaze",
                        tog("Blaze solver", s -> s.blazeEnabled, (s, v) -> s.blazeEnabled = v),
                        tog("Send complete to party", s -> s.blazeSendComplete, (s, v) -> s.blazeSendComplete = v).when(s -> s.blazeEnabled),
                        text("Complete message", s -> s.blazeCompleteMessage, (s, v) -> s.blazeCompleteMessage = v, 120).when(s -> s.blazeEnabled && s.blazeSendComplete),
                        tog("Hide blazes", s -> s.blazeNoRender, (s, v) -> s.blazeNoRender = v).when(s -> s.blazeEnabled),
                        num("Big box count", 1, 3, 1, s -> s.blazeFirstWidthCount, (s, v) -> s.blazeFirstWidthCount = (int) Math.round(v), 0, "").when(s -> s.blazeEnabled),
                        num("Big box size", 0.1, 0.9, 0.2, s -> s.blazeFirstWidth, (s, v) -> s.blazeFirstWidth = (float) v, 1, " blocks").when(s -> s.blazeEnabled),
                        num("Other box size", 0.1, 0.9, 0.2, s -> s.blazeOtherWidth, (s, v) -> s.blazeOtherWidth = (float) v, 1, " blocks").when(s -> s.blazeEnabled),
                        tog("Show connecting lines", s -> s.blazeShowLines, (s, v) -> s.blazeShowLines = v).when(s -> s.blazeEnabled),
                        num("Line thickness", 1, 9, 2, s -> s.blazeLineWidth, (s, v) -> s.blazeLineWidth = (float) v, 0, "px").when(s -> s.blazeEnabled && s.blazeShowLines),
                        col("First", s -> s.blazeFirstColor, (s, v) -> s.blazeFirstColor = v, false).when(s -> s.blazeEnabled),
                        col("Second", s -> s.blazeSecondColor, (s, v) -> s.blazeSecondColor = v, false).when(s -> s.blazeEnabled),
                        col("Third", s -> s.blazeThirdColor, (s, v) -> s.blazeThirdColor = v, false).when(s -> s.blazeEnabled),
                        col("Other", s -> s.blazeOtherColor, (s, v) -> s.blazeOtherColor = v, false).when(s -> s.blazeEnabled)),
                    sec("Tic tac toe",
                        tog("Tic tac toe solver", s -> s.ticTacToeEnabled, (s, v) -> s.ticTacToeEnabled = v),
                        tog("Send complete to party", s -> s.ticTacToeSendComplete, (s, v) -> s.ticTacToeSendComplete = v).when(s -> s.ticTacToeEnabled),
                        text("Complete message", s -> s.ticTacToeCompleteMessage, (s, v) -> s.ticTacToeCompleteMessage = v, 120).when(s -> s.ticTacToeEnabled && s.ticTacToeSendComplete),
                        tog("Block wrong clicks", s -> s.ticTacToeBlockWrongClicks, (s, v) -> s.ticTacToeBlockWrongClicks = v).when(s -> s.ticTacToeEnabled),
                        tog("Show guesses", s -> s.ticTacToeShowGuesses, (s, v) -> s.ticTacToeShowGuesses = v).when(s -> s.ticTacToeEnabled),
                        col("Correct", s -> s.ticTacToeCorrectColor, (s, v) -> s.ticTacToeCorrectColor = v, true).when(s -> s.ticTacToeEnabled),
                        col("Correct background", s -> s.ticTacToeCorrectBgColor, (s, v) -> s.ticTacToeCorrectBgColor = v, true).when(s -> s.ticTacToeEnabled),
                        col("Gamble", s -> s.ticTacToeGambleColor, (s, v) -> s.ticTacToeGambleColor = v, true).when(s -> s.ticTacToeEnabled && s.ticTacToeShowGuesses),
                        col("Gamble background", s -> s.ticTacToeGambleBgColor, (s, v) -> s.ticTacToeGambleBgColor = v, true).when(s -> s.ticTacToeEnabled && s.ticTacToeShowGuesses))))),
            new Group("Runs", List.of(
                feat("Dungeon splits", "Split timer for every phase of the run",
                    m(s -> s.dungeonSplits, (s, v) -> s.dungeonSplits = v),
                    sec(null,
                        tog("Show run time", s -> s.splitsShowTotal, (s, v) -> s.splitsShowTotal = v),
                        tog("Show pace",s -> s.splitsShowEst, (s, v) -> s.splitsShowEst = v),
                        tog("Only show active splits", s -> s.splitsOnlyActive, (s, v) -> s.splitsOnlyActive = v),
                        tog("Show second column", s -> s.splitsShowSecond, (s, v) -> s.splitsShowSecond = v),
                        choice("Second column", List.of("Tick time", "Difference"), s -> s.splitsTickType, (s, i) -> s.splitsTickType = i).when(s -> s.splitsShowSecond),
                        tog("Show terminal sections", s -> s.splitsShowTermSections, (s, v) -> s.splitsShowTermSections = v),
                        choice("Terminal mode", List.of("Progressive", "Full"), s -> s.splitsTerminalMode, (s, i) -> s.splitsTerminalMode = i).when(s -> s.splitsShowTermSections),
                        move(nav, 12)),
                    sec("Chat",
                        choice("Announce splits", List.of("Off", "Personal bests only", "Every split"),
                            s -> s.splitsAnnounceChat ? 2 : s.splitsAnnouncePb ? 1 : 0,
                            (s, i) -> { s.splitsAnnounceChat = i == 2; s.splitsAnnouncePb = i > 0; }),
                        tog("Announce run time", s -> s.splitsAnnounceTotal, (s, v) -> s.splitsAnnounceTotal = v),
                        tog("Announce all splits after run", s -> s.splitsAnnounceAllEnd, (s, v) -> s.splitsAnnounceAllEnd = v)),
                    sec("Thorn bows",
                        tog("Show Thorn bows", s -> s.splitsShowThornBows, (s, v) -> s.splitsShowThornBows = v),
                        choice("Thorn bow mode", List.of("Progressive", "Full"), s -> s.splitsThornBowMode, (s, i) -> s.splitsThornBowMode = i).when(s -> s.splitsShowThornBows),
                        choice("Announce Thorn bows", List.of("Off", "Personal bests only", "Every bow"),
                            s -> s.splitsThornBowAnnounce ? 2 : s.splitsThornBowAnnouncePb ? 1 : 0,
                            (s, i) -> { s.splitsThornBowAnnounce = i == 2; s.splitsThornBowAnnouncePb = i > 0; })),
                    sec("Terminal splits",
                        tog("Terminal splits", s -> s.terminalSplits, (s, v) -> s.terminalSplits = v),
                        tog("Show terminal pace",s -> s.terminalSplitsShowEst, (s, v) -> s.terminalSplitsShowEst = v).when(s -> s.terminalSplits),
                        choice("Display window", List.of("From boss to end", "From boss to terminals", "Terminals only", "From terminals to end"),
                            s -> s.terminalSplitsMode, (s, i) -> s.terminalSplitsMode = i).when(s -> s.terminalSplits),
                        choice("Announce sections", List.of("Off", "Personal bests only", "Every section"),
                            s -> s.terminalSplitsAnnounce ? 2 : s.terminalSplitsAnnouncePb ? 1 : 0,
                            (s, i) -> { s.terminalSplitsAnnounce = i == 2; s.terminalSplitsAnnouncePb = i > 0; })),
                    sec("Real time colors",
                        col("Completed", s -> s.splitsRealCompleted, (s, v) -> s.splitsRealCompleted = v, false),
                        col("Ongoing", s -> s.splitsRealOngoing, (s, v) -> s.splitsRealOngoing = v, false),
                        col("Inactive", s -> s.splitsRealInactive, (s, v) -> s.splitsRealInactive = v, false).when(s -> !s.splitsOnlyActive)),
                    sec("Second column colors",
                        col("Completed", s -> s.splitsTickCompleted, (s, v) -> s.splitsTickCompleted = v, false).when(s -> s.splitsShowSecond),
                        col("Ongoing", s -> s.splitsTickOngoing, (s, v) -> s.splitsTickOngoing = v, false).when(s -> s.splitsShowSecond),
                        col("Inactive", s -> s.splitsTickInactive, (s, v) -> s.splitsTickInactive = v, false).when(s -> s.splitsShowSecond && !s.splitsOnlyActive)),
                    sec("Split colors", splitColors()),
                    floorColors("Floor 1 | Bonzo", "First Kill", "Second Kill"),
                    floorColors("Floor 2 | Scarf", "Undeads", "Scarf"),
                    floorColors("Floor 3 | Professor", "Guardians", "Phase 1", "Phase 2"),
                    thornColors(),
                    floorColors("Floor 5 | Livid", "Dialogue", "Livid Kill"),
                    floorColors("Floor 6 | Sadan", "Terracottas", "Giants", "Sadan"),
                    necronColors(),
                    sec("Reset",
                        new Button("Reset all split data", () -> splitsResetArmed ? "Confirm Reset" : "Reset", () -> {
                            if (!splitsResetArmed) { splitsResetArmed = true; return; }
                            splitsResetArmed = false;
                            ErrorReport.run("E431", "Reset Split Data", DataStore::clearAllSplitData);
                        }),
                        new Info(() -> splitsResetArmed
                            ? "This permanently deletes every split personal best, average, sub-split and terminal section on every floor | Click Confirm Reset to continue"
                            : "Clears every split personal best, average, sub-split and terminal section on every floor",
                            s -> splitsResetArmed))),
                feat("Instaclear Notifier", "Tells you when a room you're standing in clears before its mobs spawn | Warns when it's on the Blood Rush, since its key may not spawn",
                    m(s -> s.instaClearNotify, (s, v) -> s.instaClearNotify = v),
                    sec(null,
                        info("<room> is the room's name, like Cage"),
                        tog("Chat message", s -> s.instaClearChat, (s, v) -> s.instaClearChat = v),
                        text("Chat text", s -> s.instaClearChatText, (s, v) -> s.instaClearChatText = v, 200).when(s -> s.instaClearChat),
                        col("Chat color", s -> s.instaClearChatColor, (s, v) -> s.instaClearChatColor = v, false).when(s -> s.instaClearChat),
                        tog("Title", s -> s.instaClearTitle, (s, v) -> s.instaClearTitle = v),
                        text("Title text", s -> s.instaClearTitleText, (s, v) -> s.instaClearTitleText = v, 200).when(s -> s.instaClearTitle),
                        col("Title color", s -> s.instaClearTitleColor, (s, v) -> s.instaClearTitleColor = v, false).when(s -> s.instaClearTitle),
                        num("Title duration", 0.5, 10, 0.5, s -> s.instaClearTitleTime, (s, v) -> s.instaClearTitleTime = (float) v, 1, "s").when(s -> s.instaClearTitle),
                        tog("Tell party", s -> s.instaClearParty, (s, v) -> s.instaClearParty = v))),
                feat("Key Broken Alert", "Tells your party when a Blood Rush room clears with you in it and its key never drops | Shows a title when a party member's System22 says their key broke",
                    m(s -> s.keyBroken, (s, v) -> s.keyBroken = v),
                    sec(null,
                        tog("Send when a key breaks", s -> s.keyBrokenSend, (s, v) -> s.keyBrokenSend = v),
                        info("Sends >>> WITHER KEY BROKEN in <room> >>> (or BLOOD) to party chat | This text can't be changed so other System22 users can see it"),
                        tog("Title on a party member's Key Broken message", s -> s.keyBrokenRecvTitle, (s, v) -> s.keyBrokenRecvTitle = v)),
                    sec("Title",
                        info("<type> is WITHER or BLOOD | <room> is the room's name"),
                        tog("Title when you send it", s -> s.keyBrokenTitle, (s, v) -> s.keyBrokenTitle = v),
                        text("Title text", s -> s.keyBrokenTitleText, (s, v) -> s.keyBrokenTitleText = v, 200),
                        col("Title color", s -> s.keyBrokenTitleColor, (s, v) -> s.keyBrokenTitleColor = v, false),
                        num("Title duration", 0.5, 10, 0.5, s -> s.keyBrokenTitleTime, (s, v) -> s.keyBrokenTitleTime = (float) v, 1, "s"))),
                feat("Blood rush splits", "Times each room of the blood rush from entry to its door opening, split into clear, key and door | The slowest room shows in red",
                    m(s -> s.bloodRushSplits, (s, v) -> s.bloodRushSplits = v),
                    sec(null,
                        tog("Legit mode", s -> s.bloodRushLegit, (s, v) -> s.bloodRushLegit = v).when(s -> s.legitSaved == null),
                        info("Turn off to list the rooms on the blood rush path from the moment you enter the run, before you reach them").when(s -> s.legitSaved == null && s.bloodRushLegit),
                        choice("Hide at", List.of("Blood open", "Boss entry"), s -> s.bloodRushHideAt, (s, i) -> s.bloodRushHideAt = i),
                        tog("Chat summary after blood open", s -> s.bloodRushChat, (s, v) -> s.bloodRushChat = v),
                        move(nav, 22)),
                    sec("Classes",
                        info("The HUD and chat summary only show when you play a class that is on"),
                        tog("Archer", s -> s.bloodRushArcher, (s, v) -> s.bloodRushArcher = v),
                        tog("Berserk", s -> s.bloodRushBerserk, (s, v) -> s.bloodRushBerserk = v),
                        tog("Healer", s -> s.bloodRushHealer, (s, v) -> s.bloodRushHealer = v),
                        tog("Mage", s -> s.bloodRushMage, (s, v) -> s.bloodRushMage = v),
                        tog("Tank", s -> s.bloodRushTank, (s, v) -> s.bloodRushTank = v))),
                feat("270/300 score", "Title and messages when the run reaches 270 and 300 score",
                    m(s -> s.mapScoreMessages, (s, v) -> s.mapScoreMessages = v),
                    sec(null,
                        info("<time> is the run time from dungeon start, like 2m 34s"),
                        info("The client message only shows to you and hovers your floor personal best"),
                        move(nav, 9)),
                    sec("270 score",
                        tog("Party message", s -> s.mapScore270MessageEnabled, (s, v) -> s.mapScore270MessageEnabled = v),
                        text("Party text", s -> s.mapScore270Message, (s, v) -> s.mapScore270Message = v, 200).when(s -> s.mapScore270MessageEnabled),
                        tog("Title", s -> s.mapScore270Title, (s, v) -> s.mapScore270Title = v),
                        text("Title text", s -> s.mapScore270TitleText, (s, v) -> s.mapScore270TitleText = v, 200).when(s -> s.mapScore270Title),
                        tog("Client message", s -> s.mapScore270ClientEnabled, (s, v) -> s.mapScore270ClientEnabled = v),
                        text("Client text", s -> s.mapScore270ClientMessage, (s, v) -> s.mapScore270ClientMessage = v, 200).when(s -> s.mapScore270ClientEnabled)),
                    sec("300 score",
                        tog("Party message", s -> s.mapScore300MessageEnabled, (s, v) -> s.mapScore300MessageEnabled = v),
                        text("Party text", s -> s.mapScore300Message, (s, v) -> s.mapScore300Message = v, 200).when(s -> s.mapScore300MessageEnabled),
                        tog("Title", s -> s.mapScore300Title, (s, v) -> s.mapScore300Title = v),
                        text("Title text", s -> s.mapScore300TitleText, (s, v) -> s.mapScore300TitleText = v, 200).when(s -> s.mapScore300Title),
                        tog("Client message", s -> s.mapScore300ClientEnabled, (s, v) -> s.mapScore300ClientEnabled = v),
                        text("Client text", s -> s.mapScore300ClientMessage, (s, v) -> s.mapScore300ClientMessage = v, 200).when(s -> s.mapScore300ClientEnabled)),
                    sec("Title sound",
                        tog("Play sound", s -> s.mapScoreTitleSound, (s, v) -> s.mapScoreTitleSound = v),
                        sound(s -> s.mapScoreTitleSoundId, (s, v) -> s.mapScoreTitleSoundId = v).when(s -> s.mapScoreTitleSound),
                        vol(s -> s.mapScoreTitleVolume, (s, v) -> s.mapScoreTitleVolume = (float) v).when(s -> s.mapScoreTitleSound),
                        pitch(s -> s.mapScoreTitlePitch, (s, v) -> s.mapScoreTitlePitch = (float) v).when(s -> s.mapScoreTitleSound),
                        test("Test sound", ScoreMessages::playConfiguredSound).when(s -> s.mapScoreTitleSound))))),
            new Group("Items and visuals", List.of(
                feat("Gyro wand overlay", "Shows the gyro wand range and cooldown",
                    m(s -> s.gyroWandOverlay, (s, v) -> s.gyroWandOverlay = v),
                    sec(null,
                        tog("Show cooldown", s -> s.gyroWandShowCd, (s, v) -> s.gyroWandShowCd = v),
                        col("Range color", s -> s.gyroWandColor, (s, v) -> s.gyroWandColor = v, true).when(s -> !s.gyroWandShowCd),
                        col("Ready color", s -> s.gyroWandColor, (s, v) -> s.gyroWandColor = v, true).when(s -> s.gyroWandShowCd),
                        col("On cooldown color", s -> s.gyroWandCdColor, (s, v) -> s.gyroWandCdColor = v, true).when(s -> s.gyroWandShowCd),
                        tog("Depth check", s -> s.gyroWandDepth, (s, v) -> s.gyroWandDepth = v),
                        num("Line thickness", 0, 1, 0.1, s -> s.gyroWandLineThick, (s, v) -> s.gyroWandLineThick = (float) v, 1, " blocks"),
                        num("Ring height", 0, 1, 0.1, s -> s.gyroWandRingHeight, (s, v) -> s.gyroWandRingHeight = (float) v, 1, " blocks")),
                    sec("Area",
                        choice("Highlight", List.of("Blocks", "Fill area", "Off"),
                            s -> s.gyroWandBlock ? 0 : s.gyroWandFillArea ? 1 : 2,
                            (s, i) -> { s.gyroWandBlock = i == 0; s.gyroWandFillArea = i == 1; }),
                        tog("Block depth check", s -> s.gyroWandBlockDepth, (s, v) -> s.gyroWandBlockDepth = v).when(s -> s.gyroWandBlock),
                        col("Block color", s -> s.gyroWandBlockColor, (s, v) -> s.gyroWandBlockColor = v, true).when(s -> s.gyroWandBlock))),
                feat("Tactical insertion timer", "Countdown until the tactical insertion pulls you back",
                    m(s -> s.tacticalInsertionTimer, (s, v) -> s.tacticalInsertionTimer = v),
                    sec(null, move(nav, 7))),
                feat("Lava color", "Changes the color of lava | Client side",
                    m(s -> s.lavaColor, (s, v) -> { s.lavaColor = v; FluidColors.onChange(); }),
                    sec(null,
                        col("Color", s -> s.lavaColorValue, (s, v) -> { s.lavaColorValue = v; FluidColors.onChange(); }, false))),
                feat("Water color", "Changes the color of water | Client side",
                    m(s -> s.waterColor, (s, v) -> { s.waterColor = v; FluidColors.onChange(); }),
                    sec(null,
                        col("Color", s -> s.waterColorValue, (s, v) -> { s.waterColorValue = v; FluidColors.onChange(); }, false))),
                feat("Clear swamp water", "Removes the underwater fog in swamp biomes (Galatea, Bayou) | Client side",
                    m(s -> s.clearSwampWater, (s, v) -> s.clearSwampWater = v)),
                feat("Classic pause menu", "Puts the pause menu back to the 26.1.2 layout, without the icon row",
                    m(s -> s.classicPauseMenu, (s, v) -> s.classicPauseMenu = v)))),
            new Group("Tracking", List.of(
                action("Dungeon tracker", "Run history, loot and Party Finder tools", "Open",
                    () -> Minecraft.getInstance().gui.setScreen(new TrackerScreen(nav.self(), null, -1))),
                feat("Track runs", "Saves every run to the tracker",
                    m(s -> s.tracker, (s, v) -> s.tracker = v),
                    sec(null, tog("Auto start session", s -> s.trackerAutoSession, (s, v) -> s.trackerAutoSession = v))),
                feat("Track Croesus loot", "Counts the loot you claim from Croesus chests",
                    m(s -> s.croesusTracker, (s, v) -> s.croesusTracker = v)),
                feat("Track Kuudra", "Saves every Kuudra run and the loot from its chests",
                    m(s -> s.kuudraTracker, (s, v) -> s.kuudraTracker = v)),
                feat("Potion tracker", "Counts Healing VIII Splash Potions you sell and the total profit",
                    m(s -> s.potionTracker, (s, v) -> s.potionTracker = v))))
        );
    }

    private static Feature action(String name, String desc, String label, Runnable r) {
        Feature f = new Feature(name, desc);
        f.actionLabel = label;
        f.action = r;
        return f;
    }

    private static List<Group> f7m7(Nav nav) {
        List<Opt> spots = new ArrayList<>();
        for (String name : PositionalAlerts.spotNames()) {
            spots.add(tog(name, s -> !s.positionalAlertsOff.contains(name), (s, v) -> {
                if (v) s.positionalAlertsOff.remove(name);
                else if (!s.positionalAlertsOff.contains(name)) s.positionalAlertsOff.add(name);
            }).noReset());
        }

        List<Opt> announce = new ArrayList<>();
        String[] ids = { "1/4", "2/4", "3/4", "4/4", "Break" };
        for (int i = 0; i < ids.length; i++) {
            final int k = i;
            announce.add(tog(ids[i], s -> ssOn(s, k), (s, v) -> ssOn(s, k, v)));
            announce.add(text(ids[i] + " message", s -> ssMsg(s, k), (s, v) -> ssMsg(s, k, v), 250).area().when(s -> ssOn(s, k)));
        }

        return List.of(
            new Group("P1", List.of(
                feat("Explosive shot tracker", "Counts explosive shot hits on each enemy",
                    m(s -> s.explosiveShot, (s, v) -> s.explosiveShot = v),
                    sec(null,
                        tog("Show all enemies", s -> s.explosiveShotShowTotal, (s, v) -> s.explosiveShotShowTotal = v),
                        tog("Chat message", s -> s.explosiveShotChat, (s, v) -> s.explosiveShotChat = v),
                        col("Color", s -> s.explosiveShotColor, (s, v) -> s.explosiveShotColor = v, false),
                        move(nav, 3))))),
            new Group("P2", java.util.stream.Stream.of(
                feat("Storm death time", "Chat line with the time Storm died",
                    m(s -> s.stormDeathTime, (s, v) -> s.stormDeathTime = v),
                    sec(null,
                        tog("Timer on screen", s -> s.stormDeathTimeHud, (s, v) -> s.stormDeathTimeHud = v),
                        col("Timer color", s -> s.stormDeathTimeColor, (s, v) -> s.stormDeathTimeColor = v, false).when(s -> s.stormDeathTimeHud),
                        move(nav, 13).when(s -> s.stormDeathTimeHud))),
                feat("Venomous stacks", "Counts your own hits, teammates' aren't included | Ferocity hits count as stacks but are weaker, so 40/40 with them on is less damage than 40 beams",
                    m(s -> s.venomousStacks, (s, v) -> { s.venomousStacks = v; VenomousStacks.reset(); }),
                    sec(null,
                        tog("Count ferocity hits", s -> s.venomousFerocity, (s, v) -> s.venomousFerocity = v),
                        move(nav, 26))),
                DataStore.settings.legitSaved != null ? null : feat("Storm pad predictor", "Shows Storm's hitbox where the next pillar will crush him, Purple first, then Yellow or Green with a line from Storm | F7 and M7",
                    m(s -> s.stormPad, (s, v) -> s.stormPad = v),
                    sec(null,
                        tog("Outline", s -> s.stormPadOutline, (s, v) -> s.stormPadOutline = v),
                        tog("Fill", s -> s.stormPadFill, (s, v) -> s.stormPadFill = v),
                        tog("Through walls", s -> s.stormPadThroughWalls, (s, v) -> s.stormPadThroughWalls = v),
                        tog("Line from Storm", s -> s.stormPadLine, (s, v) -> s.stormPadLine = v),
                        col("Line color", s -> s.stormPadLineColor, (s, v) -> s.stormPadLineColor = v, true).when(s -> s.stormPadLine)),
                    sec("Pads",
                        tog("Purple", s -> s.stormPadPurple, (s, v) -> s.stormPadPurple = v),
                        col("Purple outline color", s -> s.stormPadPurpleColor, (s, v) -> s.stormPadPurpleColor = v, true).when(s -> s.stormPadPurple && s.stormPadOutline),
                        col("Purple fill color", s -> s.stormPadPurpleFillColor, (s, v) -> s.stormPadPurpleFillColor = v, true).when(s -> s.stormPadPurple && s.stormPadFill),
                        tog("Yellow", s -> s.stormPadYellow, (s, v) -> s.stormPadYellow = v),
                        col("Yellow outline color", s -> s.stormPadYellowColor, (s, v) -> s.stormPadYellowColor = v, true).when(s -> s.stormPadYellow && s.stormPadOutline),
                        col("Yellow fill color", s -> s.stormPadYellowFillColor, (s, v) -> s.stormPadYellowFillColor = v, true).when(s -> s.stormPadYellow && s.stormPadFill),
                        tog("Green", s -> s.stormPadGreen, (s, v) -> s.stormPadGreen = v),
                        col("Green outline color", s -> s.stormPadGreenColor, (s, v) -> s.stormPadGreenColor = v, true).when(s -> s.stormPadGreen && s.stormPadOutline),
                        col("Green fill color", s -> s.stormPadGreenFillColor, (s, v) -> s.stormPadGreenFillColor = v, true).when(s -> s.stormPadGreen && s.stormPadFill)),
                    sec("Classes",
                        info("Only shows when you play a class that is on"),
                        tog("Archer", s -> s.stormPadArcher, (s, v) -> s.stormPadArcher = v),
                        tog("Berserk", s -> s.stormPadBerserk, (s, v) -> s.stormPadBerserk = v),
                        tog("Healer", s -> s.stormPadHealer, (s, v) -> s.stormPadHealer = v),
                        tog("Mage", s -> s.stormPadMage, (s, v) -> s.stormPadMage = v),
                        tog("Tank", s -> s.stormPadTank, (s, v) -> s.stormPadTank = v)))
                ).filter(java.util.Objects::nonNull).toList()),
            new Group("P3", List.of(
                feat("Terminal tracker", "Counts terminals, levers and devices for each player",
                    m(s -> s.terminalTracker, (s, v) -> s.terminalTracker = v),
                    sec(null, move(nav, 2)),
                    sec("Terminal",
                        text("Text", s -> s.terminalTrackerTerminalText, (s, v) -> s.terminalTrackerTerminalText = v, 64),
                        col("Color", s -> s.terminalTrackerTerminalColor, (s, v) -> s.terminalTrackerTerminalColor = v, false)),
                    sec("Device",
                        text("Text", s -> s.terminalTrackerDeviceText, (s, v) -> s.terminalTrackerDeviceText = v, 64),
                        col("Color", s -> s.terminalTrackerDeviceColor, (s, v) -> s.terminalTrackerDeviceColor = v, false)),
                    sec("Lever",
                        text("Text", s -> s.terminalTrackerLeverText, (s, v) -> s.terminalTrackerLeverText = v, 64),
                        col("Color", s -> s.terminalTrackerLeverColor, (s, v) -> s.terminalTrackerLeverColor = v, false)),
                    sec("Gate destroyed",
                        text("Text", s -> s.terminalTrackerGateText, (s, v) -> s.terminalTrackerGateText = v, 64),
                        col("Color", s -> s.terminalTrackerGateColor, (s, v) -> s.terminalTrackerGateColor = v, false)),
                    sec("Count",
                        text("Format", s -> s.terminalTrackerCountText, (s, v) -> s.terminalTrackerCountText = v, 64),
                        info("<current> is the count so far and <max> is the total, like (5/7)"),
                        col("Color", s -> s.terminalTrackerCountColor, (s, v) -> s.terminalTrackerCountColor = v, false),
                        tog("Progress colors on numbers", s -> s.terminalTrackerCountProgressColors, (s, v) -> s.terminalTrackerCountProgressColors = v)),
                    sec("Break gate",
                        text("Text", s -> s.terminalTrackerBreakGateText, (s, v) -> s.terminalTrackerBreakGateText = v, 64),
                        col("Color", s -> s.terminalTrackerBreakGateColor, (s, v) -> s.terminalTrackerBreakGateColor = v, false)),
                    sec("Phase done",
                        text("Text", s -> s.terminalTrackerPhaseDoneText, (s, v) -> s.terminalTrackerPhaseDoneText = v, 64),
                        col("Color", s -> s.terminalTrackerPhaseDoneColor, (s, v) -> s.terminalTrackerPhaseDoneColor = v, false),
                        tog("Play sound", s -> s.terminalTrackerPhaseDoneSound, (s, v) -> s.terminalTrackerPhaseDoneSound = v),
                        sound(s -> s.terminalTrackerPhaseDoneSoundId, (s, v) -> s.terminalTrackerPhaseDoneSoundId = v).when(s -> s.terminalTrackerPhaseDoneSound),
                        vol(s -> s.terminalTrackerPhaseDoneVolume, (s, v) -> s.terminalTrackerPhaseDoneVolume = (float) v).when(s -> s.terminalTrackerPhaseDoneSound),
                        pitch(s -> s.terminalTrackerPhaseDonePitch, (s, v) -> s.terminalTrackerPhaseDonePitch = (float) v).when(s -> s.terminalTrackerPhaseDoneSound),
                        test("Test sound", TerminalTracker::playPhaseDoneSound).when(s -> s.terminalTrackerPhaseDoneSound)),
                    sec("Core open",
                        text("Text", s -> s.terminalTrackerCoreText, (s, v) -> s.terminalTrackerCoreText = v, 64),
                        col("Color", s -> s.terminalTrackerCoreColor, (s, v) -> s.terminalTrackerCoreColor = v, false),
                        tog("Play sound", s -> s.terminalTrackerCoreSound, (s, v) -> s.terminalTrackerCoreSound = v),
                        sound(s -> s.terminalTrackerCoreSoundId, (s, v) -> s.terminalTrackerCoreSoundId = v).when(s -> s.terminalTrackerCoreSound),
                        vol(s -> s.terminalTrackerCoreVolume, (s, v) -> s.terminalTrackerCoreVolume = (float) v).when(s -> s.terminalTrackerCoreSound),
                        pitch(s -> s.terminalTrackerCorePitch, (s, v) -> s.terminalTrackerCorePitch = (float) v).when(s -> s.terminalTrackerCoreSound),
                        num("Play count", 1, 10, 1, s -> s.terminalTrackerCoreRepeats, (s, v) -> s.terminalTrackerCoreRepeats = (int) Math.round(v), 0, "x").when(s -> s.terminalTrackerCoreSound),
                        num("Delay between plays", 0.1, 1.5, 0.1, s -> s.terminalTrackerCoreRepeatDelay, (s, v) -> s.terminalTrackerCoreRepeatDelay = (float) v, 1, "s").when(s -> s.terminalTrackerCoreSound),
                        test("Test sound", TerminalTracker::playCoreSound).when(s -> s.terminalTrackerCoreSound))),
                feat("Positional alerts", "Title when a teammate reaches a P3 spot",
                    m(s -> s.positionalAlerts, (s, v) -> s.positionalAlerts = v),
                    sec(null,
                        tog("Show class instead of name", s -> s.positionalAlertsClass, (s, v) -> s.positionalAlertsClass = v),
                        move(nav, 18)),
                    sec("Sound",
                        sound(s -> s.positionalAlertsSoundId, (s, v) -> s.positionalAlertsSoundId = v),
                        vol(s -> s.positionalAlertsVolume, (s, v) -> s.positionalAlertsVolume = (float) v),
                        pitch(s -> s.positionalAlertsPitch, (s, v) -> s.positionalAlertsPitch = (float) v),
                        num("Play count", 1, 10, 1, s -> s.positionalAlertsRepeats, (s, v) -> s.positionalAlertsRepeats = (int) Math.round(v), 0, "x"),
                        num("Delay between plays", 0.1, 1.5, 0.1, s -> s.positionalAlertsRepeatDelay, (s, v) -> s.positionalAlertsRepeatDelay = (float) v, 1, "s"),
                        test("Test sound", () -> PositionalAlerts.playSound(false)),
                        tog("Play a different sound for Safe Spots", s -> s.positionalAlertsSafeSound, (s, v) -> s.positionalAlertsSafeSound = v)),
                    sec("Safe Spot sound",
                        sound(s -> s.positionalAlertsSafeSoundId, (s, v) -> s.positionalAlertsSafeSoundId = v).when(s -> s.positionalAlertsSafeSound),
                        vol(s -> s.positionalAlertsSafeVolume, (s, v) -> s.positionalAlertsSafeVolume = (float) v).when(s -> s.positionalAlertsSafeSound),
                        pitch(s -> s.positionalAlertsSafePitch, (s, v) -> s.positionalAlertsSafePitch = (float) v).when(s -> s.positionalAlertsSafeSound),
                        num("Play count", 1, 10, 1, s -> s.positionalAlertsSafeRepeats, (s, v) -> s.positionalAlertsSafeRepeats = (int) Math.round(v), 0, "x").when(s -> s.positionalAlertsSafeSound),
                        num("Delay between plays", 0.1, 1.5, 0.1, s -> s.positionalAlertsSafeRepeatDelay, (s, v) -> s.positionalAlertsSafeRepeatDelay = (float) v, 1, "s").when(s -> s.positionalAlertsSafeSound),
                        test("Test sound", () -> PositionalAlerts.playSound(true)).when(s -> s.positionalAlertsSafeSound)),
                    new Section("Spots", spots)),
                feat("Simon Says practice", "Practice the Simon Says device in singleplayer",
                    m(s -> s.simonSaysPractice, (s, v) -> s.simonSaysPractice = v),
                    sec("Solver colors",
                        col("First", s -> s.ssSolverColor1, (s, v) -> s.ssSolverColor1 = v, true),
                        col("Second", s -> s.ssSolverColor2, (s, v) -> s.ssSolverColor2 = v, true),
                        col("Third", s -> s.ssSolverColor3, (s, v) -> s.ssSolverColor3 = v, true)),
                    sec("Solver sound",
                        tog("Play sound", s -> s.ssPracticeSolverSound, (s, v) -> s.ssPracticeSolverSound = v),
                        sound(s -> s.ssPracticeSolverSoundId, (s, v) -> s.ssPracticeSolverSoundId = v).when(s -> s.ssPracticeSolverSound),
                        vol(s -> s.ssPracticeSolverVolume, (s, v) -> s.ssPracticeSolverVolume = (float) v).when(s -> s.ssPracticeSolverSound),
                        pitch(s -> s.ssPracticeSolverPitch, (s, v) -> s.ssPracticeSolverPitch = (float) v).when(s -> s.ssPracticeSolverSound),
                        test("Test sound", SimonSaysPractice::playSolverSound).when(s -> s.ssPracticeSolverSound)),
                    sec("Completion sound",
                        tog("Play sound", s -> s.ssPracticeCompletionSound, (s, v) -> s.ssPracticeCompletionSound = v),
                        sound(s -> s.ssPracticeCompletionSoundId, (s, v) -> s.ssPracticeCompletionSoundId = v).when(s -> s.ssPracticeCompletionSound),
                        vol(s -> s.ssPracticeCompletionVolume, (s, v) -> s.ssPracticeCompletionVolume = (float) v).when(s -> s.ssPracticeCompletionSound),
                        pitch(s -> s.ssPracticeCompletionPitch, (s, v) -> s.ssPracticeCompletionPitch = (float) v).when(s -> s.ssPracticeCompletionSound),
                        test("Test sound", SimonSaysPractice::playCompletionSound).when(s -> s.ssPracticeCompletionSound))),
                feat("Simon Says progress", "Shows how far into the Simon Says device you are",
                    m(s -> s.simonSaysProgress, (s, v) -> s.simonSaysProgress = v),
                    sec(null, info("<progress> is the current step, like SS at <progress>/4"), move(nav, 5)),
                    sec("Progress",
                        tog("Show", s -> s.ssProgressShowProgress, (s, v) -> s.ssProgressShowProgress = v),
                        text("Text", s -> s.ssProgressProgressText, (s, v) -> s.ssProgressProgressText = v, 64).when(s -> s.ssProgressShowProgress),
                        col("Color", s -> s.ssProgressProgressColor, (s, v) -> s.ssProgressProgressColor = v, false).when(s -> s.ssProgressShowProgress)),
                    sec("Completed",
                        tog("Show", s -> s.ssProgressShowCompleted, (s, v) -> s.ssProgressShowCompleted = v),
                        text("Text", s -> s.ssProgressCompletedText, (s, v) -> s.ssProgressCompletedText = v, 64).when(s -> s.ssProgressShowCompleted),
                        col("Color", s -> s.ssProgressCompletedColor, (s, v) -> s.ssProgressCompletedColor = v, false).when(s -> s.ssProgressShowCompleted)),
                    sec("Reset",
                        tog("Show", s -> s.ssProgressShowReset, (s, v) -> s.ssProgressShowReset = v),
                        text("Text", s -> s.ssProgressResetText, (s, v) -> s.ssProgressResetText = v, 64).when(s -> s.ssProgressShowReset),
                        col("Color", s -> s.ssProgressResetColor, (s, v) -> s.ssProgressResetColor = v, false).when(s -> s.ssProgressShowReset))),
                feat("Simon Says chat announce", "Party messages as you work through the device",
                    m(s -> s.simonSaysChatAnnounce, (s, v) -> s.simonSaysChatAnnounce = v),
                    new Section("Messages", announce)),
                feat("Simon Says reset message", "Party message on a keybind when the device resets",
                    m(s -> s.classMessage, (s, v) -> s.classMessage = v),
                    sec(null,
                        text("Message", s -> s.classMessageText, (s, v) -> s.classMessageText = v, ClassMessage.LIMIT).area()
                            .valid(ClassMessage::fits),
                        info("<healer> <mage> <berserk> <archer> <tank> become that player (counts as 16 chars) | Dungeons only"),
                        new Key("Keybind", s -> s.classMessageKey, (s, v) -> s.classMessageKey = v))),
                feat("Core entry times", "Logs when each player enters the core",
                    m(s -> s.coreTimes, (s, v) -> s.coreTimes = v)),
                feat("Core highlight", "Lights up the corner to leap to when a teammate is inside the core",
                    m(s -> s.coreHighlight, (s, v) -> { s.coreHighlight = v; CoreHighlight.reset(); }),
                    sec(null,
                        info("Follows the order of Odin's Leap Menu"),
                        choice("Look", List.of("Corner", "Edge"),
                            s -> s.coreHighlightEdge ? 1 : 0, (s, i) -> s.coreHighlightEdge = i == 1),
                        col("Color", s -> s.coreHighlightColor, (s, v) -> s.coreHighlightColor = v, false))))),
            new Group("P4", List.of(
                feat("3x3 blocks", "Changes the blocks on the 3x3 platform",
                    m(s -> s.m7BlockOverlay, (s, v) -> s.m7BlockOverlay = v),
                    new Section(null, List.of(new Custom("blocks")))))));
    }

    private static boolean ssOn(Settings s, int k) {
        return switch (k) {
            case 0 -> s.simon1Enabled; case 1 -> s.simon2Enabled; case 2 -> s.simon3Enabled;
            case 3 -> s.simon4Enabled; default -> s.simonBreakEnabled;
        };
    }

    private static void ssOn(Settings s, int k, boolean v) {
        switch (k) {
            case 0 -> s.simon1Enabled = v; case 1 -> s.simon2Enabled = v; case 2 -> s.simon3Enabled = v;
            case 3 -> s.simon4Enabled = v; default -> s.simonBreakEnabled = v;
        }
    }

    private static String ssMsg(Settings s, int k) {
        return switch (k) {
            case 0 -> s.simon1Message; case 1 -> s.simon2Message; case 2 -> s.simon3Message;
            case 3 -> s.simon4Message; default -> s.simonBreakMessage;
        };
    }

    private static void ssMsg(Settings s, int k, String v) {
        switch (k) {
            case 0 -> s.simon1Message = v; case 1 -> s.simon2Message = v; case 2 -> s.simon3Message = v;
            case 3 -> s.simon4Message = v; default -> s.simonBreakMessage = v;
        }
    }

    private record Cmd(String label, String trigger, Function<Settings, Boolean> pg, BiConsumer<Settings, Boolean> ps,
                       Function<Settings, Boolean> vg, BiConsumer<Settings, Boolean> vs) {}

    private static List<Group> party() {
        List<Cmd> cmds = List.of(
            new Cmd("All invite", "!ai", s -> s.partyAllInvite, (s, v) -> s.partyAllInvite = v, s -> s.privAllInvite, (s, v) -> s.privAllInvite = v),
            new Cmd("Disband", "!disband or !d", s -> s.partyDisband, (s, v) -> s.partyDisband = v, s -> s.privDisband, (s, v) -> s.privDisband = v),
            new Cmd("Kick", "!kick <player>", s -> s.partyKick, (s, v) -> s.partyKick = v, s -> s.privKick, (s, v) -> s.privKick = v),
            new Cmd("Invite", "!inv <player>", s -> s.partyInvite, (s, v) -> s.partyInvite = v, s -> s.privInvite, (s, v) -> s.privInvite = v),
            new Cmd("Join instance", "!f7, !m7, !e or !t5", s -> s.partyInstance, (s, v) -> s.partyInstance = v, s -> s.privInstance, (s, v) -> s.privInstance = v),
            new Cmd("Time", "!time", s -> s.partyTime, (s, v) -> s.partyTime = v, s -> s.privTime, (s, v) -> s.privTime = v),
            new Cmd("FPS", "!fps", s -> s.partyFps, (s, v) -> s.partyFps = v, s -> s.privFps, (s, v) -> s.privFps = v),
            new Cmd("TPS", "!tps", s -> s.partyTps, (s, v) -> s.partyTps = v, s -> s.privTps, (s, v) -> s.privTps = v),
            new Cmd("Ping", "!ping", s -> s.partyPing, (s, v) -> s.partyPing = v, s -> s.privPing, (s, v) -> s.privPing = v),
            new Cmd("Personal best", "!pb <floor> <player>", s -> s.partyPb, (s, v) -> s.partyPb = v, s -> s.privPb, (s, v) -> s.privPb = v),
            new Cmd("Stats", "!stats <player>", s -> s.partyStats, (s, v) -> s.partyStats = v, s -> s.privStats, (s, v) -> s.privStats = v),
            new Cmd("Catacombs level", "!cata <player>", s -> s.partyCata, (s, v) -> s.partyCata = v, s -> s.privCata, (s, v) -> s.privCata = v),
            new Cmd("Runs to next level", "!rtc", s -> s.partyRtc, (s, v) -> s.partyRtc = v, s -> s.privRtc, (s, v) -> s.privRtc = v),
            new Cmd("Runs to class average", "!rtca", s -> s.partyRtca, (s, v) -> s.partyRtca = v, s -> s.privRtca, (s, v) -> s.privRtca = v),
            new Cmd("Class levels", "!class or !ca", s -> s.partyClassAverage, (s, v) -> s.partyClassAverage = v, s -> s.privClassAverage, (s, v) -> s.privClassAverage = v),
            new Cmd("Secrets", "!secrets <player>", s -> s.partySecrets, (s, v) -> s.partySecrets = v, s -> s.privSecrets, (s, v) -> s.privSecrets = v),
            new Cmd("Magic power", "!mp <player>", s -> s.partyMp, (s, v) -> s.partyMp = v, s -> s.privMp, (s, v) -> s.privMp = v),
            new Cmd("Runs", "!runs <floor> <player>", s -> s.partyRuns, (s, v) -> s.partyRuns = v, s -> s.privRuns, (s, v) -> s.privRuns = v),
            new Cmd("Cookie", "!cookie", s -> s.partyCookie, (s, v) -> s.partyCookie = v, s -> s.privCookie, (s, v) -> s.privCookie = v),
            new Cmd("Gay", "!gay", s -> s.partyGay, (s, v) -> s.partyGay = v, s -> s.privGay, (s, v) -> s.privGay = v),
            new Cmd("Racism", "!racism", s -> s.partyRacism, (s, v) -> s.partyRacism = v, s -> s.privRacism, (s, v) -> s.privRacism = v));
        List<Opt> cmdOpts = new ArrayList<>();
        for (Cmd c : cmds) cmdOpts.add(new Dual(c.label(), "Party", "Private", c.pg(), c.ps(), c.vg(), c.vs()).note(c.trigger()));

        return List.of(
            new Group("Party Finder", List.of(
                feat("Auto kick", "Kicks kicklist players who join through Party Finder",
                    m(s -> s.autoKick, (s, v) -> s.autoKick = v)),
                feat("Join sound", "Plays a sound when someone joins your party through Party Finder",
                    m(s -> s.partyFinderJoinSound, (s, v) -> s.partyFinderJoinSound = v)),
                feat("Join message", "Chat line with a joining player's runs",
                    m(s -> s.partyFinderJoinMessage, (s, v) -> s.partyFinderJoinMessage = v)))),
            new Group("Party chat", List.of(
                feat("Chat commands", "Commands your party can trigger in party and private chat",
                    m(s -> s.chatCommands, (s, v) -> s.chatCommands = v),
                    new Section("Commands", cmdOpts)),
                feat("Custom death message", "Party message when a player in your run dies",
                    m(s -> s.deathMessage, (s, v) -> s.deathMessage = v),
                    sec(null,
                        text("Messages", s -> s.deathMessageText, (s, v) -> s.deathMessageText = v, 250).area().hint("rip <name>, gg go next"),
                        info("<name> is the player who died"),
                        info("Separate messages with commas | One is picked at random"),
                        tog("Ignore own death", s -> s.deathMessageExcludeOwn, (s, v) -> s.deathMessageExcludeOwn = v)))))
        );
    }

    private static List<Group> chat() {
        return List.of(
            new Group("Chat window", List.of(
                feat("Chat peek", "Hold a key to see chat without opening it",
                    m(s -> s.chatPeek, (s, v) -> s.chatPeek = v),
                    sec(null,
                        tog("Peek in inventories", s -> s.chatPeekInGui, (s, v) -> s.chatPeekInGui = v),
                        info("Also works while a chest or inventory is open | Scroll moves chat where the screen doesn't use it"))),
                feat("Chat stacking", "Repeated messages stack into one line with a count",
                    m(s -> s.chatStacking, (s, v) -> s.chatStacking = v)),
                feat("Chat tabs", "All, Party, Guild and Private tabs above the open chat | Each tab keeps its own history and stays picked when chat closes",
                    m(s -> s.chatTabs, (s, v) -> s.chatTabs = v),
                    sec(null,
                        tog("Co-op tab", s -> s.chatTabsCoop, (s, v) -> s.chatTabsCoop = v))),
                feat("IRC chat", "Chat with other System22 players through the System22 server, never Hypixel | /irc <message>, /chat 22 or the IRC tab in Chat tabs",
                    m(s -> s.ircChat, (s, v) -> { s.ircChat = v; LiveSocket.ircChanged(); }),
                    sec(null,
                        tog("Custom name color", s -> s.ircNameColorCustom, (s, v) -> { s.ircNameColorCustom = v; IrcChat.colorChanged(); }),
                        col("Name color", s -> s.ircNameColor, (s, v) -> { s.ircNameColor = v; IrcChat.colorChanged(); }, false).when(s -> s.ircNameColorCustom),
                        info("Off gives your name a color picked from it | Everyone sees the same color"),
                        tog("Swear filter", s -> s.ircSwearFilter, (s, v) -> s.ircSwearFilter = v),
                        tog("Join and leave messages", s -> s.ircJoinLeave, (s, v) -> s.ircJoinLeave = v),
                        tog("Voice channel messages", s -> s.ircVoice, (s, v) -> { s.ircVoice = v; LiveSocket.ircChanged(); }),
                        tog("Reply to IRC commands", s -> s.ircCommands, (s, v) -> s.ircCommands = v),
                        info("Answers IRC commands like .c or !fps from your game | Never types in Hypixel chat"),
                        tog("Ping sound", s -> s.ircPingSound, (s, v) -> s.ircPingSound = v),
                        info("Plays when a line says your name or @name, or replies to you").when(s -> s.ircPingSound),
                        sound(s -> s.ircPingSoundId, (s, v) -> s.ircPingSoundId = v).when(s -> s.ircPingSound),
                        vol(s -> s.ircPingVolume, (s, v) -> s.ircPingVolume = (float) v).when(s -> s.ircPingSound),
                        pitch(s -> s.ircPingPitch, (s, v) -> s.ircPingPitch = (float) v).when(s -> s.ircPingSound),
                        test("Test sound", IrcChat::playPingSound).when(s -> s.ircPingSound))))),
            new Group("Filtering", List.of(
                feat("Chat filters", "Hides chat lines that match your filters",
                    m(s -> s.chatFilters, (s, v) -> s.chatFilters = v),
                    sec(null,
                        tog("Hide blank lines", s -> s.chatFiltersHideBlank, (s, v) -> s.chatFiltersHideBlank = v),
                        info("Each filter is a regex for the whole message | Brackets need \\ like \\[NPC\\]")),
                    new Section("Filters", List.of(new Custom("filters")))),
                feat("Hide boss dialogue", "Hides boss lines in dungeons",
                    m(s -> s.hideBossDialogue, (s, v) -> s.hideBossDialogue = v)),
                feat("Compact tree messages", "Tree gifts keep only the rewards, bonus and mob lines | Sweep details become one line",
                    m(s -> s.compactTreeMessages, (s, v) -> s.compactTreeMessages = v))))
        );
    }

    private static long pestMs(String v) {
        long ms = TimeParseUtil.parseToMs(v, 1000L);
        return ms <= 86_400_000L ? ms : -1;
    }

    private static List<Group> misc(Nav nav) {
        return List.of(
            new Group("Garden", List.of(
                feat("Pest timer", "Title and sound before pests spawn",
                    m(s -> s.pestTimer, (s, v) -> s.pestTimer = v),
                    sec(null,
                        text("Spawn cooldown", s -> TimeParseUtil.formatShort(s.pestTimerCooldown * 1000L),
                            (s, v) -> { long ms = pestMs(v); if (ms > 0) s.pestTimerCooldown = (int) (ms / 1000); }, 64)
                            .valid(v -> pestMs(v) > 0).hint("2m 40s"),
                        text("Title before spawn", s -> TimeParseUtil.formatShort(s.pestTimerWarning * 1000L),
                            (s, v) -> { long ms = pestMs(v); if (ms > 0) s.pestTimerWarning = (int) (ms / 1000); }, 64)
                            .valid(v -> pestMs(v) > 0).hint("30s"),
                        text("Title text", s -> s.pestTimerText, (s, v) -> s.pestTimerText = v, 64),
                        info("<time> shows the countdown"),
                        col("Title color", s -> s.pestTimerColor, (s, v) -> s.pestTimerColor = v, false),
                        num("Title display time", 0.5, 10, 0.5, s -> s.pestTimerTime, (s, v) -> s.pestTimerTime = (float) v, 1, "s"),
                        test("Test title", PestTimer::testTitle),
                        move(nav, 16)),
                    sec("Sound",
                        tog("Play sound", s -> s.pestTimerSound, (s, v) -> s.pestTimerSound = v),
                        sound(s -> s.pestTimerSoundId, (s, v) -> s.pestTimerSoundId = v).when(s -> s.pestTimerSound),
                        vol(s -> s.pestTimerVolume, (s, v) -> s.pestTimerVolume = (float) v).when(s -> s.pestTimerSound),
                        pitch(s -> s.pestTimerPitch, (s, v) -> s.pestTimerPitch = (float) v).when(s -> s.pestTimerSound),
                        num("Play count", 1, 10, 1, s -> s.pestTimerRepeats, (s, v) -> s.pestTimerRepeats = (int) Math.round(v), 0, "x").when(s -> s.pestTimerSound),
                        num("Delay between plays", 0.1, 1.5, 0.1, s -> s.pestTimerRepeatDelay, (s, v) -> s.pestTimerRepeatDelay = (float) v, 1, "s").when(s -> s.pestTimerSound),
                        test("Test sound", PestTimer::playConfiguredSound).when(s -> s.pestTimerSound))),
                feat("Mouse lock", "Locks your view while farming",
                    m(s -> s.mouseLock, (s, v) -> s.mouseLock = v),
                    sec(null,
                        tog("Show indicator", s -> s.mouseLockIndicator, (s, v) -> s.mouseLockIndicator = v),
                        col("Indicator color", s -> s.mouseLockColor, (s, v) -> s.mouseLockColor = v, false).when(s -> s.mouseLockIndicator),
                        move(nav, 17).when(s -> s.mouseLockIndicator))),
                feat("Composter tracker", "Tracks composter fuel and matter | Near the composter, shows what it needs and a key to get it from your sacks",
                    m(s -> s.composterTracker, (s, v) -> s.composterTracker = v),
                    sec(null,
                        new Key("Refill key", s -> s.composterRefillKey, (s, v) -> s.composterRefillKey = v),
                        tog("Reminder", s -> s.composterReminder, (s, v) -> s.composterReminder = v),
                        text("Reminder interval", s -> s.composterReminderInterval, (s, v) -> s.composterReminderInterval = v, 32)
                            .valid(v -> TimeParseUtil.parseToMs(v) > 0).hint("5m").when(s -> s.composterReminder),
                        tog("Login reminder", s -> s.composterLoginReminder, (s, v) -> s.composterLoginReminder = v))))),
            new Group("Media", List.of(
                feat("Notch", "A MacBook style notch with your song, clock and stats",
                    m(s -> s.nowPlaying, (s, v) -> s.nowPlaying = v),
                    sec("Song",
                        tog("Album art", s -> s.notchArt, (s, v) -> s.notchArt = v),
                        tog("Title", s -> s.notchTitle, (s, v) -> s.notchTitle = v),
                        tog("Music wave", s -> s.notchWave, (s, v) -> s.notchWave = v),
                        tog("Explicit filter", s -> s.notchCensor, (s, v) -> s.notchCensor = v),
                        info("Spotify on Windows | The explicit filter stars out swear words in titles, artists and lyrics")),
                    sec("Lyrics",
                        tog("Lyrics", s -> s.notchLyrics, (s, v) -> s.notchLyrics = v),
                        num("Timing", -2, 2, 0.1, s -> s.notchLyricOffset, (s, v) -> s.notchLyricOffset = (float) v, 1, "s").when(s -> s.notchLyrics),
                        info("From lrclib.net | Raise the timing if lines are late")),
                    sec("Info",
                        tog("Clock", s -> s.notchClock, (s, v) -> s.notchClock = v),
                        tog("24 hour", s -> s.notch24h, (s, v) -> s.notch24h = v).when(s -> s.notchClock),
                        tog("Date", s -> s.notchDate, (s, v) -> s.notchDate = v),
                        tog("FPS", s -> s.notchFps, (s, v) -> s.notchFps = v),
                        tog("TPS", s -> s.notchTps, (s, v) -> s.notchTps = v),
                        tog("Ping", s -> s.notchPing, (s, v) -> s.notchPing = v),
                        info("The date shows when nothing is playing | TPS and ping need a server")),
                    sec("Player",
                        tog("Open on hover", s -> s.notchExpand, (s, v) -> s.notchExpand = v),
                        tog("Volume slider", s -> s.notchVolSlider, (s, v) -> s.notchVolSlider = v).when(s -> s.notchExpand),
                        choice("Volume step", List.of("5%", "10%"), s -> s.notchVolStep, (s, i) -> s.notchVolStep = i),
                        tog("Keybind popups", s -> s.notchPopups, (s, v) -> s.notchPopups = v),
                        info("Hover it in chat or an inventory | Keybinds are in Controls, System22")),
                    sec("Look",
                        tog("Match the appearance", s -> s.notchTheme, (s, v) -> s.notchTheme = v),
                        tog("Custom colors", s -> s.notchCustomColors, (s, v) -> s.notchCustomColors = v),
                        col("Background", s -> s.notchBgColor, (s, v) -> s.notchBgColor = v, true).when(s -> s.notchCustomColors),
                        col("Text", s -> s.notchTextColor, (s, v) -> s.notchTextColor = v, false).when(s -> s.notchCustomColors),
                        tog("Accent from album art", s -> s.notchAlbumAccent, (s, v) -> s.notchAlbumAccent = v).when(s -> s.notchCustomColors),
                        col("Accent", s -> s.notchAccentColor, (s, v) -> s.notchAccentColor = v, false).when(s -> s.notchCustomColors && !s.notchAlbumAccent),
                        num("Scale", 0.5, 2, 0.5, s -> s.notchScale, (s, v) -> s.notchScale = (float) v, 1, "x"),
                        num("Corner radius", 0, 12, 0.5, s -> s.notchRadius, (s, v) -> s.notchRadius = (float) v, 1, ""),
                        num("Animation speed", 0.5, 2, 0.25, s -> s.notchAnimSpeed, (s, v) -> s.notchAnimSpeed = (float) v, 2, "x"),
                        choice("Boss bars", List.of("Move the notch", "Move the bar"), s -> s.notchBossMode, (s, i) -> s.notchBossMode = i),
                        tog("Hide while Tab is held", s -> s.notchTabHide, (s, v) -> s.notchTabHide = v),
                        tog("Hide the notch", s -> s.notchHidden, (s, v) -> s.notchHidden = v),
                        tog("Hide in chat", s -> s.notchHideChat, (s, v) -> s.notchHideChat = v),
                        tog("Hide in inventories", s -> s.notchHideInventory, (s, v) -> s.notchHideInventory = v),
                        tog("Hide on the pause screen", s -> s.notchHidePause, (s, v) -> s.notchHidePause = v),
                        info("Match the appearance uses your Mode and Window Glass | Custom colors replace it"),
                        move(nav, 25))))),
            new Group("Overlay", List.of(
                feat("Screen image", "Keeps an image from your images folder on your screen",
                    m(s -> s.screenImage, (s, v) -> s.screenImage = v),
                    sec(null,
                        imageChoice(s -> s.screenImageSelection, (s, v) -> s.screenImageSelection = v),
                        num("Image opacity", 0, 255, 5, s -> s.screenImageAlpha, (s, v) -> s.screenImageAlpha = (int) Math.round(v), 0, ""),
                        imagesFolder(),
                        move(nav, 19))),
                feat("Screen text", "Keeps a line of text on your screen",
                    m(s -> s.screenText, (s, v) -> s.screenText = v),
                    sec(null,
                        text("Text", s -> s.screenTextValue, (s, v) -> s.screenTextValue = v, 256).area().hint("&l&#90e0ef,&#2234a8Hello World"),
                        info("&0 to &9 and &a to &f for colors | &l bold | &o italic | &n underline | &m strikethrough | &r reset"),
                        info("&#90e0ef for a hex color | &#90e0ef,&#2234a8 blends the colors across the text"),
                        move(nav, 20))))),
            new Group("Social", List.of(
                feat("Cosmetic Name Changer", "Client side custom name and colors",
                    m(s -> s.cosmeticName, (s, v) -> { s.cosmeticName = v; CosmeticNameRegistry.invalidate(); }),
                    new Section(null, List.of(new Custom("cosmetic"))),
                    sec("Sharing",
                        tog("See names from other System22 users", s -> s.cosmeticNameGlobal, (s, v) -> { s.cosmeticNameGlobal = v; CosmeticNameRegistry.invalidate(); }),
                        tog("Share your name with other users", s -> s.cosmeticNameShare, (s, v) -> s.cosmeticNameShare = v)))))
        );
    }

    private static List<Group> performance() {
        return Stream.of(
            new Group("Dungeons", List.of(
                feat("Dungeon room culling", "Skips drawing dungeon rooms you can't see from where you stand",
                    m(s -> s.roomCulling, (s, v) -> { s.roomCulling = v; RoomCulling.markDirty(); }),
                    sec(null,
                        tog("Sightline culling", s -> s.roomCullingSightline, (s, v) -> { s.roomCullingSightline = v; RoomCulling.markDirty(); }),
                        info("Off draws every room your room connects to | On draws only rooms seen through doorways"),
                        info("Mobs with an outline or glow and your teammates are always drawn"))),
                feat("Teammate arrows", "Hides arrows other players shoot in dungeons",
                    m(s -> s.teammateArrows != 0, (s, v) -> s.teammateArrows = v ? Math.max(1, s.teammateArrows) : 0),
                    sec(null,
                        choice("Arrows", List.of("Hide other players' arrows", "Show only my arrows"), s -> Math.max(0, s.teammateArrows - 1), (s, i) -> s.teammateArrows = i + 1)
                            .when(s -> s.teammateArrows != 0),
                        tog("Show Archer arrows", s -> s.arrowsArcher, (s, v) -> s.arrowsArcher = v).when(s -> s.teammateArrows != 0),
                        tog("Show Berserk arrows", s -> s.arrowsBerserk, (s, v) -> s.arrowsBerserk = v).when(s -> s.teammateArrows != 0),
                        tog("Show Healer arrows", s -> s.arrowsHealer, (s, v) -> s.arrowsHealer = v).when(s -> s.teammateArrows != 0),
                        tog("Show Mage arrows", s -> s.arrowsMage, (s, v) -> s.arrowsMage = v).when(s -> s.teammateArrows != 0),
                        tog("Show Tank arrows", s -> s.arrowsTank, (s, v) -> s.arrowsTank = v).when(s -> s.teammateArrows != 0),
                        info("A teammate's arrows stay if their class is on").when(s -> s.teammateArrows != 0))))),
            new Group("Everywhere", List.of(
                feat("Idle armour stand skip", "Skips the client tick of invisible armour stands that aren't moving",
                    m(s -> s.idleStandSkip, (s, v) -> s.idleStandSkip = v)),
                feat("Far player detail", "Draws far away players without armour, held items, cape and score line",
                    m(s -> s.farPlayerDetail, (s, v) -> s.farPlayerDetail = v),
                    sec(null,
                        num("Full detail within", 4, 64, 1, s -> s.farPlayerDistance, (s, v) -> s.farPlayerDistance = (float) v, 0, " blocks"),
                        tog("Keep party members full detail", s -> s.farPlayerKeepParty, (s, v) -> s.farPlayerKeepParty = v),
                        info("Only real players | You, glowing players, NPCs and dungeon mobs stay in full"))),
                feat("Nametag range", "Stops drawing names past a set distance: NPCs, holograms and armour stand text",
                    m(s -> s.nametagRange, (s, v) -> s.nametagRange = v),
                    sec(null,
                        num("Names within", 8, 64, 1, s -> s.nametagRangeBlocks, (s, v) -> s.nametagRangeBlocks = (float) v, 0, " blocks"),
                        num("Player names within", 8, 64, 1, s -> s.nametagRangePlayers, (s, v) -> s.nametagRangePlayers = (float) v, 0, " blocks"),
                        info("Party, teammates, glowing and ESP mobs keep their names | Mods still read every name"))))),
            new Group("Testing", DevMode.isActive() ? List.of(
                feat("Performance readout", "Splits each frame into tick, world, GUI, present and limiter time",
                    m(s -> s.perfReadout, (s, v) -> s.perfReadout = v),
                    sec(null,
                        tog("CSV log", s -> s.perfReadoutCsv, (s, v) -> s.perfReadoutCsv = v),
                        info("One line per second in config/System22/perf")))) : List.of())
        ).filter(g -> !g.features().isEmpty()).toList();
    }

    private static List<Group> dev() {
        return List.of(
            new Group("Tools", DataStore.settings.legitSaved != null ? List.of() : List.of(
                feat("Prevent mining secrets", "Stops the dungeon breaker from breaking secret blocks",
                    m(s -> s.dungeonBreakerBlacklist, (s, v) -> s.dungeonBreakerBlacklist = v)),
                feat("Trapper mob ESP", "Highlights the trapper animal through walls",
                    m(s -> s.trapperEsp, (s, v) -> s.trapperEsp = v),
                    sec("Animal in render distance",
                        col("Box", s -> s.trapperBoxColor, (s, v) -> s.trapperBoxColor = v, true),
                        col("Line", s -> s.trapperLineColor, (s, v) -> s.trapperLineColor = v, true)),
                    sec("Last seen spot",
                        col("Box", s -> s.trapperLastBoxColor, (s, v) -> s.trapperLastBoxColor = v, true),
                        col("Line", s -> s.trapperLastLineColor, (s, v) -> s.trapperLastLineColor = v, true))),
                feat("Sparkling ESP", "Box, line and an alert on a Sparkling critter in the Safari",
                    m(s -> s.shinySafariEsp, (s, v) -> s.shinySafariEsp = v),
                    sec(null,
                        tog("Show line", s -> s.shinySafariLine, (s, v) -> s.shinySafariLine = v),
                        col("Box", s -> s.shinySafariBoxColor, (s, v) -> s.shinySafariBoxColor = v, true),
                        col("Line", s -> s.shinySafariLineColor, (s, v) -> s.shinySafariLineColor = v, true).when(s -> s.shinySafariLine))),
                feat("Pest ESP", "Draws a line and a box on Garden pests through walls",
                    m(s -> s.pestEsp, (s, v) -> s.pestEsp = v),
                    sec(null,
                        tog("Show line", s -> s.pestShowLine, (s, v) -> s.pestShowLine = v),
                        tog("Show box", s -> s.pestShowBox, (s, v) -> s.pestShowBox = v)),
                    sec("Nearest pest",
                        col("Box", s -> s.pestNearBoxColor, (s, v) -> s.pestNearBoxColor = v, true),
                        col("Line", s -> s.pestNearLineColor, (s, v) -> s.pestNearLineColor = v, true)),
                    sec("Other pests",
                        col("Box", s -> s.pestBoxColor, (s, v) -> s.pestBoxColor = v, true),
                        col("Line", s -> s.pestLineColor, (s, v) -> s.pestLineColor = v, true)),
                    sec(null,
                        num("Line width", 0.5, 5, 0.5, s -> s.pestLineWidth, (s, v) -> s.pestLineWidth = (float) v, 1, "px"))),
                feat("Custom ESP", "Draws a box or an outline, and a line, through walls on the bestiary mobs you pick",
                    m(s -> s.customEsp, (s, v) -> s.customEsp = v),
                    sec(null,
                        choice("Render type", List.of("Outline", "Box", "Box Outline", "Filled Outline"), s -> s.customEspRenderType >= 0 && s.customEspRenderType <= 3 ? s.customEspRenderType : 0, (s, i) -> s.customEspRenderType = i),
                        tog("Show line", s -> s.customEspShowLine, (s, v) -> s.customEspShowLine = v),
                        new Num("Max mobs", 1, 21, 1, s -> Math.min(s.customEspMaxMobs, 21), (s, v) -> s.customEspMaxMobs = (int) Math.round(v), v -> v > 20 ? "All" : String.valueOf(Math.round(v))),
                        new Num("Max lines", 1, 21, 1, s -> Math.min(s.customEspMaxLines, 21), (s, v) -> s.customEspMaxLines = (int) Math.round(v), v -> v > 20 ? "All" : String.valueOf(Math.round(v)))),
                    sec("Nearest mob",
                        col("Box", s -> s.customEspNearBoxColor, (s, v) -> s.customEspNearBoxColor = v, true).when(s -> s.customEspRenderType == 1 || s.customEspRenderType == 3),
                        col("Outline", s -> s.customEspNearOutlineColor, (s, v) -> s.customEspNearOutlineColor = v, false).when(s -> s.customEspRenderType != 1),
                        col("Line", s -> s.customEspNearLineColor, (s, v) -> s.customEspNearLineColor = v, true)),
                    sec("Other mobs",
                        col("Box", s -> s.customEspBoxColor, (s, v) -> s.customEspBoxColor = v, true).when(s -> s.customEspRenderType == 1 || s.customEspRenderType == 3),
                        col("Outline", s -> s.customEspOutlineColor, (s, v) -> s.customEspOutlineColor = v, false).when(s -> s.customEspRenderType != 1),
                        col("Line", s -> s.customEspLineColor, (s, v) -> s.customEspLineColor = v, true)),
                    new Section(null, List.of(new Custom("customEsp")))))),
            new Group("Stream", List.of(streamChat()))
        );
    }

    private static Feature streamChat() {
        StreamChatConfig c = StreamChatConfig.get();
        Runnable save = StreamChatConfig::save;
        return feat("Stream chat", "Shows your Twitch or YouTube chat in game",
            m(s -> StreamChatConfig.get().enabled, (s, v) -> { StreamChatConfig.get().enabled = v; StreamChat.reload(); }).noReset(),
            sec("Twitch",
                tog("Read Twitch chat", s -> StreamChatConfig.get().twitchEnabled, (s, v) -> { StreamChatConfig.get().twitchEnabled = v; save.run(); }).noReset(),
                text("Channel", s -> StreamChatConfig.get().twitchChannel, (s, v) -> { StreamChatConfig.get().twitchChannel = v.trim(); save.run(); }, 120)
                    .noReset().when(s -> StreamChatConfig.get().twitchEnabled)),
            sec("YouTube",
                tog("Read YouTube chat", s -> StreamChatConfig.get().youtubeEnabled, (s, v) -> { StreamChatConfig.get().youtubeEnabled = v; save.run(); }).noReset(),
                text("Video or channel", s -> StreamChatConfig.get().youtubeVideo, (s, v) -> { StreamChatConfig.get().youtubeVideo = v.trim(); save.run(); }, 120)
                    .hint("Video id, watch link, /live link or @handle").noReset().when(s -> StreamChatConfig.get().youtubeEnabled)),
            sec("Emotes",
                tog("Show emotes", s -> StreamChatConfig.get().showEmotes, (s, v) -> { StreamChatConfig.get().showEmotes = v; save.run(); }).noReset(),
                tog("Animate", s -> StreamChatConfig.get().animateEmotes, (s, v) -> { StreamChatConfig.get().animateEmotes = v; save.run(); }).noReset().when(s -> StreamChatConfig.get().showEmotes),
                num("Emote size", 0.6, 2.5, 0.05, s -> StreamChatConfig.get().emoteScale, (s, v) -> { StreamChatConfig.get().emoteScale = (float) v; save.run(); }, 2, "x")
                    .noReset().when(s -> StreamChatConfig.get().showEmotes)),
            sec("Chat line",
                tog("Platform tag", s -> StreamChatConfig.get().showPrefix, (s, v) -> { StreamChatConfig.get().showPrefix = v; save.run(); }).noReset(),
                tog("Hide ! commands", s -> StreamChatConfig.get().hideCommands, (s, v) -> { StreamChatConfig.get().hideCommands = v; save.run(); }).noReset(),
                tog("Filter swearing", s -> StreamChatConfig.get().filterProfanity, (s, v) -> { StreamChatConfig.get().filterProfanity = v; save.run(); }).noReset(),
                info("Slurs are always removed, filter or not"),
                num("Lines per second", 1, 40, 1, s -> StreamChatConfig.get().rateLimitPerSecond, (s, v) -> { StreamChatConfig.get().rateLimitPerSecond = (int) Math.round(v); save.run(); }, 0, "")
                    .noReset()),
            sec("Connection",
                new Button("Chat", () -> StreamChat.isRunning() ? "Disconnect" : "Connect",
                    () -> { StreamChatConfig.save(); if (StreamChat.isRunning()) StreamChat.stop(); else StreamChat.start(); }),
                new Info(() -> net.minecraft.ChatFormatting.stripFormatting(StreamChat.statusLine()), s -> false)));
    }
}
