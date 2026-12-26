package cz.lootcompass;

import java.nio.file.Path;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.minecraft.resources.Identifier;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.InteractionResult;

public final class Platform implements ClientModInitializer {
    static final String ID="fabric";
    static String versionOf(String id) {
        return FabricLoader.getInstance().getModContainer(id).orElseThrow().getMetadata().getVersion().getFriendlyString();
    }
    static Path configDir() {return FabricLoader.getInstance().getConfigDir();}
    static TextColor rarityColor(Rarity rarity) {return TextColor.fromLegacyFormat(rarity.color());}
    static Path gameDir() {return FabricLoader.getInstance().getGameDir();}
    static Path origin() throws JarUpdate.Refused {
        var source=FabricLoader.getInstance().getModContainer("lootcompass").orElseThrow().getOrigin();
        if (source.getKind()!=ModOrigin.Kind.PATH || source.getPaths().size()!=1)
            throw new JarUpdate.Refused("This installation needs a manual update.");
        return source.getPaths().getFirst();
    }
    @Override public void onInitializeClient() {
        var client=new LootCompass();
        client.initialize(KeyMapping.Category.register(Identifier.fromNamespaceAndPath("lootcompass","main")),
                KeyMappingHelper::registerKeyMapping);
        ClientTickEvents.END_CLIENT_TICK.register(client::tick);
        ClientLifecycleEvents.CLIENT_STOPPING.register(_->client.flush());
        UseBlockCallback.EVENT.register((who,world,_,hit)->{
            if (world.isClientSide()) client.blockClick(who,hit.getBlockPos());
            return InteractionResult.PASS;
        });
        AttackEntityCallback.EVENT.register((who,world,_,target,_)->{
            if (world.isClientSide()) client.attack(who,target);
            return InteractionResult.PASS;
        });
        ScreenEvents.AFTER_INIT.register((mc,screen,_,_)->client.screenReady(mc,screen));
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath("lootcompass","navigation"),client::draw);
    }
}
