package feastcraft.worldgenprofile.mixin;

import feastcraft.worldgenprofile.PlacedStarts;
import feastcraft.worldgenprofile.Timings;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Structure.class)
public abstract class StructureMixin {
    @Inject(method = "generate", at = @At("HEAD"))
    private void worldgenprofile$enter(CallbackInfoReturnable<StructureStart> cir) {
        Timings.enter(Timings.Kind.STRUCTURE_START, this);
    }

    @Inject(method = "generate", at = @At("RETURN"))
    private void worldgenprofile$exit(CallbackInfoReturnable<StructureStart> cir) {
        StructureStart start = cir.getReturnValue();
        Timings.exit(start.isValid());
        if (start.isValid()) {
            PlacedStarts.add(start);
        }
    }
}
