package feastcraft.worldgenprofile;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.stream.Stream;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;

/** Every structure the generator decided to place, for comparing two runs with the same seed. */
public final class PlacedStarts {
    private record Placed(String region, StructureStart start) {
    }

    private static final Queue<Placed> STARTS = new ConcurrentLinkedQueue<>();

    private PlacedStarts() {
    }

    /** Records a start under the region now being generated. */
    public static void add(StructureStart start) {
        STARTS.add(new Placed(Timings.region, start));
    }

    static void write(Path file, RegistryAccess registries) {
        Registry<Structure> structures = registries.registryOrThrow(Registries.STRUCTURE);
        Stream<String> lines = STARTS.stream().map(placed -> {
            StructureStart start = placed.start();
            BoundingBox box = start.getBoundingBox();
            return String.join("\t", placed.region(), structures.getKey(start.getStructure()).toString(),
                    Integer.toString(start.getChunkPos().x), Integer.toString(start.getChunkPos().z),
                    Integer.toString(start.getPieces().size()),
                    "%d,%d,%d..%d,%d,%d".formatted(box.minX(), box.minY(), box.minZ(), box.maxX(), box.maxY(), box.maxZ()));
        }).sorted();
        try {
            Files.write(file, (Iterable<String>) Stream.concat(
                    Stream.of("region\tstructure\tchunk_x\tchunk_z\tpieces\tbox"), lines)::iterator);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
