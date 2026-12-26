package cz.lootcompass;

import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Rarity;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.lifecycle.ClientStoppingEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

@Mod(value="lootcompass",dist=Dist.CLIENT)
public final class Platform {
    static final String ID="neoforge";

    public Platform(IEventBus modBus) {
        var client=new LootCompass();
        modBus.addListener(RegisterKeyMappingsEvent.class,event->{
            var category=new KeyMapping.Category(Identifier.fromNamespaceAndPath("lootcompass","main"));
            event.registerCategory(category);
            client.initialize(category,event::register);
        });
        modBus.addListener(RegisterGuiLayersEvent.class,event->
                event.registerAboveAll(Identifier.fromNamespaceAndPath("lootcompass","navigation"),client::draw));

        var bus=NeoForge.EVENT_BUS;
        bus.addListener(ClientTickEvent.Post.class,_->client.tick(Minecraft.getInstance()));
        bus.addListener(ClientStoppingEvent.class,_->client.flush());
        bus.addListener(ScreenEvent.Init.Post.class,event->client.screenReady(Minecraft.getInstance(),event.getScreen()));
        bus.addListener(PlayerInteractEvent.RightClickBlock.class,event->{
            if (event.getLevel().isClientSide()) client.blockClick(event.getEntity(),event.getPos());
        });
        bus.addListener(AttackEntityEvent.class,event->{
            if (event.getEntity().level().isClientSide()) client.attack(event.getEntity(),event.getTarget());
        });
    }

    static Path configDir() { return FMLPaths.CONFIGDIR.get(); }
    static TextColor rarityColor(Rarity rarity) {return rarity.getStyleModifier().apply(Style.EMPTY).getColor();}
    static Path gameDir() { return FMLPaths.GAMEDIR.get(); }
    static Path origin() { return ModList.get().getModFileById("lootcompass").getFile().getFilePath(); }
    static String versionOf(String id) {
        if (id.equals("java")) return Integer.toString(Runtime.version().feature());
        return ModList.get().getMods().stream().filter(mod->mod.getModId().equals(id))
                .findFirst().orElseThrow().getVersion().toString();
    }
}
