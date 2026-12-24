package feastcraft.worldgenprofile;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Queue;
import java.util.Random;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerChunkCache;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.LevelEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.slf4j.Logger;

/** Generates the spawn area and then each sample region in turn, profiling each, and stops the server. */
final class ProfileRun {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final TicketType<ChunkPos> LOADING = TicketType.create(
            WorldgenProfileMod.MOD_ID, Comparator.comparingLong(ChunkPos::toLong));
    private static final int DEPLOYMENTS = 5;
    private static final int DEPLOYMENT_RADIUS = 3;
    private static final int MIN_DISTANCE = 1_000;
    private static final int MAX_DISTANCE = 10_000;

    private final Path directory;
    private final Sampler sampler;
    private final Queue<Region> waiting = new ArrayDeque<>();
    private final List<String> finished = new ArrayList<>();
    private Region current;
    private long startNanos;

    ProfileRun(Path directory, String asprof) {
        this.directory = directory;
        this.sampler = new Sampler(asprof, directory);
    }

    @SubscribeEvent
    void onAboutToStart(ServerAboutToStartEvent event) {
        begin("spawn");
    }

    @SubscribeEvent
    void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            FormulaCount.write(directory.resolve("formula.tsv"), level);
            BiomeMap.write(directory.resolve("biome-map.tsv"), level);
            TerrainSample.write(directory.resolve("terrain.tsv"), level);
        }
    }

    @SubscribeEvent
    void onStarted(ServerStartedEvent event) {
        MinecraftServer server = event.getServer();
        ServerLevel overworld = server.overworld();
        end(new Region("spawn", Level.OVERWORLD, new ChunkPos(overworld.getSharedSpawnPos()), 11), overworld);

        Random random = new Random(overworld.getSeed());
        // Commonest cases first, in case the run is cut short.
        for (int i = 1; i <= DEPLOYMENTS; i++) {
            waiting.add(new Region("deployment-%d".formatted(i), Level.OVERWORLD, landColumn(overworld, random), DEPLOYMENT_RADIUS));
        }
        waiting.add(new Region("nether", Level.NETHER, new ChunkPos(60, 60), DEPLOYMENT_RADIUS));
        waiting.add(new Region("end", Level.END, new ChunkPos(120, 120), DEPLOYMENT_RADIUS));
        waiting.add(new Region("twilight_forest", dimension("twilightforest:twilight_forest"), new ChunkPos(60, 60), DEPLOYMENT_RADIUS));
        waiting.add(new Region("overworld-wide", Level.OVERWORLD, landColumn(overworld, random), 8));
        waiting.removeIf(region -> server.getLevel(region.dimension()) == null);
    }

    @SubscribeEvent
    void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        MinecraftServer server = event.getServer();
        if (current != null) {
            ServerLevel level = server.getLevel(current.dimension());
            ServerChunkCache chunks = level.getChunkSource();
            if (ChunkPos.rangeClosed(current.center(), current.radius()).anyMatch(pos -> chunks.getChunkNow(pos.x, pos.z) == null)) {
                return;
            }
            end(current, level);
            chunks.removeRegionTicket(LOADING, current.center(), current.radius(), current.center());
        }
        current = waiting.poll();
        if (current == null) {
            server.halt(false);
            return;
        }
        begin(current.name());
        server.getLevel(current.dimension()).getChunkSource()
                .addRegionTicket(LOADING, current.center(), current.radius(), current.center());
    }

    private void begin(String name) {
        LOGGER.info("Profiling {}", name);
        Timings.region = name;
        sampler.start();
        startNanos = System.nanoTime();
    }

    private void end(Region region, ServerLevel level) {
        long millis = (System.nanoTime() - startNanos) / 1_000_000;
        sampler.stop(region.name());
        Timings.region = "between";
        String biomes = ChunkPos.rangeClosed(region.center(), region.radius())
                .map(pos -> level.getBiome(pos.getMiddleBlockPosition(level.getSeaLevel())).unwrapKey().orElseThrow().location().toString())
                .collect(Collectors.groupingBy(biome -> biome, Collectors.counting()))
                .entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(Collectors.joining(" "));
        int side = 2 * region.radius() + 1;
        finished.add(String.join("\t", region.name(), region.dimension().location().toString(),
                Integer.toString(region.center().getMiddleBlockX()), Integer.toString(region.center().getMiddleBlockZ()),
                Integer.toString(side * side), Long.toString(millis), biomes));
        LOGGER.info("Generated {} in {} ms", region.name(), millis);
        write(level.getServer());
    }

    private void write(MinecraftServer server) {
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(directory.resolve("regions.tsv")))) {
            out.println("region\tdimension\tx\tz\tchunks\twall_ms\tbiomes");
            finished.forEach(out::println);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        PlacedStarts.write(directory.resolve("starts.tsv"), server.registryAccess());
        Report.writeTimings(directory.resolve("timings.tsv"), server.registryAccess());
    }

    private static ResourceKey<Level> dimension(String id) {
        return ResourceKey.create(Registries.DIMENSION, new ResourceLocation(id));
    }

    /** Picks a dry column the way an expedition does: evenly by area, in a ring around spawn. */
    private static ChunkPos landColumn(ServerLevel level, Random random) {
        BlockPos spawn = level.getSharedSpawnPos();
        while (true) {
            double min = MIN_DISTANCE;
            double max = MAX_DISTANCE;
            double radius = Math.sqrt(min * min + random.nextDouble() * (max * max - min * min));
            double bearing = 2 * Math.PI * random.nextDouble();
            int x = spawn.getX() + (int) (radius * Math.cos(bearing));
            int z = spawn.getZ() + (int) (radius * Math.sin(bearing));
            int floor = level.getChunkSource().getGenerator().getBaseHeight(
                    x, z, Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState());
            if (floor >= level.getSeaLevel()) {
                return new ChunkPos(x >> 4, z >> 4);
            }
        }
    }
}
