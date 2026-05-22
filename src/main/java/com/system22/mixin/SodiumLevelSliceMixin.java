package com.system22.mixin;

import com.system22.feature.dungeon.render.M7BlockOverlay;
import net.caffeinemc.mods.sodium.client.world.cloned.ChunkRenderContext;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;

/**
 * Sodium meshes chunks from its private LevelSlice.blockArrays[][] — never
 * calling getBlockState during the hot path. We hook copyData() (the call
 * that populates that snapshot from the world) at TAIL and overwrite our
 * override positions in-place. Result: Sodium's mesher literally bakes the
 * replacement block; no overlay, no z-fighting, near-zero per-frame cost.
 *
 * Skip-if-air: leaves untouched positions transparent rather than fabricating
 * blocks where none exist.
 *
 * Reflection used because LevelSlice's fields are private and {@code class_3341}
 * doesn't expose its mapped name on our compile classpath.
 */
@Pseudo
@Mixin(targets = "net.caffeinemc.mods.sodium.client.world.LevelSlice", remap = false)
public class SodiumLevelSliceMixin {

    private static volatile Field F_blockArrays;
    private static volatile Field F_originBlockX;
    private static volatile Field F_originBlockY;
    private static volatile Field F_originBlockZ;
    private static volatile Field F_volume;
    private static volatile Method M_volumeContains;

    @Inject(method = "copyData", at = @At("TAIL"))
    private void system22$applyOverrides(ChunkRenderContext ctx, CallbackInfo ci) {
        if (!M7BlockOverlay.isActive()) return;
        try {
            ensureReflection(this.getClass());

            Object[] blockArrays = (Object[]) F_blockArrays.get(this);
            int originX = F_originBlockX.getInt(this);
            int originY = F_originBlockY.getInt(this);
            int originZ = F_originBlockZ.getInt(this);
            Object volume = F_volume.get(this);

            applyMap(blockArrays, originX, originY, originZ, volume, M7BlockOverlay.OVERRIDES);
        } catch (Throwable t) {
            t.printStackTrace();
        }
    }

    private void applyMap(Object[] blockArrays, int originX, int originY, int originZ,
                           Object volume, Map<BlockPos, BlockState> overrides) throws Exception {
        for (Map.Entry<BlockPos, BlockState> e : overrides.entrySet()) {
            BlockPos pos = e.getKey();
            int bx = pos.getX(), by = pos.getY(), bz = pos.getZ();
            if (!(boolean) M_volumeContains.invoke(volume, bx, by, bz)) continue;

            int relX = bx - originX, relY = by - originY, relZ = bz - originZ;
            int sectionIdx = localSectionIndex(relX >> 4, relY >> 4, relZ >> 4);
            int blockIdx   = localBlockIndex(relX & 15, relY & 15, relZ & 15);
            Object[] section = (Object[]) blockArrays[sectionIdx];

            BlockState existing = (BlockState) section[blockIdx];
            if (existing == null || existing.isAir()) continue;

            section[blockIdx] = e.getValue();
        }
    }

    private static int localBlockIndex(int x, int y, int z) {
        return (y << 8) | (z << 4) | x;
    }

    private static int localSectionIndex(int sx, int sy, int sz) {
        return (sy * 3 + sz) * 3 + sx;
    }

    private static void ensureReflection(Class<?> cls) throws Exception {
        if (F_blockArrays != null) return;
        synchronized (SodiumLevelSliceMixin.class) {
            if (F_blockArrays != null) return;
            F_blockArrays   = getField(cls, "blockArrays");
            F_originBlockX  = getField(cls, "originBlockX");
            F_originBlockY  = getField(cls, "originBlockY");
            F_originBlockZ  = getField(cls, "originBlockZ");
            F_volume        = getField(cls, "volume");
            Class<?> volCls = F_volume.getType();
            Method m = null;
            for (Method cand : volCls.getMethods()) {
                if (cand.getParameterCount() == 3
                        && cand.getReturnType() == boolean.class
                        && cand.getParameterTypes()[0] == int.class
                        && cand.getParameterTypes()[1] == int.class
                        && cand.getParameterTypes()[2] == int.class) {
                    String n = cand.getName();
                    if (n.equals("isInside") || n.equals("method_47593") || n.contains("Inside") || n.contains("47593")) {
                        m = cand;
                        break;
                    }
                }
            }
            if (m == null) throw new NoSuchMethodException("BoundingBox isInside(int,int,int) not found on " + volCls);
            M_volumeContains = m;
        }
    }

    private static Field getField(Class<?> cls, String name) throws NoSuchFieldException {
        Field f = cls.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }
}
