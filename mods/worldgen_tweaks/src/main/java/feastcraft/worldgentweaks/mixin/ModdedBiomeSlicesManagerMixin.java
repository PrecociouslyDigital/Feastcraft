package feastcraft.worldgentweaks.mixin;

import com.teamabnormals.blueprint.common.world.modification.ModdedBiomeSlicesManager;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import net.minecraft.core.Registry;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Sorts Blueprint's biome slices. Unsorted, their order changes every launch, and so do a seed's biomes.
 *
 * <p>Remove once <a href="https://github.com/team-abnormals/blueprint/pull/363">Blueprint PR #363</a>
 * ships, and turn on its {@code sort_modded_biome_slices} config.
 */
@Mixin(value = ModdedBiomeSlicesManager.class, remap = false)
public abstract class ModdedBiomeSlicesManagerMixin {
    @Redirect(method = "onServerAboutToStart", at = @At(value = "INVOKE", ordinal = 0, remap = true,
            target = "Lnet/minecraft/core/Registry;entrySet()Ljava/util/Set;"))
    private static <T> Set<Map.Entry<ResourceKey<T>, T>> worldgentweaks$sortSlices(Registry<T> slices) {
        return slices.entrySet().stream()
                .sorted(Comparator.comparing(entry -> entry.getKey().location(), ResourceLocation::compareNamespaced))
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }
}
