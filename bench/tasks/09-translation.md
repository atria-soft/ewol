# Task 09: a screen in English and French

Write a small screen that exists in English and in French, in Java, with the ewol widget framework, and that
changes its language **while it is shown**, when the user picks the other one. The texts come from translation files,
not from the code.

## Entry point

The file `src/bench/Task09.java` of your work dir (package `bench`) holds a public class `Task09` with
`public static Window window()`. It builds and returns the main window (title "Tavern", 460 x 320); it does not show it and
does not start the application: the test shows it. The translation files go in `resources/` of your work dir, which
is on the classpath of the test. The test starts the screen in English, then drives it as a user does (clicks, typing, the
language choice).

## The screen

A column, in this order:

1. a title (id `title`);
2. a greeting (id `greeting`) that shows the name typed in the field below;
3. a text field for the name (id `name`), which starts with the text `Traveler`, and has a placeholder;
4. a row: a button (id `add`) that adds one item, a button (id `clear`) that empties the list;
5. a line (id `count`) with the number of items, starting at 0;
6. a drop-down choice of the language (id `language`) with the entries `English` and `Français` (these two names are
   written the same in both languages), starting on the language the screen was built in.

The greeting follows the field at each edit. `Add` increases the count by one. `Clear` asks for a confirmation with a
dialog (the standard confirm dialog of the toolkit, whose Cancel and OK buttons are the toolkit's own texts) and, when
confirmed, sets the count back to 0.

Picking a language in the choice switches **at once** the texts of the whole screen, the ones on screen and the
ones of the dialogs opened afterwards, and keeps the state (the typed name, the count). No restart, no rebuilt
window.

## The texts

| Where | English | French |
|-------|---------|--------|
| title | `Welcome to the tavern` | `Bienvenue à la taverne` |
| greeting (name Arthur) | `Hello, Arthur!` | `Bonjour, Arthur !` |
| the name field, empty, its placeholder | `Your name` | `Votre nom` |
| button add | `Add an item` | `Ajouter un objet` |
| button clear | `Clear` | `Vider` |
| count, 0 | `0 items` | `0 objet` |
| count, 1 | `1 item` | `1 objet` |
| count, 3 | `3 items` | `3 objets` |
| title of the confirm dialog | `Clear the list?` | `Vider la liste ?` |
| message of the confirm dialog | `The 3 items will be lost.` (the number is the count) | `Les 3 objets seront perdus.` |

(French uses the singular for 0 and 1, English for 1 only: the toolkit has a way to write counts.)

## Done when

`bench/run.sh 9 <your work dir>` prints PASS. The window must also be laid out without anything cut off, in French
too (the test checks the layout in both languages).
