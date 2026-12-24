package feastcraft.expeditions.expedition;

import feastcraft.expeditions.Expeditions;
import feastcraft.expeditions.ExpeditionsConfig;
import java.util.Comparator;
import java.util.Optional;
import java.util.stream.IntStream;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;

/** Where a deployment will land, generated ahead of time so that nobody arrives before the terrain does. */
sealed interface DropSite {
    TicketType<ChunkPos> LOADING = TicketType.create(
            Expeditions.MOD_ID + ":deployment", Comparator.comparingLong(ChunkPos::toLong));
    int PRELOAD_RADIUS = 3;
    /**
     * How far around the landing chunks must be generated before anyone arrives. The client can't draw a chunk
     * without its neighbors, and the server only sends a chunk whose own neighbors are generated.
     */
    int REQUIRED_RADIUS = 2;

    record Unpicked() implements DropSite {
    }

    record Generating(BlockPos column) implements DropSite {
    }

    record Ready(BlockPos landing) implements DropSite {
    }

    /** Advances one tick toward {@link Ready}, picking a new column if this one has nowhere to stand. */
    default DropSite step(ServerLevel overworld) {
        if (this instanceof Unpicked) {
            return pick(overworld);
        }
        if (this instanceof Generating generating && isGenerated(overworld, new ChunkPos(generating.column()))) {
            Optional<BlockPos> landing = standingSpot(overworld, generating.column());
            if (landing.isEmpty()) {
                release(overworld);
                return new Unpicked();
            }
            return new Ready(landing.get());
        }
        return this;
    }

    /** Lets the chunks unload once nobody else needs them. */
    default void release(ServerLevel overworld) {
        if (this instanceof Generating generating) {
            release(overworld, new ChunkPos(generating.column()));
        } else if (this instanceof Ready ready) {
            release(overworld, new ChunkPos(ready.landing()));
        }
    }

    private static void release(ServerLevel overworld, ChunkPos chunk) {
        overworld.getChunkSource().removeRegionTicket(LOADING, chunk, PRELOAD_RADIUS, chunk);
    }

    /** Starts generating a random column, unless it turns out to be water. */
    private static DropSite pick(ServerLevel overworld) {
        int min = ExpeditionsConfig.DROP_MIN_DISTANCE.get();
        int max = Math.max(min, ExpeditionsConfig.DROP_MAX_DISTANCE.get());
        DropGeometry.Offset offset = DropGeometry.sample(overworld.random.nextDouble(), overworld.random.nextDouble(), min, max);
        BlockPos spawn = overworld.getSharedSpawnPos();
        BlockPos column = new BlockPos(spawn.getX() + (int) Math.floor(offset.x()), overworld.getSeaLevel(),
                spawn.getZ() + (int) Math.floor(offset.z()));
        if (!LandCheck.isDryLand(overworld, column.getX(), column.getZ())) {
            return new Unpicked();
        }
        ChunkPos chunk = new ChunkPos(column);
        overworld.getChunkSource().addRegionTicket(LOADING, chunk, PRELOAD_RADIUS, chunk);
        return new Generating(column);
    }

    private static boolean isGenerated(ServerLevel overworld, ChunkPos center) {
        return ChunkPos.rangeClosed(center, REQUIRED_RADIUS)
                .allMatch(chunk -> overworld.getChunkSource().getChunkNow(chunk.x, chunk.z) != null);
    }

    private static Optional<BlockPos> standingSpot(ServerLevel level, BlockPos near) {
        LevelChunk chunk = level.getChunkAt(near);
        ChunkPos chunkPos = chunk.getPos();
        return IntStream.range(0, 256)
                .mapToObj(i -> new BlockPos(chunkPos.getMinBlockX() + (i & 15), near.getY(), chunkPos.getMinBlockZ() + (i >> 4)))
                .sorted(Comparator.comparingInt(column -> column.distManhattan(near)))
                .map(column -> column.atY(chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column.getX(), column.getZ()) + 1))
                .filter(feet -> isSafeToStand(level, feet))
                .findFirst();
    }

    private static boolean isSafeToStand(ServerLevel level, BlockPos feet) {
        BlockPos ground = feet.below();
        return level.getBlockState(ground).isValidSpawn(level, ground, EntityType.PLAYER)
                && level.getFluidState(ground).isEmpty()
                && level.getFluidState(feet).isEmpty()
                && level.getFluidState(feet.above()).isEmpty()
                && level.noCollision(EntityType.PLAYER.getAABB(feet.getX() + 0.5, feet.getY(), feet.getZ() + 0.5));
    }
}
