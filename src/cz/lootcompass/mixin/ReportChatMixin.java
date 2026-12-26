package cz.lootcompass.mixin;

import cz.lootcompass.ReportLinks;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ChatScreen.class, remap = false)
abstract class ReportChatMixin {
    @Inject(method = "handleComponentClicked", at = @At("HEAD"), cancellable = true)
    private void lootcompass$openReport(Style style, boolean insert, CallbackInfoReturnable<Boolean> info) {
        if (!insert && style != null && ReportLinks.open(style.getClickEvent())) info.setReturnValue(true);
    }
}
