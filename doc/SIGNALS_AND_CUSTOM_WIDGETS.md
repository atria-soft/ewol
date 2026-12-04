## Events

Each event of a widget is a `public static final WidgetEvent<V>` constant of its class (`Button.CLICK`,
`Slider.CHANGE` carries a `Double`, `TextField.SUBMIT` a `String`), with a fluent `onX(listener)` that returns the
widget. The widget keeps its listeners as long as itself: there is no `Connection` to keep, nothing goes at a garbage
collection, and the listeners go when the widget is destroyed.

```java
Button.create("Save").onClick(this::save);               // Runnable
slider.onChange((final Double value) -> preview(value)); // the value the user set
select.onIndexChange((final int index) -> show(index));
textField.onSubmit((final String text) -> search(text));
```

- **Each call adds a listener**, it replaces none: `onClick(a)` then `onClick(b)` runs `a` and `b`. A widget built
  again, or a listener set again on refresh, adds one more each time.
- **To remove one**, `subscribe` returns a `Subscription`: `final Subscription s = slider.subscribe(Slider.CHANGE,
  this::preview);` then `s.unsubscribe()`.
- **Only the user emits.** A setter never emits (`setValue`, `setChecked`, `setSelectedIndex`, `setSplitPosition`,
  `setSelectedNode`...): code that sets a value updates what depends on it itself.
- **Fail loud.** A null listener throws an `IllegalArgumentException`, a listener given to a destroyed widget an
  `IllegalStateException`.
- **On the UI thread.** Listeners run on the thread of the input, the UI thread: a listener can change widgets
  (see "Threads and timers" below for the other threads).
- `onFocus(Runnable)` / `onBlur(Runnable)` (on every widget): the focus came into, or left, the widget or one under it.
- Global events take an owner held weakly, and pass it back: `ThemeManager.onChange(this, (final MyView self, final
  Theme theme) -> self.refresh())` returns a `Subscription`; the listener goes with its owner.

### Threads and timers

**All widget calls happen on the UI thread**: the thread of the loop, which runs `onCreate`, the input, the listeners
and the frames (with the AWT backend, the AWT event thread). Two calls come back to it from anywhere:

```java
// a loader thread: the slow part on its thread, the widgets on the UI thread
new Thread(() -> {
	final List<String> names = loadNames();
	Ewol.runLater(() -> users.setItems(names));
}, "loader").start();

// a clock of the widget: it runs while the label is on screen and goes with it
time.every(Duration.ofSeconds(1), () -> time.setText(LocalTime.now().toString()));

// a timer of the application (a poll): until unsubscribe()
final Subscription poll = Ewol.every(Duration.ofSeconds(30), () -> status.setText(server.status()));
...
poll.unsubscribe();
```

- `Ewol.runLater(task)` runs the task once, at the start of the next frame (before the layout and the drawing: what it
  changes shows in that frame), in the order posted. From the UI thread too: it then runs at the next frame, not now.
- `widget.every(period, action)` is the timer of a widget that refreshes itself (a clock, a view that animates:
  `view.every(Duration.ofMillis(100), view::requestRedraw)`; `Duration.ZERO` runs at every frame). It runs the action
  at the first frame after each period, from now on (a frame comes about every 16 ms: a shorter period runs once per
  frame; a late frame runs it once, not once per period missed), and only while the widget is in the window that is
  displayed. "Displayed" means: from the widget up to the top, nothing is hidden, destroyed or taken out of its parent,
  every container shows the widget below it (a custom pager answers `displaysChild(child)` false for its pages
  that are not selected), and the top is the window the application shows now. The content of an
  overlay counts while the overlay is shown: a `Dialog`, `Popup`, `Menu` or `SelectPopup` is in the window it is shown
  over, a `Popover` too (its content is not its child; the popover tells where it is shown), and the timer waits when
  the overlay is closed and runs again when it is shown again. A widget that holds widgets without making them its
  children gives its frame's way up by overriding `displayParent()` (the overlay, for a frame the overlay draws), and a
  container that shows one child at a time says which one with `displaysChild(child)`. A tree nested more than 256
  widgets is taken as not displayed (logged once). The widget holds the timer, like its listeners; the loop holds it weakly: a widget nobody holds is
  collected with its timer, and `dispose()` stops it, with no `unsubscribe()` to remember. The `Subscription` it
  returns stops it earlier.
