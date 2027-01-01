package cz.lootcompass;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import static java.nio.charset.StandardCharsets.UTF_8;

final class ObservationTransportChecks {
    private static final String ROUTE="blazing-bridges";
    private static final String SESSION="s".repeat(43);
    private static final long NOW=1_800_000_000_000L;

    // Let the test thread play the role of the game executor, including poll callbacks.
    private static void poll(Community client,BlockingQueue<Runnable> game,List<String> chat,TrackerLog log) throws Exception {
        var due=Community.class.getDeclaredField("nextPoll");
        due.setAccessible(true);
        due.setLong(client,0L);
        var polling=Community.class.getDeclaredField("polling");
        polling.setAccessible(true);
        client.poll(log,chat::add);
        while (polling.getBoolean(client))
            Objects.requireNonNull(game.poll(10,TimeUnit.SECONDS),"No status callback").run();
    }

    static void run() throws Exception {
        var server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        var posts=new LinkedBlockingQueue<JsonObject>();
        var paths=new LinkedBlockingQueue<String>();
        var reads=new AtomicInteger();
        server.createContext("/api/",exchange->{
            try (exchange) {
                var path=exchange.getRequestURI().getPath();
                boolean boss=false;
                if (exchange.getRequestMethod().equals("POST")) {
                    paths.add(path);
                    var body=new String(exchange.getRequestBody().readAllBytes(),UTF_8);
                    var message=JsonParser.parseString(body).getAsJsonObject();
                    posts.add(message);
                    boss=message.has("payload") && message.get("payload").getAsString().contains("boss-loot");
                }
                String json=switch(path) {
                    case "/api/v1/status" -> {
                        assert "include=pending&history=1&names=2".equals(exchange.getRequestURI().getQuery());
                        int n=reads.incrementAndGet();
                        // First reply simulates a tracker without observation support.
                        long now=NOW+30_000L*n;
                        if (n>=5) yield """
                            {"now":%d,"observations":true,"frostEnabled":true,"dungeons":[],
                             "frost":{"type":"tree","at":%d,"x":814,"y":70,"z":-594}}
                            """.formatted(now,NOW+130000);
                        String observation=n==1?"":"""
                            ,"observation":{"signals":{"g1":{"value":"%s","at":%d}}}
                            """.formatted(n==2?"bedrock":"glowstone",now);
                        if (n>=4) observation="""
                            ,"observation":{"signals":{},"history":{"g1":{"value":"bedrock","at":%d,"until":%d}}},
                             "warningAt":%d
                            """.formatted(now-38*60000,now+82*60000,now-3*60000);
                        yield """
                            {"now":%d,%s"dungeons":[{"name":"Blaze Bridges","id":"blazing-bridges","state":"%s"%s}]}
                            """.formatted(now,n==1?"":n==2?"\"observations\":true,":"\"observations\":true,\"witherLava\":true,",n>=4?"bedrock":"unknown",observation);
                    }
                    case "/api/v2/challenge" -> "{\"nonce\":\""+"n".repeat(43)+"\"}";
                    case "/api/v2/login" -> "{\"session\":\""+SESSION+"\"}";
                    case "/api/v2/events" -> boss?"{\"state\":\"shared\"}":"{\"state\":\"observed\"}";
                    default -> "{}";
                };
                byte[] bytes=json.getBytes(UTF_8);
                exchange.sendResponseHeaders(200,bytes.length);
                exchange.getResponseBody().write(bytes);
            }
        });
        server.start();
        try {
            var game=new LinkedBlockingQueue<Runnable>();
            var chat=new ArrayList<String>();
            var bindings=new ArrayList<String>();
            var client=new Community("ScoutTest",game::add,"http://127.0.0.1:"+server.getAddress().getPort(),bindings::add);
            var signals=Map.of("g1","glowstone","g20","bedrock");
            var lines=new ArrayList<String>();
            var log=new TrackerLog(lines::add);
            log.idle();
            log.scan("disabled");
            for (int i=0;i<2;i++) {
                if (i==1) poll(client,game,chat,log);
                assert !client.supportsObservations();
                assert "unsupported".equals(client.observe(ROUTE,signals,0).get(5,TimeUnit.SECONDS));
                assert paths.isEmpty() && bindings.isEmpty();
            }
            assert lines.isEmpty();
            log.enable(true);
            log.idle();
            log.idle();
            log.scan("test");
            log.scan("test");
            assert lines.stream().filter(s->s.startsWith("Scan paused")).count()==1;
            assert Collections.frequency(lines,"Scan test")==2;
            poll(client,game,chat,log);
            assert lines.getLast().startsWith("Status check OK");
            assert client.supportsObservations() && chat.isEmpty();
            long start=System.nanoTime();
            var result=client.observe(ROUTE,signals,8000);
            // Some implementations also run an acknowledgment callback on the game thread.
            while (!result.isDone() && System.nanoTime()-start<TimeUnit.SECONDS.toNanos(12)) {
                var callback=game.poll(20,TimeUnit.MILLISECONDS);
                if (callback!=null) callback.run();
            }
            assert "observed".equals(result.get(1,TimeUnit.SECONDS));
            assert List.copyOf(paths).equals(List.of("/api/v2/challenge","/api/v2/login","/api/v2/events"));
            assert bindings.size()==1 && bindings.getFirst().matches("[0-9a-f]{40}");
            var challenge=posts.remove();
            assert challenge.size()==0;
            var login=posts.remove();
            assert login.get("name").getAsString().equals("ScoutTest");
            var signed=posts.remove();
            assert signed.keySet().equals(Set.of("session","seq","payload","signature"));
            assert signed.get("session").getAsString().equals(SESSION) && signed.get("seq").getAsLong()==1;
            String payload=signed.get("payload").getAsString();
            var decoder=Base64.getUrlDecoder();
            var key=new X509EncodedKeySpec(decoder.decode(login.get("key").getAsString()));
            var verify=Signature.getInstance("Ed25519");
            verify.initVerify(KeyFactory.getInstance("Ed25519").generatePublic(key));
            verify.update(("lootcompass/v2/events/"+SESSION+"/1/"+payload).getBytes(UTF_8));
            assert verify.verify(decoder.decode(signed.get("signature").getAsString()));
            var event=JsonParser.parseString(payload).getAsJsonObject();
            assert event.keySet().equals(Set.of("kind","route","signals","at"));
            assert "observe".equals(event.get("kind").getAsString()) && ROUTE.equals(event.get("route").getAsString());
            assert event.get("signals").equals(JsonParser.parseString("{\"g1\":\"glowstone\",\"g20\":\"bedrock\"}"));
            long at=event.get("at").getAsLong();
            assert at>=NOW+52_000 && at<=NOW+52_000+TimeUnit.NANOSECONDS.toMillis(System.nanoTime()-start)+1000;
            var field=new FieldNotes();
            field.see("g2","bedrock",NOW);
            field.flush(client,ROUTE,NOW,log);
            assert lines.getLast().equals("Upload queued blazing-bridges {g2=bedrock}");
            Objects.requireNonNull(game.poll(10,TimeUnit.SECONDS),"No upload callback").run();
            assert lines.getLast().equals("Upload result blazing-bridges observed");
            posts.remove(); // The second observation
            var wither=new FieldNotes();
            wither.see("lava","filled",NOW);
            wither.see("gate","closed",NOW);
            assert !client.supportsWitherLava();
            wither.flush(client,FieldNotes.WITHER,NOW,log);
            Objects.requireNonNull(game.poll(10,TimeUnit.SECONDS),"No legacy upload callback").run();
            var legacy=JsonParser.parseString(posts.remove().get("payload").getAsString()).getAsJsonObject();
            assert legacy.get("signals").equals(JsonParser.parseString("{\"gate\":\"closed\"}"));
            for (boolean detailed:List.of(true,false)) {
                var boss=new BossShare.Upload("boss-loot","wither-boss",(detailed?"d":"b").repeat(32),NOW,2,true,
                        detailed?List.of(new Book.Drop(1,"Wither Fragment",2,0xaa55ff)):null);
                assert "shared".equals(client.shareBoss(boss).get(5,TimeUnit.SECONDS));
                var envelope=posts.remove();
                String body=envelope.get("payload").getAsString();
                var receipt=JsonParser.parseString(body).getAsJsonObject();
                assert !body.contains("ScoutTest") && receipt.get("anonymous").getAsBoolean();
                assert receipt.keySet().equals(detailed?Set.of("kind","route","id","at","items","anonymous","drops"):
                        Set.of("kind","route","id","at","items","anonymous"));
                assert body.contains("Wither Fragment")==detailed;
                verify.update(("lootcompass/v2/events/"+SESSION+"/"+envelope.get("seq").getAsLong()+"/"+body).getBytes(UTF_8));
                assert verify.verify(decoder.decode(envelope.get("signature").getAsString()));
            }
            log.result(ROUTE,"secret response body");
            assert lines.stream().noneMatch(s->s.contains("secret") || s.contains("ScoutTest") || s.contains(SESSION));
            log.enable(false);
            int count=lines.size();
            log.bossBar("furious");
            log.scan("disabled");
            poll(client,game,chat,log);
            assert client.supportsWitherLava();
            wither.flush(client,FieldNotes.WITHER,NOW+8000,log);
            Objects.requireNonNull(game.poll(10,TimeUnit.SECONDS),"No lava upload callback").run();
            var lava=posts.remove();
            String body=lava.get("payload").getAsString();
            var reading=JsonParser.parseString(body).getAsJsonObject();
            assert FieldNotes.WITHER.equals(reading.get("route").getAsString());
            assert reading.get("signals").equals(JsonParser.parseString("{\"lava\":\"filled\"}"));
            verify.update(("lootcompass/v2/events/"+SESSION+"/"+lava.get("seq").getAsLong()+"/"+body).getBytes(UTF_8));
            assert verify.verify(decoder.decode(lava.get("signature").getAsString()));
            poll(client,game,chat,log);
            assert lines.size()==count;
            assert chat.size()==2 && chat.getFirst().contains("Glowstone is back") && chat.getLast().contains("Possibly looted") : chat;
            var status=client.availability(ROUTE);
            assert status.sighting().contains("38m ago") && status.sighting().contains("1 bedrock");
            assert status.report().contains("3m ago") && status.label().contains("3m ago");
            assert !client.supportsFrost();
            var frost=new Frost();
            frost.system(FrostChecks.ELSA,null,log);
            frost.tick(null,false,client,log,false);
            assert posts.isEmpty();
            poll(client,game,chat,log);
            assert client.supportsFrost() && client.frostEvent().type().equals("tree");
            Thread.sleep(510); // wait for the announcement to settle
            frost.tick(null,false,client,log,false);
            Objects.requireNonNull(game.poll(10,TimeUnit.SECONDS),"No Frost announcement callback").run();
            var spawn=JsonParser.parseString(posts.remove().get("payload").getAsString()).getAsJsonObject();
            assert spawn.keySet().equals(Set.of("kind","type","x","y","z","at"));
            assert spawn.get("type").getAsString().equals("elsa") && spawn.get("z").getAsInt()==-339;
            assert !client.supportsFrost();
            poll(client,game,chat,log);
            frost.tick(null,false,client,log,false);
            var pos=new net.minecraft.core.BlockPos(815,70,-594);
            frost.record("found",pos);
            frost.record("stocked",pos);
            frost.record("empty",pos);
            frost.record("found",pos);
            frost.record("stocked",pos.east(25));
            var jewels=List.of(new Frost.Item("Gem",2,1234));
            frost.record("partial",pos.north(),jewels);
            frost.tick(null,false,client,log,false);
            Objects.requireNonNull(game.poll(10,TimeUnit.SECONDS),"No Frost chest callback").run();
            var check=JsonParser.parseString(posts.remove().get("payload").getAsString()).getAsJsonObject();
            assert check.keySet().equals(Set.of("kind","spawnAt","at","chests"));
            assert check.get("spawnAt").getAsLong()==NOW+130000;
            assert check.get("chests").equals(JsonParser.parseString("""
                    [{"dx":1,"dy":0,"dz":0,"state":"empty"},{"dx":1,"dy":0,"dz":-1,"state":"partial"}]
                    """));
            frost.tick(null,false,client,log,true);
            assert posts.isEmpty();
            var sharing=new Frost();
            sharing.tick(null,false,client,log,true);
            sharing.record("stocked",pos,List.of(new Frost.Item("Gem",4,1234)));
            sharing.record("partial",pos,jewels);
            sharing.tick(null,false,client,log,true);
            Objects.requireNonNull(game.poll(10,TimeUnit.SECONDS),"No Frost items callback").run();
            var detailed=JsonParser.parseString(posts.remove().get("payload").getAsString()).getAsJsonObject();
            assert detailed.get("chests").equals(JsonParser.parseString("""
                    [{"dx":1,"dy":0,"dz":0,"state":"partial","items":[{"name":"Gem","count":2,"color":1234}]}]
                    """));
            System.out.println("OK: signed Frost spawn, no chat or player position, deduplicated copper checks");
            System.out.println("OK: signed observations over loopback, old tracker stays silent, one glowstone return notice");
        } finally {
            server.stop(0);
        }
    }
}
