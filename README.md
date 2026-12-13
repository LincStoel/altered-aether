# Altered Aether

A NeoForge addon for [The Aether](https://www.curseforge.com/minecraft/mc-mods/aether): Altered Aether expands the Aether to reach new heights. With a taller Aether to match the Overworld, new biomes with striking landforms, rare landmarks to hunt down, lightning storms over the peaks and rideable aerwhales, you'll have more reasons than ever to journey to the Aether.

The mod is best enjoyed with the optional mods below installed, but it works on its own as a standalone expansion to the Aether.

![The frozen spire, under BSL shaders](docs/screenshots/frozen_spire_0.png)

## Requirements

- Minecraft 1.21.1
- NeoForge 21.1.264 or later
- The Aether 1.5.10 or later
- Aeroblender 1.0.0 or later (and TerraBlender, which it needs)
- Install on both client and server

Every other mod listed below is optional: the content that uses one only loads when that mod is installed (and its
switch in the config's `[compat]` section is on).

## What it adds

**Biomes**, in Altered Aether's own TerraBlender region, so Deep Aether and other Aether worldgen mods keep theirs:

| Biome | Terrain |
|---|---|
| Aether Plateau | a tall tableland of stepped mesas, its ground near y 96, with lakes, pools and the odd waterfall off a cliff |
| Frozen Crags | floating mountain massifs along ridgelines, tarns, snow drifts, ice spikes; with the Sky Tundra round them, they stand about 30 blocks above the islands nearby, which climb to meet them |
| Sky Tundra | snowfield plates ringing the crags, with great wind drifts and buried trees |
| Tempest Peaks | rare, broad ranges standing alone in the open sky, apart from the cold lands: needle spires, branching native copper crystals with spidery roots of greening copper spreading through the rock, strike craters, storms |
| Shattered Rift | an island torn apart: a sparse field of tall, blocky columns standing apart, with clouds of rubble hanging in the gaps between them |
| Windswept Dunes | thin sheets of quicksoil winding low through the sky, rippled by long wind ridges, what is left of an island the clouds have blown over: rare, alone in the open sky with the land round them thinning away; ruins, dead bushes |
| Flower Bowl | a meadow basin inside a raised rim, flowers, sometimes a pond |
| Skyroot Cathedral | broad forest islands of giant skyroots standing shoulder to shoulder, joined by roots, layering bows and canopy bridges: hollow elders you can build in, tunnel giants, Tule masses, bow colonies and cathedral rings; trails, lamps and camps |
| Nurselog Hollow | the cathedral's fallen elders, round its edges and now and then alone: colossal fallen logs with walkable hollows and root plates over craters, some flooded into muddy ponds, snags, giant stumps, lattice skeletons and rings of regrowth |
| Blazing, Cascading, Flourishing and Vexing Archwood Groves | Ars Nouveau's archwood forests (need Ars Nouveau) |
| Flashing Archwood Grove | needs Ars Nouveau and Ars Elemental |

**Atolls.** High among the Highlands' islets, rings of land float round sunlit lagoons, each on an islet of its own: quicksoil beaches, branching coral reefs, glowstone thickets, kelp, tropical fish and glow squid. Their grass and trees are those of the biome below.

**Rivers.** Now and then a river rises at a spring in the Aether Plateau, a Flower Bowl or a Skyroot Meadow and winds away both ways, stepping down in short falls. Each end spills over an island's edge, runs into a lake, or widens into a pool short of a giant tree or landmark. Mud and grass shores, holystone and sylicite boulders, seagrass, kelp, lily pads and tropical fish; in the cold its still reaches freeze over.

**Creeks.** Here and there among the Highlands an islet holds a small pond, and a stream winds from it to the islet's edge and pours off into the sky. Some ponds have a fountain: a thin spout of water standing over the middle.

Without Ars Nouveau the grove windows fall back to the Aether's own skyroot biomes. Landforms appear only inside
the region, and blend out at its edges. The holystone under every lake, pool and lagoon bed is richer in zanite and
a little scattered gravitite.

**Giant trees.** Every giant in the two groves is grown from existing Aether wood, never a new block, and each
colony is one clone: its trees share a wood and are tied together by surface roots. With Deep Aether, some colonies
are roseroot, sunroot, cruderoot, yagroot or conberry. Pilgrims once tended the groves: some trails are still trodden
and lit, some camps round an ambrosium campfire still burn, and others are long forgotten. Chests are hidden in
hollows and secret places: sealed in burls, fallen logs and stumps, or in a nest at the top of a trunk. Nothing is
lit by fire, which goes out in the Aether: the lamps are ambrosium torches, and with Deep Aether skyjade lanterns and
tiki torches.

Hand-built **camps and farms** are scattered thinly across the Aether: wayfarers' camps on any level ground, blue berry
farms in the skyroot meadows and forests and on the plateau, and a gleamberry farm in the groves. Some giants have a
**burrow** set into their side: a furnished room, entered by a doorway on the ground. Their blocks from Ascended Quark,
Aether: Beyond Parity, Deep Aether and Visual Workbench are used when those mods are present and give way to Aether or
vanilla blocks (stools become skyroot slabs) when they are not. They live in `data/altered_aether/structure/camp/`;
`camp_site_chance` and `tree_burrow_chance` tune them.

Now and then a Cathedral giant stands in a shallow swamp lake on an islet of its own, its prop roots arching out
through the water into a muddy bed. The lake has lily pads, seagrass and stands of waterlogged yagroot roots
(mangrove roots without Deep Aether), and cattails grow on its shores. Neighbouring lakes may join, and every
giant that stands in one gets its own islet. The water of both grove biomes is a murky swamp green.

Rarely a colossal stump in the Nurselog Hollow holds a spring. Its heart is a brimming pool, and the water spills
through notches in the rim and down grooves worn in the flanks. It ends in a mire choked with roots round the foot.
Wherever the water runs, the bark is worn away and the bare grain lies the way the water flows. The wet top is green
with grass and saplings.

The Nurselog Hollow's islands are coming apart with no living roots left to hold them. Here and there a bite of an
island's edge has broken off and drifted out, sunk and tipped. Across the gap lies the hollow giant whose fall began
it, with its last roots sagging beneath. Much more rarely a fissure of open sky runs right across an island.

Both groves hold the stonework of the people who came before the pilgrims, all holystone and moss and unlit. There
are cottage shells broken to different heights, the stump of a keep with its curtain walls, and rings of standing
stones with trilithons inside.

Out on the Aether Plateau, rarely, a row of one to three great stone heads stands sunk to their chins in the turf,
all gazing the same way.

`/altered_aether giant <type>` finds the nearest giant of a kind (including `spring_stump`), `giant mire` the
nearest swamp lake, and `giant break_edge` or `giant break_chasm` the nearest break. `/altered_aether ruin <kind>`
builds a ruin (`cottage`, `keep`, `circle` or `head`) where you stand. All three are for operators only.

**Rare landmarks:**

- **Tempest crown**: a cluster of storm-black needles rising far above Tempest Peaks, crowned with lightning rods
  and ringed with copper crystals. The storms strike it first.
- **Frozen spire**: one colossal twisted spire of ice in the crags, ringed with snowy ledges.
- **Grand cascade**: a staircase of pools stepping down to an island's edge, each spilling into the next, the last
  pouring off into the sky.
- **Great fracture**: a canyon across the rift, its slabs grown into giant plates, one side heaved up over the other.
- **Double atoll**: an atoll floating among the Highlands, ringed by small islets, with a second
  ring in its lagoon and a golden oak on an islet at its heart.
- **The Grandfather**: the Skyroot Cathedral's ancestor tree, some 140 blocks tall, every kind of giant in one: a
  tunnel through its foot, a ring of children risen from its bows, and over the tunnel, up one of the bows, a room
  lined with golden oak heartwood.
- **Deserted village tree**: a squat Skyroot Cathedral tree, wider than it is tall, with a canopy some 90 blocks
  across.
  - A street runs round its trunk, cut back under the overhang of the bulb above, with railings along the ledge.
  - Rounded houses are grown into the heartwood off the street, with a burl swelling round each doorway, and two
    passages lead to the atrium: a tall dome through both storeys, with long plank tables, lanterns, glowstone
    dripping from the crown, an altar at its head, and with Deep Aether, totems set into the walls.
  - A ramp winds up inside the wall to a second gallery and a balcony over the atrium. From there a ladder climbs
    to the top of the bulb, where the villagers' fields lie overgrown round its neck: squash vines and berry bushes,
    now and then a patch of overworld crops.
  - Half the time it stands in a broad swamp that reaches out as far as the ground allows, a crescent on a small
    island. The old stone ruins out in it stand on islets of their own, or have sunk into the water.
  - The people are long gone: a bed here, a freezer there, crates of junk, dark lanterns over the street. Now and
    then one nitwit still lives in a house.
  - The ruins of their older stone houses lie round its foot among young trees.

`/altered_aether landmark <type>` finds the nearest one (operators only).

**Tempest storms**: storm cells drift over Tempest Peaks and strike the high ground near players, with a warning
of sparks and thunder first. Lightning rods take strikes as in vanilla. Explosions and scorch marks respect
`mobGriefing`. Clients see flashes in the distance, rain, sparks and storm fog. They are the Aether's only weather:
the Overworld's rain and thunder don't show there, under shaderpacks either (configurable). With Sable, the storms never single
out anyone riding a ship: no strike is drawn by their copper or metal or aimed at the ground under them.

**Storm electricity.** The storms' lightning can be caught and put to work as Aether Essence (Æ), which is Forge
Energy under another name: other mods' cables and machines connect to these blocks as usual.
- **Aether Jar.** A Leyden jar of aerogel, stoppered with a skyroot slab round a lightning rod. A bolt on it, or on a
  lightning rod stood on its top, fills a quarter of it (720,000 Æ in all). It can be placed facing any way, like a
  lightning rod; power always goes in at its bottom (up to 1,000 Æ a tick) and out at its top (30 Æ a tick, so a
  full jar lasts 20 minutes). A broken jar keeps its charge. A lightning rod on a charged jar's top is live: whatever
  touches it is shocked. The **Creative Aether Jar**, purple-banded, gives out endless Æ.
- **Large jars.** Jars facing the same way merge into one large jar the way Create's fluid tanks do: a square up to
  3 wide, stacked up to 32 long along the way they face. It holds, takes in and gives out as much as all its jars
  together, through every bottom and top face. It always has a neck and stopper, as wide as the jar, and the copper
  shows inside wherever a lightning rod stands on its top; each rod works as it does on a single jar. A jar broken
  out of it takes its share of the charge, and jars set beside it never split it up.
- **Stacked jars.** A jar stood on another jar facing the same way that it can't merge with (a wide jar on a narrow
  one, say) charges the jar below at its own out rate, instead of the lower one pushing up into it.
- **Live copper.** Stand a charged jar on copper and up to 64 joined copper blocks come alive: whatever stands on
  them takes a heart of damage and is thrown back the way it came. Leather and gem boots insulate, as they do against
  the storms. A full 64-block floor drains a jar in about 20 minutes, a single block in about 20 hours.
- **Squall Insulator and Generator.** A bowl of aerogel on a skyroot base and rim. Catch a squall in it, either by
  standing on or beside it until the squall's own bolt lands there, or by using the bowl on a squall. The Squall
  Generator that makes burns aerclouds (a cold one for 5 seconds, a blue one 40, a golden one 4 minutes) or takes Æ on
  any side but its front. Like a blaze burner it holds no fuel: aerclouds go straight into the fire one at a
  time, by hand, hopper or funnel, while it has under about 8 minutes of burning left, and once lit it burns until it
  runs out. While running:
  - every second shocks what its open top faces, up to two blocks out, or up to eight to a lightning rod in line with
    it (the rod is powered as if struck): mobs along the arc are hurt and thrown back, copper where it ends loses a
    stage of oxidation, the block in front gets a redstone pulse, and dropped items are flash blasted: anything a blast
    furnace smelts, plus sand and red sand into glass and quicksoil into quicksoil glass, a whole stack at once;
  - if the rod it arcs to is on top of an Aether Jar, charges the jar with 75% of what it burns (60 Æ a tick, a
    burning aercloud counting the same), so a blue aercloud puts in 36,000 Æ and a golden one 216,000; a jar takes 20
    blue aerclouds.
- **With Create.** A basin over a running generator is heated, and superheated for a while after one of Deep Aether's
  aerclouds is fed in: 80 seconds for a chromatic one, 160 for a sterling one. A generator facing down two blocks over a belt or depot holds each stack
  under it and flash blasts it, as a press does. The **Aerogel Wheel** is Franklin's electric wheel, laid flat or stood on
  its side like a waterwheel: set a lightning rod level with it two blocks out on each side, in the plane of its disc,
  each on top of an Aether Jar. The jar can be on any side of its rod,
  turned any way, so long as the rod's foot sits on the jar's top.
  It turns at a steady 12 RPM and provides 1024 stress units, drawing 24 Æ a tick, half from each jar. It stops when
  a jar runs dry or it gets a redstone signal. Ponder shows how to build it.
- JEI has a flash blasting page; Jade shows a jar's charge and a generator's fuel. All the numbers are in the
  `[electricity]` config section.

**Solar plant (with Create).** A fire-free way to run Create's boilers, built like a solar power tower.
- **Zanite Crystal Glass** (four zanite gemstones) and its panes are glass in Aether purple.
- **Solar Receiver** (holystone, zanite crystal glass panes and two fluid pipes). Receivers merge as fluid tanks do, up to three
  blocks across and as tall as you like. Pipe water into its top or bottom and take steam out of its top or bottom;
  its sides take no pipes. It glows brighter the more heat it gets.
- **Zanite Lenses** stand around it and turn to reflect the sun onto it. Every lens in a field stands at the same
  height, set by the lens nearest the receiver that has open sky and stands below its top, and counts out to twice the height of the receiver's top above the
  field, up to 48 blocks. Each needs open sky and a clear line to the receiver (glass is fine), and belongs to the
  receiver nearest it. Lenses in unloaded chunks, or with an unloaded chunk between them and the receiver, don't count.
- Every 16 lenses make one heat level (288 for heat 18, a full boiler), as 10 mB of steam a tick per heat level. There's no limit on lenses, but
  each receiver block carries only 6 heat, and a receiver makes 18 at most. Output rises from dawn to full sun at 30 degrees up and stops at night. Rain
  halves it and thunder quarters it, except in the Aether, where the eternal day keeps it at full. There's no sun to focus in the End or the Nether.
- **Steam runs boilers.** Pipe steam straight into a Create boiler: each 10 mB a tick gives one heat level and the
  water for it, so it needs no burner and no water line. While steam heats it, the heaters under it don't count. It
  takes any mod's steam.
- Engineer's Goggles on a receiver show its field, the heat on a boiler-style bar
  and its steam. Ponder shows all three. The numbers are in the `[solar]` section of the server config.

**Essence Channels and Wellsprings.** Small white orbs of light, endless springs of Æ that can't be broken or moved.
Channels hang over Highlands islets, uncommon and never within 256 blocks of each other; each
landmark but the Great Fracture has a stronger Wellspring over its highest point. A **Dowsing Rod** glows icy blue when
pointed toward the nearest one within 256 blocks.
- **The circle.** Set an **Essence Capstone** level with the orb at each of the eight compass points (2 to 6 blocks out
  on the north, south, east and west; 2 to 4 each way on the diagonals), in plain sight of it, with a gem in its
  middle: zanite, skyjade, an enchanted gravitite ingot or an ambrosium shard. Capstones work in opposite pairs, the two
  holding the same gem and standing the same distance from the orb (each pair may have its own gem and distance): each
  such pair catches a quarter of the flow and lights a ring of an armillary sphere round the orb, while a capstone with
  no matching partner across the orb catches nothing and its gem goes dim. Away from any orb a gemmed capstone is just
  decoration, and its gem glows.
- **Flow.** A Channel gives a full circle 24 to 80 Æ a tick, most near 40; a Wellspring 80 to 128. It swells and ebbs
  a quarter either way over about 20 minutes.
- **Charging.** Æ leaves only in Aether Jars. An **Essence Plinth** set right below the orb (up to six down) holds items
  as a Create depot does: jars on it are filled one at a time and set aside full. Any jar with a lightning rod on top,
  within six blocks of the orb and up to six below it, charges too. The flow is shared evenly among the plinth and the
  rods; a large jar takes a share for each rod on its top, as that many single jars would.
- **Infusion.** Other things on the plinth are infused, the stronger the source the faster: holystone into celezite
  (250 Æ), a glass bottle into a **Quintessence Phial** (100,000 Æ). Datapacks can add their own `essence_infusion`
  recipes.
- **Blessings.** Inside the circle players heal (a heart every 5 s at a Channel, 2.5 s at a Wellspring) and what they
  hold is slowly mended. A Quintessence Phial carries the blessing away for 3 minutes,
  twice as strong if a Wellspring made it.
- **Liquid Quintessence.** The first fill needs a pure receptacle: a plinth fills a Skyroot bucket (400,000 Æ), as it
  fills glass bottles. After that any container will do: four phials pour into any empty bucket or bucket-sized tank
  (the bottles come back), and buckets pick the fluid up as they do water. The silvery fluid flows and is swum in like
  water but makes no new sources, and anything in it is blessed for 15 s after leaving. Flowing against water it sets
  into holystone, or celezite over a block of enchanted gravitite, sylicite over an ambrosium block, icestone over ice,
  and sets again when mined, so each makes a generator. Poured down onto water it sets the water, by the block under
  the water. A source that meets water becomes nadirite, which nothing replaces. Outside the Aether it boils away. With Create, spouts fill containers and bottles
  (250 mB a phial) and item drains empty them; an open pipe end boils it away outside the Aether too.
- Hoppers, funnels and Create's mechanical arms work the plinth. JEI has an infusion page; Jade shows the flow; with
  Create, Ponder on a capstone or the plinth shows the circle, charging and infusion, and on the Skyroot Quintessence
  Bucket how quintessence sets into stone. All the numbers are in the `[essence]`
  config section.

**Ambrosium campfire**: a campfire of skyroot and ambrosium that burns in the Aether. Use a lit one in the Aether to
set your respawn point there; you wake beside it. Put it out or break it and the respawn point is lost, like a broken
bed. Aether: Beyond Parity's campfire is replaced by it when that mod is installed. With the server config's
`any_campfire_sets_respawn` on (off by default), any lit campfire in the Aether does the same.

**Gleam vines**: cave vines in Aether colours that hang from the giants' bows and canopies, lit by gleamberries. Hung from leaves, they take on those leaves' colour (client config `gleam_vine_leaf_tint`).
The berries are eaten like glow berries, foxes pick them and bees grow the vines.

**Tamed aerwhales.** Break one in like a horse. Blue gummy swets calm a wild aerwhale (it follows anyone holding one).
Then climb on with an empty hand and hold on: it flies you about and dives where there's room, until it either
accepts you or throws you off, higher than you'd ever leap. The calmer it is, the likelier it keeps you, and each
rider it throws calms it a little more. A wild calf can't be ridden, so swets alone tame it.
- Saddled, an adult seats four, and whoever climbs on first steers. Its back is a deck you can walk around on while
  it flies, and whatever stands there is carried along. Unsaddled it carries one rider and stays put.
- Fly it by looking where you want to go. The dive key (J by default) charges a dive, and the leap key (space by
  default; both under Altered Aether in Controls) throws you off upward at the whale's speed. The whale coasts on
  long enough for you to land back on it, then goes back to whatever you'd told it to do.
- Sneak and use it to cycle stay, wander and follow. The inventory key, while riding, opens its saddle and
  saddlebag.
- Blue and golden gummy swets heal it, and holding one draws it to you from far off. Enchanted berries breed two
  whales, and an Aether spawn egg used on any aerwhale makes a calf.
- With Deep Aether installed its own aerwhales (saddle, chest, two seats) are used instead if you prefer them:
  `use_deep_aether_aerwhales` in the config's `[aerwhales]` section. Server and players must match.

**Unsaddling**: sneak and use an empty hand on a saddled phyg or flying cow to take its saddle back.

**Gravitite golems.** A storage sorter that works by telekinesis. Place a carved pumpkin (or a Deep Aether carved
squash) on a block of enchanted gravitite standing on holystone, and a thin, big-headed golem sits down there in
meditation. That spot is its home.
- **Linking storage.** Use an Aether stone (holystone, icestone and the like) or glowstone dust on the golem to trade
  it for a storage pebble; you can carry one per network. Use the pebble on chests, barrels
  and other storage to link them (the chest doesn't open, and briefly glows), and again to unlink. Hoppers and
  Create's depots are only ever emptied, never filled. Machines can't be linked. A golem reaches 16 blocks out and
  half that up and down.
- **Sorting.** When something in its storage changes, the golem concentrates and items glide one stack at a time
  from chest to chest. An item never leaves its chest until it lands in the next: nothing is lost if the golem is
  interrupted, killed or unloaded mid-flight. Chests a player has open are left alone. Once it is done, it chimes,
  and plain chests and barrels are also ordered inside.
- **Modes.** Sneak and use the golem with an empty hand to switch. *Tidy* files items into families: where they
  come from (the Aether, the overworld, the nether, the end), what they are (blocks, resources, equipment, food,
  mechanisms) and what they are made of, read off their recipes, tags and names (spruce stairs, planks and stripped
  logs are all spruce; cooked food is apart from raw). Armour, tools and weapons are one equipment family,
  wherever they come from. It sorts as finely as there are chests for: a family that fills a quarter of a chest
  gets one of its own, and chests to spare go to smaller families of two stacks or more; the rest share with their
  kin (spruce with the other wood), and what fits nowhere finer goes with the odds and ends. *Compact* packs
  everything into as few chests as it fits in. An item frame, a Supplementaries item shelf or a Create placard on a
  chest pins that item to it in either mode: the chest holds only that item and everything else is moved out.
- **Special storage.** Drawers (Functional Storage, Storage Drawers) are bulk storage: each keeps what it holds, and
  an empty one is given whatever fills the most stacks; compacting drawers are only filled. Quark crates take the
  odds and ends first. A Create item vault is one store however big it is, linked from any of its blocks. With
  Create, a brass funnel putting items into a machine can be linked: the golem keeps the machine fed with what the
  funnel's filter lets through (nothing without one), and a Create filter in an item frame or on a placard pins
  everything it lets through.
- **Finding things.** Use the golem with an empty hand to open the Golem Chest Network: everything its linked
  storage holds and how many, sorted by count, by name or chest by chest, with a search box (JEI's search syntax
  works, and it can follow JEI's own search box). Click up to 16 items to make the chests holding them glow, each in
  its own colour, for 30 seconds; with JEI, the "+" on a recipe picks out its ingredients. Ctrl+Z brings back picks
  you cleared. Use its own pebble on it
  to see everything linked for 15 seconds. While you hold its pebble you see the
  edge of its reach and motes over linked storage, and the tooltip shows its mode and links.
- **Golem tablets.** Polished nadirite round an enchanted gravitite nugget, over glowstone dust. Hang one on any
  side of a block and link it with the pebble: glyphs carve themselves into it, glow, and float off in the network's
  colour. Use it to see every
  linked chest as a card, first to fill first, and drag the cards into the order you want; the golems sort to it as
  you go. Tidy still keeps its families, but of a family's chests the first in the list fills first, and Compact
  packs everything towards the top. Chests one family spreads over, or pinned to the same item, are chained and move
  together. Hover over a card to see what the chest holds; click it to make the chest glow. A comparator against a
  linked tablet reads how full the network is. Without a tablet, a network sorts as before.
- **Moving it.** Sneak and use the pebble on the top of a block to send the golem there; it walks, levitates up
  steps, floats across gaps, and sits down there as its new home. Anything else that moves it, it walks back from.
- **Teams.** Golems of one colour sitting within reach of each other work as one network (6 by default; dye a
  golem to recolour it); together they cover all their areas and pass items between them.
- **Care.** Six hearts. It pushes everything near it away when struck (players gently), and is otherwise peaceful;
  monsters ignore it. Ambrosium shards heal it. A redstone signal makes it rest. It drops its holystone, and half
  the time its enchanted gravitite.
- With Jade installed, looking at a golem shows its mode, links and what it is doing or waiting on; looking at
  linked storage shows its golem, its pin, and the family tidy mode keeps it for. JEI has a page on the pebble and
  spawn egg.

### Boulders

Stone breaks off the islands above and falls. Some of it did long ago, and some still does.

- **Ancient boulders.** Half-buried in the ground, their stone mossed over, in every Aether biome, with or without Sable.
  Each holds an ore (see below).
- **Falling boulders (with Sable).** Now and then, about every half hour for each player in the Aether (configurable),
  a boulder is made at the top of the world some way from them, after a rumble and a fall of grit, and drops under
  Sable's physics. It hurts what it hits, heavily but not always fatally, and when it comes to rest it is ordinary
  blocks again, set on the block grid; whatever doesn't fit is dropped as an item. It rarely falls over the void, and
  with Create Simulated it falls through the "end sea" that holds ships up while everything else is treated as before
  (Altered Aether moves that sea down to the world's floor). A boulder someone breaks a block of is let go and is just
  another Sable body. They don't pile up around a base: a player's half hour only counts down while they are more
  than 128 blocks from everywhere a boulder has come to rest, and no chunk gets a second one. Watching one land earns
  the *Rockfall* advancement.
- **What is in them.** Holystone or, with Deep Aether, sometimes aseterite or clorite. Each carries
  one ore: one of the Aether's own, or more often one that another Aether biome generates and the one it lands in
  doesn't. Gravitite ore is never one of them. The tag
  `#altered_aether:boulder_ore_blacklist` keeps ores out.
- **Claims.** With FTB Chunks, a boulder never drops on, settles in or hurts anyone in a claim whose team has turned off
  mob griefing or explosion damage, and neither does it touch a structure; one that rolls into such land vanishes in dust.

### Passable Aerclouds (with Sable)

Airships, contraptions and falling boulders pass straight through aerclouds, the Aether's and Deep Aether's, without
slowing or breaking them. The clouds they touch, and those a block around, turn faint and fade back in over 15 seconds
(configurable), then are the same clouds as before. A cloud only gives way to Sable bodies and to whoever is riding
one: anyone else still stands, bounces and drifts on it as usual, so the crew on an open deck isn't pushed off as the
ship sails through, while a player on the cloud beside it doesn't fall. Clouds built into a ship collide as any block does, and weigh nothing.

### Aether Sails (with Create and Sable)

A film of cold aercloud on a skyroot frame that rides the currents of Aether essence. Four come from a cold aercloud,
two skyroot sticks and a zanite gemstone (`CS` over `SZ`).
- **Sheets.** Sails placed edge to edge, facing the same way, make a sheet, framed only round its outer edge. A sheet
  of 8 or more (configurable) catches the currents in the Aether, letting off the odd mote of light from its mirrored back;
  a smaller one, or one anywhere else, fades clear, leaving only the frame. A redstone signal to any of its sails stills the whole sheet.
- **Thrust.** On a ship, each sail pushes the way its cloudy front faces, always forward and only along the level:
  tilt a sheet up or down to tack, and it pushes less. As with Create's windmills, a sheet's thrust climbs only with
  each whole 8 sails (configurable): 8 to 15 push as 8, 16 to 23 as 16. A sail used on a sail goes beside it in the sheet, as Create's
  sails do (sneak to place it the ordinary way); otherwise its front faces you. They weigh next to nothing.
- **Currents.** Stronger with height: half as strong again at the Highlands, two and a half times at the top of the
  world. Twice as strong near an Essence Channel or Wellspring, fading out by 48 blocks. Both together give five times.
- **Speed.** Sails have no top speed: they keep pushing, and a ship goes as fast as its push against its weight and
  drag allow, but never faster than the world ahead of it is loaded: near the edge of the loaded world they slow it
  down (this can be turned off).

## A taller Aether

Altered Aether makes the Aether -64..319 like the Overworld, with deeper islands and room for the tallest landmarks.
Other mods' Aether structures and ores are moved to the matching heights automatically.

The Aether also has a **cloud sea**: a rolling sheet of cold aercloud at about y -35..-8 under every region's
plain islands, level with the dunes. The bigger islands plunge through it, sky lakes and holes break it up, and it
gives way to our landforms. Falling water washes its own way down through the cloud. About one in five of the
Highlands' islets wears a **cloud skirt**, a collar of the same cloud round its rim.

## Optional mods

### Highly encouraged

| Mod | What it brings |
|---|---|
| Deep Aether | its stones, blocks and ground cover in our biomes (closest Aether or vanilla blocks stand in without it); totems, carved squash, tiki torches; poison pools; giant-tree colonies of its woods, skyjade lanterns, glowing vines and moss in the groves |
| Aether Overworld Ores | its ores placed by biome; 42 enchanting recipes |

### Notable

| Mod | What it brings                                                                                                                                                                                                                                        |
|---|-------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| Ars Nouveau | the archwood groves, scattered archwood, familiars and wilden in the groves; archwood is taken out of the overworld (Ars Elemental's too) unless `disable_overworld_archwood` is off                                                                  |
| Ars Elemental | the Flashing Archwood Grove, flashjacks, sirens, sourcestone boulders                                                                                                                                                                                 |
| Create | zinc in Tempest Peaks; fans enchant through a lit ambrosium campfire and, with Deep Aether, poison items through its poison, and inebriate whoever walks through that air as swimming in it does; placards and filters pin items for gravitite golems, item vaults are storage to them, depots are emptied by them, and brass funnels into machines are fed by them                                                                                                                                                                                                                                 |
| Quark | gravitite golems put the odds and ends in crates first, and sort chests with Quark's own sort |
| Functional Storage, Storage Drawers | gravitite golems keep drawers as bulk storage |
| Oreganized | silver in the crags and the rift                                                                                                                                                                                                                      |
| Dried Ghast | dried ghast fields in the Windswept Dunes                                                                                                                                                                                                             |
| Snuffles | Snuffles in the Frozen Crags, and only in the Aether (configurable)                                                                                                                                                                                   |
| Mowzie's Mobs | nagas in Deep Aether's Yagroot Swamp; lanterns in the Skyroot Cathedral and Deep Aether's Luminescent Forest                                                                                                                                                           |
| Integrated Aether | its dungeons, outposts and Meridian Observatory at heights that fit the taller Aether, kept off our landmarks, giant trees, lakes and rivers; the silver rumour map in its silver dungeon; with the gravitite rework, its trial spawners give ingots |
| Integrated Villages | its airship village in the Aether, and no longer in the overworld (configurable)                                                                                                                                                                      |
| Aether: Beyond Parity | its ambrosium campfire is replaced                                                                                                                                                                                                                    |
| Sable | falling boulders; ships pass through aerclouds; gravitite lifts (enchanted gravitite only while powered); with Create, Aether Sails                                                                                                                       |
| Create Simulated (Create Aeronautics) | falling boulders pass through its void-holding "end sea" while ships don't; the Aether's end sea is lowered to the world's floor                                                                                                              |
| Cold Sweat | temperatures for our biomes, and for the Skyroot Grove and Deep Aether's Aerglow Forests |
| FTB Chunks | falling boulders keep out of claims protected from griefing                                                                                                                                                                                          |

Mobs added to the Aether from other mods spawn only in the Aether by default (each has an `aether_exclusive`
switch). Breezes are the exception: they spawn in the Aether as well as anywhere vanilla puts them, and only standing
on cold aerclouds.

## Configuration

`config/altered_aether-common.toml`. Every value is commented with its default and range. World generation settings
take effect after a restart, in chunks generated from then on; editing them while a world is running changes nothing
until then, so what is already generated and what comes next always agree.

- `[region]`: the region's weight and each biome on or off.
- `[terrain]`: landform strengths, rift fracture size and drift, dune height and wind, atoll size,
  `landmark_rarity` (higher is rarer, 0 turns landmarks off), and the cloud skirts and cloud seas on or off, with the
  share of breezes that spawn on each.
- `[basins]`: each kind of lake on or off and its rarity, waterfall frequency, coral density.
- `[groves]`: giant spacing, golden heartwood chance, the share of Deep Aether wood colonies, camp and secret-chest
  chances, the share of trails and camps still tended, and the chance and size of the swamp lakes (`mire_chance`,
  `mire_size`). Also the spring stumps (`spring_stump_chance`), ruins (`ruin_chance`, `stone_head_chance`), the
  village tree's nitwit and swamp (`village_nitwit_chance`, `village_mire_chance`), flooded fallen-giant craters
  (`flooded_crater_chance`) and the island breaks (`grove_break_chance`,
  `grove_chasm_share`).
- `[features]`: a density multiplier per decoration family.
- `[spawns]`: per added mob: on or off, `aether_exclusive`, weight, group size and spawn cost.
- `[climate]`: the biome temperature fix.
- `[storms]`: everything about the Tempest storms.
- `[gravitite_golem]`: reach, links per golem, how many slots a network reads, flight time,
  items in the air at once, how often storage is checked, the push when struck, healing and how far a golem can be
  sent; for tidy mode, the share of a chest a family must fill to get its own (`min_group_fill`), the fewest stacks
  worth a drawer (`bulk_min_stacks`) and which mods count as the Aether (`aether_namespaces`).
- `[boulders]`: minutes between falling boulders per player (0 turns them off), how many at once, the chance one is
  dropped over the void, and the damage they do. How many ancient boulders there are is `ancient_boulders` under
  `[features]`.
- `[phased_aerclouds]`: how many seconds a cloud a Sable body passed through takes to fade back in (`fade_seconds`,
  15 by default).
- `[tall_mode]`: structures that should keep their own heights instead of being moved to match the taller Aether.
- `[compat]`: one switch per optional mod, the Beyond Parity campfire swap, and `disable_overworld_archwood`.
- `[fixes]`: `defer_stuck_unloads`, the fix for chunks that stop loading after a long teleport or a change of
  dimension until you relog.

`serverconfig/altered_aether-server.toml`, in each world's folder: the settings players need to agree with the
server on, which the server sends to everyone who joins. Under `[campfires]`: whether every campfire sets your respawn
point in the Aether (`any_campfire_sets_respawn`, off by default). Golems per network and the Dowsing Rod's reach; a value set for these in the common config before they moved there carries
over into a new world's file. Under `[solar]`: lenses per heat level, heat per receiver block, most heat per receiver, steam per heat level,
the field's radius (per block of height and its cap), the sun's angle for full output, the rain and thunder factors,
and how many lenses a receiver checks a tick. Under `[aether_sail]`: each sail's push, whether ships slow near the edge of the loaded world, and the fewest sails in a working sheet.

`config/altered_aether-client.toml`: storm fog, sky flashes, local rain, Overworld weather, particle density, how the effects adapt
to shaderpacks, and for gravitite golems the glow colour, whether it shows through walls (off by default), how long
it lasts, flying items on or off, and fewer particles.

## Shaders

The atmospheric effects are made to work under Iris shaderpacks, and are tested with BSL v10.1.1 (Iris 1.8.14,
Sodium 0.8.13)

## Development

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
  [docs/worldgen-performance.md](docs/worldgen-performance.md).
- `python tools/parity/parity.py` compares the biomes with the World Traveler 2 datapack they replace.

## License

Altered Aether is free software under the GNU General Public License, version 3 or (at your option) any later
version. See [LICENSE](LICENSE).

## Credits

The incoming-lightning warning sound is a royalty-free electricity effect from
[Fesliyan Studios](https://www.fesliyanstudios.com/royalty-free-sound-effects-download/electricity-197).
