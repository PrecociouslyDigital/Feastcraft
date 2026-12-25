package feastcraft.harness;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkStatus;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.ticks.ProtoChunkTicks;
import org.slf4j.Logger;

/**
 * Checks that placing a feature on several threads at once gives the same blocks as placing it alone.
 * Each placement gets its own patch of flat land.
 */
final class FeatureRace {
    private static final Logger LOGGER = LogUtils.getLogger();
    // Far from anything the real world has loaded.
    private static final ChunkPos CENTER = new ChunkPos(100_000, 100_000);
    private static final int REGION_RADIUS = 2;
    private static final int WRITE_RADIUS = 1;
    private static final int LAND_TOP = 64;
    private static final int REPEATS = 20;

    /** {@code originOffset} is how far above the top of the ground to place the feature. */
    private record Land(Block ground, Block above, int originOffset) {
    }

    private static final List<Land> LANDS = List.of(
            new Land(Blocks.GRASS_BLOCK, Blocks.AIR, 0),
            new Land(Blocks.STONE, Blocks.AIR, -20),
            new Land(Blocks.SAND, Blocks.WATER, 0),
            new Land(Blocks.CRIMSON_NYLIUM, Blocks.AIR, 0),
            new Land(Blocks.WARPED_NYLIUM, Blocks.AIR, 0),
            new Land(Blocks.END_STONE, Blocks.AIR, 0));

    private record Placement(ConfiguredFeature<?, ?> feature, Land land, Map<Heightmap.Types, long[]> heights, long seed) {
    }

    /** {@code blocks} is a hash of the blocks the placement left. */
    private record Outcome(boolean placed, int blocks, String error) {
    }

    private FeatureRace() {
    }

