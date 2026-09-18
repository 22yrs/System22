package com.system22;

import com.system22.auth.CoreLoader;
import com.system22.auth.Whitelist;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;

public class System22 implements ClientModInitializer {

    public static final String MOD_VERSION = versionOf("system22");
    public static final String MC_VERSION  = versionOf("minecraft");
    public static final String VERSION     = "v" + MOD_VERSION;

    private static String versionOf(String id) {
        return FabricLoader.getInstance().getModContainer(id)
                .map(c -> c.getMetadata().getVersion().getFriendlyString())
                .orElse("?");
    }

    @Override
    public void onInitializeClient() {
        Whitelist.ensureChecked();

        if (!CoreLoader.isLoaded()) {
            return;
        }

        try {
            CoreLoader.invokeBootstrap();
        } catch (Throwable t) {
            throw new IllegalStateException("System22 failed to start", t);
        }
    }
}
