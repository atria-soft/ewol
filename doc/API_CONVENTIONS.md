# ewol API conventions (target of the 2026-12 cleanup)

This is the API ewol is being moved to, lot by lot. It aims at one thing: a developer, or an AI, who writes the
obvious code gets a correct interface on the first try. Where the code still differs from this page, this page
wins, and the difference is a lot that is not done yet (see "Lots" at the end).

## Decisions (2026-12-03)

| Topic | Decision |
|---|---|
| Class names | The full rename table below, without deprecated aliases. Downstream (ege, dementia, the editors) is migrated in the same lot. |
| Accessors | `getX()` / `setX()` / `isX()` plus a fluent `x(value)` that returns the concrete type. No `setPropertyX`. Positive booleans. |
| Layout | One model: `grow(weight)`, `stretch()`, `align(...)`. Nothing grows by default except lists, trees, scroll views and split panes. Every container honours `align`. Done (lot 3, ewol). |
| Units | Logical pixels (float) by default, scaled by one global UI scale. Percent stays, relative to the **parent**. Physical units (cm, mm, inch) go. Done (lot 3, ewol). |
| Events | Only `onX(...)`. A listener lives as long as its widget. `subscribe(...)` returns a `Subscription` to disconnect. The `signalX` fields become internal. |
| Setters | A setter never emits. `onChange` reports a user action only. Call order never loses a value. |
| Overlays | `show()` / `close(result)` / `onClose` on every overlay. `Dialog.button(label, action)` closes after the action. `Dialog.confirm/alert/prompt`. Size to content, capped at 80 %. |
| New pieces | `ListView<T>`, `Form`, a top-down `Grid` with column weights, working keyboard shortcuts (menus and `Window.shortcut`), `Ewol.runLater` / `Ewol.every` with a UI-thread check in debug. |
| XML | Widget XML is removed (`WidgetDeserializer`, `Composer`). Java fluent is the only way. Done (lot 7); the JSON of the themes stays. |
| Public surface | Dead classes are removed. Internals stop being public: Java visibility and an `internal` package (a `module-info` cannot be built nor enforced, lot 7 below). Done (lot 7). |
| Y axis | Y stays up (OpenGL), stated in big letters in the `Widget` javadoc, with a helper to convert from the top. |
| Delivery | One lot per topic. Each lot migrates downstream, passes the full suite and the downstream builds, is reviewed, then pushed. |

## Units

- **`float` logical pixels everywhere**: `minWidth(120)`, `gap(8)`, `padding(12)`. A logical pixel is a screen
  pixel times the UI scale.
- **The UI scale** (`Ewol.setUiScale(1.25f)`, 1 by default) grows or shrinks the whole interface at once: texts,
  paddings, icons. A game offers it as a "GUI size" option. Sizes in the code never change.
- **Percent of the parent**: `widthPercent(50)`, `heightPercent(30)`. It resolves against the slot the parent hands
  out, never the window. It is useful for game HUDs and split screens.
- **No physical units.** cm, mm and inch were read as pixels, and screens rarely give their true density anyway.
- `Dimension2f`, `DimensionInsets`, `DimensionBorderRadius`, `Distance` and `Vector2b` have left the widget API. Font sizes (`Label.setFontSize`, the theme `font-size`) are logical pixels too, and so is every length of a theme (doc/THEMES.md).
- Inside a widget the layout works in pixels of the screen: `Widget.px(logical)` converts (doc/ARCHITECTURE.md, "Writing a widget inside ewol").

## The "first try" example

Target: a window with a form (a field and a checkbox), a list, a confirm dialog and buttons.

### With the current API: it compiles, every trap avoided by hand

```java
public final class UsersWindow extends Windows {                  // Windows() is protected: subclass it
	private final Entry name = Entry.create().placeholder("Name");
	private final CheckBox admin = CheckBox.create("Administrator");
	private final TreeNode<String> root = new TreeNode<>("", "root");  // no list widget: a flat tree
	private final TreeView list = TreeView.create().rootNode(this.root).showRoot(false).showHeaders(false)
			.column("Name", 300, TreeView.defaultLabelRenderer());

	public UsersWindow() {
		setPropertyTitle("Users");
		this.name.expand(true, false);                            // not inside a chain: expand() returns Widget (F2)
		this.list.expand(true, true);                             // else 0 x 0 (F5)
		final Button add = Button.primary("Add", this::addUser);
		add.expand(false, false);                                 // a Button expands both ways (F3)
		final Button delete = Button.danger("Delete", this::confirmDelete);
		delete.expand(false, false);
		setSubWidget(Sizer.vertical(
				Sizer.horizontal(Label.create("Name"), this.name).gap(8),
				this.admin, this.list,
				Sizer.horizontal(Spacer.flex(), add, delete).gap(8)
		).gap(8).padding(12).expand(true, true).fill(true, true));
	}
	private void addUser() {                                      // no onValueChange: it would die at GC (F1)
		final String text = this.name.getPropertyValue();
		this.root.addChild(new TreeNode<>(text, this.admin.isChecked() ? text + " (admin)" : text));
		this.list.markToRedraw();                                 // the model notifies nobody (F18)
	}
	private void confirmDelete() {
		final Dialog dialog = Dialog.create().title("Delete the user?")
				.content(Label.create("This cannot be undone.")).dialogSize(320, 140, 320, 140); // else 80 % x 80 %
		final Button yes = Button.danger("Delete", () -> { removeSelected(); dialog.destroy(); }); // dialog first
		dialog.footer(Button.create("Cancel", dialog::cancel)).footer(yes).defaultButton(yes);     // footer AND default
		popUpWidgetPush(dialog);
	}
}
// + main(): Ewol.init(); Uri.setApplication(...); Ewol.run(args, new App());
// + App implements EwolApplication: onCreate { context.setSize(...); Configs.getConfigFonts().set("FreeSherif", 12);
//   context.setWindows(new UsersWindow()); } and five empty overrides.
```

About 45 lines with the boilerplate. It holds eight non-obvious rules: F1, F2, F3, F5, F6 ×3 and F18. An AI misses at least half of them on a first try.

### With the target API

```java
public static void main(final String[] args) {
	Ewol.run(args, app -> app.show(Window.create("Users").size(800, 600).content(usersScreen())));
}

static Widget usersScreen() {
	final TextField name = TextField.create().placeholder("Name");
	final CheckBox admin = CheckBox.create("Administrator");
	final ListView<String> users = ListView.<String>create().grow();
	return Column.of(
			Form.create().row("Name", name).row(admin),
			users,
			Row.of(Spacer.flex(),
					Button.primary("Add", () -> users.add(name.getText() + (admin.isChecked() ? " (admin)" : ""))),
					Button.danger("Delete", () -> Dialog.confirm("Delete the user?", "This cannot be undone.")
							.confirmButton("Delete", ButtonVariant.DANGER)
							.onConfirm(() -> users.remove(users.getSelectedItem()))
							.show())).gap(8)
	).gap(8).padding(12);
}
```

That is 20 lines. Every listener lives as long as its widget, and every chain keeps its type. A list grows by itself, buttons keep their size, and the dialog sizes to its content and closes when its button runs.

Since lot 6 it compiles and runs as written: the sample `UsersExample` holds it, and `TargetApiExampleTest` builds it,
adds two users and deletes one through the dialog.

---

## Conventions

### Naming
- English and whole words, no abbreviations (`Grid`, not `Gird`; `decimals`, not `mantis`). Use the names an AI already knows from Swing, JavaFX, Android and Flutter: `Window`, `Row`, `Column`, `Stack`, `Grid`, `TextField`, `NumberField`, `ListView`, `Image`, `Popup`, `Dialog`.
- **One concept, one name**, the same everywhere: Java getter and setter, fluent method and theme key (kebab-case of the same words: `placeholder` ↔ `placeholder`, `closeOnOutsideClick` ↔ `close-on-outside-click`). The words a widget shows are its `text` (`getText` / `setText` / `text`) on every widget that has one; a `Window`, a `Dialog` and a `Section` have a `title`.
- JavaBean accessors: `getX()`, `setX()`, `isX()` for booleans. No `Property` infix. The fluent method is `x(value)` and returns the concrete type.
- Positive booleans: `visible`, `enabled`, `focusable`, `checked`. Never a negative pair (`hide` / `disabled`) next to a positive one (`enabled`) on the same object.
- Factories are static and named by what they build (`Button.primary(...)`, `Label.title(...)`). No instance method shares a name with a static factory.
- An abbreviation or a French word in a public name is a bug (`POURCENT`, `scrool`, `Elemnent`, `Custum`).

