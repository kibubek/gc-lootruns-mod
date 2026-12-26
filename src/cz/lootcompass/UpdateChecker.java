package cz.lootcompass;

import com.google.gson.Gson;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.*;
import java.util.function.*;
import java.util.regex.Pattern;

/** Game-thread state. Only the public release lookup and parsing run off-thread. */
final class UpdateChecker {
    private static final String REPO="kibubek/gc-lootruns-mod";
    private static final URI API=URI.create("https://api.github.com/repos/"+REPO+"/releases?per_page=30");
    private static final Pattern VERSION=Pattern.compile("(?:0|[1-9][0-9]{0,8})(?:\\.(?:0|[1-9][0-9]{0,8})){2}");
    private static final long MINUTE=60_000L,HOUR=60*MINUTE;
    private record Asset(String name,String state,long size) {}
    private record Release(String tag_name,boolean draft,boolean prerelease,Asset[] assets) {}
    record Response(int code,String body) {}
    enum State { IDLE, CHECKING, CURRENT, AVAILABLE, FAILED, LIMITED }
    final String installed,minecraft;
    private final Supplier<Response> lookup;
    private final LongSupplier clock;
    private long automaticAt=Long.MIN_VALUE,manualAt=Long.MIN_VALUE;
    private State state=State.IDLE;
    private String available,announced;

    UpdateChecker(String installed,String minecraft) {
        this(installed,minecraft,UpdateChecker::fetch,()->TimeUnit.NANOSECONDS.toMillis(System.nanoTime()));
    }
    UpdateChecker(String installed,String minecraft,Supplier<Response> lookup,LongSupplier clock) {
        this.installed=installed.split("\\+",2)[0];
        this.minecraft=minecraft;
        this.lookup=lookup;
        this.clock=clock;
    }
    private static Response fetch() {
        var request=HttpRequest.newBuilder(API).timeout(Duration.ofSeconds(12))
                .header("Accept","application/vnd.github+json").header("User-Agent","LootCompass-UpdateCheck")
                .GET().build();
        try (var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER).build()) {
            var response=client.send(request,HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            return new Response(response.statusCode(),response.body());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Response(0,null);
        } catch (java.io.IOException e) {
            return new Response(0,null);
        }
    }

    static int compare(String a,String b) {
        String[] x=a.split("\\."),y=b.split("\\.");
        for (int i=0;i<3;i++) {
            int diff=Integer.compare(Integer.parseInt(x[i]),Integer.parseInt(y[i]));
            if (diff!=0) return diff;
        }
        return 0;
    }
    // A newer release for a different game version must not hide a compatible update.
    static String latest(String json,String minecraft) {
        var releases=new Gson().fromJson(json,Release[].class);
        String best=null;
        if (releases==null) return null;
        for (Release r:releases) {
            if (r==null || r.draft || r.prerelease || r.tag_name==null || !r.tag_name.startsWith("v") || r.assets==null) continue;
            String version=r.tag_name.substring(1);
            if (!VERSION.matcher(version).matches() || best!=null && compare(version,best)<=0) continue;
            String suffix=version+"+mc"+minecraft+".jar";
            for (Asset a:r.assets) {
                if (a!=null && "uploaded".equals(a.state) && a.size>0 &&
                        (("lootcompass-"+suffix).equals(a.name) || ("lootcompass-fabric-"+suffix).equals(a.name))) {
                    best=version;
                    break;
                }
            }
        }
        return best;
    }
    static URI releaseUrl(String version) {
        if (!VERSION.matcher(version).matches()) throw new IllegalArgumentException("Invalid release version");
        return URI.create("https://github.com/"+REPO+"/releases/tag/v"+version);
    }
    URI releaseUrl() {return releaseUrl(available);}
    String available() {return available;}
    State state() {return state;}
    String takeNotice() {
        if (available==null || available.equals(announced)) return null;
        announced=available;
        return available;
    }
    int waitSeconds() {
        long now=clock.getAsLong();
        return now>=manualAt?0:(int)((manualAt-now+999)/1000);
    }
    void check(Executor game,boolean manual) {
        if (state==State.CHECKING || clock.getAsLong()<(manual?manualAt:automaticAt)) return;
        state=State.CHECKING;
        CompletableFuture.supplyAsync(()->{
            Response response=lookup.get();
            if (response.code==403 || response.code==429) return "limited";
            if (response.code!=200 || !VERSION.matcher(installed).matches()) return null;
            return latest(response.body,minecraft);
        }).whenCompleteAsync((version,error)->{
            long now=clock.getAsLong();
            manualAt=now+MINUTE;
            if (error!=null || version==null) {
                automaticAt=now+HOUR;
                state=State.FAILED;
            } else if ("limited".equals(version)) {
                manualAt=automaticAt=now+HOUR;
                state=State.LIMITED;
            } else {
                automaticAt=now+6*HOUR;
                available=compare(version,installed)>0?version:null;
                state=available!=null?State.AVAILABLE:State.CURRENT;
            }
        },game);
    }
}
