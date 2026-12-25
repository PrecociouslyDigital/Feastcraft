package feastcraft.worldgentweaks;

import net.minecraft.world.level.levelgen.feature.Feature;

/** Lets a feature be copied. {@code FeatureMixin} makes every feature one of these. */
public interface CopyableFeature {
    /** A shallow copy, so objects held in fields are still shared with the original. */
    Feature<?> worldgentweaks$copy();
}
