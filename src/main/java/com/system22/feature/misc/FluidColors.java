package com.system22.feature.misc;

import com.system22.data.DataStore;
import com.system22.util.ErrorReport;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.client.resources.model.sprite.MaterialBaker;
import net.minecraft.resources.Identifier;

public final class FluidColors {

    private static final FluidModel.Unbaked LAVA = new FluidModel.Unbaked(
            texture("lava_color_still"),
            texture("lava_color_flow"),
            null,
            state -> 0xFF000000 | DataStore.settings.lavaColorValue);

    private static final FluidModel.Unbaked WATER = new FluidModel.Unbaked(
            texture("water_color_still"),
            texture("water_color_flow"),
            texture("water_color_overlay"),
            state -> 0xFF000000 | DataStore.settings.waterColorValue);

    public static volatile FluidModel lava;
    public static volatile FluidModel water;

    private static int rebuildIn = -1;

    private FluidColors() {}

    public static void register() {
        ClientTickEvents.END_CLIENT_TICK.register(ErrorReport.endTick("E740", "Lava and Water Color", mc -> {
            if (rebuildIn < 0 || rebuildIn-- > 0) return;
            if (mc.level != null) mc.levelExtractor.allChanged();
        }));
    }

    public static void bake(MaterialBaker baker) {
        lava = bake(LAVA, baker, "E915", "Lava Color");
        water = bake(WATER, baker, "E919", "Water Color");
    }

    public static void onChange() {
        rebuildIn = 4;
    }

    private static FluidModel bake(FluidModel.Unbaked unbaked, MaterialBaker baker, String code, String name) {
        try {
            return unbaked.bake(baker, () -> "system22:" + name);
        } catch (Throwable t) {
            ErrorReport.send(code, name, t);
            return null;
        }
    }

    private static Material texture(String name) {
        return new Material(Identifier.fromNamespaceAndPath("system22", "block/" + name));
    }
}
