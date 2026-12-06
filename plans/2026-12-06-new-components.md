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
| C1 pages | `TabView` and `Carousel` share an internal `PageStack`: hidden pages are invisible (not drawn, no focus, no tab stop); the view keeps the size of its largest page, so switching never moves the layout |
| C1 too many tabs | The tab strip scrolls sideways (ScrollView, no bar; Shift+wheel), the chosen tab is scrolled into view; no menu of hidden tabs |
| C1 tab bar | Top by default, `tabsAtBottom(true)` with `.bottom` style variants (`TabView.bar.bottom`, `TabView.tab.bottom`); left placement not done |
| C1 tabs | Disabled tabs supported (skipped by the keys); icon tabs and closable tabs not done (left for a later lot) |
| C1 keys | The bar is one tab stop; Left/Right/Home/End on it (no wrap); Ctrl+Tab / Ctrl+Shift+Tab anywhere inside, wrapping, the innermost TabView first; a focus left in a page that goes (by the user or the code, removed too) moves to the tab of the page shown, the carousel for a Carousel (`PageStack`), else is released |
| C1 slide frames | A slide lays its pages out once, then each frame only moves the two page trees (`Widget.shiftTree`, no layout) |
| C1 animation keys | `open-animation`/`close-animation` refuse `slide`; `slide-animation` takes `slide` alone (or `none`): a theme problem otherwise |
| C1 events | `onChange` only for a user action (click, key, arrow, dot); `setSelectedIndex`/`select`, `next`/`previous` and auto-play never emit |
| C1 carousel | Auto-play loops even without `wrap`, pauses while hovered or the focus is inside (a page, or the carousel from the keyboard; not the focus of a click on an arrow or a dot), is restarted by a user action; one slide or none: no arrows, no dots; arrows toward nothing are disabled |
| C1 animation | Theme key `slide-animation` (word `slide`, or `none`); none when animations are off; `setSelectedIndex` jumps, user actions and `next`/`previous` slide |
| C1 swipe | No drag/swipe (not cheap with the absolute layout; arrows, dots and keys cover it) |
| C1 Row | In a `Row`, a TabView needs `grow()` to take the width (its strip is a ScrollView, min 100 px) |
