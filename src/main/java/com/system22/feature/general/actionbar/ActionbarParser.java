package com.system22.feature.general.actionbar;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import com.system22.util.ChatUtil;
import com.system22.util.GuiUtil;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

import java.util.List;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

public class ActionbarParser {

    private static final Pattern SPLIT = Pattern.compile("\\s{2,}");
    private static final String  PAD   = "     ";
    private static final String  PAD_TIGHT = "  ";
    private static final Set<String> TIGHT_PAD_IDS = Set.of("termLaser", "armorStacks");

    private static final Pattern SKILL_XP =
        Pattern.compile("\\+[\\d.,]+ [A-Za-z][A-Za-z ]*\\([\\d.,]+(?:/[\\d.,]+)?%?\\)");

    private static final String G_HEALTH    = "\uE010";
    private static final String G_DEFENSE   = "\uE008";
    private static final String G_TRUE_DEF  = "\uE027";
    private static final String G_MANA      = "\uE003";
    private static final String G_OVERFLOW  = "\uE017";
    private static final String G_VITALITY  = "\uE028";

    private static final String PUA_KEYS   = G_HEALTH + G_DEFENSE + G_TRUE_DEF + G_MANA + G_OVERFLOW + G_VITALITY;
    private static final String PUA_LEGACY = "❤❈❂✎ʬ♨";

    private static String deglyph(String str) {
        StringBuilder sb = null;
        for (int i = 0; i < str.length(); i++) {
            int k = PUA_KEYS.indexOf(str.charAt(i));
            if (k < 0) continue;
            if (sb == null) sb = new StringBuilder(str);
            sb.setCharAt(i, PUA_LEGACY.charAt(k));
        }
        return sb == null ? str : sb.toString();
    }

    public static class Stat {
        public final String id;
        public final String label;
        public final String editText;
        final String         startsWith;
        final String         endsWith;
        final List<String>   endsWithL;
        final Pattern        regex;
        final BooleanSupplier hideGet;
        final Consumer<Boolean> hideSet;
        final BooleanSupplier customGet;
        final Consumer<Boolean> customSet;
        final UnaryOperator<String> hudTransform;

        public long   lastSeen  = 0L;
        public String lastValue = "";

        Stat(String id, String label, String editText,
             String startsWith, String endsWith, List<String> endsWithL,
             BooleanSupplier hideGet, Consumer<Boolean> hideSet,
             BooleanSupplier customGet, Consumer<Boolean> customSet,
             UnaryOperator<String> hudTransform) {
            this(id, label, editText, startsWith, endsWith, endsWithL, null,
                 hideGet, hideSet, customGet, customSet, hudTransform);
        }

        Stat(String id, String label, String editText,
             String startsWith, String endsWith, List<String> endsWithL, Pattern regex,
             BooleanSupplier hideGet, Consumer<Boolean> hideSet,
             BooleanSupplier customGet, Consumer<Boolean> customSet,
             UnaryOperator<String> hudTransform) {
            this.id = id; this.label = label; this.editText = editText;
            this.startsWith = startsWith; this.endsWith = endsWith; this.endsWithL = endsWithL;
            this.regex = regex;
            this.hideGet = hideGet; this.hideSet = hideSet;
            this.customGet = customGet; this.customSet = customSet;
            this.hudTransform = hudTransform == null ? UnaryOperator.identity() : hudTransform;
        }

        public boolean isHide()   { return hideGet.getAsBoolean(); }
        public boolean isCustom() { return customGet.getAsBoolean(); }
        public void setHide(boolean v)   { hideSet.accept(v); }
        public void setCustom(boolean v) { customSet.accept(v); }

        boolean matches(String s) {
            if (regex != null) return regex.matcher(ChatUtil.stripColor(s)).matches();
            boolean okEnd = true;
            if (endsWith != null) {
                okEnd = s.endsWith(endsWith);
            } else if (endsWithL != null) {
                okEnd = false;
                for (String suffix : endsWithL) {
                    if (s.endsWith(suffix)) { okEnd = true; break; }
                }
            }
            boolean okStart = (startsWith == null) || s.startsWith(startsWith);
            return okEnd && okStart;
        }

        private String hudSource;
        private String hudText = "";

        String hudText() {
            String value = lastValue;
            if (!value.equals(hudSource)) {
                hudSource = value;
                hudText = deglyph(hudTransform.apply(value));
            }
            return hudText;
        }
    }

