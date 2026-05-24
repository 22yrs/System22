package com.system22.util;

import com.system22.data.DataStore;
import net.minecraft.client.Minecraft;

import java.util.UUID;

/**
 * Self-only cosmetic IGN replacer toggle. UUID-gated to the dev account so even if the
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
}
