package feastcraft.worldgentweaks.mixin;

import feastcraft.worldgentweaks.CopyableFeature;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Places a copy of the feature each time. Some features, such as Blueprint's trees, keep what they are
 * building in fields, and Distant Horizons places features on several threads at once.
 *
 * <p>The priority applies this after C2ME, which overwrites the whole method.
 */
@Mixin(value = ConfiguredFeature.class, priority = 1500)
public abstract class ConfiguredFeatureMixin {
    @Redirect(method = "place", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/world/level/levelgen/feature/ConfiguredFeature;feature:Lnet/minecraft/world/level/levelgen/feature/Feature;"))
    private Feature<?> worldgentweaks$copyFeature(ConfiguredFeature<?, ?> configured) {
        return ((CopyableFeature) configured.feature()).worldgentweaks$copy();
    }
}
