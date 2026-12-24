package feastcraft.worldgenprofile;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.levelgen.carver.ConfiguredWorldCarver;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.structure.Structure;

final class Report {
    private Report() {
    }

    static void writeTimings(Path file, RegistryAccess registries) {
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(file))) {
            out.println("region\tkind\tid\tparent_kind\tparent_id\tcalls\tsuccesses\ttotal_ms\tself_ms\tmax_ms");
            Timings.STATS.forEach((key, stat) -> {
                Timings.Work parent = key.parent();
                out.println(String.join("\t",
                        key.region(),
                        key.work().kind().name().toLowerCase(Locale.ROOT),
                        name(registries, key.work().subject()),
                        parent == null ? "" : parent.kind().name().toLowerCase(Locale.ROOT),
                        parent == null ? "" : name(registries, parent.subject()),
                        Long.toString(stat.calls.sum()),
                        Long.toString(stat.successes.sum()),
                        millis(stat.totalNanos.sum()),
                        millis(stat.selfNanos.sum()),
                        millis(stat.maxNanos.get())));
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String millis(long nanos) {
        return String.format(Locale.ROOT, "%.3f", nanos / 1e6);
    }

    private static String name(RegistryAccess registries, Object subject) {
        if (subject instanceof Structure structure) {
            return name(registries.registryOrThrow(Registries.STRUCTURE), structure);
        }
        if (subject instanceof PlacedFeature feature) {
            return name(registries.registryOrThrow(Registries.PLACED_FEATURE), feature);
        }
        if (subject instanceof ConfiguredWorldCarver<?> carver) {
            return name(registries.registryOrThrow(Registries.CONFIGURED_CARVER), carver);
        }
        return subject.toString();
    }

    private static <T> String name(Registry<T> registry, T value) {
        ResourceLocation id = registry.getKey(value);
        return id == null ? "unregistered:" + value.getClass().getName() : id.toString();
    }
}