- `Ewol.every(period, action)` is for what lives as long as the application (a poll, a clock of the title bar): it
  holds its action, and so what the action captures, until the `Subscription` it returns is unsubscribed. An action
  that updates a widget does not belong there: the widget would never be freed.
- A task that throws is logged and the next tasks run; a timer whose action throws is logged and stops. An `Error` is
  caught too (an `AssertionError` under `-ea` must not make the next tasks lost), except an error of the machine
  (`OutOfMemoryError`...). After the end of the loop, what is posted is dropped (a loader thread that finishes late
  piles nothing up).
- **In debug** (`-ea`, `-Dewol.debug=true`: the tests), a widget built or changed (a setter, a child added or removed)
  on another thread throws an `IllegalStateException` that names the thread and `Ewol.runLater`. Before the loop runs
  (and in a unit test without loop) there is no UI thread yet, and nothing is checked; nothing is checked in production.
- The time of each frame, for ewol's own widgets (tooltips, toasts, the repeat of a held button), is
  `org.atriasoft.ewol.internal.UiLoop.FRAME`: internal, an application uses `widget.every` or `Ewol.every`.

### A custom widget's events

```java
public class Knob extends Widget {
	public static final WidgetEvent<Double> CHANGE = WidgetEvent.of(Knob.class, "CHANGE");

	public Knob onChange(final Consumer<Double> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	private void turnedByUser(final double value) {
		this.value = value;
		emit(CHANGE, value); // protected: only the widget emits, from the user's input
	}
}
```

`emit` is protected. A test that checks the plumbing of a listener emits through `TestEvents.emit(widget, Cls.X,
value)` (src/test), or drives the real input with `UserInput.click(widget)`, `UserInput.key(...)`.

## Widget Lifecycle & Custom Widgets

### Creating a Custom Widget

```java
public class MyWidget extends Widget {
    private CompositingText textDraw = new CompositingText();

    public MyWidget() {
        setFocusable(true);           // enable focus
        setMaxClickCount(1);          // accept mouse events
    }

    @Override
    protected void measure() {
        super.measure();
        // Set minimum size based on content
        this.minSize = Vector2f.max(this.minSize, new Vector2f(px(100), px(30)));
    }

    @Override
    protected void onRegenerateDisplay() {
        if (!consumeRedraw()) return;
        textDraw.clear();
        textDraw.setPos(new Vector2f(10, 10));
        textDraw.print("Hello");
        textDraw.flush();
    }

    @Override
    protected void onDraw() {
        textDraw.draw();
    }

    @Override
    protected boolean onEventInput(EventInput event) {
        if (event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {
            // Handle click
            return true;  // consumed
        }
        return false;
    }

    @Override
    protected boolean onEventEntry(EventEntry event) {
        // Keyboard events
        if (event.type() == KeyKeyboard.CHARACTER && event.status() == KeyStatus.down) {
            char c = event.getChar();
            return true;
        }
        return false;
    }

    @Override
    protected void onGetFocus() { requestRedraw(); }

    @Override
    protected void onLostFocus() { requestRedraw(); }
}
```

### A widget built from widgets

A widget made of widgets of its own (a mark and a text, a title and a body) extends `CompoundWidget`, or
`AbstractBox` for the look of a box around them (background, frame, padding of its style): the constructor builds the
part and gives it with `setPart(part)` (protected). The widget measures, places, draws and hands the input to its part;
it has no `setContent` nor `add`, so the application cannot break it, and its own methods say what it shows.

