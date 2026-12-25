package feastcraft.worldgentweaks.mixin;

import feastcraft.worldgentweaks.CopyableFeature;
import net.minecraft.world.level.levelgen.feature.Feature;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(Feature.class)
public abstract class FeatureMixin implements CopyableFeature, Cloneable {
    @Override
    public Feature<?> worldgentweaks$copy() {
        try {
            return (Feature<?>) super.clone();
        } catch (CloneNotSupportedException e) {
            throw new AssertionError(e);
        }
    }
}
