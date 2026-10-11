package com.system22.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.combat.DungeonBreaker;
import com.system22.util.ErrorReport;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class DungeonBreakerMixin {

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void onStartAttackHead(CallbackInfoReturnable<Boolean> cir) {
        if (!CoreLoader.isLoaded()) return;
        HitResult hit = ((Minecraft)(Object)this).hitResult;
        try {
            if (hit instanceof BlockHitResult bhr && DungeonBreaker.shouldSkip(bhr.getBlockPos())) {
                cir.cancel();
            }
        } catch (Throwable t) {
            ErrorReport.send("E1905", "Dungeon Breaker Click", t);
        }
    }

    @WrapOperation(
        method = "handleKeybinds",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;continueAttack(Z)V")
    )
    private void onContinueAttack(Minecraft mc, boolean flag, Operation<Void> original) {
        if (!CoreLoader.isLoaded()) { original.call(mc, flag); return; }
        boolean onBlacklisted = false;
        try {
            onBlacklisted = flag
                && mc.hitResult instanceof BlockHitResult bhr
                && DungeonBreaker.shouldSkip(bhr.getBlockPos());
        } catch (Throwable t) {
            ErrorReport.send("E1906", "Dungeon Breaker Hold", t);
        }
        original.call(mc, flag && !onBlacklisted);
    }
}
