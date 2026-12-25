# Thaumaturge compatibility

A datapack that gives the pack's other mods aspects in Thaumaturge, and changes two of its
recipes. Open Loader loads it from `config/openloader/data/feastcraft_thaumcraft_compat/`, and
`scripts/modpack` puts it there.

```sh
uv run python -m thaumcompat aspects                         # works out aspects from build/datapack-export
uv run python -m thaumcompat install --instance <instance>  # copies datapack/ into the instance
uv run python -m unittest
uvx mypy --strict thaumcompat tests
```

`datapack/` and `subjects.tsv` are committed, so a change shows up as a diff. `aspects` reads
`scripts/export-datapack`'s output, so run that first.

## Aspects

Thaumaturge reads item aspects from `data/thaumaturge/data_maps/item/base_aspects.json` and mob
aspects from `data/thaumaturge/data_maps/entity_type/entity_aspects.json`, and works out every other
item from crafting, cooking, stonecutting and smithing recipes. The export lists what it ends up
with. Every item and mob from a mod, other than Thaumaturge, that the export lists no aspects for
is a subject. A subject takes its aspects from the first of these that gives any:

1. `aspects.toml`, written by hand. It always wins, and can also correct an item Thaumaturge already
   gives aspects.
2. `tags.toml`, which maps a tag to a vanilla item to copy: modded planks copy oak planks.
3. Recipes, by Thaumaturge's rule: three quarters of the ingredients' aspects, divided among the
   results, at most 500 of each, from the cheapest recipe. It runs in rounds from what is known, and
   a recipe only counts once every ingredient has aspects, so a block made from ingots made from the
   block never feeds itself.
4. Answers about raw materials: what no recipe makes, and one item from each loop of recipes
   nothing else feeds.

An item that a recipe Thaumaturge reads makes is left out of the datapack, and Thaumaturge works it
out in game from the raw materials. The recipe step only writes items made some other way, such as
by Create's mixer.

The export leaves this datapack's own entries out of what Thaumaturge gives, so a rerun never builds
on its own output.

`subjects.tsv` lists every subject with its aspects and the step that gave them, so it can be read
through. Spawn eggs get no aspects.

### Asking about raw materials

Each raw material is asked about through OpenRouter's Decisions API: one yes/no question per aspect,
with the subject's id, English name, tags and food value as the state. A request holds up to four
subjects, which keeps it under 32,000 bytes. The most probable aspects over even odds are kept, at
most four, at 2, 5, 10 or 15 by probability. That mapping is crude, so a raw material that matters belongs
in `aspects.toml`.

Jev answers first. It's paid, but cheap. Where Jev is unsure, mammoth-1 is asked too and its answer
wins. mammoth-1 knows more about the world, but it only answers about 1,000 requests a day for
free, so it only gets the tenth of subjects where no aspect is clearly there.

`aspects` writes the requests it has no answer for to `build/pending`, and prints how to send them:

```sh
# from the repo root, where secretspec.toml is
secretspec run --reason "Thaumaturge aspects" -- tools/thaumcraft_compat/decide.sh \
    tools/thaumcraft_compat/decisions tools/thaumcraft_compat/build/pending
```

`decide.sh` comes from Cookbook of Babel, and resumes if stopped. Answers are kept in `decisions/`,
named by the hash of the request, and committed, so a rerun only asks about new or reworded
subjects. mammoth-1's requests only exist once Jev has answered, so it takes two rounds. Once
Jev has nothing pending, answers nothing refers to any more are deleted.

## Nugget transmutation

An iron ingot melts into 15 metallum, but Thaumaturge's crucible makes nine new nuggets for 9. Gold
has the same gap, so both metals can be duplicated
([upstream issue](https://github.com/Leclowndu93150/Thaumaturge/issues/795)). The datapack replaces
both recipes, written by hand, so that nine new nuggets cost at least what an ingot melts into.
