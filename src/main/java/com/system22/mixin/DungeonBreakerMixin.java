package com.system22.mixin;

import com.system22.feature.dungeon.combat.DungeonBreaker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Minecraft.class)
public class DungeonBreakerMixin {

    @Shadow private int missTime;

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void onStartAttackHead(CallbackInfoReturnable<Boolean> cir) {
        // Suppress the first click immediately after swapping TO Dungeon Breaker.
        if (DungeonBreaker.justSwapped()) {
            cir.setReturnValue(false);
            return;
        }
        HitResult hit = ((Minecraft)(Object)this).hitResult;
        if (hit instanceof BlockHitResult bhr && DungeonBreaker.shouldSkip(bhr.getBlockPos())) {
            cir.cancel();
        }
    }

    @Inject(method = "startAttack", at = @At("TAIL"))
    private void onStartAttackTail(CallbackInfoReturnable<Boolean> cir) {
        if (!DungeonBreaker.isActive()) return;
        HitResult hit = ((Minecraft)(Object)this).hitResult;
        if (hit instanceof BlockHitResult bhr && !DungeonBreaker.shouldSkip(bhr.getBlockPos())) {
            missTime = 0;
        }
    }

    @WrapOperation(
        method = "handleKeybinds",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;consumeClick()Z")
    )
    private boolean onConsumeClick(KeyMapping km, Operation<Boolean> original) {
        Minecraft mc = (Minecraft)(Object)this;
        // Drop the queued attack click for the swap-frame so we never trigger a miss right after swapping in.
        if (km == mc.options.keyAttack && DungeonBreaker.justSwapped()) {
            return false;
        }
        return original.call(km);
    }

    @WrapOperation(
        method = "handleKeybinds",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;isDown()Z")
    )
    private boolean onIsDown(KeyMapping km, Operation<Boolean> original) {
        Minecraft mc = (Minecraft)(Object)this;
        if (km == mc.options.keyAttack && DungeonBreaker.justSwapped()) {
            return false;
        }
        return original.call(km);
    }

    @WrapOperation(
        method = "handleKeybinds",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/Minecraft;continueAttack(Z)V")
    )
    private void onContinueAttack(Minecraft mc, boolean flag, Operation<Void> original) {
        boolean breakerActive   = DungeonBreaker.isActive();
        boolean blacklistActive = DungeonBreaker.isBlacklistActive();

        if (!flag || (!breakerActive && !blacklistActive)) {
            DungeonBreaker.setHolding(false);
            original.call(mc, flag);
            return;
        }

        HitResult hit = mc.hitResult;
        boolean onBlacklisted = hit instanceof BlockHitResult bhr && DungeonBreaker.shouldSkip(bhr.getBlockPos());

        if (breakerActive) {
            if (!onBlacklisted) {
                if (DungeonBreaker.isHolding()) {
                    KeyMappingAccessor atk = (KeyMappingAccessor) mc.options.keyAttack;
                    atk.setClickCount(atk.getClickCount() + 1);
                    DungeonBreaker.setHolding(false);
                    original.call(mc, false);
                } else {
                    original.call(mc, true);
                }
            } else {
                DungeonBreaker.setHolding(true);
                original.call(mc, false);
            }
        } else {
            // Blacklist only — suppress attacks on interactables, pass through everything else
            DungeonBreaker.setHolding(false);
            original.call(mc, flag && !onBlacklisted);
        }
    }
}
