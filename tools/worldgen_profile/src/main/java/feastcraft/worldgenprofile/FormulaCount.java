package feastcraft.worldgenprofile;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.DensityFunction;
import net.minecraft.world.level.levelgen.DensityFunctions;
import net.minecraft.world.level.levelgen.NoiseRouter;

/** Counts the pieces of a dimension's terrain formula, which the game copies for every chunk and height lookup. */
final class FormulaCount {
    private static final int REPEATS = 50;

    private static final class TypeCount {
        long visits;
        long distinct;
        /** Distinct pieces that are, or contain, a cache marker. */
        long aboveMarker;
    }

    private final Map<DensityFunction, DensityFunction> distinct = new HashMap<>();
    private final Map<String, TypeCount> types = new TreeMap<>();

    static void write(Path file, ServerLevel level) {
        NoiseRouter router = level.getChunkSource().randomState().router();
        FormulaCount count = new FormulaCount();
        router.mapAll(count::visit);
        count.distinct.keySet().forEach(count::classify);

        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file))) {
            out.println("type\tvisits\tdistinct\tabove_marker");
            count.types.entrySet().stream()
                    .sorted(Comparator.comparingLong(entry -> -entry.getValue().visits))
                    .forEach(entry -> out.println(String.join("\t", entry.getKey(),
                            Long.toString(entry.getValue().visits),
                            Long.toString(entry.getValue().distinct),
                            Long.toString(entry.getValue().aboveMarker))));
            out.println("copy_ms\t" + millisPerRun(() -> router.mapAll(function -> function)));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private DensityFunction visit(DensityFunction function) {
        type(function).visits++;
        return distinct.computeIfAbsent(function, key -> key);
    }

    private void classify(DensityFunction function) {
        TypeCount type = type(function);
        type.distinct++;
        boolean[] marked = {false};
        function.mapAll(piece -> {
            marked[0] |= piece instanceof DensityFunctions.MarkerOrMarked;
            return piece;
        });
        if (marked[0]) {
            type.aboveMarker++;
        }
    }

    private TypeCount type(DensityFunction function) {
        return types.computeIfAbsent(function.getClass().getName(), name -> new TypeCount());
    }

    private static double millisPerRun(Runnable work) {
        for (int i = 0; i < REPEATS; i++) {
            work.run();
        }
        long start = System.nanoTime();
        for (int i = 0; i < REPEATS; i++) {
            work.run();
        }
        return (System.nanoTime() - start) / 1e6 / REPEATS;
    }
}
