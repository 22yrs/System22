// credit to devonian (https://github.com/Synnerz/Devonian) for the actionbar parsing approach
package com.system22.feature.general.actionbar;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

public class ActionbarParser {

    private static final Pattern SPLIT = Pattern.compile("\\s{2,}");
    private static final String  PAD   = "     ";
    // Trailing format-code junk Hypixel sometimes leaves on the end of stat chunks.
    private static final String[] CRINGE = { "§r", "§a§l", "§6" };

    public static class Stat {
        public final String id;
        public final String label;
        public final String editText;
        final String         startsWith;
        final String         endsWith;
        final List<String>   endsWithL;
        final BooleanSupplier hideGet;
        final Consumer<Boolean> hideSet;
        final BooleanSupplier customGet;
        final Consumer<Boolean> customSet;
        final UnaryOperator<String> hudTransform;

        public volatile long   lastSeen  = 0L;
        public volatile String lastValue = "";

        Stat(String id, String label, String editText,
             String startsWith, String endsWith, List<String> endsWithL,
             BooleanSupplier hideGet, Consumer<Boolean> hideSet,
             BooleanSupplier customGet, Consumer<Boolean> customSet,
             UnaryOperator<String> hudTransform) {
            this.id = id; this.label = label; this.editText = editText;
            this.startsWith = startsWith; this.endsWith = endsWith; this.endsWithL = endsWithL;
            this.hideGet = hideGet; this.hideSet = hideSet;
            this.customGet = customGet; this.customSet = customSet;
            this.hudTransform = hudTransform == null ? UnaryOperator.identity() : hudTransform;
        }

        public boolean isHide()   { return hideGet.getAsBoolean(); }
        public boolean isCustom() { return customGet.getAsBoolean(); }
        public void setHide(boolean v)   { hideSet.accept(v); }
        public void setCustom(boolean v) { customSet.accept(v); }

        boolean matches(String s) {
            boolean okEnd = (endsWith != null) ? s.endsWith(endsWith)
                          : (endsWithL != null) ? endsWithL.stream().anyMatch(s::endsWith)
                          : true;
            boolean okStart = (startsWith == null) || s.startsWith(startsWith);
            return okEnd && okStart;
        }

        public String customText() {
            return hudTransform.apply(lastValue.isEmpty() ? editText : lastValue);
        }
    }

    public static final List<Stat> STATS;
    static {
        var s = DataStore.settings;
        STATS = List.of(
            new Stat("health", "Health", "§c16,460/13,607❤",
                null, null, List.of("❤", "▆", "▅", "▄", "▃", "▂", "▁"),
                () -> s.abHideHealth,       v -> s.abHideHealth = v,
                () -> s.abCustomHealth,     v -> s.abCustomHealth = v, null),
            new Stat("defense", "Defense", "§a7,952§a❈ Defense",
                null, "❈ Defense", null,
                () -> s.abHideDefense,      v -> s.abHideDefense = v,
                () -> s.abCustomDefense,    v -> s.abCustomDefense = v,
                str -> str.substring(0, Math.max(0, str.length() - " Defense".length()))),
            new Stat("trueDefense", "True Defense", "§f69§f❂ True Defense",
                null, "❈ True Defense", null,
                () -> s.abHideTrueDefense,  v -> s.abHideTrueDefense = v,
                () -> s.abCustomTrueDefense,v -> s.abCustomTrueDefense = v,
                str -> str.substring(0, Math.max(0, str.length() - " True Defense".length()))),
            new Stat("mana", "Mana", "§b469/1,154✎ §3600ʬ",
                null, null, List.of("✎", "ʬ", " Mana"),
                () -> s.abHideMana,         v -> s.abHideMana = v,
                () -> s.abCustomMana,       v -> s.abCustomMana = v,
                str -> str.endsWith(" Mana") ? str.substring(0, str.length() - " Mana".length()) : str),
            new Stat("manaUse", "Mana Use", "§b-18 Mana (§6Instant Transmission§b)",
                "§b", ")", null,
                () -> s.abHideManaUse,      v -> s.abHideManaUse = v,
                () -> s.abCustomManaUse,    v -> s.abCustomManaUse = v, null),
            new Stat("skillXp", "Skill XP", "§3+163.7 Combat (141,560,940/0)",
                "§3", ")", null,
                () -> s.abHideSkillXp,      v -> s.abHideSkillXp = v,
                () -> s.abCustomSkillXp,    v -> s.abCustomSkillXp = v, null),
            new Stat("secrets", "Secrets", "§70§f/§a4 Secrets",
                null, " Secrets", null,
                () -> s.abHideSecrets,      v -> s.abHideSecrets = v,
                () -> s.abCustomSecrets,    v -> s.abCustomSecrets = v,
                str -> str.substring(0, Math.max(0, str.length() - " Secrets".length()))),
            new Stat("termLaser", "Term Laser", "§a§lT3!",
                null, null, List.of("T1", "T2", "T3!"),
                () -> s.abHideTermLaser,    v -> s.abHideTermLaser = v,
                () -> s.abCustomTermLaser,  v -> s.abCustomTermLaser = v,
                str -> switch (str) {
                    case "T1", "T2" -> "§6" + str;
                    case "T3!"      -> "§a§l" + str;
                    default         -> str;
                }),
            new Stat("armorStacks", "Armor Stacks", "§610ᝐ",
                null, null, List.of("ᝐ", "⁑", "⚶", "Ѫ", "҉"),
                () -> s.abHideArmorStacks,  v -> s.abHideArmorStacks = v,
                () -> s.abCustomArmorStacks,v -> s.abCustomArmorStacks = v, null),
            new Stat("ragAxe", "Rag Axe Timer", "§a§lCASTING IN 3s",
                null, null, List.of("CASTING IN 3s", "CASTING IN 2s", "CASTING IN 1s", "CASTING", "CANCELLED"),
                () -> s.abHideRagAxe,       v -> s.abHideRagAxe = v,
                () -> s.abCustomRagAxe,     v -> s.abCustomRagAxe = v,
                str -> str.endsWith("CANCELLED") ? str : "§a" + str),
            new Stat("bits", "Bits Gained", "§b+150 Bits from Cookie Buff!",
                null, " Bits from Cookie Buff!", null,
                () -> s.abHideBits,         v -> s.abHideBits = v,
                () -> s.abCustomBits,       v -> s.abCustomBits = v, null)
        );
    }

