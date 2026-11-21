package feastcraft.expeditions.mixin;

import feastcraft.expeditions.ExpeditionsConfig;
import feastcraft.expeditions.expedition.RaidLedger;
import feastcraft.expeditions.expedition.ThreatCurve;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Hunger drains faster as a player's raid goes on, by multiplying the exhaustion they cause. We scale
 * the input rather than FoodData's threshold because Puffish Attributes already modifies that constant.
 */
@Mixin(Player.class)
abstract class PlayerMixin {
    @ModifyVariable(method = "causeFoodExhaustion", at = @At("HEAD"), argsOnly = true)
    private float feastcraft$drainFaster(float exhaustion) {
        if (!ExpeditionsConfig.THREAT_ENABLED.get() || !((Object) this instanceof ServerPlayer player)) {
            return exhaustion;
        }
        return exhaustion * (float) multiplierOf(player);
    }

    private static double multiplierOf(ServerPlayer player) {
        return RaidLedger.get(player.server).raidOf(player.getUUID())
                .<Double>map(raid -> ThreatCurve.hunger(player.server.overworld().getGameTime() - raid.startedAt()))
                .orElse(1.0);
    }
}
