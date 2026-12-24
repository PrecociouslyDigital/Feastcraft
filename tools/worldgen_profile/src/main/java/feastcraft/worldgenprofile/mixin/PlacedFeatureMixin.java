package feastcraft.worldgenprofile.mixin;

import feastcraft.worldgenprofile.Timings;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(PlacedFeature.class)
public abstract class PlacedFeatureMixin {
    @Inject(method = "placeWithBiomeCheck", at = @At("HEAD"))
    private void worldgenprofile$enter(CallbackInfoReturnable<Boolean> cir) {
        Timings.enter(Timings.Kind.FEATURE, this);
    }

    @Inject(method = "placeWithBiomeCheck", at = @At("RETURN"))
    private void worldgenprofile$exit(CallbackInfoReturnable<Boolean> cir) {
        Timings.exit(cir.getReturnValueZ());
    }
}
