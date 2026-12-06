# Task 03: dialogs and a toast

Write the screen of a tiny library manager, in Java, with the ewol widget framework.

## Entry point

The file `src/bench/Task03.java` of your work dir (package `bench`) holds a public class `Task03` with
`public static Window window()`. It builds and returns the main window of the screen (title "Library"); it does not
show it and does not start the application: the acceptance test shows it in a window without a display.

## What the screen shows

A line of text with the name of the current map, `valley` at the start, and under it two buttons side by side:
**Rename** and **Delete**.

## What it does

- **Delete** opens a confirmation dialog titled `Delete valley?` (with the current name), with a text
  `This cannot be undone.`, and two buttons: `Delete` (styled as dangerous) and `Cancel`.
  - `Cancel` (or Escape) closes it and changes nothing.
  - `Delete` closes it, the line of text then reads `(deleted)`, both buttons of the screen become disabled, and a
    short notification (a toast) appears, titled `Deleted` with the text `valley is deleted` (with the name that was
    current).
- **Rename** opens a dialog titled `Rename` asking for a name (its field is labelled `New name` and starts with the
  current name), with the buttons `OK` and `Cancel`.
  - A blank name is refused: the dialog stays open and shows the message `Give a name`.
  - `Cancel` closes it and changes nothing.
  - A valid name and `OK` closes it, the line of text shows the new name, and a toast appears, titled `Renamed` with
    the text `valley is now castle` (the old name, then the new one).
  - The dialog can be opened again after that, and starts with the new name.

## Names the acceptance test looks for

Give this identifier to the widget (every widget can be given an identifier; the test finds the widget by it):

| Widget | id |
|--------|----|
| the line of text with the name | `item` |

The buttons, the dialog buttons, the titles, the messages and the toast texts are found by the texts written above.

## Done when

`bench/run.sh 3 <your work dir>` prints PASS. The window and the dialogs must also be laid out without anything cut
off (the test checks the layout).
