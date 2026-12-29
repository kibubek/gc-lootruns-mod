package cz.lootcompass;

import java.util.*;

/** One route's local evidence. The read-only community overlay is never sent back. */
final class FieldNotes {
    static final String BRIDGES="blazing-bridges", WITHER="wither-dungeon";
    static final long BOSS_RESET=4*60*60*1000L;
    static boolean living(String value) {
        return "alive".equals(value) || "enraged".equals(value) || "furious".equals(value);
    }
    record Reading(String value,long at) {
        long liveUntil() {return at+(living(value)?45_000:300_000);}
        boolean fresh(long now) {
            return value!=null && now>=at && now<liveUntil();
        }
    }
    // History and transitions are only for display. In particular a historical
    // mob must never appear in signals or trigger an encounter or notification.
    record Sighting(String value,long at,long until) {
        boolean valid(long now) {return at>0 && at<=now && now<until && until-at<=BOSS_RESET;}
        Sighting localTime(long now,long serverNow) {
            return new Sighting(value,now-(serverNow-at),now+(until-serverNow));
        }
    }
    record View(Map<String,Reading> signals,Long bossReady,Long returnedAt,
                Map<String,Sighting> history,Map<String,Sighting> transitions) {
        View(Map<String,Reading> signals,Long bossReady,Long returnedAt) {
            this(signals,bossReady,returnedAt,null,null);
        }
        String seen(String key) {
            var r=history.get(key);
            return r==null?null:r.value;
        }
        boolean historical(String key) {return history.containsKey(key) && !signals.containsKey(key);}
        int seenCount(String value) {
            return (int)history.values().stream().filter(r->value.equals(r.value)).count();
        }
        String latest() {
            String key=null;
            for (var entry:history.entrySet())
                if (key==null || entry.getValue().at>history.get(key).at) key=entry.getKey();
            return key;
        }
        String value(String key) {
            Reading r=signals.get(key);
            return r==null?null:r.value;
        }
        int count(String value) {
            return (int)signals.values().stream().filter(r->value.equals(r.value)).count();
        }
        // A server tally can fill gaps between chunks, but a newer incompatible
        // switch reading wins. Never assign a count to an unseen individual lever.
        String levers() {
            int on=count("on"),off=count("off");
            Reading total=signals.get("leverCount");
            if (total!=null && total.value.matches("[0-4]")) {
                int n=Integer.parseInt(total.value);
                int afterOn=0,afterOff=0;
                for (int i=1;i<=4;i++) {
                    var r=signals.get("lever"+i);
                    if (r==null || r.at<=total.at) continue;
                    if ("on".equals(r.value)) afterOn++;
                    if ("off".equals(r.value)) afterOff++;
                }
                if (afterOn<=n && afterOff<=4-n) return n+"/4";
            }
            return on+off==4?on+"/4":on+off==0?"?/4":on+" on, "+off+" off";
        }
    }
    record Batch(Map<String,String> signals,long age) {}
    private final Map<String,Reading> local=new HashMap<>(),sent=new HashMap<>();
    private Map<String,String> previous=Map.of();
    private long nextSend,reset;
    private boolean sending;
    private int generation;

    void clear() {
        local.clear();
        previous=Map.of();
        reset=0;
        cancel();
    }
    void cancel() {
        generation++;
        sent.clear();
        sending=false;
        nextSend=0;
    }
    void sample(Map<String,String> blocks,long now) {
        for (var entry:blocks.entrySet())
            if (entry.getValue().equals(previous.get(entry.getKey()))) see(entry.getKey(),entry.getValue(),now);
        previous=Map.copyOf(blocks);
    }
    void see(String key,String value,long now) {
        Reading prior=local.get(key);
        if ("entryCount".equals(key) && "1".equals(value)) {
            // We cannot identify the defeated miniboss from the count. Active
            // boss bars will re-confirm the survivor on the next sample.
            local.remove("witherflame");
            local.remove("lavafang");
            sent.remove("witherflame");
            sent.remove("lavafang");
        }
        if ("boss".equals(key) && "dead".equals(value) && prior!=null && "dead".equals(prior.value)
                && now-prior.at<BOSS_RESET) return;
        if ("gate".equals(key) && "closed".equals(value) && prior!=null && "open".equals(prior.value)) {
            reset=now;
            local.entrySet().removeIf(e->superseded(e.getKey(),e.getValue().value));
        }
        local.put(key,new Reading(value,now));
    }
    private static boolean superseded(String key,String value) {
        return key.startsWith("lever") || key.equals("entryCount") || living(value) || "open".equals(value) ||
                ("dead".equals(value) && (key.equals("witherflame") || key.equals("lavafang")));
    }
    String value(String key,long now) {
        var r=local.get(key);
        return r!=null && r.fresh(now)?r.value:null;
    }

