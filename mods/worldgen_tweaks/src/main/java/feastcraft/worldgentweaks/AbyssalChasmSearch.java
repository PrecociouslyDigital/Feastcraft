package feastcraft.worldgentweaks;

import com.github.alexmodguy.alexscaves.server.config.BiomeGenerationConfig;
import com.github.alexmodguy.alexscaves.server.level.biome.ACBiomeRarity;
import com.github.alexmodguy.alexscaves.server.level.biome.ACBiomeRegistry;
import com.github.alexmodguy.alexscaves.server.misc.VoronoiGenerator;
import feastcraft.worldgentweaks.mixin.ModdedBiomeSourceAccessor;
import java.lang.reflect.Field;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;

/**
 * Speeds up Alex's Caves' check that keeps shipwrecks and ocean monuments off abyssal chasms, by only
 * searching the biomes where its rarity map allows a chasm.
 */
public final class AbyssalChasmSearch {
    // Alex's Caves adds this field with a mixin, so an accessor for it won't compile.
    private static final Field RARITY_MAP_SEED = rarityMapSeedField();

    private AbyssalChasmSearch() {
    }

    /** {@link BiomeSource#getBiomesWithin}, but empty wherever there can be no abyssal chasm. */
    public static Set<Holder<Biome>> biomesWithin(BiomeSource biomes, int x, int y, int z, int radius, Climate.Sampler sampler) {
        // Alex's Caves' seed is not the world's seed here, because Blueprint wraps the biome source.
        boolean skip = unwrap(biomes) instanceof MultiNoiseBiomeSource source && !canHoldChasm(rarityMapSeed(source), x, z, radius);
        return skip ? Set.of() : biomes.getBiomesWithin(x, y, z, radius, sampler);
    }

    private static Field rarityMapSeedField() {
        try {
            Field field = MultiNoiseBiomeSource.class.getDeclaredField("lastSampledWorldSeed");
            field.setAccessible(true);
            return field;
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException(e);
        }
    }

    private static long rarityMapSeed(MultiNoiseBiomeSource source) {
        try {
            return RARITY_MAP_SEED.getLong(source);
        } catch (IllegalAccessException e) {
            throw new IllegalStateException(e);
        }
    }

    private static BiomeSource unwrap(BiomeSource biomes) {
        return biomes instanceof ModdedBiomeSourceAccessor modded ? unwrap(modded.worldgentweaks$originalSource()) : biomes;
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
