package feastcraft.worldgenprofile.mixin;

import feastcraft.worldgenprofile.Timings;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(NoiseBasedChunkGenerator.class)
public abstract class NoiseBasedChunkGeneratorMixin {
    @Inject(method = "doCreateBiomes", at = @At("HEAD"))
    private void worldgenprofile$enterBiomes(CallbackInfo ci) {
        Timings.enter(Timings.Kind.BIOMES, "biomes");
    }

    @Inject(method = "doCreateBiomes", at = @At("RETURN"))
    private void worldgenprofile$exitBiomes(CallbackInfo ci) {
        Timings.exit(true);
    }

    @Inject(method = "doFill", at = @At("HEAD"))
    private void worldgenprofile$enterNoise(CallbackInfoReturnable<?> cir) {
        Timings.enter(Timings.Kind.NOISE, "noise");
    }

    @Inject(method = "doFill", at = @At("RETURN"))
    private void worldgenprofile$exitNoise(CallbackInfoReturnable<?> cir) {
        Timings.exit(true);
    }

    @Inject(method = "iterateNoiseColumn", at = @At("HEAD"))
    private void worldgenprofile$enterHeightLookup(CallbackInfoReturnable<?> cir) {
        Timings.enter(Timings.Kind.HEIGHT_LOOKUP, "height_lookup");
    }

    @Inject(method = "iterateNoiseColumn", at = @At("RETURN"))
    private void worldgenprofile$exitHeightLookup(CallbackInfoReturnable<?> cir) {
        Timings.exit(true);
    }
}
