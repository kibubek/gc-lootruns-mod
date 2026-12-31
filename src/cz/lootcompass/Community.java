package cz.lootcompass;

import com.google.gson.Gson;
import cz.lootcompass.Book.Report;
import cz.lootcompass.Evidence.Result;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.security.*;
import net.minecraft.client.Minecraft;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.Consumer;
import java.util.regex.Pattern;

final class Community {
    private static final Gson JSON=new Gson();
    private record Challenge(String nonce) {}
    private record Login(String nonce,String key,String name) {}
    private record Session(String session) {}
    private record Signed(String session,long seq,String payload,String signature) {}
    interface Proof {void join(String serverId) throws Exception;}
    private record Event(String id,String route,String kind,Long ticks,Integer items,List<Integer> missing,List<Book.Drop> drops,Integer spots,Map<Integer,Long> ages,Boolean announce,List<Evidence.Observation> contents) {
        Event(String id,String route,String kind,Long ticks,Integer items,List<Integer> missing) {
            this(id,route,kind,ticks,items,missing,null,null,null,null,null);
        }
    }
    private static final Pattern HIDDEN=Pattern.compile("[\\p{Cc}\\p{Cf}\\p{Cs}\\p{Zl}\\p{Zp}]|§[0-9A-FK-ORX]",Pattern.CASE_INSENSITIVE);
    private static final Pattern IDENTIFIER=Pattern.compile("[a-f0-9]{32}|[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}|[a-z0-9_-]{43}",Pattern.CASE_INSENSITIVE);

