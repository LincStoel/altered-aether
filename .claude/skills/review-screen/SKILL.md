---
name: review-screen
description: Review an existing GUI screen in this mod (a Screen or AbstractContainerScreen such as the Golem Chest Network screen, the golem tablet or the aerwhale inventory) for how it works and how it looks, against docs/ui-design-reference.md. Use whenever the user asks to review, critique, audit or "look over" a screen, menu, GUI or UI, asks whether it is readable, clear or satisfying, asks for a usability, interaction or visual review, or asks about contrast or colours on a screen, even if they don't say "review". Produces numbered findings for the user to choose from, not code.
---

# Review a screen

Find what makes a screen hard to use or hard to read, with evidence, and hand the user a short list of findings to
choose from. A review is judgement backed by proof: every finding says what the player experiences, how you know,
and what would fix it.

Don't change code during a review. The user picks which findings to act on; fixing comes after, usually through
plan mode.

## 1. Load the yardstick

Read `docs/ui-design-reference.md` in full. It holds the principles (Norman, Nielsen applied to games, the laws of
UX), the checklist for a satisfying menu, and the vanilla/JEI conventions players bring to this mod. If the file
isn't in this checkout, read it with `git show main:docs/ui-design-reference.md`.

Cite the principle a finding breaks by name ("feedback", "recognition over recall", "Jakob's Law"): it tells the
user why the finding matters, not just that you dislike something.

## 2. Learn the screen, and what just changed

Read everything that shapes what the player meets:

- the Screen class, with its render, mouse and key handlers;
- its menu and the payloads between client and server (the server is the authority);
- key mappings and their conflict context;
- lang strings (datagen providers in `data/`, output in `src/generated/`), including tooltips and JEI info text;
- the screen's palette or style (golem screens: `GolemNetworkScreen.Style` and `ScreenPalette`).

Read the design memory note for the screen and for any sibling screen that shares its style. They tell you:

- **What was decided on purpose.** Respect it.
- **What the user declined.** Don't list it again as a finding. Mention it in "checked and fine" if it still
  shows.
- **What the sibling screen already fixed.** Check this screen for each one. Consistency findings are cheap and
  real.

If the user mentions a recent change, or the screen's files changed lately, read `git log` and the diff first. A
shared style or palette role can mean something different on each screen that uses it. For example, a role meant
as a flat card face may instead be multiplied into a sprite. Check each shared role against how this screen
actually draws it.

Then write down, for yourself:

- The player's tasks: the 3–6 things people open this screen to do.
- The states each element can be in: empty, full, hover, pressed, selected, dragged, disabled, refused, unloaded,
  filtered out.
- Every input path: left, right and middle click, Shift, Ctrl and Alt clicks, drag, scroll, typing, arrow keys,
  E and Esc, number keys, JEI's R/U.

## 3. Interaction review

Walk each task as a player would. At every step, ask Norman's two questions: how do I do this, and did it work?

**First, and most productive: repeat each input without moving the mouse.** What happens on the second click or
press? If the first one changes the layout (a row appears, the window re-centres, the list reorders), the second
one hits something else. Two real bugs in this mod were found this way:

- the golem tablet's arrow keys undid themselves;
- the network screen's grid moved down when the pick bar appeared.

Then trace the other sequences, since bugs hide between handlers:

- **Stable targets.** Do actions act on something the player chose (a selection), or on whatever is under the
  cursor right now?
- **Filtered views.** With a search on, do keys, drags and bulk actions respect what's visible? Does the list go
  back to the top when the filter changes, so the best matches aren't scrolled out of view?
- **Leaving mid-action.** Release a drag outside the window, press Esc during a drag, close while a request is in
  flight, reopen.
- **Typing.** Does E or a hotkey fire while the player types in a search box? Does typing anywhere start a search,
  as the creative inventory's does?
- **Two players, or a world that changes while the screen is open.** Does the screen follow the server, for
  example a re-dye, an unload or a removed block?