### One layout model
- A parent hands out **slots**. A child says three things, the same in every container:
  - `grow(weight)` along the parent's axis (0 by default for **every** widget, `Button` included; `Spacer.flex()` = `grow(1)`).
  - `stretch()` across the axis (off for controls; on for layouts, lists, trees, scroll views and split panes).
  - `align(Alignment)` in its slot, honoured by every container. A container's own `align` places its group when nothing grows and is the default of its children (`Row` LEFT, `Column` TOP_LEFT, `Grid` LEFT, `ScrollView` TOP_LEFT, the single-child containers CENTER).
  - In a container without an axis (`Window`, `Box`, `Stack`, a `Grid` cell, `Dialog`), `grow` or `stretch` means: fill the slot.
- Container properties: `gap`, `padding` (float px), `align` for the group. Nothing else.
- Size: `minWidth/minHeight/maxWidth/maxHeight/width/height(float logical px)`, plus `widthPercent/heightPercent` of the parent (see Units). No `Dimension2f` or `Vector2b` in the public API, no `expandIfFree`, no `lockExpand`, no implicit upward propagation.
- Scrollable widgets and split panes grow by default; a widget with content laid out at 0×0 logs a warning in debug (`-Dewol.debug=true` or `-ea`). Sizes are rounded up to whole pixels.
- Coordinates in application code: y-down from the top left, or y-up documented in big letters. One rule, stated in the `Widget` javadoc.

### One way to wire events
- Only `onX(listener)` methods on widgets. The listener lives as long as the widget, with no `Connection` to keep. An `onX` that returns `this` adds a listener; a `subscribe(Cls.X, listener)` (each event is a `public static final WidgetEvent<V>` constant of its widget class) returns a `Subscription` for anyone who wants to disconnect. A null listener, or a listener given to a destroyed widget, throws; the listeners go with the widget.
- Vocabulary:
  - `onClick(Runnable)`
  - `onChange(Consumer<V>)`: the value changed **through the user**, never through a setter
  - `onSubmit(Consumer<V>)`: Enter or validation
  - `onSelect(Consumer<T>)` and `onActivate(Consumer<T>)`: lists and trees
  - `onClose(Consumer<R>)`: every closing path
  - `onFocus/onBlur`, `onHoverEnter/onHoverLeave`
- Global signals (the theme) take an owner: `ThemeManager.onChange(owner, (owner, theme) -> …)`, which holds the owner weakly. A timer of a widget belongs to it (`widget.every(...)`), one of the application is stopped by the `Subscription` that `Ewol.every` returns (lot 6 below).
- Setters never emit. A single typed value per input: `getValue()/setValue()/value(v)` (`String` for `TextField`, `boolean` for `CheckBox`, `double` for `Slider`/`NumberField`, `T` for `Select<T>`/`RadioGroup<T>`).
- Setters work in any order, before or after the widget is attached: a value asked for outside the range is kept and shown when the range allows it (`range(0, 10).value(25).range(0, 100)` shows 25). A bad value (null, NaN, an inverted `range`, an unknown index) throws an `IllegalArgumentException` whose message names the fix.

### Children and overlays
- Single child: `content(w)` / `getContent()` / `clearContent()`. Several: `add(w...)`, `insert(i, w)`, `remove(w)`, `clear()`, `setChildren(list)`, `replace(old, w)`, `getChildren()`.
- Adding reparents the widget (it leaves its previous parent). `null` throws `IllegalArgumentException`, everywhere (`content(null)`, the constructor `new Box(null)`, `add(a, null, b)`, `setChildren`, `replace(old, null)`), checked before anything changes; `clearContent()` empties a single-child container (lot 7).
- A compound widget (a `CompoundWidget` that is no `SingleContainer` nor `Box`: `Select`, `ColorPicker`, `CheckBox`, `Section`, `Form`, `NumberField`, `RadioGroup`, `TextField`, `CheckMark`, `RadioMark`, `FilePreview`) has no `setContent` / `getContent` / `insert` / `replace` / `setChildren`, and no `add(w)` / `remove(w)` / `clear()` that takes a widget in or out of it: such a call does not compile (lot 7). Its own methods say what it shows, and a few are called `add` / `remove` / `clear` with a meaning of their own: `Section.add(widgets...)` fills the body, `RadioGroup.add(value, text|widget)` makes a radio, `RadioGroup.remove(value)` / `clear()` and `Select.remove(item)` / `clear()` take values or items away. Its `getChildren()` is empty: its parts are its own. The exception: `PromptDialog`, `FileChooser` and `ColorPickerDialog` are dialogs, they refuse `setContent` / `clearContent` with an `IllegalStateException`, and their `getContent()` gives null (their body is their own).
- Every overlay (`Dialog`, `Popup`, `Popover`, `Menu`, `FileChooser`, `ColorPickerDialog`, `Toast`) has:
  - `show()` (the current window) and `show(Window)`
  - `close()` / `close(result)`
  - `onClose(...)`
- Dialogs: `button(label, action)` closes after the action; `primaryButton(...)` = add + default; `cancelButton(...)`. Size to content, capped at 80%. Ready-made `Dialog.confirm/alert/prompt`.

### Overlays: the precise rules (lot 5, decided 2026-12-04)
- **One contract**, the interface `Overlay`, on `Popup` (so `Dialog`, `PromptDialog`, `ColorPickerDialog`,
  `FileChooser`), `Popover`, `Menu`, the list of a `Select` and `Toast`: `show()`, `show(Window)`, `close()`,
  `close(CloseResult)`, `isShowing()`, `onClose(Consumer<CloseResult>)`. The fluent ones return the concrete type.
