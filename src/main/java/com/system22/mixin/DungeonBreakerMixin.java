package com.system22.mixin;

import com.system22.feature.dungeon.combat.DungeonBreaker;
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
    @Shadow private void continueAttack(boolean bl) { throw new AssertionError(); }

    // Cancel the attack entirely if looking at a blacklisted block (Prevent Mining Secrets).
    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void onStartAttackHead(CallbackInfoReturnable<Boolean> cir) {
        HitResult hit = ((Minecraft)(Object)this).hitResult;
        if (hit instanceof BlockHitResult bhr && DungeonBreaker.shouldSkip(bhr.getBlockPos())) {
            cir.cancel();
        }
    }

    // Reset miss cooldown after each valid block hit so you can re-swing instantly (0 Ping Breaker).
    @Inject(method = "startAttack", at = @At("TAIL"))
    private void onStartAttackTail(CallbackInfoReturnable<Boolean> cir) {
        if (!DungeonBreaker.isActive()) return;
        HitResult hit = ((Minecraft)(Object)this).hitResult;
        if (hit instanceof BlockHitResult bhr && !DungeonBreaker.shouldSkip(bhr.getBlockPos())) {
            missTime = 0;
        }
    }

    // WrapOperation instead of Redirect so we can coexist with LCM's redirect on the same site.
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
