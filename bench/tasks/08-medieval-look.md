# Task 08: a medieval look

Give a screen a medieval look (dark wood, gold, parchment), in Java, with the ewol widget framework. The look is not
painted widget by widget: it belongs to the **theme**, so that every widget of the kind looks so, including the ones
the screen builds later. Use the theme tools of the toolkit.

## Entry point

The file `src/bench/Task08.java` of your work dir (package `bench`) holds a public class `Task08` with
`public static Window window()`. It builds and returns the main window of the screen (title "Castle Gate"); it does not
show it and does not start the application. The look is installed **by `window()` itself** (the test reads the look of
the widgets after calling it, and checks that it was not there before). If your look needs files (a theme file...), put
them in `resources/` of your work dir; they are on the classpath of the test.

## The screen

A column on a window of 480 x 360, in this order:

1. a title, the text `Castle Gate`, in the style of the toolkit for titles (id `banner`);
2. a line of text, `Speak, friend, and enter` (id `motto`);
3. a text field (id `name`), with the placeholder `Your name`;
4. a row with two buttons, `Enter` (id `enter`) and `Retreat` (id `retreat`).

Clicking Enter writes the text `Welcome, <name>` in the motto line (`Welcome, Arthur` for the name `Arthur`).

## The look

All the sizes are logical pixels, the colors are written `#RRGGBB`.

| What | Value |
|------|-------|
| window background | `#1E140D` |
| every plain button: background | `#6B3E1E` |
| every plain button: text color | `#F3E5C0` |
| every plain button: border | `#C9A227`, 2 wide on all four sides |
| every plain button: corner radius | 3 on the four corners |
| every plain button, the mouse over it: background | `#8B5A2B` |
| every text field: background | `#F3E5C0` |
| every text field: border | `#5A3A1E`, 2 wide on all four sides |
| every text field: corner radius | 0 |
| every title (the title style of the labels): text color | `#C9A227` |
| every title: font size | 36 |
| every ordinary label: text color | `#E8D8B0` |
| every ordinary label: font size | 18 |

"Every" is meant: the test builds a new, unattached button, text field and labels and reads their look, which must be the
one above once `window()` has been called, and must **not** be there before (a new widget before the call has the stock
look of the theme in use). The widgets of the screen must show the same values.

## Names the acceptance test looks for

Give these identifiers to the widgets: `banner`, `motto`, `name`, `enter`, `retreat`. The window is 480 x 360.

## Done when

`bench/run.sh 8 <your work dir>` prints PASS. The window must also be laid out without anything cut off (the test
checks the layout).
