package cz.lootcompass;

import java.lang.ref.WeakReference;
import java.util.Optional;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.Identifier;

/** Chat owns the link lifetime. Never send these clicks to a server or run a command. */
public final class ReportLinks {
    private static final WeakHashMap<ClickEvent.Custom, Runnable> actions = new WeakHashMap<>();

    static Component update(LootCompass mod,String version) {
        var link=new ClickEvent.Custom(Identifier.fromNamespaceAndPath("lootcompass","update/"+UUID.randomUUID()),Optional.empty());
        actions.put(link,()->{
            var mc=Minecraft.getInstance();
            if (mc.player!=null && mc.player.isAlive() && mod.zone!=null)
                mc.gui.setScreen(RunScreen.forUpdate(mod,version));
        });
        return Component.literal("[Update]").withStyle(s->s.withColor(0xffcd6b).withBold(true).withUnderlined(true)
                .withClickEvent(link).withHoverEvent(new HoverEvent.ShowText(Component.literal("Review the update before downloading"))));
    }

    static Component message(LootCompass mod, String name, Book.Report result) {
        var link = new ClickEvent.Custom(Identifier.fromNamespaceAndPath("lootcompass","report/"+UUID.randomUUID()), Optional.empty());
        var report = new WeakReference<>(result);
        var session = new WeakReference<>(Minecraft.getInstance().getConnection());
        actions.put(link, () -> {
            var mc = Minecraft.getInstance();
            var selected = report.get();
            if (mc.player == null || !mc.player.isAlive()) return;
            if (selected == null || session.get() != mc.getConnection() || !mod.inHistory(selected)) {
                mc.player.sendOverlayMessage(Component.literal("Report unavailable • Check Loot Compass history"));
                return;
            }
            mod.showReport(name, selected, null);
        });
        String outcome = result.alreadyLooted() ? "Already looted" : result.partial()
                ? (result.status().atFinish?"Partial clear":"Run ended early") : "Run finished";
        if (result.status()!=null && result.status().reason!=null && !result.alreadyLooted())
            outcome+=" • Local only • "+result.status().reason;
        var button = Component.literal("[Report]").withStyle(style -> style.withColor(0x71edcd).withBold(true)
                .withUnderlined(true).withClickEvent(link)
                .withHoverEvent(new HoverEvent.ShowText(Component.literal("Open "+name+" • "+result.done()+"/"+result.total()+" spots"))));
        return Component.literal(name+" • ").withColor(0xffcd6b)
                .append(Component.literal(outcome+". ").withColor(0xfff1d0)).append(button);
    }

    public static boolean open(ClickEvent event) {
        if (!(event instanceof ClickEvent.Custom link) || !link.id().getNamespace().equals("lootcompass")
                || !(link.id().getPath().startsWith("report/") || link.id().getPath().startsWith("update/"))) return false;
        var action = actions.get(link);
        if (action != null) action.run();
        return true;
    }
}
