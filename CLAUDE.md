# EWOL - Widget Framework

Java widget framework with OpenGL rendering via GALE. Provides a complete UI toolkit with layout, input widgets, event system, and fluent API.

## Quick Start

### Minimal Application

```java
// 1. Main entry point
public class Main {
    public static void main(String[] args) {
        Ewol.init();
        Uri.setApplication(Main.class, "my-app/");
        Ewol.run(new MyApp(), args);
    }
}

// 2. Application lifecycle (implement EwolApplication)
public class MyApp implements EwolApplication {
    @Override
    public void onCreate(EwolContext context) {
        context.setSize(new Vector2f(800, 600));
        Configs.getConfigFonts().set("FreeSherif", 12);
        context.setWindows(new MyWindows());
    }
    @Override public void onStart(EwolContext context) {}
    @Override public void onStop(EwolContext context) {}
    @Override public void onPause(EwolContext context) {}
    @Override public void onResume(EwolContext context) {}
    @Override public void onDestroy(EwolContext context) {}
}

// 3. Main window
public class MyWindows extends Window {
    public MyWindows() {
        setTitle("My Application");
        setSubWidget(
            Column.of(                       // children in the factory, 8 px between them
                Label.title("Hello World!"),      // theme templates: Label.title|heading|muted, Box.panel(child)
                Box.panel(Label.muted("A card of the theme")),
                Spacer.flex(),                    // pushes the next one to the end
                Button.primary("Click me", () -> System.out.println("Clicked!"))
            ).gap(8).padding(12)         // a Column fills the window by itself
        );
    }
}
```

## Build / test

Maven module of the multi-module project (see the root `CLAUDE.md` for the build order and commit format):
`. .island/manifest/java-home.sh && /usr/bin/mvn install -DskipTests`. All tests pass headless; a test needing a resource must use one bundled with ewol (`THEME:/icon/...?lib=ewol`).

## Where to find what (`doc/`, read on demand: `cs PATTERN doc/`)

| File | Content |
|------|---------|
| `doc/ARCHITECTURE.md` | Class hierarchy, key packages, source file structure |
| `doc/WIDGETS.md` | Widget properties (the layout model `grow` / `stretch` / `align`, sizes in logical px, the UI scale, percent, XML attributes) and the reference widget by widget: Window, Row/Column/LinearLayout, Grid, Label, Button, TextField, NumberField, CheckBox, RadioButton/RadioGroup, Section, Slider, ColorPicker/ColorPickerDialog, Select, ScrollView, SplitPane, Image, Icon, ProgressBar, SingleContainer, Box, Popup (the overlay contract: `show()`, `close(result)`, `onClose`), Dialog (its buttons, sizes, `confirm`/`alert`/`prompt`), Spacer, TreeView, AbstractCellList, FileChooser, Toast, Menu system (context menu, menu bar), Popover/PopoverTrigger, Tooltip (`widget.tooltip("text")`); the keyboard of each |
| `doc/I18N.md` | Translations: `ETranslate` keys and `_T{key}` markers, English and French files, the language (`-Dewol.lang=fr`), adding a language, an application's own strings, the keys of ewol |
| `doc/THEMES.md` | Themes: switch light/dark, what the application sets wins, button variants and states, application styles, theme JSON format, the style keys of each widget |
| `doc/SIGNALS_AND_CUSTOM_WIDGETS.md` | Events (`WidgetEvent`, `onX`, `subscribe`, setters never emit), threads and timers (`Ewol.runLater`, `Ewol.every`, the UI-thread check), widget lifecycle, creating a custom widget, key override methods, rendering with compositing, sizes in a custom widget (`px`, `layoutInSlot`), URI system, keyboard shortcuts |
| `doc/PITFALLS.md` | Full detail (with code) of the pitfalls below |

## Dependencies

| Library | Purpose |
|---------|---------|
| `gale` | Windowing wrapper, OpenGL rendering, input events |
| `etk` | Core utilities (Vector2f, Color, Insets, Uri, etc.) |
| `esignal` | Signal/slot system (weak pointers), used inside ewol only: widgets expose `onX` events |
| `aknot` | Annotation system for properties (@AknotAttribute, @AknotSignal, etc.) |
| `esvg` | SVG rendering |
| `egami` | Image handling (ToolImage wraps javax.imageio) |
| `ejson` | JSON parsing (configs, color files) |

