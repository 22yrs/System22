package com.system22.feature.dungeon.croesus;

import com.google.common.collect.ImmutableMultimap;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import com.mojang.authlib.properties.PropertyMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.item.MissingItemModel;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.item.component.ResolvableProfile;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class CroesusIcons {

    private CroesusIcons() {}

    public record Look(String tier, String material, int damage, String texture, Identifier model, int color, boolean glow) {}

    private static final String[] COLORS = {
            "white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"};
    private static final String[] DYES = {
            "ink_sac", "red_dye", "green_dye", "cocoa_beans", "lapis_lazuli", "purple_dye", "cyan_dye", "light_gray_dye",
            "gray_dye", "pink_dye", "lime_dye", "yellow_dye", "light_blue_dye", "magenta_dye", "orange_dye", "bone_meal"};
    private static final String[] HEADS = {
            "skeleton_skull", "wither_skeleton_skull", "zombie_head", "player_head", "creeper_head", "dragon_head"};

    private static final Map<String, String> RENAMED = Map.ofEntries(
            Map.entry("EMPTY_MAP", "map"),
            Map.entry("RAW_FISH", "cod"),
            Map.entry("COOKED_FISH", "cooked_cod"),
            Map.entry("CARROT_STICK", "carrot_on_a_stick"),
            Map.entry("CARROT_ITEM", "carrot"),
            Map.entry("POTATO_ITEM", "potato"),
            Map.entry("RED_ROSE", "poppy"),
            Map.entry("YELLOW_FLOWER", "dandelion"),
            Map.entry("DOUBLE_PLANT", "sunflower"),
            Map.entry("LOG", "oak_log"),
            Map.entry("WOOD", "oak_planks"),
            Map.entry("LEAVES", "oak_leaves"),
            Map.entry("SAPLING", "oak_sapling"),
            Map.entry("STEP", "smooth_stone_slab"),
            Map.entry("EXP_BOTTLE", "experience_bottle"),
            Map.entry("FIREWORK", "firework_rocket"),
            Map.entry("FIREWORK_CHARGE", "firework_star"),
            Map.entry("FIREBALL", "fire_charge"),
            Map.entry("MONSTER_EGG", "zombie_spawn_egg"),
            Map.entry("SNOW_BALL", "snowball"),
            Map.entry("WATCH", "clock"),
            Map.entry("SULPHUR", "gunpowder"),
            Map.entry("WEB", "cobweb"),
            Map.entry("SEEDS", "wheat_seeds"),
            Map.entry("NETHER_STALK", "nether_wart"),
            Map.entry("BOOK_AND_QUILL", "writable_book"),
            Map.entry("RAW_BEEF", "beef"),
            Map.entry("PORK", "porkchop"),
            Map.entry("SKULL", "skeleton_skull"),
            Map.entry("GOLD_RECORD", "music_disc_13"),
            Map.entry("GREEN_RECORD", "music_disc_cat"),
            Map.entry("RECORD_3", "music_disc_blocks"),
            Map.entry("RECORD_4", "music_disc_chirp"),
            Map.entry("RECORD_5", "music_disc_far"),
            Map.entry("RECORD_6", "music_disc_mall"),
            Map.entry("RECORD_7", "music_disc_mellohi"),
            Map.entry("RECORD_8", "music_disc_stal"),
            Map.entry("RECORD_9", "music_disc_strad"),
            Map.entry("RECORD_10", "music_disc_ward"),
            Map.entry("RECORD_11", "music_disc_11"),
            Map.entry("RECORD_12", "music_disc_wait"));

    private static final Map<String, String> TEXTURES = Map.ofEntries(
            Map.entry("Wither Essence", "c4db4adfa9bf48ff5d41707ae34ea78bd2371659fcd8cd8934749af4cce9b"),
            Map.entry("Undead Essence", "71d7c816fc8c636d7f50a93a0ba7aaeff06c96a561645e9eb1bef391655c531"),
            Map.entry("Necron Dye", "3770f6ccaf8861da3c8812825afaec5a95c5f336f728a26f135a2594b4875402"),
            Map.entry("Livid Dye", "88b0214189b5af8e735c9d22ebcbf6e297a650e87ee53a9270fd724c7b328ffa"),
            Map.entry("Power Dragon Shard", "28ea6980418efc7ab98d28a1a371213e68e7ce786e6661315aee29b589b43fee"),
            Map.entry("Apex Dragon Shard", "1e4be873e7c2eb2f106cea349b5fa64b814f819a9372781074fb5091c46deaec"),
            Map.entry("Thorn Shard", "8b6a72138d69fbbd2fea3fa251cabd87152e4f1c97e5f986bf685571db3cc0"),
            Map.entry("Scarf Shard", "7de7bbbdf22bfe17980d4e20687e386f11d59ee1db6f8b4762391b79a5ac532d"),
            Map.entry("Warped Stone", "54d48ac7e65b91467904f2f4d154556776ffa9cd2d526b12a0499bb59cc656c7"),
            Map.entry("Wither Blood", "bf5d20e0600174dcbab7745d944832fb2063c2bd1490c6505901b28bfaacd8e5"),
            Map.entry("Precursor Gear", "1ff107e20e95f5f6ab61ae73dc42523a112fc458c333a114812b313a2b8dd8a7"),
            Map.entry("Dark Orb", "97c4036f80bf3609180c7c4a9568853fd815f154ad8438b92f3851019835b070"),
            Map.entry("Crimson Essence", "67c41930f8ff0f2b0430e169ae5f38e984df1244215705c6f173862844543e9d"),
            Map.entry("Kraken Shard", "1f0239fb498e5907ede12ab32629ee95f0064574a9ffdff9fc3a1c8e2ec17587"),
            Map.entry("Hellwisp Shard", "199c3470ba4317913717ab36b626aec0b563266e28b3a517d71e9a0af0c90f96"));

    private static final Map<String, ItemStack> CACHE = new HashMap<>();
    private static Map<String, Look> seen;

    public static ItemStack icon(String name) {
        Map<String, Look> looks = CroesusPrices.looks();
        if (looks != seen) {
            CACHE.clear();
            seen = looks;
        }
        return CACHE.computeIfAbsent(name, CroesusIcons::build);
    }

    public static String texture(String value) {
        try {
            String json = new String(Base64.getMimeDecoder().decode(value), StandardCharsets.UTF_8);
            int i = json.indexOf("texture/");
            if (i < 0) return null;
            int s = i + 8, e = s;
            while (e < json.length() && Character.digit(json.charAt(e), 16) >= 0) e++;
            return e > s ? json.substring(s, e) : null;
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static ItemStack build(String name) {
        if (name.startsWith("Enchanted Book")) return glint(new ItemStack(Items.ENCHANTED_BOOK));
        String hash = TEXTURES.get(name);
        if (hash != null) return head(hash);
        if (name.equals("Wither Shard") || name.equals("Wither Catalyst")) return new ItemStack(Items.WITHER_SKELETON_SKULL);
        Look l = CroesusPrices.look(name);
        if (l == null) return ItemStack.EMPTY;
        ItemStack s = l.texture() != null ? head(l.texture()) : stack(l.material(), l.damage());
        if (s.isEmpty()) return s;
        if (l.model() != null && !(Minecraft.getInstance().getModelManager().getItemModel(l.model()) instanceof MissingItemModel)) s.set(DataComponents.ITEM_MODEL, l.model());
        if (l.color() >= 0) s.set(DataComponents.DYED_COLOR, new DyedItemColor(l.color()));
        return l.glow() ? glint(s) : s;
    }

    private static ItemStack glint(ItemStack s) {
        s.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        return s;
    }

    public static ItemStack head(String hash) {
        String json = "{\"textures\":{\"SKIN\":{\"url\":\"http://textures.minecraft.net/texture/" + hash + "\"}}}";
        String value = Base64.getEncoder().encodeToString(json.getBytes(StandardCharsets.UTF_8));
        PropertyMap props = new PropertyMap(ImmutableMultimap.of("textures", new Property("textures", value)));
        UUID id = UUID.nameUUIDFromBytes(hash.getBytes(StandardCharsets.UTF_8));
        ItemStack s = new ItemStack(Items.PLAYER_HEAD);
        s.set(DataComponents.PROFILE, ResolvableProfile.createResolved(new GameProfile(id, "", props)));
        return s;
    }

    public static ItemStack stack(String material, int damage) {
        String id = switch (material) {
            case "SKULL_ITEM"         -> pick(HEADS, damage);
            case "INK_SACK"           -> pick(DYES, damage);
            case "WOOL"               -> pick(COLORS, damage) + "_wool";
            case "CARPET"             -> pick(COLORS, damage) + "_carpet";
            case "STAINED_CLAY"       -> pick(COLORS, damage) + "_terracotta";
            case "STAINED_GLASS"      -> pick(COLORS, damage) + "_stained_glass";
            case "STAINED_GLASS_PANE" -> pick(COLORS, damage) + "_stained_glass_pane";
            default                   -> RENAMED.getOrDefault(material, legacy(material));
        };
        Identifier key = Identifier.tryParse(id);
        if (key == null) return ItemStack.EMPTY;
        return BuiltInRegistries.ITEM.getOptional(key).map(ItemStack::new).orElse(ItemStack.EMPTY);
    }

    private static String pick(String[] values, int i) {
        return values[i >= 0 && i < values.length ? i : 0];
    }

    private static String legacy(String material) {
        String s = material.toLowerCase(Locale.ROOT);
        if (s.startsWith("gold_") && !s.equals("gold_ingot") && !s.equals("gold_nugget")
                && !s.equals("gold_block") && !s.equals("gold_ore")) s = "golden_" + s.substring(5);
        else if (s.startsWith("wood_")) s = "wooden_" + s.substring(5);
        return s.endsWith("_spade") ? s.substring(0, s.length() - 6) + "_shovel" : s;
    }
}
