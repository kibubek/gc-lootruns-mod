package cz.lootcompass.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import cz.lootcompass.LootCompass;
import cz.lootcompass.ReportLinks;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Style;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = ChatScreen.class, remap = false)
abstract class ReportChatMixin {
    @Shadow protected EditBox input;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void lootcompass$runPanel(GuiGraphicsExtractor g, int mx, int my, float delta, CallbackInfo ci) {
        if (input!=null && input.getValue().isEmpty())
            LootCompass.drawRunStatus((ChatScreen)(Object)this,g,mx,my);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void lootcompass$endRun(MouseButtonEvent e, boolean twice, CallbackInfoReturnable<Boolean> info) {
        if (input!=null && input.getValue().isEmpty() && e.button()==InputConstants.MOUSE_BUTTON_LEFT &&
                LootCompass.clickRunStatus((ChatScreen)(Object)this,e.x(),e.y())) info.setReturnValue(true);
    }

    @Inject(method = "handleComponentClicked", at = @At("HEAD"), cancellable = true)
    private void lootcompass$openReport(Style style, boolean insert, CallbackInfoReturnable<Boolean> info) {
        if (!insert && style != null && ReportLinks.open(style.getClickEvent())) info.setReturnValue(true);
    }
}
