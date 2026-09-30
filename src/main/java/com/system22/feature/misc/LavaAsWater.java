package com.system22.feature.misc;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.resources.Identifier;

public final class LavaAsWater {

    private static final FluidModel.Unbaked UNBAKED = new FluidModel.Unbaked(
            new Material(Identifier.fromNamespaceAndPath("system22", "block/lava_water_still")),
            new Material(Identifier.fromNamespaceAndPath("system22", "block/lava_water_flow")),
            null,
            state -> 0xFF000000 | DataStore.settings.lavaAsWaterColor);

    public static volatile FluidModel model;

    private static int rebuildIn = -1;

    private LavaAsWater() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E740", "Lava as Water", mc -> {
            if (rebuildIn < 0 || rebuildIn-- > 0) return;
            if (mc.level != null) mc.levelRenderer.allChanged();
        }));
    }

    public static void bake(MaterialBaker baker) {
        model = UNBAKED.bake(baker, () -> "system22:lava_as_water");
    }

    public static void onChange() {
        rebuildIn = 4;
    }
}
