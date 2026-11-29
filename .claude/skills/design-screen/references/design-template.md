# Screen design template

Fill each section. Drop a section only when it truly doesn't apply, and say why in one line.

## Purpose
One sentence: who opens this, from where, to do what. Then the tasks, most frequent first.

## Layout
An element table in GUI pixels, relative to the window's top-left. This is what gets checked and built:

| Element | x | y | w | h | Notes |
|---|---|---|---|---|---|
| Window | 0 | 0 | 176 | 166 | vanilla bevel |
| Title | 8 | 6 | 160 | 9 | names where you are |

Next to it, a rough ASCII sketch for the eye, which need not be to scale. Show the resting state with realistic
content and real-length text, not "Lorem". Add a second sketch when the layout changes: an empty state, a
scrolled list, or a drag in progress.

```
+------------------ 176 ------------------+
| Title names where you are               |
| [search.....................]  [?]      |
| +-------------------------------------+ |
| | [icon] Line one          marks      | |
| |        second line, dimmer          | |
| |        ======-------- bar           | |
| +-------------------------------------+ |
| footer hint · shortcuts        [Undo]   |
+-----------------------------------------+
```

## Elements and states
A table. Each element gets its look and sound in each state it can take. Use the column set that fits the
screen's kind, and drop the columns an element can't reach.

**Collection screens** (lists, grids, search):

| Element | Resting | Hover | Pressed | Selected | Dragged | Disabled / refused | Empty / unloaded / filtered |
|---|---|---|---|---|---|---|---|

Order of strength: resting < hover < selected < dragged.

**Machine and status screens** (fuel, progress, power, outputs):

| Element | Running | Idle (nothing to do) | Starved (input short) | Blocked (output full or missing) | Overloaded / special | Target not loaded |
|---|---|---|---|---|---|---|

Each state says *why* in words, not only through a colour or an animation.

For both kinds, check that no two states share a look.

## Inputs
A table of input → effect → target. Cover:

- left, right and middle click;
- Shift, Ctrl and Alt clicks;
- drag, and release outside the window;
- scroll;
- typing;
- arrow keys;
- E and Esc;
- number keys;
- JEI's R/U.

Name the key mappings, their defaults, and their conflict context. Say what each acts on when nothing is
selected.

## Feedback
What the player sees and hears for hover, press, confirm and refuse. Also say what shows in the world (glows,
particles, sounds) and how quickly it responds. The screen should respond on the next frame. If the server's
answer comes later, the screen says the action is pending.

## Errors and recovery
- The constraints that make wrong actions impossible.
- What can be undone, and how.
- What, if anything, asks for confirmation. Only the irreversible should.
- What each refusal says.

## Memory
What survives closing and reopening the screen: tab, search, scroll and selection. Say where each is kept:
client-only for the session, or saved on the server.

## Accessibility
- No required chords.
- Toggles instead of holds.
- Rebindable keys.
- Colour never the only signal.
- Text readable at GUI scale 1.
- Layout that fits at large GUI scales and with longer translations.

## Palette
List each colour by role. For each, give where it comes from (a `ScreenPalette` role, or a fixed colour) and the
worst contrast across every tint the screen can take. Text needs 4.5:1, and meaningful non-text 3:1.

## Text
List each lang key with its English text: title, hints, tooltips, refusals, the empty state, key names. Include
the JEI info text if the block or item has any. Text is generated through datagen (`./gradlew runData`).

## Server and client
- The menu: what it syncs.
- The payloads, both ways. Bump the protocol version when they change.
- What the server checks for each action.
- What happens when two players have it open, or when the world changes underneath.

## Verification
- **Unit tests** for pure logic and colour maths, such as `ScreenPaletteTest` covering every dye.
- **GameTests** for menu and server behaviour. A FakePlayer can't open a menu, so give the menu a
  `server(...)`-style factory, like `GolemTabletMenu.server`.
- **Tour steps** that screenshot every state and every tint, plus `ok`/`WRONG` log lines for checkable
  behaviour.
- **A review-screen pass** on the screenshots before calling it done.
