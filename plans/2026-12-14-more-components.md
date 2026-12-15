# More components (2026-12-14)

After `2026-12-06-new-components.md` (C1-C7, U1-U18, G, T1, T2, blur: all done) and the showcase site
(`2026-12-09-showcase-site.md`: done, not yet published). The user asked (2026-12-14) to go on with components until
told to stop, and asked first for a map of tiles in the way of OpenStreetMap, "for fun", with the choice of the
backend the tiles come from.

## Rules for each lot

The rules of `2026-12-06-new-components.md` ("Rules for each component") hold: built on what is there, styled by the
theme only (keys in `ThemeKeys`, light/dark stock themes, the medieval pack when it shows), fluent API, `onX` on the
user's action only, a tab stop when it takes input, `HeadlessUi` tests, a guide example, REFERENCE and THEMES
regenerated, a Showcase page or section and a gallery entry (with a scenario when movement is the point).

How the lots run (2026-12-14):
- One lot at a time: one Java build or test suite at a time on the machine (global rule), so no two lots in parallel.
- Each lot on its own branch `mN` in the worktree `jatria_soft/.worktrees/ewol-mN`, made from `develop`.
- A fresh agent builds it; a second agent reviews the diff (fresh eyes); the first one fixes; then the branch is
  rebased on `develop`, merged fast-forward, pushed.
- Heavy or specialised widgets go in a package of their own that nothing else in ewol imports (as `widget.chart`,
  `widget.media`, `widget.code`), waiting for the module split to be discussed.

## Lots, in order

| Lot | Widgets | Why |
|-----|---------|-----|
| M1 | `MapView` (slippy map of tiles, package `widget.map`), the backends of tiles | Asked by the user (2026-12-14) |
| M2 | `CommandPalette` (Ctrl+K, fuzzy search of commands), `Console` (game console: log, input, history, completion) | Tools and games |
| F | The user's notes on the Showcase (2026-12-15): cursors, calendars, code, charts, media, radio buttons (section F) | Asked by the user |
| M3 | `PropertyGrid` (an inspector: typed rows by section) | The editors (eMapFactory, ege labs) |
| M4 | `TabView` left placement, icon tabs, closable tabs (left by C1); `Table` cell editing (left by C6) | Leftovers |
| M5 | `TagsInput` (free tags as chips), `Timeline` (events on a line), `Tour` (onboarding steps pointing at widgets) | Common in applications |

Not planned: the gamepad of `RadialMenu` (C7) needs gale to read gamepads first; the QR code waits for the module
decision (zxing).

## M1 — MapView

