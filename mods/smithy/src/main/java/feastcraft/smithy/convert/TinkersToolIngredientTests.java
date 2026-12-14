package feastcraft.smithy.convert;

import com.google.gson.JsonParser;
import feastcraft.smithy.Smithy;
import java.util.List;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraftforge.common.crafting.CraftingHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.modifiers.ModifierId;

/** Which Tinkers tools stand in for a retired diamond pickaxe, golden pickaxe and iron chestplate. */
@GameTestHolder(Smithy.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TinkersToolIngredientTests {
    private TinkersToolIngredientTests() {
    }

    private static Ingredient ingredient(String json) {
        return CraftingHelper.getIngredient(JsonParser.parseString(json), false);
    }

    private static ItemStack tool(String tool, List<String> materials, List<String> modifiers) {
        ResourceLocation id = ResourceLocation.parse(tool);
        return new Conversions.Conversion(id, id,
                materials.stream().map(m -> new MaterialId(ResourceLocation.parse(m))).toList(),
                modifiers.stream().map(m -> new ModifierId(ResourceLocation.parse(m))).toList())
                .build(ItemStack.EMPTY);
    }

    private static ItemStack pickaxe(String head, String... modifiers) {
        return tool("tconstruct:pickaxe", List.of(head, "tconstruct:wood", "tconstruct:wood"), List.of(modifiers));
    }

    private static void expect(GameTestHelper helper, Ingredient ingredient, ItemStack stack, boolean fits, String what) {
        helper.assertTrue(ingredient.test(stack) == fits, what + (fits ? " should fit" : " should not fit"));
    }

    @GameTest(template = "empty")
    public static void aDiamondPickaxeTakesADiamondTierHead(GameTestHelper helper) {
        Ingredient diamond = ingredient("""
                {"type": "feastcraft_smithy:tinkers_tool", "tool": "tconstruct:pickaxe",
                 "materials": ["tconstruct:iron", "tconstruct:wood", "tconstruct:wood"],
                 "modifiers": ["tconstruct:diamond"], "tier": "minecraft:diamond"}""");
        expect(helper, diamond, pickaxe("tconstruct:iron", "tconstruct:diamond"), true, "an iron pickaxe with Diamond");
        expect(helper, diamond, pickaxe("tconstruct:cobalt"), true, "a cobalt pickaxe");
        expect(helper, diamond, pickaxe("tconstruct:manyullyn"), true, "a manyullyn pickaxe");
        expect(helper, diamond, pickaxe("tconstruct:wood", "tconstruct:diamond"), false, "a wooden pickaxe with Diamond");
        expect(helper, diamond, pickaxe("tconstruct:iron"), false, "a plain iron pickaxe");
        expect(helper, diamond, tool("tconstruct:hand_axe", List.of("tconstruct:cobalt", "tconstruct:wood", "tconstruct:wood"), List.of()),
                false, "a cobalt hand axe");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aGoldenPickaxeTakesOnlyGold(GameTestHelper helper) {
        Ingredient golden = ingredient("""
                {"type": "feastcraft_smithy:tinkers_tool", "tool": "tconstruct:pickaxe",
                 "materials": ["tconstruct:gold", "tconstruct:wood", "tconstruct:wood"], "modifiers": []}""");
        expect(helper, golden, pickaxe("tconstruct:gold"), true, "a gold pickaxe");
        expect(helper, golden, pickaxe("tconstruct:rose_gold"), false, "a rose gold pickaxe");
        expect(helper, golden, pickaxe("tconstruct:cobalt"), false, "a cobalt pickaxe");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void anIronChestplateTakesAnIronTierPlating(GameTestHelper helper) {
        Ingredient iron = ingredient("""
                {"type": "feastcraft_smithy:tinkers_tool", "tool": "tconstruct:plate_chestplate",
                 "materials": ["tconstruct:iron", "tconstruct:chain"], "modifiers": [], "material_tier": 2}""");
        ItemStack ironPlate = tool("tconstruct:plate_chestplate", List.of("tconstruct:iron", "tconstruct:chain"), List.of());
        ItemStack cobaltPlate = tool("tconstruct:plate_chestplate", List.of("tconstruct:cobalt", "tconstruct:chain"), List.of());
        ItemStack copperPlate = tool("tconstruct:plate_chestplate", List.of("tconstruct:copper", "tconstruct:chain"), List.of());
        expect(helper, iron, ironPlate, true, "an iron chestplate");
        expect(helper, iron, cobaltPlate, true, "a cobalt chestplate");
        expect(helper, iron, copperPlate, false, "a copper chestplate");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void theIngredientSurvivesTheNetwork(GameTestHelper helper) {
        Ingredient diamond = ingredient("""
                {"type": "feastcraft_smithy:tinkers_tool", "tool": "tconstruct:pickaxe",
                 "materials": ["tconstruct:iron", "tconstruct:wood", "tconstruct:wood"],
                 "modifiers": ["tconstruct:diamond"], "tier": "minecraft:diamond"}""");
        var buffer = new net.minecraft.network.FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        diamond.toNetwork(buffer);
        Ingredient copy = Ingredient.fromNetwork(buffer);
        helper.assertTrue(copy.toJson().equals(diamond.toJson()), "the copy should match the original");
        expect(helper, copy, pickaxe("tconstruct:cobalt"), true, "a cobalt pickaxe, after the network");
        helper.succeed();
    }
}
