package feastcraft.expeditions.gametest;

import static feastcraft.expeditions.gametest.TestFixtures.base;

import com.mojang.authlib.GameProfile;
import feastcraft.expeditions.Expeditions;
import feastcraft.expeditions.base.BaseDimension;
import feastcraft.expeditions.expedition.Deployment;
import feastcraft.expeditions.expedition.Expedition;
import feastcraft.expeditions.expedition.Passengers;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

/** The gate takes whoever is in range when it opens. */
@GameTestHolder(Expeditions.MOD_ID)
@PrefixGameTestTemplate(false)
public final class DeploymentTests {
    private static final BlockPos GATE = new BlockPos(0, 65, 0);
    private static final int SHORT_COUNTDOWN = 40;

    private DeploymentTests() {
    }

    @GameTest(template = "empty", batch = "deployment_range", timeoutTicks = 1200)
    public static void theGateTakesWhoeverIsInRangeWhenItOpens(GameTestHelper helper) {
        ServerLevel base = base(helper);
        loadGate(base, true);
        ServerPlayer leaver = playerAt(base, 2);
        ServerPlayer latecomer = playerAt(base, 40);

        helper.startSequence()
                .thenWaitUntil(() -> helper.assertTrue(Passengers.inRange(base, GATE).contains(leaver), "the gate's chunk has not loaded yet"))
                .thenExecute(() -> {
                    helper.assertTrue(Deployment.start(base, GATE, SHORT_COUNTDOWN), "the gate was busy");
                    helper.assertFalse(Deployment.start(base, GATE, SHORT_COUNTDOWN), "the gate started twice");
                })
                .thenIdle(SHORT_COUNTDOWN / 2)
                .thenExecute(() -> {
                    leaver.setPos(40, 65, 0);
                    latecomer.setPos(2, 65, 0);
                })
                .thenWaitUntil(() -> helper.assertTrue(Expedition.hasRaid(latecomer), "the player in range has not left yet"))
                .thenExecute(() -> {
                    helper.assertFalse(BaseDimension.isBase(latecomer.level()), "the player in range is still in the base");
                    helper.assertFalse(Expedition.hasRaid(leaver), "a player who walked away was taken");
                    Expedition.extract(latecomer);
                    remove(leaver);
                    remove(latecomer);
                    loadGate(base, false);
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", batch = "deployment_nobody", timeoutTicks = 200)
    public static void theGateReopensAtOnceWhenNobodyIsInRange(GameTestHelper helper) {
        ServerLevel base = base(helper);
        helper.assertTrue(Deployment.start(base, GATE, SHORT_COUNTDOWN), "the gate was busy");
        helper.startSequence()
                .thenIdle(SHORT_COUNTDOWN + 2)
                .thenExecute(() -> helper.assertTrue(Deployment.start(base, GATE, 1), "the gate is still busy after closing"))
                .thenIdle(3)
                .thenSucceed();
    }

    /** Fake players don't load the chunks around them, and entities in unloaded chunks can't be found. */
    private static void loadGate(ServerLevel base, boolean loaded) {
        for (int x = 0; x <= 2; x++) {
            base.setChunkForced(x, 0, loaded);
            base.getChunk(x, 0);
        }
    }

    private static ServerPlayer playerAt(ServerLevel base, int x) {
        ServerPlayer player = FakePlayerFactory.get(base, new GameProfile(UUID.randomUUID(), "deployment_" + x));
        player.setPos(x, 65, 0);
        base.addNewPlayer(player);
        return player;
    }

    private static void remove(ServerPlayer player) {
        player.serverLevel().removePlayerImmediately(player, Entity.RemovalReason.DISCARDED);
    }
}
