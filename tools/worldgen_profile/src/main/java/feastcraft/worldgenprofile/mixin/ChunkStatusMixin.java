package feastcraft.worldgenprofile.mixin;

import feastcraft.worldgenprofile.Timings;
import net.minecraft.world.level.chunk.ChunkStatus;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChunkStatus.class)
public abstract class ChunkStatusMixin {
    @Inject(method = "generate", at = @At("HEAD"))
    private void worldgenprofile$enter(CallbackInfoReturnable<?> cir) {
        Timings.enter(Timings.Kind.STAGE, this);
    }

    @Inject(method = "generate", at = @At("RETURN"))
    private void worldgenprofile$exit(CallbackInfoReturnable<?> cir) {
        Timings.exit(true);
    }
}
