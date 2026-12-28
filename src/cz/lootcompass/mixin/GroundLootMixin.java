package cz.lootcompass.mixin;

import cz.lootcompass.LootCompass;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundTakeItemEntityPacket;
import net.minecraft.world.entity.EntityTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = ClientPacketListener.class, remap = false)
abstract class GroundLootMixin {
    @Inject(method = "handleContainerContent", at = @At("RETURN"))
    private void lootcompass$contents(ClientboundContainerSetContentPacket packet, CallbackInfo info) {
        LootCompass.containerSynced((ClientPacketListener)(Object)this,packet);
    }

    @Inject(method = "handleAddEntity", at = @At("RETURN"))
    private void lootcompass$spawn(ClientboundAddEntityPacket packet, CallbackInfo info) {
        if (packet.getType()==EntityTypes.ITEM)
            LootCompass.itemSpawned((ClientPacketListener)(Object)this,packet);
    }

    // Read the stack before vanilla shrinks or removes the entity.
    @Inject(method = "handleTakeItemEntity", at = @At("HEAD"))
    private void lootcompass$take(ClientboundTakeItemEntityPacket packet, CallbackInfo info) {
        LootCompass.itemTaken((ClientPacketListener)(Object)this,packet);
    }
}
