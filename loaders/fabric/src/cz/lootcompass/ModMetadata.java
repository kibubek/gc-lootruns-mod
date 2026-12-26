package cz.lootcompass;

import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

final class ModMetadata {
    static final String ENTRY="fabric.mod.json";

    static boolean meets(String id,String requirement) throws Exception {
        var mod=FabricLoader.getInstance().getModContainer(id);
        return mod.isPresent() && VersionPredicate.parse(requirement).test(mod.get().getMetadata().getVersion());
    }

    static void inspect(String text,String version,String minecraft,JarUpdate.Dependencies dependencies) throws Exception {
        var json=JsonParser.parseString(text).getAsJsonObject();
        var requires=json.getAsJsonObject("depends");
        if (!"lootcompass".equals(json.get("id").getAsString()) ||
                !(version+"+mc"+minecraft).equals(json.get("version").getAsString()) ||
                !"client".equals(json.get("environment").getAsString()) ||
                !minecraft.equals(requires.get("minecraft").getAsString()))
            throw new JarUpdate.Refused("Unexpected mod or Minecraft version.");
        if (dependencies!=null) {
            for (String id:requires.keySet()) {
                if (!dependencies.meets(id,requires.get(id).getAsString()))
                    throw new JarUpdate.Refused("Check required versions in View release.");
            }
        }
    }
}
