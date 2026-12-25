package feastcraft.worldgentweaks.mixin;

import com.teamabnormals.endergetic.common.levelgen.structure.structures.EetleNestPieces;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.synth.PerlinNoise;
import net.minecraft.world.level.levelgen.synth.PerlinSimplexNoise;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Every nest and corrock shelf shares these static collections, so they must be thread-safe. */
@Mixin(value = EetleNestPieces.class, remap = false)
public abstract class EetleNestPiecesMixin {
    @Shadow
    @Final
    @Mutable
    private static Set<BoundingBox> GENERATING_BOUNDS;

    @Shadow
    @Final
    @Mutable
    private static Map<Long, PerlinSimplexNoise> SURFACE_NOISE;

    @Shadow
    @Final
    @Mutable
    private static Map<Long, PerlinNoise> UNDERGROUND_NOISE;

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void worldgentweaks$useConcurrentCollections(CallbackInfo ci) {
        GENERATING_BOUNDS = ConcurrentHashMap.newKeySet();
        SURFACE_NOISE = new ConcurrentHashMap<>();
        UNDERGROUND_NOISE = new ConcurrentHashMap<>();
    }
}
