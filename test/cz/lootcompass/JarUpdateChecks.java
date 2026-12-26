package cz.lootcompass;

import cz.lootcompass.UpdateChecker.Download;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.*;

final class JarUpdateChecks {
    private static final String VERSION="1.6.4",MC="26.3",NAME="lootcompass-"+Platform.ID+"-1.6.4+mc26.3.jar";
    private static final boolean FABRIC=Platform.ID.equals("fabric");
    private static final String RANGE=Platform.ID.equals("forge")?"[66.1.13,67)":"[26.3.0.119,26.4)";
    private static final String META=FABRIC?"""
            {"id":"lootcompass","version":"1.6.4+mc26.3","environment":"client",
             "depends":{"minecraft":"26.3","fabric-api":">=0.170.0","java":">=25"}}
            """:"""
            modLoader="javafml"
            [[mods]]
            modId="lootcompass"
            version="1.6.4"
            [[dependencies.lootcompass]]
            modId="%s"
            versionRange="%s"
            side="CLIENT"
            [[dependencies.lootcompass]]
            modId="minecraft"
            versionRange="[26.3]"
            side="CLIENT"
            """.formatted(Platform.ID,RANGE);

    private static Download jar(Path file,String entry,String metadata) throws Exception {
        try (var zip=new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry(entry));
            zip.write(metadata.getBytes(StandardCharsets.UTF_8));
            zip.putNextEntry(new ZipEntry("cz/lootcompass/LootCompass.class"));
            zip.write(1);
        }
        return new Download(VERSION,NAME,Files.size(file),"sha256:"+ExitInstaller.sha256(file));
    }

    private static void reject(Path file,Download release,JarUpdate.Dependencies deps) throws Exception {
        try {
            JarUpdate.verify(file,release,MC,deps);
            throw new AssertionError("Invalid update accepted");
        } catch (JarUpdate.Refused expected) {}
    }

    static void run() throws Exception {
        for (String host:new String[]{"release-assets.githubusercontent.com","objects.githubusercontent.com"})
            assert JarUpdate.trustedRedirect(URI.create("https://"+host+"/file?token=example"));
        for (String url:new String[]{"http://objects.githubusercontent.com/file","https://objects.githubusercontent.com.invalid/",
                "https://user@objects.githubusercontent.com/","https://objects.githubusercontent.com:8443/","/file"})
            assert !JarUpdate.trustedRedirect(URI.create(url));

        Path file=Files.createTempFile("update-test-",".part");
        try {
            String entry=switch (Platform.ID) {
                case "fabric" -> "fabric.mod.json";
                case "forge" -> "META-INF/mods.toml";
                case "neoforge" -> "META-INF/neoforge.mods.toml";
                default -> throw new AssertionError(Platform.ID);
            };
            var good=jar(file,entry,META);
            var seen=new HashMap<String,String>();
            JarUpdate.verify(file,good,MC,(id,req)->{seen.put(id,req);return true;});
            assert seen.equals(FABRIC?Map.of("minecraft",MC,"fabric-api",">=0.170.0","java",">=25"):
                    Map.of("minecraft","[26.3]",Platform.ID,RANGE));
            assert good.url(MC).toString().equals("https://github.com/kibubek/gc-lootruns-mod/releases/download/v1.6.4/"+NAME);
            assert !new Download(VERSION,"../"+NAME,good.size(),good.digest()).installable(MC);
            assert new Download(VERSION,NAME,16L*1024*1024,good.digest()).installable(MC);
            assert !new Download(VERSION,NAME,16L*1024*1024+1,good.digest()).installable(MC);
            for (String bad:new String[]{null,"sha256:abc","sha256:"+"z".repeat(64),"sha1:"+"0".repeat(64)})
                assert !new Download(VERSION,NAME,good.size(),bad).installable(MC);
            JarUpdate.Dependencies all=(_,_)->true;
            reject(file,good,(id,_)->!id.equals(FABRIC?"fabric-api":Platform.ID));
            reject(file,new Download(VERSION,NAME,good.size()+1,good.digest()),all);
            reject(file,new Download(VERSION,NAME,good.size(),"sha256:"+"0".repeat(64)),all);
            for (String wrong:new String[]{"fabric.mod.json","META-INF/mods.toml","META-INF/neoforge.mods.toml"})
                if (!wrong.equals(entry)) reject(file,jar(file,wrong,META),all);
            for (String bad:new String[]{META.replace("\"lootcompass\"","\"other\""),META.replace(VERSION,"1.6.5"),
                    FABRIC?META.replace("\"26.3\"","\"26.4\""):META.replace("[26.3]","[26.4]")})
                reject(file,jar(file,entry,bad),all);
            if (FABRIC) {
                reject(file,jar(file,entry,META.replace("client","server")),all);
                reject(file,jar(file,entry,META.replace("mc26.3","mc26.4")),all);
            } else {
                String other=Platform.ID.equals("forge")?"neoforge":"forge";
                reject(file,jar(file,entry,META.replace(Platform.ID,other)),all);
            }
        } finally { Files.deleteIfExists(file); }
        System.out.println("OK: pinned release URL, redirects, file limits, digest, "+Platform.ID+" metadata and dependencies");
    }
}
