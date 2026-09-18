package com.system22.feature.dungeon.render;

import com.system22.data.DataStore;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class OldMasterStar {

    private static final List<String> MASTER_STARS = List.of("➊", "➋", "➌", "➍", "➎");

    private static final int CACHE_MAX = 128;
    private static final Map<Component, Component> CACHE =
        new LinkedHashMap<>(16, 0.75f, true) {
            @Override protected boolean removeEldestEntry(Map.Entry<Component, Component> e) {
                return size() > CACHE_MAX;
            }
        };

    private OldMasterStar() {}

    public static boolean isEnabled() {
        return DataStore.settings.oldMasterStar;
    }

    public static void register() {
        ClientPlayConnectionEvents.JOIN.register((h, s, c) -> clearCache());
        ClientPlayConnectionEvents.DISCONNECT.register((h, c) -> clearCache());
    }

    public static void clearCache() { synchronized (CACHE) { CACHE.clear(); } }

    public static Component transformName(Component name) {
        if (!couldBeStarred(name)) return name;
        synchronized (CACHE) {
            Component hit = CACHE.get(name);
            if (hit != null) return hit;
            Component out = doTransform(name);
            if (out != name) CACHE.put(name, out);
            return out;
        }
    }

    private static boolean couldBeStarred(Component name) {
        List<Component> sib = name.getSiblings();
        int l = sib.size();
        if (l < 2) return false;
        String last = textOf(sib.get(l - 1));
        if (last == null) return false;
        if (MASTER_STARS.contains(last)) return true;
        if (!"✦".equals(last) || l < 3) return false;
        String prev = textOf(sib.get(l - 2));
        return prev != null && MASTER_STARS.contains(prev.trim());
    }

    private static Component doTransform(Component name) {
        List<Component> sib = name.getSiblings();
        int l = sib.size();
        if (l < 2) return name;

        int i = 0;
        Component normalStarsComp = sib.get(l - 2);
        Component starsComp = sib.get(l - 1);
        String starsText = textOf(starsComp);
        if (starsText == null) return name;

        if (starsText.equals("✦")) {
            if (l < 3) return name;
            i = 1;
            normalStarsComp = sib.get(l - 3);
            starsComp = sib.get(l - 2);
            String t = textOf(starsComp);
            if (t == null) return name;
            starsText = t.trim();
        }

        int stars = MASTER_STARS.indexOf(starsText) + 1;
        if (stars <= 0) return name;

        MutableComponent comp = MutableComponent.create(name.getContents()).withStyle(name.getStyle());
        for (int k = 0; k < l - 2 - i; k++) comp.getSiblings().add(sib.get(k));
        comp.getSiblings().add(Component.literal("✪".repeat(stars)).withStyle(starsComp.getStyle()));
        if (stars != 5) {
            comp.getSiblings().add(Component.literal("✪".repeat(5 - stars)).withStyle(normalStarsComp.getStyle()));
        }
        if (i > 0) {
            comp.getSiblings().add(Component.literal(" "));
            for (int k = l - i; k < l; k++) comp.getSiblings().add(sib.get(k));
        }
        return comp;
    }

    private static String textOf(Component c) {
        return (c.getContents() instanceof PlainTextContents.LiteralContents lit) ? lit.text() : null;
    }
}
