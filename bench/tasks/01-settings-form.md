# Task 01: a settings form

Write the screen of a small settings window, in Java, with the ewol widget framework.

## Entry point

The file `src/bench/Task01.java` of your work dir (package `bench`) holds a public class `Task01` with
`public static Window window()`. It builds and returns the main window of the screen (title "Settings"); it does not show
it and does not start the application: the acceptance test shows it in a window without a display.

## What the screen shows

A form of four rows, each with a caption on its left:

1. **Username**: a text field.
2. **E-mail**: a text field.
3. **Language**: a drop-down choice of three entries: `English`, `French`, `German`. It starts on `English`.
4. A check box captioned `Notifications`, unchecked at the start.

Under the form, a **Save** button on the right, and under it a status line (empty at the start).

## What it does

- Validation, live, at each edit of a field:
  - The username is valid with 3 characters or more. A non-empty username shorter than that shows the message
    `At least 3 characters` under the username field (in the form, under its row, not on the same line).
  - The e-mail is valid when it has the shape `something@something` (one `@`, text on both sides, no space). A
    non-empty e-mail that is not valid shows `Enter a valid e-mail address` under the e-mail field.
  - An empty field shows no message (it is just not valid yet). The message disappears as soon as the value is valid.
- The Save button is disabled until both fields are valid; it becomes disabled again when one becomes invalid.
- A click on Save writes in the status line, in one line, exactly this text (here for the values alice,
  alice@example.com, French, check box checked):
  `Saved: alice, alice@example.com, French, notifications on`
  (`notifications off` when the box is unchecked).

## Names the acceptance test looks for

Give these identifiers to the widgets (every widget can be given an identifier; the test finds the widgets by it):

| Widget | id |
|--------|----|
| the username field | `username` |
| the e-mail field | `email` |
| the language choice | `language` |
| the status line | `status` |

The test finds the other widgets by their text: the button reads `Save`, the check box reads `Notifications`, the
messages read exactly as written above.

## Done when

`bench/run.sh 1 <your work dir>` prints PASS. The window must also be laid out without anything cut off
(the test checks the layout).
