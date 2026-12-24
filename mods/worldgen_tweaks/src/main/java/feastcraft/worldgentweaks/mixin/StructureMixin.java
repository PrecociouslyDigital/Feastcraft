package feastcraft.worldgentweaks.mixin;

import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.core.QuartPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.structures.ShipwreckStructure;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Structure.class)
public abstract class StructureMixin {
    /**
     * Checks a shipwreck's biome early. The game's own check comes after an Alex's Caves biome search
     * that takes hundreds of milliseconds.
     */
    @Inject(method = "findValidGenerationPoint", at = @At("HEAD"), cancellable = true)
    private void worldgentweaks$checkShipwreckBiome(Structure.GenerationContext context,
            CallbackInfoReturnable<Optional<Structure.GenerationStub>> cir) {
        if ((Object) this instanceof ShipwreckStructure shipwreck
                && !context.validBiome().test(worldgentweaks$biomeAtWreck(shipwreck, context))) {
            cir.setReturnValue(Optional.empty());
        }
    }

    private static Holder<Biome> worldgentweaks$biomeAtWreck(ShipwreckStructure shipwreck, Structure.GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX();
        int z = context.chunkPos().getMiddleBlockZ();
        Heightmap.Types ground = shipwreck.isBeached ? Heightmap.Types.WORLD_SURFACE_WG : Heightmap.Types.OCEAN_FLOOR_WG;
        int y = context.chunkGenerator().getFirstOccupiedHeight(x, z, ground, context.heightAccessor(), context.randomState());
        return context.chunkGenerator().getBiomeSource().getNoiseBiome(
                QuartPos.fromBlock(x), QuartPos.fromBlock(y), QuartPos.fromBlock(z), context.randomState().sampler());
    }
}
