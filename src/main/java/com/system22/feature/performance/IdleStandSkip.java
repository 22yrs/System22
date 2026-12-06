package com.system22.feature.performance;

import com.system22.data.DataStore;
import com.system22.mixin.LivingEntityAccessor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;

public final class IdleStandSkip {

    private IdleStandSkip() {}

    public static boolean skip(Entity e) {
        if (!idle(e)) return false;
        PerfReadout.counters[PerfReadout.STANDS_SKIPPED]++;
        return true;
    }

    public static boolean idle(Entity e) {
        if (!(e instanceof ArmorStand s) || !DataStore.settings.idleStandSkip) return false;
        if (!s.isInvisible() && !s.isMarker()) return false;
        if (s.getX() != s.xo || s.getY() != s.yo || s.getZ() != s.zo) return false;
        if (s.getYRot() != s.yRotO || s.getXRot() != s.xRotO || s.yHeadRot != s.yHeadRotO || s.yBodyRot != s.yBodyRotO) return false;
        if (s.getInterpolation().hasActiveInterpolation() || ((LivingEntityAccessor) s).system22$lerpHeadSteps() > 0) return false;
        if (s.hurtTime > 0 || s.deathTime > 0 || s.isOnFire() || !s.getActiveEffectsMap().isEmpty()) return false;
        return !s.isPassenger() && !s.isVehicle();
    }
}