## Common Pitfalls (details: `doc/PITFALLS.md`)

- `getWidgetAtPos()` decides who receives events: an overlay returning `this` swallows all mouse events; return `null` to be transparent. → doc/PITFALLS.md#event-system
- `KeyStatus.leave` fires when leaving the target widget, not the parent: check the mouse is not still inside the parent. → doc/PITFALLS.md#event-system
- Override `systemEventInput()` (not `onEventInput()`) to observe events without consuming them; `inputId == 0` = cursor movement. → doc/PITFALLS.md#event-system
- Tab/Shift+Tab move the focus only when nobody used them and from a tab stop (`tabStop(true)`; ewol's form widgets are, an application's focusable widget is not: a game view keeps Tab); a widget holding widgets outside `SingleContainer`/`MultiContainer` gives them in `getChildWidgets()` and is their parent; from nothing only with `Window.tabFromNothing(true)`. AWT eats Tab unless gale's canvas turns its focus traversal off. → doc/PITFALLS.md#event-system, doc/WIDGETS.md
- Layout: a child says `grow(weight)` along its parent's axis, `stretch()` across it, `align(Alignment)` in its slot; nothing propagates up (a container grows only when told to), and a widget laid out at 0x0 logs a warning in debug. Every public size is a float in logical px, scaled by `Ewol.setUiScale`. → doc/WIDGETS.md, doc/PITFALLS.md#layout-and-positioning
- Children use absolute coordinates: call `parent.onChangeSize()` after `setOrigin()`; but it is heavy, use a fast path for per-frame moves. → doc/PITFALLS.md#layout-and-positioning
- The popup stack triggers `onChangeSize()` on all widgets: not for lightweight overlays (use a dedicated layer). → doc/PITFALLS.md#layout-and-positioning
- An overlay (`Popup`, `Dialog`, `Menu`, `Popover`, `Toast`...) is shown with `show()` and closed with `close()`: it can be shown again with its content and listeners; `destroy()` is for good. Build a content again per opening (`Supplier`) only when it must show the state of now. → doc/PITFALLS.md#widget-reuse
- `systemDrawWidget()` sets the viewport outside push/pop: clip overlays with `displayProp.withLimit()`; layer order is main, popups, popovers, toasts, tooltip. → doc/PITFALLS.md#rendering
- Split static (cached `CompositingGC`) and dynamic rendering; cache `Uri.getAllDataString()` results. → doc/PITFALLS.md#rendering
- All widget calls happen on the UI thread (the loop: `onCreate`, input, frames): another thread hands over with `Ewol.runLater(() -> ...)`, a periodic update is `Ewol.every(Duration, Runnable)` (returns the `Subscription` that stops it); in debug a widget built or changed elsewhere throws. → doc/SIGNALS_AND_CUSTOM_WIDGETS.md#threads-and-timers
- Resources (gale `create()`/`keep()`/`release()`): widgets have no destruction step, give each resource an owner (`OwnedResources`, `own(...)`), use `ResourceColorFile.create(...)` not `new`. → doc/PITFALLS.md#resources-gale-createkeeprelease
- A widget is in one place: a container that takes it takes it out of the previous one; a `null` child throws. Listen through `onX(...)`: the widget keeps the listener as long as itself (each call adds one), `subscribe(...)` returns a `Subscription` to remove it; setters never emit, only the user's input does. → doc/PITFALLS.md#singlecontainer
- Accessors are `getX()` / `setX(v)` / `isX()` plus a fluent `x(v)` that returns the concrete type: each concrete widget overrides the fluent methods it inherits in a generated block (`python3 tools/gen-fluent.py`, checked by `FluentTypingTest`). A new widget class, or a new fluent method on a base class, means running it. → doc/SIGNALS_AND_CUSTOM_WIDGETS.md
- Colors, borders, radius and padding come from the theme (`ThemeManager`, `getStyle()`): never hard-code one in a widget; an application value wins, `null` gives it back to the theme. → doc/THEMES.md
- A text the user reads is never a literal in a widget: give it a key in `translate/ewol/EN.json` and `FR.json` and use `ETranslate.tr(key)`; a label that fits in English may not in French, so size from the text, not a fixed width. → doc/I18N.md