    static JsonObject run(ServerLevel level, int threads, int seeds, String only, List<Block> extraGrounds) {
        List<Land> lands = Stream.concat(LANDS.stream(), extraGrounds.stream().map(ground -> new Land(ground, Blocks.AIR, 0))).toList();
        Map<Land, Map<Heightmap.Types, long[]>> heights = lands.stream().distinct()
                .collect(Collectors.toMap(land -> land, land -> flatHeights(level, land)));
        Registry<ConfiguredFeature<?, ?>> registry = level.registryAccess().registryOrThrow(Registries.CONFIGURED_FEATURE);
        List<Map.Entry<ResourceKey<ConfiguredFeature<?, ?>>, ConfiguredFeature<?, ?>>> features = registry.entrySet().stream()
                .filter(entry -> entry.getKey().location().toString().contains(only) || classes(entry.getValue()).contains(only))
                .sorted(Map.Entry.comparingByKey())
                .toList();
        JsonArray differ = new JsonArray();
        JsonArray neverPlaced = new JsonArray();
        JsonArray random = new JsonArray();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            for (var entry : features) {
                String name = entry.getKey().location().toString();
                List<Placement> placements = lands.stream()
                        .flatMap(land -> IntStream.range(0, seeds).mapToObj(seed -> new Placement(entry.getValue(), land, heights.get(land), seed)))
                        .toList();
                List<Outcome> alone = placements.stream().map(placement -> place(level, placement)).toList();
                List<Outcome> together = placeTogether(pool, level, placements);
                if (alone.stream().noneMatch(Outcome::placed)) {
                    neverPlaced.add(name);
                }
                List<Integer> changed = IntStream.range(0, placements.size())
                        .filter(i -> !alone.get(i).equals(together.get(i)))
                        .boxed()
                        .toList();
                if (changed.isEmpty()) {
                    continue;
                }
                // Some features, such as vanilla's trees with beehives, use unseeded randomness. A new error is still a race.
                boolean threw = changed.stream().anyMatch(i -> together.get(i).error() != null);
                if (!threw && changed.stream().allMatch(i -> variesAlone(level, placements.get(i)))) {
                    random.add(name);
                    continue;
                }
                JsonObject difference = new JsonObject();
                difference.addProperty("feature", name);
                difference.addProperty("classes", classes(entry.getValue()));
                difference.addProperty("changed", changed.size());
                difference.addProperty("of", placements.size());
                difference.addProperty("error", changed.stream().map(i -> together.get(i).error()).filter(error -> error != null)
                        .findFirst().orElse(null));
                differ.add(difference);
            }
        } finally {
            pool.shutdownNow();
        }
        JsonObject report = new JsonObject();
        report.addProperty("checked", features.size());
        report.add("differ", differ);
        report.add("random", random);
        report.add("neverPlaced", neverPlaced);
        return report;
    }

    private static boolean variesAlone(ServerLevel level, Placement placement) {
        return IntStream.range(0, REPEATS).mapToObj(i -> place(level, placement)).distinct().count() > 1;
    }

    private static String classes(ConfiguredFeature<?, ?> feature) {
        return feature.getFeatures().map(nested -> nested.feature().getClass().getName()).distinct().collect(Collectors.joining(" "));
    }

    private static List<Outcome> placeTogether(ExecutorService pool, ServerLevel level, List<Placement> placements) {
        try {
            List<Callable<Outcome>> tasks = placements.stream().<Callable<Outcome>>map(placement -> () -> place(level, placement)).toList();
            List<Outcome> outcomes = new ArrayList<>();
            for (Future<Outcome> outcome : pool.invokeAll(tasks)) {
                outcomes.add(outcome.get());
            }
            return outcomes;
        } catch (InterruptedException | ExecutionException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Outcome place(ServerLevel level, Placement placement) {
        List<ChunkAccess> chunks = ChunkPos.rangeClosed(CENTER, REGION_RADIUS)
                .map(pos -> flatChunk(level, pos, placement.land()))
                .toList();
        chunks.forEach(chunk -> placement.heights().forEach((type, heights) -> chunk.setHeightmap(type, heights)));
        WorldGenRegion region = new WorldGenRegion(level, chunks, ChunkStatus.FEATURES, WRITE_RADIUS);
        BlockPos origin = CENTER.getMiddleBlockPosition(LAND_TOP + placement.land().originOffset());
        RandomSource random = new XoroshiroRandomSource(placement.seed());
        try {
            boolean placed = placement.feature().place(region, level.getChunkSource().getGenerator(), random, origin);
            return new Outcome(placed, hash(chunks), null);
        } catch (RuntimeException | Error e) {
            LOGGER.debug("{} failed", placement, e);
            return new Outcome(false, 0, e.toString());
        }
    }

    private static ChunkAccess flatChunk(ServerLevel level, ChunkPos pos, Land land) {
        Registry<Biome> biomes = level.registryAccess().registryOrThrow(Registries.BIOME);
        LevelChunkSection[] sections = IntStream.range(0, level.getSectionsCount())
                .mapToObj(index -> blockAt(level, land, index))
                .map(block -> section(biomes, block))
                .toArray(LevelChunkSection[]::new);
        ProtoChunk chunk = new ProtoChunk(pos, UpgradeData.EMPTY, sections, new ProtoChunkTicks<>(), new ProtoChunkTicks<>(), level, biomes, null);
        chunk.setStatus(ChunkStatus.CARVERS);
        return chunk;
    }

    private static LevelChunkSection section(Registry<Biome> biomes, Block block) {
        return block == Blocks.AIR ? new LevelChunkSection(biomes) : new LevelChunkSection(
                new PalettedContainer<>(Block.BLOCK_STATE_REGISTRY, block.defaultBlockState(), PalettedContainer.Strategy.SECTION_STATES),
                new PalettedContainer<>(biomes.asHolderIdMap(), biomes.getHolderOrThrow(Biomes.PLAINS), PalettedContainer.Strategy.SECTION_BIOMES));
    }

    private static Block blockAt(ServerLevel level, Land land, int section) {
        int bottom = level.getSectionYFromSectionIndex(section) * 16;
        // Some features look up for a ceiling, and never stop without one.
        if (bottom < LAND_TOP || section == level.getSectionsCount() - 1) {
            return land.ground();
        }
        return bottom == LAND_TOP ? land.above() : Blocks.AIR;
    }

    // Computed once for each land, because doing it for every chunk would take most of the run.
    private static Map<Heightmap.Types, long[]> flatHeights(ServerLevel level, Land land) {
        ChunkAccess chunk = flatChunk(level, CENTER, land);
        // Hide the roof, so that the heightmaps report the ground.
        LevelChunkSection[] sections = chunk.getSections();
        sections[sections.length - 1] = sections[sections.length - 2];
        Heightmap.primeHeightmaps(chunk, ChunkStatus.FEATURES.heightmapsAfter());
        return chunk.getHeightmaps().stream()
                .collect(Collectors.toMap(Map.Entry::getKey, heights -> heights.getValue().getRawData()));
    }

    private static int hash(List<ChunkAccess> chunks) {
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        chunks.stream().flatMap(chunk -> Arrays.stream(chunk.getSections())).forEach(section -> section.getStates().write(buffer));
        return buffer.hashCode();
    }
}