    public static Stat byId(String id) {
        for (Stat st : STATS) if (st.id.equals(id)) return st;
        return null;
    }

    // ── Mixin entry ────────────────────────────────────────────────────────
    public static Component parse(Component msg) {
        if (!DataStore.settings.actionbarParser || msg == null) return msg;
        String str = msg.getString();
        if (str.isEmpty()) return msg;

        String[] pieces = SPLIT.split(str);
        long now = System.currentTimeMillis();

        boolean overridden = false;
        StringBuilder out = new StringBuilder();
        for (String piece : pieces) {
            String clean = piece;
            for (String c : CRINGE) {
                if (clean.endsWith(c)) { clean = clean.substring(0, clean.length() - c.length()); break; }
            }

            Stat match = null;
            for (Stat st : STATS) {
                if (st.matches(clean)) { match = st; break; }
            }

            if (match == null) {
                if (out.length() > 0) out.append(PAD);
                out.append(piece);
                continue;
            }

            match.lastSeen  = now;
            match.lastValue = clean;

            if (match.isHide()) {
                overridden = true;
            } else {
                if (out.length() > 0) out.append(PAD);
                out.append(piece);
            }
        }

        return overridden ? Component.literal(out.toString()) : msg;
    }

    // ── Render custom HUDs ────────────────────────────────────────────────
    @SuppressWarnings("deprecation")
    public static void register() {
        HudRenderCallback.EVENT.register((g, delta) -> {
            if (!DataStore.settings.actionbarParser) return;
            Minecraft mc = Minecraft.getInstance();
            if (mc.options.hideGui || mc.player == null) return;
            long now = System.currentTimeMillis();
            for (Stat st : STATS) {
                if (!st.isCustom()) continue;
                if (now - st.lastSeen > 1500L) continue; // hide if not refreshed recently
                drawStat(g, mc, st, st.hudTransform.apply(st.lastValue));
            }
        });
    }

    public static void renderForEdit(GuiGraphics g, Minecraft mc, Stat st) {
        drawStat(g, mc, st, st.hudTransform.apply(st.editText));
    }

    private static void drawStat(GuiGraphics g, Minecraft mc, Stat st, String text) {
        float[] pos = DataStore.getActionbarPos(st.id);
        float s = Math.max(0.5f, Math.min(3.0f, pos[2]));
        float w = mc.font.width(text);
        var pose = g.pose();
        pose.pushMatrix();
        pose.translate(pos[0], pos[1]);
        pose.scale(s, s);
        g.drawString(mc.font, text, -(int)(w / 2f), 0, 0xFFFFFFFF, true);
        pose.popMatrix();
    }

    public static int previewWidth(Minecraft mc, Stat st) {
        return mc.font.width(st.hudTransform.apply(st.editText));
    }
}
