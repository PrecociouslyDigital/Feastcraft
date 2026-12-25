package feastcraft.worldgentweaks;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;

@Mod("feastcraft_worldgen_tweaks")
public final class WorldgenTweaks {
    public WorldgenTweaks() {
        MinecraftForge.EVENT_BUS.addListener(RarityMapSeeds::onServerAboutToStart);
    }
}
