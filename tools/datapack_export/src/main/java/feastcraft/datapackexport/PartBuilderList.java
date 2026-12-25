package feastcraft.datapackexport;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.recipe.TinkerRecipeTypes;
import slimeknights.tconstruct.library.recipe.material.MaterialRecipe;
import slimeknights.tconstruct.library.recipe.partbuilder.PartRecipe;
import slimeknights.tconstruct.library.tools.part.IMaterialItem;

/** {@code part_builder.tsv}: what Tinkers' Part Builder makes of each material. */
final class PartBuilderList {
    private PartBuilderList() {
    }

    static void write(Path output, RecipeManager recipes) throws IOException {
        List<MaterialRecipe> materials = recipes.getAllRecipesFor(TinkerRecipeTypes.MATERIAL.get()).stream()
                .filter(recipe -> !recipe.getMaterial().isUnknown())
                .toList();
        Stream<String> lines = recipes.getAllRecipesFor(TinkerRecipeTypes.PART_BUILDER.get()).stream()
                .filter(PartRecipe.class::isInstance)
                .map(PartRecipe.class::cast)
                .flatMap(part -> materials.stream()
                        .filter(material -> accepts(part, material.getMaterial()))
                        .map(material -> line(part, material)));
        Files.write(output.resolve("part_builder.tsv"), lines.sorted().toList());
    }

    private static boolean accepts(PartRecipe part, MaterialVariant material) {
        return (part.allowUncraftable() || material.get().isCraftable())
                && part.getRecipeOutput(material.getVariant(), 1).getItem() instanceof IMaterialItem item
                && item.canUseMaterial(material.getId());
    }

    private static String line(PartRecipe part, MaterialRecipe material) {
        int perCraft = part.getRecipeOutput(material.getMaterial().getVariant()).getCount();
        // Mirrors PartRecipe.assemble: one item worth several parts makes them all, unless it has a leftover.
        int count = !material.hasLeftover() && material.getValue() > part.getCost()
                ? perCraft * material.getValue() / part.getCost()
                : perCraft;
        ItemStack result = part.getRecipeOutput(material.getMaterial().getVariant(), count);
        ItemStack leftover = material.getLeftover(part.getCost());
        return String.join("\t",
                part.getId().toString(),
                material.getId().toString(),
                id(result),
                Integer.toString(count),
                material.getMaterial().getVariant().toString(),
                Integer.toString(material.getItemsUsed(part.getCost())),
                leftover.isEmpty() ? "" : id(leftover),
                leftover.isEmpty() ? "" : Integer.toString(leftover.getCount()));
    }

    private static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }
}
