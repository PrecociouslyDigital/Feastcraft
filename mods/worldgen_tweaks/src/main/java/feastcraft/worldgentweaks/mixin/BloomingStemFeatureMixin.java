package feastcraft.worldgentweaks.mixin;

import com.kyanite.deeperdarker.world.features.BloomingStemFeature;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Copies of a feature share the list in its field, so each placement starts with its own. */
@Mixin(BloomingStemFeature.class)
public abstract class BloomingStemFeatureMixin {
    @Shadow(remap = false)
    @Final
    @Mutable
    private List<Direction> history;

    @Inject(method = "place", at = @At("HEAD"))
    private void worldgentweaks$ownHistory(FeaturePlaceContext<NoneFeatureConfiguration> context, CallbackInfoReturnable<Boolean> cir) {
        history = new ArrayList<>(Collections.nCopies(5, Direction.UP));
    }
}
