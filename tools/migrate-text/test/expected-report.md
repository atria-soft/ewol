# Widget text migration report

- roots: test
- options: dry-run=false
- files scanned: 2 (excluded: 0), files changed: 2
- javac errors while attributing (type resolution may be degraded around them): 0
- REWRITTEN sites: 6

## Counts per rule

| rule | count |
|---|---|
| rename.createLabelButton->create | 2 |
| rename.createLabelButton->create (static import) | 1 |
| rename.label->text | 2 |
| rename.label->text (reference) | 1 |

## REWRITTEN

A rewritten label(s) is now text(s): it keeps the label the button holds (its font, its alignment) instead of putting a new one; check the sites that styled that label.

- `test/t/StaticBar.java:3` rename.createLabelButton->create (static import): `import static org.atriasoft.ewol.widget.Button.createLabelButton;`
- `test/t/StaticBar.java:10` rename.createLabelButton->create: `return createLabelButton("Quit");`
- `test/t/Toolbar.java:9` rename.createLabelButton->create: `private final Button pause = Button.createLabelButton("Pause");`
- `test/t/Toolbar.java:20` rename.label->text: `this.pause.label(this.paused ? "Resume" : "Pause");`
- `test/t/Toolbar.java:22` rename.label->text: `final Button save = Button.create().label(label("Save"));`
- `test/t/Toolbar.java:23` rename.label->text (reference): `final Function<String, Button> labelOf = this.pause::label;`