    View view(long now,View remote,long serverNow) {
        Map<String,Reading> visible=new HashMap<>();
        Map<String,Sighting> history=new LinkedHashMap<>(),changes=new HashMap<>();
        long ready=0;
        if (remote!=null && remote.signals!=null) {
            if (remote.history!=null) remote.history.forEach((key,r)->{
                if (r!=null && r.value!=null && !r.value.isBlank() && r.valid(serverNow))
                    history.put(key,r.localTime(now,serverNow));
            });
            if (remote.transitions!=null) remote.transitions.forEach((key,r)->{
                if (r!=null && r.valid(serverNow)) changes.put(key,r.localTime(now,serverNow));
            });
            remote.signals.forEach((key,r)->{
                // A reset may invalidate a marker before its live TTL elapses.
                if (remote.history!=null && !history.containsKey(key)) return;
                if (r!=null && r.fresh(serverNow)) visible.put(key,new Reading(r.value,now-(serverNow-r.at)));
            });
            if (remote.bossReady!=null && remote.bossReady>serverNow && remote.bossReady-serverNow<=BOSS_RESET)
                ready=now+(remote.bossReady-serverNow);
        }
        var boss=local.get("boss");
        var lastBoss=history.get("boss");
        // A later sighting supersedes our old kill even once the mob is no longer live.
        if (boss!=null && boss.at>=ready-BOSS_RESET && (lastBoss==null || boss.at>=lastBoss.at))
            ready="dead".equals(boss.value)?boss.at+BOSS_RESET:0;
        for (var e:local.entrySet()) {
            Reading r=e.getValue(),other=visible.get(e.getKey());
            var past=history.get(e.getKey());
            if (past!=null && past.at>r.at) continue;
            if (r.fresh(now) && (other==null || r.at>=other.at)) visible.put(e.getKey(),r);
        }
        // Never restore local progress from before a reset reported by another client.
        long boundary=Math.max(reset,Math.max(changes.containsKey("gate")?changes.get("gate").at:0,
                changes.containsKey("lava")?changes.get("lava").at:0));
        visible.entrySet().removeIf(e->e.getValue().at<boundary && superseded(e.getKey(),e.getValue().value));
        history.entrySet().removeIf(e->e.getValue().at<boundary && superseded(e.getKey(),e.getValue().value));
        if (ready>now && visible.containsKey("boss")) {
            var current=visible.get("boss");
            if (current.at<ready-BOSS_RESET) visible.remove("boss");
            else if (living(current.value)) ready=0;
        }
        visible.forEach((key,r)->{
            var past=history.get(key);
            if (past==null || r.at>past.at || r.at==past.at && !r.value.equals(past.value))
                history.put(key,new Sighting(r.value,r.at,r.liveUntil()));
        });
        var tally=history.get("entryCount");
        if (tally!=null) for (String key:List.of("witherflame","lavafang")) {
            var r=history.get(key);
            if (r!=null && r.at<tally.at && ("1".equals(tally.value) || living(r.value))) {
                history.remove(key);
                visible.remove(key);
            }
        }
        if (!history.containsKey("lava") || !"filled".equals(history.get("lava").value)) changes.remove("lava");
        if (!history.containsKey("gate") || !"closed".equals(history.get("gate").value)) changes.remove("gate");
        if (history.values().stream().noneMatch(r->"glowstone".equals(r.value))) changes.remove("glowstone");
        return new View(visible,ready>now?ready:null,null,history,changes);
    }

    // Only recent direct evidence can leave this client. Revalidate occupied
    // chunks before refreshing the short-lived community overlay.
    Batch delta(long now) {
        return delta(now,true);
    }
    private Batch delta(long now,boolean includeLava) {
        if (sending || now<nextSend) return null;
        Map<String,String> changed=new HashMap<>();
        long oldest=now;
        for (var e:local.entrySet()) {
            if (!includeLava && "lava".equals(e.getKey())) continue;
            var r=e.getValue();
            if (r.at>now || now-r.at>20_000) continue;
            var old=sent.get(e.getKey());
            if (old!=null && old.value.equals(r.value) && r.at-old.at<(living(r.value)?25_000:180_000)) continue;
            changed.put(e.getKey(),r.value);
            oldest=Math.min(oldest,r.at);
        }
        if ("dead".equals(changed.get("boss"))) oldest=local.get("boss").at;
        return changed.isEmpty()?null:new Batch(Map.copyOf(changed),now-oldest);
    }
    void flush(Community community,String route,long now,TrackerLog log) {
        var batch=delta(now,community.supportsWitherLava());
        if (batch==null) return;
        int token=generation;
        sending=true;
        nextSend=now+8000;
        log.queued(route,batch.signals);
        community.observe(route,batch.signals,batch.age).whenCompleteAsync((state,error)->{
            log.result(route,error==null?state:"failed");
            if (generation!=token) return;
            sending=false;
            if ("observed".equals(state)) batch.signals.forEach((k,v)->sent.put(k,new Reading(v,now-batch.age)));
        },community.gameThread());
    }
}
