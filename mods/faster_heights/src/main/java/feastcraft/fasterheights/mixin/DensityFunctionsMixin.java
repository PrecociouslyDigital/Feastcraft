package feastcraft.fasterheights.mixin;

import feastcraft.fasterheights.SharingVisitor;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Makes these formula parts reuse the results saved in a {@link SharingVisitor}. */
@Mixin(value = {DensityFunctions.HolderHolder.class, DensityFunctions.Spline.class}, targets = {
        "net.minecraft.world.level.levelgen.DensityFunctions$Ap2",
        "net.minecraft.world.level.levelgen.DensityFunctions$BlendDensity",
        "net.minecraft.world.level.levelgen.DensityFunctions$RangeChoice",
        "net.minecraft.world.level.levelgen.DensityFunctions$ShiftedNoise",
        "net.minecraft.world.level.levelgen.DensityFunctions$WeirdScaledSampler"
})
public abstract class DensityFunctionsMixin {
    @Inject(method = "mapAll(Lnet/minecraft/world/level/levelgen/DensityFunction$Visitor;)Lnet/minecraft/world/level/levelgen/DensityFunction;",
            at = @At("HEAD"), cancellable = true)
    private void fasterheights$recall(DensityFunction.Visitor visitor, CallbackInfoReturnable<DensityFunction> cir) {
        if (visitor instanceof SharingVisitor sharing) {
            DensityFunction result = sharing.recall((DensityFunction) this);
            if (result != null) {
                cir.setReturnValue(result);
            }
        }
    }

    @Inject(method = "mapAll(Lnet/minecraft/world/level/levelgen/DensityFunction$Visitor;)Lnet/minecraft/world/level/levelgen/DensityFunction;",
            at = @At("RETURN"))
    private void fasterheights$remember(DensityFunction.Visitor visitor, CallbackInfoReturnable<DensityFunction> cir) {
        if (visitor instanceof SharingVisitor sharing) {
            sharing.remember((DensityFunction) this, cir.getReturnValue());
        }
    }
}
