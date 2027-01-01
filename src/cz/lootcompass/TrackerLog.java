package cz.lootcompass;

import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import org.slf4j.LoggerFactory;

/** Local diagnostics only. Never log raw entity names, chat, credentials or response bodies. */
final class TrackerLog {
    private final Consumer<String> output;
    private boolean enabled,waiting;

    TrackerLog() {
        this(line->LoggerFactory.getLogger("LootCompass/Tracker").info("[LootCompass/Tracker] {}",line));
    }
    TrackerLog(Consumer<String> output) {this.output=output;}

    boolean enabled() {return enabled;}
    void event(String message) {
        if (enabled) output.accept(message);
    }
    void progress(String action,Book.Route run) {
        if (!enabled) return;
        String preset=run.evidence==null?null:run.evidence.route;
        output.accept(action+" "+(preset==null?"local route":preset)+" spots="+run.done()+"/"+run.total()
                +" items="+LootCompass.count(run.loot));
    }
    void enable(boolean on) {
        if (enabled==on) return;
        enabled=on;
        waiting=false;
        output.accept(on?"Verbose logging on. Scanning every "+DungeonScout.SCAN_TICKS+" client ticks in Inferno.":"Verbose logging off.");
    }
    void idle() {
        if (enabled && !waiting) {
            output.accept("Scan paused. Waiting for GateCraft Inferno or Snowy Land. Event announcements remain global.");
            waiting=true;
        }
    }
    void scan(String details) {
        if (!enabled) return;
        waiting=false;
        output.accept("Scan "+details);
    }
    void bossBar(String key) {
        if (enabled) output.accept("Boss bar "+(key==null?"not recognized":key));
    }
    void poll(boolean success,boolean supported) {
        if (enabled) output.accept("Status check "+(!success?"failed":supported?"OK, observations supported":"OK, observations unavailable"));
    }
    void queued(String route,Map<String,String> signals) {
        if (enabled) output.accept("Upload queued "+route+" "+new TreeMap<>(signals));
    }
    void result(String route,String state) {
        if (!enabled) return;
        String safe=switch (state) {
            case "observed","cancelled","failed","offline","auth","unsupported","conflict",
                 "start","clear","partial","shared","cooldown","empty","bedrock" -> state;
            case null,default -> "unexpected response";
        };
        output.accept("Upload result "+route+" "+safe);
    }
}
