package feastcraft.worldgentweaks.mixin;

import com.teamabnormals.savage_and_ravage.common.levelgen.feature.EnclosureFeature;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Copies of a feature share the objects in its fields, so each placement starts with its own position. */
@Mixin(EnclosureFeature.class)
public abstract class EnclosureFeatureMixin {
    @Shadow(remap = false)
    @Final
    @Mutable
    private BlockPos.MutableBlockPos currentPos;

    @Inject(method = "place", at = @At("HEAD"))
    private void worldgentweaks$ownPosition(FeaturePlaceContext<NoneFeatureConfiguration> context, CallbackInfoReturnable<Boolean> cir) {
        currentPos = new BlockPos.MutableBlockPos();
    }
}