```java
public final class LabeledValue extends CompoundWidget {
    private final Label value = Label.create("");

    public LabeledValue(final String name) {
        setPart(Row.of(Label.create(name), Spacer.flex(), this.value).gap(8));
    }

    public LabeledValue value(final String text) {
        this.value.setText(text);
        return this;
    }
}
```

A container of the application's widgets extends `SingleContainer` (one child: `content(w)`) or `MultiContainer`
(several: `add(w...)`), and places them with `placeChild` (see below).

### Fluent methods keep the type of the widget

A chain such as `MyWidget.create().grow().onHit(...)` needs `grow` to return `MyWidget`, not `Widget`.
Every concrete widget therefore overrides the fluent methods it inherits (`Widget.grow`, `Box.padding`,
`LinearLayout.gap`...) and returns itself. The overrides are generated, in a block at the end of the class:

```bash
python3 ewol/tools/gen-fluent.py                                  # the widgets of ewol
```

An application does not need it: its widgets inherit the fluent methods of ewol and a chain only loses the type
at the application class. Run `python3 ewol/tools/gen-fluent.py myapp/src/main --also ewol/src/main` for a class of an
application only when a chain on it fails to compile without it.

Run it after adding a widget class, or a fluent method (public, non-static, returns its own class) to a base
class. The test `FluentTypingTest` walks the widget classes of ewol by reflection and fails when an override is
missing. The same rule for your own fluent methods: a method that returns `this` returns the class that declares it.

### Key Override Methods

| Method | When to Override |
|--------|-----------------|
| `measure()` | Set min/max size based on content (pixels of the screen, use `px(...)`) |
| `onRegenerateDisplay()` | Rebuild rendering data (compositing). Check `consumeRedraw()` first |
| `onDraw()` | Draw compositing objects to screen |
| `onEventInput(EventInput)` | Handle mouse/touch events |
| `onEventEntry(EventEntry)` | Handle keyboard events |
| `onGetFocus()` / `onLostFocus()` | Focus state changes |
| `getChildren()` | The widget holds widgets outside `SingleContainer`/`MultiContainer`: give them, in layout order, and be their parent (`setParent(this)`), or Tab never reaches them |
| `collectTabStops(List)` | The children make a single tab stop (a radio group): add only the one Tab stops on |

A focusable widget of an application is no tab stop: `setTabStop(true)` makes Tab stop on a form widget
of its own; a game view stays off and gets Tab (WIDGETS.md, Keyboard focus).
| `onLayout()` | Size has been set by parent |

### Rendering with Compositing

```java
// Text rendering
CompositingText text = new CompositingText();
text.clear();
text.setFontSize(14);
text.setPos(new Vector2f(x, y));
text.print("plain text");
text.printDecorated("<b>bold</b> <i>italic</i>");
text.flush();  // upload to GPU
// In onDraw():
text.draw();

// Vector drawing (rectangles, lines)
CompositingGC gc = new CompositingGC();
gc.clear();
gc.setPaintFillColor(Color.RED);
gc.addRectangle(start, stop, new Insets(0), new BorderRadius(5));
gc.flush();
// In onDraw():
gc.draw();

// Image rendering
CompositingImage img = new CompositingImage();
img.setSource(new Uri("DATA", "image.png", "my-app"));
// ...

// SVG rendering
CompositingSVG svg = new CompositingSVG();
svg.setSource(new Uri("DATA", "icon.svg", "my-app"));
// ...

// Many theme icons, each tinted, in one draw call (CompositingImage/SVG hold one quad only):
// the icons are drawn once, white, in a shared atlas (per size and list of names)
CompositingIcons icons = new CompositingIcons();
icons.setAtlas(IconAtlas.get(18, List.of("folder", "file")));
icons.clear();
icons.print("folder", new Vector2f(12, 40), folderColor);   // bottom-left corner, color
icons.flush();
// onDraw(): icons.draw();
```

