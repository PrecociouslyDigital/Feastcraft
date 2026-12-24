package feastcraft.worldgenprofile;

import java.nio.file.Path;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;

/** Does nothing unless the server was launched by {@code scripts/worldgen-profile}. */
@Mod(WorldgenProfileMod.MOD_ID)
public final class WorldgenProfileMod {
    public static final String MOD_ID = "feastcraft_worldgen_profile";

    public WorldgenProfileMod() {
        String output = System.getProperty("feastcraft.worldgenprofile.out");
        if (output != null) {
            MinecraftForge.EVENT_BUS.register(
                    new ProfileRun(Path.of(output), System.getProperty("feastcraft.worldgenprofile.asprof")));
        }
    }
}
