# Shared state scan

Lists terrain generation code that keeps state in fields. Minecraft makes one object for each feature,
placement rule and carver, and every thread uses it. If a feature keeps the tree it is building in a field, two threads
placing that tree overwrite each other's work.

```sh
minecraft=/Applications/ATLauncher.app/Contents/Java/libraries/net/minecraft/client/1.20.1-20230612.114412/client-1.20.1-20230612.114412-srg.jar
scripts/shared-state <instance>/mods "$minecraft" > shared-state.tsv
```

It reads the class files of every jar, without starting the game.

- `written` means a method other than a constructor sets the field.
- `maybe changed` means a method reads a collection, array or random from the field, and also calls something like `add`
  or `next`. Many of these only read it, so check the source.
- `used by` means the field is a static that the feature reaches through other classes.

To check a feature in the running game, use the harness's `features` endpoint. It places each one alone and then on
several threads, and compares the blocks.
