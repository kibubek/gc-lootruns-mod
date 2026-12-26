package cz.lootcompass;

import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.TextColor;
import net.minecraft.world.item.Rarity;
import net.minecraft.resources.Identifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.event.RegisterKeyMappingsEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.GameShuttingDownEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.FMLPaths;

@Mod("lootcompass")
public final class Platform {
    static final String ID="forge";

    public Platform() {
        if (FMLLoader.getDist()==Dist.CLIENT) Client.register();
    }

    static String versionOf(String id) {
        return ModList.getMods().stream().filter(mod->mod.getModId().equals(id))
                .findFirst().orElseThrow().getVersion().toString();
    }
    static Path configDir() {return FMLPaths.CONFIGDIR.get();}
    static TextColor rarityColor(Rarity rarity) {return TextColor.fromLegacyFormat(rarity.color());}
    static Path gameDir() {return FMLPaths.GAMEDIR.get();}
    static Path origin() {return ModList.getModFileById("lootcompass").getFile().getFilePath();}

    private static final class Client {
        static void register() {
            var mod=new LootCompass();
            RegisterKeyMappingsEvent.BUS.addListener(event->mod.initialize(
                    KeyMapping.Category.register(Identifier.fromNamespaceAndPath("lootcompass","main")),event::register));
            TickEvent.ClientTickEvent.Post.BUS.addListener(_->mod.tick(Minecraft.getInstance()));
            GameShuttingDownEvent.BUS.addListener(_->mod.flush());
            PlayerInteractEvent.RightClickBlock.BUS.addListener(event->{
                if (event.getEntity().level().isClientSide()) mod.blockClick(event.getEntity(),event.getPos());
            });
            AttackEntityEvent.BUS.addListener(event->{
                if (event.getEntity().level().isClientSide()) mod.attack(event.getEntity(),event.getTarget());
            });
            ScreenEvent.Init.Post.BUS.addListener(event->mod.screenReady(Minecraft.getInstance(),event.getScreen()));
            AddGuiOverlayLayersEvent.BUS.addListener(event->event.getLayeredDraw().add(
                    Identifier.fromNamespaceAndPath("lootcompass","navigation"),mod::draw));
        }
    }
}
