package com.system22.feature.misc;

import net.minecraft.client.Camera;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.fog.FogData;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.material.FogType;

public final class ClearSwampWater {

    private static final float FAR = 1.0E6F;

    private ClearSwampWater() {}

    public static void apply(FogData data, Camera camera, ClientLevel level) {
        if (data == null || level == null) return;
        if (camera.getFluidInCamera() != FogType.WATER) return;
        var biome = level.getBiome(camera.blockPosition());
        boolean hypixel = biome.unwrapKey().map(k -> "hypixel".equals(k.identifier().getNamespace())).orElse(false);
        if (!hypixel && !biome.is(Biomes.SWAMP) && !biome.is(Biomes.MANGROVE_SWAMP)) return;
        data.environmentalStart = FAR;
        data.environmentalEnd = FAR;
        data.skyEnd = FAR;
        data.cloudEnd = FAR;
    }
}
