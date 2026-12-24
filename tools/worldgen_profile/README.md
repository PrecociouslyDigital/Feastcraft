# Feastcraft worldgen profile

Generates sample regions on a copy of a prepared server and records what the time went on.

```sh
scripts/modpack build && scripts/modpack server
JAVA_HOME=<a Java 17 JDK> ASPROF=<async-profiler's bin/asprof> scripts/worldgen-profile
python3 tools/worldgen_profile/summarize.py build/worldgen-profile              # every region
python3 tools/worldgen_profile/summarize.py build/worldgen-profile deployment   # regions with that prefix
```

A run boots the full pack once. It generates the spawn area, five places a deployment could land, the
Nether, the End, the Twilight Forest and a wider piece of the Overworld, then stops. That takes about
fifteen minutes. The same `seed` samples the same regions, so runs before and after a change can be
compared.

## What comes out

- `regions.tsv` has the size, wall time and biomes of each region.
- `timings.tsv` has the time spent in each generation stage, structure, feature, carver and terrain
  height lookup, with the work it ran inside. `total_ms` includes nested work and `self_ms` doesn't.
- `<region>.collapsed` has async-profiler's CPU stacks, which any flame graph viewer opens.
- `starts.tsv` has every structure the generator decided to place, and `terrain.tsv` the heights and
  blocks it predicts at random columns. Compare them between two runs to see what a change altered.
- `biome-map.tsv` is a grid of the surface biomes around the origin, one every 32 blocks for 16 km.
- `formula.tsv` counts the pieces of the Overworld's terrain formula by type: how many the game visits
  to copy it once, how many are distinct, and how many of those have a cache marker inside them.
- `gc.log` and `console.log` are the server's own.

## Things that bite

- Most generation stages run one at a time in each dimension, so time in them holds up everything
  else. Biomes and noise run on several threads, and their times can overlap.
- An unfinished region has no lines in `regions.tsv`.
