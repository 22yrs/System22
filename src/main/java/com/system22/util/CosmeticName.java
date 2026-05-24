package com.system22.util;

import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.PlainTextContents;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Self-only cosmetic IGN replacer. UUID-gated to the dev account so even if the
 * toggle leaks into a shared config, nobody else swaps their name.
 */
public class CosmeticName {

    private static final UUID OWNER_UUID = UUID.fromString("785a29b3-94b2-4e66-9388-36dd7ffecc08");

    public static boolean isOwner(UUID id) {
        return id != null && OWNER_UUID.equals(id);
    }

    public static boolean isActive() {
        if (DataStore.settings == null) return false;
        if (!DataStore.settings.cosmeticName) return false;
        String t = DataStore.settings.cosmeticNameText;
        if (t == null || t.isEmpty()) return false;
        Minecraft mc = Minecraft.getInstance();
        return mc.player != null && OWNER_UUID.equals(mc.player.getUUID());
    }

    /** Convert `&` codes to `§` and wrap as a styled literal component. */
    public static MutableComponent formatted() {
        String raw = DataStore.settings.cosmeticNameText;
        return Component.literal(raw.replace('&', '§'));
    }

    /** Tree-walk: rebuild component, replacing every occurrence of `needle` with the cosmetic. */
    public static Component replaceIn(Component src, String needle) {
        if (src == null || needle == null || needle.isEmpty()) return src;
        MutableComponent rebuilt = rebuild(src, needle);
        return rebuilt != null ? rebuilt : src;
    }

    private static MutableComponent rebuild(Component src, String needle) {
        ComponentContents contents = src.getContents();
        List<Component> newSiblings = new ArrayList<>();
        for (Component sib : src.getSiblings()) {
            newSiblings.add(rebuild(sib, needle));
        }

        if (contents instanceof PlainTextContents ptc) {
            String text = ptc.text();
            if (text.contains(needle)) {
                MutableComponent root = Component.empty().setStyle(src.getStyle());
                splitInto(root, text, needle, src.getStyle());
                for (Component s : newSiblings) root.append(s);
                return root;
            }
        }

        MutableComponent copy = src.copy();
        // copy() includes siblings already — replace them with rebuilt versions
        copy.getSiblings().clear();
        for (Component s : newSiblings) copy.append(s);
        return copy;
    }

    private static void splitInto(MutableComponent out, String text, String needle, Style style) {
        int from = 0;
        while (true) {
            int idx = text.indexOf(needle, from);
            if (idx < 0) {
                if (from < text.length()) {
                    out.append(Component.literal(text.substring(from)).setStyle(style));
                }
                return;
            }
            if (idx > from) {
                out.append(Component.literal(text.substring(from, idx)).setStyle(style));
            }
            out.append(formatted());
            from = idx + needle.length();
        }
    }
}
