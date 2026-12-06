# Task 02: a filtered list with a detail pane

Write the screen of a small contact book, in Java, with the ewol widget framework.

## Entry point

The file `src/bench/Task02.java` of your work dir (package `bench`) holds a public class `Task02` with
`public static Window window()`. It builds and returns the main window of the screen (title "Contacts"); it does not
show it and does not start the application: the acceptance test shows it in a window without a display.

## The data

Hard-code these eight contacts, in this order (name, e-mail, city):

| Name | E-mail | City |
|------|--------|------|
| Alice Martin | alice@example.com | Paris |
| Bob Durand | bob@example.com | Lyon |
| Carla Rossi | carla@example.com | Rome |
| David Weber | david@example.com | Berlin |
| Emma Bernard | emma@example.com | Lyon |
| Franz Keller | franz@example.com | Hamburg |
| Alicia Keys | alicia@example.com | New York |
| Gina Lopez | gina@example.com | Madrid |

## What the screen shows

- On the left: a search field (placeholder `Search`) above a scrolling list of the contacts. A row of the list reads
  the name of the contact (the name must be part of the text of the row).
- On the right: a detail pane of three lines of text: the name, the e-mail and the city of the selected contact.
- Nothing is selected at the start: the name line reads `Select a contact`, the other two lines are empty.

## What it does

- Selecting a row (click) shows that contact in the detail pane: its name, e-mail and city, each alone on its line
  (just the value, no caption).
- Typing in the search field filters the list at each keystroke: it keeps the contacts whose name contains the text,
  whatever the case (`ali` and `ALI` both keep Alice Martin and Alicia Keys). An empty search shows the eight contacts.
- When no contact matches, the list shows the placeholder `No contact matches`.
- When the filter removes the selected contact from the list, the detail pane goes back to the state of the start
  (`Select a contact`, two empty lines). When it stays in the list, it stays shown.

## Names the acceptance test looks for

Give these identifiers to the widgets (every widget can be given an identifier; the test finds the widgets by it):

| Widget | id |
|--------|----|
| the search field | `search` |
| the list | `contacts` |
| the name line of the detail pane | `detail-name` |
| the e-mail line | `detail-email` |
| the city line | `detail-city` |

## Done when

`bench/run.sh 2 <your work dir>` prints PASS. The window must also be laid out without anything cut off
(the test checks the layout).