    public static final List<Stat> STATS;
    static {
        STATS = List.of(
            new Stat("health", "Health", "§c16,460/13,607❤",
                null, null, List.of(G_HEALTH, "❤"),
                () -> DataStore.settings.abHideHealth,       v -> DataStore.settings.abHideHealth = v,
                () -> DataStore.settings.abCustomHealth,     v -> DataStore.settings.abCustomHealth = v, null),
            new Stat("defense", "Defense", "§a7,952§a❈ Defense",
                null, null, List.of(G_DEFENSE + " Defense", "❈ Defense", G_DEFENSE),
                () -> DataStore.settings.abHideDefense,      v -> DataStore.settings.abHideDefense = v,
                () -> DataStore.settings.abCustomDefense,    v -> DataStore.settings.abCustomDefense = v,
                str -> strip(str, " Defense")),
            new Stat("trueDefense", "True Defense", "§f69§f❂ True Defense",
                null, null, List.of(G_TRUE_DEF + " True Defense", "❂ True Defense", G_TRUE_DEF),
                () -> DataStore.settings.abHideTrueDefense,  v -> DataStore.settings.abHideTrueDefense = v,
                () -> DataStore.settings.abCustomTrueDefense,v -> DataStore.settings.abCustomTrueDefense = v,
                str -> strip(str, " True Defense")),
            new Stat("mana", "Mana", "§b469/1,154✎ §3600ʬ",
                null, null, List.of(G_MANA, "✎", G_OVERFLOW, "ʬ", " Mana"),
                () -> DataStore.settings.abHideMana,         v -> DataStore.settings.abHideMana = v,
                () -> DataStore.settings.abCustomMana,       v -> DataStore.settings.abCustomMana = v,
                str -> strip(str, " Mana")),
            new Stat("vitality", "Vitality", "§4100/100♨",
                null, null, List.of(G_VITALITY, "♨", " Vitality"),
                () -> DataStore.settings.abHideVitality,     v -> DataStore.settings.abHideVitality = v,
                () -> DataStore.settings.abCustomVitality,   v -> DataStore.settings.abCustomVitality = v,
                str -> strip(str, " Vitality")),
            new Stat("manaUse", "Mana Use", "§b-18 Mana (§6Instant Transmission§b)",
                "§b", ")", null,
                () -> DataStore.settings.abHideManaUse,      v -> DataStore.settings.abHideManaUse = v,
                () -> DataStore.settings.abCustomManaUse,    v -> DataStore.settings.abCustomManaUse = v, null),
            new Stat("skillXp", "Skill XP", "§3+163.7 Combat (141,560,940/0)",
                null, null, null, SKILL_XP,
                () -> DataStore.settings.abHideSkillXp,      v -> DataStore.settings.abHideSkillXp = v,
                () -> DataStore.settings.abCustomSkillXp,    v -> DataStore.settings.abCustomSkillXp = v, null),
            new Stat("termLaser", "Term Laser", "§a§lT3!",
                null, null, List.of("T1", "T2", "T3!"),
                () -> DataStore.settings.abHideTermLaser,    v -> DataStore.settings.abHideTermLaser = v,
                () -> DataStore.settings.abCustomTermLaser,  v -> DataStore.settings.abCustomTermLaser = v,
                str -> switch (str) {
                    case "T1", "T2" -> "§6" + str;
                    case "T3!"      -> "§a§l" + str;
                    default         -> str;
                }),
            new Stat("armorStacks", "Armor Stacks", "§610ᝐ",
                null, null, List.of("ᝐ", "⁑", "⚶", "Ѫ", "҉"),
                () -> DataStore.settings.abHideArmorStacks,  v -> DataStore.settings.abHideArmorStacks = v,
                () -> DataStore.settings.abCustomArmorStacks,v -> DataStore.settings.abCustomArmorStacks = v, null),
            new Stat("ragAxe", "Rag Axe Timer", "§a§lCASTING IN 3s",
                null, null, List.of("CASTING IN 3s", "CASTING IN 2s", "CASTING IN 1s", "CASTING", "CANCELLED"),
                () -> DataStore.settings.abHideRagAxe,       v -> DataStore.settings.abHideRagAxe = v,
                () -> DataStore.settings.abCustomRagAxe,     v -> DataStore.settings.abCustomRagAxe = v,
                str -> str.endsWith("CANCELLED") ? str : "§a" + str),
            new Stat("bits", "Bits Gained", "§b+150 Bits from Cookie Buff!",
                null, " Bits from Cookie Buff!", null,
                () -> DataStore.settings.abHideBits,         v -> DataStore.settings.abHideBits = v,
                () -> DataStore.settings.abCustomBits,       v -> DataStore.settings.abCustomBits = v, null),
            new Stat("secrets", "Secrets", "§70§f/§a4 Secrets",
                null, " Secrets", null,
                () -> DataStore.settings.abHideSecrets,      v -> DataStore.settings.abHideSecrets = v,
                () -> false,                v -> { },
                str -> str.substring(0, Math.max(0, str.length() - " Secrets".length())))
        );
    }

