import json
import unittest
from collections import Counter

from recipes import parts
from recipes.__main__ import EXPORT
from recipes.bridges import Bridge, Skipped

BONE_PICK_HEAD = parts.Shaping("tconstruct:pick_head", "tconstruct:bone", "tconstruct:pick_head", 1, "tconstruct:bone", 2, False)


class PressingTests(unittest.TestCase):
    def test_a_part_takes_its_material_and_one_pattern(self) -> None:
        bone = {"item": "minecraft:bone"}
        made = parts.pressing(BONE_PICK_HEAD, bone).recipe
        self.assertEqual(made["ingredients"], [parts.PATTERN, bone, bone])
        self.assertEqual(made["results"], [{"item": "tconstruct:pick_head", "nbt": {"Material": "tconstruct:bone"}}])


@unittest.skipUnless((EXPORT / "part_builder.tsv").exists(), "needs scripts/export-datapack's output in build/datapack-export")
class PackTests(unittest.TestCase):
    made: list[Bridge]
    skipped: list[Skipped]

    @classmethod
    def setUpClass(cls) -> None:
        cls.made, cls.skipped = parts.build(EXPORT)

    def test_every_recipe_takes_exactly_one_pattern(self) -> None:
        for bridge in self.made:
            self.assertEqual(bridge.recipe["ingredients"].count(parts.PATTERN), 1, bridge.path)

    def test_no_two_recipes_share_a_file(self) -> None:
        self.assertEqual([path for path, n in Counter(b.path for b in self.made).items() if n > 1], [])

    def test_every_recipe_fits_a_basin(self) -> None:
        for bridge in self.made:
            self.assertLessEqual(len(bridge.recipe["ingredients"]), parts.MAX_ITEMS, bridge.path)

    def test_an_item_makes_one_kind_of_each_part(self) -> None:
        # Bamboo planks are both wood and bamboo to Tinkers.
        default = next(
            b.recipe for b in self.made if b.path == "parts/tconstruct/arrow_shaft/tconstruct/tools/materials/wood/planks/default"
        )
        self.assertIn("bamboo", json.dumps(default["ingredients"][1]["subtracted"]))

    def test_every_part_the_part_builder_shapes_can_be_pressed(self) -> None:
        shaped = {s.part for s in parts._shapings(EXPORT)}
        self.assertEqual(shaped, {b.recipe["results"][0]["item"] for b in self.made})


if __name__ == "__main__":
    unittest.main()
