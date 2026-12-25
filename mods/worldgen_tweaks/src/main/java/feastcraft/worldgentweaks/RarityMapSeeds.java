package feastcraft.worldgentweaks;

import com.github.alexmodguy.alexscaves.server.level.biome.MultiNoiseBiomeSourceAccessor;
import feastcraft.worldgentweaks.mixin.ModdedBiomeSourceAccessor;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraftforge.event.server.ServerAboutToStartEvent;

/**
 * Gives Alex's Caves the world seed, so that each world gets different cave biomes. Alex's Caves misses
 * the seed when Blueprint wraps the biome source.
 */
final class RarityMapSeeds {
    private RarityMapSeeds() {
    }

    static void onServerAboutToStart(ServerAboutToStartEvent event) {
        MinecraftServer server = event.getServer();
        long seed = server.getWorldData().worldGenOptions().seed();
        server.registryAccess().registryOrThrow(Registries.LEVEL_STEM).entrySet().forEach(dimension -> {
            if (unwrap(dimension.getValue().generator().getBiomeSource()) instanceof MultiNoiseBiomeSourceAccessor biomes) {
                biomes.setLastSampledSeed(seed);
                biomes.setLastSampledDimension(Registries.levelStemToLevel(dimension.getKey()));
            }
        });
    }

    private static BiomeSource unwrap(BiomeSource biomes) {
        return biomes instanceof ModdedBiomeSourceAccessor modded ? unwrap(modded.worldgentweaks$originalSource()) : biomes;
    }
}
