package feastcraft.smithy.harvest;

import feastcraft.smithy.mixin.CropBlockAccessor;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.eventbus.api.Event;
import slimeknights.tconstruct.common.TinkerTags;
import slimeknights.tconstruct.library.events.TinkerToolEvent.ToolHarvestEvent;

/**
 * Replants ripe crops that drop no {@code tconstruct:seeds} item, such as Croptopia's, which
 * Tinkers' harvest would otherwise break.
 *
 * <p>The crop goes back to age 0 and keeps its other block state. If the drops include the
 * planting item, one is used up.
 */
public final class SeedlessCropHarvest {
    private SeedlessCropHarvest() {
    }

    public static void onToolHarvest(ToolHarvestEvent event) {
        BlockState state = event.getState();
        if (!(state.getBlock() instanceof CropBlock crop) || !handledAsCrop(state, event.getPlayer())
                || !crop.isMaxAge(state)) {
            return;
        }
        ServerLevel level = event.getWorld();
        BlockPos pos = event.getPos();
        ItemStack tool = event.getContext().getItemInHand();
        List<ItemStack> drops = Block.getDrops(state, level, pos, level.getBlockEntity(pos), event.getPlayer(), tool);
        if (drops.stream().anyMatch(drop -> drop.is(TinkerTags.Items.SEEDS))) {
            return;
        }

        Item planter = state.getBlock().getCloneItemStack(level, pos, state).getItem();
        drops.stream().filter(drop -> drop.is(planter)).findFirst().ifPresent(drop -> drop.shrink(1));
        level.setBlockAndUpdate(pos, state.setValue(((CropBlockAccessor) crop).feastcraft$getAgeProperty(), 0));
        state.spawnAfterBreak(level, pos, tool, true);
        level.playSound(null, pos, state.getSoundType(level, pos, event.getPlayer()).getBreakSound(),
                SoundSource.BLOCKS, 1.0F, 1.0F);
        drops.forEach(drop -> Block.popResource(level, pos, drop));
        event.setResult(Event.Result.ALLOW);
    }

    /** Mirrors the order in which Tinkers checks its harvestable, interact and stackable tags. */
    private static boolean handledAsCrop(BlockState state, Player player) {
        return state.is(TinkerTags.Blocks.HARVESTABLE_CROPS)
                && !(player != null && state.is(TinkerTags.Blocks.HARVESTABLE_INTERACT))
                && !state.is(TinkerTags.Blocks.HARVESTABLE_STACKABLE);
    }
}