- **The result is how it closed, never a value**: `CloseResult.CONFIRMED` when an action of the overlay ran (a
  dialog button other than the cancel one, Enter on the primary button, a menu item, a value chosen in a picker or a
  select list), `CANCELLED` otherwise (Escape, the close button, a click outside, the cancel button, the end of a
  toast's delay, `close()`). It is never null, and the widget classes stay without a type parameter. A value goes
  through a typed `onConfirm`: `Dialog.onConfirm(Runnable)`, `PromptDialog.onConfirm(Consumer<String>)`,
  `ColorPickerDialog.onConfirm(Consumer<Color>)`, `FileChooser.onConfirm(Consumer<Path>)` (once per path chosen) and
  `onConfirmAll(Consumer<List<Path>>)`; `Dialog.onCancel(Runnable)` for the other way. Why: a listener of the value
  can never receive null, and a dialog subclass needs no generic parameter. `onConfirm(Runnable)` runs once per closing, `onConfirm(Consumer<Path>)` once per path; write
  a lambda (`onConfirm(() -> ...)`, `onConfirm(path -> ...)`): a method reference to an overloaded method
  (`onConfirm(System.out::println)`) fits both and does not compile.
- **`onClose` runs once per closing, on every path**, after the overlay left the window; the `onConfirm` listeners of
  a value run before it. `onClose(Runnable)` (lot 4) goes: one listener type. A `close()` while the listeners are
  told does nothing (it is closed already); once a listener showed it again, a `close()` is a new closing.
- **`show()` uses the window of the context** and throws an `IllegalStateException` naming `show(window)` when there
  is none yet; `show(null)` throws an `IllegalArgumentException`. Showing an overlay already shown does nothing (in
  another window it throws: close it first).
- **A closed overlay can be shown again.** Closing takes it out of the window; it is not destroyed and keeps its
  content, its state and its listeners (a picker starts again from its current value). `close()` on an overlay that is
  not shown does nothing, and so do its keys, `cancel()` and `pressPrimaryButton()` (false). `destroy()` is for good:
  a destroyed overlay cannot be shown again (the exception says to build a new one).
- **The window**: `showPopup(widget)` shows a widget that is no overlay on top (a pause screen), and hands an overlay
  over to `overlay.show(window)`; `closeTopPopup()` closes the one on top (an overlay `CANCELLED`, its `onClose`
  runs), `closePopup(widget)` any of them, wherever it is in the stack, or a `Popover` (lot 7; a `Toast` is no widget:
  `toast.close()`); `getPopupCount()`, `isPopup(widget)` (the stack: not the popovers),
  `notifications()` (never null). `addPopup` / `removePopup` are what the overlays call: internal since lot 7.
- **The focus after a closing** goes back to the widget that had it before the overlay opened, if it is still shown and
  enabled in what is now on top (the dialog below, or the window when no pop-up is left); else to the pop-up on top
  (a dialog: the keys reach it, Tab goes to its first field). An overlay closed while another is above it hands the
  focus it remembered to the one above (which had remembered a focus inside it).
- **Keys and clicks**, the defaults:

  | Overlay | Escape | click outside | Enter |
  |---|---|---|---|
  | `Dialog` and its subclasses | `cancel()` | nothing (`closeOnOutsideClick(true)`: `cancel()`) | the primary button |
  | `Popup` | `cancel()` | nothing (`closeOnOutsideClick(true)`: `cancel()`) | — |
  | `Popover` | closes | closes (`closeOnOutsideClick(false)` keeps it) | — |
  | `Menu`, the list of a `Select` | closes | closes | runs the item highlighted |
  | `Toast` | — | — | — (its close icon, or its delay) |

  `cancel()` runs the `cancelAction` when one is set (to ask before losing a form, or to refuse: a loading dialog),
  else closes `CANCELLED`. The close button of a dialog and its cancel button call `cancel()` too. A key first goes to
  the widget that has the focus (an `Enter` that validates a field, an `Escape` that leaves a search).
- **Dialog buttons**: `button(label[, action])` (the default look), `primaryButton(label[, action])` (the default button:
  Enter, the primary look, the last at the right), `cancelButton([label])`; each closes after its action (a button
  `CONFIRMED`, the cancel one through `cancel()`); an action that throws keeps the dialog open, and an action that
  calls a bare `close()` closes it `CONFIRMED` too, unless that action cancels (`cancel()`), calls `closeTopPopup()` or
  destroys the dialog: these close it `CANCELLED` (`close(result)` always gives the result asked). `confirmButton(label[,
  variant])` changes the label (and the look: `ButtonVariant.DANGER` stays red) of the primary button of a ready-made
  dialog. A second primary or cancel button, or `confirmButton` without a primary button, throws an
  `IllegalStateException` naming the call to use. `addFooter(widget)` puts any widget in the footer (it closes
  nothing); a subclass whose button closes by itself makes it the default with the protected `setPrimaryButton`.
- **Size**: the frame takes the least size of its content; a content that grows (`grow()`: lists, trees, scroll views
  and split panes grow by default) takes 80 % of the window. The sizes asked for (`size(w, h)`, `sizePercent(w, h)`,
  `minWidth`... which size the frame on a `Dialog`) are kept up to the window. A frame is never larger than the
  window. A `Popup` follows the same rule.
- **Ready-made dialogs**: `Dialog.confirm(title, message)` (Cancel and OK), `Dialog.alert(title, message)` (OK) and
  `Dialog.prompt(title, label)`, a `PromptDialog` (a field that has the focus, `text`, `placeholder`,
  `validator(text -> error or null)` which keeps it open with the message, `onConfirm(Consumer<String>)`).
- **Toasts**: `Toast.info/warning/error(title, text)` or `Toast.create(type, title, text)`, then `show()`;
  `window.notifications().info(title, text)` shows one at once and returns it.

### New pieces: the precise rules (lot 6, decided 2026-12-04)
- **Threads.** The UI thread is the thread of the loop (it runs `onCreate`, the input, the listeners and the frames). `Ewol.runLater(Runnable)` runs a task once at the start of the next frame, in the
  order posted, from any thread (from the UI thread too: next frame, not now). A timer is one of two calls, by what it
  refreshes: `widget.every(Duration, Runnable)` for an action that updates a widget (the widget holds the timer like its
  listeners, the loop holds it weakly, the action runs only while the widget is in the displayed window: not hidden or taken out of its parent, shown by its
  container (`displaysChild`), in an overlay that is shown (`Dialog`, `Menu`, `Popover`...), its window being the one the application
  shows; `destroy()` or
  the collection of the widget stops it: nothing to unsubscribe), and `Ewol.every(Duration, Runnable)` for what lives as
  long as the application (the timer holds its action, so what it captures, until the `Subscription` it returns is
  unsubscribed). Both run the action at the first frame after each period; `Duration.ZERO` runs at every frame; a late
  frame runs it once. A timer takes no owner: the widget is the owner of its own timer, and the application's timer is
  the application's. A task that throws (an `Error` as well, an assertion included) is logged and the others run; a timer whose action
  throws goes on, the error logged once with its stack trace (not once per frame), and is stopped, with a line in the log,
  after ten throws in a row (one that ends itself last would otherwise never end); after the end of the loop, what is posted is dropped. In debug, building a
  widget or changing one (anything that asks for a redraw or a layout) on another thread throws an
  `IllegalStateException` naming the thread and `Ewol.runLater`; before the loop runs there is no UI thread, so `main`,
  the tests without loop and production check nothing. Why: one rule, checked where every setter passes
  (`markToRedraw`, `requestUpdateSize`, the constructor), rather than a lock nobody can hold right. The frame tick of
  ewol's own widgets moved from gale's periodic thread to the UI thread (`UiLoop.FRAME`, internal), so no widget is
  touched elsewhere; `ObjectManager.periodicCall` / `timeCall` are gone.

- **`Select<T>`.** Items of any type; each shows as `itemText(Function<? super T, String>)` (`String.valueOf` by
  default: an enum, a record or a `File` needs no adapter class). The value is the item chosen:
  `getValue()/setValue(T)/value(T)` (null: none, the placeholder shows) replace `getSelectedValue`/`selectedValue`;
  `selectedIndex` stays (a position is another question than an item). The item API is the one of `ListView`: `add(T)`,
  `remove(T)` (the first equal item, false when absent, `remove(null)` false so `remove(getValue())` is safe),
  `removeAt(int)` (not `remove(int)`: `Select<Integer>.remove(3)` would be ambiguous), `clear()`, `getItem(int)`,
  `getItems()` (a copy), `getItemCount()`, `items(...)`/`setItems(...)`; `addItem`, `item`, `removeItem`, `clearItems` go.
  An item is never null. Factories: `Select.create(T...)`, `Select.create(List)`, `Select.<T>create()` (no item yet:
  the type is given). The event constants are `WidgetEvent<Object>` (a static constant has no `T`); `onChange(Consumer<?
  super T>)` gives the item typed. Downstream that used strings writes `Select<String>`. In debug (`-ea`), a `value(x)` or
  `selectedIndex(n)` that still has no item at the first drawing is logged once (a typo would otherwise show the
  placeholder without a word); the same for a `RadioGroup`.
- **`RadioGroup<T>`.** As `Select<T>`: each radio stands for a value, `getValue()/setValue(T)/value(T)` is the value of
  the radio checked, `onChange(Consumer<? super T>)`. A radio is made by the group: `add(value)` (text
  `String.valueOf`), `add(value, text)`, `add(value, widget)`; the inherited `add(widget)` and the other mutators of the layout
  (`insert`, `remove(widget)`, `replace`, `setChildren`) throw and name the call to use (a
  group holds radios, and a radio without value or a ghost radio would break `getValue`); `remove(T)` and `clear()` as
  on `Select`. `getSelected()` becomes `getSelectedRadio()` (the widget, beside
  the value). A radio's value is never null (`getValue()` is null when no radio is checked); a value set before its radio is checked when it arrives (as `selectedIndex`).
- **`ListView<T>`.** A framed list of items of any type, the item API of `Select<T>` and its rules (an item is never
  null, `remove(T)` the first equal one and `remove(null)` false, the selection follows its item, a selection set before
  its item waits for it, `setItems` keeps the item: it follows it to its new place, and nothing is selected when it is not in the new list; only an index the code asked for before the items exist waits for them). The selection is `getSelectedItem()/setSelectedItem(T)/
  selectedItem(T)` and `selectedIndex`, not `value`: a list is a view whose selection is the target of actions (delete,
  open), with the vocabulary of lists and trees (`onSelect`, `onActivate`, as `TreeView.getSelectedNode`), where a
  `Select` is an input whose value is submitted. Single selection; the user cannot unselect. `onSelect(Consumer<? super
  T>)` fires once per change made by the user (click, keys, letters typed), `onActivate` on a double click or Enter
  (Enter not taken when nothing is selected or nobody listens: a dialog's default button). A frame of the theme (border
  in the accent with the focus) holds the rows; the least size is 160 px by three rows, and the list grows and
  stretches like every scrollable widget. Rows drawn by the list, no widget per row (a cell factory is not in lot 6).
- **`Form`.** A final compound widget, built by composition (it holds a `Grid` of two columns that nobody else
  reaches; it is no `Grid`, so `form.add(w, 0, 1)` does not compile): `row(String label, Widget field)` and
  `row(Widget)` (a widget alone, in the column of the fields: a check box, the buttons). The field of a labelled row
  fills the width of its column (the form decides, the field's own `stretch` is not touched); a widget alone keeps its
  size. Defaults `gap(12, 8)` (no column gap while no row has a label), the tweaks stay (`gap`, `columnWidth(0, w)` to
  align two forms, `padding`) with the common fluent; the label of a field at least twice as high as the label sits at
  the top of its row. `getRowCount()`, `getLabelText(row)` (the label stays the form's: a widget is in one place), `getField(row)` read it. A
  `CompoundWidget`: no `setContent` nor `content` (lot 7; they threw before). Labels are made by the form from the text; label-for (a click on the label
  focuses the field) is not in lot 6. Lot U2: `getValues()` gives the application's fields (keys of the map, row
  order) with their values, and `summary()` the error summary, a widget of the form's that the application places
  (one per form, made at the first call).
- **Start.** `Ewol.run(String[] args, EwolApplication application)` is the one entry point: a lambda is the whole `main` of an
  application without lifecycle callbacks (`EwolApplication` is a `@FunctionalInterface`), an implementation is one with
  them; it calls `Ewol.init()` (which a second call ignores). `EwolApplication` keeps `onCreate` alone
  abstract (the others are empty defaults). `EwolContext.show(Window)` replaces
  `setWindows` (one verb with the overlays' `show()`); a window's `size(w, h)` (its `width` / `height`, as a dialog's
  frame) sizes the window of the system when it is shown, in logical pixels. `Window.create(title)` beside the public
  constructor (a subclass still builds its screen in its constructor).

### Public surface: the precise rules (lot 7, decided 2026-12-04)
- **No `module-info`: Java visibility and an `internal` package.** A module would protect nothing and cannot be built
  today: gale, etk, esvg, esignal and loader3d ship neither a `module-info` nor an `Automatic-Module-Name` (a
  `module-info` of ewol would have to `requires` an `org.atriasoft.gale` module that does not exist); `xml-apis`
  (batik, through esvg) splits the `javax.xml` packages of `java.xml`, which the module path refuses; and ege,
  dementia and the editors run on the classpath, where the `module-info` of a jar is ignored. So the surface is
  what Java visibility allows, `PublicSurfaceTest` checks its rules, and `org.atriasoft.ewol.internal` holds what
  must be public for ewol's own packages but is no API (`WidgetInternals`, `UiLoop`, `JsonHelper`, `OwnerListeners`):
  its `package-info` says so, and anything in it may change or disappear in any version without notice nor
  migration. `WidgetInternals.register` refuses any caller but `Widget`.
- **XML.** The widget XML is gone: `Composer`, `WidgetDeserializer`, the Jackson XML annotations of the widgets and
  the `dataformat.xml` requirement. What stays is no widget tree: the JSON of the themes, the color files and the
  translations (jackson-databind, `internal.JsonHelper`), the markup of a text (`<b>`, `<i>`, `<font>`, `<br>` of
  `TextBase`, `Label.markup`) and SVG (esvg).
- **Three surfaces.**
  - *The widget user* (public): the properties (`getX` / `setX` / `isX` and the fluent `x(v)`), the events (`onX`,
    `subscribe`), the children (below), `requestFocus()` / `requestFocus(FocusCause)` / `releaseFocus()`,
    `requestRedraw()` / `requestRedrawTree()` / `requestLayout()` / `isRedrawNeeded()`, `getMeasuredMinSize()` /
    `getMeasuredMaxSize()`, `getSize()` / `getOrigin()`, `getWindow()`, `dispose()` / `isDisposed()` (a widget
    disposed with the focus in it takes the focus away: nobody has it, the keys reach no widget out of the window), `findById` /
    `id(...)` / `getId()` / `getUid()`; `Window.closePopup(widget)`, `EwolContext.getFocusedWidget()`.
  - *The widget author* (protected, for a subclass): `measure()` (and `Box.measure(insideMinSize)`), `onLayout()`,
    `setSize` / `setOrigin` / `setOffset`, `layoutInSlot`, the hooks `onDraw`, `onRegenerateDisplay`, `onEventInput`,
    `onEventEntry`, `onEventShortCut`, `onEventClipboard`, `onDispose`, the `system*` methods (to observe an event
    without consuming it), `consumeRedraw()`, `setParent` / `removeParent` / `requestDestroyFromChild`,
    `grabEvents()` / `unGrabEvents()`, `drawWidgetTree`, `px(...)`. A protected method cannot be called on another
    widget from another package: a container reaches its children through the protected static helpers
    `measureChild`, `placeChild`, `placeChildInSlot`, `drawChild`, `regenerateChild`, `hitChild` (the widget under the pointer
    among a child and what it holds, in the container's own `getWidgetAtPos(pos)`, the hit-test hook, protected);
    `getChildAlign()`,
    `notifyTooltipPointer` (a layer that forwards the pointer) and the static `cameraTranslation` (a widget that draws
    its own viewport, a 3D scene) are protected too. The fields an author reads and writes are the layout state of
    `Widget` (`minSize`, `maxSize` in `measure()`, `size`, `origin`, `offset`) and the scroll of a `ScrollableWidget`
    (`scrollOrigin`, `maxSize`); every other field of a widget is private or package-private (the flags are set with
    `setFocusable`, `setTabStop`, `setStretch`, `setVisible`, which redraw and lay out). A container of an application
    extends `SingleContainer` or `MultiContainer` (they parent the children). `AuthorWidgetTest` is such code, in a
    package of its own: a widget that draws, a container that places, draws and regenerates its child with the helpers, a
    widget that replaces the system drawing like the 3D scene of ege; the test composes their painters into a picture
    and reads its pixels, and `tools/author-render.sh` draws the same widgets with OpenGL (Xvfb, Mesa) and checks the
    pixels of the real frame. Hooks of a widget: `Select.setDisplay(widget)` / `updateDisplay()`,
    `Dialog.setPrimaryButton(button)`.
  - *Internal*: package-private (`Window.addPopup` / `removePopup` / `sysDraw`, `Widget.setFocus`, the `subWidget`
    fields of the containers; the title, the child and the pop-ups of a `Window` are private: `getTitle()`,
    `getContent()`, `getPopupCount()`), or in `org.atriasoft.ewol.internal`: `WidgetInternals` is the bridge the context, the
    overlays of the other packages and ewol's tests use to call an internal of a widget.
- **How the rules are checked.** `PublicSurfaceTest` reads the compiled classes: no public method of a widget is
  named like an internal (`measure`, `onLayout`, `setSize`...), `system*`, or an `on*` hook (an `on*` method that
  registers no listener: `onDraw`, `onRegenerateDisplay`, `onEventInput`, `onGetFocus`...); no public or protected
  method keeps an old name (the rename table, `setPropertyX`, `signalX`); no field of a widget class is public, and
  a protected one is in its list of author fields; a widget class is final unless listed as open. A hook redeclared
  `public` by a subclass, a public field or a new open class fails it. The open classes are compared by their qualified
  name, nested classes included; every public method that gives a widget out of another one is in a list of the test
  (the application's own widgets: `getContent`, `getChildren`, `Form.getField`, the slots of a tab view
  `TabView.getAfterTabs` / `getBarEnd`, `StatusBar.getWidget`, `Toolbar.getItemWidget`...; a new one is a decision), and a
  compound widget that overrides `getChildren()` to give its parts fails it. `getWidgetAtPos`, `getTooltipOwner`,
  `isInside` (protected, for a box), `ringRadius`, `getFrameBounds`, `getFocusScope` and `getWidgetAtPosForInspection` are
  no public method of a widget (the input manager, the tooltips and the inspector reach them through `WidgetInternals`).
  The internal `extentIn`, `fillsSlot`,
  `getEffectiveAlign` and `collectEmptyWidgets` are package-private, `getCreationTrace` is removed;
  `getSourceLocation()` stays public on purpose (where the widget was built, for a log of the application).
- **Still public, internal in fact** (they cross ewol's packages: `widget`, `widget.meta`, `widget.notification`,
  `context`; hiding them means a bridge per call, more than this lot): `EwolContext.getWidgetManager()` /
  `getObjectManager()`, `Widget.getWidgetManager()`, `Window.getPopoverManager()` / `getTooltipManager()`, the classes
  `WidgetManager`, `ObjectManager`, `PopoverManager`, `TooltipManager`, the input calls of `EwolContext`
  (`inputEvent*`, `onPointer`, `onKeyboard`, `requestLayout`...) and `EwolObject` (not folded into `Widget`). Downstream
  used one (`getWidgetManager().focusGet()`, now `getFocusedWidget()`).
- **Children.** `content(w)` / `setContent(w)` / `getContent()` for one child (`SingleContainer`, `Window`, `Popup`,
  `Dialog`: the body, inside its frame, which is the dialog's own), `add(w...)`, `insert(i, w)`, `remove(w)`,
  `clear()`, `replace(a, b)`, `setChildren(list)` for several. `getChildren()` gives the widgets the application put in,
  in a list that cannot be changed (nothing done to it changes the widget): the content of a `SingleContainer`, a `Box`, a
  `Popup`, a `Dialog`, a `Button` or a `RadioButton`, the children of a layout, and nothing for a `CompoundWidget`;
  `SplitPane.first(w)` / `second(w)` (`setFirst` / `getFirst`...), `Grid.add(w, row, col)` / `remove(w)` / `clear()`.
- **A compound widget keeps its parts.** A widget built from widgets of its own extends `CompoundWidget` (its part:
  `setPart` / `getPart`, protected) or `AbstractBox` (the same with the look of a box: background, frame, padding,
  margin), never `SingleContainer`, `Box` nor a layout: `Select`, `ColorPicker`, `CheckBox`, `Section`, `Form`,
  `NumberField` (a row of its entry and its buttons), `RadioGroup` (a row or a column of its radios, `gap` kept),
  `TextField`, `CheckMark`, `RadioMark` have no `setContent` / `getContent` / `add` / `insert` / `remove(w)` /
  `replace` / `setChildren`: the call does not compile (lot 7; it threw an `IllegalStateException` before). What they
  show is said by their own methods: `Section.add(widgets...)` fills the body, `CheckBox.text(...)`,
  `RadioGroup.add(value, widget)`, `Select.items(...)`. `RadioGroup.remove(value)` and `RadioGroup.clear()` destroy
  the radios (a container's `remove(w)` / `clear()` only detach); the widget given to `add(value, widget)` is not
  destroyed, it stays in the destroyed radio and leaves it when another container takes it. `getChildren()` gives none of the parts: a part given
  out could be added to, emptied or have a widget taken out behind the back of its compound (a radio taken out of the row
  of a `RadioGroup` left the group out of step). Tab, the shortcuts of a window and the layout warnings walk the tree
  through the package-private `treeChildren()` (ewol's tests reach it through `TestAccess.treeChildren`), which gives the
  parts too. What still leads to a part from outside is the focus (`getFocusedWidget()` gives the leaf that has it) and
  `findById` (the ids the application set). The exception that stays: `PromptDialog`, `FileChooser` and `ColorPickerDialog` are `Dialog`s, whose
  content API is public (`Dialog.content(w)`); they refuse `setContent` and `clearContent` with an
  `IllegalStateException` naming `Dialog.create().content(widget)` (a dialog base without the content API would mean
  splitting `Popup` and `Dialog` as `Box` was split: left for later). `RadioButton.content(w)` goes next to the mark. Final: `Button`, `CheckBox`, `RadioButton`, `RadioGroup`, `Section`,
  `Form`, `PromptDialog`, `CheckMark`, `RadioMark`, `SplitPane`, `ColorPickerDialog`, `FileChooser`, `Menu`, `MenuBar`,
  `MenuItem`, `MenuSeparator`, `ShortcutBadge`, `Popover`, `PopoverTrigger`, `Toast`, `SelectList`, `NumberField`,
  `ListView`, `TreeView`, `ColorPicker`, `SelectPopup` (lot 7: ewol's tests reach their parts through `TestAccess`, in
  the package of the widget, in the tests only), the parts of the color picker and of the file chooser. Open, made to be extended: `Widget`, `SingleContainer`, `MultiContainer`,
  `Box`, `LinearLayout`, `Row`, `Column`, `Stack`, `Grid`, `ScrollView`, `ScrollableWidget`, `AbstractCellList`,
  `FileList`, `Window`, `Popup`, `Dialog`, `TextField`, `Select`, and the leaves `Label`, `Icon`, `Image`, `SvgLabel`,
  `Slider`, `ProgressBar`, `Spacer`; abstract, made to be extended: `CompoundWidget`, `AbstractBox`. A new open class
  is a decision: it goes in `PublicSurfaceTest` and here.
- **The review points.** `Switcher` is removed (never finished, no user). The dead members are removed
  (`setInitImage`, `getObjectNamed`, `getStatic`, `get/setStatusResource`, `calculateSize`, `Icon.color`, the second ways
  `subWidgetAddBack/AddEnd/AddFront`, `subWidgetUnLink`, `subWidgetRemoveAllDelayed`, `SplitPane.left/right/top/bottom`,
  the color configuration of `Window`...). `CompositingGC` strokes its three `addRectangle` the same way: a band of the
  stroke width inside the rectangle (the sides of the `Vector2f`-radius version and of the square one were centered on
  the edge, half outside, cut where the widget clips). The Showcase starts with `Ewol.run(args, context -> ...)`.
- **Left for later** (they change what an application writes beyond this lot): `EventInput.inputId()` → `button()`,
  `StyleState` as an `EnumSet`, `StyleKey`, one painter API (`CompositingDrawing` + `CompositingGC`; the three
  `addRectangle` of `CompositingGC` take a position and a size since lot 7), `DialogSkin` folded into the theme,
  esignal `connectAuto`, `LinearLayout.setMode(DisplayMode)` (kept: `Row` / `Column` cover it), the managers above.
- **Migration.** `tools/migrate-surface` rewrites the call sites (attributed by javac against the ewol of before lot 7)
  and lists what it cannot decide: an internal called on another widget (use the helpers, or `requestLayout()`), a
  result of `subWidgetAdd` used as an index, a write to a `subWidget` field, a subclass whose own `getContent` /
  `setContent` (or `add`, `clear`, `measure`... any new name) already meant something else, a call that would call the
  method it is in. A method of yours that has the new name of an ewol method is listed as a NOTE. It also puts
  back to `protected` the public overrides of methods that are protected now (a NOTE per site), turns `setOrigin` / `setSize` /
  `onChangeSize` of a child in a row into `placeChild(child, origin, size)`, `setContent(null)` and `subWidgetRemove()`
  into `clearContent()`, and lists the content and children calls on the compound widgets (`Select`, `CheckBox`,
  `ColorPicker`, `Form`, `Section`, `NumberField`, `RadioGroup`, the dialogs with their own body) with what to use.
  The protected fields of the widgets that became private (`propertyCanFocus`, `propertyHide`, `name`, `parent`...) are
  replaced by their setter or getter when that is exact, and listed otherwise; the layout state (`size`, `origin`...) stays.
  It lists the classes that became `final` and are extended (compose them), the 4-argument `addRectangle` whose second
  argument is a size now, and the `getChildren()` of a compound widget (empty now: a NOTE when the result is indexed or iterated),
  `getWidgetAtPos` / `getTooltipOwner` called on another widget (UNDECIDED: `hitChild(child, pos)` in a container; a public
  override of `getWidgetAtPos` goes back to protected, and one left public still compiles), an unqualified call renamed
  inside an inner class that has a method of the new name (UNDECIDED: Java would bind it to the inner class); `Box.panel(null)` and
  `subWidgetReplace(a, null)` become `Box.panel()` and `remove(a)`.

### Fail loud, one way to build
- A widget built before the context throws an `IllegalStateException` with the fix in the message.
- An unknown style key throws in debug and logs once in production.
- All widget calls happen on the UI thread; `Ewol.runLater(Runnable)` comes from elsewhere, and a periodic update is `widget.every(Duration, Runnable)` (or `Ewol.every` for the application's). In debug, an assertion checks the thread.
- Java fluent is the only way: widget XML is removed.
- The internals are not public: `system*`, `measure`, `setSize`, `setOrigin`, `onLayout` are protected (the widget author), the rest package-private or in `org.atriasoft.ewol.internal`; the managers are still reachable (lot 7 above).

### Mouse cursors (lot U6, 2026-12-06)
- `Widget.getCursor()` returns what the application gave (`cursor(Cursor)` / `setCursor(Cursor)`), `null` when it gave none: it is no longer the
  shape the window shows. The shape of a widget comes from `getCursorAt(Vector2f)` (the style key `mouse-cursor`, read in the states).
- `Widget.setCursor` no longer pushes the shape to the window: it asks the `InputManager` to refresh from what the pointer is on, so a cursor set
  on a widget the pointer is not over shows nothing. Downstream code that read `getCursor()` as the window's shape, or called `setCursor` to
  change the window's cursor, now sets it on the widget (or `GaleApplication.setCursor` for the window as a whole). ege, dementia,
  eMapFactory and eMapFactoryZeroK use neither (checked 2026-12-06).

---

## Rename map (old → new)


### Classes
| Old | New | Note |
|---|---|---|
| `Windows` | `Window` | `Window.create(title)`, public constructor |
| `Gird` | `Grid` | top-down, column weights |
| `Sizer` (`Sizer.vertical/horizontal`) | `Column` / `Row` (keep `LinearLayout` as the base) | |
| `Layer` | `Stack` | |
| `ContainerN` | `MultiContainer` (internal base) | |
| `Container` | `SingleContainer` (internal base) | |
| `ContainerToggle` | removed (lot 7: `Switcher` was never finished and had no user; a `Stack` and `visible(...)`) | |
| `Entry` | `TextField` | |
| `NumberInput` | `NumberField` | double API, `decimals` |
| `Tick` | `CheckMark` (internal to `CheckBox`) | |
| `RadioIndicator` | `RadioMark` (internal) | |
| `ImageDisplay` | `Image` | |
| `LabelOnSVG` | `SvgLabel` | |
| `PopUp` | `Popup` | |
| `ColorPickerPopup` | `ColorPickerDialog` | it is a `Dialog` |
| `MenuPopup` | `Menu` | an overlay (lot 5) |
| (new) | `Overlay`, `CloseResult`, `PromptDialog` | the overlay contract, how it closed, `Dialog.prompt` (lot 5) |
| `Composer` | removed (lot 7: widget XML is gone) | |
| `WidgetScrolled` | `ScrollableWidget` | |
| `WidgetList` | `AbstractCellList` (+ new `ListView<T>`) | |
| `FieldSet` | `Section` | `checkable`, `checked` |
| `DialogSkin` | (fold into a theme) | |
| `Worker` | removed (lot 6: no user left) | |
| `EwolContext.setWindows` | `app.show(window)` (`EwolContext.show`; `show(null)` throws) | lot 6; with `Window.create(title)`, `Window.size(w, h)` |

### `Widget` (common)
| Old | New |
|---|---|
| `setPropertyX` / `getPropertyX` / `isPropertyX` | `setX` / `getX` / `isX` |
| `expand(x, y)`, `expandX`, `expandY`, `setPropertyExpand(Vector2b)` | `grow()` / `grow(weight)` (on the parent's axis; no per-axis variant) |
| `fill(x, y)`, `fillX`, `fillY` | `stretch()` (across the axis; no per-axis variant) |
| `expandIfFree(..)` | remove (use `grow`) |
| `gravity(Gravity)` | `align(Alignment)` |
| `hide(boolean)`, `getPropertyHide` | `visible(boolean)`, `isVisible` |
| `disabled(boolean)` / `getPropertyDisabled` | keep `disabled`, or `enabled(boolean)` / `isEnabled`; one pair only |
| `canFocus(boolean)` / `setPropertyCanFocus` | `focusable(boolean)` |
| `tabStop(boolean)` | `tabStop(boolean)` (implies `focusable`) |
| `minSize(Dimension2f)`, `minSizePixel(x,y)`, `minSizePixelX/Y` | `minSize(w, h)`, `minWidth(w)`, `minHeight(h)` |
| `maxSize*` | `maxSize(w, h)`, `maxWidth`, `maxHeight` |
| `setNoMinSize` / `setNoMaxSize` | `clearMinSize` / `clearMaxSize` |
| `keepFocus()` | `requestFocus()` |
| `keepFocusFromKeyboard()` | `requestFocus(FocusCause.KEYBOARD)` |
| `setFocus()` / `rmFocus()` | internal / `releaseFocus()` |
| `markToRedraw()` | `requestRedraw()` |
| `markToRedrawTree()` | `requestRedrawTree()` |
| `requestUpdateSize()` | `requestLayout()` |
| `needRedraw()` | `consumeRedraw()` (and a non-destructive `isRedrawNeeded()`) |
| `calculateMinMaxSize()` / `getCalculateMinSize()` / `getCalculateMaxSize()` | `measure()` (protected) / `getMeasuredMinSize()` / `getMeasuredMaxSize()`; `Box.calculateMinMaxSizeChild(v)` → `measure(v)` (lot 7) |
| `onChangeSize()` | `onLayout()` (protected) |
| `setSize` / `setOrigin` / `setOffset` | protected (a container: `placeChild(child, origin, size)`) |
| `setMouseLimit(n)` / `getMouseLimit` | `setMaxClickCount(n)` / `getMaxClickCount()` (no fluent: a knob of the widget author, set in its constructor) |
| `shortCutAdd(..)` (protected) + `signalShortcut` | `shortcut(String, Runnable)` (public) |
| `getWindows()` | `getWindow()` (walks the parents) |
| `destroy()` / `autoDestroy()` | `dispose()` (one public), internal `onDispose` |
| `getSubObjectNamed` / `EwolObject.getObjectNamed` | `findById(String)` |
| `setName` / `getName` | `id(String)` / `getId()` (and rename the int id to `getUid`) |
| `getStatusResource` / `setStatusResource`, `getStatic` | remove |

### Containers and children
| Old | New |
|---|---|
| `setSubWidget(w)`, `child(w)`, `content(w)` (Windows, PopUp, ScrollView), `Dialog.setContentWidget` | `content(w)` / `setContent(w)` (`Dialog.setContent` / `getContent`: lot 5; `Window.setSubWidget` and `getContent`: lot 7) |
| `getSubWidget()` | `getContent()` |
| `setContent(null)` / `content(null)` / `setSubWidget(null)` (to empty) | `clearContent()` (null throws: lot 7) |
| `subWidgetAdd/AddBack/AddEnd`, `Sizer.add`, `Layer.add`, `FieldSet.add` | `add(Widget...)` (returns `this`) |
| `subWidgetAddFront/AddStart` | `insert(0, w)` |
| `subWidgetRemove(w)` / `subWidgetUnLink(w)` (`Grid.subWidgetRemove` too) | `remove(w)` |
| `subWidgetRemoveAll()` / `subWidgetRemoveAllDelayed()` (`Grid.subWidgetRemoveAll` too) | `clear()` |
| `subWidgetReplace(a, b)` | `replace(a, b)` |
| `getSubWidgets()` / `setSubWidgets(list)` | `getChildren()` / `setChildren(list)` |
| `Sizer.border(Dimension2f)`, `Sizer.padding(float)`, `getPropertyBorderSize` | `padding(float)` |
| `Sizer.setPropertyMode(DisplayMode)` | `Row` / `Column` (or `orientation(Orientation)`) |
| `ContainerN.lockExpand(x, y)` | remove |
| `Gird.add(col, row, w)`, `subWidgetAdd(col, row, w)` | `Grid.add(w, row, col)` (row first) |
| `Gird.setColNumber/setColSize/setRowSize/rowSize` | `columns(weights...)`, `rowHeight` |
| `Gird.setGravityButtom/gravityBottom/gravityTop` | remove (top-down) |
| `SplitPane.first/second/left/right/top/bottom/setFirstWidget/setSecondWidget` | `first(w)` / `second(w)`, `setFirst` / `getFirst` / `setSecond` / `getSecond` (lot 7) |
| `RadioGroup.addRadio/addRadioWidget` | `add(value)` / `add(value, text)` / `add(value, widget)` (lot 6: each radio has a value; the inherited `add(widget)` throws) |
| `Windows.popUpWidgetPush(w)` / `pushPopup(w)`, `FileChooser.show(windows)`, `MenuPopup.show(windows)` | `overlay.show()` / `show(window)`; `window.showPopup(w)` for a widget that is no overlay (lot 5) |
| `Windows.popUpWidgetPop()` | `window.closeTopPopup()` (an overlay closes `CANCELLED`: its `onClose` runs) (lot 5) |
| `Windows.popUpCount()` / `isPopUp` | `getPopupCount()` / `isPopup` (lot 5) |
| `Windows.getNotification()` / `getNotificationManager()` | `notifications()` (never null) (lot 5) |
| `Dialog.destroy()` / `autoDestroy()` (to close), `Dialog.handleClose()`, `MenuPopup/SelectPopup.close()`, `Popover.closePopup()`, `NotificationManager.dismiss(toast)` | `close()` / `close(CloseResult)`; a subclass that decided what Escape and the close button do overrides `cancel()` (lot 5) |
| `NotificationManager.showToast(type, title, text)`, `Toast.overridePosition/Width/Timeout` | `notifications().show(type, title, text)` or `Toast.create(type, title, text).show()`; the overrides keep their names (lot 5) |
| `Windows.sysDraw()` | internal |

### Events and signals
| Old | New |
|---|---|
| `signalX` public non-final fields (37) | removed: a `WidgetEvent<V>` constant per event (`Button.CLICK`), `onX(listener)` and `subscribe(Cls.X, listener)` → `Subscription`; `emit` is protected |
| `Widget.keepConnection(...)` | remove (the widget keeps its listeners) |
| `Button.onDown/onUp`, `signalDown/signalUp` | `onPress` / `onRelease` |
| `CheckBox/CheckMark/RadioButton.signalClick/signalDown/signalUp`, `TextField.signalClick`, `ProgressBar.signalValue` | remove (`onChange` for the boxes: a click on the label toggles) |
| `Widget.signalShortcut`, `shortCutAdd/shortCutClean/shortCutRemove` (protected) | `shortcut(keys, action)` (public, fluent, throws for unknown keys) |
| (new) | `onFocus(Runnable)` / `onBlur(Runnable)`: the focus came into / left the widget or one under it |
| `ThemeManager.signalThemeChanged` | `ThemeManager.onChange(owner, (owner, theme) -> …)` → `Subscription` |
| `TreeView` (raw), `onSelect(Consumer<TreeNode<?>>)`... | `TreeView<T>`, listeners `Consumer<TreeNode<T>>`; a `TreeNode` change redraws its view |
| `SelectPopup.signalSelectionChanged`, `SelectList.signalChoose/signalCancel`, the signals of the parts of the color and file dialogs | `onChoose(IntConsumer)`, `onCancel`, `onChange`, `onPick`, `onCommit`, `onStep`, `onSelect`, `onNavigate`... (internal parts) |
| `Button.signalEnter` / `signalLeave` | `onHoverEnter` / `onHoverLeave` |
| `Entry.signalEnter` / `onEnter` | `onSubmit` |
| `Entry.signalModify` / `onModify` | `onChange` |
| `Label/Icon/ImageDisplay/LabelOnSVG.onPressed` / `signalPressed` | `onClick` |
| `MenuItem.onSelect` | `onClick` |
| `CheckBox/RadioButton/Slider/NumberInput.onValueChange` | `onChange` |
| `NumberInput.onDoubleValueChange` / `signalValueDouble` | `onChange(Consumer<Double>)` (single) |
| `ColorPicker/ColorPickerPopup.onColorChanged` | `onChange` |
| `Select/RadioGroup.onSelectionChanged(Consumer<Integer>)`, `Select.onSelectionChanged(BiConsumer<Integer, String>)` | `onChange(Consumer<T>)` + `onIndexChange(IntConsumer)`; `Select.onChange(BiConsumer<Integer, String>)` for the (index, item) listener (a reference to an overloaded method such as `list::add` is ambiguous between the two `onChange`: write the lambda) (lot 4: `T` was `String`; `Select<T>`, `RadioGroup<T>` since lot 6) |
| `SplitPane.onSplitChange` / `signalSplitChanged` | `onChange` |
| `FieldSet.onActivate/onDeactivate` | `Section.onCheckedChange(Consumer<Boolean>)` |
| `TreeView.onSelect/onActivate/onExpand/onCollapse/onColumnAction` | keep (already consistent) |
| `Dialog.onCancel(action)` (replaces the closing) / `setCancelAction` | `cancelAction(action)` |
| `ColorPickerPopup/FileChooser.onCancel(listener)` | `onCancel(listener)` (the dialog closes), on `Dialog` as well |
| `Dialog.onClose` / `signalClose`, `MenuPopup/SelectPopup.signalClosed`, `Popover.signalDismissed`, `Toast.signalDismiss` | `onClose(Consumer<CloseResult>)` everywhere, `Dialog.onConfirm(Runnable)` / `onCancel(Runnable)` (lot 5; lot 4 had `onClose(Runnable)`) |
| `ColorPickerPopup.onValidate`, `FileChooser.onValidate/onValidateAll`, `signalValidate(String)`, `signalValidatePaths` | `onConfirm(Consumer<Color>)`, `FileChooser.onConfirm(Consumer<Path>)` / `onConfirmAll(Consumer<List<Path>>)`; the `VALIDATE` events are `CONFIRM`, the `CANCEL` events go (`onCancel`, `Dialog.CLOSE`) (lot 5) |
| `ObjectManager.periodicCall.connect(...)` | `widget.every(Duration, Runnable)` for an action that updates a widget (the widget holds the timer, it runs only while the widget is displayed and stops with `destroy()`: nothing to unsubscribe); `Ewol.every(Duration, Runnable)` → `Subscription` for a timer of the application, unsubscribed where the `Connection` was closed (the old tick: `Duration.ofMillis(100)`; `Duration.ZERO` for every frame) (lot 6) |
| (new) | `Ewol.runLater(Runnable)`: back to the UI thread from any thread (lot 6) |
| `esignal connectAuto(owner, f)` | `connect(owner, f)` (weak owner), only for global signals (esignal, not done: ewol's global events hold their owner themselves) |

### Widget properties
| Old | New |
|---|---|
| `Label.setPropertyValue` / `text` | `setText` / `text` (plain) + `markup(String)`; `Label.escape` → `TextBase.escapeMarkup` |
| `Label.setPropertyFontSize(int)` / `fontSize` | `fontSize(float)` (state the unit) |
| `Label.isPropertyAutoTranslate` | `isAutoTranslate` |
| `Entry.setPropertyValue` / `value` | `setText` / `text` |
| `Entry.setPropertyTextWhenNothing` | `setPlaceholder` |
| `Entry.setPropertyMaxCharacter` / `maxCharacters` | `setMaxLength` / `maxLength` |
| `Entry.isPropertyPassword` | `isPassword` |
| `Entry.enterPassesOn(boolean)` / `setEnterPassesOn` | `submitPassesToDialog(boolean)` |
| `CheckBox.setPropertyValue(Boolean)` / `getPropertyValue()` | `setChecked(boolean)` / `isChecked()` |
| `CheckBox.setPropertyLabel` | `setText` |
| `Button.label(String)` | `text(String)` (`getText` / `setText` / `text`, as `Label`, `TextField`, `CheckBox`, `RadioButton`, `MenuItem`; phase 2 lot 1, `tools/migrate-text`) |
| `Button.createLabelButton(String)` | `Button.create(String)`; `primary(text)`, `danger(text)`, `icon(name)` without action too (phase 2 lot 1, `tools/migrate-text`) |
| (new abstract method) `NotificationManager.getToasts()` | a custom manager (a class extending `NotificationManager`) implements it: the toasts it shows now, the queued ones left out; `hasActiveToasts()` is derived from it (phase 2 lot 1, by hand: `tools/migrate-overlays` notes each such class) |
| `RadioButton.selected` / `isSelected` / `setPropertyValue` | `checked` / `isChecked` / `setChecked` |
| `FieldSet.setEnabled/isEnabled` | `Section.setChecked/isChecked` |
| `FieldSet.setPropertyTitle` | `setTitle` |
| `MenuItem.enabled(boolean)` / `isItemEnabled` | remove; use the `Widget` flag |
| `Slider.setPropertyMinimum/Maximum` / `min` / `max` | `setMin` / `setMax`, `range(min, max)` |
| `NumberInput.mantis(n)` / `setPropertyMantis` | `decimals(n)` |
| `NumberInput.getValueAsDouble` / `getPropertyValue (long)` | `getValue()` (double) |
| `ProgressBar.setPropertyColorOn/Off/Border`, `colorOn/colorOff` | `fillColor` / `trackColor` / `borderColor` |
| `ProgressBar.value(0..1)` / `percent(0..100)` | `progress(0..1)` only |
| `Box.setPropertyColor` / `color(..)` / `background(..)` | `background(Color)` only |
| `Box.border(width, color)` / `borderWidth(DimensionInsets)` / `borderColor` | `border(width, color)`, `borderWidth(float)`, `borderColor(Color)` |
| `Box.radius(float)` / `borderRadius(DimensionBorderRadius)` | `cornerRadius(float...)` |
| `Icon.fill(Color)` / `setPropertyFillColor` | `tint(Color)` |
| `Icon.background(Color)` / `setPropertyBackgroundColor` | `secondaryTint(Color)` |
| `Icon.size(Dimension2f)` / `setPropertyIconSize` | `iconSize(float)` |
| `Icon.icon(name)` / `source(Uri)` | `Icon.create(name)` / `Icon.create(Uri)` (and `icon(name)` / `source(uri)` to change it) |
| `ImageDisplay.setPropertySource` | `setSource` / `source` |
| `ImageDisplay.setCustumSource` | `setSource(BufferedImage)` |
| `ImageDisplay.isPropertyKeepRatio` | `isKeepAspectRatio` |
| `ImageDisplay.setPropertyPosStart/Stop` | `cropStart/cropEnd` |
| `PopUp.setPropertyCloseOutEvent` / `closeOnOutside` | `closeOnOutsideClick` everywhere |
| `Dialog.setDialogSize(4 floats)` / `dialogSize` | `minSize` / `maxSize` of the frame; `size(w, h)` (lot 5) |
| `Dialog.setDialogSizePercent` / `dialogSizePercent` | `sizePercent(w, h)` (lot 5) |
| `Dialog.addFooterWidget` / `footer` | `button(...)`, `addFooter(w)` (lot 5) |
| `Dialog.setDefaultButton` / `defaultButton`, `getDefaultButton`, `activateDefaultButton` | `primaryButton(label, action)`; protected `setPrimaryButton(button)` for a subclass; `getPrimaryButton`, `pressPrimaryButton` (lot 5) |
| `ColorPickerPopup.selectLabel`, `FileChooser.validateLabel`, `setPropertyLabelSelect/Validate` | `confirmLabel` |
| `FileChooser.setPropertyLabelTitle` / `getPropertyLabelTitle` | `setTitle` |
| `TreeView.setShowAlternateRowBackground` / `alternateRowBackground` | `stripedRows` |
| `Windows.setPropertyTitle` / `title` | `setTitle` / `title` |
| `Windows.focusFirstOnTab` | `tabFromNothing(boolean)` |
| `Windows.setPropertyColorConfiguration` | remove (theme) |
| `Spacer.color` / `setPropertyColor` | `background` |

### Constants, enums, typos, context
| Old | New |
|---|---|
| `Distance.POURCENT` / `UNKNOW` | `PERCENT` / `UNKNOWN` |
| `WidgetScrolled.ScrollingMode.scroolModeNormal/Center/Game` | `ScrollMode.NORMAL/CENTER/GAME` |
| `originScrooled`, `scroollingMode`, `subExpend`, `gavityButtom` | `scrollOrigin`, `scrollMode`, `childrenGrow`, (removed) |
| `WidgetList.clearOObjectList`, `addComposeElemnent` & co. | `clearObjects`, `addComposeElement` |
| `TextBase.disableAlignement` | `disableAlignment` |
| `EwolContext.inputEventTransfertWidget`, `EVENTINPUTTYPETRANSFERT` | `transferInput`, `TRANSFER` |
| `EwolContext.getEObjectManager()` | `getObjectManager()` (internal, still public: lot 7) |
| `EwolContext.requestUpdateSize()`, `getWindows()` | `requestLayout()`, `getWindow()` (lot 7) |
| `EwolContext.setInitImage` (no-op) | remove |
| `CompositingText/TextBase.drawD/drawMT` | `drawDepth` / `drawMatrix` (or internal) |
| `CompositingDrawing` (setPos/rectangle) + `CompositingGC` (addRectangle/setPaintFillColor) | one painter API |
| `EventInput.inputId()` (1, 3, 4, 5) | `button()` → `MouseButton.LEFT/RIGHT/WHEEL_UP/WHEEL_DOWN` |
| `StyleState.HOVER…` (int) | `EnumSet<StyleState>` |
| Style keys `"background"`… | `StyleKey.BACKGROUND`… |
| `EwolApplication` (6 methods, 5 mandatory) | `default` no-ops but `onCreate`; `Ewol.run(args, app -> …)` (lot 6) |

---


## Lots

0. Bugs that no decision changes (lost listeners, reparenting, `expandIfFree`, the NPE before the context, menu
   shortcuts, call-order losses, accented capitals, bold text measure).
1. Names (classes, typos, constants). Done (2026-12-03): the class renames, `Sizer` as `LinearLayout` with `Row` / `Column`, the typos and theme keys.
2. Accessors (`setPropertyX` → `setX`/`x()`, self-typed fluent API). Done (2026-12-03), downstream migrated: the accessors and the pure renames of "Widget properties", covariant fluent overrides generated by `tools/gen-fluent.py`; the lines that change a type or a behaviour (`Label.markup`, `fontSize(float)`, `MenuItem.enabled`, the `NumberField` double API, `Dimension2f` setters) go with their lot.
3. Layout and units. Done (2026-12-04), downstream migrated: the model, the units and the UI scale, `Alignment` (replaces the `Gravity` classes), the top-down `Grid`, the XML attributes; a migration tool (`tools/migrate-layout`) rewrites the call sites. The old-to-new table:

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

4. Events and setters. Done (2026-12-04), downstream migrated: a `WidgetEvent` constant, `onX(listener)` and `subscribe` per event ("Events and signals" above), setters that never emit and work in any order, the `Label.markup`, `fontSize(float)`, `MenuItem.enabled` and `NumberField` / `Slider` double lines of "Widget properties", `TreeView<T>`, `onFocus` / `onBlur`, `Widget.shortcut`; a migration tool (`tools/migrate-events`) rewrites the call sites. The result-typed `onClose` / `onConfirm` of the overlays go with lot 5, `Ewol.every` with lot 6.
5. Overlays and dialogs. Done (2026-12-04), downstream migrated: the `Overlay` contract and `CloseResult`, the dialog buttons and
   sizes, `Dialog.confirm/alert/prompt`, `Toast.show()`, `Menu`, the window calls and the focus after a closing ("Overlays:
   the precise rules" above); a migration tool (`tools/migrate-overlays`) rewrites the call sites and reports what it
   cannot decide. Downstream is not migrated yet.
6. New pieces. Done (2026-12-04), downstream migrated: `Select<T>`, `RadioGroup<T>`, `ListView<T>`, `Form`,
   `Ewol.runLater` / `Ewol.every` and the UI-thread check of debug, `Ewol.run(args, app -> app.show(window))` ("New
   pieces: the precise rules" above); `Grid` came with lot 3 and the shortcuts (`Widget.shortcut`) with lot 4. The
   example "With the target API" compiles and runs as written. A migration tool (`tools/migrate-pieces`) rewrites the
   call sites and reports the ones left to the hand (the `periodicCall` timers, the radios without a value).
7. Public surface and XML removal. Done (2026-12-04), downstream migrated ("Public surface: the precise rules" above): the widget XML,
   `Switcher` and the dead members removed, the renames of "Widget (common)" and "Containers and children", the
   internals protected or package-private, the children API, the compound widgets final, `CompositingGC` strokes
   inside; `PublicSurfaceTest` and `AuthorWidgetTest` hold the rules. A migration tool (`tools/migrate-surface`)
   rewrites the call sites and reports the ones left to the hand. Downstream is not migrated yet.
8. Docs. Done (2026-12-05): one guide, `doc/GUIDE.md`, whose examples are files of `src/test/guide` compiled and run by
   `GuideExamplesTest`; `doc/REFERENCE.md` generated from the code by `ReferenceTest`; `HeadlessUi`, the public driver
   of a window in a test; `WIDGETS.md` and `SIGNALS_AND_CUSTOM_WIDGETS.md` merged into the guide, the reference and
   `ARCHITECTURE.md`. The fixes it brought: `TextField.invalid` and `Label.error`, a `TreeView` without column that
   draws its labels.
