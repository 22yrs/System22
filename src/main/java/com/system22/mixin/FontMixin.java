package com.system22.mixin;

import com.system22.util.CosmeticTextReplacer;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Catches every string / component / char-sequence the font renderer handles and
 * rewrites our IGN to the cosmetic name. Same pattern as NoammAddons' MixinFont.
 */
@Mixin(Font.class)
public class FontMixin {

    @ModifyVariable(method = "prepareText(Ljava/lang/String;FFIZI)Lnet/minecraft/client/gui/Font$PreparedText;",
                    at = @At("HEAD"), argsOnly = true)
    private String system22$rewriteString(String text) {
        return CosmeticTextReplacer.handleString(text);
    }

    @ModifyVariable(method = "prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;",
                    at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence system22$rewriteSequence(FormattedCharSequence seq) {
        return CosmeticTextReplacer.handleCharSequence(seq);
    }

    @ModifyVariable(method = "width(Ljava/lang/String;)I", at = @At("HEAD"), argsOnly = true)
    private String system22$rewriteWidthString(String text) {
        return CosmeticTextReplacer.handleString(text);
    }

    @ModifyVariable(method = "width(Lnet/minecraft/network/chat/FormattedText;)I", at = @At("HEAD"), argsOnly = true)
    private FormattedText system22$rewriteWidthComponent(FormattedText text) {
        if (text instanceof Component c) return CosmeticTextReplacer.handleComponent(c);
        return text;
    }

    @ModifyVariable(method = "width(Lnet/minecraft/util/FormattedCharSequence;)I", at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence system22$rewriteWidthSequence(FormattedCharSequence seq) {
        return CosmeticTextReplacer.handleCharSequence(seq);
    }
}
