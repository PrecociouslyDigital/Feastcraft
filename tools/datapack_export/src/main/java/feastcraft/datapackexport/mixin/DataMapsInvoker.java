package feastcraft.datapackexport.mixin;

import com.google.gson.JsonObject;
import com.leclowndu93150.thaumaturge.platform.registries.datamaps.DataMapType;
import com.leclowndu93150.thaumaturge.platform.registries.datamaps.DataMaps;
import java.util.List;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Thaumaturge's data map loading, which it otherwise only finishes once a server binds its tags. */
@Mixin(value = DataMaps.class, remap = false)
public interface DataMapsInvoker {
    @Invoker("types")
    static Map<ResourceLocation, DataMapType<?, ?>> feastcraft_datapack_export$types() {
        throw new AssertionError();
    }

    @Invoker("folder")
    static String feastcraft_datapack_export$folder(ResourceLocation registry) {
        throw new AssertionError();
    }

    @Accessor("pendingFiles")
    static void feastcraft_datapack_export$setPendingFiles(Map<DataMapType<?, ?>, List<JsonObject>> files) {
        throw new AssertionError();
    }

    @Invoker("resolve")
    static void feastcraft_datapack_export$resolve(RegistryAccess registries) {
        throw new AssertionError();
    }
}