- **Refusals.** Every action that can fail should look and sound refused *and* say why.
- **Discoverability.** Is each action and shortcut findable on the screen, or only in a tooltip nobody hovers or
  a JEI page?
- **Recovery.** Is there undo, or a way back, for anything the player could regret?
- **Memory.** Do the last tab, search and scroll survive a reopen?

Check the mod-wide conventions in the reference's "For this mod" section: vanilla item handling, E and Esc,
JEI keys, Shift for more, vanilla sounds and bevels.

## 4. Looks review

Judge pixels, not code. See `references/seeing-the-screen.md` for where screenshots come from, how to simulate a
tinted screen in every dye, how to run a tour safely, and how to measure.

- **Contrast.** Measure, don't eyeball. Text needs 4.5:1, and anything else that carries meaning (bars, icons,
  outlines) needs 3:1. Measure on every theme the screen can take: a golem screen comes in all 16 dyes, and a
  colour that works on magenta can fail on yellow. `python tools/ui/contrast.py sweep` does a whole dye sweep in
  one line. Report the worst case and how many themes fail.
- **Contrast is about lightness, not hue.** The ratio ignores hue. A red flash or a pick frame in a different hue
  can read clearly and still score 1.1:1. Don't flag a hue signal on its ratio alone. Ask whether it would still
  read in greyscale, or for a colour-blind player, and flag it if not.
- **Hierarchy of states.** Dragged reads stronger than selected, which reads stronger than hover, which reads
  stronger than resting. Each state must look different from the others.
- **One look, one meaning.** If dimming means "filtered out" and also "chain follower", the player can't tell them
  apart.
- **Colour is never the only signal.** A shape, icon, text or position should also carry it. Toggle buttons whose
  on and off differ only in colour are a common case.
- **Text and icons.** Legible at GUI scale 1: fractional text scales such as 0.75 draw uneven glyphs. Icons
  distinct from each other, and not clashing with other symbols on the screen.
- **Layout.** Margins on the pixel grid, text that fits (or truncates with an ellipsis) at every GUI scale and in
  longer languages, a scrollbar only when something scrolls.
- **Orientation.** Does the title say where the player is? Does an empty state teach the next step?

## 5. Report

Lead with the two or three findings that matter most, one line each. Then give numbered findings so the user can
answer by number. Keep the numbers stable when you discuss them later.

Give each finding a bold one-line title, then about four lines:

- **What the player experiences**, in plain words.
- **Evidence:** a code location (`path:line`), a measured ratio with its worst theme, or a screenshot path. Say
  when the evidence is a simulation rather than a capture.
- **Why it matters:** the principle it breaks.
- **A suggested fix.** Offer two options, (a) and (b), only when the trade-off is real.

Group the findings under **Bugs** (wrong behaviour), **Interaction** and **Looks**, worst first within each
group. Then add a short **Checked and fine** list, so the user knows what was covered.

End with **Not yet checked**: anything you couldn't verify, such as a state no screenshot shows, a theme you
didn't measure, or behaviour only a live client would reveal. Say how each could be checked, for example a tour
step to add or an `ok`/`WRONG` log line. The user often asks you to go and check these next, so make each one
concrete enough to act on.

Then ask which findings to take forward with AskUserQuestion. It allows 4 questions of up to 4 options each, so:

- Ask one multi-select question per group (Bugs, Interaction, Looks).
- Bundle related findings into one option where needed ("11 + 12: search hint and icons readable on every dye").
- Use the fourth question for the most important (a)/(b) fix choice, and ask the other choices in a second round,
  only for the findings the user picked.

Don't start fixing until the user answers.

## When the user asks for a plan or a fix

After the user picks, the work usually goes through plan mode:

- Fold each chosen finding into concrete steps, with the files it touches.
- Plan a verification for each: a unit test for colour maths (`ScreenPaletteTest` covers every dye), GameTests
  for menu and server logic, and tour steps that screenshot each changed state on every theme.
- Re-run the looks checks on the result before reporting it done.
