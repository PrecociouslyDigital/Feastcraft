package feastcraft.smithy.convert;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import feastcraft.smithy.Smithy;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Tier;
import net.minecraftforge.common.TierSortingRegistry;
import net.minecraftforge.common.crafting.AbstractIngredient;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.common.crafting.IIngredientSerializer;
import net.minecraftforge.registries.ForgeRegistries;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;
import slimeknights.tconstruct.tools.stats.HeadMaterialStats;

/**
 * Stands in a recipe for a retired item, and takes the Tinkers tools that item converts to.
 *
 * <p>A tool fits when its first part is the conversion's material and it has the conversion's
 * modifiers. A conversion from a vanilla tier (wood, stone, iron, diamond, netherite) also takes a
 * better first part:
 * <ul>
 * <li>{@code tier}, for tools: a head whose harvest tier is at least this one, or a head at least as
 * good as the conversion's that has its modifiers. A diamond pickaxe takes a cobalt pickaxe or an
 * iron one with the Diamond modifier, but not a wooden one with the Diamond modifier.
 * <li>{@code material_tier}, for armor: the same rule using the plating's Tinkers material tier.
 * </ul>
 * Every other material, such as gold or manasteel, has to match exactly.
 */
public final class TinkersToolIngredient extends AbstractIngredient {
    public static final ResourceLocation ID = Smithy.id("tinkers_tool");
    public static final Serializer SERIALIZER = new Serializer();

    private final Conversion conversion;
    private final Better better;

    private TinkersToolIngredient(Conversion conversion, Better better) {
        super(Stream.of(new Example(conversion)));
        this.conversion = conversion;
        this.better = better;
    }

    public static void register() {
        CraftingHelper.register(ID, SERIALIZER);
    }

    @Override
    public boolean test(ItemStack stack) {
        if (stack == null || !stack.is(conversion.item())) {
            return false;
        }
        ToolStack tool = ToolStack.from(stack);
        if (tool.getMaterials().size() == 0) {
            return false;
        }
        MaterialId first = tool.getMaterials().get(0).getId();
        boolean hasModifiers = conversion.modifiers().stream().allMatch(id -> tool.getModifiers().getLevel(id) > 0);
        if (first.equals(conversion.materials().get(0)) && hasModifiers) {
            return true;
        }
        return better.accepts(first, conversion.materials().get(0), hasModifiers);
    }

    @Override
    public boolean isSimple() {
        return false;
    }

    @Override
    public IIngredientSerializer<? extends net.minecraft.world.item.crafting.Ingredient> getSerializer() {
        return SERIALIZER;
    }

    @Override
    public JsonElement toJson() {
        JsonObject json = new JsonObject();
        json.addProperty("type", ID.toString());
        json.addProperty("tool", ForgeRegistries.ITEMS.getKey(conversion.item()).toString());
        json.add("materials", strings(conversion.materials()));
        json.add("modifiers", strings(conversion.modifiers()));
        better.write(json);
        return json;
    }

    private static JsonArray strings(List<? extends ResourceLocation> ids) {
        JsonArray array = new JsonArray();
        ids.forEach(id -> array.add(id.toString()));
        return array;
    }

    /** The tool, its materials from the first part on, and the modifiers it needs. */
    private record Conversion(Item item, List<MaterialId> materials, List<ModifierId> modifiers) {
        ItemStack example() {
            ResourceLocation tool = ForgeRegistries.ITEMS.getKey(item);
            return new Conversions.Conversion(tool, tool, materials, modifiers).build(ItemStack.EMPTY);
        }
    }

    /**
     * The converted tool, for JEI and the recipe book. Built when first shown: Tinkers' materials
     * may not have loaded yet when recipes are parsed.
     */
    private record Example(Conversion conversion) implements Value {
        @Override
        public java.util.Collection<ItemStack> getItems() {
            return List.of(conversion.example());
        }

