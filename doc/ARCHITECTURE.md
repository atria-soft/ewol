# Architecture (for who modifies ewol)

To use ewol, read [GUIDE.md](GUIDE.md). This file, [PITFALLS.md](PITFALLS.md) and [API_CONVENTIONS.md](API_CONVENTIONS.md)
are for who changes ewol itself.

## Class hierarchy

```
EwolObject                    -- Base object with naming, parent tracking
  Widget                      -- Base widget (position, size, focus, events: WidgetEvent / onX / subscribe, shortcuts)
    CompoundWidget            -- Built from a part of its own (protected setPart / getPart): no setContent / add / remove
      SingleContainer         -- Single child widget container: the part is the application's (content / getContent / clearContent)
        ScrollView            -- Scrollable single-child container with scrollbars (grows and stretches by default)
        RadioButton           -- A RadioMark and any widget
        PopoverTrigger        -- Shows a Popover while its child is hovered or focused
      AbstractBox             -- The look of a box (border/padding/margin/color/radius drawing) around a part of its own
        Box                   -- A container of one child with that look (content(w), Box.panel(child))
          Button              -- Clickable button (contains a sub-widget, typically Label)
          Popup               -- A frame over the window, an Overlay (show / close(CloseResult) / onClose)
            Dialog            -- Structured dialog (title bar + content + footer buttons), confirm / alert / prompt
              PromptDialog    -- A dialog that asks for a text (Dialog.prompt); refuses setContent (a dialog)
        TextField             -- Text input field (invalid state)
        TextArea              -- Text of several lines: its part is a TextAreaView (below), its lines a TextAreaText (wrapped
                                 per paragraph, a key re-wraps its paragraph only); TextEditing: what it shares with TextField
        Section               -- Grouping container with border, legend, optional icon and checkbox (add(w...) fills its body)
        Select                -- Dropdown / ComboBox
        ColorPicker           -- A button showing a color, opens the ColorPickerDialog
        CheckMark, RadioMark  -- The marks of CheckBox and RadioButton
        SwitchMark            -- The track and knob of a Switch (the knob slides with the theme's `knob` transition)
        KeyField              -- A key binding: waits for a key (capturesKeys), shows its KeyChord as ShortcutBadges
        Badge                 -- A count or a word on a pill (a Label part; BadgeVariant picks the style); no focus
        Chip                  -- A tag: a text and an optional cross (Icon), selectable, removable; the chip sees the click first
        Rating                -- Stars from 0 to n, drawn (no part): hover preview, click, keys, half stars
        Avatar                -- A disc: a picture or initials (Label part), color from the name; the presence dot is drawn over
        PinCell               -- One box of a PinInput (package-private, a Label part; the PinInput owns the focus)
        SkeletonBar           -- One grey shape of a Skeleton (package-private); the band is its background gradient
      InputGroup              -- A field with parts: joins their corners and draws one focus ring around all of them
      ButtonGroup             -- Attached Buttons: plain actions, single choice (one tab stop, arrows) or multiple
      AvatarGroup             -- Avatars overlapping in an OverlapRow (package-private MultiContainer), "+N" for the rest
      PinInput                -- A code of N boxes (PinCell): typing, Backspace, arrows, paste; one tab stop
      Calendar                -- A month grid on java.time (CalendarCell: a day, a weekday, a month or a year; DateRules: min, max,
                                 forbidden; DateLocale: the region of the language for the week and the pattern); in-calendar lists
                                 of months and years (a Select inside a Popover is unusable); one tab stop, the keys move a cursor
      DateField               -- The base of the fields of a date (public, abstract): a Row [field, clear, calendar button], the
                                 rules, the invalid state, the Calendar in a Popover (the frame takes the press, the buttons and
                                 the DateSegment keep theirs); Escape reaches the popover through Popover's frame
        DatePicker            -- The date as the language writes it (a Label); the calendar opens on a press or a key
        DateInput             -- Typed segments (DateSegment, package-private) in the order of the language; digits, steps, wrap
      Skeleton, SkeletonLoader -- Grey placeholders; the shimmer timer runs only while shown and animated (as Spinner)
      CheckBox                -- Checkbox (CheckMark + Label composite)
      Switch                  -- On/off toggle (SwitchMark + Label composite)
      Spinner                 -- A busy sign (SpinnerMark + Label); its timer (Widget.every) runs only while it is
                                 shown and the animations are on, started from measure(): no timer otherwise
      Form                    -- Rows of a label and its field (final: holds a private Grid)
      NumberField             -- A number: its entry and its step buttons, in a row of its own
      RadioGroup<T>           -- Exclusive selection: one radio per value of type T, in a row or a column of its own
    MultiContainer            -- Multiple children container
      LinearLayout            -- Linear layout (HORIZONTAL or VERTICAL, a runtime property)
        Row                   -- LinearLayout that starts horizontal (Row.create / Row.of)
        Column                -- LinearLayout that starts vertical (Column.create / Column.of)
        MenuBar               -- The bar of buttons that opens the menus (widget.menu)
      Stack                   -- Children on top of each other (the first child is on top: drawn last, hit first)
    Window                    -- Top-level window (content + pop-up stack + popover layer + NotificationManager)
    Label                     -- Text display
    Slider                    -- Value slider with range (cached track + dynamic cursor)
    Image                     -- Image display widget (PNG, JPEG, SVG)
    Icon                      -- SVG icon of the theme, tinted
    SplitPane                 -- Resizable split panel (two children)
    ProgressBar               -- Progress indicator (0.0 to 1.0)
    Spacer                    -- Empty space widget (flex() = grow(1), of(size))
    Grid                      -- Rows from the top, columns by weight
    Menu                      -- A menu (widget.menu), an Overlay
    ScrollableWidget          -- Base for scrollable widgets (scroll management, scrollbars; scrollbarInset() keeps them inside a frame the widget draws)
      ListView<T>             -- A framed list of items of any type: select, activate (rows drawn by the list)
      TreeView<T>             -- Tree view with expand/collapse, columns, indent guides (rows drawn by the view)
      AbstractCellList        -- A list whose rows a subclass draws (the list of the Showcase)
      FileList                -- The file list of FileChooser (meta.filechooser)
      TextAreaView            -- The scrolled inside of a TextArea (package-private): draws its visible lines only, the
                                 wheel and the scrollbar of ScrollableWidget, gives the clicks to the area
  meta/
    ColorPickerDialog         -- Color picker dialog (extends Dialog, pure Java)
    colorpicker/              -- Its parts: ColorPlane, ColorStrip, ColorPreview, ColorSwatches, ColorField, HsvColor, ColorHex, RecentColors
    FileChooser               -- File browser dialog (extends Dialog, pure Java)
    SelectPopup               -- Selection popup (frame + SelectList), an Overlay
    Popover                   -- Content with an arrow next to an anchor, in its own layer, an Overlay
    SelectList                -- The rows of a select: one widget drawing the visible rows
Not widgets: Overlay (show(), show(Window), close(CloseResult), onClose), CloseResult (CONFIRMED, CANCELLED),
TreeNode<T>, TreeColumn, TreeCellRenderer, TreeColumnAction<T>, SelectListModel, Toast (drawn by the window's
NotificationManager).
```

