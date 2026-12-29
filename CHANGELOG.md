# Changelog

## 1.5.4

### New
- **Native allays:** allays gather around crystal trees. Every new crystal island has one to three, and groups live in the crystal-leaved parts of the Skyroot Cathedral. `familiar_density` in the common config sets how many there are.
- **Golems and modded chests:** golems can link Ascended Quark's and Aether: Beyond Parity's chests, and use both halves of Ars Nouveau's archwood double chests.
- **Filled buckets:** golems keep filled buckets that don't stack (water, lava, milk, fish and other mods') together, and put them in the Quark crates used for equipment. Pack makers can add to them with the `altered_aether:golem_category/filled_buckets` tag.
- **Aether Sail Ponder scene.**

### Changed
- **Golem Chest Network:**
  - Opening a chest that holds a picked item stops its glow.
  - Storage holding a picked item glows from within, and through walls. `picked_glow_through_walls` in the client config turns the second part off.
  - The network and tablet screens open with an empty search, unless the network screen's follows JEI's.
- **In-game help:** the JEI guides are split into short pages, and the tooltips, Ponder captions and golem messages are shorter and plainer.
- **Ponder:** long scenes are split up, and captions stay up long enough to read.
- **Textures and models:** the Solar Receiver, Zanite Lens, Aether Sail frame and ambrosium campfire flame are redrawn, and the aerwhale saddle and Aerogel Wheel are cleaned up.

### Fixed
- Essence orbs and their rings being painted over by blocks in Ponder.
- The Zanite Lens tooltip saying 64 lenses heat a full boiler. It takes 288.

## 1.5.3

### Removed
- **Campfire respawning:** the ambrosium campfire no longer sets your respawn point, and the `any_campfire_sets_respawn` setting is gone. The campfire itself stays.

## 1.5.2

### New
- **Integrated Aether support.** Its rebuilt dungeons, outposts, wrecked skiffs and the Meridian Observatory now fit the taller Aether:
  - The gold dungeon floats at Y 180 and the silver dungeon at 190. The Meridian Observatory starts at Y 140 and rises up to 158 to keep 10 blocks clear of the islands and giant trees below it. A floating structure that would cut into terrain generates somewhere else.
  - Outposts, wrecked skiffs and the Observatory keep off our landmarks, giant trees, lakes and rivers.
  - Outposts are far more common (about 27 regions in 256 have one, where almost none did), since each tries the ground around its spot before giving up, without crowding another outpost or a dungeon. They sit on the ground rather than hovering over it or sinking into pits.
  - Deep Aether's cloud layer is raised 20 blocks to meet the brass dungeon's floor.
  - With the gravitite rework, trial spawners, the Meridian keepers' included, give an enchanted gravitite ingot instead of a block. The one-time Meridian summit chests still hold blocks.
  - Its silver dungeon has only a reward chest, so the silver rumour map is found there.

### Fixed
- With Integrated Aether, the Aether's own dungeons generating instead of Integrated Aether's rebuilt ones.
- Cold Sweat biome temperatures, the Windswept Dunes' most of all, dropping when the daylight cycle is off.

## 1.5.1

### New
- **Campfire respawn setting:** `any_campfire_sets_respawn` in the server config makes any lit campfire set your respawn point in the Aether, as the ambrosium campfire does. Off by default.
- **Cold Sweat:** temperatures for the Skyroot Grove and Deep Aether's Aerglow Forests.

### Changed
- **Less icestone:** falling and ancient boulders, the Aether Plateau's boulders and river rocks no longer contain icestone. They're holystone, mossy holystone or, with Deep Aether, its stones. Surface rocks of icestone are now found only in the Frozen Crags and Sky Tundra.

### Fixed
- A server crash on loading with Cold Sweat but without Ars Nouveau or Ars Elemental.
- The Overworld's rain and thunder showing in the Aether under shaderpacks, such as Complementary's sandstorms. `overworld_weather` in the client config brings them back.
- Water freezing in the Skyroot Grove and, high up, in Deep Aether's Aerglow Forests.

## 1.5.0

### New

**Storm electricity.** Lightning from the Aether's storms can be caught and stored as Aether Essence (Æ). Æ works as Forge Energy, so other mods' cables and machines connect to it.
- **Aether Jar:** a lightning strike fills it, it keeps its charge when broken, and a lightning rod on a charged jar shocks whatever touches it. Jars facing the same way merge into large jars, like Create's fluid tanks. A jar stood on a charged jar charges the one below. There's also a Creative Aether Jar.
- **Live copper:** a charged jar standing on copper electrifies up to 64 joined copper blocks.
- **Squall Insulator and Generator:** catch a squall in the bowl to make a Squall Generator. It burns aerclouds or takes Æ, and arcs every second. The arcs shock mobs, strip a stage of oxidation from copper, send redstone pulses, flash-smelt dropped items, and charge a jar through a lightning rod.
- **With Create:** a running generator heats a basin, and superheats it with Deep Aether's aerclouds. A generator above a belt or depot flash-blasts the items on it. The **Aerogel Wheel** turns Æ into rotation: 12 RPM and 1024 stress units.