    // Export only plain item names, RGB colours, counts and canonical spot numbers.
    // A modded stack can contain arbitrary metadata and must never cross this boundary.
    private static List<Book.Drop> trackedDrops(Report report) {
        Result state=report.status();
        if (state==null || state.presetSpots==0) return report.drops(); // Previously accepted summaries.
        return report.drops().stream().filter(d->d.spot()>0 && d.spot()<=state.presetSpots
                && state.pickups!=null && state.pickups.containsKey(d.spot())).toList();
    }
    static int publicCount(Report report) {
        if (report.status()==null || report.status().presetSpots==0) return LootCompass.count(report.loot());
        return trackedDrops(report).stream().mapToInt(Book.Drop::count).sum();
    }
    private static String displayName(String raw) {
        String name=HIDDEN.matcher(Objects.toString(raw,"")).replaceAll(" ").replace('\u00a0',' ').strip();
        if (name.isBlank() || IDENTIFIER.matcher(name).find()) return "Unnamed item";
        return name.codePointCount(0,name.length())>96?name.substring(0,name.offsetByCodePoints(0,95))+"…":name;
    }
    static List<Book.Drop> publicDrops(Report report) {
        var source=trackedDrops(report);
        if (source==null || source.isEmpty() || source.size()>768) return null;
        long count=0;
        var details=new ArrayList<Book.Drop>(source.size());
        for (var row:source) {
            if (row==null || row.count()<=0 || row.spot()<0 || row.spot()>report.total()) return null;
            count+=row.count();
            details.add(new Book.Drop(row.spot(),displayName(row.name()),row.count(),row.color()&0xffffff));
        }
        if (count!=publicCount(report)) return null;
        // Leave headroom for the event header and JSON escaping inside the signed envelope.
        return JSON.toJson(details).getBytes(StandardCharsets.UTF_8).length<=250*1024?details:null;
    }
    static boolean canShareDrops(Report report) {return publicDrops(report)!=null;}
    static List<Evidence.Observation> publicContents(Result result,boolean publish) {
        if (result==null || !Boolean.TRUE.equals(result.includeContents) || result.partial==publish ||
                result.contents==null || result.contents.isEmpty() || result.contents.size()>1536 ||
                result.presetSpots<=0 || "blazing-bridges".equals(result.route)) return null;
        record Key(int spot,String name,int color) {}
        Map<Key,Evidence.Observation> rows=new LinkedHashMap<>();
        long total=0;
        for (var item:result.contents) {
            if (item==null || item.spot()<1 || item.spot()>result.presetSpots ||
                    item.count()<1 || item.left()<0 || item.left()>item.count()) return null;
            total+=item.count();
            if (total>1_000_000) return null;
            // Sanitization can collapse multiple custom display names into one label.
            var key=new Key(item.spot(),displayName(item.name()),item.color()&0xffffff);
            var old=rows.get(key);
            rows.put(key,new Evidence.Observation(key.spot,key.name,item.count()+(old==null?0:old.count()),
                    key.color,item.left()+(old==null?0:old.left())));
        }
        return List.copyOf(rows.values());
    }
    private record Ack(String state,Long startedAt) {}
    private record Last(long at,long ready,String alias,String kind) {}
    private record Observation(String kind,String route,long at,Map<String,String> signals) {}
    private record Dungeon(String id,String name,String worldName,String state,Last last,Long warningAt,Long startedAt,FieldNotes.View observation) {}
    private record Status(long now,List<Dungeon> dungeons,String latestRelease,boolean containerStats,boolean observations,boolean witherLava,
                          boolean frostEnabled,Frost.Event frost) {}
    private final String alias,endpoint;
    private final Proof proof;
    private static final Base64.Encoder B64=Base64.getUrlEncoder().withoutPadding();
    private CompletableFuture<Void> queue=CompletableFuture.completedFuture(null);
    private String session;
    private KeyPair keys;
    private long seq,expires;
    private final Executor game;
    private final HttpClient client;
    private long nextPoll;
    private final Map<String,String> seen=new HashMap<>();
    private final StartNotices starts=new StartNotices();
    private Status snapshot;
    private long receivedNanos;
    private boolean polling, pollFailed;
    private TrackerLog diagnostics;
    String releaseHint() {return snapshot==null || pollFailed?null:snapshot.latestRelease;}
    boolean supportsContents() {return snapshot!=null && snapshot.containerStats;}
    boolean supportsWitherLava() {return snapshot!=null && snapshot.witherLava;}
    boolean unavailable() {return pollFailed;}
    private volatile long observationGeneration;
    private long lastReturn;
    Executor gameThread() {return game;}
    long trackerNow() {
        return snapshot==null?0:snapshot.now+TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-receivedNanos);
    }
    boolean supportsObservations() {
        return enabled() && !pollFailed && snapshot!=null && snapshot.observations && trackerNow()-snapshot.now<65_000;
    }
    private long frostAfter;
    boolean supportsFrost() {
        return supportsObservations() && snapshot.frostEnabled && snapshot.now>=frostAfter;
    }
    Frost.Event frostEvent() {return snapshot.frost;}
    void refreshFrost() {
        frostAfter=trackerNow();
        nextPoll=0;
    }
    CompletableFuture<String> frost(Frost.Announcement announcement) {return send(announcement);}
    CompletableFuture<String> frost(Frost.Check check) {return send(check);}
    FieldNotes.View readings(String route) {
        if (supportsObservations()) for (Dungeon d:snapshot.dungeons)
            if (route.equals(d.id)) return d.observation;
        return null;
    }
    void cancelObservations() {observationGeneration++;}
    CompletableFuture<String> observe(String route,Map<String,String> signals,long ageMillis) {
        if (!supportsObservations() || signals.isEmpty() || ageMillis<0 || ageMillis>20_000)
            return CompletableFuture.completedFuture("unsupported");
        return send(new Observation("observe",route,trackerNow()-ageMillis,Map.copyOf(signals)));
    }
    CompletableFuture<String> shareBoss(BossShare.Upload upload) {
        return send(upload);
    }
    record Availability(String label,String detail,int color,String world,String sighting,String report,long scanAt) {
        Availability(String label,String detail,int color) { this(label,detail,color,"","","",0); }
    }

    Map<String,Availability> allRouteStatuses() {
        Map<String,Availability> entries=new LinkedHashMap<>();
        if (snapshot!=null) for (Dungeon d:snapshot.dungeons) entries.put(d.name,availability(d));
        return entries;
    }

    Availability availability(String id) {
        if (snapshot==null) return new Availability("Checking…","Waiting for the community tracker.",0xffbbbbbb);
        for (Dungeon d:snapshot.dungeons) if (id.equals(d.id)) return availability(d);
        return new Availability("Not tracked","No tracker support for this route yet.",0xffbbbbbb);
    }

    private Availability availability(Dungeon d) {
        long serverNow=trackerNow();
        Availability base=estimate(d,serverNow);
        String label=base.label,detail=base.detail,summary="",report="";
        int color=base.color;
        long scanAt=0;
        boolean bridges=FieldNotes.BRIDGES.equals(d.id);
        // Keep the overview and shared scan time in sync with the website.
        // The individual dungeon screens can additionally show local evidence.
        if (supportsObservations() && (bridges || FieldNotes.WITHER.equals(d.id))) {
            long now=System.currentTimeMillis();
            var view=new FieldNotes().view(now,d.observation,serverNow);
            String latest=view.latest();
            if (latest!=null) {
                scanAt=view.history().get(latest).at();
                summary=SightingText.summary(view,bridges,now);
            }
            if (bridges && d.warningAt!=null && "bedrock".equals(d.state)) {
                long age=serverNow-d.warningAt;
                if (age>=0 && age<7_200_000) {
                    label="Bedrock · "+SightingText.ago(now-age,now);
                    report="Bedrock report · "+SightingText.when(now-age,now);
                    detail=report+"\nReset time unknown.";
                }
            } else if (bridges && latest!=null && ("unknown".equals(d.state) || "estimated".equals(d.state)) &&
                    !StartNotices.recent(d.id,d.startedAt,serverNow,d.state)) {
                boolean glow=view.seenCount("glowstone")>0,rock=view.seenCount("bedrock")>0;
                label=glow && rock?"Mixed sightings":glow?"Glowstone seen":"Bedrock seen";
                detail="Last known blocks. Open Blazing Bridges for individual times.";
                color=0xffffdd88;
            }
            if (!summary.isEmpty()) detail=summary+"\n"+detail;
        }
        return new Availability(label,detail,color,Objects.toString(d.worldName,""),summary,report,scanAt);
    }

    private Availability estimate(Dungeon d,long now) {
        int mint=0xff88dd88, gold=0xffffdd88, muted=0xffbbbbbb, red=0xffff7777;
        if (pollFailed || now-snapshot.now>=65_000)
            return new Availability("No live data","Tracker unavailable. Retrying automatically.",muted);
        Last last=d.last;
        if (StartNotices.recent(d.id,d.startedAt,now,d.state))
            return new Availability("Run started","A player recently started this route. No new reset yet.",gold);
        return switch (d.state) {
            case "pending" -> new Availability("Tracking pending","This dungeon has no supported preset yet.",muted);
            case "unknown" -> new Availability("Likely unlooted","No recent clear reported. Availability is an estimate.",mint);
            case "cooldown","estimated" -> {
                if (last==null || last.ready<=0) yield new Availability("No live data","The tracker has no reset time.",muted);
                long left=(last.ready-now+999)/1000;
                if (left<=0) yield new Availability("Likely ready","The estimated respawn time has passed.",mint);
                String label=resetLabel(left);
                String detail="partial".equals(last.kind)?"Partial run reported. Some spots may still have loot.":
                        "Estimated reset after a clear"+(last.alias==null?".":" by "+last.alias+".");
                yield new Availability(label,detail,gold);
            }
            case "empty" -> new Availability("Empty container","Possibly looted. No confirmed reset time.",red);
            case "bedrock" -> new Availability("Bedrock seen","Possibly looted. No confirmed reset time.",red);
            default -> new Availability("No live data","No current report for this route.",muted);
        };
    }

    static Community create(Minecraft mc) {
        var user=mc.getUser();
        // Only the game's own session service receives Minecraft credentials.
        return new Community(user.getName(),mc::execute,"https://gatecraft.chillenzie.cz",
                hash->mc.services().sessionService().joinServer(user.getProfileId(),user.getAccessToken(),hash));
    }
    Community(String alias,Executor game,String endpoint,Proof proof) {
        this.alias=alias;
        this.game=game;
        this.endpoint=endpoint;
        this.proof=proof;
        client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER).build();
    }
    boolean enabled(){return alias!=null && alias.matches("[A-Za-z0-9_]{3,16}");}
    String alias(){return enabled()?alias:"";}
    private HttpRequest.Builder request(String path) {
        return HttpRequest.newBuilder(URI.create(endpoint+"/api/"+path)).timeout(Duration.ofSeconds(12));
    }
    private HttpResponse<String> post(String path,Object body) throws Exception {
        var req=request("v2/"+path).header("Content-Type","application/json")
                .POST(HttpRequest.BodyPublishers.ofString(JSON.toJson(body))).build();
        return client.send(req,HttpResponse.BodyHandlers.ofString());
    }
    private boolean login() throws Exception {
        var response=post("challenge",Map.of());
        if (response.statusCode()!=200) return false;
        String nonce=JSON.fromJson(response.body(),Challenge.class).nonce;
        if(nonce==null || !nonce.matches("[A-Za-z0-9_-]{43}")) return false;
        keys=KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        String key=B64.encodeToString(keys.getPublic().getEncoded());
        String purpose="gatecraft.chillenzie.cz/lootcompass/v2/"+nonce+"/"+key+"/"+alias;
        byte[] binding=MessageDigest.getInstance("SHA-256").digest(purpose.getBytes(StandardCharsets.UTF_8));
        proof.join(HexFormat.of().formatHex(binding,0,20));
        var verified=post("login",new Login(nonce,key,alias));
        if(verified.statusCode()!=200) return false;
        session=JSON.fromJson(verified.body(),Session.class).session;
        if(session==null || !session.matches("[A-Za-z0-9_-]{43}")) {session=null;return false;}
        seq=0;
        expires=System.nanoTime()+TimeUnit.MINUTES.toNanos(115);
        return true;
    }
    private String deliver(Object event,long generation) {
        try {
            for(int i=0;i<2;i++) {
                if (event instanceof Observation && generation!=observationGeneration) return "cancelled";
                if(session==null || System.nanoTime()>=expires) {
                    session=null;
                    if(!login()) return "auth";
                }
                if (event instanceof Observation && generation!=observationGeneration) return "cancelled";
                String payload=JSON.toJson(event);
                String message="lootcompass/v2/events/"+session+"/"+(++seq)+"/"+payload;
                Signature sig=Signature.getInstance("Ed25519");
                sig.initSign(keys.getPrivate());
                sig.update(message.getBytes(StandardCharsets.UTF_8));
                var response=post("events",new Signed(session,seq,payload,B64.encodeToString(sig.sign())));
                if(response.statusCode()==401){session=null;continue;}
                if(response.statusCode()==409) return "conflict";
                if(response.statusCode()!=200) return "failed";
                var ack=JSON.fromJson(response.body(),Ack.class);
                if (event instanceof Event e && e.announce!=null && "start".equals(ack.state) && ack.startedAt!=null)
                    starts.remember(e.route,ack.startedAt);
                return ack.state;
            }
        } catch(Exception ignored) {return "offline";}
        return "auth";
    }
    private synchronized CompletableFuture<String> send(Object event) {
        // Serialize the signed requests so a warning cannot overtake the start.
        long generation=observationGeneration;
        var future=queue.thenApplyAsync(_->deliver(event,generation));
        queue=future.handle((_,_)->null);
        if (diagnostics!=null && diagnostics.enabled() && event instanceof Event e) {
            diagnostics.event("Run upload queued "+e.kind);
            future.whenCompleteAsync((state,error)->diagnostics.result(e.kind,error==null?state:"failed"),game);
        }
        return future;
    }
    static String resetLabel(long seconds) {
        return seconds>=3600
                ?String.format(Locale.ROOT,"Reset %d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60)
                :String.format(Locale.ROOT,"Reset %02d:%02d",seconds/60,seconds%60);
    }
    void begin(Evidence e,Consumer<String> feedback) {
        if(e.route==null || e.started || !e.fresh) return;
        e.started=true;
        // Distinguish revised layouts from clients that predate the change.
        Integer spots="chaos-maze".equals(e.route) || "wither-dungeon".equals(e.route)?e.spots:null;
        Boolean announce=StartNotices.supported(e.route)?Boolean.TRUE:null;
        if (announce!=null) starts.pending(e.route);
        send(new Event(e.id,e.route,"start",null,null,null,null,spots,null,announce,null)).thenAcceptAsync(state->{
            if (announce!=null) starts.settled(e.route);
            if (!"start".equals(state)) {
                e.started=false;
                feedback.accept("Loot Compass • Online start failed. Local only. Reset to try again.");
            }
        },game);
    }
    void warn(Evidence e,String kind) {
        if(e.started) send(new Event(e.id,e.route,kind,null,null,null)).thenRunAsync(()->nextPoll=0,game);
    }
    void submit(Report report,boolean publish,Runnable save) {
        Result result=report.status();
        if (!enabled() || result==null || result.id==null || result.busy || result.shared ||
            result.reason!=null || result.accepted!=publish || (publish && result.partial)) return;
        // A late clear would move the cooldown into the future. Late sharing of accepted runs is fine.
        if (!publish && Math.abs(System.currentTimeMillis()-report.time())>90000) {
            result.reason="Status expired";save.run();return;
        }
        result.error=null;
        result.busy=true;
        var event=publish?new Event(result.id,result.route,result.anonymous?"share-anonymous":"share",
                report.ticks(),publicCount(report),null,Boolean.TRUE.equals(result.includeDrops)?publicDrops(report):null,null,null,null,null):
                new Event(result.id,result.route,result.partial?"partial":"clear",null,null,
                        result.partial?result.missing:null,null,null,result.ages(System.currentTimeMillis()),null,null);
        var contents=publicContents(result,publish);
        if (contents!=null) {
            var detailed=new Event(event.id,event.route,event.kind,event.ticks,event.items,event.missing,
                    event.drops,event.spots,event.ages,event.announce,contents);
            // Preserve the timer/score even if an exceptionally large inventory exceeds the signed payload limit.
            if (JSON.toJson(detailed).getBytes(StandardCharsets.UTF_8).length<=255*1024) event=detailed;
        }
        send(event).whenCompleteAsync((state,err)->{
            result.busy=false;
            if (err!=null || state==null) result.error="Offline";
            else switch(state) {
                case "clear","partial" -> result.accepted=true;
                case "shared" -> result.shared=true;
                case "cooldown" -> result.reason="Cooldown active";
                case "auth" -> result.error="Login failed";
                case "offline" -> result.error="Offline";
                case "conflict" -> result.reason="Run unavailable";
                default -> result.error="Server busy";
            }
            if (result.accepted || "cooldown".equals(state)) nextPoll=0;
            save.run();
        },game);
    }
    void poll(TrackerLog log,Consumer<String> announce) {
        diagnostics=log;
        if (!enabled() || polling || System.currentTimeMillis()<nextPoll) return;
        polling=true;
        nextPoll=System.currentTimeMillis()+30000;
        client.sendAsync(request("v1/status?include=pending&history=1").GET().build(),HttpResponse.BodyHandlers.ofString())
            .thenApply(r->r.statusCode()==200?JSON.fromJson(r.body(),Status.class):null)
            .whenCompleteAsync((status,error)->{
                polling=false;
                pollFailed=error!=null || status==null || status.now<=0 || status.dungeons==null ||
                        status.dungeons.stream().anyMatch(d->d==null || d.id==null || d.name==null || d.state==null);
                log.poll(!pollFailed,!pollFailed && status.observations);
                if(pollFailed) return;
                var previous=readings(FieldNotes.BRIDGES);
                snapshot=status;
                receivedNanos=System.nanoTime();
                var current=readings(FieldNotes.BRIDGES);
                if (previous!=null && previous.signals()!=null && current!=null && current.signals()!=null) {
                    int returned=0;
                    for (int i=1;i<=20;i++) {
                        var before=previous.signals().get("g"+i);
                        var after=current.signals().get("g"+i);
                        if (before!=null && after!=null && "bedrock".equals(before.value()) && "glowstone".equals(after.value())
                                && after.at()>before.at() && after.fresh(status.now)) returned++;
                    }
                    long at=current.returnedAt()==null?0:current.returnedAt();
                    if (returned>0) announce.accept("Blazing Bridges • Glowstone is back at "+returned+(returned==1?" spot.":" spots."));
                    else if (at>lastReturn && at<=status.now && status.now-at<=90_000)
                        announce.accept("Blazing Bridges • A player spotted glowstone returning.");
                }
                if (current!=null && current.returnedAt()!=null) lastReturn=Math.max(lastReturn,current.returnedAt());
                for (Dungeon d:status.dungeons) {
                    Last last=d.last;
                    String stamp=d.state+"/"+(last==null?0:last.at)+"/"+d.warningAt;
                    String prior=seen.put(d.id,stamp);
                    // A brief start notice must not replay the old reset message when it expires.
                    if (StartNotices.recent(d.id,d.startedAt,status.now,d.state)) {
                        if (starts.first(d.id,d.startedAt)) announce.accept(d.name+" • Someone started a loot run.");
                        continue;
                    }
                    if (stamp.equals(prior)) continue;
                    String by=last!=null && last.alias!=null?" • Last run by "+last.alias:"";
                    switch (d.state) {
                        case "estimated" -> announce.accept(d.name+" • Likely ready to loot"+by);
                        case "cooldown" -> {
                            if(last!=null) announce.accept(d.name+" • Reset in about "+
                                    Math.max(1,(last.ready-status.now+59999)/60000)+" min"+by);
                        }
                        case "empty","bedrock" -> announce.accept(d.name+" • Possibly looted • Reset unknown");
                    }
                }
            },game);
    }
}