## Common Patterns

### Sizes in a custom widget

The layout works in **pixels of the screen**; the application and the theme speak **logical pixels**, which the UI
scale (`Ewol.setUiScale`) turns into pixels. A widget converts the lengths it draws with.

```java
@Override
protected void measure() {
    super.measure();
    // minSize / maxSize are in pixels of the screen: px(logical) applies the UI scale
    this.minSize = Vector2f.max(this.minSize, new Vector2f(px(100), px(30)));
}
```

- `protected static Widget.px(float logical)`: any length of your own (a margin, a line width, a font size) goes
  through it before it is measured or drawn.
- `getAskedMinSize()` / `getAskedMaxSize()` (pixels of the screen): the sizes the application asked for
  (`width`, `minWidth`, `maxWidth`...). A text that wraps reads the asked maximum width to know where to break.
  The layout applies them anyway.
- `getContentAlign()`: where to place the content inside the widget's own area (a label's text): its `align`, else
  the one its parent gives its children.
- **A custom container** extends `SingleContainer` or `MultiContainer` (they parent the children; `getContent()` /
  `getChildren()` give them). The internals of a child are protected: from your package, reach them through the
  protected static helpers of `Widget`: `measureChild(child)` in your `measure()`, then `child.getMeasuredMinSize()`;
  `placeChild(child, origin, size)` (it sets them and lays the child out) or
  `placeChildInSlot(child, slotOrigin, slotSize, fillX, fillY, inherited)` in your `onLayout()`: `fillX` / `fillY` say
  whether the child takes the whole slot on that axis (`child.getGrow() > 0 || child.isStretch()` for a container
  without an axis, or its grow and stretch along and across your own axis), `inherited` is `getChildAlign()`; `drawChild(child, displayProp)` and
  `regenerateChild(child)` when you draw them yourself. Override `getDefaultChildAlign()` to set what your container
  gives its children when it has no `align` (`CENTER` by default). Anything else asks `requestLayout()`.
- The y axis goes up (OpenGL), the origin of a widget is its bottom left corner. `Alignment` names read on the
  screen: `TOP` is the top.

### URI System

```java
// Resources bundled with the library
new Uri("THEME", "color/Button.json", "ewol")

// Application data
new Uri("DATA", "images/logo.png", "my-app")

// Register app resources in main():
Uri.setApplication(Main.class, "my-app/");
```

### Keyboard Shortcuts

```java
// The action runs when the keys are pressed while the widget (or one under it) has the focus
editor.shortcut("ctrl+s", this::save)
		.shortcut("ctrl+shift+z", this::redo)
		.shortcut("F5", this::refresh);
```

A shortcut is its parts joined by `+`, in any case (`ctrl+s`, `Ctrl+Shift+Z`): the modifiers `ctrl` (`control`),
`shift`, `alt`, `meta`, then one key: a character, `F1` to `F12`, `left`, `right`, `up`, `down`, `pageup`, `pagedown`,
`home`, `end`, `insert`, `delete`, `backspace`, `escape`, `enter`, `tab`, `space` (`EventShortCut.parse`; a text that
is no shortcut throws an `IllegalArgumentException`). The modifiers must match exactly: `ctrl+s` is not Ctrl+Shift+S. A widget's
shortcuts work while it has the focus. The shortcut shown by a menu item of a `MenuBar` runs the item from anywhere in
the window (see doc/WIDGETS.md, Menu system); a widget of the window can do the same by overriding
`onEventWindowShortCut`, offered the keys held with Control, Alt or Meta, and F1 to F12, that the focused widget did
not use.
Supported special keys: `F1`-`F12`, `LEFT`, `RIGHT`, `UP`, `DOWN`, `PAGEUP`, `PAGEDOWN`, `START`, `END`, `INSERT`, `PRINT`

