package feastcraft.worldgentweaks.mixin;

import com.teamabnormals.blueprint.common.world.modification.ModdedBiomeSource;
import net.minecraft.world.level.biome.BiomeSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(value = ModdedBiomeSource.class, remap = false)
public interface ModdedBiomeSourceAccessor {
    @Accessor("originalSource")
    BiomeSource worldgentweaks$originalSource();
}
