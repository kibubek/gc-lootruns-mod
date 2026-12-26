package cz.lootcompass;

import java.io.IOException;
import java.net.URI;

/** CurseForge manages installation and updates for this distribution. */
final class JarUpdate {
    static final boolean SUPPORTED=false;

    static final class Refused extends IOException {
        private static final long serialVersionUID=1;
        Refused(String reason) { super(reason); }
    }

    static URI url(UpdateChecker.Download release) {
        throw new UnsupportedOperationException();
    }

    static void prepare(UpdateChecker.Download release,String current,String minecraft) throws Refused {
        throw new Refused("Update Loot Compass through CurseForge.");
    }
}
