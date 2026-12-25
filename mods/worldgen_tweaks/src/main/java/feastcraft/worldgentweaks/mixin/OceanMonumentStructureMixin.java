package feastcraft.worldgentweaks.mixin;

import com.bawnorton.mixinsquared.TargetHandler;
import feastcraft.worldgentweaks.AbyssalChasmSearch;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeSource;
import net.minecraft.world.level.biome.Climate;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.OceanMonumentStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = OceanMonumentStructure.class, priority = 1500)
public abstract class OceanMonumentStructureMixin {
    @TargetHandler(mixin = "com.github.alexmodguy.alexscaves.mixin.OceanMonumentStructureMixin", name = "ac_findGenerationPoint")
    @Redirect(method = "@MixinSquared:Handler", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/level/biome/BiomeSource;getBiomesWithin(IIIILnet/minecraft/world/level/biome/Climate$Sampler;)Ljava/util/Set;"))
    private Set<Holder<Biome>> worldgentweaks$skipChasmSearch(BiomeSource biomes, int x, int y, int z, int radius, Climate.Sampler sampler,
            Structure.GenerationContext context, CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        return AbyssalChasmSearch.biomesWithin(biomes, x, y, z, radius, sampler, context.seed());
    }
}
