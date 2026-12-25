"""Tinkers tool parts, pressed in a Create basin. The basin's filter picks the part."""

from __future__ import annotations

import json
from collections import defaultdict
from dataclasses import dataclass
from pathlib import Path

from .bridges import Bridge, Json, Skipped

# Keeps basins that press the same materials into something else from making parts.
PATTERN = {"tag": "tconstruct:patterns/default"}
# A basin holds one stack of each item.
MAX_ITEMS = 64


@dataclass(frozen=True)
class Shaping:
    """One line of part_builder.tsv."""

    part_recipe: str
    material_recipe: str
    part: str
    count: int
    material: str
    items_used: int
    has_leftover: bool


def _shapings(export: Path) -> list[Shaping]:
    rows = (line.split("\t") for line in (export / "part_builder.tsv").read_text().splitlines())
    return [
        Shaping(part_recipe, material_recipe, part, int(count), material, int(used), bool(leftover))
        for part_recipe, material_recipe, part, count, material, used, leftover, _ in rows
    ]


def _material_items(export: Path) -> dict[str, frozenset[str]]:
    rows = (line.split("\t") for line in (export / "recipes.tsv").read_text().splitlines())
    return {row[0]: frozenset(row[5].split("|")) for row in rows if row[1] == "tconstruct:material" and row[5]}


def _ingredient(export: Path, material_recipe: str) -> Json:
    namespace, _, path = material_recipe.partition(":")
    recipe: Json = json.loads((export / "data" / namespace / "recipes" / f"{path}.json").read_text())
    ingredient: Json = recipe["ingredient"]
    return ingredient


def _without(ingredient: Json, others: list[Json]) -> Json:
    for other in others:
        ingredient = {"type": "forge:difference", "base": ingredient, "subtracted": other}
    return ingredient


def pressing(shaping: Shaping, ingredient: Json) -> Bridge:
    """The basin recipe that does what one Part Builder shaping does."""
    part = shaping.part.replace(":", "/")
    result: Json = {"item": shaping.part, "nbt": {"Material": shaping.material}}
    if shaping.count > 1:
        result["count"] = shaping.count
    return Bridge(
        f"parts/{part}/{shaping.material_recipe.replace(':', '/')}",
        {
            "type": "create:compacting",
            "ingredients": [PATTERN] + [ingredient] * shaping.items_used,
            "results": [result],
        },
    )


def build(export: Path) -> tuple[list[Bridge], list[Skipped]]:
    """The pressing recipes for the exported pack, and the materials left out."""
    items = _material_items(export)
    bridges: list[Bridge] = []
    skipped: list[Skipped] = []
    by_part: dict[str, list[Shaping]] = defaultdict(list)
    for shaping in _shapings(export):
        if shaping.material_recipe not in items:
            skipped.append(Skipped(shaping.material_recipe, "no item is that material"))
        elif shaping.has_leftover:
            skipped.append(Skipped(shaping.material_recipe, "leaves material over, which would fill the basin"))
        elif shaping.items_used > MAX_ITEMS - 1:
            skipped.append(Skipped(shaping.material_recipe, "takes more than a basin holds"))
        else:
            by_part[shaping.part].append(shaping)

    for shapings in by_part.values():
        # An item can count as two materials: bamboo planks are wood and bamboo. The shorter item list wins.
        shapings.sort(key=lambda s: (len(items[s.material_recipe]), s.material_recipe))
        for i, shaping in enumerate(shapings):
            mine = items[shaping.material_recipe]
            narrower = [s.material_recipe for s in shapings[:i] if items[s.material_recipe] & mine]
            if mine <= frozenset().union(*(items[other] for other in narrower)):
                skipped.append(Skipped(shaping.material_recipe, "another material takes all the same items"))
                continue
            ingredient = _without(_ingredient(export, shaping.material_recipe), [_ingredient(export, o) for o in narrower])
            bridges.append(pressing(shaping, ingredient))
    return bridges, skipped
