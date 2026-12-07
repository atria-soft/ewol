# AI efficiency pass, then game themes (plan, 2026-12-05)

Goal: an AI that reads ewol's docs writes a correct interface on the first try, with less code and fewer tokens
than with any other GUI toolkit; then themes that a game switches at once (dementia's medieval look), with an
advanced rendering, in a format an AI understands without help.

The lots of the 2026-12 cleanup (doc/API_CONVENTIONS.md, lots 0 to 8) were judged by eye. This pass is measured:
a bench of fresh agents, before and after.

## Decisions (2026-12-05)

| Topic | Decision |
|---|---|
| Order | The AI pass first. The game theme is one of the scenarios of its bench, so the theme API is reviewed in the same pass; the advanced rendering comes after. |
| Measure | A bench of fresh agents (Sonnet, medium effort) that only have the docs, run before and after the pass. No comparison with other toolkits for now. |
| Breaking changes | Allowed, delivered as the lots before: one lot per topic, downstream migrated (ege, dementia, the editors), full suite green, reviewed, pushed. |
| Rendering scope | Gradients, soft shadows and glows; 9-slice frames and textures; theme fonts and text effects; animated state transitions and interface sounds; esoteric shapes. |
| Theme format | Easy for an AI to read and write: self-describing, validated with errors that name the key and the fix, its reference generated from the code (as REFERENCE.md). |
| Order, changed later that day | The user asked for the advanced rendering first: phase 4 starts before the bench, lot by lot (fills, shapes, images, text, motion and sound). |
| Fills (lot 4a) | CSS syntax, the one an AI knows: `background` and `border-color` take `linear-gradient(180deg \| to bottom, color [n%], ...)` and `radial-gradient([circle,] color [n%], ...)` (CSS geometry: the gradient line of an angle, the farthest-corner ellipse); `mix(@base, ...)`/`alpha(@base, ...)` apply to each stop, so the states of a theme work on a gradient. A glow is a shadow without offset: `glow-color`, `glow-blur`, `glow-spread`; `shadow-offset` takes `[x, y]` too. Drawn as colored vertices (no shader, no texture): a triangle is split where the gradient is not linear on it, each edge split by itself (no cracks between neighbours). |
| Shapes (lot 4b) | CSS-like keys: `corner-shape: round \| bevel \| notch \| scoop \| squircle \| square` (one or four values, top left first; the size of a corner is its `border-radius`), and `shape`: a preset (`hexagon`, `octagon`, `diamond`, `arrow-right\|left`, `chevron-right\|left`, `banner`, `ribbon`, `none`), `polygon(x y, ...)` (`%`, px, `calc(100% - 20px)`, y down) or `path('M ...')` (esvg's parser, flattened, stretched from its bounds to the box, largest subpath only). Every non-plain shape becomes a polygon contour: fill by ear clipping plus a 1 px fringe, the border band between the contour and its inset (an edge that turns over collapses), shadow and glow along clamped miters, gradients by subdividing each triangle; the hit test follows the contour. A plain rounded rectangle keeps its own path, the contour is built at regenerateDisplay, not per frame. A broken value is logged with its theme, style and key and is dropped. |

| Order (2026-12-06) | The user asked to finish everything without stopping: phase 4 lots B (shapes), C (images), D (text), E (motion and sound), F (theme pack, generated theme reference, validation); then phases 1 to 3; then new components (a carousel / slideshow and the like). One agent per lot, one after the other, each reviewed before its push. |
| Theme pack (open question settled) | A folder holding `theme.json` and its files, named relative to it; the same tree in a zip is accepted. Switched in one call. |
| Transitions (open question settled) | A theme key (`transition`, milliseconds, per style and state); a widget may override it by code. |
| Images (lot 4c) | CSS syntax: `border-image` (`url(...) slice [fill] / width repeat`, slices in image pixels, widths in logical px scaled with the UI, `stretch \| repeat \| round`; `space` and outset refused) and its four longhands, cascading layer by layer as CSS (base, then states; in a layer a longhand wins over the shorthand, a state's shorthand resets the longhands below, so a state changes only the source or removes the frame); the slice is required (no CSS `100%` default: a source alone keeps the plain border); `background-image` with `-size`, `-repeat`, `-position`, on the border box, clipped by the contour (round corners, `corner-shape`, `shape`); `image-rendering: pixelated` = NEAREST. The 9-slice replaces the plain border and ignores radius and shape (as CSS); its edges clamp to the image, with a half-texel inset when smoothed (no bleeding at the seams). One resolver, `Theme.imageUri` (bare path = `DATA`), for lot F to make paths relative to the theme folder. Theme icons: an `"icons"` section maps a name to an SVG, still tinted; `Icon`, `CheckMark`, `MenuItem`, `IconAtlas` go through `ThemeManager.iconUri`. A style without images keeps its single-layer path. |
| Text (lot 4d) | CSS keys, inherited as CSS (nearest ancestor style that sets the key, each in its own state): `font-family` (list; registered name, `url(x.svg)` through `Theme.imageUri`, generic `sans-serif`/`serif`/`monospace`/...; missing file logged and skipped, unknown name skipped), `font-weight`/`font-style` (bold/italic markup), `letter-spacing` (logical px, after each letter, measured), `text-transform` (drawn and measured case, text kept), `text-shadow` (several, first on top, no color = text color), `-webkit-text-stroke`/`text-stroke`; `text-color` may be a gradient. Layout keys read in the base style only. Fonts stay SVG (esvg): a TTF is converted (fontTools), an OFL font with a Reserved Font Name renamed. Effects: the font is loaded again with a `pad` (empty room per glyph, its own atlas), one shader (`textEffect.*`) draws each shadow (9x9 gaussian), the outline (dilation, outside the letters, under them: `paint-order: stroke`), then the fill, from one VBO; a text without effects keeps its single pass and its atlas. The label is clipped to its box, so it keeps the reach of its base effects as padding, symmetric (centered text stays centered). Gradient text: vertex colors, glyph quads cut at the stops of an axis-aligned linear gradient; diagonal/radial interpolate from glyph corners. |
| Motion and sound (lot 4e) | CSS `transition` (+ the four longhands, `all`, groups `color`/`border`/`shadow`/`glow`/`outline`; easings linear/ease/ease-in/ease-out/ease-in-out/cubic-bezier), cascaded over the layers of the state; the transition of the new state runs, `AbstractBox.transition(css)` wins in every state. Animated: colors (premultiplied mix), gradients stop by stop (same kind and stop count; a color vs a gradient is the color at each stop; others jump at half way), shadow/glow/outline numbers and colors, text color. Layout keys, border width, radius and images switch at once. Turning back starts from the value shown. Overlays: `open-animation`/`close-animation` = `[fade] [scale(n)] duration [easing]` on the overlay style (Popup, Dialog, Menu, SelectPopup, Popover, Toast); fade = `in_opacity` uniform of ewol's 4 shaders, scale = viewport scaled around the frame center (veil not scaled); a closing overlay leaves at once and is drawn as a ghost. Sounds `sound-click/hover/open/close/error` through `Theme.fileUri`, played by `ThemeManager.setSoundPlayer` (null = silent, exceptions logged); hover once per entry, click on the release that fires; open/close sound even with animations off. Frames only while running; `ThemeManager.setAnimations(false)` = instant; `HeadlessUi` starts with animations off; `setAnimationClock` for tests. |
| Theme pack (lot 4f) | A pack = a folder with `theme.json` and its files, or a `.zip` of the same tree (unpacked in a temp folder, zip-slip refused); `ThemeManager.load(Path\|Uri)` switches in one call, an unreadable pack leaves the theme as it was. One resolver `Theme.fileUri` (`imageUri` removed): in a pack, bare `url()` and icon paths are relative to the json's folder (rebased to absolute Uris at load, `/` = pack root, `..` allowed), grouped paths as is, application styles stay in `DATA`. `extends` takes a stock name or a pack path (each keeps its own files). Validation never throws: unknown keys/sections and wrong values are logged with the fix (edit-distance suggestion, the form to write), an inherited problem once; `Theme.validate()` / `ThemeManager.validate(Path\|Uri)` return the list, files checked to exist; `ThemeKeys.declare` for application keys. `doc/THEME_KEYS.md` generated from `ThemeKeys` by `ReferenceTest` (fails when stale). Reference pack `samples/.../data/theme/medieval` (extends dark; wood/stone/parchment 9-slice, MedievalSharp OFL + license, gold titles, short transitions, sounds), Showcase switch + `--theme=medieval`. Dementia wiring left. |
| Names (phase 2, lot 1) | A widget's text has one name: `getText()`/`setText`/`text(...)` on `Label`, `Button`, `TextField`, `CheckBox`, `RadioButton`, `MenuItem` (setter added to the last two); `Window`, `Dialog`, `Section` keep `title`. `Button.label(String)` and `Button.createLabelButton(String)` are removed (no alias): `text(String)` and `create(String)`; `tools/migrate-text` rewrites them (javac-attributed, Button's methods only). `Button.text` keeps the font and alignment of the label already there. |
| Factories (phase 2, lot 1) | One family: `Button.create(text)`, `primary(text)`, `danger(text)`, `icon(name)` without action, and each with a `Runnable` (the two-argument form delegates to the one-argument one); the action comes later with `onClick`. |
| HeadlessUi (phase 2, lot 1) | `findAll(Class, Predicate)` is public; `findById(Class, id)` (fails naming the ids shown), `toasts()` (the toasts shown, oldest first: `NotificationManager.getToasts()`, abstract, `hasActiveToasts()` derived from it), `clear(TextField)` (Ctrl+A then Backspace, as a user: `onChange` runs; `TextField` gets Ctrl+A = select all). Finds see shown widgets only: an empty `Label.error` is hidden, `findAll(...).isEmpty()` says it. The pointer reset after a click (`abort`, never `leave`; no double click from two clicks) is documented, not changed. `id(...)` shown in GUIDE (layout, forms, dialogs); `getId()` listed in REFERENCE's reads of `Widget`. |
| Hover (phase 2, lot 2) | Followed by the base widget for every widget, as CSS `:hover`: during each move of the mouse pointer, `WidgetManager` notes the deepest widget given the `move` (overlay reroutes included); after it, that widget and each ancestor whose `isHoverHit(pos)` passes (box contour for `AbstractBox`) are hovered, the others not. Decided once per motion: no flicker from the leave+enter over a button's padding. `abort`, the pointer reset (`newLayerSet`) and the pointer leaving the window clear it. `isHovered()` on `Widget`; the default `getStyleState` adds `HOVER` when hovered and not disabled; `onHoverChange(boolean)` (protected) redraws; `AbstractBox` plays `sound-hover` and refreshes its transition there; `Button` emits `HOVER_ENTER`/`HOVER_LEAVE` from it (not while disabled). Button, CheckMark, RadioMark and MenuItem lose their own tracking (MenuItem keeps the menu-driven `isHovered`); `abort` handled as `leave` (a press under way is forgotten). `PopoverTrigger` keeps its own pointer flag (timers, not style). Review: hover follows the pointer while a mouse button is held too (CSS; the widget pressed stays the target while the pointer is over it, inside an overlay as well); a widget hidden, taken out or destroyed loses it at once; giving it out is reentrant (a listener that opens a popup leaves nothing hovered); `HOVER_LEAVE` is owed after each `HOVER_ENTER`, disabled since or not. |
| Style named after the class (phase 2, lot 2) | An application class (outside `org.atriasoft.ewol.`) takes the style of its simple name when the theme or `defineStyle` has it, except a name of a stock-theme style (no silent `Toast`/`Dialog`); else its first ewol superclass's. That style replaces the ancestor's (no merge): `extend("Button")` keeps a button's look. `setStyleName` still wins. Fallbacks visible without spam: a class falling back on an ancestor's style is logged once at debug (warn only when it declared keys with `ThemeKeys.declare` for a name of a stock style, which it never takes), and an application key read with nothing in the style is logged once per style and key at debug (not warn: a widget may draw before the application defines its style, as bench task 07 does; a theme WARN would fail its acceptance). |
| StyleState (phase 2, lot 2) | Stays `int` flags, documented (combine with `\|`, test with `&`, remove with `& ~`, overrides call `super`): a value type with `with(...)` would change every `getStyleState` override and every `Style` reader for no new power. |
| Font size (phase 2, lot 2) | `Label.getFontSize()` stays the size set (0 under a theme, symmetric with `setFontSize`); `getEffectiveFontSize()` added: the size drawn (set, else style or inherited, else the system size; never 0). |
| Theme pack in a jar (phase 2, lot 3) | One way: the pack in the resources, `Uri.setApplication(Main.class, "myapp/")` once, `ThemeManager.load(new Uri("DATA", "theme/<pack>"))` (folder → `theme.json`, files rebased on `DATA:`); `load(Path)` / zip only for packs on the disk (mods), never a resource turned into a `Path`. A missing non-`FILE` pack fails naming `Uri.setApplication`. Tested on a real jar on its own class loader (`ThemePackTest`); the guide's `ThemePack` example uses it. |
| Same-named style with `extends` (phase 2, lot 3) | Merges like the CSS cascade, key by key and state by state (a key can be changed, not removed; the style's own `extends` wins); same for `defineStyle`. Documented in THEMES.md and tested, no change. |
| Palette keys (phase 2, lot 3) | `ThemeKeys.paletteRoles()` (name → role) is the single list, generated into THEME_KEYS.md `## Palette` with light and dark values; `ThemeTest` checks it matches both stock palettes. No "scene" role: a game view's placeholder takes `background`, an application color is its own palette entry (`sceneSky`). |
| Live language switch (phase 2, lot 3) | `ETranslate.onLanguageChange(owner, (owner, language) -> ...)` (weak owner, `Subscription`; called after each real change). A `_T{key}` label (button text included) translates again by itself and the window is laid out again (`EwolContext` relays). Recipe: `_T{}` for plain texts; `tr`/`trn` (arguments, counts), placeholders and window titles written again in a listener owned by the widget. Guide `Translations` example switches EN→FR, tested; bench 09 reference simplified to `_T{}` for its plain texts. Review: a listener that throws is logged and the next ones still run (`OwnerListeners`, theme listeners too); `ETranslate.onTextsChange` (each language change, and `addPath`/`removePath` once texts were read) is what `EwolContext` relays to a full relayout (`requestFullRelayout`, shared with the theme hook); `Label.getDisplayedText` asks for a layout when it retranslates outside `measure`; `applyText` reads the revision before translating. |
| Missing theme message (phase 2, lot 3 review) | "Theme not found: URI (searched ...)" with the resource paths tried (`Uri.searchedPlaces`, etk); the `Uri.setApplication` hint only for a `DATA:` theme with no application set (`Uri.getApplicationClass`, etk; `setApplication(null, "")` clears it, for tests that give back the state they found). |
| `checkLayout` at UI scale (phase 2, lot 3) | The failure ends with the window size in px and logical units, the scale, the size the content needs, and when too small `Window.size(w, h)` in logical pixels to give (or `setUiScale` before show, or a `ScrollView`). `Window.size` is logical, multiplied by the UI scale once at show; a later `setUiScale` grows the content, not the window (javadoc, GUIDE). |
| Percent in a Stack (phase 2, lot 3) | Of the slot; a Stack's slot for each child is the whole stack (not the window). Documented in GUIDE "Sizes", tested (`StackTest`). |
| Selection notifications (phase 2, lot 3) | One rule for `ListView` (`setItems`, `setSelectedIndex/Item`), `TreeView.setSelectedNode`, `Select`, `RadioGroup`: a programmatic set never fires; `setItems` keeps the selected item or drops it silently (no `onSelect(null)`), the code reads `getSelectedItem()` after. Documented in GUIDE section 7, the `Lists` example shows it. |
| Error of a theme function (phase 2, lot 4) | `mix`/`alpha` that fail log `mix: <reason> (mix(args))` naming the argument: `'@base' has no value here (the style 'X' has no base value for 'key': give it one in its default state or use a palette color)`, a ratio/factor that is not a number, an argument that is not a color, a wrong argument count. Tested in `ThemeValidationTest`. |
| Window and UI scale (phase 2, lot 4) | `Window.size` is scaled once at show (unchanged); the rule is documented (GUIDE section 2, `Window.size` javadoc): size the window for the largest scale offered (content times scale), or a `ScrollView`, or `setSize` after `setUiScale`. |
| `onLanguageChange` capture rule (phase 2, lot 4) | The listener is held strongly until its owner is collected: it must not capture the owner (use the one it is given); widgets of the owner's tree and plain values are fine. `getLanguageLoaded()`/`getLanguage()` are upper-case ("FR"); `setLanguage` takes either case. GUIDE, I18N.md, `Translations` example. |
| MenuBar shortcuts (phase 2, lot 4) | They already worked before the menu is first opened (the bar builds each menu at the first key to learn its shortcuts): no API change, documented, tested (`MenuShortcutTest`). A `TreeNode` needs no data for `onSelect` (documented). An own widget's style: keys declared in the static block, defaults in one `defineStyle` at startup (it wins over a theme file for a shared key); THEMES.md lists every form of a style value. |
| Layout dump (T1) | `org.atriasoft.ewol.testing.LayoutDump` (`of(widget)`, `of(widget, problemsOnly, maxDepth)`, `problems(widget)`) and `HeadlessUi.dump()`/`dumpProblems()`: one line per shown widget `Class#name  x,y wxh  min wxh  "text"  .style [state]  FLAGS`, logical integer px, text cut at 40, hidden widgets only counted on their parent, last line `N widgets, M problems`. The data a widget keeps to itself (displayed text, text color, background, whether its children stack) goes through one bridge record, `internal.LayoutFacts`, read by `WidgetInternals.layoutFacts`: no new public widget API. |
| Layout flags (T1) | `CUT` (under its least size, 1 px tolerance), `OUT(x,y,wxh)` (outside its container, 0.5 px; not under a scroll view on the axes it scrolls), `OVERLAP(Class#name)` (a shown sibling; not in a container whose `childrenStack()` is true: `Stack`, `Window`, `OverlapRow`, `DrawerLayout`), `TEXT(w>w)`, `CONTRAST(ratio)` (4.5:1 where text color and background are both known from the style: a gradient is judged at its middle color; skipped for a disabled widget, a text with gradient, shadow, outline or a markup color, and under a background or border image), `FOCUS-HIDDEN`. |
| `checkLayout` and the dump (T1) | `checkLayout()` runs the same checks and fails on `CUT` and `OUT` only (overlap, text and contrast can be wanted); its messages give the path (`Window > Column > Row (built at File.java:N)`) and tell a container's problem once, not for what it holds. `HeadlessUi.showUnchecked(window)` shows without that failure, to dump a cut layout. |
| Showcase dump (T1) | `tools/showcase-dump.sh --page --theme --lang --size --problems`, `--all` (page x light/dark/medieval x en/fr, problems only, exit 1) over a headless `ShowcaseDump`; `showcase.sh --dump=FILE` writes the dump after the first layout and at Ctrl+Shift+D. First `--all`: no CUT, OUT, OVERLAP, TEXT or FOCUS-HIDDEN; only CONTRAST (checked flat button of the light theme at 4.4:1, the dimmed days of the calendar, muted labels on shapes), left as findings. |

## Phase 1: the bench

In `ewol/bench/` (versioned, reusable for every later lot).

- `bench/tasks/NN-name.md`: one task per file, what the screen must do in words, never in ewol's API.
- `bench/acceptance/NN`: a `HeadlessUi` test per task, hidden from the agent, run on its result: the behaviour
  asked for, plus `checkLayout()`. The agent is told which widget names or texts the test looks for.
- `bench/run.sh TASK DIR`: compiles the agent's sources against ewol's classpath and runs the acceptance test;
  short output (the errors, the failed assertions), a JVM capped at `-Xmx1g`.
- Agent protocol: a fresh agent per task, given the task, `doc/GUIDE.md`, `doc/REFERENCE.md`, `doc/THEMES.md`,
  `doc/I18N.md`, and `run.sh`; it must not read `src/main` (said in the prompt, checked in its transcript).
- Metrics per task, read from the transcript (`subagent-usage.py`) and the run log:
  - runs of `run.sh` until green, the distinct compile errors;
  - **invented API**: each symbol the compiler did not find, with what the agent expected it to do;
  - runtime failures (exceptions, failed assertions, layout cut);
  - tokens of docs read, tokens of the final code, total tokens and tool calls.
- Report: `bench/results/AAAA-MM-JJ-<run>.md`, one table per task and the invented names gathered.

The tasks (ten, each a common need of an application or a game):

1. A settings form: fields, a checkbox, a select, validation with an error under the field, Save enabled when valid.
2. A filtered list with a detail pane: a search field, a `ListView` of records, the selection shown on the right.
3. Dialogs: confirm before deleting, a prompt for a name, a toast after the action.
4. A game options menu: UI scale, theme switch (light, dark, a custom one), volume slider, a key binding list.
5. A game HUD over a 3D view: health bar, ammo counter, a corner minimap placeholder, sizes in percent.
6. An editor shell: menu bar, toolbar, keyboard shortcuts, a split pane with a tree and a content area.
7. A custom widget: drawn with `CompositingGC`, reacting to the mouse, with a style key of its own.
8. A custom look: a medieval panel style for a game (colors, border, radius, font size) applied to a screen.
9. Translation: a screen in English and French, switched at run time.
10. A test: a `HeadlessUi` test of a given screen (click, type, check a label).

Cost: ten agents per run, three at a time; about twenty agents for the two runs.

## Phase 2: the lots

From the report, sorted:

- **Invented names**: the name the agents expect becomes the name, when several agents expect it (the rule "no
  deprecated aliases" stays: the old name goes, the migration tool rewrites it).
- **Traps**: a mistake the agents repeat is a defect of the API: fix the API (fail loud, one way to build); the
  guide's "Pitfalls" keeps only what cannot be fixed.
- **Docs**: what the agents looked for and did not find, and the tokens spent finding it (order, examples, the
  reference's layout).

Each lot as before: decisions written in this plan, a migration tool if call sites change, downstream migrated.

## Phase 3: the second run

The same tasks, fresh agents, the same metrics; the report compares the two runs. A task the pass did not improve
goes back to phase 2.

## Phase 4: game themes and advanced rendering

Designed after phase 2, from what tasks 4 and 8 showed. The scope decided:

- **Theme pack**: one folder (or zip) holding the theme JSON, its images, fonts and sounds; switched at run time in
  one call; dementia's medieval theme as the reference pack.
- **Fills**: linear and radial gradients, soft drop shadows, glows on hover and focus (the shape engine of
  `CompositingDrawing`, its contours and fringes).
- **Images**: 9-slice frames (wood, stone, parchment), textured backgrounds, the icons of the theme.
- **Text**: a font per theme and per style, outline, shadow and emboss for game titles.
- **Motion and sound**: animated transitions between states (hover, press, open), interface sounds named by the
  theme; ewol plays nothing itself (no dependency on the audio stack), the application plugs a player.
- **Esoteric shapes**: chamfered and cut corners, polygons (hexagons, banners, arrows), shapes from an SVG path
  (esvg), each with the same anti-aliased fill, border, gradient and shadow.
- **For an AI**: the theme reference generated from the code, every key with its type, default and example; a theme
  that names an unknown key or a wrong value fails with the key and the fix.

## Open questions (later)

- Phase 4: the format of the theme pack (folder vs zip, how it names its files).
