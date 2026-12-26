# TWR Bot

**A local, deterministic logistics mod for The Winter Rescue.**

TWR Bot provides independent server-side Minecraft worker entities for warehouse
logistics and basic resource gathering. It requires no LLM, API key, external
automation service, or separate Minecraft client for each worker.

Current version: **0.7.2** (experimental).

## Compatibility

| Component | Tested build target |
| --- | --- |
| The Winter Rescue | 0.6.0-rc8 |
| Minecraft | 1.20.1 |
| Forge | 47.4.0 |
| FrostedHeart | 1.20.1-0.6.14 |
| Baritone | 1.10.5, the standalone JAR bundled in Baritone UI (legacy client mode) |
| Java | 17 or newer |

Other versions are not yet supported or verified. The repository contains the
mod's own source and tests, not Minecraft, the modpack, or third-party binaries.

## Features

- Persistent independent bots, owner isolation, configurable bot quota, recall
  and cleanup of old/unloaded bot records.
- Local warehouse database with live updates, item/tag filters and source/storage
  roles; cargo hauling, delivery and sorting.
- Mining and woodcutting with bounded nearby search and native entity pathfinding,
  normal Forge survival harvesting and tool requirements.
- Finite FIFO task queue, pause/resume and queue clearing.
- In-game logistics console, cargo/status display, registry ID/tag picker, and
  per-player item groups and remembered gathering preferences.
- Original client-control mode using an optional legacy Baritone adapter.

## Getting started

Build the mod using the instructions below and install only the resulting
`twrbot-0.7.2.jar` in the compatible instance's `mods/` folder. Remove earlier
TWR Bot versions. For multiplayer, install the same build on the server and
clients. Back up existing worlds before testing experimental releases.

Open the logistics console with **Right Shift** (configurable in Controls).
Summon a worker, select it, and configure warehouses or tasks. Follow and stay
are available from the bot panel; gathering requires a suitable axe or pickaxe.

Example commands:

```text
/twrnpc summon worker1
/twrnpc list
/twrnpc follow worker1
/twrnpc gather worker1 wood ~ ~ ~ 16 #minecraft:logs 32
/twrnpc recall worker1
/twrnpc purge worker1
```

The final command removes the selected owned bot and releases its quota; it may
also drop its inventory. Use it only when you intend to retire the bot.

## Building

The current offline build targets the exact installed Forge production SRG
runtime. It is **not yet a standalone Gradle/ForgeGradle development setup**.
Install the matching modpack and Java JDK 17+ first.

From the repository root:

```powershell
python build.py --instance "PATH_TO_MINECRAFT/versions/The Winter Rescue"
```

The Minecraft instance must have the matching launcher JSON, mods and shared
libraries in the layout expected by the script. The script checks the exact
Baritone archive hash, compiles the Java sources, runs nine test programs, and
writes the JAR to `dist/`. It does not alter game files. See
[build.py](build.py) for the exact dependency paths and `--java-home` option.

## Limitations

- Currently experimental; actual in-world navigation and GUI rendering still
  require more testing.
- Gathering only searches loaded blocks in a bounded area. It cannot tunnel
  through unrelated blocks, place scaffolding, or force-load chunks.
- Machine-specific automation and more advanced pathfinding are future work.
- The independent entity implementation does not use the player's Baritone
  pathfinder.

See [CHANGELOG.md](CHANGELOG.md) for the development history.

## Contributing

Issues and pull requests are welcome. Include your Minecraft, Forge, modpack and
TWR Bot versions, reproduction steps, and relevant sanitized logs when reporting
a problem. Do not attach worlds, credentials, or third-party game assets.

## License and acknowledgements

The original TWR Bot source is licensed under the [MIT License](LICENSE).
This is an independent fan project, not an official TeamMoeg or Baritone release.
It uses existing public runtime interfaces and does not redistribute any of the
following projects or their assets:

- [FrostedHeart](https://github.com/TeamMoegMC/FrostedHeart) — GPL-3.0.
- [The Winter Rescue](https://github.com/TeamMoegMC/TheWinterRescue) — its own modpack license.
- [Baritone](https://github.com/cabaletta/baritone) — LGPL-3.0.
- [MineMind](https://github.com/Boyan253/minemind) — MIT; reviewed during research,
  not bundled or used as a runtime dependency.

Third-party software and game assets remain subject to their respective licenses.
