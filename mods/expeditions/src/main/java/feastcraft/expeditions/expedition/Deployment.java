package feastcraft.expeditions.expedition;

import com.mojang.logging.LogUtils;
import feastcraft.expeditions.Expeditions;
import feastcraft.expeditions.TickTime;
import feastcraft.expeditions.base.BaseDimension;
import feastcraft.expeditions.exfil.ExfilCountdown;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

/**
 * The gate's countdown. It holds at zero until the drop site is generated, then sends whoever is in
 * range to one shared landing.
 */
@Mod.EventBusSubscriber(modid = Expeditions.MOD_ID)
public final class Deployment {
    private static final Logger LOGGER = LogUtils.getLogger();

    /** One group deploys at a time: the gate is the base's single door out. */
    @Nullable
    private static Deployment ACTIVE;

    private final BlockPos gate;
    private ExfilCountdown countdown;
    private DropSite site = new DropSite.Unpicked();

    private Deployment(BlockPos gate, int duration) {
        this.gate = gate;
        this.countdown = ExfilCountdown.start(duration);
    }

    /** Starts the countdown. Returns false if a deployment is already underway. */
    public static boolean start(ServerLevel base, BlockPos gate, int duration) {
        if (ACTIVE != null) {
            return false;
        }
        ACTIVE = new Deployment(gate, duration);
        LOGGER.info("Deployment started at {}", gate.toShortString());
        announce(base, Component.translatable("feastcraft_expeditions.gate.countdown", TickTime.format(duration)));
        return true;
    }

    @SubscribeEvent
    static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END && ACTIVE != null && ACTIVE.step(event.getServer())) {
            ACTIVE = null;
        }
    }

    @SubscribeEvent
    static void onServerStopping(ServerStoppingEvent event) {
        ACTIVE = null;
    }

    /** Advances one tick; returns true once the deployment is over. */
    private boolean step(MinecraftServer server) {
        ServerLevel overworld = server.overworld();
        ServerLevel base = BaseDimension.level(server);
        site = site.step(overworld);

        List<Entity> passengers = Passengers.inRange(base, gate);
        List<ServerPlayer> players = Passengers.players(passengers);
        if (countdown.isDue() && players.isEmpty()) {
            LOGGER.info("Deployment closed with nobody in range");
            announce(base, Component.translatable("feastcraft_expeditions.deploy.nobody"));
            site.release(overworld);
            return true;
        }
        if (countdown.isDue() && site instanceof DropSite.Ready ready) {
            LOGGER.info("Deployment of {} players and {} mobs to {}",
                    players.size(), passengers.size() - players.size(), ready.landing().toShortString());
            Passengers.send(passengers,
                    player -> Expedition.deploy(player, ready.landing()),
                    mob -> Expedition.arriveAtDrop(mob, ready.landing()));
            site.release(overworld);
            return true;
        }
        countdown = countdown.step(true);
        showCountdown(players, server.getTickCount());
        return false;
    }

    private void showCountdown(List<ServerPlayer> players, int tick) {
        if (tick % 20 != 0) {
            return;
        }
        Component message = countdown instanceof ExfilCountdown.AtZero
                ? Component.translatable("feastcraft_expeditions.deploy.loading")
                : Component.translatable("feastcraft_expeditions.deploy.countdown", TickTime.format(countdown.ticksLeft()));
        for (ServerPlayer player : players) {
            player.displayClientMessage(message, true);
            ServerLevel level = player.serverLevel();
            for (int i = 0; i < 8; i++) {
                double angle = Math.toRadians(i * 45);
                level.sendParticles(ParticleTypes.ENCHANT, player.getX() + Math.cos(angle) * 1.5,
                        player.getY() + 1.0, player.getZ() + Math.sin(angle) * 1.5, 1, 0.0, 0.05, 0.0, 0.0);
            }
            level.sendParticles(ParticleTypes.PORTAL, player.getX(), player.getY() + 1.2, player.getZ(), 4, 0.2, 0.3, 0.2, 0.5);
        }
    }

    private static void announce(ServerLevel base, Component message) {
        base.players().forEach(player -> player.displayClientMessage(message, false));
    }
}
