# Developing Altered Aether

The Aether and the mods it needs (Aeroblender, TerraBlender, Accessories, owo-lib), and Create and JEI to compile
against, come from [Modrinth's Maven](https://support.modrinth.com/en/articles/8801191-modrinth-maven); their versions
are in `gradle.properties`. Gradle copies them into each run's `mods` folder.

Optional mods to test with go in `libs/optional/` (not committed) and are copied into the runs; Deep Aether and
Lithium come from Modrinth's Maven instead. `-PoptionalMods=all`, `none`, or a comma-separated list of jar name
prefixes or Modrinth project names (`-PoptionalMods=deep-aether,lithium`) picks which. Client and server runs default
to all of them, the GameTest server to none.

The debug tooling (`debug/`) and the GameTests (`gametest/`) live in the `dev` source set, `src/dev/`: every run
loads it, but the released jar is built from `src/main` alone, and `.\gradlew build` fails if any of it gets in.

- `.\gradlew runClient`, `.\gradlew runServer`, `.\gradlew build`.
- Client runs load Iris and Sodium from `libs/shaders/` (not committed) with the BSL shaderpack from `run/shaderpacks/`,
  selected through `run/config/iris.properties`. `-Pshaders=false` runs the client without them.
- Client runs also load the play-testing mods in `libs/client/` (not committed): JEI, Jade, Immersive Overlays and Xaero's Minimap and World Map, all
  from the World Traveler 2 instance. `-PclientMods=false` runs the client without them.
- `.\gradlew runData` regenerates `src/generated/resources` (worldgen, tags, models, lang).
- `.\gradlew test` runs the unit tests, including the biome table's partition across every combination of mods.
- `.\gradlew runGameTestServer` runs the GameTests on a headless server and exits with the number that failed.
- GitHub Actions (`.github/workflows/build.yml`) builds and runs the unit tests, checks `runData` leaves
  `src/generated` unchanged, and runs the GameTests twice: with no optional mods, and with Deep Aether and Lithium.

Before a release, after any change of Minecraft or NeoForge version:

- `.\gradlew runServer -PaaUnload=6,auto,3,2` checks the stuck-chunk-unload fix (`fixes.defer_stuck_unloads`). It
  runs six rounds of loading fresh ground, dropping it while it still generates and loading more elsewhere (Aether to
  Aether, Aether to Overworld, Overworld to Aether), as a long teleport or a portal does; `UNLOAD` lines should show
  no stalled round, and the server should shut down cleanly instead of hanging at "Saving worlds". The fix
  wraps a call inside a vanilla lambda found by name and is allowed to match nothing, so a game that renamed it would
  only show here (with the fix off, most rounds stall).

Worldgen tools, all on the dev server:

- `-PaaBench=radius[,biome|x:z|landmark:<type>|giant:<type>|giant:mire|break:<edge|chasm>|core:<biome>]` generates
  that many chunks around a point, logs the time per chunk, surface, decoration, basin and landmark tallies, then
  stops. `-PaaRender=true` also writes top and side views of the area to `run-server/renders/`. For `giant:`,
  `break:` and `landmark:village_tree` it adds slices through the site, and for the village tree, plans of its two
  galleries.
- `-PaaReport=radius,step` prints a report of biomes, masks and columns.
- `/altered_aether debug` (dev runs only, like `report` and `fly`) reports the biome, climate point, region mask, basin, landmark and storm at your position.
- `-PaaTour=stop,stop,...` on the client quick-plays `run/saves/tour` and screenshots each landmark (and `storm`,
  `campfire`, `biome:<name>`, `giant:<type>`) into `run/screenshots/tour/`.
- `/altered_aether fly <from> <to> <speed> [radius]` (run in the Aether, e.g. through RCON) moves a chunk ticket
  along a line like a flying player and logs tick times, chunks generated and how many near it are still missing.
- `-PaaPerf=fingerprint,bench,chunkhash,fly,spark,jfr` (with `-PaaPerfTag=<name>` and `-PaaWorld=<fresh world>`)
  measures worldgen for before/after comparisons and writes to `run-server/perf/`; `/altered_aether fingerprint`
  hashes the terrain of a running world. `tools/perf/compare.py` and `tools/perf/JfrAgg.java` read the results. See
  [worldgen-performance.md](worldgen-performance.md).
- `python tools/parity/parity.py` compares the biomes with the World Traveler 2 datapack they replace.
