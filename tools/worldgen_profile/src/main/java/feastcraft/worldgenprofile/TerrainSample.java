package feastcraft.worldgenprofile;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.NoiseColumn;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.RandomState;
import org.slf4j.Logger;

/** Samples terrain and biomes at random columns, to compare two runs with the same seed. */
final class TerrainSample {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final int COLUMNS = 500;
    private static final int RANGE = 100_000;

    private TerrainSample() {
    }

    static void write(Path file, ServerLevel level) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        RandomState state = level.getChunkSource().randomState();
        Random random = new Random(level.getSeed());
        long nanos = 0;
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file))) {
            out.println("x\tz\tocean_floor\tsurface\tblocks_hash\tsurface_biome");
            for (int i = 0; i < COLUMNS; i++) {
                int x = random.nextInt(-RANGE, RANGE);
                int z = random.nextInt(-RANGE, RANGE);
                long start = System.nanoTime();
                int floor = generator.getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, state);
                int surface = generator.getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, level, state);
                NoiseColumn column = generator.getBaseColumn(x, z, level, state);
                nanos += System.nanoTime() - start;
                Holder<Biome> biome = generator.getBiomeSource().getNoiseBiome(
                        QuartPos.fromBlock(x), QuartPos.fromBlock(surface), QuartPos.fromBlock(z), state.sampler());
                int hash = 0;
                for (int y = level.getMinBuildHeight(); y < level.getMaxBuildHeight(); y++) {
                    hash = 31 * hash + column.getBlock(y).toString().hashCode();
                }
                out.println(x + "\t" + z + "\t" + floor + "\t" + surface + "\t" + hash + "\t" + biome.unwrapKey().orElseThrow().location());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        LOGGER.info("Sampled {} columns at {} ms a lookup", COLUMNS, nanos / 1e6 / (3 * COLUMNS));
    }
}
