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
        boolean fresh(long now) {
            return value!=null && now>=at && now-at<(living(value)?45_000:300_000);
        }
    }
    record View(Map<String,Reading> signals,Long bossReady,Long returnedAt) {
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
            local.entrySet().removeIf(e->progress(e.getKey(),e.getValue()));
        }
        local.put(key,new Reading(value,now));
    }
    private static boolean progress(String key,Reading r) {
        return key.startsWith("lever") || key.equals("entryCount") ||
                ("dead".equals(r.value) && (key.equals("witherflame") || key.equals("lavafang")));
    }
    String value(String key,long now) {
        var r=local.get(key);
        return r!=null && r.fresh(now)?r.value:null;
    }

    View view(long now,View remote,long serverNow) {
        Map<String,Reading> visible=new HashMap<>();
        long ready=0;
        if (remote!=null && remote.signals!=null) {
            remote.signals.forEach((key,r)->{
                if (r!=null && r.fresh(serverNow)) visible.put(key,new Reading(r.value,now-(serverNow-r.at)));
            });
            if (remote.bossReady!=null && remote.bossReady>serverNow && remote.bossReady-serverNow<=BOSS_RESET)
                ready=now+(remote.bossReady-serverNow);
        }
        var boss=local.get("boss");
        if (boss!=null && boss.at>=ready-BOSS_RESET)
            ready="dead".equals(boss.value)?boss.at+BOSS_RESET:0;
        for (var e:local.entrySet()) {
            Reading r=e.getValue(),other=visible.get(e.getKey());
            if (r.fresh(now) && (other==null || r.at>=other.at)) visible.put(e.getKey(),r);
        }
        visible.entrySet().removeIf(e->e.getValue().at<reset && progress(e.getKey(),e.getValue()));
        var entry=visible.get("entryCount");
        if (entry!=null && "1".equals(entry.value)) {
            visible.entrySet().removeIf(e->(e.getKey().equals("lavafang") || e.getKey().equals("witherflame")) && e.getValue().at<entry.at);
        }
        if (ready>now && visible.containsKey("boss")) {
            var current=visible.get("boss");
            if (current.at<ready-BOSS_RESET) visible.remove("boss");
            else if (living(current.value)) ready=0;
        }
        return new View(visible,ready>now?ready:null,null);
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
