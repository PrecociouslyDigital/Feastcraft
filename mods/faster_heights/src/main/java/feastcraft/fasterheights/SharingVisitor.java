package feastcraft.fasterheights;

import java.util.IdentityHashMap;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.world.level.levelgen.DensityFunction;

/**
 * Lets {@code mapAll} map each part of a terrain formula once. The vanilla formula refers to parts such as
 * the continents noise thousands of times.
 */
public final class SharingVisitor implements DensityFunction.Visitor {
    private final DensityFunction.Visitor visitor;
    private final Map<DensityFunction, DensityFunction> mapped = new IdentityHashMap<>();

    public SharingVisitor(DensityFunction.Visitor visitor) {
        this.visitor = visitor;
    }

    @Override
    public DensityFunction apply(DensityFunction function) {
        return visitor.apply(function);
    }

    @Override
    public DensityFunction.NoiseHolder visitNoise(DensityFunction.NoiseHolder noise) {
        return visitor.visitNoise(noise);
    }

    /** The earlier result for this part, or null if there is none. */
    @Nullable
    public DensityFunction recall(DensityFunction function) {
        return mapped.get(function);
    }

    /** Saves a result for {@link #recall}. */
    public void remember(DensityFunction function, DensityFunction result) {
        mapped.put(function, result);
    }
}
