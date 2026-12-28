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
    static final String LOADER=switch (Platform.ID) {
        case "forge" -> "Forge";
        case "neoforge" -> "NeoForge";
        default -> "Fabric";
    };
    static final String REPO="kibubek/gc-lootruns-mod";
    private static final URI API=URI.create("https://api.github.com/repos/"+REPO+"/releases?per_page=30");
    private static final Pattern VERSION=Pattern.compile("(?:0|[1-9][0-9]{0,8})(?:\\.(?:0|[1-9][0-9]{0,8})){2}");
    private static final long MINUTE=60_000L,HOUR=60*MINUTE;
    private record Asset(String name,String state,long size,String digest) {}
    private record Release(String tag_name,boolean draft,boolean prerelease,Asset[] assets) {}
    private record Result(Download candidate,boolean limited) {}
    record Download(String version,String name,long size,String digest) {
        boolean matches(String minecraft) {
            if (!VERSION.matcher(version).matches() || !minecraft.matches("[0-9]+(\\.[0-9]+)+")) return false;
            String suffix=version+"+mc"+minecraft+".jar";
            return ("lootcompass-"+Platform.ID+"-"+suffix).equals(name) ||
                    ("fabric".equals(Platform.ID) && ("lootcompass-"+suffix).equals(name));
        }
        boolean installable(String minecraft) {
            if (!JarUpdate.SUPPORTED) return false;
            return matches(minecraft) && size>0 && size<=16*1024*1024 &&
                    digest!=null && digest.matches("sha256:[0-9a-f]{64}");
        }
        URI url(String minecraft) {
            if (!installable(minecraft)) throw new IllegalArgumentException("Unverified release");
            return JarUpdate.url(this);
        }
    }
    record Response(int code,String body) {}
    enum State { IDLE, CHECKING, CURRENT, AVAILABLE, FAILED, LIMITED, DOWNLOADING, READY, INSTALL_FAILED }
    final String installed,minecraft;
    private final Supplier<Response> lookup;
    private final LongSupplier clock;
    private long automaticAt=Long.MIN_VALUE,manualAt=Long.MIN_VALUE;
    private long hintAt=Long.MIN_VALUE;
    private String checkedHint;
    private boolean retryHint;
    private State state=State.IDLE;
    private Download available;
    private String announced;
    private String failure;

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
            var response=client.send(request,HttpResponse.BodyHandlers.limiting(
                    HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8),4*1024*1024));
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
    static Download latest(String json,String minecraft) {
        var releases=new Gson().fromJson(json,Release[].class);
        Download best=null;
        if (releases==null) return null;
        for (Release r:releases) {
            if (r==null || r.draft || r.prerelease || r.tag_name==null || !r.tag_name.startsWith("v") || r.assets==null) continue;
            String version=r.tag_name.substring(1);
            if (!VERSION.matcher(version).matches() || best!=null && compare(version,best.version)<=0) continue;
            for (Asset a:r.assets) {
                if (a==null || !"uploaded".equals(a.state) || a.size<=0) continue;
                var asset=new Download(version,a.name,a.size,a.digest);
                if (asset.matches(minecraft)) {
                    best=asset;
                    break;
                }
            }
        }
        return best;
    }
    static URI releaseUrl(String version) {
        if (!VERSION.matcher(version).matches()) throw new IllegalArgumentException("Invalid release version");
        if (!JarUpdate.SUPPORTED) return URI.create("https://www.curseforge.com/minecraft/mc-mods/gatecraft-loot-runs/files/all");
        return githubRelease(version);
    }
    static URI githubRelease(String version) {
        if (!VERSION.matcher(version).matches()) throw new IllegalArgumentException("Invalid release version");
        return URI.create("https://github.com/"+REPO+"/releases/tag/v"+version);
    }
    URI releaseUrl() {return releaseUrl(available());}
    String available() {return available==null?null:available.version;}
    Download download() {return available;}
    boolean pending() {return state==State.DOWNLOADING || state==State.READY;}
    String failure() {return failure;}
    State state() {return state;}
    String takeNotice() {
        if (available==null || pending() || available.version.equals(announced)) return null;
        announced=available.version;
        return announced;
    }
    void install(Executor game,Download confirmed,Consumer<String> notify) {
        if (!JarUpdate.SUPPORTED) return;
        if (confirmed==null || confirmed!=available || !confirmed.installable(minecraft) ||
                state==State.CHECKING || pending() || compare(confirmed.version,installed)<=0) return;
        state=State.DOWNLOADING;
        announced=confirmed.version;
        CompletableFuture.runAsync(()->{
            try { JarUpdate.prepare(confirmed,installed,minecraft); }
            catch (Exception e) { throw new CompletionException(e); }
        }).whenCompleteAsync((_,error)->{
            if (error==null) {
                state=State.READY;
                notify.accept("Version "+confirmed.version+" is ready. Quit Minecraft to install.");
            } else {
                state=State.INSTALL_FAILED;
                failure=error.getCause() instanceof JarUpdate.Refused reason ? reason.getMessage() :
                        "Could not prepare the update. Try again later.";
                notify.accept(failure);
            }
        },game);
    }
    int waitSeconds() {
        long now=clock.getAsLong();
        return now>=manualAt?0:(int)((manualAt-now+999)/1000);
    }
    void check(Executor game,boolean manual) {
        check(game,manual,null);
    }
    // The tracker can request an earlier lookup. Only GitHub can supply a release or a JAR.
    void checkAutomatically(Executor game,String hint) {
        check(game,false,hint);
    }
    private void check(Executor game,boolean manual,String hint) {
        if (pending() || state==State.CHECKING) return;
        long start=clock.getAsLong();
        if (manual) {
            if (start<manualAt) return;
        } else if (start<automaticAt) {
            if (start<hintAt || hint==null || hint.equals(checkedHint) && !retryHint) return;
            if (!VERSION.matcher(hint).matches() || !VERSION.matcher(installed).matches() ||
                    compare(hint,installed)<=0 || available!=null && compare(hint,available.version)<=0) {
                checkedHint=hint;
                retryHint=false;
                return;
            }
        }
        state=State.CHECKING;
        CompletableFuture.supplyAsync(()->{
            Response response=lookup.get();
            if (response.code==403 || response.code==429) return new Result(null,true);
            if (response.code!=200 || !VERSION.matcher(installed).matches()) return null;
            return new Result(latest(response.body,minecraft),false);
        }).whenCompleteAsync((result,error)->{
            long now=clock.getAsLong();
            manualAt=now+MINUTE;
            if (error!=null || result==null || (!result.limited && result.candidate==null)) {
                hintAt=automaticAt=now+HOUR;
                state=State.FAILED;
            } else if (result.limited) {
                hintAt=manualAt=automaticAt=now+HOUR;
                state=State.LIMITED;
            } else {
                automaticAt=now+6*HOUR;
                available=compare(result.candidate.version,installed)>0?result.candidate:null;
                // A just-published tag can reach the tracker before the GitHub API. Retry once,
                // then fall back to the normal schedule for incompatible releases.
                retryHint=hint!=null && !hint.equals(checkedHint) && VERSION.matcher(hint).matches()
                        && compare(hint,result.candidate.version)>0;
                checkedHint=hint;
                hintAt=now+(retryHint?MINUTE:30_000L);
                state=available!=null?State.AVAILABLE:State.CURRENT;
            }
        },game);
    }
}