## Key packages

| Package | Description |
|---------|-------------|
| `org.atriasoft.ewol` | Main entry point (`Ewol`: `init`, `run`, `runLater`, `every`, `setUiScale`, `prepareFont`, `cacheOnDisk`, `isDebug`), `Padding`, `DrawProperty` |
| `org.atriasoft.ewol.widget` | All widgets, and `Alignment` (where a widget sits in its slot) |
| `org.atriasoft.ewol.widget.meta` | Composite widgets (`FileChooser`, `SelectPopup`, `ColorPickerDialog`, `Popover`) |
| `org.atriasoft.ewol.widget.menu` | Menu system (`Menu`, `MenuItem`, `MenuBar`, `MenuSeparator`, `ShortcutBadge`) |
| `org.atriasoft.ewol.widget.notification` | Toast notification system (`NotificationManager`, `Toast`, `ToastType`, `ToastConfig`) |
| `org.atriasoft.ewol.context` | `EwolApplication`, `EwolContext`, `InputManager` |
| `org.atriasoft.ewol.object` | `EwolObject`, `ObjectManager` |
| `org.atriasoft.ewol.event` | `WidgetEvent` (the events of the widgets), `Subscription`, `EventInput`, `EventEntry`, `EventShortCut`, `KeyChord` (the value of a `KeyField`), `EventTime` |
| `org.atriasoft.ewol.render` | The draws through gale's render API: `UiFrame` (the window pass in segments and the scope of the widget being drawn: viewport, scissor, projection, camera; it draws through the render API alone), `UiShapes`, `UiImages`, `UiText` |
| `org.atriasoft.ewol.compositing` | Rendering: `CompositingText`, `CompositingImage`, `CompositingSVG`, `CompositingGC`, `CompositingDrawing`, `CompositingIcons` |
| `org.atriasoft.ewol.resource` | `ResourceColorFile`, `ResourceFontSvg`, `ResourceTexturedFont`, `OwnedResources` |
| `org.atriasoft.ewol.theme` | `ThemeManager`, `Theme`, `Style`, `StyleDefinition`, `StyleState` |
| `org.atriasoft.ewol.testing` | `HeadlessUi`: the public driver of a window in a test, without a screen |
| `org.atriasoft.etranslate` | `ETranslate`: the translations |
| `org.atriasoft.ewol.internal` | Internal: `WidgetInternals` (the bridge to the internals of a widget for the context, the overlays of other packages, `HeadlessUi` and the tests), `UiLoop` (the UI thread, the tasks of `runLater`, the timers of `every`, the frame tick of ewol's widgets), `OwnerListeners`, `JsonHelper` (the JSON of the themes, the color files and the translations) |

## Files

```
ewol/
  src/main/org/atriasoft/ewol/   -- the code (packages above)
  src/resources/resources/ewol/  -- built-in resources: theme/*.json, theme/icon/*.svg, translate/ewol/*.json, fonts, shaders
  src/test/test/atriasoft/ewol/  -- the tests of ewol
  src/test/guide/                -- the examples of doc/GUIDE.md and their tests (GuideExamplesTest, ReferenceTest)
  samples/                       -- the Showcase (a Maven project of its own, built by tools/showcase.sh)
  tools/                         -- gen-fluent.py, showcase.sh, author-render.sh, the migration tools of the API lots
  doc/                           -- GUIDE.md (users), REFERENCE.md (generated), THEMES.md, I18N.md; this file, PITFALLS.md, API_CONVENTIONS.md
```

## Writing a widget inside ewol

The user side is in GUIDE.md §16 (a drawn widget, a compound widget). Inside ewol:

| Method | When to override |
|--------|------------------|
| `measure()` | Set `minSize` / `maxSize` from the content, in pixels of the screen (`px(...)`) |
| `onLayout()` | The size was set by the parent: place the children (`placeChild`) |
| `onRegenerateDisplay()` | Rebuild what is drawn (compositing), when `consumeRedraw()` is true |
| `onDraw()` | Draw the compositing objects |
| `onEventInput(EventInput)` | Mouse and touch (`inputId` 1 left, 0 a move, 4/5 the wheel) |
| `onEventEntry(EventEntry)` | Keyboard, while the widget has the focus |
| `onGetFocus()` / `onLostFocus()` | Focus state changes |
| `getStyleState(boolean disabled)` | Add `StyleState.HOVER`, `PRESSED`, `CHECKED`, `INVALID` (call `super`) |
| `onThemeChange()` | Drop a cache built from theme values |
| `getChildren()` | The widget holds widgets outside `SingleContainer`/`MultiContainer`: give them, in layout order, and be their parent (`setParent(this)`), or Tab never reaches them |
| `collectTabStops(List)` | The children make a single tab stop (a radio group): add only the one Tab stops on |
| `capturesKeys()` | True while the focused widget records a key (`KeyField`): `EwolContext.onKeyboard` gives it every key first (`WidgetInternals.captureKey`), before F12, the window's shortcuts, the menus and Tab |

- **Compositing**: `CompositingText` (`setPos`, `print`, `printDecorated` for markup), `CompositingGC` (rectangles,
  lines, rounded frames), `CompositingImage` / `CompositingSVG` (one quad), `CompositingIcons` (many tinted icons of
  the theme in one draw call, from a shared `IconAtlas`). Each has `clear()`, then its calls, `flush()` (upload), and
  `draw()` in `onDraw()`.
- **Letters**: a `ResourceTexturedFont` (one font at one size) shows a `FontAtlas`, the picture and the measures of its letters.
  The usual letters are drawn together, by several threads (`FontAtlas.draw`), and sent to the card once; a letter added
  later (`FontAtlas.add`) is sent alone with the picture, and the texts are laid out again only when the picture grew, their
  coordinates in it having changed. `FontAtlases` keeps the atlases no text shows (32 MB), prepares them ahead
  (`Ewol.prepareFont`) and finds them on disk. `FontFiles` reads each font file once for all the sizes. A letter that an atlas
  from the disk lacks is drawn at a later frame, once another thread has read the font files again.
- **Pictures of the SVG**: `CompositingSVG` takes them from `SvgRenders`, which keeps them by (text, width, height): 32 MB in
  memory with their texts, and on disk. An SVG that depends on something else than its text (a letter, an image, another
  file) is drawn each time.
- **On disk** (`internal/DiskCache`, off until `Ewol.cacheOnDisk()` or `-Dewol.cache=FOLDER`): one file for each picture, named by
  a digest of all that makes it: the content of the font files, the size, and the code of the renderer (its class files) with the
  version of Java. A change of any of them gives another name, so nothing is ever out of date (the letters of a font keep the
  name they were made with: a font file replaced while the program runs gets none of them). The files not used for the longest
  time leave so that the folder stays under 128 MB: it is looked through before the first file written, then every 16 MB. A file is
  written beside and moved into place, and read with its length and its digest checked: a spoiled one is drawn again. **What
  changes how a letter or an icon is drawn must be in that digest**: a new class of the renderer goes in the list of
  `FontAtlases.Renderer` or `SvgRenders.Renderer`.
- **A custom container** extends `SingleContainer` or `MultiContainer` (they parent the children). From another
  package, the internals of a child are reached through the protected static helpers of `Widget`:
  `measureChild(child)` in `measure()` then `child.getMeasuredMinSize()`; `placeChild(child, origin, size)` or
  `placeChildInSlot(child, slotOrigin, slotSize, fillX, fillY, inherited)` in `onLayout()`; `drawChild(child,
  displayProp)` and `regenerateChild(child)` when it draws them itself. `getDefaultChildAlign()` is what it gives its
  children without an `align`.
- `getAskedMinSize()` / `getAskedMaxSize()` are the sizes the application asked (`width`, `minWidth`...), in pixels of
  the screen; `getContentAlign()` where the content goes in the widget's area.
- **Fluent methods**: every concrete widget overrides the fluent methods it inherits (`grow`, `padding`, `gap`...) so
  that a chain keeps its type. The overrides are generated in a block at the end of the class by
  `python3 tools/gen-fluent.py`; `FluentTypingTest` fails when one is missing. Run it after adding a widget class or a
  fluent method (public, non-static, returns its own class) to a base class. An application can run it on its own
  classes: `python3 ewol/tools/gen-fluent.py myapp/src/main --also ewol/src/main`.
- Texts the user reads come from `translate/ewol/EN.json` and `FR.json` (`ETranslate.tr`); colors, borders and
  paddings from the theme (THEMES.md, "A custom widget").

## Keyboard focus

Tab gives the focus to the next **tab stop**, Shift+Tab to the previous one, in the order of the tree, after the last
the first.

- **Stops**: the form widgets of ewol (`TextField`, `TextArea` (Tab types nothing in it, unless `insertsTabs(true)`:
  then Tab types a tab and the way out is Shift+Tab, or Escape then Tab), `NumberField`'s entry, `ColorField`, `Button`, the `CheckMark` of
  a `CheckBox`, the `SwitchMark` of a `Switch`, `KeyField`, a `RadioGroup` as one stop, a lone `RadioMark`, `Select`,
  `Slider`, `ColorPicker` and its controls,
  `TreeView`, `ListView`, `AbstractCellList`, the `FileList` of `FileChooser` and, with `folderTree(true)`, its folder
  tree, which comes first: the `SplitPane` of the chooser holds the tree, then the list). Skipped: what is hidden, disabled or
  destroyed, the step buttons of a `NumberField`, the close button of a `Dialog`, the buttons of a `MenuBar`. A widget
  of an application is no stop unless `tabStop(true)`: a game view keeps Tab.
- **Scope**: the pop-up on top (a dialog is modal), else the content of the window; inside a popover, the popover
  (`Window.getFocusScope`).
- **Who has Tab first**: a focused widget that records a key (`capturesKeys()`, a `KeyField` waiting), then the
  window's shortcuts, then the focused widget and the widgets around it
  (`systemEventEntry`, the outermost first). Only a Tab nobody used moves the focus
  (`WidgetManager.focusTraversalKey`, called by `EwolContext.onKeyboard`).
- **From where**: from a tab stop, or from a pop-up just opened. From nothing or from the window, only with
  `Window.tabFromNothing(true)`.
- **Where it lands**: `focusKeepFromKeyboard`: a `PopoverTrigger` opens its popover, each `ScrollView` around the stop
  scrolls to show it. A stop that the commit of the field disables, hides or removes is passed over.
- **A pop-up that closes** gives the focus back to the widget that had it when it was shown, if it is still shown and
  enabled in what is now on top; else to the pop-up under it. A popover does the same, or leaves nobody focused.
- API: `WidgetManager.focusNext()` / `focusPrevious()`, `Widget.isTabStop()`, `Widget.collectTabStops(List)`,
  `Widget.getChildren()`. `FocusTraversalTest` checks the rules.
- gale must hand Tab over (the SDL3 window does; the AWT window, removed by lot S5.6 of gale, had to turn its focus traversal off: PITFALLS.md).
- **The ring**: `Widget.isFocusRingShown()` (the focus, and not from a click on a widget whose
  `hidesFocusRingOnPointer()` says so) sets the `focused` state; the theme draws it, by one mechanism: the outline
  keys, drawn by `AbstractBox.drawOutline` for a box, by `Widget.drawFocusRing(painter, start, stop, radius)` for the
  others (the cursor of a `Slider`, the frame of a `ScrollableWidget`), both from the hook
  `onRegenerateFocusRing(layer)`. The ring has a layer of its own (a `CompositingGC` of the widget, built after
  `onRegenerateDisplay` when the widget is rebuilt or its ring shows or hides). It takes no room and no sibling covers
  it: `systemDrawWidget` only notes it, and the window draws it after its whole layer (`Window.systemDraw`, and
  `OverlayMotion` after each popup, popover and toast, inside their motion), in the widget's coordinates. Its clip is
  the widget grown by `focusRingOverflow()` (kept when the ring is built), cut by the **ring rect** of
  `DrawProperty` (`ringOrigin`, `ringSize`): a container that holds its children tight (`systemDrawWidget`,
  `MultiContainer`, `CompoundWidget`, `SplitPane`) cuts only the clip (`clipOf`, `withLimitKeepingRing`), a scrolled
  view and an overlay cut both (`withLimit`). A new container uses `clipOf`; one that scrolls, `withLimit`. A
  `ScrollableWidget` in `GAME` mode draws no ring (its projection is the game's).
  `setFocus` and `releaseFocus` ask the widget to draw again (`requestRedraw`): a widget needs no `onGetFocus` of its
  own for its ring (the window builds again only the widgets that ask; a color picker and a select showed no ring
  before). `FocusRingDrawTest` checks that each kind draws its ring on its layer, over a touching neighbour, that the
  parents' clips stay tight, that a scrolled view cuts it and that a game view draws none.
- **A held key** comes from gale as one `down`, its `downRepeat`s, then one `up` at the real release (never a release
  in between). The context forwards a repeat as a `down` with `repeat` set, to the focused widget only when it edits
  or moves (`EwolContext.takesRepeat`): a key the widget edits a text with, an arrow, Page Up/Down, Tab, or any key
  for a widget that asked for every repeat (`setKeyboardRepeat(true)`, a game view; off by default). Enter, Space and
  Escape act once per real press (a button, a list, a menu); a submit on Enter ignores `event.repeat()`.
  `KeyRepeatTest` checks it.

## Tests

- `lourd -c mvn -o test -Dtest=FooTest` for one class (see the root `CLAUDE.md` for the JDK and `lourd`); the whole
  suite runs headless, in one JVM, with `-ea` (debug mode) and `ewol.lang=en`.
- `HeadlessUi` drives a window (`src/main/.../testing`); `EwolTestContext.init()` starts the same context for the
  tests that build widgets without a window.
- `GuideExamplesTest` and `ReferenceTest` (`src/test/guide`) keep the guide and the reference true to the code:
  `-Dewol.guide.update=true` writes the examples into GUIDE.md and regenerates REFERENCE.md.
- `PublicSurfaceTest` and `FluentTypingTest` check the public surface of the widgets.
