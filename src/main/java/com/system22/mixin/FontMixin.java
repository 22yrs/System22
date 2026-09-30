package com.system22.mixin;

import com.system22.auth.CoreLoader;
import com.system22.util.ErrorReport;
import com.system22.util.CosmeticTextReplacer;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.util.FormattedCharSequence;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin(Font.class)
public class FontMixin {

    @ModifyVariable(method = "prepareText(Lnet/minecraft/util/FormattedCharSequence;FFIZZI)Lnet/minecraft/client/gui/Font$PreparedText;",
                    at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence system22$rewriteSequence(FormattedCharSequence seq) {
        if (!CoreLoader.isLoaded()) return seq;
        try {
            return CosmeticTextReplacer.handleCharSequence(seq);
        } catch (Throwable t) {
            ErrorReport.send("E908", "Cosmetic Name Text", t);
            return seq;
        }
    }

    @ModifyVariable(method = "width(Lnet/minecraft/network/chat/FormattedText;)I", at = @At("HEAD"), argsOnly = true)
    private FormattedText system22$rewriteWidthComponent(FormattedText text) {
        if (!CoreLoader.isLoaded()) return text;
        try {
            if (text instanceof Component c) return CosmeticTextReplacer.handleComponent(c);
        } catch (Throwable t) {
            ErrorReport.send("E909", "Cosmetic Name Width", t);
        }
        return text;
    }

    @ModifyVariable(method = "width(Lnet/minecraft/util/FormattedCharSequence;)I", at = @At("HEAD"), argsOnly = true)
    private FormattedCharSequence system22$rewriteWidthSequence(FormattedCharSequence seq) {
        if (!CoreLoader.isLoaded()) return seq;
        try {
            return CosmeticTextReplacer.handleCharSequence(seq);
        } catch (Throwable t) {
            ErrorReport.send("E910", "Cosmetic Name Width", t);
            return seq;
        }
    }
}
