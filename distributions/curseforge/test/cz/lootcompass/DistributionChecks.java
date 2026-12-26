package cz.lootcompass;

final class DistributionChecks {
    static void run() throws Exception {
        assert !JarUpdate.SUPPORTED;
        assert DistributionChecks.class.getResource("ExitInstaller.class")==null;
        assert DistributionChecks.class.getResource("ModMetadata.class")==null;
        var release=new UpdateChecker.Download("1.10.0","lootcompass-"+Platform.ID+"-1.10.0+mc26.3.jar",
                1000,"sha256:"+"a".repeat(64));
        try {
            release.url("26.3");
            throw new AssertionError("Unexpected download URL");
        } catch (IllegalArgumentException expected) {}
        try {
            JarUpdate.prepare(release,"1.6.2","26.3");
            throw new AssertionError("Installation allowed");
        } catch (JarUpdate.Refused expected) {}
        System.out.println("OK: CurseForge manages updates");
    }
}
