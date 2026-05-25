package com.system22.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.system22.feature.dungeon.combat.DungeonBreaker;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(Player.class)
public class PlayerDestroySpeedMixin {

    @ModifyReturnValue(method = "getDestroySpeed", at = @At("RETURN"))
    private float system22$forceInstamine(float original) {
        if (DungeonBreaker.shouldInstamine((Player)(Object)this)) return Float.MAX_VALUE;
        return original;
    }
}
