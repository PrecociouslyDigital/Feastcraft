package feastcraft.expeditions.expedition;

import feastcraft.expeditions.Expeditions;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.AABB;

/**
 * Who a gate or a beacon takes: everyone in range at the moment it leaves, whoever called it.
 * That means every bound player and every mob not tagged {@code not_extractable}.
 */
public final class Passengers {
    public static final TagKey<EntityType<?>> NOT_EXTRACTABLE = TagKey.create(Registries.ENTITY_TYPE, Expeditions.id("not_extractable"));
    public static final int RADIUS = 8;
    public static final int HALF_HEIGHT = 6;

    private Passengers() {
    }

    /** Who would leave from here right now. */
    public static List<Entity> inRange(ServerLevel level, BlockPos center) {
        AABB zone = new AABB(center).inflate(RADIUS, HALF_HEIGHT, RADIUS);
        double centerX = center.getX() + 0.5;
        double centerZ = center.getZ() + 0.5;
        return new ArrayList<>(level.getEntities((Entity) null, zone, entity ->
                Math.hypot(entity.getX() - centerX, entity.getZ() - centerZ) <= RADIUS && rides(entity)));
    }

    private static boolean rides(Entity entity) {
        if (entity instanceof ServerPlayer player) {
            return player.isAlive() && Expedition.isBound(player);
        }
        return entity instanceof Mob mob && mob.isAlive() && !mob.getType().is(NOT_EXTRACTABLE);
    }

    /** The players among the passengers. */
    public static List<ServerPlayer> players(List<Entity> passengers) {
        return passengers.stream().filter(ServerPlayer.class::isInstance).map(ServerPlayer.class::cast).toList();
    }

    /** Dismounts and sends everyone. Players go first so that leashed mobs find their holder already there. */
    public static void send(List<Entity> passengers, Consumer<ServerPlayer> sendPlayer, Consumer<Entity> sendMob) {
        passengers.forEach(Entity::stopRiding);
        passengers.forEach(Entity::ejectPassengers);
        players(passengers).forEach(sendPlayer);
        passengers.stream()
                .filter(entity -> !(entity instanceof ServerPlayer) && !entity.isRemoved())
                .forEach(sendMob);
    }
}
