"""Writes Thaumaturge's aspect data maps, and a report of every subject."""

from __future__ import annotations

import json
from collections.abc import Collection, Mapping
from pathlib import Path
from typing import Any

from .derive import Asked, Crafted, Hand, Inherits, Resolution, Tag, subjects, thaumaturge_crafts, value
from packexport import Aspects, Export, Kind, Subject

MAPS: dict[Kind, Path] = {
    "item": Path("data/thaumaturge/data_maps/item/base_aspects.json"),
    "entity": Path("data/thaumaturge/data_maps/entity_type/entity_aspects.json"),
}


def aspects(export: Export, subject: Subject, resolution: Resolution) -> Aspects:
    resolved = value(resolution)
    return export.known[Subject(subject.kind, resolved.parent)] if isinstance(resolved, Inherits) else resolved.aspects


def written(export: Export, resolved: Mapping[Subject, Resolution]) -> dict[Subject, Aspects]:
    """Every resolved subject except items Thaumaturge works out from recipes by itself."""
    return {
        subject: aspects(export, subject, resolution)
        for subject, resolution in resolved.items()
        if not (isinstance(resolution, Crafted) and thaumaturge_crafts(export, subject.id))
    }


def write(datapack: Path, entries: Mapping[Subject, Aspects]) -> None:
    for kind, path in MAPS.items():
        values = {
            subject.id: [{"aspect": f"thaumaturge:{aspect}", "amount": amount} for aspect, amount in sorted(listed.items())]
            for subject, listed in sorted(entries.items(), key=lambda pair: pair[0].id)
            if subject.kind == kind
        }
        target = datapack / path
        target.parent.mkdir(parents=True, exist_ok=True)
        lines = ",\n".join(f"    {json.dumps(id)}: {json.dumps(listed)}" for id, listed in values.items())
        target.write_text(f'{{\n  "values": {{\n{lines}\n  }}\n}}\n')


def declared(datapack: Path) -> set[Subject]:
    """The subjects the datapack gives aspects now, which the export counts among what Thaumaturge knows."""
    out: set[Subject] = set()
    for kind, path in MAPS.items():
        if (datapack / path).exists():
            out |= {Subject(kind, id) for id in json.loads((datapack / path).read_text())["values"]}
    return out


def _step(resolution: Resolution) -> tuple[str, str]:
    if isinstance(resolution, Hand):
        return "hand", resolution.value.parent if isinstance(resolution.value, Inherits) else ""
    if isinstance(resolution, Tag):
        return "tag", f"{resolution.tag} -> {resolution.parent}"
    if isinstance(resolution, Crafted):
        return "recipe", resolution.recipe
    assert isinstance(resolution, Asked)
    return resolution.model, ""


def report(path: Path, export: Export, resolved: Mapping[Subject, Resolution], to_ask: Collection[Subject]) -> None:
    """One line per subject: kind, id, aspects, the step that gave them and its detail, and a note."""
    entries = written(export, resolved)
    lines = ["kind\tid\taspects\tstep\tdetail\tnote"]
    for subject in sorted(set(subjects(export)) | resolved.keys(), key=lambda s: (s.kind, s.id)):
        note = ""
        if subject in resolved:
            step, detail = _step(resolved[subject])
            listed = " ".join(f"{a}:{n}" for a, n in aspects(export, subject, resolved[subject]).items())
            if subject not in entries:
                note = "Thaumaturge works this out in game"
        elif subject in to_ask:
            step, detail, listed = "raw", "", ""
        else:
            step, detail, listed = "none", "", ""
        lines.append(f"{subject.kind}\t{subject.id}\t{listed}\t{step}\t{detail}\t{note}")
    path.write_text("\n".join(lines) + "\n")
