# New components (2026-12-06)

After the AI pass (`2026-12-05-ai-efficiency-and-game-themes.md`): the widgets an application or a game still builds by
hand. The guide's "Not there yet" lists tabs; the bench found no multi-line text area; the game needs key bindings.

## Rules for each component

- One lot = one or two related widgets, done by a fresh agent, then reviewed (`code-review high`), fixed, committed.
- Built on what is there (`AbstractBox`, `Stack`, `RadioGroup`, `CompositingDrawing`...), styled by the theme only:
  its keys declared in `ThemeKeys`, a style in the light and dark stock themes, and in the game packs when it shows.
- Fluent factories and setters like the other widgets (`create()`, `gen-fluent.py`), `onX` events that fire on the
  user's action only (the rule of lot 3: a setter called from code never fires), `getText`/`setText` for a text.
- Keyboard: a tab stop when it takes input; arrows and Enter/Space as the platform does.
- Tests: behaviour through `HeadlessUi`; a guide example (`src/test/guide`, tested); a REFERENCE entry (generated);
  a Showcase page or a section of one (`samples/`); THEMES.md keys (generated).
- The guide's "Not there yet" loses the line the widget answers.

## Lots, in order

| Lot | Widgets | Why |
|-----|---------|-----|
| C1 | `TabView` (a tab bar over pages), `Carousel` (pages that slide, dots, arrows, optional auto-play: the slideshow) | Both show one page among many; tabs are the most asked missing widget |
| C2 | `Switch` (an on/off toggle), `KeyField` (captures a key or a chord, for key bindings) | Settings screens of the game (bench task 04 built key fields by hand) |
| C3 | `TextArea` (multi-line text: wrap, scroll, selection, line navigation) | Editors (bench task 06 found none) |
| C4 | `Spinner` (busy indicator), `Badge`/`Chip` (a small count or a removable tag), `Rating` (stars) | Small, common, shown by games and tools |
| C5 | `Accordion` (sections, one open at a time), `Breadcrumb`, `Pagination`, `Stepper` (steps of a wizard) | Navigation in tools and editors |
| C6 | `Table` (a flat list with sortable, resizable columns, on the `TreeView` columns), `Toolbar`, `StatusBar` | Editors (eMapFactory) |
| C7 | `DatePicker`, `RadialMenu` (a ring of choices around the pointer, for a game) | Less common; last |

A lot is skipped, with a line here, if the code shows the widget is already there under another name.

## Decisions

| Subject | Decision |
|---------|----------|
| | |
