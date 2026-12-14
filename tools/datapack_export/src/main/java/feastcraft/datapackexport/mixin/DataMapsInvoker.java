package feastcraft.datapackexport.mixin;

import com.leclowndu93150.thaumaturge.platform.registries.datamaps.DataMaps;
import net.minecraft.core.RegistryAccess;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

/** Resolves the data map files a load read, which Thaumaturge otherwise only does once a server binds its tags. */
@Mixin(value = DataMaps.class, remap = false)
public interface DataMapsInvoker {
    @Invoker("resolve")
    static void feastcraft_datapack_export$resolve(RegistryAccess registries) {
        throw new AssertionError();
    }
}