Decisions (2026-12-14, by Claude, open to the user's change):

| Question | Decision |
|---|---|
| Package | `org.atriasoft.ewol.widget.map`; nothing else in ewol imports it |
| Projection | Web Mercator (EPSG:3857), the XYZ scheme of OSM (`z/x/y`, y down), tiles of 256 px (a source may say 512), zoom 0 to the source's max; fractional zoom while animating, tiles scaled. Changed at the build (2026-12-14): no horizontal wrap of the world, the center is clamped to it (simpler; a wrap can come later); the zoom accessors are `getMapZoom`/`setMapZoom`, because `Widget` already owns `getZoom`/`setZoom` (the widget zoom); the default source is `debug()`, so a map nobody configured never reaches the network |
| Backends | A `TileSource` value: id, name, URL template (`{z}` `{x}` `{y}` `{s}` subdomain, `{r}` retina suffix), subdomains, min/max zoom, tile size, attribution text (mandatory, shown on the map). Built in (`TileSources`): OpenStreetMap standard, OSM Humanitarian, OpenTopoMap, CARTO light (Positron) and dark (Dark Matter), Esri World Imagery (satellite); offline: `debug()` (procedural: grid, the `z/x/y` written, colours from the theme: tests, gallery, site) and `folder(Path)` (`z/x/y.png` on disk). Custom: `TileSource.xyz(...)` |
| Theme | Optionally `TileSources.followTheme(light, dark)`: the dark source when the theme is dark; a theme key `tile-tint` (colour multiplied over the tiles, none by default; parchment in the medieval pack) |
| Network | `java.net.http.HttpClient` off the UI thread, at most 2 requests at once per host (OSM tile policy), a `User-Agent` configurable, default `ewol-mapview/<ewol version>`, no personal data; only the tiles in view plus one ring; a tile that leaves the view is cancelled; 404 = empty tile; an error = tile drawn as failed, retried with backoff; `offline(true)` reads the caches only |
| Cache | Memory LRU of decoded tiles (count bounded), disk cache under `$XDG_CACHE_HOME/ewol/tiles/<source id>/z/x/y.png` (`~/.cache` by default, settable, off with `diskCache(null)`), kept 7 days (or the server's `max-age` when it gives one) |
| Drawing | Tiles as textures through ewol's image path; while a tile loads, its parent scaled (or its children when zooming out); no blank flash |
| Interaction | Drag pans (inertia when animations are on), wheel zooms around the pointer, double-click zooms in, arrows pan, `+`/`-` zoom, keys only when focused (one tab stop); zoom buttons and a metric scale bar on the map; the attribution always shown, bottom right |
| Layers | Markers (a point, an icon or a dot, a label, a click event) and polylines (a list of points, a colour, a width), drawn over the tiles |
| Events | `onViewChange(center, zoom)` and `onMapClick(GeoPoint)` on the user's action only; `onMarkerClick(marker)` |
| Showcase | Page `map`: a select of every backend, a few places, markers and a track; gallery entry on the `debug()` source (no network for the site and the tests) with a scenario (drag, zoom) |
| Tests | Mercator maths and tile ranges; the loader against a local `HttpServer` (the User-Agent sent, 2 at once at most, 404, a cache hit asks nothing, offline); LRU; drag and wheel through `HeadlessUi`; the attribution is drawn. No test reaches the internet |

## M2 — CommandPalette and Console

Decisions (2026-12-15, by Claude, open to the user's change). Two agents one after the other on the branch `m2`: the
palette first, then the console; one review of the whole lot.

| Question | Decision |
|---|---|
| Packages | `org.atriasoft.ewol.widget.command` (`Command`, `CommandPalette`) and `org.atriasoft.ewol.widget.console` (`Console` and its values); nothing else in ewol imports them. The fuzzy scorer `FuzzyMatch` goes in `widget.meta` beside `SearchMatch` (a `Select` may use it later) |
| Command | A value built fluently: id, title (the text the user reads, given translated by the application), category (shown before the title: "File: Open"), keywords (searched, not shown), icon (optional), shortcut (keys as `Window.shortcut` takes them, shown by `ShortcutBadge`; `palette.bindShortcuts(window)` registers them all), `enabled` (a `BooleanSupplier`: a disabled command is not listed), and either an action (`Runnable`) or choices (`Supplier<List<Command>>`: picking it opens a second step that lists them, the command shown as a breadcrumb; Backspace on an empty query goes back) |
| Opening | `CommandPalette.install(window)` binds Ctrl+K (the keys settable); `open()`, `close()`, `isOpen()`; an overlay at the top centre, its width from the theme (a fraction of the window, a maximum), its height from its rows (theme: the most rows shown, then it scrolls); the focus goes back to the widget that had it |
| Search | Folded (case and accents, `SearchMatch.fold`) subsequence match, scored: prefix, then start of a word, then consecutive letters, then scattered; the title counts more than the category and the keywords; ties by recency, then title. The matched letters drawn in bold or the accent colour (theme). Empty query: the recent commands first (the last 5, kept in memory, `recent()` read and set so that an application can keep them), then all by category and title |
| Keys and mouse | Up/Down (wrapping), PageUp/PageDown in the list; Enter runs; Escape closes; the pointer highlights a row, a click runs it. A command runs after the palette closed (a command that opens a dialog gets the focus) |
| Events | `onRun(Consumer<Command>)` after a command ran (user's action only) |
| Palette as built (2026-12-15) | `CommandPalette` is a `Popup` (its list a package-private `CommandList`), event `RUN`; score: title 3, "Category: Title" 2, keyword 1; the choices step shows a breadcrumb "Back: A > B"; the medieval pack needs no override. Showcase: "Go to <page>", "Change theme", "Change language" (the last two with choices); gallery entry `commandpalette` in the DIALOGS family |
| Console as built (2026-12-15) | `Console` is a final `Box` (style `Console`) over a package-private `ConsoleLog` (a `ScrollableWidget`, owner's style, only visible rows drawn) and an input row (`ConsolePrompt` label, `ConsoleInput` field); the drop-down is a package-private `ConsoleDropDown` popup that slides by animating its top window margin (180 ms, instant when animations are off), height `drop-down-height` (33 %). Changed from plan: the toggle key opens the drop-down only when no text field has the focus, because plain-key shortcuts of the window are silent over a focused field (once open, the Console's own `onEventEntry` closes it, key never typed). Lines go through one queue drained on the UI thread (`Ewol.runLater`), also from the UI thread, so the order is kept. The theme parser trims a value: `promptText()` adds the space back. INPUT lines are drawn with the prompt prefix; long lines wrap on the width (2-column continuation indent, `wrap(false)` clips). Keys: `<level>-color`, `input-color`, `prompt-color`, `prompt`, `new-color`, `new-text-color`, `log-padding`, `drop-down-height`; `ConsoleDropDown` has no open/close animation keys. Unknown command prints an error unless `fallback(...)` is set (`onInput` only observes); the queue is bounded (maxLines-1, a dropped-count notice) and drained per frame; Ctrl+C goes through the input shortcut; `dropDown(window, keys...)` rebinds, `removeDropDown()`; palette colours in light/dark. Showcase: console on the commands page (`echo`, `theme`, `page`, `help`, `clear`; a timer of the console, not a thread, so it stops with the page) and the gallery entry `console` |
| Console: log | Lines with a level (`DEBUG`, `INFO`, `WARN`, `ERROR`, `INPUT` for the echo of what was typed), the colour of each level from the theme, the monospace font of `CodeText`; bounded (1000 lines by default, settable); only the visible lines are drawn; it sticks to the bottom unless the user scrolled up (then a mark says new lines came); lines selected by a drag, Ctrl+C copies them, Ctrl+L clears |
| Console: threads | `log(level, text)`, `debug`, `info`, `warn`, `error` may be called from any thread: queued, taken on the UI thread once a frame |
| Console: input | A line at the bottom with a prompt (`> `, theme); Enter echoes the line, then runs it; a history on Up/Down (100 entries, no duplicate in a row, the draft kept while browsing), `history()` read and set so that an application can keep it; `onInput(Consumer<String>)` sees every line |
| Console: commands | `command(name, help, handler)`, the handler gets a `ConsoleCall` (the words split on spaces, "quoted words" kept whole; the console to answer in); built in: `help` (all, or one command) and `clear`; an unknown name prints a translated error line, unless `onInput` has a listener |
| Console: completion | Tab completes a command name, then its arguments through the `completer` of the command (the words so far → candidates); one candidate completes, several complete their common prefix, a second Tab lists them in the log, as a shell does |
| Console: drop-down | `console.dropDown(window, keys)` (by default the key under Escape: "`" or "²" by the layout): the key toggles it sliding from the top over the window (a third of the height, theme), the slide follows the animation setting; that key never types into the line |
| Texts | Placeholder of the palette, "No command found", the help and errors of the console: ewol keys in EN and FR |
| Showcase | The Showcase installs the palette on its window: go to each page, change the theme, change the language (Ctrl+K on any page). A page `commands` shows the palette (a button that opens it) and a console with a few commands (`echo`, `theme`, `page`, `help`, `clear`) and a thread that logs now and then; gallery entries `commandpalette` (scenario: Ctrl+K, type, Down, Enter) and `console` (scenario: type, Tab, Enter) |
| Tests | The scorer (order of prefix, word start, scattered; accents folded); the palette through `HeadlessUi` (Ctrl+K opens, typing filters, Up/Down, Enter runs after closing, Escape gives the focus back, a disabled command is not listed, the choices step and Backspace back, the recent first); the console (a log from another thread lands, the bound, history and the draft, completion single and multiple, the stick to the bottom, quoted words, help and unknown, the drop-down toggle and its key not typed) |

## F — The user's notes on the Showcase (2026-12-15)

The user looked at the Showcase and wrote these notes; they come after M2. Each one is checked first in the
Showcase (`tools/showcase-dump.sh`, a capture), then fixed with a test where it can fail.

| # | Note of the user | First lead |
|---|---|---|
| F1 | Mouse cursor page: `LeftArrow` and `Info` do not work | Found (2026-12-15): gale's `SdlCursors.system` maps `leftArrow`, `info` and `help` to `SYSTEM_CURSOR_DEFAULT` (SDL3 has no such cursors). Draw them in gale's `CursorImages` (a left arrow, an arrow with "i", an arrow with "?") as `grab` is drawn; a change of gale |
| F2 | The log "read only and not wrapped": the cursor over the scrollbar is wrong | `TextArea` takes the `text` cursor of its style for its whole area (`Widget.getCursorAt`): over its scrollbars it gives the arrow |
| F3 | Calendars: Monday may be the first day | Found (2026-12-15): `Calendar` and `DateField` already have `firstDayOfWeek` (default from the locale: Monday in French, Sunday in English). Check `DatePicker` and `DateRange` pass it; when the language has no region, take the region of the system (`Locale.getDefault()`) for the week; the Showcase dates page shows a switch "Monday first" |
| F4 | Code: bold may be used, it is a bit bland now | `widget/code` uses no bold today: a bold flag per token kind in the theme (keywords, types, maybe the titles of a block), drawn with the bold face of the monospace font |
| F5 | Charts: antialiased lines (they are ugly); pie charts on 2, 3 or 4 rings with the name and the value of each section | `CompositingDrawing` has an antialiased fringe for the curved shapes only, not for `lineTo` strokes; the OpenGL window asks 4 samples, check what the Vulkan window (the default since gale R6bis, and the Showcase's) asks: probably the cause. Give strokes a fringe too. A `SUNBURST` (or rings on `PIE`) type in `widget.chart`: a tree of values, 2 to 4 rings, name and value of each section drawn when it fits, else in the tooltip |
| F6 | Media: turn the selection rectangles by hand, and/or turn the whole image by an angle the user picks, with the mouse if possible | `ImageCropper` turns by quarter turns and flips only: add a free angle (straighten: a dial or a drag of a handle out of the frame, the field of an angle, -45..45 or any) and/or a frame turned by its own handle; `crop()` gives the turned image |
| F7 | Radio buttons are not pretty | `RadioMark` is a ring of 1.5 px and a dot of half the radius, no shadow nor state motion; check its aliasing (same cause as F5 maybe), then a new drawing (thicker ring when checked, dot that grows, hover halo) in the stock themes and the medieval pack |

Decisions (2026-12-15, by Claude, open to the user's change):

| Question | Decision |
|---|---|
| Order | One agent at a time: F1 in gale (its branch `f1`); then on the ewol branch `f`: F2, F3 and F4; the strokes of F5 with F7 (the quality of the drawing); the sunburst of F5; F6. One review of the whole lot, gale and ewol |
| F1 cursors | gale draws them in `CursorImages` (Java2D, as the hands): `leftArrow` an arrow whose tip points left (the hotspot at the tip), `info` the arrow with a small "i" in a disc, `help` the arrow with a "?" in a disc; the size, outline and fill of the hands. `destroy`, `spray` and `cycle` stay system cursors. The javadoc of `Cursor` says what each one looks like |
| F2 scrollbars | A widget with scrollbars gives the arrow over its bars and its own cursor (the text cursor of `TextArea`) over the rest: fixed where the scrollable widgets share it, not in `TextArea` alone |
| F3 week | `firstDayOfWeek` on every widget that shows a month (`Calendar`, `DateField`, `DatePicker`, `DateRange`, any other); its default is an application-wide setting (`DateLocale`: none = the week of the locale, the region of the system when the language has none); the Showcase dates page has a "Monday first" switch that sets it, and every calendar follows |
| F4 bold code | A theme key `<kind>-bold` per token kind of `widget.code`, true for the keywords and the types in light, dark and medieval; drawn with the bold face of the monospace font when it has the width of the regular one, else by a second draw shifted by one pixel (the grid of the columns stays) |
| F2-F4 as built (2026-12-15) | F3: `DateLocale` is public with `setFirstDayOfWeek`/`getFirstDayOfWeek` (a revision refreshes the calendars on screen), the system region is used when its language is the locale's, `DateField.getFirstDayOfWeek()` added; `DateRange` is a record, not a widget, so nothing to add there. F4: the key is `token-<kind>-bold` (the style key of the kind plus `-bold`), for the nine kinds; at size 12 FreeMonoBold is narrower than FreeMono (12.0 against 12.6), so the double draw is the path taken today |
| F5 strokes | First find why the lines of the charts are aliased in the Showcase (the samples of the Vulkan window, strokes with no fringe). Fixed at the root: every stroke of `CompositingDrawing` gets an antialiased fringe as the curved shapes do, whatever the samples of the window; the reference images that change are recorded again and looked at |
| F5 strokes and F7 as built (2026-12-15) | F5 cause: a stroke was bare quads (`lineTo`, and the chart and map paths a quad per segment plus discs at the joints, which overlap and double-blend when translucent), so only the window's MSAA smoothed it: 4 samples on gale's Vulkan (`gale.vk.windowSamples`) and GL windows, 1 in the capture tools. Gale is not changed. `CompositingDrawing.polyline(xy, width, StrokeJoin, StrokeCap)`: a ribbon of 1 px ramps around a core (core alpha scaled by the width under 1 px, so a thin line keeps its ink), miter joins clamped on the inner side and beveled past a limit of 4, ROUND joins and caps as fans; `lineTo` goes through it (its leftward width bug fixed). `Chart` and `MapView` paths use it. No reference scene draws a stroke. F7: `RadioMark` keys `ring-width` (2), `dot-scale` (0.5), `halo-color` (hover only, fills the padding, now 3 px), transition item `dot` (140 ms), checked colours read without hover/pressed; the outline offset is 2 so it hugs the halo; medieval: bronze ring, gilt when checked, gold dot and halo. `form_*` scenes recorded again |
| F5 sunburst as built (2026-12-15) | A widget of its own, `Sunburst` (package `chart`), not a `ChartType`: `Chart` has no pie and rests on categories, series and axes. Style `Sunburst` extends `Chart` (palette, tooltip keys) plus `ring-gap`, `centre-share`, `separator-*`, `shade-color/step`, `label-dark/light`, `zoom-duration`. Data `ChartNode` (value or children, parent = sum unless given); 1 to 4 rings, deeper levels not drawn. Click zooms, centre / Backspace / Escape goes up, arrows, Enter; `onSelect` for the user only; zoom animated when the theme animates. A label is drawn when its text box fits the section, else the tooltip (name, value, share of parent and total). Tests `SunburstTest` (11), guide `Sunbursts.java`, Showcase section, gallery entry `sunburst` with a keyboard scenario |
| F5 sunburst labels (2026-12-15, after a look) | At first sight no section showed its name: a straight label fits almost nowhere in a ring. Each label tries, in order: straight; turned along the arc (tangential, upright); turned along the radius (radial, read from the centre on the right half, towards it on the left); a smaller size down to a theme minimum; only then the tooltip. The gallery entry and the Showcase show the sunburst large enough that most sections are named at first sight |
| F5 sunburst | `ChartType.SUNBURST` in `widget.chart`: a tree of values (name, value or children; a parent's value is the sum of its children when not given), 1 to 4 rings (deeper levels not drawn), the first ring in the chart's palette, the children in shades of their parent; the name and the value inside a section when they fit, else in the tooltip; a click on a section zooms into it, a click on the centre goes up |
| F6 free angle | `ImageCropper.angle(degrees)` on top of the quarter turns: the image turns under the frame, which stays upright (the straightening of photo editors, the same thing to the user as turning the frame); the user turns it with a slider under the image (-45..45, its value, a reset) and by dragging the mouse outside the corners of the frame; the frame stays inside the turned image; `crop()` gives the turned image cut by the frame (bilinear) |
| F6 as built (2026-12-15) | `angle`/`setAngle`/`getAngle` (-45..45, clamped, setter silent), `onAngleChange` (user only); the turn is about the centre of the image after quarter turns and flips (they come first, a flip negates the angle); frame fitted by shrinking about its centre and projecting the centre, ratio kept; ring beyond a corner (`rotate-ring`, 30), keys `[ ] { }`, slider and reset via `angleControls(boolean)`, OFF by default (layouts and reference scenes unchanged; Showcase and gallery turn it on); `crop()` exact at 0, else bilinear `ImageCropper.crop(image, degrees, area)`; the turned edge is not anti-aliased |
| F7 radio | `RadioMark` drawn again: a thicker ring (theme key), the accent when checked, a dot that grows when it is checked (the theme's animation), a halo when hovered, the focus ring kept, antialiased; in light, dark and medieval |
| Showcase | Each change shows on its page; a gallery entry for the sunburst, and a scenario for the turning of the cropper |

## M3 — PropertyGrid

Decisions (2026-12-15, by Claude, open to the user's change). For the editors: eMapFactory builds its settings by
hand (`RenderSettingsDialog`: check boxes, sliders, selects, number fields, a colour picker), the labs of ege have
their own panel (`LabPanelWidgets`). `Form` lays out a label and a field but holds a form to submit; the grid is
bound live to an object.

| Question | Decision |
|---|---|
| Package | `org.atriasoft.ewol.widget.property`: `PropertyGrid`, `Property<T>` (its kinds), `PropertyChange`; nothing else in ewol imports it |
| Rows | A property is a value made by a static factory of `Property` and set fluently: the name (given translated by the application), a getter `Supplier<T>`, a setter `Consumer<T>` (none: read only), `help(text)` (tooltip of the name), `enabled(BooleanSupplier)`, `visible(BooleanSupplier)`, `defaultValue(T)`, `validate(Function<T, String>)` (null: valid). No reflection and no annotations: an editor binds its objects in code |
| Kinds | `text` (`TextField`); `bool` (`Switch`); `integer` and `number` (`NumberField`: range, step, decimals, a unit after the value); `slider` (a `Slider` and its value); `choice` (a `Select` of values with a label function; `choice(name, EnumClass, ...)` for an enum); `color` (`ColorField`, alpha optional); `vector2` and `vector3` (two or three `NumberField` on one row, marked X, Y, Z in the axis colours of the theme); `angle` (`AngleSlider`, degrees); `info` (a read-only text from a supplier); `action` (a button on the row); `custom(name, widget)` (any widget, bound by the application) |
| Layout | Two columns: the names on the left, the editors on the right, filling the width. The split follows a theme share (40 %); the user drags it by a thin handle on the line between them (resize cursor). The height of a row comes from its editor; rows are striped (theme). A name too long is cut with an ellipsis and shown whole in its tooltip |
| Sections | `section(title, properties...)`: a header row with a chevron that folds it (click; Enter, Space, Left, Right when it has the focus; a tab stop). Open by default; `collapsed(title, boolean)`; the state survives a `refresh`. Properties given without a section sit above the first one. One level: no section in a section |
| Search | `searchable(true)`: a search field on top ("Search properties"), a folded match (`SearchMatch.fold`) on the names and the help; a section with no match is hidden, the matching rows of a folded section are shown; "No property matches" when nothing is left |
| Binding | The getter is read when the grid is built, after each edit of the user (every row: a setter may change others) and on `refresh()` (the application calls it when the object changed elsewhere; it never calls a setter and emits nothing). A field being edited is not overwritten by a refresh. Text and numbers commit on Enter or when the field loses the focus (Escape brings the value back); the switch, the choice, the colour, the slider (while dragging) and the angle commit at once |
| Validation | A rule that gives a message keeps the setter from being called: the editor takes the error state of the field, the message shows under the row; the object keeps its last good value |
| Default and reset | With `defaultValue`, a row whose value differs from it shows its name marked (theme `modified-*`, bold by default) and a small reset button at the end of the row; a reset calls the setter with the default and is an action of the user |
| Scrub | On a numeric row (integer, number, a component of a vector), dragging the name (or the axis letter) left or right changes the value by the step per pixel (Shift: a tenth; Ctrl: ten times), with the horizontal resize cursor over it; Escape during the drag cancels it; one change event at the end of the drag |
| Events | `onChange(Consumer<PropertyChange>)`: the property, the old value, the new value; the user's action only (an edit, a reset, the end of a scrub), so that an editor pushes it into its undo stack. `refresh` and the setters called from the code emit nothing |
| Keyboard | Each editor is a tab stop, in the order of the rows, and so is each section header; no row selection |
| Theme | Style `PropertyGrid`: `name-share`, `name-color`, `row-padding`, `stripe-color`, `separator-color`, `section-*` (background, text colour, chevron), `axis-x-color`, `axis-y-color`, `axis-z-color`, `modified-*`, `handle-*`; light, dark, and the medieval pack where it shows |
| Texts | ewol keys in EN and FR: "Search properties", "No property matches", "Reset to default"; the names, the sections and the help come from the application |
| Not now | Several objects edited at once (mixed values), nested objects, lists of values, a grid built from a class by reflection |
| Showcase | Page `properties`: a grid that edits a sample light of a scene (name, enabled, kind, colour, intensity, range, position as a vector3, direction as an angle; a section "Shadows" with a read-only info and an action "Reset all"), beside a preview drawn from the values (a disc of the colour and the intensity) and a log of the `onChange` events with an undo button; gallery entry `propertygrid` with a scenario (fold a section, scrub a number, type a value, search) |
| Tests | The binding (getter read at the build and at `refresh`, setter on an edit of the user only, no event on `refresh`), commit on Enter and on focus loss, Escape brings back, a failed rule keeps the setter away, read only, the `enabled` and `visible` suppliers, default and reset (mark, button, event), scrub (step, Shift, Escape cancels, one event), sections folded by the mouse and by keys, search (hidden sections, the empty message), dragging the split, the tab order, the old and new values of `onChange` |
