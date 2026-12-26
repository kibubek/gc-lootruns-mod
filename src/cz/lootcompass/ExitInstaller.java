package cz.lootcompass;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.HexFormat;
import java.util.concurrent.TimeUnit;
import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Standalone JDK-only helper. Its class path must never lock either JAR on Windows. */
final class ExitInstaller {
    private static void require(boolean valid,String message) throws IOException {
        if (!valid) throw new IOException(message);
    }

    static String sha256(Path path) throws IOException {
        require(Files.isRegularFile(path,NOFOLLOW_LINKS),"Missing or linked file");
        try (var stream=Files.newInputStream(path,NOFOLLOW_LINKS)) {
            MessageDigest hash=MessageDigest.getInstance("SHA-256");
            new DigestInputStream(stream,hash).transferTo(OutputStream.nullOutputStream());
            return HexFormat.of().formatHex(hash.digest());
        } catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    static void validatePaths(Path mods,String oldName,String newName) throws IOException {
        require(Files.isDirectory(mods,NOFOLLOW_LINKS),"Expected a local mods folder");
        require(oldName.matches("lootcompass[-+a-zA-Z0-9._ ()]*\\.jar") &&
                newName.matches("lootcompass-((fabric|forge|neoforge)-)?[0-9]+\\.[0-9]+\\.[0-9]+\\+mc[0-9]+(\\.[0-9]+)+\\.jar"),
                "Unsupported Loot Compass filename");
        require(Files.isRegularFile(mods.resolve(oldName),NOFOLLOW_LINKS),"Missing original JAR");
        require(Files.notExists(mods.resolve(newName),NOFOLLOW_LINKS),"Target already exists");
        try (var jars=Files.newDirectoryStream(mods,"lootcompass*.jar")) {
            for (var file:jars) require(file.getFileName().toString().equals(oldName),"Multiple Loot Compass JARs");
        }
    }

    static Process launch(Path job,String oldName,String newName,String oldHash,String newHash) throws Exception {
        // Copy only this installed class. Never run code from the download to perform the swap.
        String resource=ExitInstaller.class.getName().replace('.','/')+".class";
        Path helper=job.resolve(resource);
        Files.createDirectories(helper.getParent());
        try (var in=ExitInstaller.class.getResourceAsStream("/"+resource)) {
            require(in!=null,"Missing installer");
            Files.copy(in,helper);
        }
        var parent=ProcessHandle.current();
        String java=Path.of(System.getProperty("java.home"),"bin",File.separatorChar=='\\'?"javaw.exe":"java").toString();
        var cmd=new ProcessBuilder(java,"-Xmx32m","-XX:+UseSerialGC","-cp",".",ExitInstaller.class.getName(),
                Long.toString(parent.pid()),parent.info().startInstant().orElseThrow().toString(),
                oldName,newName,oldHash,newHash).directory(job.toFile())
                .redirectErrorStream(true).redirectOutput(job.resolve("install.log").toFile());
        for (String key:new String[]{"JAVA_TOOL_OPTIONS","JDK_JAVA_OPTIONS","_JAVA_OPTIONS","CLASSPATH"})
            cmd.environment().remove(key);
        Process child=cmd.start();
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(8);
        while (child.isAlive() && Files.notExists(job.resolve("ready")) && System.nanoTime()<deadline)
            Thread.sleep(25);
        require(child.isAlive() && Files.isRegularFile(job.resolve("ready"),NOFOLLOW_LINKS),"Installer did not start");
        Files.createFile(job.resolve("armed"));
        return child;
    }

    public static void main(String[] args) throws Exception {
        Path job=Path.of("").toRealPath();
        require(job.getFileName().toString().startsWith("job-") &&
                job.getParent().getFileName().toString().equals("lootcompass-updates"),"Unexpected staging folder");
        var parent=ProcessHandle.current().parent().orElseThrow();
        require(args.length==6 && parent.pid()==Long.parseLong(args[0]) &&
                parent.info().startInstant().orElseThrow().toString().equals(args[1]),"Unexpected parent process");
        Files.createFile(job.resolve("ready"));
        for (int i=0;i<400 && Files.notExists(job.resolve("armed"));i++) Thread.sleep(25);
        if (!Files.isRegularFile(job.resolve("armed"),NOFOLLOW_LINKS)) return;
        try {
            parent.onExit().get();
            install(job,args[2],args[3],args[4],args[5]);
        } catch (Exception failure) {
            failure.printStackTrace();
            Files.writeString(job.resolve("result.txt"),"FAILED",StandardOpenOption.CREATE_NEW);
            return;
        }
        Files.writeString(job.resolve("result.txt"),"OK",StandardOpenOption.CREATE_NEW);
    }

    private static void install(Path job,String oldName,String newName,String oldHash,String newHash) throws IOException {
        Path mods=job.getParent().getParent().resolve("mods");
        validatePaths(mods,oldName,newName);
        Path original=mods.resolve(oldName), target=mods.resolve(newName);
        Path backup=job.resolve(oldName+".bak"), staged=job.resolve("download.part");
        require(sha256(original).equals(oldHash) && sha256(staged).equals(newHash),"JAR changed while playing");
        // All moves are within the instance. Never replace a file another updater put there.
        Files.move(original,backup);
        try {
            require(sha256(backup).equals(oldHash),"Original JAR changed");
            Files.move(staged,target);
        } catch (IOException failure) {
            Files.move(backup,original);
            throw failure;
        }
    }
}
