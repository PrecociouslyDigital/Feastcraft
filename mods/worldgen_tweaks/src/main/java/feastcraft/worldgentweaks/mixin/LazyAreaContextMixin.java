package feastcraft.worldgentweaks.mixin;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import twilightforest.world.components.layer.vanillalegacy.context.LazyAreaContext;

/**
 * Gives each thread its own copy of {@code rval}, Twilight Forest's random state. LazyArea's lock
 * normally protects it, but the Twilight Forest Thread Safety Addon picks biomes without that lock,
 * which makes them differ between runs.
 */
@Mixin(value = LazyAreaContext.class, remap = false)
public abstract class LazyAreaContextMixin {
    @Unique
    private final ThreadLocal<long[]> worldgentweaks$random = ThreadLocal.withInitial(() -> new long[1]);

    @Redirect(method = {"initRandom", "nextRandom"}, at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD,
            target = "Ltwilightforest/world/components/layer/vanillalegacy/context/LazyAreaContext;rval:J"))
    private void worldgentweaks$set(LazyAreaContext context, long value) {
        worldgentweaks$random.get()[0] = value;
    }

    @Redirect(method = "nextRandom", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Ltwilightforest/world/components/layer/vanillalegacy/context/LazyAreaContext;rval:J"))
    private long worldgentweaks$get(LazyAreaContext context) {
        return worldgentweaks$random.get()[0];
    }
}
