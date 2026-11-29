# Seeing a screen for real

Code tells you what a screen *should* draw. Pixels tell you what the player gets. Use real pixels for every looks
finding, and say plainly when a finding comes only from code or from an offline simulation.

## Where pixels come from, cheapest first

1. **Existing tour screenshots.** `run/screenshots/<tour>_<label>/NN_step.png`, e.g.
   `run/screenshots/golem_tablet/`. Check the file dates against the latest commit touching the screen
   (`git log -1 --format=%ci -- <file>`): older shots show an older screen.
2. **An offline simulation.** Good for sweeping all 16 dyes, or for trying a fix before writing it. It is a
   simulation: say so in the report, and confirm it in the client before calling it done.
   - **For numbers, start with the tool.** `python tools/ui/contrast.py palette` prints every `ScreenPalette`
     role for every dye. `sweep FG BG` measures any pair across all 16 dyes, and a term like `8B8B8B*slotTint`
     is a sprite grey multiplied by a tint, the way `Style.blit` draws it. The sprite base greys are in the PNGs
     under `textures/gui/sprites/<screen>/`; read them with PIL. Only write your own port if a colour comes from
     outside `ScreenPalette`. In that case, port the Java with its float maths, as the tool does.
   - **For pictures,** recolour a real screenshot crop, mapping each old role colour to the new one. There are
     two traps here:
     - Colours can be off by one step after GL rounding, so match within a small tolerance, not exactly.
     - One colour can play two roles. For example, a dark title grey can also be the shadow of white text. Look
       at where each matched pixel sits before remapping it.
3. **A client tour.** The dev source set (`src/dev/.../debug/`) has scripted tours run by Gradle properties:
   `-PaaTour`, `-PaaGolemTour=<label>`, `-PaaGravititeTour`, `-PaaCloudTour` (see `build.gradle.kts`). A tour is
   a list of `Step(name, setup, cam, look, delay, gui, client)`: `setup` runs on the server (place blocks, open a
   menu), `client` runs on the client (open a screen, click, type), and the step then saves a screenshot.
   `GolemTour` already has hooks for driving screens (`GolemTabletScreen.cardCentre`, `clickCard`,
   `setSearchText`, ...) and `GolemNetworkScreen.previewDye(rgb)` to repaint a screen in any dye without
   rebuilding the network.

## Running a tour safely

Every client run shares `run/` (mods, options, `saves/tour`, `logs/latest.log`), so:

- **Check for the user's own client first.** In PowerShell:
  `Get-CimInstance Win32_Process -Filter "Name like 'java%'" | ? CommandLine -match 'net.minecraft.client.main.Main'`.
  If one is running that you didn't start, don't launch; ask. A second client sits forever on the locked save,
  and its mod copy rewrites `run/mods` under the running game.
- **Launch in the background with a short watch.** Watch `run/logs/latest.log` from its first line
  (`tail -n +1 -F`, or grep the whole file in a loop; never `tail -n 0`, which misses lines already written) for
  `primary monitor|ERROR DISPLAY|Crash report`. "Failed to locate a primary monitor" means no display is active:
  a modal dialog waits forever. Kill the client and Gradle processes you started and tell the user.
- **After "done", check the client exited.** Kill your own leftovers before a rerun, or they keep the save locked.
- If you narrowed `-PoptionalMods`, run `./gradlew copyClientDevMods` afterwards to restore the full mod set.

## What to capture for a screen

- Every state, not just the resting one: empty, full and scrolled, hover, pressed, selected, dragged, disabled,
  refused/error, loading or unloaded, search with no match.
- Every theme the screen can take. Golem screens take the network's dye, so all 16
  (`python tools/ui/contrast.py dyes`). Anything tinted from data is a theme.
- One GUI scale at least; two if layout depends on width (text running out, buttons overlapping).
- Assertions in the log as well as pictures: have a client step log `ok`/`WRONG` for anything checkable, e.g.
  "two Up presses moved the selection two places".

## Measuring

- `python tools/ui/contrast.py region <png> X Y W H` lists a rectangle's colours against its background.
- `python tools/ui/contrast.py pair <fg> <bg>` for colours read from code.
- `python tools/ui/contrast.py sweep <fg> <bg> [--min 3]` for a pair on every dye.
- Thresholds: 4.5:1 for text, 3:1 for anything else that carries meaning (bars, icons, outlines, focus).
  Decorative pixels have no minimum.
- For a tinted screen, the source of truth is `client/golem/ScreenPalette` and its `ScreenPaletteTest`, which
  checks each colour role on all 16 dyes. A new role goes into both.
