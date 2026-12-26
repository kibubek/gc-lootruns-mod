package cz.lootcompass;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlParser;
import java.util.List;
import org.apache.maven.artifact.versioning.DefaultArtifactVersion;
import org.apache.maven.artifact.versioning.VersionRange;

final class ModMetadata {
    static final String ENTRY=Platform.ID.equals("neoforge")?"META-INF/neoforge.mods.toml":"META-INF/mods.toml";

    static boolean meets(String id,String range) throws Exception {
        var version=new DefaultArtifactVersion(Platform.versionOf(id));
        return VersionRange.createFromVersionSpec(range).containsVersion(version);
    }

    static void inspect(String text,String version,String minecraft,JarUpdate.Dependencies dependencies) throws Exception {
        var toml=new TomlParser().parse(text);
        List<Config> mods=toml.get("mods");
        List<Config> required=toml.get("dependencies.lootcompass");
        if (mods==null || mods.size()!=1 || !"lootcompass".equals(mods.getFirst().get("modId")) ||
                !version.equals(mods.getFirst().get("version")) || required==null)
            throw new JarUpdate.Refused("Unexpected mod or version.");
        boolean matchesGame=false,matchesLoader=false;
        for (var entry:required) {
            String id=entry.get("modId"),range=entry.get("versionRange");
            if ("minecraft".equals(id)) matchesGame=("["+minecraft+"]").equals(range);
            if (Platform.ID.equals(id)) matchesLoader=range!=null && !range.isBlank();
            if (dependencies!=null && !dependencies.meets(id,range))
                throw new JarUpdate.Refused("Check required versions in View release.");
        }
        if (!matchesGame || !matchesLoader) throw new JarUpdate.Refused("Unexpected loader or Minecraft version.");
    }
}
