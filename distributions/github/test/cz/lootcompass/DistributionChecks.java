package cz.lootcompass;

final class DistributionChecks {
    static void run() throws Exception {
        assert JarUpdate.SUPPORTED;
        JarUpdateChecks.run();
        ExitInstallChecks.run();
    }
}