**Solar plant (with Create).** Runs Create's boilers without fire.
- **Zanite Crystal Glass** and panes.
- **Solar Receiver:** merges like a fluid tank, glows with the heat it gets, and makes steam from water.
- **Zanite Lenses:** they turn to reflect the sun onto the receiver.
- **Steam:** piped into a Create boiler, it gives the boiler heat and water, so no burner or water line is needed.
- Goggles readout and Ponder scenes. The settings are in the server config.

**Essence Channels and Wellsprings.** Orbs of light that give a steady flow of Æ. Channels hang over Highlands islets, and stronger Wellsprings hang over the landmarks.
- **Dowsing Rod:** glows blue when pointed toward the nearest orb.
- **Essence Capstones:** a circle of them around an orb, set with matched gems in opposite pairs, draws its flow.
- **Essence Plinth:** charges Aether Jars and infuses items, such as holystone into celezite and a glass bottle into a **Quintessence Phial**. Datapacks can add their own infusion recipes.
- **Blessing:** inside a working circle you heal and your held items are slowly mended. A Quintessence Phial carries the blessing with you.
- **Liquid Quintessence:** a Skyroot bucket filled on the plinth gives the **Skyroot Quintessence Bucket**. The fluid sets into Aether stones against water, so you can build holystone, celezite, sylicite and icestone generators. Create spouts, item drains and pipes handle it.
- JEI pages, Jade info, and Ponder scenes for the circle, charging, infusion and quintessence generators.

**Aether Sails (with Create and Sable).** Sails made of cold aercloud that push a ship along the Aether's essence currents.
- A sheet needs 8 or more sails.
- Thrust grows with each whole 8 sails, like Create's windmills.
- The currents are stronger higher up and near Channels and Wellsprings.
- A redstone signal stops a sheet. There's no top speed, but ships slow down near the edge of the loaded world.

**Rivers.** Rivers rise from springs in the Aether Plateau, Flower Bowls and Skyroot Meadows and wind both ways, stepping down in falls. They end by spilling off island edges, running into lakes, or widening into pools. They have mud beds, banks, seagrass, kelp, lily pads, tropical fish, and ice where it's cold.

**Creeks.** Some Highlands islets have a pond with a winding stream running off the islet's edge. Some ponds have a hovering water-spout fountain.

**Golem tablet.** A block that sets your golem network's priority: drag the linked chests into the order you want them filled, and golems sort to it. A comparator reads how full the network is.

**Golem Chest Network screen.** Use a golem with an empty hand to see everything its network stores, with search, sorting and JEI search sync. Picking an item makes the chests holding it glow. JEI's "+" button picks a recipe's ingredients, and Ctrl+Z restores cleared picks.

**Ambrosium campfire respawn.** A lit ambrosium campfire sets your respawn point in the Aether.

**Create fan poisoning.** With Deep Aether, Create fans poison items through Deep Aether's poison, and inebriate anyone who walks through that air.

### Changed
- **Atolls:** they now float high in the Highlands on islets of their own and merge with the islets they touch. They're rarer and have no moat. The snowline is gone.
- **Gravitite golems:**
  - They move at half speed.
  - A storage pebble now costs an Aether stone or glowstone dust.
  - Every pin is strict: a pinned chest holds only its item.
  - Supplementaries item shelves pin like item frames.
  - When two chests are pinned to the same item, the narrower pin gets it.
  - A Create item vault counts as one store.
  - Curios and totems are grouped with equipment.
  - Big networks plan their sorting off the server thread.
- **Falling boulders:** only one lands in any chunk. A player's timer pauses while they're near an earlier landing. Boulders sink in water before settling.
- **Aerclouds weigh nothing** on Sable ships.
- **Enchanted gravitite** on a Sable ship wakes the ship when its lift is switched on or off.
- **Server config:** settings players must share with the server (golems per network, dowsing range, solar, sails) now live in a per-world server config. It reaches players live when the file is reloaded.
- **World generation settings** stay fixed for the session; edits take effect after a restart.
- **The tall Aether** (-64..319) is the only supported height.

### Fixed
- Chunks that stopped loading after a long teleport or a change of dimension, until you relogged.
- A crash when opening the creative menu.
- A "Resource reload failed" error on launch.
- Saving client settings no longer makes the world blink.
