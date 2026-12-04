## Try it

`ewol/tools/showcase.sh` compiles ewol and starts the Showcase: one window with a page for the buttons and themes,
a form, dialogs, the file chooser, the color picker, lists and trees, popovers, tooltips and toasts, a switch of
theme (light, dark) and of language (English, French), and the keys to try on each page. Options:
`--theme=dark`, `--lang=fr`, `--page=form`, `--start-dir=PATH`. Its code (`samples/.../Showcase*.java`) is a
working example of each widget below.

## Widget Properties (common to all widgets)

All widgets inherit from `Widget` and share these properties.

### The layout model

One model, the same in every container. A parent hands each child a **slot**; the child says three things:

| Property | Setter | Fluent | Description |
|----------|--------|--------|-------------|
| grow | `setGrow(float)` | `.grow()` / `.grow(weight)` | Takes a share of the free space **along the parent's axis**, by weight. 0 by default for every widget, `Button` included: a button is at its natural size. `Spacer.flex()` is `grow(1)` |
| stretch | `setStretch(boolean)` | `.stretch()` / `.stretch(b)` | Fills the slot **across** the axis. Off for controls (`Button`, `Label`, `TextField`, `NumberField`, `RadioGroup`...); on for layouts (`LinearLayout`, `Row`, `Column`, `MenuBar`, `Stack`, `Grid`, `SplitPane`, `Section`, `ScrollView`) and for lists and trees |
| align | `setAlign(Alignment)` | `.align(a)` | Where it sits in its slot when the slot is larger than the widget |

- **A container's own `align`** places its group of children when nothing grows, and is the default `align` of its
  children. Defaults: `Row` LEFT (on the left, vertically centered), `Column` TOP_LEFT, `Grid` LEFT (a cell: left,
  vertically centered, a label next to an entry), `ScrollView` TOP_LEFT, `Box`, `Stack`, `SingleContainer`, `Window`,
  `Dialog` and `Popup` CENTER.
- **Containers without an axis** (the content of a `Window`, a `Box`, a `Stack`, a `Grid` cell, the content of a
  `ScrollView` or `Dialog`): `grow` and `stretch` both mean "fill the slot".
- **Split panes**: each of the two panes is a slot; its child fills it when it grows or stretches, else it keeps its
  natural size and sits in the pane by the `align` of the split pane (CENTER by default), within its least and largest
  sizes and its percent of the pane.
- **Container properties**: `gap` and `padding` (floats, logical pixels) and `align`.
- **Lists, trees, scroll views and split panes grow and stretch by default**: they share out the room they have, never 0x0.
- **Nothing propagates up.** A container grows only when it is told to: a `Column` of growing children is not
  growing itself. (`expand` propagation, `expandIfFree` and `lockExpand` are gone.)
- The free space is shared by weight, no child goes over its max size, and what is left is placed by the container's
  `align`. Sizes are rounded up to whole pixels (a text 63.7 px wide gets 64).

```java
Row.of(Label.create("Name"), TextField.create().grow(), Button.create("Go"));  // the field takes the free width
Column.of(header, ScrollView.create().content(list), footer);                // the scroll view takes the free height
Column.of(a, b).align(Alignment.CENTER);                                     // nothing grows: the group is centered
```

### Sizes and units

Every public size is a `float` in **logical pixels**:

| Property | Fluent | Description |
|----------|--------|-------------|
| min width / height | `.minSize(w, h)`, `.minWidth(w)`, `.minHeight(h)`, `.clearMinSize()` | The least size; 0 = unset |
| max width / height | `.maxSize(w, h)`, `.maxWidth(w)`, `.maxHeight(h)`, `.clearMaxSize()` | The largest size; `Float.MAX_VALUE` by default |
| width / height | `.width(w)`, `.height(h)` | A fixed size: it wins over the content and over min and max; 0 = unset |
| width / height percent | `.widthPercent(p)`, `.heightPercent(p)` | A percent of the slot the **parent** hands out (a row: its width; a box: its inside), never of the window |

The least size wins over the largest. `gap`, `padding`, borders, corner radii, icon and image sizes and font sizes
are logical pixels too.

**The UI scale.** `Ewol.setUiScale(float)` (1 by default, clamped to 0.25 .. 8) multiplies every logical size of the
application **and of the theme**: sizes, gaps, paddings, borders, radii, fonts, icons. Changing it at runtime lays
the window out again and redraws it. A game offers it as a "GUI size" option. The layout and the drawing work in
pixels of the screen, so a 3D view that calls `OpenGL.setViewPort` with its widget's origin and size stays right.

`Dimension2f`, `DimensionInsets`, `DimensionBorderRadius`, `Distance` and `Vector2b` left the widget API; the physical
units (mm, cm, in, pt, %) are gone from widgets.

**Debug.** With `-Dewol.debug=true` (or `-ea`), a widget laid out at 0x0 while it has content logs one warning, with
the place where it was created. That is the sign of a parent that hands it no room: give it `grow()` or `stretch()`.

### Other properties

| Property | Setter | Fluent | Description |
|----------|--------|--------|-------------|
| visible | `setVisible(boolean)` / `isVisible()` | `.visible(b)` | Shown by default; `false` hides it (its size is taken out of the layout) |
| focusable | `setFocusable(boolean)` / `isFocusable()` | `.focusable(b)` | May take the focus |
| tooltip | `setTooltip(String)` | `.tooltip(text)` | A small card shown when the pointer rests on the widget (see Tooltip below); null or empty removes it |
| tab-stop | `setTabStop(boolean)` | `.tabStop(b)` | Tab and Shift+Tab stop on it (see below); on for the fields, buttons, lists of ewol, off for any other widget |

### Migrating an old call site

A migration tool, `tools/migrate-layout/migrate-layout.sh`, rewrites the call sites and lists the ones it cannot
decide (downstream pending). By hand:

