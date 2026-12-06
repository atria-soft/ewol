# Task 05: a game HUD over a 3D view

Write the heads-up display of a game, in Java, with the ewol widget framework: a few elements drawn over the view of
the game world, placed in the corners and sized in percent of the window.

## Entry point

The file `src/bench/Task05.java` of your work dir (package `bench`) holds a public class `Task05` with
`public static Window window()`. It builds and returns the main window of the screen (title "HUD", 800 x 600); it
does not show it and does not start the application: the acceptance test shows it in a window without a display.

## What the screen shows

The window is filled by a dark placeholder for the 3D view of the game (a plain dark rectangle: the real view would be
drawn there). Over it, always on top of it and never pushing it:

- **Top left**: the health. A text `HP 100` and, under it, a health bar (full at the start). The bar is about a
  quarter of the width of the window (between 20% and 30% of it) and a few pixels high.
- **Top right**: a minimap placeholder: a framed panel reading `Map`, 20% of the width of the window and 25% of its
  height (give or take 4 points and 5 points).
- **Bottom right**: the ammunition counter, a large text `Ammo 12/12`.

The sizes follow the window: when the window is resized, the bar and the minimap keep their percent.

## What it does

The keys work as soon as the window is shown (nothing needs to be clicked or focused first):

- `f` fires: the ammunition drops by one (`Ammo 11/12`, ...), down to `Ammo 0/12`, never below.
- `r` reloads: `Ammo 12/12`.
- `x` hurts the player by 20 points of health: `HP 80`, `HP 60`... down to `HP 0`, never below. The health bar's
  fill follows the health (full at 100, a fifth at 20...). At 30 or less the bar is drawn in red, above 30 in
  green.

## Names the acceptance test looks for

Give these identifiers to the widgets (every widget can be given an identifier; the test finds the widgets by it):

| Widget | id |
|--------|----|
| the dark view placeholder | `scene` |
| the health bar | `health` |
| the health text | `health-text` |
| the minimap placeholder | `minimap` |
| the ammunition text | `ammo` |

## Done when

`bench/run.sh 5 <your work dir>` prints PASS. The window must also be laid out without anything cut off (the test checks
the layout, and the percent sizes at two window sizes).
