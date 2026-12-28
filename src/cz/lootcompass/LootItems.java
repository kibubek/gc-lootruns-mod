package cz.lootcompass;

import cz.lootcompass.Book.Appearance;
import cz.lootcompass.Book.Route;
import java.io.*;
import java.util.*;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.*;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemLore;

final class LootItems {
    private static final Identifier HALO=Identifier.fromNamespaceAndPath("lootcompass","textures/gui/halo.png");
    private static final Pattern TIER=Pattern.compile("(?iu)\\b(rarity|rarita|tier|common|uncommon|rare|epic|legendary|mythic|mythical|divine|exotic|unique|artifact|vzácn[ýáé]|legendární|epick[ýáé])\\b");
    private static final int NONE=-1;
    private record Kind(Item item,DataComponentPatch patch) {}
    private record Sample(String key,ItemStack stack,int glow) {}
    private final Map<Kind,Sample> samples=new HashMap<>();
    private final Map<String,Sample> current=new HashMap<>();
    void clear() { samples.clear();current.clear(); }
    void beginSample() { current.clear(); if (samples.size()>512) samples.clear(); }

    // Ignore volatile durability, server IDs and counters for counting. Retain the complete
    // stack (including those components) as the authoritative source for the renderer.
    String key(ItemStack stack) {
        Kind kind=new Kind(stack.getItem(),stack.getComponentsPatch());
        Sample sample=samples.get(kind);
        if (sample==null) {
            var one=stack.copyWithCount(1);
            String base=BuiltInRegistries.ITEM.getKey(one.getItem()).toString();
            int rgb=color(one);
            var visual=kind.patch().forget(type->type!=DataComponents.ITEM_MODEL &&
                    type!=DataComponents.CUSTOM_MODEL_DATA && type!=DataComponents.CUSTOM_NAME &&
                    type!=DataComponents.ITEM_NAME && type!=DataComponents.PROFILE &&
                    type!=DataComponents.DYED_COLOR && type!=DataComponents.TRIM &&
                    type!=DataComponents.RARITY && type!=DataComponents.POTION_CONTENTS &&
                    type!=DataComponents.ENCHANTMENTS && type!=DataComponents.STORED_ENCHANTMENTS);
            if (visual.size()!=0 || rgb!=NONE) {
                String identity=visual.toString()+"/"+rgb;
                base+="#"+UUID.nameUUIDFromBytes(identity.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            }
            String key=base+"|"+stack.getHoverName().getString();
            sample=new Sample(key,one,rgb);
            samples.put(kind,sample);
        }
        current.put(sample.key(),sample);
        return sample.key();
    }
    void capture(Route r) {
        for (var s:current.values()) {
            if (r.loot.containsKey(s.key()) && !r.images.containsKey(s.key()))
                r.images.put(s.key(),new Appearance(encode(s.stack()),s.glow()));
        }
    }

    private static byte[] encodeBytes(ItemStack item) throws IOException {
        var ops=Minecraft.getInstance().level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
        var tag=ItemStack.CODEC.encodeStart(ops,item).getOrThrow();
        var out=new ByteArrayOutputStream();
        try (var data=new DataOutputStream(out)) {NbtIo.writeAnyTag(tag,data);}
        return out.toByteArray();
    }
    private static String encode(ItemStack item) {
        try {
            return Base64.getEncoder().encodeToString(encodeBytes(item));
        } catch (Exception ex) {
            System.err.println("[Loot Compass] Unable to encode item: "+ex.getClass().getSimpleName());
            return "";
        }
    }
    private static ItemStack decode(String data) {
        if (data==null || data.isEmpty()) return ItemStack.EMPTY;
        try (var input=new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(data)))) {
            var ops=Minecraft.getInstance().level.registryAccess().createSerializationContext(NbtOps.INSTANCE);
            var tag=NbtIo.readAnyTag(input,NbtAccounter.create(8*1024*1024));
            return ItemStack.CODEC.parse(ops,tag).getOrThrow();
        } catch (Exception ex) { return ItemStack.EMPTY; }
    }

    // Inspect styled glyphs, including nested components and RGB text, instead of flattening to plain text.
    private static int dominant(Component text) {
        Map<Integer,Integer> weights=new LinkedHashMap<>();
        text.getVisualOrderText().accept((_,style,code)->{
            TextColor c=style.getColor();
            if (c!=null && !Character.isWhitespace(code)) {
                int rgb=c.getValue()&0xffffff;
                boolean gray=(rgb>>16)==(rgb&255) && ((rgb>>8)&255)==(rgb&255);
                int weight=(Character.isLetterOrDigit(code)?4:1)*(gray?1:5);
                weights.merge(rgb,weight,Integer::sum);
            }
            return true;
        });
        int best=NONE,score=0;
        for(var e:weights.entrySet()) if(e.getValue()>score){best=e.getKey();score=e.getValue();}
        return best;
    }
    static int color(ItemStack item) {
        ItemLore lore=item.get(DataComponents.LORE);
        if(lore!=null) for (Component line:lore.lines()) {
            if(TIER.matcher(line.getString()).find()) {
                int c=dominant(line);
                if(c!=NONE && c!=0xffffff) return c;
            }
        }
        int name=dominant(item.getHoverName());
        if(name!=NONE && name!=0xffffff) return name;
        if(item.getRarity()!=Rarity.COMMON) {
            var c=Platform.rarityColor(item.getRarity());
            if(c!=null) return c.getValue()&0xffffff;
        }
        return name;
    }
    record Display(String name,String id,ItemStack icon,int glow,boolean restored) {
        LootRarity rarity() {
            ItemLore lore=restored?icon.get(DataComponents.LORE):null;
            if (lore!=null) for (Component line:lore.lines()) {
                LootRarity tier=LootRarity.label(line.getString());
                if (tier!=null) return tier;
            }
            LootRarity fallback=icon.isEmpty()?LootRarity.COMMON:switch (icon.getRarity()) {
                case EPIC -> LootRarity.EPIC;
                case RARE -> LootRarity.RARE;
                case UNCOMMON -> LootRarity.UNCOMMON;
                default -> LootRarity.COMMON;
            };
            return LootRarity.fromGlow(glow,fallback);
        }
        void draw(GuiGraphicsExtractor g,int x,int y,int width,long now) {
            if (glow!=NONE) {
                int alpha=206+(int)(32*Math.sin(now*.004+x*.08+y*.17));
                g.fill(x-1,y-1,x+width,y+17,(0x26<<24)|glow);
                g.fill(x-2,y-1,x,y+17,0xe0000000|glow);
                halo(g,x-7,y-5,30,26,0xa014101a);
                halo(g,x-8,y-6,32,28,(alpha<<24)|glow);
                halo(g,x-15,y-3,58,22,0x6a000000|glow);
            }
            if (!icon.isEmpty()) g.item(icon,x,y);
        }
        private void halo(GuiGraphicsExtractor g,int x,int y,int w,int h,int tint) {
            g.blit(RenderPipelines.GUI_TEXTURED,HALO,x,y,0f,0f,w,h,w,h,tint);
        }
        void tooltip(GuiGraphicsExtractor g,int mx,int my) {
            if (restored) g.setTooltipForNextFrame(Minecraft.getInstance().font,icon,mx,my);
            else g.setTooltipForNextFrame(Component.literal(name+" • "+id),mx,my);
        }
    }
    static Display display(String key,Map<String,Appearance> images) {
        int split=key.indexOf('|');
        String id=(split<0?key:key.substring(0,split)).split("#",2)[0];
        String name=key.substring(split+1);
        var app=images.get(key);
        ItemStack icon=app==null?ItemStack.EMPTY:decode(app.data());
        boolean restored=!icon.isEmpty();
        if (!restored) {
            var parsed=Identifier.tryParse(id);
            if(parsed!=null) icon=BuiltInRegistries.ITEM.getValue(parsed).getDefaultInstance();
        }
        return new Display(name,id,icon,app!=null?app.glow():icon.isEmpty()?NONE:color(icon),restored);
    }
}
