package cz.lootcompass.mixin;

import cz.lootcompass.CombatGuard;
import cz.lootcompass.LootCompass;
import net.minecraft.network.protocol.game.ClientboundBossEventPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatEndPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerCombatEnterPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientPacketListener.class, remap = false)
abstract class CombatPacketMixin {
    @Inject(method = "handleSystemChat", at = @At("TAIL"))
    private void lootcompass$dungeonSystem(ClientboundSystemChatPacket packet, CallbackInfo info) {
        if (!packet.overlay()) LootCompass.dungeonSystem((ClientPacketListener)(Object)this,packet.content());
    }

    @Inject(method = "handleBossUpdate", at = @At("TAIL"))
    private void lootcompass$dungeonBoss(ClientboundBossEventPacket packet, CallbackInfo info) {
        LootCompass.dungeonBoss((ClientPacketListener)(Object)this,packet);
    }

    @Inject(method = "handlePlayerCombatEnter", at = @At("HEAD"))
    private void lootcompass$combatEnter(ClientboundPlayerCombatEnterPacket packet, CallbackInfo info) {
        CombatGuard.onCombatPacket((ClientPacketListener)(Object)this, true);
    }

    @Inject(method = "handlePlayerCombatEnd", at = @At("HEAD"))
    private void lootcompass$combatEnd(ClientboundPlayerCombatEndPacket packet, CallbackInfo info) {
        CombatGuard.onCombatPacket((ClientPacketListener)(Object)this, false);
    }
}
