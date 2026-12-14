import dataclasses
import json
import random
import tempfile
import unittest
from pathlib import Path

from thaumcompat import derive, emit, raw
from thaumcompat.aspects import ASPECTS
from thaumcompat.derive import Crafted, Hand, Inherits, Listed, Tag
from packexport import Aspects, Export, Recipe, Subject

VANILLA: dict[str, Aspects] = {
    "minecraft:iron_ingot": {"metallum": 4},
    "minecraft:coal": {"ignis": 2, "potentia": 2},
    "minecraft:brick": {"ignis": 1, "terra": 1},
    "minecraft:bricks": {"ignis": 3, "terra": 3},
    "minecraft:oak_planks": {"herba": 1},
    "minecraft:stone": {"terra": 2},
}


def recipe(id: str, result: str, count: int, *slots: str, type: str = "minecraft:crafting") -> Recipe:
    return Recipe(id, "mod:serializer", type, result, count, tuple(((item, 1),) for item in slots))


def make_export(items: list[str], recipes: list[Recipe] = [], tags: dict[str, frozenset[str]] = {},
                blocks: dict[str, str | None] = {}, mobs: frozenset[str] = frozenset()) -> Export:
    known = {Subject("item", id): aspects for id, aspects in VANILLA.items()}
    return Export(
        items={id: None for id in list(VANILLA) + items},
        names={},
        blocks=blocks,
        mobs=mobs,
        recipes=tuple(recipes),
        known=known,
        item_tags=tags,
        entity_tags={},
    )


class CraftingTests(unittest.TestCase):
    def test_reproduces_values_thaumaturge_derives_itself(self) -> None:
        known = dict(VANILLA)
        self.assertEqual({"metallum": 21}, derive.crafted(recipe("cauldron", "x", 1, *["minecraft:iron_ingot"] * 7), known))
        self.assertEqual({"ignis": 13, "potentia": 13}, derive.crafted(recipe("coal_block", "x", 1, *["minecraft:coal"] * 9), known))
        self.assertEqual({"ignis": 3, "terra": 3}, derive.crafted(recipe("brick_stairs", "x", 4, *["minecraft:bricks"] * 6), known))

    def test_caps_each_aspect(self) -> None:
        self.assertEqual({"metallum": 500}, derive.crafted(recipe("big", "x", 1, *["minecraft:iron_ingot"] * 200), dict(VANILLA)))

    def test_takes_the_cheapest_recipe(self) -> None:
        export = make_export(["mod:thing"], [
            recipe("dear", "mod:thing", 1, *["minecraft:iron_ingot"] * 4),
            recipe("cheap", "mod:thing", 1, *["minecraft:stone"] * 4),
        ])
        self.assertEqual(Crafted("cheap", {"terra": 6}), derive.resolve(export, {}, {}, {})[Subject("item", "mod:thing")])

    def test_later_rounds_build_on_earlier_ones(self) -> None:
        export = make_export(["mod:plate", "mod:gear"], [
            recipe("plate", "mod:plate", 1, *["minecraft:iron_ingot"] * 2),
            recipe("gear", "mod:gear", 1, *["mod:plate"] * 4),
        ])
        self.assertEqual(Crafted("gear", {"metallum": 18}), derive.resolve(export, {}, {}, {})[Subject("item", "mod:gear")])

    def test_a_loop_resolves_nothing_on_its_own(self) -> None:
        export = make_export(["mod:ingot", "mod:block"], [
            recipe("block", "mod:block", 1, *["mod:ingot"] * 9),
            recipe("ingot", "mod:ingot", 9, "mod:block"),
        ])
        resolved = derive.resolve(export, {}, {}, {})
        self.assertNotIn(Subject("item", "mod:ingot"), resolved)
        self.assertNotIn(Subject("item", "mod:block"), resolved)
        self.assertEqual([Subject("item", "mod:ingot")], raw.raw_materials(export, resolved))


class PrecedenceTests(unittest.TestCase):
    export = make_export(["mod:planks"], [recipe("planks", "mod:planks", 1, *["minecraft:stone"] * 4)],
                         tags={"minecraft:planks": frozenset({"mod:planks"})})
    planks = Subject("item", "mod:planks")
    tags = {"item": {"minecraft:planks": "minecraft:oak_planks"}}

    def test_a_tag_beats_a_recipe(self) -> None:
        self.assertEqual(Tag("minecraft:planks", "minecraft:oak_planks"), derive.resolve(self.export, {}, self.tags, {})[self.planks])

    def test_a_hand_entry_beats_a_tag(self) -> None:
        hand = {self.planks: Listed({"herba": 2})}
        self.assertEqual(Hand(Listed({"herba": 2})), derive.resolve(self.export, hand, self.tags, {})[self.planks])

    def test_an_answer_only_counts_where_no_recipe_does(self) -> None:
        answer = derive.Asked("jev", {"aer": 1})
        resolved = derive.resolve(self.export, {}, {}, {self.planks: answer})
        self.assertIsInstance(resolved[self.planks], Crafted)


class KnownTests(unittest.TestCase):
    def test_what_thaumaturge_knows_is_not_a_subject_unless_written_by_hand(self) -> None:
        export = make_export(["mod:known", "mod:other"])
        known = Subject("item", "mod:known")
        export = dataclasses.replace(export, known={**export.known, known: {"terra": 5}})
        self.assertNotIn(known, derive.subjects(export))
        hand = {known: Listed({"ordo": 5})}
        self.assertEqual({known: {"ordo": 5}}, emit.written(export, derive.resolve(export, hand, {}, {})))


class EmitTests(unittest.TestCase):
    def test_items_thaumaturge_crafts_are_left_to_it(self) -> None:
        export = make_export(["mod:crafted", "mod:mixed"], [
            recipe("crafted", "mod:crafted", 1, "minecraft:stone"),
            recipe("mixed", "mod:mixed", 1, "minecraft:stone", type="create:mixing"),
        ])
        written = emit.written(export, derive.resolve(export, {}, {}, {}))
        self.assertEqual({Subject("item", "mod:mixed")}, set(written))

    def test_a_tag_parent_is_written_as_its_aspects(self) -> None:
        export = make_export(["mod:planks"], tags={"minecraft:planks": frozenset({"mod:planks"})})
        resolved = derive.resolve(export, {}, {"item": {"minecraft:planks": "minecraft:oak_planks"}}, {})
        self.assertEqual(Inherits("minecraft:oak_planks"), derive.value(resolved[Subject("item", "mod:planks")]))
        self.assertEqual({Subject("item", "mod:planks"): {"herba": 1}}, emit.written(export, resolved))


class WriteTests(unittest.TestCase):
    def test_the_written_maps_hold_exactly_the_entries(self) -> None:
        for seed in range(50):
            rng = random.Random(seed)
            entries: dict[Subject, Aspects] = {
                Subject(rng.choice(["item", "entity"]), f"mod{rng.randrange(3)}:s{i}"): {
                    aspect: rng.randrange(1, 20) for aspect in rng.sample(sorted(ASPECTS), rng.randrange(1, 5))
                }
                for i in range(rng.randrange(30))
            }
            with tempfile.TemporaryDirectory() as datapack:
                emit.write(Path(datapack), entries)
                read = {
                    Subject(kind, id): {entry["aspect"].removeprefix("thaumaturge:"): entry["amount"] for entry in listed}
                    for kind, path in emit.MAPS.items()
                    for id, listed in json.loads((Path(datapack) / path).read_text())["values"].items()
                }
            self.assertEqual(entries, read)


if __name__ == "__main__":
    unittest.main()
