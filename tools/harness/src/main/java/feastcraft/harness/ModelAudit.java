package feastcraft.harness;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/** Finds the items and blocks that would draw as the purple and black placeholder. */
final class ModelAudit {
    // Some blocks, such as redstone wire, have over a thousand states.
    private static final int STATES_PER_BLOCK = 16;

    private ModelAudit() {
    }

    static JsonObject run(Minecraft minecraft) {
        JsonObject report = new JsonObject();
        report.add("items", names(BuiltInRegistries.ITEM.stream()
                .filter(item -> isBroken(minecraft, itemModel(minecraft, new ItemStack(item)), null))
                .map(item -> BuiltInRegistries.ITEM.getKey(item).toString())));
        report.add("blocks", names(BuiltInRegistries.BLOCK.stream()
                .flatMap(block -> sample(block.getStateDefinition().getPossibleStates()))
                .filter(state -> isBroken(minecraft, minecraft.getBlockRenderer().getBlockModelShaper().getBlockModel(state), state))
                .map(BlockState::toString)));
        return report;
    }

    // Buckets of fish, among others, pick the model to draw in their overrides.
    private static BakedModel itemModel(Minecraft minecraft, ItemStack stack) {
        return minecraft.getItemRenderer().getModel(stack, null, null, 0);
    }

    private static Stream<BlockState> sample(List<BlockState> states) {
        int step = Math.max(1, states.size() / STATES_PER_BLOCK);
        return Stream.iterate(0, index -> index < states.size(), index -> index + step).map(states::get);
    }

    private static boolean isBroken(Minecraft minecraft, BakedModel model, BlockState state) {
        if (model == minecraft.getModelManager().getMissingModel()) {
            return true;
        }
        return Stream.concat(Stream.of(Direction.values()), Stream.of((Direction) null))
                .flatMap(side -> quads(model, state, side).stream())
                .anyMatch(quad -> quad.getSprite().contents().name().equals(MissingTextureAtlasSprite.getLocation()));
    }

    // Some models need a real level to answer. Without one they throw, or return null.
    private static List<BakedQuad> quads(BakedModel model, BlockState state, Direction side) {
        try {
            List<BakedQuad> quads = model.getQuads(state, side, RandomSource.create(0));
            return quads == null ? List.of() : quads;
        } catch (RuntimeException e) {
            return List.of();
        }
    }

    private static JsonElement names(Stream<String> names) {
        JsonArray array = new JsonArray();
        names.sorted().forEach(array::add);
        return array;
    }
}