        @Override
        public JsonObject serialize() {
            JsonObject json = new JsonObject();
            json.addProperty("item", ForgeRegistries.ITEMS.getKey(conversion.item()).toString());
            return json;
        }
    }

    /** Which first parts count as better than the conversion's. */
    private sealed interface Better {
        boolean accepts(MaterialId first, MaterialId converted, boolean hasModifiers);

        void write(JsonObject json);

        record Exactly() implements Better {
            @Override
            public boolean accepts(MaterialId first, MaterialId converted, boolean hasModifiers) {
                return false;
            }

            @Override
            public void write(JsonObject json) {
            }
        }

        record HarvestTier(Tier tier) implements Better {
            @Override
            public boolean accepts(MaterialId first, MaterialId converted, boolean hasModifiers) {
                Optional<Tier> own = headTier(first);
                if (own.isEmpty()) {
                    return false;
                }
                return atLeast(own.get(), tier) || (hasModifiers && headTier(converted).map(c -> atLeast(own.get(), c)).orElse(false));
            }

            @Override
            public void write(JsonObject json) {
                json.addProperty("tier", TierSortingRegistry.getName(tier).toString());
            }

            private static Optional<Tier> headTier(MaterialId material) {
                return MaterialRegistry.getInstance()
                        .<HeadMaterialStats>getMaterialStats(material, HeadMaterialStats.ID)
                        .map(HeadMaterialStats::tier);
            }

            private static boolean atLeast(Tier tier, Tier floor) {
                List<Tier> sorted = TierSortingRegistry.getSortedTiers();
                return sorted.indexOf(tier) >= sorted.indexOf(floor);
            }
        }

        record MaterialTier(int tier) implements Better {
            @Override
            public boolean accepts(MaterialId first, MaterialId converted, boolean hasModifiers) {
                int own = MaterialRegistry.getMaterial(first).getTier();
                return own >= tier || (hasModifiers && own >= MaterialRegistry.getMaterial(converted).getTier());
            }

            @Override
            public void write(JsonObject json) {
                json.addProperty("material_tier", tier);
            }
        }
    }

    public static final class Serializer implements IIngredientSerializer<TinkersToolIngredient> {
        @Override
        public TinkersToolIngredient parse(JsonObject json) {
            ResourceLocation tool = ResourceLocation.parse(json.get("tool").getAsString());
            if (!ForgeRegistries.ITEMS.containsKey(tool)) {
                throw new com.google.gson.JsonSyntaxException("Unknown item " + tool);
            }
            Item item = ForgeRegistries.ITEMS.getValue(tool);
            List<MaterialId> materials = new ArrayList<>();
            json.getAsJsonArray("materials").forEach(e -> materials.add(new MaterialId(ResourceLocation.parse(e.getAsString()))));
            List<ModifierId> modifiers = new ArrayList<>();
            json.getAsJsonArray("modifiers").forEach(e -> modifiers.add(new ModifierId(ResourceLocation.parse(e.getAsString()))));
            return new TinkersToolIngredient(new Conversion(item, List.copyOf(materials), List.copyOf(modifiers)), better(json));
        }

        private static Better better(JsonObject json) {
            if (json.has("tier")) {
                ResourceLocation name = ResourceLocation.parse(json.get("tier").getAsString());
                Tier tier = TierSortingRegistry.byName(name);
                if (tier == null) {
                    throw new com.google.gson.JsonSyntaxException("Unknown harvest tier " + name);
                }
                return new Better.HarvestTier(tier);
            }
            if (json.has("material_tier")) {
                return new Better.MaterialTier(json.get("material_tier").getAsInt());
            }
            return new Better.Exactly();
        }

        @Override
        public TinkersToolIngredient parse(FriendlyByteBuf buffer) {
            return parse(com.google.gson.JsonParser.parseString(buffer.readUtf()).getAsJsonObject());
        }

        @Override
        public void write(FriendlyByteBuf buffer, TinkersToolIngredient ingredient) {
            buffer.writeUtf(ingredient.toJson().toString());
        }
    }
}
