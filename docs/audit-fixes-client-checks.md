# audit-fixes: in-game checks before merging to main

Most of the branch is covered by GameTests (233/233 with and without Create + Deep Aether as of dd2a298). This list is
the visual and client-side work that no test can see.

## Essence (14ad5dd, b81e2aa)

- [X] **Capstones:** a matched pair shows an emissive gem and gives off a little light. An unmatched gem plays the dud
      sound when inserted. (Flicker replaced by dimming in audit-feedback; see below.)
- [X] **Jade on a capstone:** says whether there's no partner, a different gem, or a different distance.
- [X] **Flow readout:** Jade on a source shows "now / most Æ/t". Right-clicking a source with a dowsing rod shows the
      same line above the hotbar for about a second (goes through the new `GuiOverlayAccessor` mixin).
- [X] **Shared flow:** several jars near one orb each charge more slowly. A 3×3 large jar with nine rods charges no
      faster than nine single jars.

## Electricity (6e2ea01, eaa0645, 2bf8ccf)

- [X] **Arc packet:** jar arcs still render, and the reach looks right.
- [X] **Squall Generator:** takes one fuel item at a time like a blaze burner and burns continuously. (Fuel is now
      aerclouds; see below.)
- [X] **Large jars:** render correctly from all sides and at every fill level, creative included (2bf8ccf replaced the
      inner-block models with an empty model).
- [X] **Dev client launch:** no "Resource reload failed" toast on the title screen.
- [X] **Rod-fed wheel and generator charging:** predate the audit; never looked at in a client.

## Golems (f0fe853, d831b44, e0fb078, 0aebf2a, dd2a298)

- [x] **Network screen:** the 13 review fixes plus fewer rebuilds and capped packets. Search, picks and glows still work.
- [x] **Tablet screen:** Revert returns the list to the order it had when the screen was opened. Glyphs draw correctly
      (their rendering was rewritten).
- [X] **Pinned chests:** Jade shows "Holds only: X".
- [x] **Create vault:** the glow in the client has never been checked. A resized vault still sorts.
- [x] **Large network:** automated as the GameTest `aLargeNetworkPlansOffTheServerThread`: 30 chests (810 slots) with
      a tablet plan off the server thread, every item stays on the network, the strays go home, and a second sort moves
      nothing. The longest round on the server thread was 4.5 to 6.4 ms (budget 20).

## JEI (f6a0211)

- [x] One Quintessence fill page that displays every container.

## Worldgen (8144ac7, 215eb2b, 468c6fa)

- [x] **Rivers:** fly around with `/altered_aether fly`. Rivers rise in Skyroot Meadows and are about 3× as common.
      They look intended rather than crowded, with no bedless columns.
- [x] **Lagoon life:** only near atolls or rivers.

## Other

- [x] **Ambrosium campfire (cb4d16c):** using a lit one sets the Aether respawn point, and you wake beside it. Breaking
      it or putting it out clears the spawn.
- [ ] **Server config (97b5f8e):** automated as `tools\server-config-check.ps1`. It starts a dedicated dev server,
      joins it with the dev client, edits the world's server config, and waits for the client to log PASS without
      rejoining. Values now resync live (`ServerConfigSync`). **Not run yet:** it needs the dev client closed.

## Before merging (not in-game)

- [x] **Rerun the GameTests** with and without the optional mods: 241/241 both ways on audit-feedback 6de676f (the
      GameTest server defaults to no optional mods; the other run was `-PoptionalMods=all`).
- [x] **Stuck-unload check:** 0 of 6 rounds stalled, slowest 6.5 s, clean shutdown (6de676f).
- [x] **Perf bench:** 37.95 and 39.30 ms/chunk (worker CPU 58.3 and 65.4), fingerprint ec1d2ac971d7db2d both runs; in
      line with 215eb2b's 37.0 to 38.8. Taken with the dev client open.

## Release notes must mention

- Every pin is now strict.
- The Squall Generator takes fuel one item at a time.
- Celezite infusion costs 250 Æ.
- Crop quickening is removed.
- Essence flow is shared between nearby jars.
- Worldgen settings hold until restart.
- Some settings moved to the server config.
- New since the audit: the campfire respawn point, the dowsing rod readout, and more rivers.
- The Squall Generator burns aerclouds, not ambrosium (cold 5 s, blue 40 s, golden 4 min); Deep Aether's chromatic
  aercloud superheats for 80 s, its sterling one for 160 s.
- A Squall Insulator catches a squall at any health.
- Capstones count from 2 blocks out; an unmatched one dims, and one away from any source is decoration.
- The Aerogel Wheel can stand on its side; blocks under it no longer stop it.
- With a golem tablet, the list order decides which chests fill (tidy mode).
- Server config changes reach players without rejoining.

## Audit feedback (branch audit-feedback, a3f584a..6de676f)

Covered by GameTests: capstones at 2 out and dimming only beside a source; aercloud fuel values and no ambrosium;
chromatic vs sterling superheat; catching a full-health squall; a wheel on its side with a block under it, and one
with its axle toward the rods; an empty chest at the top of the tablet list taking a family; the whole-vault glow box,
from the server and from the copy a client is sent. Still to see in a client:

- [ ] **Capstones:** an unmatched gem beside a source is dim (no flicker); a gemmed capstone with no source nearby glows.
- [ ] **Dowsing rod:** steady at full brightness when pointed at a node.
- [ ] **Squall in its bowl:** sinks into the insulator when the generator goes out, rises when it lights.
- [ ] **Arcs:** the same light yellow as the generator's sparks (generator, wheel, capture).
- [ ] **Aerogel Wheel on its side:** model, shaft connections, the speed panel, and the sparks to the rods.
- [ ] **Network screen:** clicking a container's divider makes it glow in a colour of its own; again stops it.
- [ ] **Tablet glyphs:** come and go at half the old pace.
- [ ] **Filter tooltips:** a list filter pin shows its items in a grid (tablet card, network divider, Jade); an
      attribute filter lists its attributes.
- [ ] **Vault glow:** not reproduced. The server and the client's copy of the vault both give the whole-vault box, so
      if only the controller still glows, note the vault's size and which glow (linking, a held pebble, a search pick).
