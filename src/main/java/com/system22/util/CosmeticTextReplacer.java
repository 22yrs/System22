package com.system22.util;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.FormattedCharSink;

import java.util.ArrayList;
import java.util.List;

/**
 * Mirrors NoammAddons' TextReplacer approach (Cosmetics.kt + TextReplacer.kt + MixinFont).
 *
 * Hooked from {@link com.system22.mixin.FontMixin} on every string/component/char-sequence
 * the font renderer touches — so the rename shows up in nametags, chat, scoreboard,
 * item lore, GUIs, everywhere.
 */
public class CosmeticTextReplacer {

    /** Returns the IGN to look for, or null when the feature isn't live. */
    private static String activeIgn() {
        if (!CosmeticName.isActive()) return null;
        var p = Minecraft.getInstance().player;
        if (p == null) return null;
        return p.getGameProfile().name();
    }

    private static String replacementRaw() {
        // raw text with § codes already substituted, ready for Font to parse
        return com.system22.data.DataStore.settings.cosmeticNameText.replace('&', '§');
    }

    // ── String path ───────────────────────────────────────────────────────────
    public static String handleString(String text) {
        String ign = activeIgn();
        if (ign == null || text == null || text.isEmpty() || !text.contains(ign)) return text;
        // Reset (§r) after the replacement so trailing text doesn't inherit our styling.
        return text.replace(ign, replacementRaw() + "§r");
    }

    // ── Component path ────────────────────────────────────────────────────────
    public static Component handleComponent(Component component) {
        String ign = activeIgn();
        if (ign == null || component == null) return component;
        return rebuildComponent(component, ign);
    }

    private static MutableComponent rebuildComponent(Component src, String needle) {
        ComponentContents contents = src.getContents();
        List<Component> newSiblings = new ArrayList<>();
        for (Component sib : src.getSiblings()) newSiblings.add(rebuildComponent(sib, needle));

        if (contents instanceof PlainTextContents ptc && ptc.text().contains(needle)) {
            MutableComponent root = Component.empty().setStyle(src.getStyle());
            splitLiteral(root, ptc.text(), needle, src.getStyle());
            for (Component s : newSiblings) root.append(s);
            return root;
        }
        MutableComponent copy = src.copy();
        copy.getSiblings().clear();
        for (Component s : newSiblings) copy.append(s);
        return copy;
    }

    private static void splitLiteral(MutableComponent out, String text, String needle, Style style) {
        int from = 0;
        while (true) {
            int idx = text.indexOf(needle, from);
            if (idx < 0) {
                if (from < text.length()) out.append(Component.literal(text.substring(from)).setStyle(style));
                return;
            }
            if (idx > from) out.append(Component.literal(text.substring(from, idx)).setStyle(style));
            out.append(Component.literal(replacementRaw()));
            from = idx + needle.length();
        }
    }

    // ── FormattedCharSequence path ────────────────────────────────────────────
    private record Glyph(Style style, int cp) {}

    public static FormattedCharSequence handleCharSequence(FormattedCharSequence seq) {
        String ign = activeIgn();
        if (ign == null || seq == null) return seq;

        // Capture every glyph in render order. We ignore the source `idx` and reassign
        // sequential positions when emitting — matches what FormattedCharSequence.forward does.
        List<Glyph> glyphs = new ArrayList<>();
        StringBuilder sb = new StringBuilder();
        seq.accept((charPos, style, cp) -> {
            glyphs.add(new Glyph(style, cp));
            sb.appendCodePoint(cp);
            return true;
        });

        String plain = sb.toString();
        if (!plain.contains(ign)) return seq;

        // Build a parallel int[] mapping each char in `plain` back to the glyph that produced it
        // (supplementary code points produce 2 chars from one glyph).
        int[] charToGlyph = new int[plain.length()];
        {
            int charI = 0;
            for (int gi = 0; gi < glyphs.size(); gi++) {
                int cp = glyphs.get(gi).cp;
                int n = Character.charCount(cp);
                for (int k = 0; k < n && charI < charToGlyph.length; k++) charToGlyph[charI++] = gi;
            }
        }

        // Replace cosmetic text once (font parses § codes itself, so feed it raw)
        String cosmetic = replacementRaw();

        List<FormattedCharSequence> parts = new ArrayList<>();
        int from = 0;
        while (true) {
            int idx = plain.indexOf(ign, from);
            if (idx < 0) {
                if (from < plain.length()) parts.add(glyphSlice(glyphs, charToGlyph, from, plain.length()));
                break;
            }
            if (idx > from) parts.add(glyphSlice(glyphs, charToGlyph, from, idx));
            // Reuse the style of the first replaced glyph as the base so click/hover events survive.
            Style base = glyphs.get(charToGlyph[idx]).style;
            parts.add(Component.literal(cosmetic).withStyle(base).getVisualOrderText());
            from = idx + ign.length();
        }
        return FormattedCharSequence.composite(parts);
    }

    /** Build a FCS from a contiguous slice of captured glyphs [charStart, charEnd). */
    private static FormattedCharSequence glyphSlice(List<Glyph> glyphs, int[] charToGlyph, int charStart, int charEnd) {
        int gStart = charToGlyph[charStart];
        int gEnd   = charEnd >= charToGlyph.length ? glyphs.size() : charToGlyph[charEnd - 1] + 1;
        final int gs = gStart, ge = gEnd;
        return (FormattedCharSink sink) -> {
            int pos = 0;
            for (int i = gs; i < ge; i++) {
                Glyph g = glyphs.get(i);
                if (!sink.accept(pos, g.style, g.cp)) return false;
                pos += Character.charCount(g.cp);
            }
            return true;
        };
    }
}
