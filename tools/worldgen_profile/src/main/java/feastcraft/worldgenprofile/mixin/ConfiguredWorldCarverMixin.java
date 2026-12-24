package feastcraft.worldgenprofile.mixin;

import feastcraft.worldgenprofile.Timings;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ConfiguredWorldCarver.class)
public abstract class ConfiguredWorldCarverMixin {
    @Inject(method = "carve", at = @At("HEAD"))
    private void worldgenprofile$enter(CallbackInfoReturnable<Boolean> cir) {
        Timings.enter(Timings.Kind.CARVER, this);
    }

    @Inject(method = "carve", at = @At("RETURN"))
    private void worldgenprofile$exit(CallbackInfoReturnable<Boolean> cir) {
        Timings.exit(cir.getReturnValueZ());
    }
}
