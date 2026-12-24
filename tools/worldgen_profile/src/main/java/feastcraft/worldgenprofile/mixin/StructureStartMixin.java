package feastcraft.worldgenprofile.mixin;

import feastcraft.worldgenprofile.Timings;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.levelgen.structure.Structure;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(StructureStart.class)
public abstract class StructureStartMixin {
    @Shadow
    @Final
    private Structure structure;

    @Inject(method = "placeInChunk", at = @At("HEAD"))
    private void worldgenprofile$enter(CallbackInfo ci) {
        Timings.enter(Timings.Kind.STRUCTURE_PLACE, structure);
    }

    @Inject(method = "placeInChunk", at = @At("RETURN"))
    private void worldgenprofile$exit(CallbackInfo ci) {
        Timings.exit(true);
    }
}
