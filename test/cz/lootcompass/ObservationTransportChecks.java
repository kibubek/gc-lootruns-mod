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
    private static void poll(Community client,BlockingQueue<Runnable> game,List<String> chat) throws Exception {
        var due=Community.class.getDeclaredField("nextPoll");
        due.setAccessible(true);
        due.setLong(client,0L);
        var polling=Community.class.getDeclaredField("polling");
        polling.setAccessible(true);
        client.poll(chat::add);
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
                if (exchange.getRequestMethod().equals("POST")) {
                    paths.add(path);
                    var body=new String(exchange.getRequestBody().readAllBytes(),UTF_8);
                    posts.add(JsonParser.parseString(body).getAsJsonObject());
                }
                String json=switch(path) {
                    case "/api/v1/status" -> {
                        int n=reads.incrementAndGet();
                        // First reply simulates a tracker without observation support.
                        long now=NOW+30_000L*n;
                        String observation=n==1?"":"""
                            ,"observation":{"signals":{"g1":{"value":"%s","at":%d}}}
                            """.formatted(n==2?"bedrock":"glowstone",now);
                        yield """
                            {"now":%d,%s"dungeons":[{"name":"Blazing Bridges","id":"blazing-bridges","state":"unknown"%s}]}
                            """.formatted(now,n==1?"":"\"observations\":true,",observation);
                    }
                    case "/api/v2/challenge" -> "{\"nonce\":\""+"n".repeat(43)+"\"}";
                    case "/api/v2/login" -> "{\"session\":\""+SESSION+"\"}";
                    case "/api/v2/events" -> "{\"state\":\"observed\"}";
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
            for (int i=0;i<2;i++) {
                if (i==1) poll(client,game,chat);
                assert !client.supportsObservations();
                assert "unsupported".equals(client.observe(ROUTE,signals,0).get(5,TimeUnit.SECONDS));
                assert paths.isEmpty() && bindings.isEmpty();
            }
            poll(client,game,chat);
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
            poll(client,game,chat);
            poll(client,game,chat);
            assert chat.size()==1 && chat.getFirst().contains("Blazing Bridges") : chat;
            System.out.println("OK: signed observations over loopback, old tracker stays silent, one glowstone return notice");
        } finally {
            server.stop(0);
        }
    }
}
