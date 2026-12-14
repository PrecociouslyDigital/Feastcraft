package feastcraft.datapackexport;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.content.aspect.AspectIndexBuilder;
import com.leclowndu93150.thaumaturge.content.aspect.EntityAspects;
import com.leclowndu93150.thaumaturge.platform.registries.datamaps.DataMapType;
import feastcraft.datapackexport.mixin.DataMapsInvoker;
import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.crafting.RecipeManager;

/**
 * {@code aspects.tsv}: the aspects Thaumaturge gives items and mobs, by kind and id:
 * {@code item	minecraft:iron_ingot	metallum:15}. Items include the ones Thaumaturge works out from
 * recipes, as a server would. The compatibility datapack's data maps are left out, so the tool that
 * writes that datapack never builds on its own output.
 */
final class AspectList {
    private static final String COMPAT_PACK = "data/feastcraft_thaumcraft_compat";

    private AspectList() {
    }

    /** Needs the load's item tags bound, since Thaumaturge's own entries name tags. */
    static void write(Path output, ResourceManager resources, RecipeManager recipes, RegistryAccess registries) {
        DataMapsInvoker.feastcraft_datapack_export$setPendingFiles(dataMapFiles(resources));
        DataMapsInvoker.feastcraft_datapack_export$resolve(registries);
        var index = AspectIndexBuilder.build(recipes, registries);
        Stream<String> items = BuiltInRegistries.ITEM.stream()
                .map(item -> line("item", BuiltInRegistries.ITEM.getKey(item), index.of(item)));
        Stream<String> entities = BuiltInRegistries.ENTITY_TYPE.stream()
                .map(type -> line("entity", BuiltInRegistries.ENTITY_TYPE.getKey(type), EntityAspects.of(type)));
        try {
            Files.write(output.resolve("aspects.tsv"), Stream.concat(items, entities)
                    .filter(line -> !line.endsWith("\t"))
                    .sorted()
                    .toList());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Each data map's files, lowest pack first, as Thaumaturge's own loader reads them. */
    private static Map<DataMapType<?, ?>, List<JsonObject>> dataMapFiles(ResourceManager resources) {
        Map<DataMapType<?, ?>, List<JsonObject>> files = new HashMap<>();
        for (DataMapType<?, ?> type : DataMapsInvoker.feastcraft_datapack_export$types().values()) {
            ResourceLocation path = ResourceLocation.fromNamespaceAndPath(type.id().getNamespace(),
                    DataMapsInvoker.feastcraft_datapack_export$folder(type.registryKey().location())
                            + "/" + type.id().getPath() + ".json");
            files.put(type, resources.getResourceStack(path).stream()
                    .filter(resource -> !resource.sourcePackId().equals(COMPAT_PACK))
                    .map(AspectList::json)
                    .toList());
        }
        return files;
    }

    private static JsonObject json(Resource resource) {
        try (Reader reader = resource.openAsReader()) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static String line(String kind, ResourceLocation id, com.leclowndu93150.thaumaturge.api.aspect.AspectList aspects) {
        return kind + "\t" + id + "\t" + aspects.entries().stream()
                .map(AspectList::name)
                .sorted()
                .collect(Collectors.joining(" "));
    }

    /** The aspect's name without its namespace: {@code metallum:15}. */
    private static String name(AspectInstance entry) {
        return entry.aspect().unwrapKey().orElseThrow().location().getPath() + ":" + entry.amount();
    }
}
