# Boot profile

Times how long the pack takes to reach the title screen, on a copy of the ATLauncher instance. The
instance itself is never changed.

```sh
scripts/boot-profile                              # today's pack
scripts/boot-profile add=modernfix.jar            # with another mod
scripts/boot-profile remove='jei-*.jar'           # without one
scripts/boot-profile add=modernfix.jar jvm=-Dmodernfix.config.mixin.perf.dynamic_resources=true
```

The copy goes in `out`, which is `build/boot-profile` by default. `overlay=<dir>` copies that
directory over it, for trying out config files. `runs=2` starts the game twice. The logs of each run
are kept in `out`.

Close the game first, and leave the Mac alone while it runs. Two runs of
the same pack can differ by ten seconds, so repeat a run before trusting a small difference.

The copy includes the harness. With `keep=true` the last run stays open and loads the harness world,
where `scripts/harness call` can drive it.

With `ASPROF_LIB` set to async-profiler's `libasyncProfiler.dylib`, the CPU stacks go in
`boot.collapsed`, which any flame graph viewer opens.
