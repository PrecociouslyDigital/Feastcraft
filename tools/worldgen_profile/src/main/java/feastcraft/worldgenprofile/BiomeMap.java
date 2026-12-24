package feastcraft.worldgenprofile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.minecraft.core.QuartPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;

/** Writes a tab-separated grid of the surface biomes around the origin. */
final class BiomeMap {
    private static final int SIDE = 512;
    private static final int STEP_BLOCKS = 32;
    /** Above all terrain, so the map never shows cave biomes. */
    private static final int HEIGHT = 312;

    private BiomeMap() {
    }

    static void write(Path file, ServerLevel level) {
        BiomeSource biomes = level.getChunkSource().getGenerator().getBiomeSource();
        Climate.Sampler sampler = level.getChunkSource().randomState().sampler();
        List<String> rows = IntStream.range(0, SIDE).parallel()
                .mapToObj(row -> IntStream.range(0, SIDE)
                        .mapToObj(column -> biomes.getNoiseBiome(quart(column), QuartPos.fromBlock(HEIGHT), quart(row), sampler)
                                .unwrapKey().orElseThrow().location().toString())
                        .collect(Collectors.joining("\t")))
                .toList();
        try {
            Files.write(file, rows);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static int quart(int cell) {
        return QuartPos.fromBlock((cell - SIDE / 2) * STEP_BLOCKS);
    }
}
