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

## The user's requests (2026-12-06), done before C5-C7

After trying C1-C4 in the Showcase. Same rules as the components (theme, tests, guide, Showcase, review).

| Lot | Content |
|-----|---------|
| U1 | **A focus you can see** on every widget that takes it (Switch, CheckBox, RadioButton, Slider, Select, tabs, KeyField, Chip, Rating...: audit them all against TextField/NumberField); **NumberField**: the wheel over the focused field steps the value; **TabView**: fix the line that goes up at the right of the chosen tab and the one at the far right of the bar, add slots for widgets right after the tabs (a "+") and at the far right of the bar (a gear), Showcase example with ~30 chapters; **TextArea**: an option to insert a tab (Tab inserts, Shift+Tab leaves) |
| U2 | **Secret field**: `TextField.secret(true)` (dots, an eye to show); **Form state**: required fields (marked), modified state, the list of errors (a summary, each leading to its field), Validate/Save buttons enabled from that state, Cancel back to the start values; the Showcase form shows it |
| U3 | **Modal placement**: margin to the window edge (20 px) kept on resize, size in percent of the window (97 % wide, 80 % high), anchor (a corner, bottom right...), from code and theme; **Showcase header**: theme and language as two `Select` on the line of the section title; **Theme of the system**: follow the OS light/dark (freedesktop portal / gsettings on Linux), live, "System" in the Showcase |
| U4 | **FileChooser**: an optional tree of folders on the left |
| U5 | **Window icon and WM class** (gale AWT): the window manager must see the window and its icon (taskbar), the Showcase gets one; **Icons**: replace the badly drawn stock icons (save, open...) by Material icons copied from `ewolmaterialdesign` (Apache 2.0, licence kept), no new dependency |
| U6 | **Cursors**: a cursor API on widgets (`cursor(...)`, by state), examples; **Resizable pane**: show `SplitPane`, add a container resized by a grip on its edge or corner (sidebar, floating panel) |
| U7 | **Drag and drop**: inside the application and with the outside (files in, data out through AWT), an intuitive API (`draggable(data)`, `onDrop(type, handler)`), themed feedback |
| U8 | **MultiSelect**: chosen values as `Chip`s (with icon, cross to remove) in the field, a searchable list |

Breadcrumb, also asked, stays in C5.

Asked next (same day), after U1-U8:

| Lot | Content |
|-----|---------|
| U9 | `Avatar` (initials or image in a circle), `AvatarGroup` (overlapping, a maximum, then "+N"); `ButtonGroup` (attached buttons, single or multiple choice, segmented); input groups (a field with attached prefix/suffix: a text, an icon, a button); `PinInput` (a code of N boxes, one digit each, the focus moves on, paste fills them, secret option); `Skeleton` (grey placeholder shapes while loading: lines of text, a circle, a block; a shimmer that stops when animations are off; an easy swap to the real content when it arrives) |
| U10 | `Calendar` / `DatePicker` (moved from C7): allowed range, forbidden dates greyed, the chosen day circled, today marked, month and year chosen from a list, keyboard, locale (first day of the week), range selection if cheap |
| U11 | `Drawer`: a side panel that slides in (over or pushing the content), opened by a hamburger button, closed by Escape or a click outside. `Sidebar` like shadcn's (ui.shadcn.com/docs/components/base/sidebar): header, footer, groups with a label, items with an icon, a badge and an action, collapsible sub-items, the active item, collapsible to a rail of icons (tooltips then) by a button and Ctrl+B, left or right, variants (plain, floating, inset), its width kept; becomes a Drawer when the window is narrow |
| U12 | `CodeBlock`: monospace text, generic syntax colouring (keywords, strings, comments, numbers; a few languages described as data), line numbers, selection and copy |
| U13 | Charts: bars and lines (several series), axes with chosen limits, ticks and labels, a legend, a vertical line under the pointer showing the current values, colours from the theme |

The Spinner asked again is done (C4, Showcase page "small"); the Accordion stays in C5. Also asked: a blurred
backdrop behind the modals (designed in U3, row "U3 blur"; a lot of its own, the first use of gale's render API in
ewol); `Pagination` stays in C5.

