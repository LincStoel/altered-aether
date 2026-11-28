# UI design reference

Research notes (2026-11-27) on human-centred UI design and game menus, gathered
to review and design this mod's screens (Golem Chest Network, golem tablet, and
whatever comes next). Sources are linked inline; books are listed at the end.

## Foundations

**Don Norman, *The Design of Everyday Things* (rev. 2013).**
- *Affordances and signifiers*: what a thing can do, and what tells you so.
  A slot that accepts items has to look like it does.
- *Mapping*: controls laid out like their effects.
- *Feedback*: every action gets an immediate, noticeable response.
- *Constraints*: make wrong actions impossible rather than warned about.
- *Conceptual model*: the player should be able to form a correct picture of
  how the system works.
- *Gulf of execution* ("how do I do this?") and *gulf of evaluation* ("did it
  work?"): good UI shrinks both.

**ISO 9241-210 (2019)**: design from an explicit understanding of users, tasks
and context; involve users; evaluate and iterate; design the whole
experience. Loop: understand context → specify requirements → design →
evaluate. ISO 9241-110 adds interaction principles: suitability for the task,
self-descriptiveness, conformity with expectations, learnability,
controllability, error tolerance, individualisation.
([NIST](https://www.nist.gov/itl/iad/human-centered-technologies/human-factors-human-centered-design),
[ISO](https://www.iso.org/standard/77520.html))

**Nielsen's 10 heuristics, applied to games**
([NN/g](https://www.nngroup.com/articles/usability-heuristics-applied-video-games/)):

| Heuristic | Game example |
|---|---|
| Visibility of system status | BotW hearts update almost instantly |
| Match the real world | Real weapon names lower cognitive load vs invented ones |
| User control and freedom | A visible "emergency exit" and undo |
| Consistency and standards | Mirror's Edge put jump on LB and drew complaints |
| Error prevention | Confirm only irreversible actions; over-confirming trains click-through |
| Recognition over recall | RDR2 shows horse controls only near a horse |
| Flexibility and efficiency | Expert hotkeys novices never have to see |
| Minimalist design | Show what's needed, reveal more on demand |
| Error recovery | Say what's wrong and how to fix it; disabling an unaffordable option beats erroring after the click |
| Help | Searchable, task-focused |

Pinelle & Wong (CHI 2008) found many of Nielsen's heuristics don't map cleanly
onto games and derived a game-specific set from review data
([paper](https://unpaywall.org/10.1145%2F1357054.1357282)). Players don't want
the *game* easy: usability rules govern the menus around the challenge, not the
challenge.

Also (from prior knowledge, not re-read): Krug's *Don't Make Me Think* (a screen
that needs explaining has failed); Raskin's *The Humane Interface* (no invisible
modes; make habits safe); Shneiderman's 8 Golden Rules (dialogs that close
properly, reduce short-term memory load); Tidwell's *Designing Interfaces*
(pattern catalogue).

## Cognitive laws ([Laws of UX](https://lawsofux.com/index.md))
- **Fitts**: bigger and closer is faster to hit; put frequent actions near the cursor.
- **Hick-Hyman**: decision time grows with choice count; short top level, depth behind it.
- **Miller / chunking**: group things; never make the player carry info between screens.
- **Jakob's Law**: players spend most of their time in *other* games; copy their conventions.
- **Doherty threshold (~400 ms)**: rule of thumb; for menus, acknowledge input on the next frame.

## Game-specific frameworks
- **Celia Hodent, *The Gamer's Brain***: two pillars, *usability* (adapted
  Nielsen) and *engage-ability* (motivation, emotion, flow).
  ([Routledge](https://www.routledge.com/The-Gamers-Brain-How-Neuroscience-and-UX-Can-Impact-Video-Game-Design/Hodent/p/book/9780367638184),
  [IxDF](https://ixdf.org/literature/article/design-for-joy-why-games-break-traditional-ux-rules))
- **Fagerholt & Lorentzon, *Beyond the HUD* (DICE/Chalmers 2009)**: two
  questions, in the story? in the 3D space?, give four kinds of UI: diegetic
  (both), spatial (in space, not story, e.g. chest glows), meta (story, not
  space), non-diegetic (neither, an overlay screen). Theme coherence mattered
  more for immersion than which kind.
  ([thesis](https://publications.lib.chalmers.se/records/fulltext/111921.pdf),
  [GEM2014](https://www.csit.carleton.ca/~rteather/pdfs/GEM2014_poster2.pdf))
- **Steve Swink, *Game Feel***: polish leaves function unchanged and makes it
  convincing; menus count. ([overview](https://en.wikipedia.org/wiki/Game_feel))
- **Destiny, GDC 2016** "Tenacious Design and the Interface of Destiny":
  heavy prototyping; menus as a system you move through.
  ([GDC Vault](https://gdcvault.com/play/1023107/Tenacious-Design-and-The-Interface))
- **Persona 5 / Metaphor (Atlus, GDC 2025)**: the stylish menus were
  "impossible to read at first"; readability had to be fought for under the flair.
  ([PC Gamer](https://www.pcgamer.com/games/rpg/persona-series-director-says-atluss-flashy-menus-are-actually-really-annoying-to-design))
- **Game UI Database** (Edd Coates): 55k+ screenshots and videos of real menus,
  filterable by screen type; best place to see how others solved a screen.
  ([Game Developer](https://gamedeveloper.com/design/game-ui-database-relaunches-with-new-features-video-support-and-over-55-000-screenshots))

## Checklist for a satisfying menu

**Structure**
- Few top-level choices, depth behind them.
- Every screen answers: where am I, what can I do, how do I leave.
- Back/close always work and always mean the same thing.
- Remember last tab, scroll and search across opens.

**Feedback / juice**
- Hover, press, confirm and refuse each get their own response, visual + sound.
- Small pitch variation so repeats don't grate.
- Ease-out entrances, short transitions on change.
- Never let animation block input: juice acknowledges, it doesn't delay.
([Mega Cat](https://megacatstudios.com/blogs/game-development/mega-cat-developer-juice-guide-v1-0-08-23-17),
[GameAnalytics](https://www.gameanalytics.com/blog/squeezing-more-juice-out-of-your-game-design))

**Information**
- Key facts at a glance, detail on demand (tooltip → hold a key for more).
- When an action is impossible, grey it out *and* say why.

**Errors**
- Constraints first, undo second, confirm only the irreversible.

**Experts**
- Shortcuts, search, bulk actions: none required, all findable.

**Inventories**
- Grids are glanceable but collapse under item bloat.
- Sort and filter (type, name, count) keep big collections workable.
- Basics must feel right before crafting and advanced features go on.
([analysis](https://outof.games/news/6699-inventory-systems-in-games-lost-in-the-grid/),
[Cogmind](https://www.moddb.com/games/cogmind/news/inventory-management-revisited))

**Accessibility**
([Xbox XAG 107](https://learn.microsoft.com/en-us/gaming/accessibility/xbox-accessibility-guidelines/107),
[GAG](https://gameaccessibilityguidelines.com/basic/))
- No required chords; toggles instead of long holds.
- Colour never the only signal.
- Readable default text size.
- Rebindable keys.
- Grid menus don't wrap by default.

## For this mod
Jakob's Law dominates: players' habits come from vanilla and JEI. New screens
should honour:
- Item handling: shift-click, drag-split, number-key swap, double-click collect.
- Closing: E and Esc both close.
- JEI: R/U for recipes and uses.
- Tooltips: Shift for more.
- Look: GUI-scale-aware pixel sizes, vanilla bevelled 9-slice panels, vanilla
  click sounds.

Spatial UI (in-world glows on chests) is the strongest pattern for a
world-anchored system like the golems: it answers "did it work?" where the
player is actually looking.

## Reading list
- Don Norman, *The Design of Everyday Things* (2013)
- Steve Krug, *Don't Make Me Think* (3rd ed.)
- Jef Raskin, *The Humane Interface*
- Jenifer Tidwell et al., *Designing Interfaces* (3rd ed.)
- Jon Yablonski, *Laws of UX* (2nd ed.)
- Celia Hodent, *The Gamer's Brain* (2nd ed.)
- Steve Swink, *Game Feel*
- Fagerholt & Lorentzon, *Beyond the HUD* (2009, free PDF)
- Edd Coates, *The Game UI Bible*; gameuidatabase.com
