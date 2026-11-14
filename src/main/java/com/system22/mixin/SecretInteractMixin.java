package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.feature.dungeon.map.SecretAttribution;
import com.system22.feature.dungeon.puzzles.TicTacToe;
import com.system22.util.ErrorReport;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(MultiPlayerGameMode.class)
public class SecretInteractMixin {

    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true, require = 0)
    private void system22$onUseItemOn(LocalPlayer player, InteractionHand hand, BlockHitResult hit,
                                      CallbackInfoReturnable<InteractionResult> cir) {
        if (!CoreLoader.isLoaded() || hit == null) return;
        try {
            if (TicTacToe.blocksClick(hit.getBlockPos())) {
                cir.setReturnValue(InteractionResult.FAIL);
                return;
            }
        } catch (Throwable t) {
            ErrorReport.send("E924", "Tic Tac Toe Block Wrong Clicks", t);
        }
        try {
            SecretAttribution.onBlockUse(hit.getBlockPos(), player.getItemInHand(hand));
            TicTacToe.onBlockUse(hit.getBlockPos());
        } catch (Throwable t) {
            ErrorReport.send("E301", "Secret and Tic Tac Toe Clicks", t);
        }
    }

    @Inject(method = "attack", at = @At("HEAD"), require = 0)
    private void system22$onAttack(Player player, Entity target, CallbackInfo ci) {
        if (CoreLoader.isLoaded()) SecretAttribution.onSwing();
    }

    @Inject(method = "useItem", at = @At("HEAD"), require = 0)
    private void system22$onUseItem(Player player, InteractionHand hand,
                                    CallbackInfoReturnable<InteractionResult> cir) {
        if (CoreLoader.isLoaded()) SecretAttribution.onSwing();
    }
}
