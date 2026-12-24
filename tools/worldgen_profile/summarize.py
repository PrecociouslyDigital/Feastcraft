"""Summarizes a worldgen-profile run: python3 summarize.py <out directory> [region prefix]."""

import csv
import re
import sys
from collections import Counter, defaultdict
from pathlib import Path

TOP = 25


def rows(path):
    with path.open() as file:
        return list(csv.DictReader(file, delimiter="\t"))


def table(title, header, lines):
    print(f"\n## {title}")
    cells = [header, *[[str(cell) for cell in line] for line in lines]]
    widths = [max(len(row[i]) for row in cells) for i in range(len(header))]
    for row in cells:
        print("  ".join(cell.ljust(width) for cell, width in zip(row, widths)).rstrip())


def seconds(millis):
    return f"{millis / 1000:.1f}"


def summarize_timings(timings, wall):
    by_kind = Counter()
    for row in timings:
        name = row["id"] if row["kind"] == "stage" else row["kind"]
        by_kind[name] += float(row["self_ms"])
    table("Time by kind of work, not counting work nested inside it", ["work", "s", "% of wall"],
          [[k, seconds(v), f"{100 * v / wall:.0f}"] for k, v in by_kind.most_common(TOP)])

    serial = sum(float(r["total_ms"]) for r in timings if r["kind"] == "stage")
    print(f"\nstages, one at a time per dimension: {seconds(serial)} s of {seconds(wall)} s wall")

    for kind in ("structure_start", "structure_place", "feature", "carver"):
        total, calls, successes, longest = Counter(), Counter(), Counter(), defaultdict(float)
        for row in timings:
            if row["kind"] == kind:
                name = row["id"]
                total[name] += float(row["total_ms"])
                calls[name] += int(row["calls"])
                successes[name] += int(row["successes"])
                longest[name] = max(longest[name], float(row["max_ms"]))
        lookups, lookup_time = Counter(), Counter()
        for row in timings:
            if row["kind"] == "height_lookup" and row["parent_kind"] == kind:
                lookups[row["parent_id"]] += int(row["calls"])
                lookup_time[row["parent_id"]] += float(row["total_ms"])
        table(f"{kind}: {seconds(total.total())} s", ["id", "s", "% of wall", "calls", "made", "max ms", "lookups", "lookup s"],
              [[k, seconds(v), f"{100 * v / wall:.1f}", calls[k], successes[k], f"{longest[k]:.0f}", lookups[k], seconds(lookup_time[k])]
               for k, v in total.most_common(TOP)])


def summarize_stacks(paths):
    threads, leaves, inclusive = Counter(), Counter(), Counter()
    for path in paths:
        for line in path.open():
            stack, count = line.rsplit(" ", 1)
            thread, *frames = stack.split(";")
            count = int(count)
            threads[re.sub(r"\d+", "N", re.sub(r"\[tid=\d+\]|tid=\d+", "", thread))] += count
            if "Worker-Main" not in thread and "Server thread" not in thread:
                continue
            leaves[frames[-1] if frames else "?"] += count
            for frame in set(frames):
                inclusive[frame] += count
    total = leaves.total() or 1
    table("CPU by thread", ["thread", "samples"], threads.most_common(12))
    table("CPU by method, itself", ["method", "%"], [[k, f"{100 * v / total:.1f}"] for k, v in leaves.most_common(TOP)])
    table("CPU by method, with what it calls", ["method", "%"],
          [[k, f"{100 * v / total:.1f}"] for k, v in inclusive.most_common(70)])


def main():
    out = Path(sys.argv[1])
    prefix = sys.argv[2] if len(sys.argv) > 2 else ""
    regions = [row for row in rows(out / "regions.tsv") if row["region"].startswith(prefix)]
    names = {row["region"] for row in regions}
    table("Regions", ["region", "x", "z", "chunks", "s", "s/chunk", "biomes"],
          [[r["region"], r["x"], r["z"], r["chunks"], seconds(int(r["wall_ms"])),
            f"{int(r['wall_ms']) / 1000 / int(r['chunks']):.2f}", r["biomes"][:90]] for r in regions])
    wall = sum(int(row["wall_ms"]) for row in regions)
    summarize_timings([row for row in rows(out / "timings.tsv") if row["region"] in names], wall)
    summarize_stacks([out / f"{name}.collapsed" for name in names])


main()
