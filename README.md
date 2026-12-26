# TWR Bot

**A local, deterministic logistics mod for The Winter Rescue.**

TWR Bot provides independent server-side Minecraft worker entities for warehouse
logistics and basic resource gathering. It requires no LLM, API key, external
automation service, or separate Minecraft client for each worker.

Current version: **0.10.0** (experimental).

## Compatibility

| Component | Tested build target |
| --- | --- |
| The Winter Rescue | 0.6.0-rc8 |
| Minecraft | 1.20.1 |
| Forge | 47.4.0 |
| FrostedHeart | 1.20.1-0.6.14 |
| Baritone | 1.10.5, the standalone JAR bundled in Baritone UI (legacy client mode) |
| TreeChop | 0.19.0-fixed (bundled with the tested modpack) |
| Java | 17 or newer |

Other versions are not yet supported or verified. The repository contains the
mod's own source and tests, not Minecraft, the modpack, or third-party binaries.

## Features

- Persistent independent bots, owner isolation, configurable bot quota, recall
  and cleanup of old/unloaded bot records.
- Local warehouse database with live updates, item/tag filters and source/storage
  roles; cargo hauling, delivery and sorting. Named storage groups route cargo
  across registered containers according to their filters and available capacity.
- Mining and whole-tree woodcutting with the installed TreeChop runtime, radius up to 512 in loaded chunks, segmented entity navigation, normal Forge harvesting and tool requirements.
- Bounded tunnel and cuboid clear tasks, normal survival breaks, tool checks and automatic unloads.
- Interactive inventory through owner right-click or the nearby bot management menu; 27 cargo slots and one tool slot at bottom left.
- 27-slot cargo inventory with migration from older nine-slot bots.
- Small moving chunk tickets keep bots ticking away from players while their owner is online; registered bots with known positions are loaded on owner login.
- Finite FIFO task queue, pause/resume and queue clearing. Gathering can interrupt
  itself to unload into a default container or storage group and return to the
  original work site; unavailable storage pauses the queue and retains cargo.
- In-game logistics console, cargo/status display, registry ID/tag picker, and
  per-player item groups and remembered gathering preferences.
- Original client-control mode using an optional legacy Baritone adapter.

## Getting started

Build the mod using the instructions below and install only the resulting
`twrbot-0.10.0.jar` in the compatible instance's `mods/` folder. Remove earlier
TWR Bot versions. For multiplayer, install the same build on the server and
clients. Back up existing worlds before testing experimental releases.

Open the logistics console with **Right Shift** (configurable in Controls).
Create a worker in the **New bot** tab, then select it in **Bots** to manage tasks. Configure storage in the **Warehouses** tab. Follow and stay
are available from the bot panel; gathering requires a suitable axe or pickaxe.

In the warehouse tab, register storage containers and assign their item rules.
Open **Storage groups** to create a group and add registered containers.
Select a container or group and click **Set default** to configure automatic
gathering unloads. The default and groups are saved per player, world and
dimension. Delivery/haul destinations may also be a group (command syntax
`@groupname`); sources remain individual containers. If storage becomes full,
missing, incompatible or unreachable, fix the storage configuration and resume
the queue to retry the interrupted job.

Example commands:

```text
/twrnpc summon worker1
/twrnpc list
/twrnpc follow worker1
/twrnpc warehouse group-set supplies wood,stone
/twrnpc warehouse default @supplies
/twrnpc gather worker1 wood ~ ~ ~ 16 #minecraft:logs 32
/twrnpc tunnel worker1 10 64 20 east 16 3 2
/twrnpc clear worker1 10 64 20 14 66 24
/twrnpc queue worker1 clear confirm
/twrnpc inventory worker1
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
- Gathering searches loaded chunk sections in a bounded area, not every chunk in a 512-block radius. Moving chunk tickets load only a small region around workers. It cannot tunnel through unrelated blocks or place scaffolding.
- Bots stop tasks if their owner goes offline or changes dimension; loaded tickets expire/release on logout or removal. Active task state does not survive a restart, although cargo and queued work do.
- Overflow drops left in the world during an unload trip can despawn; retrieval
  is best effort. Tools are separate from the cargo slots.
- Excavation uses native navigation, does not place supports, and stops on inaccessible, protected, unbreakable or block-entity positions. Falling blocks and fluids may alter the area after a break.
- Machine-specific automation and more advanced pathfinding are future work.
- The independent entity implementation uses original segmented native navigation and does not copy or link to Baritone pathfinding code. The separate legacy client adapter can use installed Baritone.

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
- [HT’s TreeChop](https://github.com/hammertater/treechop) — MIT; called through its installed runtime, not bundled.
- [Baritone](https://github.com/cabaletta/baritone) — LGPL-3.0.
- [MineMind](https://github.com/Boyan253/minemind) — MIT; reviewed during research,
  not bundled or used as a runtime dependency.

Third-party software and game assets remain subject to their respective licenses.