    private static String strip(String str, String suffix) {
        return str.endsWith(suffix) ? str.substring(0, str.length() - suffix.length()) : str;
    }

    public static Component parse(Component msg, String text) {
        if (!DataStore.settings.actionbarParser || msg == null) return msg;
        String str = text;
        if (str.isEmpty()) return msg;

        String[] pieces = SPLIT.split(str);
        long now = System.currentTimeMillis();

        boolean overridden = false;
        boolean mana = false;
        String odd = null;
        StringBuilder out = new StringBuilder();
        for (String piece : pieces) {
            if (piece.isEmpty()) continue;
            String clean = piece;
            while (clean.length() >= 2 && clean.charAt(clean.length() - 2) == '§') clean = clean.substring(0, clean.length() - 2);

            Stat match = find(clean);
            int cut = match == null ? lastStatIcon(clean) + 1 : 0;
            String tail = "";
            if (cut > 0 && (match = find(clean.substring(0, cut))) != null) {
                tail = piece.substring(cut);
                clean = clean.substring(0, cut);
            }

            if (match == null) {
                if (odd == null && cut > 0) odd = clean;
                if (out.length() > 0) out.append(PAD);
                out.append(piece);
                continue;
            }

            match.lastSeen  = now;
            match.lastValue = clean;
            if (match.id.equals("mana")) mana = true;

            if (match.isHide()) {
                overridden = true;
                if (!ChatUtil.stripColor(tail).isBlank()) {
                    if (out.length() > 0) out.append(PAD);
                    out.append(tail);
                }
            } else {
                if (out.length() > 0) out.append(TIGHT_PAD_IDS.contains(match.id) ? PAD_TIGHT : PAD);
                out.append(piece);
            }
        }

        if (odd != null && mana) ErrorReport.alert("E1513", "Action Bar", "piece has a stat icon but matched no stat: " + odd);
        return overridden ? Component.literal(out.toString()) : msg;
    }

    private static Stat find(String s) {
        for (Stat st : STATS) {
            if (st.matches(s)) return st;
        }
        return null;
    }

    private static int lastStatIcon(String s) {
        for (int i = s.length() - 1; i >= 0; i--) {
            char c = s.charAt(i);
            if (PUA_KEYS.indexOf(c) >= 0 || PUA_LEGACY.indexOf(c) >= 0) return i;
        }
        return -1;
    }

    public static void register() {
        HudElementRegistry.attachElementBefore(VanillaHudElements.SLEEP, Identifier.fromNamespaceAndPath("system22", "actionbar_parser"), ErrorReport.hud("E764", "Action Bar HUD", (g, delta) -> {
            if (!DataStore.settings.actionbarParser) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.gui.hud.isHidden() || mc.player == null) return;
            long now = System.currentTimeMillis();
            for (Stat st : STATS) {
                if (!st.isCustom()) continue;
                if (now - st.lastSeen > 1500L) continue;
                drawStat(g, mc, st, st.hudText());
            }
        }));
    }

    public static void renderForEdit(GuiGraphicsExtractor g, Minecraft mc, Stat st) {
        drawStat(g, mc, st, deglyph(st.hudTransform.apply(st.editText)));
    }

    private static void drawStat(GuiGraphicsExtractor g, Minecraft mc, Stat st, String text) {
        DataStore.HudPos pos = DataStore.getActionbarPos(st.id);
        GuiUtil.drawScaled(g, mc, text, pos.x, pos.y, pos.scale, 0xFFFFFFFF, true);
    }

    public static int previewWidth(Minecraft mc, Stat st) {
        return mc.font.width(deglyph(st.hudTransform.apply(st.editText)));
    }
}
