# Task 06: an editor shell

Write the shell of a small file editor, in Java, with the ewol widget framework: a menu bar, a toolbar, keyboard
shortcuts, a tree of files on the left and the editing area on the right.

## Entry point

The file `src/bench/Task06.java` of your work dir (package `bench`) holds a public class `Task06` with
`public static Window window()`. It builds and returns the main window of the screen (title "Editor", 900 x 600); it
does not show it and does not start the application: the acceptance test shows it in a window without a display.

## What the screen shows

From top to bottom:

1. A **menu bar** with two menus: `File` (items `New` with the shortcut Ctrl+N, and `Save` with Ctrl+S) and `Help`
   (one item, `About`, which does nothing).
2. A **toolbar**: two buttons side by side, `New` and `Save`.
3. The **work area**, split in two panes by a bar the user can drag. On the left (about a quarter of the width of
   the window, between 15% and 35%) a tree of the project's files, on the right the editing area:
   - the tree has the folder `src` (holding `Main.java` and `Util.java`) and the folder `doc` (holding `readme.md`),
     both folders open at the start; the top node of the tree is not shown;
   - the editing area is a line of text with the name of the file being edited (`No file` at the start) and under it
     a text field with its content (empty at the start).
4. A **status line** at the bottom, `Ready` at the start.

## What it does

- Choosing a file in the tree (a click on its name) shows its name in the editing area and its content in the text
  field. The content of a file that was never edited is `contents of NAME` (`contents of Main.java`).
- The text of each file is kept while the user goes from one file to another: edit `Main.java`, choose `Util.java`,
  come back to `Main.java`, and the edited text is there.
- The status line says, for the file being edited: `Modified` when its text differs from the saved one, `Saved NAME`
  just after it was saved (`Saved Main.java`), `Ready` otherwise (at the start, after choosing a file that has no
  unsaved change, after a new file is created). When the user switches file, it shows the state of the new file.
- **Save** (Ctrl+S from anywhere in the window, even while the text field has the focus; the item of the File menu;
  the toolbar button) saves the file being edited. The `Save` button of the toolbar is disabled while there is nothing
  to save (no file chosen, or no unsaved change) and enabled while there is. Saving a file without a change does
  nothing.
- **New** (Ctrl+N; the item of the File menu; the toolbar button) adds a file named `untitled.txt` at the end of the top
  node of the tree (`untitled-2.txt`, `untitled-3.txt` if that name exists), chooses it, with an empty text; the status
  reads `Ready`. Editing it makes it `Modified` like any other.

## Names the acceptance test looks for

Give these identifiers to the widgets (every widget can be given an identifier; the test finds the widgets by it):

| Widget | id |
|--------|----|
| the tree of files | `tree` |
| the name of the edited file | `title` |
| the text field of the content | `editor` |
| the status line | `status` |

The menus, the menu items and the toolbar buttons are found by their texts as written above.

## Done when

`bench/run.sh 6 <your work dir>` prints PASS. The window must also be laid out without anything cut off (the test
checks the layout).