Follow-up of U1/U9: `InputGroup` draws its group ring on its own main layer, so a tight parent can cut it or a later
sibling cover it; move it to the ring layer of U1.

Asked next (2026-12-06, third list; the user points at ark-ui for the feature, not to copy its code or look):

| Lot | Content |
|-----|---------|
| U10+ | `DateInput`: a typed date field (day, month, year segments, locale order, arrows step a segment), opening the U10 calendar |
| U14 | `AngleSlider` (a dial: drag round, arrows, snap step, value shown); progress: `ProgressBar` gets indeterminate, min/max, a value label and sizes, plus a `ProgressCircle` (determinate and indeterminate, value in the middle); `Timer` (countdown and stopwatch, start/pause/reset, a format, an event at the end) |
| U15 | `ImageCropper` (a crop frame with handles over an image, aspect ratio, zoom and pan, rotate, the result as an image through javax.imageio); `SignaturePad` (freehand strokes smoothed, pen width and colour, clear and undo, the result as an image or the strokes); `QrCode` (shows a text as a QR code, error level, colours; encoding through a generic library, zxing core, rather than a home-made one) |
| U16 | `FileUpload` (a drop zone and a button, file filters, size limits, the list of chosen files with remove and progress; after U7 drag and drop); `FloatingPanel` (a panel inside the window that moves by its title, resizes by its edges, minimises, maximises and closes, keeps inside the window; after U6) |
| U17 | Formats: bytes (KB/MB, SI or binary), relative time ("3 minutes ago", "in 2 days"), numbers, durations and lists, following the language; `FocusScope`: the dialogs' focus trap made available to any container (Tab stays inside, focus given back on close) |
| U18 | `ColorPicker` eyedropper anywhere on the screen: the freedesktop portal `PickColor` (works under Wayland), AWT Robot on X11 and Windows/macOS, the window itself as a last fallback |
| G | At the end, a gallery: each component shown live beside its source code (uses the U12 `CodeBlock`), to show everything ewol can do |

Modules (to discuss with the user once every lot is done): ewol stays the base engine; heavy or specialised
components may move to separate modules so an application does not take them all (charts, image editing, QR...).
Until then, the heavy lots (U12 CodeBlock, U13 charts, U15 media) each live in their own package
(`widget.chart`, `widget.media`, `widget.code`), and nothing in the rest of ewol imports them. zxing is
not added to ewol's core pom: the QR code waits for the module decision, or goes in its own module.

