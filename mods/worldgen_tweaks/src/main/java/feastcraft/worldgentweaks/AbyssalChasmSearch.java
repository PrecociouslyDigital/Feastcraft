package feastcraft.worldgentweaks;

import com.github.alexmodguy.alexscaves.server.config.BiomeGenerationConfig;
import com.github.alexmodguy.alexscaves.server.level.biome.ACBiomeRarity;
import com.github.alexmodguy.alexscaves.server.level.biome.ACBiomeRegistry;
import com.github.alexmodguy.alexscaves.server.misc.VoronoiGenerator;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/**
 * Speeds up Alex's Caves' check that keeps shipwrecks and ocean monuments off abyssal chasms, by only
 * searching the biomes where its rarity map allows a chasm.
 */
public final class AbyssalChasmSearch {
    private AbyssalChasmSearch() {
    }

    /** {@link BiomeSource#getBiomesWithin}, but empty wherever there can be no abyssal chasm. */
    public static Set<Holder<Biome>> biomesWithin(BiomeSource biomes, int x, int y, int z, int radius, Climate.Sampler sampler, long seed) {
        return canHoldChasm(seed, x, z, radius) ? biomes.getBiomesWithin(x, y, z, radius, sampler) : Set.of();
    }

    private static boolean canHoldChasm(long seed, int x, int z, int radius) {
        int chasm = BiomeGenerationConfig.BIOMES.get(ACBiomeRegistry.ABYSSAL_CHASM).getRarityOffset();
        for (int quartX = QuartPos.fromBlock(x - radius); quartX <= QuartPos.fromBlock(x + radius); quartX++) {
            for (int quartZ = QuartPos.fromBlock(z - radius); quartZ <= QuartPos.fromBlock(z + radius); quartZ++) {
                VoronoiGenerator.VoronoiInfo rare = ACBiomeRarity.getRareBiomeInfoForQuad(seed, quartX, quartZ);
                if (rare != null && ACBiomeRarity.getRareBiomeOffsetId(rare) == chasm) {
                    return true;
                }
            }
        }
        return false;
    }
}
