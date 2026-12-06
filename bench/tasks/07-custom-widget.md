# Task 07: a custom widget

Write a new kind of widget, a **lamp**, in Java, with the ewol widget framework, and a screen that shows it. The lamp is
a square indicator that the widget draws itself (it is not made of other widgets: it paints its own rectangle), that
reacts to the mouse, and whose colors come from the theme through a key of its own.

## Entry points

Two files of your work dir, in the package `bench`:

- `src/bench/Lamp.java`: the public class `Lamp`, the widget (a public constructor without argument).
- `src/bench/Task07.java`: a public class `Task07` with `public static Window window()`. It builds and returns the main
  window of the screen (title "Lamp", 320 x 240); it does not show it and does not start the application: the
  acceptance test shows it in a window without a display.

## The lamp

A public class `Lamp` with these methods (the test calls them by name):

- `public boolean isOn()`: whether the lamp is on. It starts off.
- `public Lamp onChange(Consumer<Boolean> listener)`: the listener is called with the new state each time the
  **user** turns the lamp on or off (not when the code does).
- `public Color getLampColor()`: the color the lamp is drawn in right now (`Color` of the `org.atriasoft.etk` package);
  see below.

A click of the left mouse button on the lamp turns it on, a second click turns it off, and so on.

The lamp is drawn by the widget itself with the painting tools of the toolkit for custom widgets (the test reads your
source and looks for the name of the painter class used by the guide's examples, `CompositingGC`); it is at least
32 x 32 logical pixels, and a drawn square of its color fills it.

## The look of the lamp comes from the theme

The color is not in the code. The theme holds a **style named `Lamp`** with one key of its own, **`lamp-color`** (a
color), in several states of the widget: its base value is used when the lamp is off and the mouse is elsewhere, the
`hover` state when the mouse is over it, the `checked` state when it is on. The widget asks the theme at the time
it draws and when `getLampColor()` is called, so a style redefined by the application, or another theme, changes the
color at once. The test defines the style (for instance `#444444`, hover `#888888`, checked `#FFCC00`), and a theme
that reports an unknown key or a wrong value fails the test: the key is yours, so say so to the theme.

When the pointer rests on the lamp, `getLampColor()` gives the hover color; when it rests elsewhere it gives the base
color if the lamp is off and the checked color if it is on.

## The screen

A column with the lamp and under it a text line. The line reads `Lamp: off` and `Lamp: on` and follows the lamp (it is
changed by the lamp's listener).

## Names the acceptance test looks for

Give these identifiers to the widgets (every widget can be given an identifier; the test finds the widgets by it):

| Widget | id |
|--------|----|
| the lamp | `lamp` |
| the text line | `state` |

## Done when

`bench/run.sh 7 <your work dir>` prints PASS. The window must also be laid out without anything cut off (the test checks
the layout).