Already covered: steps (C5 `Stepper`), toggle group (U9 `ButtonGroup`, single or multiple; check a vertical orientation and "none chosen").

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
| C2 capture | A widget that waits for a key says so with `Widget.capturesKeys()`: `EwolContext.onKeyboard` gives it every key first, before F12, the window and menu shortcuts and Tab (`WidgetInternals.captureKey`). Only KeyField uses it |
| C2 value | `KeyChord` (`org.atriasoft.ewol.event`) is the value: modifiers + a key or a mouse button 1-3; canonical strings `ctrl+s`, `F5`, `w`, `space`, `mouse-left`, the shortcut syntax; `parse` returns null for a bad string, `parseOrThrow`/`setValue(String)` throw; null value = none, shown with the translated `ewol.keyfield.none` |
| C2 capture rules | A click or Enter starts waiting; Escape cancels; Backspace/Delete clears when `clearable` (default true) and are keys otherwise; Tab while waiting is a key; losing the focus cancels; a lone modifier binds on its release (`allowModifiers(false)`: modifiers ignored, the key binds on press); mouse buttons bind only with `allowMouse(true)` (off by default: the click that starts waiting must not bind) |
| C2 validator | `validator(chord -> message or null)`: a refusal keeps waiting, shows the message in `Label.error` with the `invalid` state; clearing is not validated; conflicts between fields are the application's (the guide's `KeyBindings` example) |
| C2 events | `onChange` (Switch: Boolean; KeyField: KeyChord, null for a clear) only for a user action; `checked`/`setChecked`, `value`/`setValue` never emit |
| C2 Switch | `Switch` = a `SwitchMark` (the track, a box, a tab stop) + a `Label` hidden when the text is empty; a click on the label or the track toggles, Space/Enter too. The knob slides with the transition item `knob` (or `all`), jumps for a setter and when animations are off; knob `@onPrimary`, `@textDisabled` disabled (a light knob vanished on the light grey track) |
| C2 game keys | `matches` stays the strict test of a shortcut (Ctrl+S is not S); a game uses `matchesKey(special, char, key)` (the modifiers the chord names held, any other ignored: W walks while Shift runs), `matchesRelease(char, key)` (the key, whatever is held) and `matchesButton(special, button)`; the guide's `GameControls` example. `matchesMouse(null, n)`: null is no modifier |
| C2 releases | While waiting, every press is the field's, a release only when its press came during the capture; the release of a key held before goes the usual way to the window (`captureKey` takes a press always, a release when `onEventEntry` returns true) |
| C2 stuck | Disabling or hiding the field (or a widget around it) cancels the capture; `startCapture` waits only once the field has the focus. A widget disabled with the focus takes it back when asked again (`WidgetManager.focusKeepNow`) |
| C2 limits | Ctrl+Alt+H/I/J/M are recorded as Ctrl+Alt+Backspace/Tab/Enter: gale gives only the control character with Ctrl+Alt, the same for both, no key code. A blank character other than the space (U+3000, U+00A0) is no key; `parse("ctrl+")` is null |
| C2 key names | PageUp, PageDown, Caps Lock, Num Lock and Menu are `ewol.keyfield.*` keys (EN, FR); the field rebuilds on a language change |
| C2 hover | `hover` outranks `checked` (no combined states): SwitchMark's hover is a glow, not a background; KeyField drops `hover` while waiting |
| C2 width | KeyField has no theme min width: it sizes from its content; a Form stretches it, an application caps it (`maxWidth`) |
| C2 medieval | No medieval pack line: SwitchMark and KeyField are plain boxes and take the pack's palette as they are |
| C3 structure | `TextArea` (an `AbstractBox`, style `TextArea` extends `TextField`) whose part is a `TextAreaView` (a `ScrollableWidget`: wheel, bar, its drag), not a `ScrollView` (a child widget per text, or per line, is not needed); the lines are a `TextAreaText` (paragraphs, their wrap starts and prefix widths); `TextEditing` holds what TextField shares (word, characters, clipboard) |
| C3 speed | Only the visible lines are drawn; a paragraph re-wraps when it changes, all of them only when the wrap width or the font changes; 10,000 lines: a key and its frame < 20 ms (test) |
| C3 wrap | At the spaces, a word longer than the line cut; the space ending a wrapped line stays on it (End stops before it); `wrap(false)`: one line per paragraph, scrolled sideways. The scrollbar's room is always kept (no re-wrap back and forth as the bar comes and goes) |
| C3 keys | Enter breaks the line; Ctrl+Enter emits `onSubmit`, and goes on (a dialog's default button) when nothing listens; Tab moves the focus (types nothing), Escape is not taken. Up/Down keep a goal column (in pixels); Home/End: the line on the screen, Ctrl+Home/End: the text; Page Up/Down: a view |
| C3 mouse | Click, drag (past the top or bottom: one scroll step per move, no timer), double click a word, triple click the paragraph |
| C3 clipboard | gale's system clipboard is a stub: a clipboard of the application (`TextEditing.copy/paste`, the system's first when it gives a text) shared by TextArea and TextField, whose Ctrl+C/X/V now work too (a paste into a TextField: newlines and tabs made spaces) |
| C3 undo | None, as in TextField: Ctrl+Z/Y/Shift+Z are caught and do nothing (they never reach a menu's Undo) |
| C3 edits | `readOnly` keeps the cursor, the selection and the copy; `maxLength` refuses an insertion that would pass it (a typed key and a paste are cut to fit, a deletion always passes); a tab typed or pasted is 4 spaces, the other control characters are dropped; `\r\n` and `\r` become `\n` |
| C3 events | `onChange` only for a user edit that changes the text (a paste of the same text emits nothing); `setText` never emits and puts the cursor and the view at the top |
| C3 TextField | Its double-click word is now that of TextArea: Unicode letters, digits and `_` (the `-` no longer joins) |
| C3 shortcuts | A focused TextField or TextArea keeps Ctrl+A/C/X/V/Z/Y and Ctrl+Shift+Z over the window's and the menus' shortcuts; any other (Ctrl+W, Ctrl+Shift+A) passes |
| C3 scrollbar hit | In the view, a press grabs a bar only on the drawn bar (ScrollableWidget's grab zone is twice as wide and would eat the end of the lines and the bottom line) |
| C3 surrogates | A pair (an emoji) is one unit for a click (`offsetAt`) and for the wrap: no position nor line start between its halves |
| C3 style | The view takes the owner's style (`getStyle()` of the area): `style("MyArea")` restyles the font size, the selection, cursor and placeholder colors and the scrollbar |
| C3 medieval | No pack line: `TextArea` extends `TextField`, so the pack's TextField (its error sound) applies |
| C4 Spinner | `Spinner` (CompoundWidget: `SpinnerMark` + optional Label, `_T{}` ok) draws a ring and an arc from the theme (`size` 24, `stroke-width` 3, `arc-length` 100, `period` 900, `arc-color`, `track-color`). Its timer (`Widget.every`) starts from `measure()` and runs only while shown and the animations are on; animations off gives a still arc (readable sign). A listener on `ThemeManager.onAnimationsChange` asks a layout, so animations switched on after display start it at once. Never takes the focus. Versus `ProgressBar`: it says "busy", not "how far" |
| C4 Badge | `Badge` (a Label in a box): `text`, `count`, `max` (99: "99+"), `hideAtZero` (distinct from an application `visible(false)`), at least as wide as high. Variants are styles by `BadgeVariant` (`Badge.primary/danger/success/warning`) from the palette roles. No new code for the corner: a `Stack` with `align(TOP_RIGHT)`, the badge as the first child (the first child of a `Stack` is on top; the Stack Javadoc and the Containers example had it backwards, fixed) |
| C4 Chip | `Chip` = text + optional cross (Icon `Chip.close`, tooltip `ewol.chip.remove`, EN/FR). `removable`, `selectable`, `checked`; `onChange(Boolean)` and `onRemove` for the user only, setters and `toggle()` never emit; the chip never removes itself. Tab stop when selectable or removable; Space/Enter toggle, Delete/Backspace remove. The chip hit-tests its own cross (a parent sees `pressSingle` before its child). No `ChipGroup` |
| C4 Row wrap | `Row` has no wrap/flow and Grid only wraps messages: no flow layout built; chips sit in a `Row` |
| C4 Rating | `Rating` (AbstractBox), stars drawn as polygons from theme colours (`star-size`, `star-color`, `empty-color`, `hover-color`). `max`, `value(double)`, `half`, `readOnly`, `clearable` (default false), `onChange(Double)` for the user only. Hover previews, click sets, a click on the current value clears when clearable; Left/Right step, Home goes to the minimum (0 if clearable), End to max |
| C4 medieval | Pack lines for `Spinner` (gold arc) and `Rating` (gold stars, light-gold hover): the primary dark red is lost on the dark wood |
| U2 secret name | The existing `password(boolean)` stays the name (no `secret`): one dot per character from the theme key `TextField.password-char` (`•`; its first character, `•` again when empty); `getDisplayedText()` is public (what is drawn) |
| U2 secret clipboard | Copy and cut of a password do nothing, also while its text is revealed; paste works. A double click selects the whole password (no word of it to show) |
| U2 eye | `revealable(true)`: an eye (an `Icon` part, style `TextField.reveal`, size `reveal-size` 16, `gap` before it) inside the field at its right, only on a password; a click toggles `revealed` (tooltip `ewol.textfield.show`/`hide`, EN/FR); no tab stop, no event (the text does not change); `setRevealable(false)` hides the text again |
| U2 required | `form.required(field)`: the theme's `Form.required-mark` (" *") after the label (a row without a label gets none; `getLabelText` gives the text without it); an empty field (blank text, no choice, not checked; a `NumberField` never) is in error, `ewol.form.required` |
| U2 rules | `validate(field, value -> message or null)`, typed per field kind (String, Double, the Select/RadioGroup value, Boolean). When: nothing while the user types a first time; shown when the focus leaves a field the user changed; then live at each change of that field; all of them on Save/`submit()`/`check()`. Not run on an empty text or choice (`required`'s business), but run on an unchecked box (a Boolean rule sees false; only `required` counts false as empty); a rule that throws is logged and counts as valid. `isValid()` checks without showing, and counts an `error()` shown. A field without rules or required keeps the messages of `error()`; on a checked field an `error()` holds until the user's next change of it (or a check). `recheck(field)` re-runs the shown message of a field whose rule reads another one (confirm password) |
| U2 load | `load(values)` checks every key (a field of the form holding a value) and value type (String, Number, Boolean; any value for a choice) before giving any: `IllegalArgumentException`, nothing changed |
| U2 scroll | A text longer than its `TextField` scrolls to keep the caret in sight (`displayStartPosition` in pixels, margin 10 px), clipped before the eye of a revealable password |
| U2 summary | `form.summary()`: one widget per form, placed by the application; live (follows every message shown, `error()` included), hidden while there is none; "Correct these fields:" then "Label: message" lines, a click on one focuses its field; the lines are reused (updated in place) so the blur of a press does not lose the click, and follow a language change |
| U2 modified | Start values = the values when the rows are added, then the last `load`, `save()` or successful submit; `isModified()` compares (a field typed back is not modified). `onModifiedChange(Boolean)` on each change of that state. A field filled from code after its `row` keeps the earlier start value: `save()`/`load()` after the setup |
| U2 buttons | `submitButton`/`resetButton` are enabled while the form is modified, never disabled by errors (a press on Save shows the messages, the summary and focuses the first field in error). Save: check, then `onSubmit(values)` (field to value, row order) on a valid form, then saved unless a listener set an `error`. Cancel: start values back, messages cleared |
| U2 events | User only: a field change, Save, Cancel emit; `load(values)`, `save()`, `reset()` and the field setters emit nothing and do not move the buttons (they catch up at the next user change); call `save()` after setting values from code |
| U9 Avatar | `Avatar` (AbstractBox + Label): initials of the first and last word of a name (`initialsOf`), colour from `color-0..5` of the theme chosen by a stable hash of the name (`colorIndexOf`), or a cropped image (`BackgroundImage` cover, initials hidden). Sizes are variants (`AvatarSize` small/medium/large = styles `Avatar.small/large`); a disc by `border-radius: 999` (clamped). Status dot (`AvatarStatus`) is drawn over the disc with its own ring (`status-*`, `ring-*` keys). Not focusable, no events |
| U9 AvatarGroup | `AvatarGroup` lays its avatars out in an `OverlapRow` (each under the end of the previous one, so the first is on top and is the one the pointer finds; `overlap` 6, `ring-width`/`ring-color` in the surface colour separate them and keep the initials readable). `max(n)` shows n avatars then a "+N" avatar (`Avatar.more` styles) whose tooltip lists the hidden names; its text and background are neutral and contrast (`mix(@surface, @borderStrong, 0.35)` and `@text`), an application `background(color)` always wins over the colour of a name. The group owns the size of its avatars |
| U9 ButtonGroup | `ButtonGroup` with `ButtonGroupMode` ACTIONS / SINGLE / MULTIPLE (`of`, `single`, `multiple`). Inner corners are square and borders shared, set by the group on its buttons. `onChange(Integer)` for user actions only, setters never emit. SINGLE is a radio group: one tab stop (the chosen button), Left/Right move and choose; the other modes keep one tab stop per button |
| U9 InputGroup | `InputGroup.of(parts...)`, `prefix`/`suffix` take a String (addon style `InputGroup.addon`), an Icon or a Button. One focus outline for the whole group (style `InputGroup` state `focused`, from `isFocusInside`); the TextField/NumberField inside lose their own ring (`AbstractBox.setRingByGroup`) and join their borders (`NumberField` too, its steppers included); two adjacent fields keep one border on the shared side. The group draws the `invalid` ring too (style `InputGroup` state `invalid`) since a part's own ring is suppressed |
| U9 PinInput | `PinInput` of N `PinCell` (default 6) in one tab stop: typing fills and advances, Backspace clears and goes back, Left/Right/Home/End move, paste (Ctrl+V) fills from the first box, digits only unless `alphanumeric`, `secret` shows dots. `onChange(String)` for user actions only, `onComplete(String)` when full, `setValue`/`clear` never emit. A click anywhere in the row (the gaps too) takes the focus |
| U9 Skeleton | `Skeleton.lines(n)` (last line `last-line-width` 60 %), `circle(d)`, `block(w,h)`; shimmer = a gradient band moving with `ThemeManager.animationTime()` (`period` 1500). The timer starts in `measure()`, stops when hidden, disposed or animations off (`onAnimationsChange` asks a layout); plain grey then. Transparent to the pointer, never focusable. `SkeletonLoader.of(skeleton).ready(content)` swaps placeholder and content in place (the hidden placeholder stops its timer: a Skeleton checks that it and its parents are shown, `isShownInTree`; the loader keeps a visibility the application chose for the content). Dark and medieval themes raise the band contrast (`Skeleton` styles) |
| U9 setLeastInside | `AbstractBox.setLeastInside` no longer asks for a layout when the value is unchanged: a widget that sets it at each `measure()` (Avatar, PinCell, SkeletonBar, from the theme) made the real window loop on layouts (frozen display) while the headless tests, which draw a few frames, passed |
| U9 medieval | Pack lines: `Avatar` colours as dyed cloth (`color-0..5`), `Skeleton` band with a trace of gold |
| U1 focus ring | One mechanism: the outline keys in the `focused` state (`@focus`, `@outline-width`). Controls (every Button variant, CheckMark, RadioMark (now round), SwitchMark, Chip, Rating, ColorPicker, Carousel) put it outside the frame at the new metric `focus-ring-offset` 4 (a gap keeps it apart from a filled control); inputs keep their halo at 2 in their margin; tabs and lists/trees/file lists draw it on their frame (offset 0); the Slider around its cursor (`Widget.drawFocusRing`, its old `focus-ring-color` halo is optional, none in the stock themes); a ScrollableWidget on the frame of its view. No per-widget look |
| U1 ring clip | The ring outside the frame takes no room (CSS outline) and no sibling covers it: it has a layer of its own (`onRegenerateFocusRing`), drawn by the window after its whole layer (and by `OverlayMotion` after each popup/popover/toast), in the widget grown by `focusRingOverflow()`, cut by the ring rect of `DrawProperty`. Tight containers cut only the clip (`clipOf` = `withLimitKeepingRing`); ScrollView, Menu, popups cut the ring too (`withLimit`). A ScrollableWidget in GAME mode draws none. (A first version widened the parents' clips: dropped after review, it let content spill and a sibling drawn later covered the ring.) `setFocus`/`releaseFocus` ask for a redraw themselves: a widget without its own `onGetFocus` (ColorPicker, Select, Carousel) showed no ring in a real window |
| U1 pointer | ColorPicker and Carousel join the rule "a click gives the focus without the ring" (`hidesFocusRingOnPointer`) |
| U1 NumberField wheel | Already there and kept: a focused NumberField steps one per notch (up adds), clamped, `onChange`; unfocused the wheel scrolls the ScrollView around. Same rule as Slider; now tested end to end and in the guide |
| U1 TabView lines | The stray vertical lines came from the contour of a one-sided border: at a sharp corner where the band's two sides differ, `CompositingDrawing.buildContour` moves the end points along one side only |
| U1 TabView slots | `afterTabs(widget)` (in a Row with the strip: the strip is as wide as its tabs at most, so the slot follows the last tab, then stays at the strip's right end while the tabs scroll) and `barEnd(widget)` (far right). Plain tab stops after the tab of the bar (after the page with the bar at the bottom); `null` empties a slot. No style of their own: the application's widgets keep theirs |
| U1 TextArea tabs | `insertsTabs(boolean)`, default false. On: Tab types `\t` (over a selection too), a pasted `\t` is kept (else 4 spaces, as before); Shift+Tab always moves the focus back (never types); the way forward is Escape then Tab (Escape arms the next Tab to leave, any other key disarms; armed when the key reaches the focused widget, before the window's shortcuts and the Escape that closes a popover; a click or a focus change disarms); Ctrl+Tab stays TabView's. A `\t` is drawn to the next stop, every 4 spaces (`TextAreaText.advance`: click, wrap, cursor, selection follow) |
