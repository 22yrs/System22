package com.system22.mixin;

import com.system22.feature.dungeon.combat.DungeonBreaker;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class DungeonBreakerMixin {

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void onStartAttackHead(CallbackInfoReturnable<Boolean> cir) {
        HitResult hit = ((Minecraft)(Object)this).hitResult;
        if (hit instanceof BlockHitResult bhr && DungeonBreaker.shouldSkip(bhr.getBlockPos())) {
            cir.cancel();
        }
    }

    @WrapOperation(
        method = "handleKeybinds",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;continueAttack(Z)V")
    )
    private void onContinueAttack(Minecraft mc, boolean flag, Operation<Void> original) {
        boolean onBlacklisted = flag
            && mc.hitResult instanceof BlockHitResult bhr
            && DungeonBreaker.shouldSkip(bhr.getBlockPos());
        original.call(mc, flag && !onBlacklisted);
    }
}
