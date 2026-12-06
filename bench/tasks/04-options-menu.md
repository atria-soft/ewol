# Task 04: a game options menu

Write the options screen of a game, in Java, with the ewol widget framework: UI scale, theme, volume, key bindings.

## Entry point

The file `src/bench/Task04.java` of your work dir (package `bench`) holds a public class `Task04` with
`public static Window window()`. It builds and returns the main window of the screen (title "Options"); it does not
show it and does not start the application: the acceptance test only calls `window()`, then shows the window in a
window without a display. Everything the screen needs to find its files must therefore be set up inside `window()`
(or what it calls). Files of your own (the theme file) go under `resources/` of your work dir, which is on the
classpath of the test.

## What the screen shows

Rows, each with a caption on its left:

1. **UI scale**: a drop-down choice of `100%`, `125%`, `150%`; it starts on `100%`.
2. **Theme**: a drop-down choice of `Light`, `Dark`, `Parchment`; it starts on `Light`.
3. **Volume**: a slider from 0 to 100 in steps of 1, starting at 70, and next to it a text reading `Volume: 70`
   (always the current value).
4. **Key bindings**: four rows, one per action, each a short text field holding the key: `Forward` (starts `W`),
   `Back` (`S`), `Left` (`A`), `Right` (`D`).

Under them a **Reset keys** button, and a summary line of text.

## What it does

- The UI scale choice scales the whole application at once: `150%` makes everything one and a half times larger
  (sizes and fonts), `100%` back to normal.
- The theme choice switches the look of the whole application at once. `Light` and `Dark` are the two stock themes.
  `Parchment` is a custom theme of your own, written as a theme file: it is the light theme with two colors changed:
  the surface color (the background of windows and panels) is `#F3E5C0` and the primary color is `#8B4513`.
- Moving the slider updates the `Volume: NN` text and the summary.
- Editing a key field updates the summary. **Reset keys** puts W, S, A, D back in the four fields (and the summary
  follows).
- The summary line always reads, with the current values, exactly:
  `Scale 100% | Theme Light | Volume 70 | Keys W S A D`
  (the scale and theme as written in the choices, the keys in the order Forward, Back, Left, Right, separated by one
  space). It is correct at the start and after every change above.

## Names the acceptance test looks for

Give these identifiers to the widgets (every widget can be given an identifier; the test finds the widgets by it):

| Widget | id |
|--------|----|
| the UI scale choice | `scale` |
| the theme choice | `theme` |
| the volume slider | `volume` |
| the text next to the slider | `volume-text` |
| the key fields | `key-forward`, `key-back`, `key-left`, `key-right` |
| the summary line | `summary` |

The button reads `Reset keys`.

## Done when

`bench/run.sh 4 <your work dir>` prints PASS. The window must also be laid out without anything cut off, at the
three scales (the test checks the layout).
