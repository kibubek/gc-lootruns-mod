package cz.lootcompass;

import com.google.gson.JsonParser;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.util.Set;
import java.util.zip.ZipFile;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.ModOrigin;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Downloads only the exact GitHub asset the player confirmed. Runs off the render thread. */
final class JarUpdate {
    static final class Refused extends IOException {
        private static final long serialVersionUID=1;
        Refused(String reason) { super(reason); }
    }
    interface Dependencies { boolean meets(String id,String requirement) throws Exception; }

    static void prepare(UpdateChecker.Download release,String current,String minecraft) throws Exception {
        var loader=FabricLoader.getInstance();
        var origin=loader.getModContainer("lootcompass").orElseThrow().getOrigin();
        if (origin.getKind()!=ModOrigin.Kind.PATH || origin.getPaths().size()!=1)
            throw new Refused("This installation needs a manual update.");
        prepare(loader.getGameDir(),origin.getPaths().getFirst(),release,current,minecraft,(id,requirement)->{
            var mod=loader.getModContainer(id);
            return mod.isPresent() && VersionPredicate.parse(requirement).test(mod.get().getMetadata().getVersion());
        });
    }

    static void prepare(Path game,Path origin,UpdateChecker.Download release,String current,
                        String minecraft,Dependencies dependencies) throws Exception {
        if (!release.installable(minecraft) || UpdateChecker.compare(release.version(),current)<=0)
            throw new Refused("No compatible upgrade found.");
        Path mods=game.toAbsolutePath().normalize().resolve("mods");
        Path source=origin.toAbsolutePath().normalize();
        String oldName=source.getFileName().toString();
        if (!source.getParent().equals(mods)) throw new Refused("Install Loot Compass directly in mods.");
        try { ExitInstaller.validatePaths(mods,oldName,release.name()); }
        catch (IOException e) { throw new Refused("Check for duplicate or renamed JARs in mods."); }
        String oldHash=ExitInstaller.sha256(source);
        inspect(source,current,minecraft,null);
        byte[] bytes=download(release,minecraft);
        Path root=mods.resolveSibling("lootcompass-updates");
        if (Files.notExists(root,NOFOLLOW_LINKS)) Files.createDirectory(root);
        if (!Files.isDirectory(root,NOFOLLOW_LINKS)) throw new Refused("Cannot use the update folder.");
        Path job=Files.createTempDirectory(root,"job-");
        Path staged=job.resolve("download.part");
        try {
            Files.write(staged,bytes,StandardOpenOption.CREATE_NEW);
            verify(staged,release,minecraft,dependencies);
            ExitInstaller.launch(job,oldName,release.name(),oldHash,release.digest().substring(7));
        } catch (Exception failure) {
            Files.deleteIfExists(staged);
            throw failure;
        }
    }

    static boolean trustedRedirect(URI uri) {
        return "https".equals(uri.getScheme()) && uri.getUserInfo()==null && uri.getPort()==-1 &&
                uri.getHost()!=null && Set.of("release-assets.githubusercontent.com",
                "objects.githubusercontent.com").contains(uri.getHost());
    }

    private static byte[] download(UpdateChecker.Download release,String minecraft) throws Exception {
        URI url=release.url(minecraft);
        try (var client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8))
                .followRedirects(HttpClient.Redirect.NEVER).build()) {
            for (int attempt=0;attempt<3;attempt++) {
                var request=HttpRequest.newBuilder(url).timeout(Duration.ofSeconds(45))
                        .header("User-Agent","LootCompass-Update").GET().build();
                var response=client.send(request,HttpResponse.BodyHandlers.limiting(
                        HttpResponse.BodyHandlers.ofByteArray(),release.size()));
                if (response.statusCode()==200 && response.body().length==release.size()) return response.body();
                if (!Set.of(301,302,303,307,308).contains(response.statusCode())) break;
                url=URI.create(response.headers().firstValue("Location").orElse(""));
                if (!trustedRedirect(url)) throw new Refused("Unexpected download location. Update stopped.");
            }
        }
        throw new Refused("Download failed. Check your connection.");
    }

    static void verify(Path staged,UpdateChecker.Download release,String minecraft,Dependencies dependencies)
            throws Exception {
        if (!release.installable(minecraft) || Files.size(staged)!=release.size() ||
                !release.digest().equals("sha256:"+ExitInstaller.sha256(staged)))
            throw new Refused("Download verification failed. Try again.");
        inspect(staged,release.version(),minecraft,dependencies);
    }

    private static void inspect(Path jar,String version,String minecraft,Dependencies dependencies) throws Exception {
        try (var zip=new ZipFile(jar.toFile())) {
            var entry=zip.getEntry("fabric.mod.json");
            var client=zip.getEntry("cz/lootcompass/LootCompass.class");
            if (entry==null || entry.getSize()<=0 || entry.getSize()>65536 || client==null || client.getSize()<=0)
                throw new Refused("Invalid Loot Compass JAR.");
            try (var input=zip.getInputStream(entry)) {
                var json=JsonParser.parseString(new String(input.readNBytes(65536),StandardCharsets.UTF_8)).getAsJsonObject();
                var requires=json.getAsJsonObject("depends");
                if (!"lootcompass".equals(json.get("id").getAsString()) ||
                        !(version+"+mc"+minecraft).equals(json.get("version").getAsString()) ||
                        !"client".equals(json.get("environment").getAsString()) ||
                        !minecraft.equals(requires.get("minecraft").getAsString()))
                    throw new Refused("Unexpected mod or Minecraft version.");
                if (dependencies!=null) {
                    for (String id:requires.keySet()) {
                        if (!dependencies.meets(id,requires.get(id).getAsString()))
                            throw new Refused("Check required versions in View release.");
                    }
                }
            }
        }
    }
}
