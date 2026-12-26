package cz.lootcompass;

import java.io.File;
import java.nio.file.*;
import java.util.concurrent.TimeUnit;

final class ExitInstallChecks {
    private static final String PREFIX="lootcompass-"+Platform.ID+"-";
    private static final String OLD=PREFIX+"1.6.3+mc26.3.jar", NEW=PREFIX+"1.6.4+mc26.3.jar";
    private enum Scenario { INSTALL, CHANGED_DOWNLOAD, CHANGED_ORIGINAL, COLLISION }

    // Stand in for a running Minecraft process. The test owns the other end of stdin.
    public static void main(String[] args) throws Exception {
        Path job=Path.of(args[0]);
        Process helper=ExitInstaller.launch(job,OLD,NEW,ExitInstaller.sha256(Path.of("mods",OLD)),
                ExitInstaller.sha256(job.resolve("download.part")));
        Files.writeString(Path.of("waiting"),Long.toString(helper.pid()));
        System.in.read();
    }

    private static String location(Class<?> type) throws Exception {
        return Path.of(type.getProtectionDomain().getCodeSource().getLocation().toURI()).toString();
    }

    private static void test(Scenario scenario) throws Exception {
        Path game=Files.createTempDirectory("Loot Compass test ").toRealPath();
        Path mods=Files.createDirectory(game.resolve("mods"));
        Path config=Files.createDirectory(game.resolve("config")).resolve("lootcompass.json");
        Path job=Files.createTempDirectory(Files.createDirectory(game.resolve("lootcompass-updates")),"job-");
        Path old=mods.resolve(OLD),target=mods.resolve(NEW),staged=job.resolve("download.part");
        Path backup=job.resolve(OLD+".bak"),result=job.resolve("result.txt"),waiting=game.resolve("waiting");
        Files.writeString(config,"{\"zones\":{}}");
        Files.writeString(old,"old");
        Files.writeString(staged,"new");

        String java=Path.of(System.getProperty("java.home"),"bin",File.separatorChar=='\\'?"java.exe":"java").toString();
        String cp=location(ExitInstallChecks.class)+File.pathSeparator+location(ExitInstaller.class);
        Process parent=new ProcessBuilder(java,"-cp",cp,ExitInstallChecks.class.getName(),job.toString())
                .directory(game.toFile()).redirectOutput(ProcessBuilder.Redirect.INHERIT)
                .redirectError(ProcessBuilder.Redirect.INHERIT).start();
        try {
            long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(12);
            while (parent.isAlive() && Files.notExists(waiting) && System.nanoTime()<deadline) Thread.sleep(25);
            if (!parent.isAlive() || Files.notExists(waiting)) throw new AssertionError("Helper not ready in "+game);
            assert Files.readString(old).equals("old") && Files.readString(staged).equals("new");
            assert Files.notExists(target) && Files.notExists(backup) && Files.notExists(result);
            switch (scenario) {
                case CHANGED_DOWNLOAD -> Files.writeString(staged,"bad");
                case CHANGED_ORIGINAL -> Files.writeString(old,"alt");
                case COLLISION -> Files.writeString(target,"other");
                case INSTALL -> {}
            }
            parent.getOutputStream().close();
            if (!parent.waitFor(5,TimeUnit.SECONDS) || parent.exitValue()!=0) throw new AssertionError("Parent exit failed");
            deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(12);
            while ((Files.notExists(result) || Files.size(result)==0) && System.nanoTime()<deadline) Thread.sleep(25);
            String status=Files.readString(result);
            assert Files.readString(config).equals("{\"zones\":{}}");
            if (scenario==Scenario.INSTALL) {
                assert status.startsWith("OK") : status;
                assert Files.notExists(old) && Files.readString(target).equals("new");
                assert Files.readString(backup).equals("old");
            } else {
                assert status.startsWith("FAILED") : status;
                assert Files.readString(old).equals(scenario==Scenario.CHANGED_ORIGINAL?"alt":"old");
                assert scenario==Scenario.COLLISION?Files.readString(target).equals("other"):Files.notExists(target);
            }
        } finally {
            if (parent.isAlive()) parent.destroyForcibly();
        }
        // Register only this test's fresh tree, without following links. The helper may still hold its log open.
        try (var files=Files.walk(game)) { files.forEach(p->p.toFile().deleteOnExit()); }
    }

    static void run() throws Exception {
        for (var scenario:Scenario.values()) test(scenario);
        System.out.println("OK: exit-only install, backup, unchanged settings, stale files and target collisions");
    }
}