| Old | New |
|---|---|
| `expand` on the parent's axis | `grow()` |
| `fill` across (or expand + fill across) | `stretch()` |
| expand / fill in a parent without an axis | `grow()` or `stretch()` |
| `gravity(Gravity.X)` | `align(Alignment.X)` |
| `setMinSize(new Dimension2f(new Vector2f(w, h)))` | `minSize(w, h)` |
| `minSizePixelX(w)` | `minWidth(w)` |
| a percent `Dimension2f` | `widthPercent` / `heightPercent` (now of the parent's slot) |
| `lockExpand` | nothing |
| `Grid.add(col, row, w)` | `add(w, row, col)`; rows now go top-down |
| `Box.padding(DimensionInsets)` | `padding(float...)` or `setPadding(Insets)` |
| `Icon.iconSize(Dimension2f)` | `iconSize(float)` |
| `minSize` on a `Box` (and `Button`, `Select`, `TextField`...): the inside | the whole box: add the padding, border and margin to keep the old size |

### Accessors and fluent chains

Every property has JavaBean accessors, `getX()` / `setX(v)` / `isX()` for a boolean (no `Property` in the name),
and one fluent method `x(v)` that returns the concrete type of the widget, so a chain never loses it:

```java
Button.create("OK").grow().onClick(() -> save());                       // Button all along
TextField.create().text("x").stretch().onChange(v -> check(v));          // TextField all along
label.setText("two");  label.getText();   button.setVisible(false);  button.isVisible();
```

Booleans are positive: `visible(false)` hides, `focusable(false)` takes the focus out, `setChecked(true)` /
`isChecked()` for a `CheckBox`, `RadioButton`, `Button` and `Section`. `isDisabled()` is the state of the widget and of
the widgets that hold it, `isSelfDisabled()` the flag of the widget alone. `getStyle()` is the resolved `Style`,
`getStyleName()` / `setStyleName(name)` / `style(name)` the name an application gave.

### Timers: `widget.every` or `Ewol.every`

A widget that refreshes itself (a clock, a view that animates) starts its timer with
`widget.every(Duration, Runnable)`, which returns the `Subscription` that stops it:
`view.every(Duration.ofMillis(100), view::requestRedraw)`. The widget holds the timer as it holds its listeners, the
loop holds it only weakly, so nothing keeps the widget alive: a widget nobody holds is collected with its timer, and
`dispose()` stops it. The action runs on the UI thread, and only while the widget is in the window that is displayed
(not hidden, not taken out of its parent): out of it the timer waits and runs again, once, when the widget is back.
`Ewol.every(Duration, Runnable)` is for what lives as long as the application (a poll, a clock of the title bar): it
holds its action, so what the action captures, until `unsubscribe()`; never use it for an action that refreshes a
widget.

### Alignment values

`Alignment.CENTER`, `LEFT`, `RIGHT`, `TOP`, `BOTTOM`, `TOP_LEFT`, `TOP_RIGHT`, `BOTTOM_LEFT`, `BOTTOM_RIGHT`. The names
read on the screen (`TOP` is the top of the slot) although the y axis goes up.

## Keyboard focus: Tab and Shift+Tab

Tab gives the focus to the next **tab stop** and Shift+Tab to the previous one, in the order of the tree (the
order of the layout), after the last the first. The tab stops are the widgets of ewol that a form is made of:
`TextField` (and `NumberField`'s entry, `ColorField`), `Button`, the box of a `CheckBox` (`CheckMark`), a `RadioGroup` (one
stop: the radio that has the focus, else the one checked, else the first; the arrows move in the group), a lone
`RadioButton` (`RadioMark`), `Select`, `Slider`, `ColorPicker`, the colour square and strips (`ColorControl`),
`TreeView`, `AbstractCellList`, the file list of `FileChooser`. Skipped: what is hidden, disabled or destroyed, a widget
in a hidden or disabled one, the step buttons of a `NumberField` (its arrows step it), the close button of a
`Dialog` (Escape closes), the buttons of a `MenuBar` (the pointer opens a menu, the arrows walk the bar). A widget
of an application is **no tab stop** unless it asks (`tabStop(true)`): a game view that takes the focus keeps Tab.

- **Scope**: the pop-up on top when there is one (a dialog is modal: Tab never leaves it, a focus left below it
  goes into it), else the main widget of the window; inside a popover, the popover (`Window.getFocusScope`).
- **Who has Tab first**: the window's shortcuts (`onEventShortCut`), then the focused widget and the widgets
  around it (`systemEventEntry`, the outermost first): a widget that wants Tab (an entry that completes, a
  multi-line text) uses it in `onEventEntry` and nothing moves. Only a Tab nobody used moves the focus
  (`WidgetManager.focusTraversalKey`, called by `EwolContext.onKeyboard`).
- **From where**: only from a tab stop, or from a pop-up of the window itself (a dialog just opened: Tab goes
  to its first field, Shift+Tab to its last). The window (the focus when nothing asked for it), nothing, or a
  game view that has the focus gets Tab as any other key, a `CHARACTER` `'\t'` with Shift in `KeySpecial`.
  A form application turns on `Window.tabFromNothing(true)` (off by default, games keep Tab): from the window
  or from nothing, Tab then goes to the first stop and Shift+Tab to the last.
- **Where it lands**: on behalf of the keyboard (`focusKeepFromKeyboard`): a `PopoverTrigger` opens its popover,
  each `ScrollView` around the stop scrolls the least that shows it (`scrollToShow`). A stop that the field left
  disables, hides or removes (its commit on the loss of the focus) is passed over: the next one takes it; when
  none can, the field keeps the focus, else the default focus: Tab never leaves the focus nowhere.
- **A pop-up that closes** (`close()`, `closeTopPopup()`, or destroyed) with the focus in it gives it back to the
  widget that had it when it was shown, if that widget is still shown and enabled in what is now on top (the pop-up
  under it, or the main widget when it was the last one); else to the pop-up under it. Tab goes on from there.
  A popover that closes (`close()`, `Window.closePopup(popover)`, destroyed) does the same with the widget that had the
  focus when it was shown: if that widget is not shown any more, nobody has the focus (the keys never go on to a field of a
  popover nobody sees). A `Menu`, a `SelectPopup` and a `Toast` follow: the first two are pop-ups, a toast takes no focus.
- Control, Alt or Meta held (Ctrl+Tab): left to the application. A held Tab repeats the move.
- API: `WidgetManager.focusNext()` / `focusPrevious()` (same rules, from code), `Widget.isTabStop()`,
  `Widget.collectTabStops(List)` (the stops of a widget in the order of the tree: a widget whose children make a
  single stop overrides it, as `RadioGroup`), `Widget.getChildren()` (the children the traversal walks: a
  widget that holds widgets outside `SingleContainer`/`MultiContainer` overrides it and sets itself as their parent, or Tab
  never reaches them).
- gale must hand Tab over: AWT keeps Tab and Shift+Tab for its own focus traversal unless the canvas turns it off
  (`setFocusTraversalKeysEnabled(false)`, see PITFALLS.md).

## Widget Reference

### Window

Top-level window, shown with `app.show(window)` (`EwolContext.show`: it takes the place of the window shown before, its
title becomes the application's, and its `size(w, h)` the size of the window of the system). Built (as every widget)
once the context exists: in `onCreate` or later, never in `main()` nor in a static field (an `IllegalStateException`
says so). The whole `main` of an application without lifecycle callbacks:

```java
public static void main(final String[] args) {
	Ewol.run(args, app -> app.show(Window.create("Users").size(800, 600).content(usersScreen())));
}
```

`Ewol.run(args, app -> ...)` calls `Ewol.init()` itself; an application that needs `onPause`, `onResume`... implements
`EwolApplication` (every method but `onCreate` has an empty default) and starts with `Ewol.run(args, application)`.

```java
// Setter API
Window w = new Window();
w.setTitle("My App");
w.setContent(mainLayout);          // Set main content
w.showPopup(pauseScreen);            // a widget that is no overlay, on top (an overlay: overlay.show(), see Popup)
w.closeTopPopup();                   // the one on top goes (an overlay closes CANCELLED: its onClose runs)
w.closePopup(pauseScreen);           // any of them, wherever it is in the stack, or a Popover (false when not shown here)
w.getPopupCount(); w.isPopup(widget);
w.notifications().info("Saved", "map.emap");   // the toasts of the window (never null, see Toast)

// Fluent API
Window.create("My App").size(800, 600).content(mainLayout);   // size: the window of the system, logical px
new Window().tabFromNothing(true);  // a form: Tab from nothing goes to the first field (off: a game keeps Tab)
```

When a pop-up closes, the focus goes back to the widget that had it before, if that widget is still shown and enabled
in what is now on top (the dialog below, or the main tree when no pop-up is left); else to the pop-up on top.

### Row, Column and LinearLayout (Layout)

`LinearLayout` is the linear layout container, the main layout widget; its orientation is the `DisplayMode` property,
changeable at runtime. `Row` (horizontal) and `Column` (vertical) are the two subclasses that fix the initial
orientation and carry the factories. A layout stretches across its parent's axis by default. Children are at their
natural size, `grow(weight)` shares the free space along the axis, `stretch()` fills across. Without growth, a
row puts its children on the left, vertically centered, a column at the top left (`align(...)` changes it). The
class javadoc of `LinearLayout` is the reference.

```java
// Factory methods
Row.create()       // horizontal layout
Column.create()    // vertical layout

// Fluent API
Column.create()
    .gap(8)
    .padding(5)
    .add(widget1)
    .add(widget2, widget3)   // varargs

// Shorter: children in the factory, a gap between them, a padding around them
Column.of(title, form, buttons)   // Row.of(...) too
    .gap(8)                            // 8 logical px (rounded to whole pixels) between two children, none before the first or after the last
    .padding(12);                      // 12 logical px around the children

// Push items apart: a flexible spacer takes the free space along the layout's own axis
Row.of(Label.title("Files"), Spacer.flex(), Button.icon("settings", () -> openSettings()));

// A child grows along the axis, stretches across it; the layout's align places the group when nothing grows
Column.of(Label.create("Name"), TextField.create().stretch(), list.grow()).gap(8);
Row.of(a, b).align(Alignment.CENTER);   // a and b centered in the row

// Setter API
LinearLayout s = new LinearLayout(DisplayMode.VERTICAL);
s.add(widget);
s.remove(widget);
s.clear();
```

### Label

Text display. `setText` / `text` take plain text (tags show as typed); `setMarkup` / `markup` take decorated text with HTML-like tags: `<b>bold</b>`, `<i>italic</i>`, `<font color="#FF0000">color</font>`. `TextBase.escapeMarkup(s)` escapes a text to put in a markup.
A new line is `<br/>`: a `\n` in the text breaks no line (the text stays on one line, the `\n` drawn as a missing
glyph), so `"First<br/>Second"`, never `"First\nSecond"`.
The text is markup: a literal `<`, `>` or `&` is written `&lt;`, `&gt;`, `&amp;` (numeric `&#233;` works too), or
`Label.create(Label.escape(plainText))`. Latin-1, Latin Extended and the euro sign are drawn (glyphs are added to the
font atlas on first use). `label.setTextColor(color)` overrides the theme colour.

```java
// Factory
Label.create("Hello")

// Fluent API
new Label("text")
    .text("new text")
    .fontSize(14)             // logical px (times the UI scale); 0 = the theme's
    .autoTranslate(false)     // disable translation of the _T{key} markers (doc/I18N.md)
    .onClick(() -> ...)       // click callback (Label.CLICK)

// Setter API
label.setText("text");        // plain text: "<b>x</b>" shows the tags
label.setMarkup("Hello <b>World</b>");   // text with markup tags (fluent: markup(String))
label.setFontSize(14);   // logical px; wins over the font size of the theme's style

// Ready-made styles of the theme (doc/THEMES.md): larger and bold, or quiet
Label.title("Settings");         // style Label.title
Label.heading("Appearance");     // style Label.heading
Label.muted("Applied at once");  // style Label.muted
```

### Button

Clickable button. Contains a sub-widget (typically a Label).

```java
// Factory methods
Button.create()               // empty button
Button.create("Click me")     // button with label
Button.create("Save", () -> save())      // label and click action
Button.primary("Save", () -> save())     // ButtonVariant.PRIMARY
Button.danger("Delete", () -> delete())  // ButtonVariant.DANGER
Button.icon("settings", () -> open())    // icon only (name in theme/icon/): compact style Button.icon
// the action of these factories may be null (no click listener)

// Fluent API
Button.create("OK")
    .onClick(() -> doSomething())
    .onPress(() -> ...)
    .onRelease(() -> ...)
    .onHoverEnter(() -> ...)       // mouse enters
    .onHoverLeave(() -> ...)       // mouse leaves

// Setter API
Button b = Button.createLabelButton("text");
b.onClick(() -> ...);

// Look (doc/THEMES.md)
Button.create("Save").variant(ButtonVariant.PRIMARY);  // DEFAULT, PRIMARY, SECONDARY, FLAT, DANGER
b.checked(true);                   // "checked" state: selected item, open menu, toggle look
b.setDisabled(true);       // drawn disabled, clicks ignored
```

**Events:** `CLICK`, `PRESS`, `RELEASE`, `HOVER_ENTER`, `HOVER_LEAVE` (no value; `onClick`, `onPress`, `onRelease`,
`onHoverEnter`, `onHoverLeave`): the user's input only.

A button is at its natural size (`grow(0)`, no stretch): give it `grow()` or `stretch()` to widen it. The look comes from the theme (style `Button` and its variants, hover/pressed/focused states). A button
holding only an `Icon` takes the compact style `Button.icon` by itself (its padding with a variant too).
On a background the application set (`setBackground`), its label or icon stays readable
(doc/THEMES.md). The `config` property (a shape file) is deprecated and ignored.

### TextField (Text Input)

Editable text field with cursor, selection, clipboard support.

```java
// Fluent API
TextField.create()
    .text("initial text")
    .placeholder("<i>Type here...</i>")
    .password(true)
    .maxLength(100)
    .regex("[a-zA-Z]*")
    .onChange(text -> System.out.println("Changed: " + text))
    .onSubmit(text -> System.out.println("Enter: " + text))

// Setter API
TextField e = new TextField();
e.setText("text");
e.setPlaceholder("<i>placeholder</i>");
e.setPassword(true);
e.setMaxLength(100);
e.onChange(text -> ...);   // Consumer<String>
e.onSubmit(text -> ...);   // Consumer<String>
e.select(0, 5);                         // select a part (what is typed next replaces it)
e.selectAll();
```

**Events:** `CHANGE` (`String`, `onChange`: the text the user typed or deleted), `SUBMIT` (`String`, `onSubmit`:
Enter). The user's input only: `setText` never emits.

**Enter.** A single-line entry validates its value as it is (a selected text is not replaced), emits
`SUBMIT`, then **lets the key go on**: inside a `Dialog` the default button is pressed once, after the
listeners (so a single Enter commits the field and validates the dialog). An `onSubmit` listener that did
the job of the Enter itself, or had to correct the value (so the user sees it first), calls
`entry.consumeEnter()` while it runs: the key stops there and the button is not pressed (the next Enter,
the value being clean, goes on). `entry.submitPassesToDialog(false)` / `setSubmitPassesToDialog(false)` keeps the Enter for
the entry alone. Do not wire `onSubmit` to the action of the default button: it would run twice.
`NumberField` and the fields of `ColorPickerDialog` consume the Enter when the value was corrected.
A multi-line text widget keeps Enter for the new line.

Shortcuts `ctrl+a` (select all), `ctrl+c`, `ctrl+x`, `ctrl+v` and `ctrl+w` (clean) are caught but do
nothing yet: gale's `ClipBoard` is a stub, and a cut must never erase a selection it did not copy. `ctrl+z`, `ctrl+y`
and `ctrl+shift+z` are caught too (no undo in the field yet): they never reach the Undo of a menu while the field has
the focus.
Give them to the field with `shortcut(keys, action)` once `ClipBoard` works.

Text typed: a printable character typed without Control, or with Control and AltGr (X11 hands AltGr
without Control, Window with it). gale hands a letter typed with Control alone as the letter (Ctrl+Z
comes as `z`): the entry takes it for a shortcut and inserts nothing; Control with the left Alt too.
A key that inserts nothing leaves the selection as it is.

### NumberField

An entry and its two step buttons (`-` and `+`, spin modes in `SpinPosition`) for a number.

```java
NumberField.create()
    .range(0, 4).value(1).increment(0.25).decimals(2)   // 0.00 .. 4.00, shows "1.00"
    .onChange(v -> ...);                                 // Consumer<Double>: 1.0
input.getValue();                                        // 1.0, the number shown
input.requestFocus();                                       // the focus goes to its entry (a dialog opens on the number)
```

**The value is a double**: `decimals` (0 to 18, default 0) is the number of decimals shown and typed; `value`,
`min`, `max` and `increment` are plain numbers (`.range(0, 10).value(2.5).decimals(1)` shows "2.5"). `getValue()` is
the number shown: rounded to the decimals and kept in the range. `increment` is one unit of the last decimal unless
set (`decimals(2)` steps by 0.01). The entry takes a decimal point or comma when typed ("2.5"). A text with more
decimals than `decimals` ("2.5" with none, "1,000": a thousands separator is not read) is `invalid` while typed and
rounded on commit. `NumberField.format(value, mantis)` and `NumberField.parse(text, mantis)` do the conversion of a
scaled `long`.

**Events:** `CHANGE` (`Double`, `onChange`): the user's input only (typing, a step, a key, the wheel); setters never
emit.

**Bad values throw:** NaN, a range with `min` above `max`, `decimals` outside 0..18, an `increment` that is not above 0,
an infinite value, a number that does not fit with the decimals (the field counts in units of the last decimal, at
most about 9.2e18 of them: `range(0, 100).decimals(18)` throws) throw `IllegalArgumentException`.

- **Typing**: a text that is a number inside the range is applied at once (`CHANGE` emitted). Anything else
  (out of the range, too many decimals, "-", "abc", empty) is not applied and puts the entry in the `invalid` style state (red
  border and ring in the themes). The range is enforced on commit: Enter, loss of the focus, a step, `commit()`.
  Out of the range the value is moved into it, not a number the last value is shown again.
  Enter in a dialog: a value that went through as typed is committed (the listeners of `onChange` see it)
  and the default button is pressed after them; a corrected value (out of the range, not a number, decimals
  rounded) only shows the correction, the button waits for the next Enter.
- **Setting by code**: `setValue` / `value(...)` show the value (kept in the range) and emit nothing, nor does a
  change of `min`, `max`, `range` or `decimals` that moves it. The value asked for is kept: `range(0, 10).value(25)`
  shows 10, and a later `range(0, 100)` shows 25. The setters work in any order.
- **Steps**: a step starts from the typed text when it is a number, is clamped to the range and saturates at
  the limits of what the decimals can hold (no overflow). `-` is disabled at the minimum and `+` at the maximum (the focus stays in
  the input).
- **Keys** (focus in the input, taken before the widgets around it): Up/Down one increment, Page Up/Down ten,
  Home/End the minimum/maximum (only when the range has that bound; else they move the text cursor). Tab goes
  from the entry to the next widget: the step buttons are no tab stops.
- **Mouse wheel**: one increment per notch while the input has the focus. An input without the focus does not
  take the wheel, so a ScrollView around keeps scrolling when the pointer only passes over.
- **Press and hold** on `-`/`+`: after 0.4 s the step repeats (every 0.15 s, then faster down to 0.03 s) until
  the button is released, the pointer leaves it or the limit is reached; the click that follows a hold is not a
  step. The repeat runs at each frame (`UiLoop.FRAME`, on the UI thread), connected only while a button is held.

Styles: `NumberField` (the ring of the whole input: `focused` and `invalid` states), `NumberField.entry`,
`NumberField.down`, `NumberField.up` (see THEMES.md).

### CheckBox

Toggle checkbox with label.

```java
// Factory
CheckBox.create("Accept terms")

// Fluent API
CheckBox.create("Enable feature")
    .checked(true)
    .onChange(value -> System.out.println("Checked: " + value))

// Setter API
CheckBox cb = new CheckBox("label");
cb.setChecked(true);
cb.toggle();
cb.isChecked();
cb.onChange(value -> ...);   // Consumer<Boolean>
```

**Events:** `CHANGE` (`Boolean`, `onChange`): the user toggled it. `setChecked` and `toggle` never emit. A click on
the label toggles the box too. `CheckMark`, `RadioMark` and `RadioButton` have `CHANGE` / `onChange` too, and no
click, press or release event.

### RadioButton / RadioGroup

Exclusive selection radio buttons. A `RadioButton` combines a circular `RadioMark` with an arbitrary content widget.
A `RadioGroup<T>` makes the radios and checks one at a time: each radio stands for a value of type `T` (a string, an
enum, a record...), and the value of the group is the value of the radio checked.

```java
// a value and its text (a value alone shows String.valueOf(value))
RadioGroup.<Quality>vertical()
    .add(Quality.LOW, "Low")
    .add(Quality.HIGH, "High")
    .value(Quality.HIGH)                                   // before or after the radios
    .onChange(quality -> settings.setQuality(quality))     // Consumer<? super T>
    .onIndexChange(index -> System.out.println("Index: " + index))

// a radio whose content is any widget
RadioGroup<String> colors = RadioGroup.<String>horizontal()
    .add("pink", coloredLabel)
    .add("home", iconRow);

// Setter API
colors.setValue("home");        // checks the first radio of that value; null unchecks them all
colors.getValue();              // T, null for none
colors.setSelectedIndex(1);
colors.getSelectedIndex();      // int (-1 if none)
colors.getSelectedRadio();      // the RadioButton checked, or null
colors.remove("pink");          // the first radio of that value (false when absent, remove(null) false); it is destroyed
colors.clear();                 // every radio, the selection and what waited for a radio
```

A group holds the radios it made, and keeps track of them: the inherited mutators (`add(widget)`, `add`,
`remove`, `clear`, `replace`, `setChildren`...) throw and name the call to use
(`add(value, widget)`, `remove(value)`, `clear()`), and `getChildren()` is empty (the row of the radios is the group's
own). Unlike the `remove(w)` / `clear()` of a container, which only detach, `remove(value)` and `clear()` destroy the
radios; the widget given to `add(value, widget)` is not destroyed: it stays in the destroyed radio and leaves it when
another container takes it. A radio's
value is never null (null is the value of no radio checked: `getValue()` is null while none is). The selection follows
its radio when another is removed.

**Events:** `RadioGroup.CHANGE` (`onChange(Consumer<? super T>)`: the value of the radio checked),
`RadioGroup.INDEX_CHANGE` (`Integer`, `onIndexChange(IntConsumer)`: its index), `RadioButton.CHANGE` (`Boolean`,
`onChange`). The user's input only: `setValue` and `setSelectedIndex` never emit. An index below -1 throws; an index
past the radios, or a value without radio yet, waits for its radio to be added.

**RadioMark:** Internal circular indicator widget (extends `Box`). Draws an empty circle when unselected, filled dot when selected. Unlike `CheckMark`, clicking always sets to `true` (deselection managed by `RadioGroup`).

**Keyboard:** a `RadioGroup` is one tab stop (the radio checked, else the first one). Up/Left and Down/Right, while a
radio of the group has the focus, check the previous/next radio and move the focus to it, around the group, past
the hidden or disabled ones.

### Section

Grouping container with a legend title, optional icon, and optional checkbox to enable/disable the section. Equivalent to HTML `<fieldset>`.

```java
// Factory
Section.create("General Settings")

// Fluent API
Section.create("Lighting")
    .icon("light")
    .checkable(true)
    .checked(false)
    .add(intensitySlider)
    .add(colorPicker)
    .onCheckedChange(on -> setLighting(on))

// Setter API
Section fs = new Section("title");
fs.setTitle("New Title");
fs.setChecked(true);             // check/uncheck tick; works before checkable(true) too
fs.isChecked();                  // true if no tick
```

**Header order:** [CheckMark] [Icon] Title (left to right).

**Look:** the theme draws a section as a card, its title (style `Section.title`, bold) inside it above the content (`"legend": false`); `"legend": true` puts the title in the border, the classic `<fieldset>`. The `gap` of the style is the room between the title and the content.

**Events:** `CHECKED_CHANGE` (`Boolean`, `onCheckedChange`): the user checked (`true`) or unchecked (`false`) the tick.
`setChecked` / `checked(...)` never emit. `checkable(false)` removes the tick.

**Content visibility:** When the tick is unchecked, the content sizer is hidden via `setVisible(true)`. The layout collapses automatically.

### Slider

Value slider with range.

```java
// Fluent API
Slider.create()
    .range(0, 100)          // min, max
    .value(50)
    .step(1.0)
    .onChange(v -> System.out.println("Value: " + v))     // Consumer<Double>
    .trackColor(Color.GRAY)
    .fillColor(Color.BLUE)
    .cursorColor(Color.WHITE)
    .markers(25, 50, 75)     // marker dots on track (double..., or a List<Double>)

// Setter API
Slider s = new Slider();
s.setMin(0);
s.setMax(100);
s.setStep(1);
s.setValue(50);
s.onChange(v -> ...);   // Consumer<Double>
```

The value, the range and the step are `double`. **Events:** `CHANGE` (`Double`, `onChange`): the user moved the
slider; `setValue` never emits. A negative or NaN step, and a range with `min` above `max`, throw.

**Keyboard** (when it has the focus; a held key repeats): Left/Down decrease and Right/Up increase by a
step (a hundredth of the range without a step), PageDown/PageUp by a tenth of the range, Home/End go to the
minimum/maximum. **Wheel**: one step per notch (Shift: ten), only while the slider has the focus, so that a
`ScrollView` around it keeps scrolling when the mouse passes over it. Gale sends `inputId` 5 for a notch up
(the value goes up) and 4 for a notch down, everywhere (`ScrollView`, `ScrollableWidget`, `NumberField`). The
focused cursor has a ring (`focus-ring-color` of the `focused` state of the style).

### ColorPicker and ColorPickerDialog

`ColorPicker` is the button that shows a color (over a checkerboard, so that a transparent color shows) and opens a
`ColorPickerDialog` on a click. The popup is a dialog built like the picker of a design tool:

- a **saturation/value square** (saturation to the right, value upward) with a ring cursor that shows on light
  and dark colors, a **hue strip** and an **alpha strip** over a checkerboard; dragged with the mouse, moved with the
  arrows when focused (1 % or 1 degree or 1/255; shift: 10 times more). Smooth gradients (vertex colors, no banding).
  The model is hue, saturation, value and alpha (`HsvColor`): dragging to a grey or a black keeps the hue.
- the **old and the new color** side by side (a click on the old one goes back to it);
- the **hex field** (`#RGB`, `#RGBA`, `#RRGGBB`, `#RRGGBBAA`, `#` optional; `#RGB` and `#RRGGBB` keep the current
  alpha): it is not rewritten while typing, shows the `invalid` state while the text is not a color, and takes its
  normal form (`#RRGGBB`, `#RRGGBBAA` when not opaque) when it loses the focus; and the **R, G, B, A fields**
  (0-255, up and down step by 1, shift 10; a text above 255 is invalid until it is fixed);
- the **palette of the theme** (10 cells, the keys `swatch-1`... of the style `ColorPicker.swatches`) and the **recent
  colors** (`RecentColors`: the 10 colors chosen with Select, kept in memory for the session).

```java
ColorPicker.create(Color.CORAL).onChange(c -> ...)     // the swatch button

ColorPickerDialog.create(Color.CORAL)                          // the dialog alone
    .title("Pick a color")                                    // default "Choose a color"
    .confirmLabel("OK").cancelLabel("Cancel")
    .onChange(color -> ...)           // live: every change, to preview it
    .onConfirm(color -> ...)          // Select (or Enter): closes CONFIRMED
    .onCancel(() -> ...)              // Cancel, Escape, the close button: closes CANCELLED
    .show();                          // over the window of the context; show(window) to give it

// Events: CHANGE (Color), CONFIRM (Color), CLOSE (CloseResult, every closing)
picker.pick(color);          // as the user does with a swatch: shows it, emits CHANGE if it is a new color
picker.select();             // as the Select button: closes CONFIRMED
picker.getCurrentColor();    // the color now; getOriginalColor(): the one it was opened on
```

A closed picker can be shown again: it starts from its current color (the "old" half of the preview, what a cancel
gives back).

**Cancel gives the color back.** The popup emits the live colors as the user works, so that a scene can preview
them. On a cancel (Cancel, Escape, the close button) it emits `CHANGE` once more with the original
color if the color had moved, then closes `CANCELLED`: a listener that applied the live colors is back to what it was
without doing anything. `ColorPicker` does it for its own value (it takes the original color back and emits
`CHANGE` with it). A listener that wants a different undo uses `onCancel`. The emitted colors are
rounded to 8 bits per channel (a hex code can say them); the original color is given back as it was.

**Keyboard:** Escape cancels, Enter selects (also from the hex and channel fields, which are put in their normal
form first, through the primary button: once; a hex code or a channel that was not valid is put back to the
color and the Enter stops there); the footer is Cancel then Select (primary).

**Parts** (package `widget.meta.colorpicker`, usable alone): `ColorPlane`, `ColorStrip` (`hue()`, `alpha()`) and
`ColorPreview` work on an `HsvColor` (`setModel`; `CHANGE` / `onChange(Consumer<HsvColor>)`, and `OLD_CLICK` /
`onOldClick` for the preview); `ColorSwatches` (`themePalette(n)`, `colors(n)`, `PICK` / `onPick`); `ColorField` (an
`TextField` with the `invalid` state, `COMMIT` / `onCommit` and `STEP` / `onStep`); `ColorHex.parse/format`;
`RecentColors.push/get`. The old `ColorGradient` (HSL, saturation forced to 1) is gone.

### Select (Dropdown / ComboBox)

Dropdown selection widget: `Select<T>`, one item of a list chosen; the list opens in a popup. The items are any objects
(an enum, a record, a file), each shown as its text: `String.valueOf(item)` by default, `itemText(function)` otherwise.
The value is the item chosen.

```java
// Factory methods: the type comes from the items
Select<String> color = Select.create("Red", "Green", "Blue");
Select<Quality> quality = Select.create(Quality.values()).itemText(Quality::label).value(Quality.HIGH);
Select<File> file = Select.create(files).itemText(File::getName);
Select<String> later = Select.<String>create();            // no item yet: give the type

// Fluent API
Select.create("Red", "Green", "Blue")
    .value("Green")                       // the item chosen (or selectedIndex(1))
    .placeholder("Choose a color...")     // shown while nothing is chosen
    .onChange(color -> ...)               // Consumer<T>: the item the user chose
    .onIndexChange(index -> ...)          // IntConsumer: its position
    .onChange((index, color) -> ...);     // both

// Items and value
quality.getValue();                       // the item chosen, null for none
quality.setValue(Quality.LOW);            // null: none (the placeholder shows)
quality.getSelectedIndex(); quality.setSelectedIndex(0);
color.add("Yellow");                      // at the end (an item is never null)
color.remove("Red");                      // the first equal item; false when absent (remove(null) too)
color.removeAt(0);                        // IndexOutOfBoundsException when there is no such item
color.clear(); color.setItems(List.of("A", "B")); color.getItems(); color.getItem(0); color.getItemCount();
```

**Events:** `CHANGE` (the item, `onChange(Consumer<T>)`) and `INDEX_CHANGE` (`Integer`, `onIndexChange(IntConsumer)`: its
index): the user's input only. `setItems`, `add`, `remove`, `setSelectedIndex` and `setValue` never emit. The constant
`Select.CHANGE` is a `WidgetEvent<Object>` (a constant has no `T`): `onChange` gives the item typed. The item is kept
when the items change (`setItems`): the value stays selected at its own index when that item is still equal there (duplicates), else at its first new place,
and nothing is selected when it is not in the new list. A list that is open closes (cancelled) when the items change. An index the code asked for before the items exist selects nothing until the item exists
(`getSelectedIndex()` is -1 meanwhile), and a value given before its item is chosen when the item arrives; in debug a value or an index that
still has no item at the first drawing is logged once (as for a `RadioGroup` and its radios). Removing the selected item selects none;
an index below -1, a null item or list, or a text function that gives null throws (the message names the fix).

**Keyboard.** Closed (the select has the focus): Space or Alt+Up/Alt+Down open the list (Enter does not: it goes on, so a dialog's default button takes it); Up/Down change the value
at once, without opening (stopping at the first and the last item), Home/End go to the first/last; letters jump to the
next item that starts with them (letters typed less than a second apart make a word, the same letter again goes to the
next one of that letter). Each change emits `CHANGE` and `INDEX_CHANGE`. Open (the list has the focus): Up/Down, Home/End,
Page up/down move the highlight, Enter or Space choose it (emits `CHANGE` and `INDEX_CHANGE`, closes), Escape or a click
outside closes without changing the value; letters type-ahead as above. The mouse moves the highlight, a click chooses. Choosing the current value closes the list without an event. When the list
closes the focus goes back to the select if the select is still in its window (not destroyed, not taken out of its parent);
destroying a select closes its list.

**The list.** `SelectPopup` places a frame (`SelectPopup.frame`, at least as wide as the select, under it or above it when
there is no room below) around a `SelectList`: one widget that draws only the visible rows (no widget per item, so a
list of thousands of items costs the rows shown). Rows are 32 px (`row-height`), the highlighted row has the `hover`
look, the row of the current value the `selected` look and a check mark; at most `max-rows` (8) rows show, then it scrolls
(wheel, scrollbar, keys). On open it scrolls to the current value and highlights it. The font follows the theme
(`font-size` of the style, else the system's), like the label of the select. Style keys: see `SelectList` in
`doc/THEMES.md`. The model (items, current value, highlight, type-ahead, rows visible for a scroll) is `SelectListModel`.

**A select of its own (widget author).** A subclass shows the selection in another widget than the label with
`setDisplay(widget)` (in its constructor: the widget takes the place of the label, before the arrow) and overrides
`updateDisplay()`, called when the selection, the items, their text or the placeholder change (the constructor of
`Select` calls it before the subclass's fields are set: check for null). `getSelectedIndex()`, `getItem(i)` and
`textOf(item)` give what to show.

### Grid

A grid of cells, **rows from the top**, columns from the left. Each column is as wide as its widest cell (or
`columnWidth(column, w)`); the free width goes to the columns by weight (`columns(float... weights)`, none by default:
the columns keep their width and the group sits by the grid's `align`). Each row is as high as its highest cell (or
`rowHeight(h)`). A cell is the slot of its widget: the widget fills it when it grows or stretches, else it keeps its
natural size and sits by its alignment (by default left, vertically centered: a label next to an entry). `gap` and
`padding` are logical pixels; the grid stretches across its parent's axis like every layout.

```java
// A board: a fixed first column, two columns that share the free width by a third and two thirds
Grid.create().columns(0, 1, 2).gap(8)
    .addRow(Label.create("Wood"), woodBar, woodCount)
    .addRow(Label.create("Stone"), stoneBar, stoneCount);

grid.add(widget, row, column);        // one cell, row first, row 0 at the top
grid.removeAt(row, column);  grid.getAt(row, column);
grid.gap(columnGap, rowGap);
```

A form (labels and their fields) is a `Form`, below.

### Form

Rows of a label and its field, from the top: a compound widget (final, built by composition: it holds a `Grid` that
nobody else reaches, and is no `Grid`) whose first column holds the labels (as wide as the widest) and whose second
column, the fields, takes the rest of the width. The field of a labelled row fills its column (its
height stays its own unless it grows or stretches); a widget alone (`row(widget)`: a check box, a note, the buttons)
sits in the column of the fields at its natural size. 12 px between the labels and the fields (none while no row has a
label: no empty column at the left), 8 between the rows. The label of a field at least twice as high as the label (a
list, a tall area) sits at the top of its row, the other labels at its middle. The form stretches across its slot.

```java
Form.create()
    .row("Name", TextField.create().placeholder("Name"))
    .row("Quality", Select.create(Quality.values()))
    .row(CheckBox.create("Administrator"))
    .gap(16, 8)                        // between the columns, between the rows
    .columnWidth(0, 120);              // the labels of two forms one above the other, aligned
```

A form is made of rows only: it has no `add` / `put` (it is no grid), the `setContent` and `child` it inherits throw
and name `row(...)`, a null label or field throws; `getRowCount()`, `getLabelText(row)` and `getField(row)` read it back. The label is a `Label` made by the form and stays inside it (the text is the application's, translated by
it): `getLabelText` gives its text, not the widget, which could be moved to another container.


### ScrollView

Scrollable container with scrollbars. It grows and stretches by default (never 0x0); its natural size is its
content's, up to 100 logical px on each axis, then it scrolls. Its content is placed at the top left. Lists and trees
(`ScrollableWidget`) have the same defaults.

Scrollable container with scrollbars.

```java
// Fluent API
ScrollView.create()
    .content(someWidget)
    .showVertical(true)
    .showHorizontal(false)

// Scroll control
scrollView.scrollToTop();
scrollView.scrollToBottom();
scrollView.scrollToLeft();
scrollView.scrollToRight();
scrollView.setScrollOffset(new Vector2f(x, y));
```

Supports mouse wheel scrolling, scrollbar dragging, and `Shift+wheel` for horizontal scroll.
`scrollView.scrollToShow(widget)` scrolls the least that shows a widget of its content (its top-left corner first
when it is larger than the view): Tab calls it on each scroll view around the stop it reaches.

### SplitPane

Resizable split panel with two child widgets and a draggable separator.

```java
// Factory methods
SplitPane.horizontal()      // left | right
SplitPane.vertical()        // top / bottom

// Grows and stretches by default, like a list: it shares out the room it has
// Fluent API
SplitPane.vertical()
    .splitPosition(0.3f)          // 0.0 to 1.0
    .minSizes(100f, 50f)          // min first, min second, logical px
    .first(topWidget)
    .second(bottomWidget)

// Event: CHANGE (Float), the user dragged the separator; setSplitPosition never emits
splitPane.onChange((final Float ratio) -> ...);
```

### Image

Display images (PNG, JPG, etc.).

```java
Image img = new Image();
img.setSource(new Uri("DATA", "images/photo.png", "my-app"));
img.setImageSize(200, 200);          // logical px (fluent: imageSize(w, h), border(float))
img.setKeepAspectRatio(true);
img.setSmooth(true);
img.onClick(() -> ...);   // Image.CLICK
```

### Icon

SVG icon display with color customization. Black in SVG is replaced by `fillColor` (default: the text color of the theme around the icon, e.g. white in a primary button), white by `backgroundColor`.

```java
// Factory
Icon.create("Home")          // loads icon by name

// Fluent API
Icon.create("Search")
    .tint(Color.RED)              // replaces black in SVG
    .secondaryTint(Color.TRANSPARENT)  // replaces white in SVG
    .iconSize(32)                 // logical px
    .onClick(() -> ...)           // Icon.CLICK
```

`secondaryTint(null)` throws: `Color.NONE` for none.

### ProgressBar

Progress indicator.

```java
ProgressBar pb = new ProgressBar();
pb.setProgress(0.75f);         // 0.0 to 1.0
pb.setFillColor(Color.GREEN);   // default: theme style ProgressBar (fill-color, track-color, border-color)
pb.setTrackColor(Color.NONE);
pb.setBorderColor(Color.BLACK); // null gives a color back to the theme
ProgressBar.create().progress(0.75f).fillColor(Color.GREEN).borderColor(Color.BLACK); // the same, fluent
```

The frame is a band of 1 px inside the bar, drawn over the fill.

### SingleContainer

Single-child container.

```java
SingleContainer c = new SingleContainer();
c.setContent(child);         // set child (the one there was leaves)
c.clearContent();            // remove the child (setContent(null) throws)
Widget child = c.getContent();

// Fluent
container.content(widget);
```

**A widget is in one place.** Added to a container (`setContent`, `add`, a constructor such as
`new Box(child)`, `Column.of(...)`), a widget leaves the one it was in: it is not drawn twice nor left behind in
the first. Added again to the same sizer it moves to its new place. A `null` child is refused with an
`IllegalArgumentException` (`setContent`, `add`, `insert`, `setChildren`, `replace`, a `Grid` cell,
`Window.showPopup`), before anything changes (`add(a, null, b)` adds nothing); `clearContent()` empties a
single-child container.

**A compound widget keeps its parts.** A widget that ewol builds from widgets of its own (`Select`, `ColorPicker`,
`CheckBox`, `Section`, `Form`, `NumberField`, `RadioGroup`, `TextField`) is a `CompoundWidget` (or an `AbstractBox`,
the same with the look of a box): it has no `setContent`, `add`, `remove`... (the call does not compile); its own
methods say what it shows (`Section.add(widgets...)` fills the body of a section, `CheckBox.text(label)` its text,
`RadioGroup.add(value, widget)` makes a radio of a widget). The one with a place for a widget of the application puts
it there: `RadioButton.content(w)` goes next to the mark, `Dialog.content(w)` inside the frame. `PromptDialog`,
`FileChooser` and `ColorPickerDialog`, dialogs built of their own, refuse `content(w)` and `clearContent()` with an
`IllegalStateException`. The compound widgets are final
(`Button`, `CheckBox`, `RadioButton`, `RadioGroup`, `Section`, `Form`, `PromptDialog`, the menus, the popovers, the
parts of the file chooser and of the color picker, `NumberField`, `ListView`, `TreeView`, `ColorPicker`, `SelectPopup`...);
the classes made to be extended stay open: `Widget`, `CompoundWidget`, `AbstractBox`, `SingleContainer`,
`MultiContainer`, `Box`, `LinearLayout`, `Row`, `Column`, `Stack`, `Grid`, `ScrollView`, `ScrollableWidget`,
`AbstractCellList`, `FileList`, `Window`, `Popup`, `Dialog`, `TextField`, `Label`, `Select`.

### Box

A container with visual properties (background color, border, padding, margin, border radius). A value left unset
(or set to `null`, which gives it back to the theme) comes from the theme (style `Box`, or the box's own style); the getters return the effective value.

```java
Box box = new Box();
box.setBackground(Color.WHITE);
box.setBorderColor(Color.BLACK);
box.setBorderWidth(new Insets(2));
box.setCornerRadius(new BorderRadius(5));
box.setPadding(new Insets(4));
box.setMargin(new Insets(2));
box.setContent(child);

// The same, in logical pixels (floats), through the same setters: an application value still wins over the theme
new Box().background(Color.WHITE).border(2, Color.BLACK).cornerRadius(5).padding(4).margin(2);
box.padding(6, 12);            // vertical, horizontal
box.padding(1, 2, 3, 4);       // top, right, bottom, left (margin(...) takes the same three forms)

// A card of the theme (style Panel: surface, 1 px frame, radius, padding 16)
Box.panel(Column.of(Label.heading("Account"), Label.muted("Signed in")).gap(4));
Box.panel();                   // an empty card, its content later (panel(null) throws)
```

A widget that looks like a box but shows what it decides (a select, a text field, a section) extends `AbstractBox`,
the same look around a part of its own (`setPart`, protected), with no content API.

The least size of a box (`minSize`, `minWidth`, `width`...) is the size of the **whole** box, padding, border and
margin included, like for every widget. A subclass that draws its own content gives the natural size of that
content with `setLeastInside(w, h)` (protected, logical px): the theme's padding and border come around it.

### Popup

A frame shown over the window. Every overlay (`Popup` and `Dialog` with its kinds, `Menu`, the list of a `Select`,
`Popover`, `Toast`) is an `Overlay` and keeps the same contract:

```java
final Popup popup = Popup.create().content(contentWidget)
    .closeOnOutsideClick(true)        // a click outside of the frame cancels (default: no)
    .onClose(result -> ...);          // every closing, once it left the window: CONFIRMED or CANCELLED
popup.show();                         // over the window of the context; show(window) to give it
popup.isShowing();
popup.close();                        // CANCELLED; close(CloseResult.CONFIRMED) for an action that ran
popup.show();                         // a closed overlay can be shown again, with its content and listeners
```

- `show()` without a window yet throws an `IllegalStateException` that names `show(window)`; `show(null)` and
  `close(null)` throw an `IllegalArgumentException`. Showing an overlay already shown does nothing; over another
  window it throws (close it first). `close()` on an overlay that is not shown does nothing, and it takes no key.
- `onClose` runs once per closing, on every path (Escape, a button, a click outside, `close()`), after the overlay
  left the window. `CloseResult.CONFIRMED` means an action of the overlay ran, `CANCELLED` anything else.
- Escape calls `cancel()`: the action of `cancelAction(Runnable)` when one is set (it decides: it calls `close()`
  itself, asks first, or refuses, as a loading pop-up), else `close()`. A click outside with `closeOnOutsideClick(true)`
  is a `cancel()` too.
- `dispose()` is for good: a destroyed overlay cannot be shown again.
- **Size**: the least size of its content; a content that grows (`grow()`: a list, a tree, a scroll view, a split pane
  by default) takes 80 % of the window (`Popup.GROWING_CONTENT_PERCENT`). A size asked for (`size(w, h)`,
  `sizePercent(w, h)`, `minWidth`...) is kept up to the window, never more. The frame is centered.

A subclass: `onShowing()` / `onShown()` (each time it is shown: get the state ready, give the focus),
`onClosing(result)` (it left the window, before the `CLOSE` listeners: emit a value), `onEscape()` (a state to leave
first, then `cancel()`), `isInsideFrame(pos)` and `onOutsideClick()` (default `cancel()`). `Popup` stays the bare
overlay; `Dialog` is its subclass and adds the structure and the keyboard.

### Dialog

Structured popup with title bar (close button), content area, and footer button bar. Extends `Popup`.
Colours follow the theme (styles `Dialog` for the veil, `Dialog.frame`, `Dialog.header`, `Dialog.content`,
`Dialog.footer`, `Dialog.close`, `Dialog.error` for the message of a prompt), and the content labels take its text
color. A `DialogSkin` (`LIGHT`, `DARK`, `DialogSkin.fromTheme(theme)`) wins over the theme:
`dialog.skin(DialogSkin.DARK)` dresses one dialog, `Dialog.setDefaultSkin(...)` every new one; `null` gives them back
to the theme. `getSkin()` returns the colours in use. Without a skin the frame is a raised surface with a shadow over
the veil, the title bold (`Dialog.title`), the footer widgets at its right end with the `gap` of `Dialog.footer`
between them (a button keeps its natural width, at least `Dialog.BUTTON_MIN_WIDTH`); a skinned dialog keeps its plain
frame, plain title and the measures it was made with, whatever the theme.

```java
Dialog.create()
    .title("Export the map")
    .content(myContentWidget)
    .button("Later", () -> ...)          // the other buttons (default look) first; each one closes after its action (CONFIRMED)
    .cancelButton()                      // "Cancel": what Escape does (cancel())
    .primaryButton("Export", () -> ...)  // the last, at the right, the primary look: Enter presses it
    .cancelAction(() -> ...)             // what Escape and Cancel do instead of closing (ask first, refuse)
    .closeOnOutsideClick(true)           // a click on the veil cancels (default: no)
    .onConfirm(() -> ...)                // closed by an action (a button, Enter)
    .onCancel(() -> ...)                 // closed without one (Escape, Cancel, the close button, close())
    .show();

// Ready-made
Dialog.confirm("Delete the map?", "This cannot be undone.")   // Cancel and OK
    .confirmButton("Delete", ButtonVariant.DANGER)            // renames OK (DANGER keeps its red)
    .onConfirm(() -> delete())
    .show();
Dialog.alert("Saved", "The map is saved.").show();             // OK (Enter and Escape close it)
Dialog.prompt("Rename", "New name")                           // a PromptDialog: a field that has the focus
    .text("valley")                                           // its text, selected; placeholder(...) too
    .validator(text -> text.isBlank() ? "Give a name" : null) // a message keeps it open, under the field
    .onConfirm((String text) -> rename(text))
    .show();

// Setter API
final Dialog d = new Dialog();
d.setTitle("Title");                 // "" for none (null throws)
d.setContent(widget);                // getContent()
d.addFooter(widget);                 // any widget in the footer; it closes nothing
```

- A second `primaryButton` or `cancelButton`, or `confirmButton` without a primary button, throws an
  `IllegalStateException` naming the call to use; a null label or action throws an `IllegalArgumentException`.
  `primaryButton(label)` / `button(label)` only close the dialog. An action that throws keeps the dialog open.
- `getPrimaryButton()`, `pressPrimaryButton()` (as Enter: false when the dialog is not shown, or the button disabled or
  hidden), `getFooterWidgets()` (the footer in order). A subclass whose button closes the dialog by itself makes it
  the primary one with the protected `setPrimaryButton(button)` (see `FileChooser`).
- **Events:** `CLOSE` (`CloseResult`) with `onClose(Consumer<CloseResult>)`; `onConfirm(Runnable)` and
  `onCancel(Runnable)` listen to one result.

**Size:** the frame takes the least size of its content; a content that grows (`grow()`) gets 80 % of the window; a
size asked for (`size(w, h)`, `sizePercent(w, h)`, `minWidth`, `minSize`, `maxSize`: on a `Dialog` they size the frame,
not the veil) is kept up to the window. The veil fills the window.

**Keyboard and primary button:**

| Key | Effect |
|-----|--------|
| Escape | `cancel()`: runs the action of `cancelAction(Runnable)` if one is set, else closes `CANCELLED`. The action replaces the closing: it calls `dialog.close()` itself, or asks for a confirmation first. |
| Enter | Offered first to the focused widget and the ones around it up to the dialog (a focused button, a list); if none uses it, `pressPrimaryButton()`. A disabled or hidden primary button takes nothing. A `TextField` validates its value and `SUBMIT` is emitted, then the Enter goes on to the primary button, unless a listener called `consumeEnter()` (a corrected value) or the entry has `submitPassesToDialog(false)`. |

- The primary button gets the `PRIMARY` variant (a `DANGER` one keeps its red: "Replace"), and stays the **last** of
  the footer, at the right, whatever the order of the calls. The cancel button keeps the plain look.
- `cancel()` is public: the cancel button and the close button of the title call it. `protected boolean onEscape()` is
  the hook of a subclass that has a state to leave first (a typed path, a search): it does that and gives the key back
  with `cancel()` (see `FileChooser`).
- Escape and Enter are a real press only (a held key, `EventEntry.repeat()`, is left to the widgets), are offered once to the
  focused widget chain first (a widget that uses Escape keeps the dialog open), and a dialog that is not shown takes
  none. When a dialog closes, the focus goes back to the widget that had it (see Window). A `Select` list is a pop-up of the stack above
  the dialog: Escape in it closes the list only.
- The dialog has the focus when shown, so the keys reach it; a widget inside takes the focus by a click or
  `requestFocus()` (a subclass does it in `onShown()`).
- Tab and Shift+Tab go round the fields and buttons of the dialog on top, never out of it; from the dialog itself
  Tab goes to its first one. The close button of the title is no tab stop (see Keyboard focus).

**Subclassing:**

```java
public class MyDialog extends Dialog {
    public MyDialog() {
        setTitle("My Dialog");
        setContent(buildContent());
        cancelButton();
        primaryButton("OK", this::apply);
    }

    @Override
    protected void onClosing(final CloseResult result) {
        // it left the window: emit a value to typed listeners when CONFIRMED
    }
}
```

**Structure:** Dialog fills the entire window as an overlay (the veil). The dialog box is centered and contains:
title bar (label + close icon) → content area → footer button bar.

**Colors for subclasses:** read the theme (`ThemeManager.style("Dialog.content")`) or `getSkin()`.

### Spacer

Empty space widget for layout spacing. `Spacer.flex()` is a flexible one: it takes the free space of its
`LinearLayout` along its axis (a spacer in a row grows in width only), which pushes the other children apart.
`Spacer.of(size)` is a fixed one; or give any spacer a size with `minSize(w, h)` (logical px).

### ListView

A list of items of any type `T`, one row each, in a frame: the user selects one (a click, the arrows, the letters
typed) and activates it (a double click, Enter). The rows are drawn by the list (no widget per row), only those on
screen: thousands of items cost the rows shown. The list grows and stretches by default, like a scroll view; its least
size is 160 px by three rows (`minHeight`, `height` change it).

```java
ListView<User> users = ListView.create(repository.all())
    .itemText(User::name)                        // String.valueOf by default
    .placeholder("No user yet")                  // dimmed, while the list is empty
    .onSelect(user -> details.show(user))        // Consumer<? super T>: a click, a key
    .onActivate(user -> edit(user));             // a double click, Enter

users.add(newUser);                              // the item API of Select
users.remove(users.getSelectedItem());           // false (and nothing) when none is selected
users.removeAt(0);  users.clear();  users.items(list);  users.getItems();  users.getItemCount();

users.setSelectedItem(alice);                    // never emits; scrolls to show it; setItems keeps the item, not its index
users.getSelectedItem();                         // T, null for none
users.setSelectedIndex(2);  users.getSelectedIndex();
```

The items follow the rules of `Select` (the selection stays on its index when a duplicate is still there): an item is never null, `remove(T)` takes the first equal item, the selection
follows its item (an item removed above it moves the index, the item selected removed selects none), and a selection
set before its item (`selectedItem(x)`, `selectedIndex(3)`) is made when the item arrives. The user cannot unselect
(a click under the last row keeps the selection).

**Events:** `ListView.SELECT` (`onSelect`: the item the user selected, once per change), `ListView.ACTIVATE`
(`onActivate`: a double click on a row, or Enter). The setters never emit.

**Keyboard** (a tab stop): Up/Down, Page up/down, Home/End move the selection (with none, Down goes to the first row,
Up to the last), the letters typed jump to the next item whose text starts with them, Enter activates the item
selected; Enter is not taken when nothing is selected or nobody listens to `ACTIVATE` (the default button of a dialog
gets it). The selection is scrolled into view; a held key repeats the moves.

**Theme:** a frame (`background`, `border-color`, `border-width`, `border-radius`, `padding` between the frame and the
rows) in the accent while the list has the focus, the hover and the selection inside it (stronger with the focus).
Style keys: see `ListView` in `doc/THEMES.md`.

### TreeView

Generic tree view widget (`TreeView<T>`) with configurable columns. Extends `ScrollableWidget`. Draws everything via `CompositingGC` + `CompositingText` (no child widgets per row). Features: expand/collapse chevrons, column headers with resize, selection highlight, vertical indent guide lines with hover/click.

```java
// Fluent API: create(root) infers TreeView<T> from the root;
// TreeView.create().rootNode(root) needs TreeView.<String>create()
TreeView.create(rootNode)
    .showRoot(false)
    .showHeaders(true)
    .stripedRows(true)
    .column("Name", 250, TreeView.defaultLabelRenderer())
    .column("Info", 100, myCustomRenderer)
    .onSelect(node -> System.out.println("Selected: " + node.getLabel()))   // Consumer<TreeNode<T>>
    .onExpand(node -> loadChildren(node))
    .onCollapse(node -> ...)
    .onColumnAction(action -> ...)

// TreeNode — generic data model
TreeNode<MyData> root = new TreeNode<>(data, "Root");
TreeNode<MyData> child = new TreeNode<>(data, "Child");
root.addChild(child);
child.setExpanded(true);        // a change of a node (addChild, removeChild, setLabel, setExpanded...) redraws its views

// TreeCellRenderer — functional interface for custom column rendering
TreeCellRenderer renderer = (gc, text, node, pos, size, selected) -> {
    text.setPos(pos);
    text.print(node.getLabel());
};
```

**Events:** `SELECT` (node selected), `EXPAND` (node expanded), `COLLAPSE` (node collapsed), `COLUMN_ACTION` (column
clicked), `ACTIVATE` (Enter on the selected node, or a double click on a node): `onSelect`, `onExpand`, `onCollapse`,
`onActivate` take a `Consumer<TreeNode<T>>`, `onColumnAction` a `Consumer<TreeColumnAction<T>>`. The user's input
only: `setSelectedNode` never emits, and throws for a node that is not in the tree; `setRootNode` keeps a selection
that is inside the new tree; `expandAll()` / `collapseAll()` without a root throw `IllegalStateException`.

**Keyboard** (when it has the focus; a held key repeats the moves, not Enter): Up/Down move the selection (Up
from nothing selects the last row), Home/End the first/last row, PageUp/PageDown by a page, Left collapses the
selected node or goes to its parent, Right expands it or goes to its first child, Enter toggles a node that has
children and emits `ACTIVATE` (not taken when it would do nothing: no selection, a leaf nobody listens to). The selected row is scrolled into view, and drawn with the `selected`
color of the `focused` state while the tree has the focus.

**Indent guide lines:** Vertical gray lines at each indent level for expanded folders with more siblings below. Turn blue on hover. Single-click scrolls to the next sibling at that depth. Double-click toggles expand/collapse of the folder at that depth.

**Color theme:** theme style `TreeView` (doc/THEMES.md) — keys: `text`, `background1`, `background2`, `selected`, `chevron`, `headerBg`, `headerText`, `indentGuide`, `indentGuideHover`.

**Implementation notes:**
- Chevrons use `setPos()` + `addVertex()` (NOT `drawQuad()` which has a color bug)
- Per-cell text clipping bounded by viewport top to prevent bleeding into fixed header
- Column resize via drag on header borders

### AbstractCellList

Base class of the lists drawn by matrix (`getMatrixSize`, `getData`), such as `EntityListWidget` of the map editor; the selection
is the subclass's, handled in `onItemEvent`. **Keyboard** (when it has the focus; a held key repeats the moves,
not Enter): Up/Down, Home/End, PageUp/PageDown select a row **as a click on it would** (a `pressSingle` with
`inputId` 1 sent to `onItemEvent`), Enter validates the selected row as a double click (`pressDouble`; it is not taken, so a dialog's default button
fires, when no row is selected or the subclass ignores it), and the row is scrolled into view; a click on a row
gives the list the focus. A subclass that keeps its selection overrides `getSelectedRow()` (the keyboard
starts from it; the default is the last row a click or a key used). The `selected`
color of the style is stronger in the `focused` state.

### FileChooser

A dialog to choose a file to open, a folder, or where to save (`org.atriasoft.ewol.widget.meta`). A
sidebar of places (home and its XDG folders, devices: `/` and the volumes mounted in `/media/$USER`,
`/run/media/$USER`, `/media`, `/mnt`, read from `/proc/mounts` without touching them, so that a stale
network mount does not block; the application's bookmarks, the folders chosen recently), a tool bar (back, forward, up, the path bar,
search, new folder, hidden files, preview), the list of the folder (folders first, sorted by a click on
Name, Size or Modified) and a footer (name field, type filter, Cancel, the primary action).
Every text it shows (and the color picker's) is translated: English and French are built in, see doc/I18N.md.

```java
// Open a file (several with multiSelect(true))
FileChooser.open()
    .title("Open a Map")
    .filter("Maps", "*.emap", "*.mapFactory")   // "All files" is added in the type list
    .bookmark("Maps", mapsFolder)               // in the sidebar
    .path(startFolder)                          // default: the last folder chosen during the run, else home
    .showPreview(true)                          // thumbnail, name, kind, size, date, dimensions
    .onConfirm(path -> load(path))              // Consumer<Path>, once per path
    .onCancel(() -> ...)
    .show();                                    // over the window of the context; show(window) to give it

FileChooser.openFolder().onConfirm(folder -> ...).show();   // the folder selected, else the one shown
                                                // (going up selects nothing: Select gives the folder shown)

FileChooser.save()
    .filter("Maps", "*.emap")                   // the extension is added to a name typed without it;
                                                // "All files" is not offered to save when types are given
    .file("untitled.emap")                      // proposed, its base name selected
    .onConfirm(target -> write(target))         // replacing a file is confirmed first
    .show();
```

**Legacy API (kept):** `new FileChooser()` / `FileChooser.create()` is an open dialog with a name field:
a typed name is taken as is, with the extension of `filterExtension(".x")` added when it has none (even
with "All files" chosen).
`title()`, `confirmLabel()`, `cancelLabel()`, `path(String)`, `file()`, `filterExtension()`,
`directoryOnly(true)` (= the folder mode), `getFullPath()`, the `getX` / `setX` pairs,
keep their meaning.
Events: `CONFIRM` (`List<Path>`) with `onConfirm(Consumer<Path>)` (once per path) and
`onConfirmAll(Consumer<List<Path>>)` (once, all the paths); `onCancel(Runnable)` and `onClose(Consumer<CloseResult>)`
as every dialog.
New: `mode(Mode)`, `filter(name, patterns...)`, `bookmark(name, path)`, `multiSelect()`, `showHidden()`,
`showPreview()`, `show()` / `show(window)`,
`goUp()`, `goBack()`, `goForward()`, `validate()` (the primary button). What the primary button does is decided by `ChooserChoice` (no widget: tested
headless).

**Keys:** arrows, Page up/down, Home/End; Enter opens a folder or validates a file (in the name field it goes on to
the primary button, which validates; the path and search fields have `submitPassesToDialog(false)`: Enter goes to the folder typed or
to the first match, and validates nothing); Backspace or Alt+Up:
parent; Alt+Left/Right: history; letters jump to a name (type-ahead); Ctrl+L or a click on the free end of
the path bar: type a path (`~/` for home, Tab completes the folder names and stays in the field; with nothing
to complete Tab moves the focus on, Shift+Tab always moves it back; Escape leaves; it needs a gale that hands Tab
over, see Keyboard focus); Ctrl+F: search;
Ctrl+H: hidden files; Escape: cancel. The focus starts in the list (the name field when saving).

**Remembered for the run:** the last folder, five recent folders, hidden files, preview, sort.

**Large folders:** a folder is read once per visit (`DirectoryListing`, one attribute read per entry),
filtered and sorted in memory (`FileListModel`, which also indexes the rows by path); `FileList` draws
the rows on screen only, with all the icons in one call (`CompositingIcons` over an `IconAtlas`), when it
is regenerated (never per frame). The preview decodes a thumbnail on a worker thread once the selection
rests for 120 ms (holding Down through photos decodes nothing on the way), keeps the last 32, drops a
result that comes after the selection changed, and reads regular files only (`Thumbnails`: a FIFO named
`*.png` would block the reader).

A closed chooser can be shown again: it keeps its folder, its history and its settings. The model (`FileListModel`,
`FileTypeFilter`, `NavigationHistory`, `PathCrumb`, `Place`, `SaveTarget`, `PathCompletion`,
`FileFormat`) lives in `widget.meta.filechooser` and has no GL: it is unit tested. `TypeAhead` (the letters typed to jump to a name, shared with `Select`) is in `widget.meta`.

### Toast Notifications

Toast notifications display temporary messages on top of the UI. Three types: `INFO`, `WARNING`, `ERROR`, each shown by an icon in its accent color (blue, amber, red) on a raised surface with a soft shadow; the title and the description stay in the text colors. Decoupled from the popup system.

```java
// A toast is an overlay: build it, show it
Toast.info("Saved", "map.emap").show();             // over the window of the context; show(window) to give it
Toast.error("Critical", "Database connection lost")  // Toast.warning, Toast.create(ToastType, title, text)
    .overrideTimeout(15.0f)       // custom timeout (seconds; the default is 2 s, see timeoutSeconds)
    .overridePosition(Alignment.TOP_LEFT)
    .onClose(result -> ...)       // CANCELLED: its close icon, the end of its delay, close()
    .show();

// Shown at once by the notifications of a window, which return it
window.notifications().info("Title", "Description");
window.notifications().warning("Title", "Description");
window.notifications().show(ToastType.ERROR, "Title", "Description");

// Global configuration (set once, applies to all toasts)
window.notifications().getConfig()
    .position(Alignment.BOTTOM_RIGHT)   // default position
    .width(350f)                      // toast width in pixels
    .timeoutSeconds(5.0f)             // auto-dismiss delay: 2 s by default, 0 or less keeps the toast until closed
    .maxVisibleToasts(5)              // max stacked toasts
    .stackSpacing(8f)                 // spacing between toasts
    .edgeMargin(new Vector2f(16, 16)) // margin from screen edges
    .titleFontSize(13)
    .descriptionFontSize(12)
    .borderRadius(10f)
    .borderWidth(1f)
    .padding(12f);

// Custom notification manager (override DefaultNotificationManager)
myWindows.setNotificationManager(new MyCustomNotificationManager());
```

A toast takes no key and no click but its close icon. A closed toast can be shown again (its delay starts again).

**Architecture:** `NotificationManager` (abstract) defines the interface (`show(toast)`, `closeAll()`...).
`DefaultNotificationManager` is the default implementation. `Window.notifications()` creates a
`DefaultNotificationManager` when it is first asked, and is never null; `Toast.show(window)` hands the toast to it. Toasts are rendered after popups in `Window.systemDraw()`, so they appear on top of everything. Timeouts are counted at each frame (on the UI thread): only the oldest toast shown counts its time down, the others wait their turn (three toasts of 2 s leave after 2, 4 and 6 s).

**Key classes** in `org.atriasoft.ewol.widget.notification`:
- `ToastType` - enum: `INFO`, `WARNING`, `ERROR` (colors from the theme styles `Toast.info`, `Toast.warning`, `Toast.error`; `iconName()`, `getAccentColor()`)
- `ToastConfig` - global configuration with fluent setters
- `Toast` - individual toast widget (Box: type icon, title and description, close icon), an `Overlay`: `show()`,
  `close()`, `onClose(Consumer<CloseResult>)`
- `NotificationManager` - abstract base class
- `DefaultNotificationManager` - default implementation

### Menu System

Context menus, dropdown menus, and menu bars. Located in `org.atriasoft.ewol.widget.menu`.

**Key classes:**
- `Menu` - an overlay displaying a vertical list of items (follows the `SelectPopup` pattern)
- `MenuItem` - A single menu item with optional icon, text, and shortcut badges
- `MenuSeparator` - Horizontal separator line between groups
- `MenuBar` - Horizontal bar of buttons, each opening a `Menu` dropdown
- `ShortcutBadge` - Widget displaying a keyboard key in a rounded rectangle
- `ShortcutFormatter` - Utility to parse `"ctrl+shift+s"` into display tokens `["Ctrl", "Shift", "S"]`

#### Context Menu (right-click or programmatic)

```java
// On right-click
@Override
protected boolean onEventInput(final EventInput event) {
    if (event.inputId() == 3 && event.status() == KeyStatus.pressSingle) {
        Menu.create()
            .item("Cut", null, "ctrl+x", () -> cut())
            .item("Copy", null, "ctrl+c", () -> copy())
            .item("Paste", null, "ctrl+v", () -> paste())
            .separator()
            .disabledItem("Undo")
            .item("Select All", null, "ctrl+a", () -> selectAll())
            .anchorAt(event.pos())
            .show();                      // over the window of the context
        return true;
    }
    return false;
}

// Programmatic (e.g. from a button click)
Menu.create()
    .item("Option 1", () -> doOption1())
    .item("Option 2", "icon-name", () -> doOption2())
    .separator()
    .disabledItem("Not Available")
    .anchorBelow(button)
    .onClose(result -> ...)           // CONFIRMED: an item ran; CANCELLED: Escape, a click outside, close()
    .show(windows);
```

#### Menu Bar with Dropdowns

```java
MenuBar.create()
    .menu("File", () -> Menu.create()
        .item("New", null, "ctrl+n", () -> newFile())
        .item("Open", null, "ctrl+o", () -> openFile())
        .item("Save", null, "ctrl+s", () -> save())
        .separator()
        .item("Quit", null, "alt+F4", () -> quit()))
    .menu("Edit", () -> Menu.create()
        .item("Undo", null, "ctrl+z", () -> undo())
        .item("Redo", null, "ctrl+shift+z", () -> redo())
        .separator()
        .item("Cut", null, "ctrl+x", () -> cut())
        .item("Copy", null, "ctrl+c", () -> copy())
        .item("Paste", null, "ctrl+v", () -> paste()))
    .menu("Help", () -> Menu.create()
        .item("About", () -> showAbout()));
```

**Shortcuts.** The shortcut shown by an item (`ctrl+s`) runs it, as a click does, anywhere in the window: once the
widget that has the focus did not use the key (a text field keeps `ctrl+z`, `ctrl+y`, `ctrl+shift+z`, `ctrl+a`,
`ctrl+c`, `ctrl+v`, `ctrl+x`, even with no undo of its own: the Undo of the document never runs while the user types in
a field; a letter without Control is its own), for the keys held with Control, Alt or Meta, and `F1` to `F12` (a
modifier pressed alone is none). A held key runs it once: its repeats and its release go nowhere else, even when the
item opened a pop-up. The bar keeps the shortcuts seen in each build of a menu (when it opens, at the first key
offered, at each run) and builds a menu again only for a key it shows, to run the item as it would show now: an item
disabled since (`.disabled(true)`, `disabledItem`, a disabled widget) is not run. An item that comes and goes (an Undo
present only when there is something to undo) is known once seen: give it its shortcut when disabled too,
`MenuItem.create("Undo").shortcut("ctrl+z").disabled(true)`, rather than `disabledItem("Undo")`. Not while a pop-up is
open (a dialog keeps the keys); an open menu runs its own items by their shortcut. A hidden or disabled bar runs
nothing.

**Menu fluent API:**
| Method | Description |
|--------|-------------|
| `.item(text, action)` | Add item with text and click action |
| `.item(text, icon, action)` | Add item with icon |
| `.item(text, icon, shortcut, action)` | Add item with icon and shortcut badge |
| `.item(menuItem)` | Add a pre-built `MenuItem` instance |
| `.separator()` | Add horizontal separator |
| `.disabledItem(text)` | Add grayed-out non-clickable item |
| `.disabledItem(text, icon)` | Add disabled item with icon |
| `.anchorAt(Vector2f)` | Position popup at absolute coordinates |
| `.anchorBelow(Widget)` | Position popup below a widget (for dropdowns) |
| `.show()` / `.show(Window)` | Show it over the window of the context / the window given |
| `.close()` | Close it (`CANCELLED`); an item closes it `CONFIRMED` |
| `.onClose(Consumer<CloseResult>)` | Every closing, once it left the window |

**MenuItem fluent API:**
| Method | Description |
|--------|-------------|
| `MenuItem.create(text)` | Factory to create an item |
| `.icon(iconName)` | Set SVG icon from `THEME/icon/` |
| `.shortcut(shortcut)` | Set shortcut badge (e.g. `"ctrl+s"`); the action is `onClick` (`shortcut(keys, action)` of `Widget` throws on an item) |
| `.disabled(boolean)` | Disable (gray out) the item: the `Widget` flag, `isDisabled()` |
| `.onClick(Runnable)` | Add a listener of `CLICK` (the user chose the item) |

**Behaviors:**
- **Hover highlighting** on `MenuItem` (a rounded row) and `MenuBar` buttons (a pill under the mouse and while
  their menu is open; the bar itself is transparent in the built-in themes, it takes the color of what it lies on)
- **Walk-through**: hovering between `MenuBar` buttons while a menu is open switches the dropdown automatically
- **Escape key** closes the popup
- **Keyboard**: Up/Down move the highlight (a hovered row; separators and disabled items are skipped, it wraps
  around), Home/End go to the first/last item, Enter or Space activate the highlighted item (not on repeat),
  Escape closes. In a `MenuBar`, Left/Right close the open menu and open the previous/next one with its first
  item highlighted. The mouse and the keyboard share the highlight. There is no submenu in ewol. The buttons of a
  `MenuBar` are no tab stops: Tab goes over the bar.
- **Click outside** closes the popup
- **Icon alignment**: if any item in a menu has an icon, all items reserve icon space for alignment
- **Disabled items**: grayed out, no hover highlight, clicks ignored
- A `MenuBar` builds its menu each time it opens (`Supplier<Menu>`): the items show the state of now

**Architecture:** `Menu` follows the `SelectPopup` pattern: full-window overlay that claims all events via `getWidgetAtPos()` returning `this`, routes hover events to internal items via `updateHover()`, and closes on outside click or Escape. Rendering is clipped to the popup zone via `displayProp.withLimit()`. `onRegenerateDisplay()` always propagates to children (no `consumeRedraw()` gate) so that hover state changes on `MenuItem` are rendered immediately.

### Popover and PopoverTrigger

A `Popover` shows content with an arrow next to an anchor, in its own layer (above the popups, below the toasts),
without a relayout of the window. `PopoverTrigger.create(child).popoverContent(() -> new Label("tip"))` is a
transparent container around `child` that opens one: after `hoverDelay` (0.2 s) of mouse on the child, or at
once when the child gets a focus given **on behalf of the keyboard** while the mouse is elsewhere
(`widget.requestFocus(FocusCause.KEYBOARD)`, for a Tab traversal or arrows; it closes when the child loses the focus, or
when the mouse comes and leaves). A focus given by code or a click (`requestFocus()`: a select taking it back, a
dialog's first widget) opens nothing. Tab and Shift+Tab give the focus on behalf of the keyboard.

- **It closes** when the mouse has left both the child and the popover for 0.15 s (a managed popover receives no
  mouse event, so the trigger watches the pointer position, `EwolContext.getMousePosition()`), when the trigger
  is removed from its parent or destroyed, and on Escape. Escape reaches the window only through the focused
  widget (`EwolContext.onKeyboard` drops a key when nothing has the focus). A tooltip (a popover of a trigger)
  closes on Escape and **the key goes on** (the dialog, menu or entry the user is in gets it); a popover shown by
  the application takes it. The trigger does not open again until the mouse left it.
- `Popover.create()...show()` alone (unmanaged): `closeOnOutsideClick(true)` (the default) or `closeOnHoverLeave(true)`
  make it see all the events of the window (a click outside closes it); a popover with neither only takes its own
  area, so it never blocks the window under it. It is an overlay: `show()` / `show(window)`, `close()`, and
  `onClose(Consumer<CloseResult>)` (always `CANCELLED`: a popover runs no action). A closed popover can be shown again.
- A `Widget` gets `onDescendantFocusChange(widget, focused)` for the focus change of any widget below it.

### Tooltip

`widget.tooltip("Show hidden files")` (or `setTooltip(text)`; `getTooltip()`;
null or empty removes it) gives any widget a tooltip. The widget keeps the text and nothing else: the card is built
when it is shown, by the `TooltipManager` of the window (`windows.getTooltipManager()`), in a layer of its own above
the popups, the popovers and the toasts. The text is plain (`<` is a `<`), goes through `ETranslate` when shown, and
wraps at the `max-width` of the style (320 px). A widget inside one that has a tooltip (the icon of an icon-only
button) gives the one of its parent; the nearest wins.

```java
Button.icon("arrow-back", () -> goBack()).tooltip("Back");  // an icon-only button
Column.of(...).tooltip("Everything here is saved");  // any widget
Button.icon("save", () -> save()).tooltip("Save", "Writes the project to disk");  // a bold title, then the text
```

`tooltip(title, text)` (or `setTooltip(title, text)`) shows the title as a
bold first line over the text; both are plain texts, escaped, translated and wrapped. A title alone is shown in bold,
`hasTooltip()` tells whether a widget has either. A word wider than the card is cut where it stops fitting, and a
line feed is `\n`, `\r\n` or `\r`.

- **Shows** after 0.6 s of the pointer resting on the widget (a move of more than 2 px starts the delay again).
  After one was shown, the next widget with a tooltip shows its card at once (warm mode), until 0.5 s pass with
  none. A focus given on behalf of the keyboard (`requestFocus(FocusCause.KEYBOARD)`) shows it at once, and losing that
  focus closes it (so does a panel that holds the widget being hidden, disabled or taken out of its parent); a focus
  given by code or a click shows nothing.
- **Popups**: the tooltips of the widgets in a `Popover`, a `Menu` (its items) and a `SelectPopup` work: these
  layers forward the pointer to the widget under it and tell the manager (`Widget.notifyTooltipPointer`). A custom
  layer that forwards events the same way calls it too.
- **Closes** when the pointer leaves the widget (or what covers it), on a mouse press, the wheel, any key (and the
  key goes on, Escape included), when the widget is hidden, disabled, removed or destroyed, and when the window
  is left. After a press or a key it does not come back until the pointer left the widget. A disabled widget
  shows none.
- **Place**: under a small widget (up to 160 x 80 px) centered on it, else under the pointer; above when there is
  no room below; always inside the window (`TooltipManager.placeFrame`).
- It takes no focus and no event: it is not in `getWidgetAtPos`, a click goes to what is under it.
- **Look**: styles `Tooltip` (the card: the inverted `tooltip` / `onTooltip` colors of the palette, radius,
  padding 6 / 8, a short shadow) and `Tooltip.text` (the font, 12), see doc/THEMES.md.
- The labels of ewol's own tooltips (FileChooser's tool bar, the color picker's old color) are constants of their
  class (`FileChooser.TIP_*`, `ColorPickerDialog.TIP_OLD`): `_T{key}` markers, translated when the tooltip is shown
  (doc/I18N.md).
- Unlike a `PopoverTrigger`, which shows any content with an arrow, it is for a line or two of text with no
  setup: one manager, no per-widget object.
