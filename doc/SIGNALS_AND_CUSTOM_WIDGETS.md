## Signal System (esignal)

Widgets communicate via signals. Two signal types:
- `SignalEmpty` - no data
- `Signal<T>` - carries data of type T

### Connecting Signals

**Keep the listener alive.** `connect(...)` returns a `Connection` that the signal holds only weakly: drop it and the
listener is gone at the next garbage collection. The fluent `onX(...)` methods of the widgets (`button.onClick`,
`slider.onValue`, `picker.onColorChanged`, `dialog.onClose`...) keep their listener as long as the widget, and close it
when the widget is destroyed (`Widget.keepConnection`): use them, or keep the `Connection` of a `connect` in a field.
Each call adds a listener, it replaces none: `button.onClick(a)` then `button.onClick(b)` runs `a` and `b` on each click
(a widget built again, or a listener set again on refresh, adds one more each time).

```java
// Fluent: the widget keeps the listener as long as itself
button.onClick(() -> System.out.println("clicked"));

// Lambda connection: keep the Connection, or the listener goes at the next GC
this.clickConnection = button.signalClick.connect(() -> System.out.println("clicked"));
this.valueConnection = slider.signalValue.connect(value -> System.out.println("value: " + value));

// Method reference with auto-destroy (weak pointer, cleaned when object is destroyed)
button.signalClick.connectAuto(this, MyClass::onButtonClick);

// Static method callback pattern (used throughout ewol):
// The static method receives the target object as first parameter
public static void onButtonClick(MyClass self) {
    self.doSomething();
}
button.signalClick.connectAuto(this, MyClass::onButtonClick);

// With data
public static void onSliderChange(MyClass self, Float value) {
    self.updateValue(value);
}
slider.signalValue.connectAuto(this, MyClass::onSliderChange);
```

### Emitting Signals

```java
signalClick.emit();              // SignalEmpty
signalValue.emit(42.0f);        // Signal<Float>
signalModify.emit("new text");  // Signal<String>
```

## Widget Lifecycle & Custom Widgets

### Creating a Custom Widget

```java
public class MyWidget extends Widget {
    private CompositingText textDraw = new CompositingText();

    public MyWidget() {
        propertyCanFocus = true;   // enable focus
        setMouseLimit(1);          // accept mouse events
    }

    @Override
    public void calculateMinMaxSize() {
        super.calculateMinMaxSize();
        // Set minimum size based on content
        this.minSize = Vector2f.max(this.minSize, new Vector2f(px(100), px(30)));
    }

    @Override
    protected void onRegenerateDisplay() {
        if (!needRedraw()) return;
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
    protected void onGetFocus() { markToRedraw(); }

    @Override
    protected void onLostFocus() { markToRedraw(); }
}
```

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
| `calculateMinMaxSize()` | Set min/max size based on content (pixels of the screen, use `px(...)`) |
| `onRegenerateDisplay()` | Rebuild rendering data (compositing). Check `needRedraw()` first |
| `onDraw()` | Draw compositing objects to screen |
| `onEventInput(EventInput)` | Handle mouse/touch events |
| `onEventEntry(EventEntry)` | Handle keyboard events |
| `onGetFocus()` / `onLostFocus()` | Focus state changes |
| `getChildWidgets()` | The widget holds widgets outside `SingleContainer`/`MultiContainer`: give them, in layout order, and be their parent (`setParent(this)`), or Tab never reaches them |
| `collectTabStops(List)` | The children make a single tab stop (a radio group): add only the one Tab stops on |

A focusable widget of an application is no tab stop: `setTabStop(true)` makes Tab stop on a form widget
of its own; a game view stays off and gets Tab (WIDGETS.md, Keyboard focus).
| `onChangeSize()` | Size has been set by parent |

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
public void calculateMinMaxSize() {
    super.calculateMinMaxSize();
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
- **A custom container** places its children with `child.layoutInSlot(slotOrigin, slotSize, fillX, fillY, inherited)`:
  `fillX` / `fillY` say whether the child takes the whole slot on that axis (`child.fillsSlot()` for a container
  without an axis, or its grow and stretch along and across your own axis), `inherited` is `getChildAlign()`. Override
  `getDefaultChildAlign()` to set what your container gives its children when it has no `align` (`CENTER` by default).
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
// Add shortcuts to a widget
shortCutAdd("ctrl+s", "save");       // ctrl+S triggers "save"
shortCutAdd("ctrl+shift+z", "redo");
shortCutAdd("F5", "refresh");

// Listen for shortcut events
signalShortcut.connect(message -> {
    switch(message) {
        case "save": save(); break;
        case "redo": redo(); break;
    }
});
```

A shortcut is its parts joined by `+`, in any case (`ctrl+s`, `Ctrl+Shift+Z`): the modifiers `ctrl` (`control`),
`shift`, `alt`, `meta`, then one key: a character, `F1` to `F12`, `left`, `right`, `up`, `down`, `pageup`, `pagedown`,
`home`, `end`, `insert`, `delete`, `backspace`, `escape`, `enter`, `tab`, `space` (`EventShortCut.parse`; a text that
is no shortcut is logged and dropped). The modifiers must match exactly: `ctrl+s` is not Ctrl+Shift+S. A widget's
shortcuts work while it has the focus. The shortcut shown by a menu item of a `MenuBar` runs the item from anywhere in
the window (see doc/WIDGETS.md, Menu system); a widget of the window can do the same by overriding
`onEventWindowShortCut`, offered the keys held with Control, Alt or Meta, and F1 to F12, that the focused widget did
not use.
Supported special keys: `F1`-`F12`, `LEFT`, `RIGHT`, `UP`, `DOWN`, `PAGEUP`, `PAGEDOWN`, `START`, `END`, `INSERT`, `PRINT`

