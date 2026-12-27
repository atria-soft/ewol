# ewol guide

ewol is a widget toolkit for Java desktop applications, drawn with OpenGL. This guide goes from an empty project to
a tested application. Every example is a whole file, compiled and run by the tests of ewol (`src/test/guide`): what
you read here works as written. The API of each widget, generated from the code, is in [REFERENCE.md](REFERENCE.md).

1. [Start](#1-start)
2. [The window](#2-the-window)
3. [Layout](#3-layout)
4. [Containers](#4-containers)
5. [Input widgets: values and events](#5-input-widgets-values-and-events)
6. [Forms](#6-forms)
7. [Lists and trees](#7-lists-and-trees)
   - [Table, toolbar and status bar](#table-toolbar-and-status-bar)
   - [Drag and drop](#drag-and-drop)
8. [Dialogs, file chooser, toasts](#8-dialogs-file-chooser-toasts)
9. [Menus and shortcuts](#9-menus-and-shortcuts)
10. [Tooltips and popovers](#10-tooltips-and-popovers)
11. [Threads and timers](#11-threads-and-timers)
12. [Themes and styles](#12-themes-and-styles)
13. [Text](#13-text)
14. [Images and icons](#14-images-and-icons)
15. [Translations](#15-translations)
16. [Your own widget](#16-your-own-widget)
17. [Testing without a screen](#17-testing-without-a-screen)
18. [Pitfalls](#18-pitfalls)
19. [Not there yet](#19-not-there-yet)

## 1. Start

**JDK.** ewol needs a JDK 25 or newer. `mvn -version` shows the JDK Maven runs with; if it is older, point
`JAVA_HOME` at a newer one (your system lists them: `archlinux-java status`, `update-alternatives --list java`,
`/usr/libexec/java_home -V`...). In the jatria_soft tree, `. .island/manifest/java-home.sh` picks the newest one.

**Maven.** ewol is not on Maven Central: install it in your local repository from the jatria_soft tree
(`./init-maven-repo.sh`, or `mvn install -DskipTests` in its modules), then depend on it:

```xml
<properties>
	<maven.compiler.release>25</maven.compiler.release>
</properties>
<dependencies>
	<dependency>
		<groupId>org.atriasoft</groupId>
		<artifactId>ewol</artifactId>
		<version>0.2.0-SNAPSHOT</version>
	</dependency>
	<!-- optional: where the logs of ewol go (slf4j); without it slf4j warns once and logs nothing -->
	<dependency>
		<groupId>ch.qos.logback</groupId>
		<artifactId>logback-classic</artifactId>
		<version>1.5.28</version>
	</dependency>
</dependencies>
```

Run with `mvn compile exec:java -Dexec.mainClass=Hello` (the main class, with its package if it has one), or
`java --enable-native-access=ALL-UNNAMED -cp ... Hello` (the flag silences the warnings of the OpenGL binding).

<!-- example: Hello.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class Hello {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label greeting = Label.create("Hello, world!");
		return Window.create("Hello").size(400, 200).content(
				Column.of(
						greeting,
						Button.primary("Click me", () -> greeting.setText("Clicked!"))
				).gap(8).padding(12));
	}
}
```

- `Ewol.run(args, app -> ...)` starts ewol, then runs the lambda on the UI thread once the context is ready;
  `app.show(window)` shows the window. It returns when the window is closed, or at `Ewol.getContext().exit(code)`.
- Build widgets there or later, never before `Ewol.run` nor in a static field: a widget needs the context and
  throws an `IllegalStateException` without it.
- An application that wants `onPause`, `onResume`, `onStop`... implements `EwolApplication` (only `onCreate` is
  mandatory) and starts with `Ewol.run(args, new MyApplication())`.
- The files of the application (images, translations) are classpath resources: `Uri.setApplication(Main.class,
  "myapp/")` in `main` makes `new Uri("DATA", "logo.png")` the resource `/myapp/data/logo.png`
  (`src/main/resources/myapp/data/logo.png`), see [14](#14-images-and-icons) and [15](#15-translations).

## 2. The window

`Window.create(title).size(width, height).content(widget)`: the size is the one of the system window, in logical
pixels; the content fills it. Dialogs, menus, popovers and toasts are drawn over the content. `app.show(other)` (or
`Ewol.getContext().show(other)`) puts another window in its place. A window can hold shortcuts
(`window.shortcut("F5", action)`, [9](#9-menus-and-shortcuts)). Tab moves the focus between the fields, buttons and
lists; a form application adds `tabFromNothing(true)` so that Tab also works before anything has the focus. The focus ring of a button, a box, a radio, a select and a
slider shows for the keyboard and for `requestFocus()` (also called in an `onClick` listener), not after a click on the widget itself (a text field keeps its frame).

**Title and size.** `Window.create(title)` names the window of the system and `size(width, height)` gives it its size
in logical pixels: it is multiplied by the UI scale once, when the window is shown (`size(480, 240)` at
`setUiScale(1.5f)` opens a window of 720 x 360 pixels). A `setUiScale` after `show` grows the content, not the window:
size it again with `setSize` below. **A window that fits every scale offered**: an application that lets the user
choose the scale at run time sizes its window for the largest scale it offers (the content needs its logical size times
the scale), or puts its content in a `ScrollView`, or sets the window again when the scale changes. A form of 400 x 300
logical pixels that offers scales up to 2 asks for `size(800, 600)` (400 x 2, 300 x 2) at scale 1, or calls
`Ewol.getContext().setSize(new Vector2f(400 * scale, 300 * scale))` after each `Ewol.setUiScale(scale)`; a window
sized 400 x 300 at scale 1 stays 400 x 300 pixels when the scale goes to 2 and cuts the content. `window.title(...)`
changes the title later. The user
resizes the window, and so can the code, with `Ewol.getContext().setSize(new Vector2f(w, h))` (pixels of the screen,
`getSize()` reads it): the content is laid out again, so a widget that must follow the window says `grow()` or
`stretch()` ([3](#3-layout)).

**Icon and name of the application.** `Ewol.setIcon(uri)` gives the icon of the window (title bar, taskbar, alt-tab):
an SVG or a PNG, drawn at 16, 32, 48, 64, 128 and 256 pixels (a PNG is never enlarged), and `Ewol.setApplicationName(name)`
gives the class of the window, which a taskbar or a launcher groups the windows by (`WM_CLASS` under X11, with the
`.desktop` file of the application named the same). Both are called in `main`, before `Ewol.run`: the window does not
exist yet. A file that cannot be read gives no icon and one warning. The class is the application id of the SDL3 window
(`SDL_HINT_APP_ID`, the class under X11, the app id under Wayland): the JVM needs no option for it. Headless, the name is
ignored without a message.

<!-- example: WindowSettings.java -->
```java
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

public final class WindowSettings {
	public static void main(final String[] args) {
		// what the window manager sees, before run (the window does not exist yet): the class of the window, and its icon
		Ewol.setApplicationName("Report");
		Ewol.setIcon(Uri.valueOf("DATA:report-icon.svg"));
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// the title of the window of the system, and its size in logical pixels (the platform's when there is none)
		final Window window = Window.create("Report").size(640, 400);
		final Label saved = Label.muted("Not saved");
		final Button save = Button.create("Save", () -> {
			saved.setText("Saved");
			window.title("Report (saved)");                           // the title changes at once
		});
		// the size of the system window, in pixels of the screen, at any time: the content follows (stretch, grow)
		final Button wider = Button.create("Wider", () -> Ewol.getContext().setSize(new Vector2f(900, 500)));
		return window.content(Column.of(
				TextField.create().placeholder("Notes").stretch(),     // as wide as the window, whatever its size
				Row.of(save, wider, saved).gap(8)
		).gap(8).padding(12));
	}
}
```

**A fast start.** What takes time at the first window is the letters: the files of a font are read, and each size of it is
drawn, the first time a text asks for it, and the window waits. Three calls in `main`, all optional, before `Ewol.run`:
`Gale.prepare()` first, which links the native functions of the graphics card on other threads; `Ewol.cacheOnDisk()`, which
keeps the drawn letters and icons in the cache folder of the user, so that the next start reads them (nothing is written
without it); then, once the fonts are registered and the UI scale is set, `Ewol.prepareFont("", "éèàçùêô", 12, 14, 20)`: the
letters of these sizes are drawn by other threads while the rest starts. Give the sizes and the accented letters the first
pages show; the others come when a text needs them. `-Dewol.cache=off` turns the folder off, `-Dewol.cache=FOLDER` moves it.
For a page that is slow to open, load what it shows in a thread of its own and show a `Spinner` meanwhile
([11](#11-threads-and-timers)).

**Closing.** The cross of the window, or Alt+F4, asks the application to end: `EwolApplication.onKillDemand(context)`,
which ends it at once (`context.exit(0)`) unless it is overridden. An application that has something to lose asks
first, with a dialog ([8](#8-dialogs-file-chooser-toasts)); `exit` ends it for good.

<!-- example: Closing.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.context.EwolApplication;
import org.atriasoft.ewol.context.EwolContext;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class Closing implements EwolApplication {
	private boolean saved = false;

	public static void main(final String[] args) {
		Ewol.run(args, new Closing());
	}

	@Override
	public void onCreate(final EwolContext context) {
		context.show(window());
	}

	Window window() {
		final Label status = Label.create("Nothing saved yet");
		return Window.create("Closing").size(400, 200).content(Column.of(
				status,
				Button.primary("Save", () -> {
					this.saved = true;
					status.setText("Saved");
				})
		).gap(8).padding(12));
	}

	/** The user closes the window (the cross, Alt+F4): without this method, ewol ends the application at once. */
	@Override
	public void onKillDemand(final EwolContext context) {
		if (this.saved) {
			context.exit(0);
			return;
		}
		Dialog.confirm("Quit?", "The changes are not saved.")
				.confirmButton("Quit", ButtonVariant.DANGER)           // Escape keeps the application open
				.onConfirm(() -> context.exit(0))
				.show();
	}
}
```

There is no call for the full screen yet ([19](#19-not-there-yet)).

## 3. Layout

A container hands each child a **slot**; the child says three things:

- `grow()` (or `grow(weight)`): take a share of the free room **along** the axis of the container (the width in a
  `Row`, the height in a `Column`);
- `stretch()`: fill the slot **across** the axis;
- `align(Alignment)`: where to sit in the slot when it is larger (`CENTER`, `LEFT`, `TOP_RIGHT`...).

<!-- example: Layout.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

public final class Layout {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		return Window.create("Layout").size(640, 480).content(Column.of(
				// a toolbar: the field takes the free width, the button keeps its size; id(...) names a widget
				Row.of(Label.create("Search"), TextField.create().id("search").grow(), Button.create("Go").id("go")).gap(8),
				// a list grows and stretches by itself: it takes the free height
				ListView.create("Alpha", "Beta", "Gamma"),
				// a fixed width, centered in its slot
				Label.create("Centered, 200 px wide").width(200).align(Alignment.CENTER),
				// half of the width of the column
				TextField.create().placeholder("Half of the width").widthPercent(50),
				// buttons pushed to the right by a spacer that grows
				Row.of(Spacer.flex(), Button.create("Cancel"), Button.primary("OK", () -> {})).gap(8)
		).gap(8).padding(12));
	}
}
```

| Widget | grows | stretches |
|---|---|---|
| `ListView`, `TreeView`, `ScrollView`, `SplitPane` | yes | yes |
| `Row`, `Column`, `Grid`, `Stack`, `Section`, `MenuBar`, `TabView` | no | yes |
| every control: `Label`, `Button`, `TextField`, `Select`, `Slider`... | no | no |

- **Nothing propagates up**: a `Column` that holds a growing list does not grow itself; give it `grow()` too
  where it must take the free room.
- **Sizes** are floats in logical pixels: `minSize(w, h)`, `minWidth`, `maxWidth`, `width(w)` (fixed), `height(h)`,
  `widthPercent(p)` (a percent of the slot the parent gives, never of the window). In a `Stack` the slot of each
  child is the whole stack: `widthPercent(50)` there is half of the stack. Containers
  have `gap` and `padding`. `Ewol.setUiScale(1.5f)` scales every size of the application and of the theme, fonts
  included.
- **A widget without room**: run with `-ea` (or `-Dewol.debug=true`) and a widget laid out at 0x0 logs a warning with
  the line that built it; a test with `HeadlessUi` ([17](#17-testing-without-a-screen)) fails on a widget that the
  layout cuts.
- **Ids**: every widget takes a name, `id("search")` (or `setId`), read by `getId()`. It changes nothing on the
  screen: a test finds the widget by it, `ui.findById(TextField.class, "search")` ([17](#17-testing-without-a-screen)),
  and the messages of `HeadlessUi` name the widget by it.

## 4. Containers

<!-- example: Containers.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Window;

public final class Containers {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// a grid: rows from the top, the free width goes to the columns by weight (here the second one)
		final Grid stock = Grid.create().columns(0, 1).gap(8)
				.addRow(Label.create("Wood"), ProgressBar.create().progress(0.7f).stretch())
				.addRow(Label.create("Stone"), ProgressBar.create().progress(0.3f).stretch());
		// a long column in a scroll view: it scrolls when the room is short
		final Column lines = Column.create().gap(4);
		for (int iii = 1; iii <= 40; iii++) {
			lines.add(Label.create("Line " + iii));
		}
		// a stack: its children on top of each other, each placed by its own align
		final Stack badge = Stack.create().add(
				Label.muted("new").align(Alignment.TOP_RIGHT),       // the first child is on top
				Box.panel(Label.create("Card")).minSize(160, 80));
		// a section: a titled group; checkable, its tick shows or hides its content
		final Section sound = Section.create("Sound").checkable(true).checked(true)
				.add(Slider.create().range(0, 100).value(80).stretch());
		final Column left = Column.of(Label.heading("Stock"), stock, badge, sound).gap(12).padding(12);
		// a split pane: two panes and a bar the user drags; the panes fill their half
		return Window.create("Containers").size(720, 480).content(
				SplitPane.horizontal().first(left).second(ScrollView.create().content(lines)).splitPosition(0.55f));
	}
}
```

- `Row` and `Column` take children in `of(...)` or `add(...)`; `remove`, `insert`, `clear` change them later.
- `Grid`: `addRow(...)` adds a row of cells, `columns(weights...)` shares the free width, `add(widget, row, column)`
  puts one cell.
- `Box.panel(child)` is a card of the theme (background, border, padding); `new Box(child)` a plain box whose
  `background`, `border`, `padding`, `margin` and `cornerRadius` the application sets.
- A widget is in one place: adding it to a container takes it out of the previous one.

### Resizable and the split bar

<!-- example: ResizablePanes.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Resizable;
import org.atriasoft.ewol.widget.Resizable.Edge;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.Window;

public final class ResizablePanes {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label size = Label.create("400 x 160").id("size");
		// a box the user resizes: the right and bottom edges by default, here every edge, between 360x100 and 600x320
		final Resizable notes = Resizable.of(Box.panel(TextArea.create().placeholder("Notes")))
				.edges(Edge.LEFT, Edge.RIGHT, Edge.TOP, Edge.BOTTOM)
				.width(400).height(160).minSize(360, 100).maxSize(600, 320)
				// the user's drag or keys only, never a setter: the new size and the edges dragged
				.onResize(resize -> size.setText(Math.round(resize.width()) + " x " + Math.round(resize.height())));
		// an invisible grip: the edge band is still there (and the cursor shows it), nothing is drawn until the focus
		final Resizable quiet = Resizable.of(Box.panel(Label.create("No grip"))).gripVisible(false)
				.edges(Edge.RIGHT).width(160).minWidth(100).maxWidth(320);
		return Window.create("Resizable").size(760, 440).content(Column.of(
				Row.of(Label.create("Size:"), size, Button.create("Reset", () -> notes.width(400).height(160))).gap(8),
				Row.of(notes, quiet).gap(24)
		).gap(12).padding(16));
	}
}
```

- `Resizable.of(content)` is a container the user resizes with a grip: by default the right and bottom edges, and the
  corner they share; `edges(Edge...)` chooses among `LEFT`, `RIGHT`, `TOP` and `BOTTOM` (the top is at the top of the
  window). A corner is active when both of its edges are. The pointer shows the right arrow over a band (column, row,
  or a diagonal at a corner), and the content gets no pointer event there.
- The size kept is the fixed `width` and `height` of the widget, read with `getWidth()` and `getHeight()` (the
  setters work as for any widget). The least and the most are its `minSize` and `maxSize`, and never below what the
  content needs.
- `onResize` runs for each step of the user (a drag, or a key) with the new size and the edges dragged: a
  `FloatingPanel` that grows to the left moves its origin by the difference. A setter never calls it.
- `gripVisible(false)` draws no grip: the band stays active, and shows itself when the box has the focus or is dragged.
  The grip's colors are `grip`, `grip-hover` and `grip-drag` of the `Resizable` style ([THEMES](THEMES.md)).
- Keys, when the box has the focus (Tab or a click on its edge): Right and Left change the width by 16 pixels, Down and
  Up the height, Page Down and Page Up by ten steps, End goes to the largest size and Home to the least. The keys of
  a widget inside are not taken.
- The bar of a `SplitPane` is a Tab stop as well: Left and Right (side by side panes) or Up and Down (stacked ones)
  move it by 16 pixels, Page Up and Page Down by ten steps, Home and End to the ends. `onChange` runs as for the mouse.

### Pages: tabs and carousels

<!-- example: Pages.java -->
```java
import java.time.Duration;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Carousel;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.Window;

public final class Pages {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Page 1");
		// a tab view: one page shown at a time; the bar is one tab stop, Left/Right move along it
		final TabView settings = TabView.create()
				.tab("General", Column.of(CheckBox.create("Show the hints").checked(true)).gap(8))
				.tab("Audio", Column.of(Label.create("Volume"), Slider.create().range(0, 100).value(80).stretch()))
				.tab("Video", Label.create("Nothing to set yet"))
				.onChange(index -> status.setText("Page " + (index + 1)));
		// the slots of the bar: a "+" right after the last tab, a gear at the far end; both are tab stops
		settings.afterTabs(Button.icon("add", () -> {
			settings.tab("New " + (settings.getTabCount() + 1), Label.create("A new page"));
			settings.select(settings.getTabCount() - 1);   // shown, its tab scrolled into view
		}).tooltip("Add a page"));
		settings.barEnd(Button.icon("settings", () -> status.setText("Settings")).tooltip("Settings"));
		// a carousel: arrows and dots; auto-play pauses under the pointer and while the focus is inside
		final Carousel tips = Carousel.create()
				.slide(Label.create("Tip: Ctrl+Tab goes to the next tab"))
				.slide(Label.create("Tip: the dots jump to a slide"))
				.slide(Label.create("Tip: the arrow keys move a focused carousel"))
				.wrap(true)
				.autoPlay(Duration.ofSeconds(5));
		return Window.create("Pages").size(560, 400)
				.content(Column.of(settings.grow(), status, tips).gap(12).padding(12));
	}
}
```

- `TabView`: `tab(text, page)` adds a page and its tab; `select(index)` shows a page, `getSelectedIndex()` reads
  it, `onChange` runs on the user's choice only (a click, the keys), never on `select`. A tab's text is a
  `_T{key}` and follows the language. `tabsAtBottom(true)` puts the bar under the pages; `tabDisabled(index, true)`
  greys a tab out, and the keys skip it; `removeTab(index)` takes a page out.
- The bar is one tab stop (the tab of the page shown): Left/Right move along it and Home/End go to the ends, without
  wrapping; Ctrl+Tab and Ctrl+Shift+Tab go to the next or previous page from anywhere inside the view, around the
  ends. When the focus was in the page that goes away, it moves to the tab of the new page.
- Too many tabs for the width: the bar scrolls sideways (the wheel with Shift, or a horizontal wheel), with no
  scroll bar, and the chosen tab is scrolled into view. The view keeps the size of its largest page, so switching
  pages does not move the rest of the window. In a `Row`, give it `grow()` for the bar to get the width.
- The bar has two slots for widgets of the application: `afterTabs(widget)` right after the last tab (a "+" that adds
  a page: it follows the last tab while the tabs fit, then stays at the right end of the strip while they scroll) and
  `barEnd(widget)` at the far right (a gear, a menu). A button there is a tab stop of its own, after the tab of the
  bar; `null` empties a slot. A page added by the user and shown with `select` scrolls its tab into view.
- The bar can stand on any side: `tabsAt(TabPlacement.LEFT)` (or `RIGHT`, `BOTTOM`, `TOP`; `tabsAtBottom(true)` is
  `BOTTOM`). A bar at a side is a column of tabs, the text aligned to the start, as wide as its widest tab between the
  theme keys `side-min-width` and `side-max-width` (a longer text is cut with an ellipsis and shown whole in a
  tooltip). It scrolls with the wheel, Up/Down/Home/End move along it, `afterTabs` goes under the last tab and
  `barEnd` at its foot.
- A tab can have an icon (`tab(text, icon, page)`, `setTabIcon(index, icon)`) or only an icon
  (`iconTab(icon, text, page)`, the text is its tooltip and `getTabText` keeps it). A closable tab
  (`setTabClosable(index, true)`, or `closableTabs(true)` for the tabs added after it) has a cross on the tab shown
  and on the tab under the pointer; the click on the cross, a middle click on the tab and the Delete key on the bar
  run `onClose(index)`, for the user only. The view never removes the tab itself: the application calls
  `removeTab(index)` (or keeps it, to ask first).

<!-- example: TabsOnTheSide.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TabPlacement;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.Window;

public final class TabsOnTheSide {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Open");
		// the bar at the left: a column of tabs; closable tabs show a cross on the tab shown and under the pointer
		final TabView files = TabView.create()
				.tabsAt(TabPlacement.LEFT)
				.closableTabs(true)
				.tab("Main.java", "file", Label.create("class Main {}"))
				.tab("Notes.txt", "file", Label.create("Things to do"))
				.iconTab("settings", "Settings", Label.create("The settings"));
		// the view never removes a tab itself: the application decides, and the next tab comes
		files.onClose(index -> {
			status.setText("Closed " + files.getTabText(index));
			files.removeTab(index);
		});
		// a "+" under the last tab
		files.afterTabs(Button.icon("add", () -> {
			files.tab("New " + (files.getTabCount() + 1), "file", Label.create("An empty file"));
			files.select(files.getTabCount() - 1);
		}).tooltip("New file"));
		return Window.create("Tabs on the side").size(520, 320)
				.content(Column.of(files.grow(), status).gap(8).padding(12));
	}
}
```
- `Carousel`: `slide(page)` adds a slide; arrows and dots move between them, and Left/Right/Home/End when it has the
  focus. `wrap(true)` goes around the ends; `autoPlay(Duration)` moves to the next slide on a period (looping),
  paused while the pointer is over the carousel or the focus is inside it, and restarted by any choice of the user.
  `onChange` runs on the user's choice only: not on auto-play, `select`, `next` or `previous`.
- The slide comes from the theme (`slide-animation` of the `Carousel` style, `"slide 300ms ease-in-out"` in the
  default themes); `"none"`, or the animations turned off, shows the slide at once.

### Steps: accordion, breadcrumb, pagination, stepper

<!-- example: Steps.java -->
```java
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Accordion;
import org.atriasoft.ewol.widget.Breadcrumb;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Pagination;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Stepper;
import org.atriasoft.ewol.widget.Window;

public final class Steps {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Ready");
		// an accordion: a header per section, one open at a time (multiple(true) lets several stay open)
		final Accordion faq = Accordion.create()
				.section("Shipping", Label.create("Orders leave within two days."))
				.section("Returns", "history", Label.create("Send it back within 30 days."))
				.section("Warranty", Column.of(Label.create("Two years."), CheckBox.create("Remind me")))
				.onToggle((index, open) -> status.setText("Section " + index + (open ? " opened" : " closed")));
		faq.setOpen(0, true);   // from the code: no event
		// a breadcrumb: the last item is where the user is; in a narrow window the middle ones fold into a menu
		final Breadcrumb path = Breadcrumb.create().onSelect(index -> status.setText("Go to item " + index));
		path.setItems(List.of(Breadcrumb.Item.of("Home", "home"), Breadcrumb.Item.of("Shop"),
				Breadcrumb.Item.of("Garden"), Breadcrumb.Item.of("Tools"), Breadcrumb.Item.of("Shovels")));
		// a pagination: the pages with ellipses, the keys Left/Right/Home/End, an optional page size
		final Pagination pages = Pagination.create().pageCount(20).page(5).showFirstLast(true)
				.pageSizes(List.of(10, 25, 50))
				.onPageChange(page -> status.setText("Page " + page))
				.onPageSize(size -> status.setText(size + " per page"));
		// a stepper: a wizard; the buttons use next() and previous(), which never emit
		final Stepper wizard = Stepper.create()
				.step("Account", "Who you are", "account")
				.step("Address", "Where to send it")
				.step("Payment")
				.onStepSelect(index -> status.setText("Step " + (index + 1) + " chosen"));
		final Row buttons = Row.of(Button.create("Back", wizard::previous), Button.create("Next", wizard::next)).gap(8);
		return Window.create("Steps").size(640, 560)
				.content(Column.of(faq, path, pages, wizard, buttons, status).gap(12).padding(12));
	}
}
```

- `Accordion`: `section(title, content)` (or `section(title, iconName, content)`) adds a section: a header with a
  chevron, and its content under it. One section is open at a time; `multiple(true)` lets several stay open, and
  `allowAllClosed(false)` keeps one open (the first, to begin with: the open one is replaced, never closed).
  `setOpen(index, open)` and `isOpen(index)` read and set it from the code; `setSectionDisabled(index, true)` greys a
  section out. `onToggle((index, open) -> ...)` runs for the user only: a click, Enter or Space on a header. Opening a
  section that closes another one tells both. Every header is a tab stop; Up and Down go to the header before and
  after (no wrapping), Home and End to the first and the last. The height slides (`slide-animation` of the `Accordion`
  style); a focus left in a content that closes goes back to its header.
- `Breadcrumb`: `setItems(List<Breadcrumb.Item>)` (an `Item` is a label, an optional icon name and an optional object of
  yours: `Item.of(label)`, `Item.of(label, icon)`, `Item.withValue(label, value)`) never emits. The last item is the
  place of the user: shown plain, not a link. `onSelect(index)` runs when the user chooses another one. When the width
  is short, the middle items fold into a "…" button that opens a menu of them (`getCollapsedCount()` says how many); the
  first and the last stay. The links are tab stops; Left, Right, Home and End move along them. The separator is the
  `separator-text` key of the `Breadcrumb` style: `"chevron"` (an icon) or a text such as `"/"`.
- `Pagination`: pages are numbered from 1. `pageCount(n)` and `page(n)` (`setPageCount`, `setPage`) are silent and
  clamped; `onPageChange(page)` runs when the user goes to another page (a click, Left and Right, Home and End).
  `siblingCount(n)` is how many pages are shown on each side of the current one (1 by default), the first and the last
  always: `1 … 4 5 6 … 20`. `showFirstLast(true)` adds the buttons to the first and last page; `compact(true)` shows
  "Page 3 of 20" between the arrows, for a narrow place; `pageSizes(List.of(10, 25, 50))` adds a `Select` and
  `onPageSize(size)` runs when the user changes it (`getPageSize()` reads it).
- `Stepper`: `step(label)`, `step(label, description)` and `step(label, description, iconName)` add the steps, each in
  a circle (its number, an icon, a check mark when done, an alert on an error) joined by lines; `vertical(true)` stacks
  them. The state of a step comes from the current one (`StepState.DONE` before, `CURRENT`, `UPCOMING` after);
  `setStepState(index, StepState.ERROR)` (or `DISABLED`) imposes one, `null` gives the automatic one back.
  `setCurrent(index)`, `next()` and `previous()` move it from the code with no event; `onStepSelect(index)` runs when
  the user clicks a step (or Enter or Space on the focused one). `linear(true)` lets the user go back, or forward by one
  step only. Left and Right (Up and Down when vertical) move the focus, Home and End go to the ends. For a choice among
  options in a row, `ButtonGroup` is the widget, not a stepper.

### Timeline

<!-- example: TimelineHistory.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Timeline;
import org.atriasoft.ewol.widget.TimelineItem;
import org.atriasoft.ewol.widget.TimelineSide;
import org.atriasoft.ewol.widget.TimelineTone;
import org.atriasoft.ewol.widget.Window;

public final class TimelineHistory {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Choose an event").id("status");
		// a history: a dot per event on one line, the label (a date) on the other side, a tone and an icon as wanted
		final Timeline history = Timeline.create()
				.item("09:00", "Order received", "Paid by card")
				.item(TimelineItem.create("Packed").label("10:30").tone(TimelineTone.SUCCESS).icon("check"))
				.item(TimelineItem.create("Delayed").label("14:15").description("Waiting for the carrier")
						.tone(TimelineTone.WARNING))
				.contentSide(TimelineSide.ALTERNATE)
				.pending("Delivery")                               // one more event to come: a hollow dot, a dashed line
				.id("history")
				.onActivate(index -> status.setText("Event " + (index + 1)));   // makes the items clickable, one tab stop
		history.setItemTone(2, TimelineTone.DANGER);                 // a tone changes from the code
		// the same events side by side, in columns of 180 logical pixels; a long one goes in a ScrollView
		final Timeline years = Timeline.create().horizontal(true)
				.item("2024", "Founded").item("2025", "First release").item("2026", "Open source");
		return Window.create("Timeline").size(560, 520)
				.content(Column.of(history, ScrollView.create().content(years), status).gap(14).padding(14));
	}
}
```

- `Timeline`: events on a line, a dot each. `item(title)`, `item(label, title)` and `item(label, title, description)`
  add one; `item(TimelineItem)` adds a fuller one: `TimelineItem.create(title).label(text).description(text)
  .icon(name).tone(TimelineTone).content(widget)` (a widget in place of the description). The tone colors the dot
  (`NEUTRAL`, `PRIMARY` by default, `SUCCESS`, `WARNING`, `DANGER`); `setItemTone(index, tone)` changes it later. An item
  with an icon gets a bigger dot that holds it. `removeItem(index)`, `clearItems()` and `getItemCount()` edit the list;
  an index is always the order of adding.
- The dot sits on the first line of the title and the line joins the centres of the dots (it stops at the last one).
  The texts go on one side of the line, `contentSide(TimelineSide.AFTER | BEFORE | ALTERNATE)`: after is the right of
  a vertical line and under a horizontal one; alternate starts after, each label facing its own texts. The labels (a
  date, an hour) go on the other side, in a column as wide as the widest one; with no label at all the line hugs its
  side. `reverse(true)` shows the last item first.
- `horizontal(true)` puts the items in columns of `item-width` (180) where the texts wrap: a long timeline goes in a
  `ScrollView`.
- `pending(text)` adds one more item after the last, with a hollow dot and a dashed line to it: the event to come. Its
  dot pulses (it stays still when the animations are off); `pending(null)` takes it out. It is not counted in
  `getItemCount()` and is never activated.
- The items are read-only until `onActivate(index -> ...)` (or `activatable(true)`): then the item under the pointer
  takes the hover look, a click activates it, and the timeline is one tab stop with a cursor shown by the focus ring:
  Up and Down (Left and Right when horizontal) move it, Home and End go to the ends, Enter and Space activate.
  `getActiveItem()` is the item of the cursor. A timeline with no listener takes no focus and has no hover.

### Tour

<!-- example: OnboardingTour.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.tour.Tour;
import org.atriasoft.ewol.widget.tour.TourStep;

public final class OnboardingTour {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Not started").id("status");
		final TextField search = TextField.create().placeholder("Search").id("search");
		final Button save = Button.create("Save").id("save");
		// steps point at a widget, at an id (looked up when the step shows) or at nothing (centred in the window)
		final Tour tour = Tour.create()
				.step(TourStep.centered().title("Welcome").text("A short visit of this window."))
				.step(TourStep.at(search).title("Search").text("Type here to find anything."))
				.step(TourStep.at("save").title("Save").text("Your work is kept here.").nextText("Done"))
				.onStepChange(index -> status.setText("Step " + (index + 1)))   // only when the user moves, not from the code
				.onSkip(index -> status.setText("Left at step " + (index + 1)))
				.onFinish(() -> status.setText("Finished"));
		final Button start = Button.create("Start the tour", () -> tour.start()).id("start");
		return Window.create("Tour").size(560, 320)
				.content(Column.of(Row.of(search, Spacer.flex(), save), Spacer.flex(), status, start).gap(14).padding(14));
	}
}
```

- `Tour` (package `org.atriasoft.ewol.widget.tour`) is a controller, not a widget: it shows the steps one after the
  other over the window. `Tour.create().step(TourStep)...`, then `start()` (or `start(Window)`, `start(index)`). A step
  is `TourStep.at(widget)`, `TourStep.at(id)` (the widget is looked up in the window when the step shows) or
  `TourStep.centered()` (no target); on it `title`, `text`, `content(widget)`, `position(PopoverPosition)` (`AUTO` by
  default: as a popover, the first side with room (below, above, right, left), else the one with the most),
  `beforeShow(Runnable)` (run before the target is looked up: open the tab or the panel that holds it; a target it
  just showed is looked up again at each frame, ten at most, until it has a size) and `nextText(text)` (the label of the Next button).
- The window is dimmed (`veil(false)` leaves it as it is) with a hole around the target, and a card with an arrow
  toward the target holds the title, the text, one dot per step and the buttons Skip (not on the last step), Previous
  (not on the first), Next (Finish on the last one) and a close cross. A target that is not found or not shown puts
  the card in the middle with no hole, and logs one warning. The target is scrolled into view first; the hole and the
  card follow it when the window or a scroll view moves it, and glide from a step to the next one (at once when the
  animations are off). The veil and the card fade in and out (`open-animation`, `close-animation` of `Tour`; not
  when the animations are off).
- The tour is modal: a click on the veil or in the hole does nothing, the focus stays in the card (Next has it when a
  step shows), Left and Right move between the steps and Escape ends the tour (`closeOnEscape(false)` turns that off).
- `onStepChange(index -> ...)` (the new index), `onFinish(() -> ...)` and `onSkip(index -> ...)` (the index left by
  Skip, the cross or Escape) run on a user action only: `next()`, `previous()`, `goTo(index)` and `close()` from the
  code emit nothing. `isRunning()` and `getCurrent()` tell where it is. The theme keys are `spot-padding`,
  `spot-radius`, `card-width`, `move-animation` (on `Tour`), the styles `Tour.veil`, `Tour.spot` and `Tour.card`; the
  texts are `ewol.tour.*`.

## 5. Input widgets: values and events

Every property has `getX()` / `setX(v)` (`isX()` for a boolean) and a fluent `x(v)` that returns the widget, so a
chain keeps its type. `onX(listener)` adds a listener for the life of the widget; `subscribe(EVENT, listener)` does
the same and returns a `Subscription` whose `unsubscribe()` removes it. **Setters never emit**: only the user's input
does.

<!-- example: Inputs.java -->
```java
import org.atriasoft.etk.Color;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

public final class Inputs {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Change something");
		final TextField name = TextField.create().placeholder("Your name").minWidth(200)
				.onChange(text -> status.setText("Typing: " + text))       // each change made by the user
				.onSubmit(text -> status.setText("Hello " + text));        // Enter
		final NumberField age = NumberField.create().range(0, 130).value(30)
				.onChange(value -> status.setText("Age " + value.intValue()));
		final CheckBox newsletter = CheckBox.create("Send me the newsletter")
				.onChange(checked -> status.setText(checked ? "Subscribed" : "Unsubscribed"));
		final ProgressBar level = ProgressBar.create().progress(0.5f).minWidth(200);
		final Slider volume = Slider.create().range(0, 100).value(50).minWidth(200);
		// subscribe(...) instead of onChange(...): the Subscription removes the listener
		final Subscription following = volume.subscribe(Slider.CHANGE,
				value -> level.setProgress(value.floatValue() / 100));
		final ColorPicker color = ColorPicker.create(Color.CORAL).onChange(picked -> status.setText("Color " + picked));
		final Button reset = Button.create("Reset", () -> {
			name.setText("");          // setters never emit: no onChange runs here
			volume.setValue(50);
			level.setProgress(0.5f);
		}).variant(ButtonVariant.FLAT);
		return Window.create("Inputs").size(520, 420).content(Column.of(
				name, age, newsletter,
				Row.of(volume, level).gap(8),
				color,
				Row.of(reset, Button.danger("Stop following", following::unsubscribe)).gap(8),
				status
		).gap(10).padding(12));
	}
}
```

| Widget | Value | Events |
|---|---|---|
| `Button` | (`isChecked()` for a toggle) | `onClick`, `onPress`, `onRelease`, `onHoverEnter`, `onHoverLeave` |
| `TextField` | `getText()` | `onChange(String)` at each edit, `onSubmit(String)` on Enter |
| `TextArea` | `getText()`: lines ended by `\n` | `onChange(String)` at each edit, `onSubmit(String)` on Ctrl+Enter |
| `NumberField` | `getValue()`: double | `onChange(Double)` |
| `CheckBox`, `RadioButton` | `isChecked()` | `onChange(Boolean)` |
| `Switch` | `isChecked()` | `onChange(Boolean)` |
| `KeyField` | `getValue()`: `KeyChord` (null: none) | `onChange(KeyChord)` |
| `Slider` | `getValue()`: double | `onChange(Double)` while dragging, `onChangeEnd(Double)` on release (and after a key step) |
| `ProgressBar`, `ProgressCircle` | `getProgress()`: in `getMin()`..`getMax()` (0..1 by default) | none (the application sets it) |
| `AngleSlider` | `getValue()`: degrees | `onChange(Double)` while dragging, `onChangeEnd(Double)` on release |
| `RadialMenu` | `getHighlightedItem()`, `getLevel()` | `onSelect(RadialItem)`, `onCancel`, `onHover(RadialItem)` |
| `Timer` | `getState()`, `getText()`, `getElapsed()`, `getRemaining()` | `onEnd` (a countdown at 0), `onTick(Duration)` |
| `Spinner` | `isTurning()` | none (a busy sign) |
| `Badge` | `getCount()`, `getText()` | none (the application sets it) |
| `Chip` | `isChecked()` (selectable) | `onChange(Boolean)`, `onRemove` |
| `Rating` | `getValue()`: double, 0..`getMax()` | `onChange(Double)` |
| `Avatar`, `AvatarGroup` | `getName()`, `getInitials()`; `getHiddenCount()` | none (the application sets them) |
| `ButtonGroup` | `getSelectedIndex()` (single choice), `getSelectedIndices()` (multiple) | `onChange(Integer)`: the index pressed |
| `InputGroup` | none: the parts keep their value | none: the parts keep their events |
| `PinInput` | `getValue()`: String | `onChange(String)`, `onComplete(String)` |
| `Calendar`, `DatePicker`, `DateInput` | `getDate()`: `LocalDate`, null for none (`getRange()` of a range calendar) | `onChange(LocalDate)`, null when the user cleared it (`onRangeChange(DateRange)`) |
| `Skeleton`, `SkeletonLoader` | `isReady()` (loader) | none |
| `ColorPicker` | `getValue()`: `Color` | `onChange(Color)` |
| `Select<T>`, `RadioGroup<T>` | `getValue()`: T | `onChange(T)`, `onIndexChange(int)` |
| `MultiSelect<T>` | `getChosen()`: `List<T>`, in the order chosen | `onChange(List<T>)` |
| `TagsInput` | `getTags()`: `List<String>`, in the order added | `onChange(List<String>)`, `onRefuse(TagRefusal)` |
| `ListView<T>` | `getSelectedItem()`: T | `onSelect(T)`, `onActivate(T)` |
| `TreeView<T>` | `getSelectedNode()`: `TreeNode<T>` | `onSelect`, `onActivate`, `onExpand`, `onCollapse` |
| `Section` | `isChecked()` (checkable) | `onCheckedChange(Boolean)` |
| `SplitPane` | `getSplitPosition()`: 0..1 | `onChange(Float)` |
| `TabView`, `Carousel` | `getSelectedIndex()`: int | `onChange(Integer)` |
| `Accordion` | `isOpen(index)`: boolean | `onToggle(index, open)` |
| `Breadcrumb` | `getItems()`: `List<Breadcrumb.Item>` | `onSelect(int)` |
| `Pagination` | `getPage()`: int (`getPageSize()`) | `onPageChange(int)`, `onPageSize(int)` |
| `Stepper` | `getCurrent()`: int | `onStepSelect(int)` |
| `Timeline` | `getActiveItem()`: int | `onActivate(int)` |
| `Label`, `Image`, `Icon` | | `onClick` |

Every widget has `onFocus` and `onBlur`, `disabled(true)`, `visible(false)` (taken out of the layout) and
`tooltip(text)`.

The popup of a `ColorPicker` has an eyedropper, a button next to the hex code that picks a color anywhere on the
screen, the windows of other programs included. While it waits, the button shows as pressed; a click on a pixel sets
the color and runs `onChange` like any color of the popup (Cancel gives the original back), and Escape or a second
click on the button gives up without a word (the first Escape ends the pick, the dialog stays open). A failure shows
an error toast and leaves the color. The button is shown only where the platform can pick (the desktop portal, or a
screen capture on X11, Windows and macOS): `ColorPicker.eyedropper(false)` never offers it. The pick is asynchronous
and never blocks the UI.

- **The text of a widget** is `getText()` / `setText(text)` / `text(text)` on every widget that shows one: `Label`,
  `Button`, `TextField`, `TextArea`, `CheckBox`, `RadioButton`, `MenuItem`. A `Window`, a `Dialog` and a `Section` have a
  `title` instead.
- **A button's action** comes with its factory or later: `Button.create(text)`, `primary(text)`, `danger(text)`,
  `icon(name)`, then `.onClick(action)`; or `Button.primary(text, action)` at once.
- **The wheel over a value**: a focused `NumberField` or `Slider` takes one step per notch, up adds and down removes,
  within its range, and emits `onChange`. Without the focus the wheel is not theirs: the `ScrollView` around scrolls,
  so a form scrolled with the wheel never changes a value by accident.

### Switches and key bindings

A `Switch` is an on/off toggle (a track and its knob, the text beside it), used like a `CheckBox`. A `KeyField`
holds a key binding: a click or Enter makes it wait for a key ("Press a key…"), and the next key or chord is its
value. Escape cancels; Backspace or Delete clears the value (`clearable(false)` binds them instead). While it waits,
every key goes to it: no shortcut of the window, no menu runs.

<!-- example: KeyBindings.java -->
```java
import java.util.LinkedHashMap;
import java.util.Map;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.KeyChord;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.KeyField;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.Window;

public final class KeyBindings {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Map<String, String> defaults = new LinkedHashMap<>();
		defaults.put("Forward", "w");
		defaults.put("Back", "s");
		defaults.put("Jump", "space");
		defaults.put("Attack", "mouse-left");
		final Map<String, KeyField> keys = new LinkedHashMap<>();
		final Label summary = Label.muted("").id("summary");
		final Switch music = Switch.create("Music").checked(true);
		final Runnable update = () -> {
			final StringBuilder text = new StringBuilder(music.isChecked() ? "Music on |" : "Music off |");
			for (final KeyField field : keys.values()) {
				text.append(' ').append(field.getValue() == null ? "-" : field.getValue().toString());
			}
			summary.setText(text.toString());
		};
		music.onChange(on -> update.run());                   // the user's toggle only
		final Form form = Form.create().row(music);
		for (final Map.Entry<String, String> action : defaults.entrySet()) {
			final KeyField field = KeyField.create().value(action.getValue())   // the text of a shortcut: "ctrl+s", "F5"
					.allowMouse(true)                                           // a click while it waits is bound too
					.id("key-" + action.getKey().toLowerCase())
					// a key bound twice: refused with a message, the field waits for another key
					.validator(chord -> usedBy(keys, action.getKey(), chord))
					.onChange(chord -> update.run());
			keys.put(action.getKey(), field);
			form.row(action.getKey(), field);
		}
		final Button reset = Button.create("Reset keys", () -> {
			for (final Map.Entry<String, String> action : defaults.entrySet()) {
				keys.get(action.getKey()).setValue(action.getValue());   // setters never emit
			}
			update.run();
		});
		update.run();
		return Window.create("Options").size(420, 360).content(Column.of(form, reset, summary).gap(12).padding(12));
	}

	/** @return why the chord cannot be bound to the action (another action has it), or null when it can */
	private static String usedBy(final Map<String, KeyField> keys, final String action, final KeyChord chord) {
		for (final Map.Entry<String, KeyField> other : keys.entrySet()) {
			if (!other.getKey().equals(action) && chord.equals(other.getValue().getValue())) {
				return "Already used by " + other.getKey();
			}
		}
		return null;
	}
}
```

- **The value** is a `KeyChord`, written as the text of a shortcut: `"ctrl+s"`, `"F5"`, `"w"`, `"space"`,
  `"mouse-right"`. `KeyChord.parse(text)` reads one (null when it is no key), `toString()` writes it back the same, to
  save in a settings file.
- `allowModifiers(false)` binds single keys (Ctrl+Q gives Q; Ctrl alone is a key); `allowMouse(true)` binds a click
  while it waits (`mouse-left`, `mouse-middle`, `mouse-right`).
- **A key bound twice**: the `validator` sees each key before the field takes it; it returns a message to refuse it
  (shown in the field, which waits for another key) or null to take it. The example compares with the other fields.
- While it waits, the field takes every press; the release of a key held before (Shift held to run) still reaches
  the window. Disabling or hiding the field cancels the capture.
- A limit of the keyboard: Ctrl+Alt+H, I, J and M give the characters of Backspace, Tab and Enter, and are recorded
  as `ctrl+alt+backspace`, `ctrl+alt+tab`, `ctrl+alt+enter`.

**Playing with the keys bound.** A game sees every key in the `onEventShortCut` of its window, and tests it with the
chord. A shortcut is strict (`chord.matches(special, character, key)`: Ctrl+S is not S); a control of a game is not:
`matchesKey(special, character, key)` takes the press of the key with the modifiers the chord names held, any other
held too (W walks while Shift runs), and `matchesRelease(character, key)` its release, whatever is held then (Shift
let go first). `matchesButton(special, button)` does the same for a mouse chord.

<!-- example: GameControls.java -->
```java
import java.util.LinkedHashMap;
import java.util.Map;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.KeyChord;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;

/** The window of a game: it sees every key, and an action lasts while its key is held. */
public final class GameControls extends Window {
	private final Map<String, KeyChord> bindings = new LinkedHashMap<>();
	private final Map<String, Boolean> held = new LinkedHashMap<>();
	private final Label state = Label.muted("").id("state");

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static GameControls window() {
		final GameControls game = new GameControls();
		game.bind("forward", "w");          // the values of the KeyFields, read back from the settings
		game.bind("run", "shift");
		game.bind("map", "ctrl+m");
		game.setTitle("Game");
		game.size(400, 200);
		game.setContent(game.state);
		game.update();
		return game;
	}

	private void bind(final String action, final String chord) {
		this.bindings.put(action, KeyChord.parse(chord));
		this.held.put(action, false);
	}

	@Override
	protected boolean onEventShortCut(final KeySpecial special, final Character character, final KeyKeyboard key,
			final boolean isDown) {
		boolean used = false;
		for (final Map.Entry<String, KeyChord> binding : this.bindings.entrySet()) {
			// the press: the key, with the modifiers it names held (W walks while Shift runs);
			// the release: the key, whatever is held now (Shift let go first or not)
			final boolean match = isDown ? binding.getValue().matchesKey(special, character, key)
					: binding.getValue().matchesRelease(character, key);
			if (match) {
				this.held.put(binding.getKey(), isDown);
				used = true;
			}
		}
		if (!used) {
			return super.onEventShortCut(special, character, key, isDown);
		}
		update();
		return true;
	}

	private void update() {
		final StringBuilder text = new StringBuilder();
		for (final Map.Entry<String, Boolean> action : this.held.entrySet()) {
			if (action.getValue()) {
				text.append(text.isEmpty() ? "" : " + ").append(action.getKey());
			}
		}
		this.state.setText(text.isEmpty() ? "standing" : text.toString());
	}
}
```

### Text of several lines

A `TextArea` is a `TextField` of several lines: notes, a description, a message. Its lines wrap at the words (a word
longer than the line is cut); `wrap(false)` keeps each line whole and scrolls sideways. `rows(n)` is its natural
height in lines (4 by default); `grow()` makes it fill the room left. The text scrolls with the wheel and its
scrollbar, and always follows the cursor.

- **Keys.** Enter breaks the line; **Ctrl+Enter** emits `onSubmit` (and, with no listener, goes on to the dialog
  around: its default button). Tab moves the focus, it types nothing (by default: see Tabs below); Escape does not clear the text. Up and Down keep
  their column through the short lines and the wrapped ones; Home and End go to the start and end of the line on the
  screen, Ctrl+Home and Ctrl+End to those of the text; Page Up and Page Down move by a view. Shift selects,
  Ctrl+arrows move by word, Ctrl+Backspace and Ctrl+Delete delete one. There is no undo yet: Ctrl+Z does nothing.
- **Tabs.** `insertsTabs(true)` (a code, a table of values) makes Tab type a tab character; the way out by keyboard
  is then **Shift+Tab** (the widget before, it never types) or **Escape then Tab** (the widget after: Escape arms the
  next Tab to leave). Ctrl+Tab is not one: a `TabView` around takes it. A tab is drawn up to the next stop, every four
  spaces. Without the option a tab pasted becomes four spaces; with it, it is kept.
- **Mouse.** A click places the cursor, a drag selects (past the top or the bottom it scrolls), a double click selects
  a word, a triple click the paragraph. A word is made of letters, digits and `_`, in a `TextField` too: a `-` ends it.
- **Clipboard.** Ctrl+C, Ctrl+X and Ctrl+V keep the lines; a text pasted in a `TextField` becomes one line. A focused
  `TextField` or `TextArea` keeps Ctrl+A, Ctrl+C, Ctrl+X, Ctrl+V, Ctrl+Z, Ctrl+Y and Ctrl+Shift+Z: a window shortcut on
  one of them does not run; any other (Ctrl+W, Ctrl+S) does.
- `style("MyArea")` restyles the whole area: its frame, its font size, its selection, cursor and placeholder colors.
- `readOnly(true)` keeps the cursor, the selection and the copy, and refuses every edit; `maxLength(n)`,
  `invalid(true)` and `placeholder(text)` (a `_T{key}` is translated) are those of a `TextField`. The text is
  `getText()` / `setText(text)`, its lines ended by `\n` (a `\r\n` given is made `\n`); `setText` puts the cursor and
  the view back at the top.

<!-- example: Notes.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.Window;

public final class Notes {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("0 characters").id("status");
		final TextArea notes = TextArea.create().id("notes")
				.placeholder("Write your notes: Enter breaks the line, Ctrl+Enter saves")
				.rows(6).maxLength(2000)
				.onChange(text -> status.setText(text.length() + " characters"))    // each edit of the user
				.onSubmit(text -> status.setText("Saved " + text.lines().count() + " lines")); // Ctrl+Enter
		final TextArea log = TextArea.create().id("log")
				.text("12:00 server started on port 8080 with the default configuration\n12:01 first client")
				.wrap(false)            // each line whole, scrolled sideways
				.readOnly(true)         // the cursor moves, the text is selected and copied, never changed
				.rows(3);
		final Button clear = Button.create("Clear", () -> {
			notes.setText("");          // a setter never emits: no onChange
			status.setText("0 characters");
		});
		return Window.create("Notes").size(520, 420).content(Column.of(
				notes.grow(),           // taller than its 6 rows when the window is
				log,
				Row.of(clear, status).gap(8)
		).gap(10).padding(12));
	}
}
```

### Source code: `CodeBlock`

`CodeBlock` shows source code, read only: a monospace text (the `monospace` family of the theme), coloured by a
language, with line numbers, highlighted lines, a selection and a Copy button. `CodeBlock.of(code, "java")` is the
short way; the language is a name or an alias (`java`, `json`, `xml` / `html`, `python`, `shell`, `c`, `cpp`,
`ewol-theme`), and an unknown one shows the text plain.

- The look: `lineNumbers(false)` hides the gutter, `wrap(true)` wraps the long lines (they scroll sideways by
  default), `tabWidth(n)` (4 by default), `title("Hello.java")` adds a bar over the text with the language on its
  right, `copyButton(false)` removes the button, `maxLines(n)` is the height by its own size (20 lines).
- Lines are numbered from 1, as the gutter shows them: `highlight(3, 5)`, `highlightRange(3, 5)`, `clearHighlight()`,
  `scrollToLine(120)`.
- The user selects with the mouse or Shift and the arrows, Ctrl+A selects all and Ctrl+C copies the selection. The
  Copy button shows when the pointer is over the block or it has the focus, copies everything and says "Copied" for
  a moment.
- `onCopy(text -> ...)` is the only event: the user copied (the button or Ctrl+C). `setText`, `setLanguage` and the
  other setters never emit, and `copyAll()` called by the application is not an
  event either.
- The colours of the tokens (`token-keyword`, `token-type`, `token-constant`, `token-string`, `token-number`,
  `token-comment`, `token-annotation`, `token-operator`, `token-punctuation`), the gutter, the highlighted lines and
  the button are style keys of `CodeBlock` ([THEMES.md](THEMES.md)): light, dark and medieval each give theirs.
- A language of the application is a small JSON: `CodeLanguages.register(json)` (keywords, types, constants,
  line comments, block comments, strings with their escape, regular expression patterns, operators). Block comments
  and strings may span lines. Ten thousand lines are fine: only the lines that show are coloured and drawn.

<!-- example: CodeBlocks.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.code.CodeBlock;
import org.atriasoft.ewol.widget.code.CodeLanguages;

public final class CodeBlocks {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// a language of the application: words, comments and strings, in JSON
		CodeLanguages.register("""
				{ "name": "recipe", "keywords": "mix bake serve", "lineComments": ["--"], "strings": ["\\""] }
				""");
		final Label status = Label.muted("Nothing copied yet").id("status");
		final CodeBlock java = CodeBlock.of("""
				public final class Hello {
					public static void main(final String[] args) {
						System.out.println("Hello"); // colored by the language
					}
				}
				""", "java")
				.id("java")
				.title("Hello.java")        // a bar with the language on its right
				.highlight(3)               // the line to look at (numbered from 1, as the gutter shows)
				.onCopy(text -> status.setText("Copied " + text.length() + " characters")); // the user only
		final CodeBlock recipe = CodeBlock.of("mix flour and water -- slowly\nbake\nserve \"hot\"", "recipe")
				.id("recipe")
				.lineNumbers(false)         // no gutter
				.wrap(true);                // the long lines wrap instead of scrolling sideways
		return Window.create("Code").size(560, 420).content(Column.of(
				java,
				recipe,
				status
		).gap(10).padding(12));
	}
}
```

### Small widgets: spinner, badge, chip, rating

Four small widgets, each a few lines.

- **`Spinner`**: a busy sign, an arc turning on a faint ring, with an optional text beside it
  (`Spinner.create("Loading…")`, a `_T{key}` is translated). It is for a wait whose end nobody knows; a `ProgressBar`
  or a `ProgressCircle` says how far a known job has gone (the application sets it; both also have an indeterminate
  mode, see "Progress, dials and timers" below). The spinner turns
  only while it is shown: a hidden, disposed or detached spinner, or one in a window that is closed, runs no timer. With
  the animations off (`ThemeManager.setAnimations(false)`, the reduced motion of a player) there is no timer at all and
  the ring keeps a still arc, readable as a busy sign. Animations turned on while the spinner is already shown start it
  at once. It never takes the focus.
- **`Badge`**: a count or a word on a pill. `Badge.create("new")` shows a text; `count(n)` shows a number, capped by
  `max(m)` (`99+` by default, `max(9)` gives `9+`), and `hideAtZero(true)` hides the badge when the count is 0 and shows
  it again when it grows (a badge you hid yourself with `visible(false)` stays hidden). The variants are styles, like
  `Button.flat`: `Badge.primary`, `danger`, `success`, `warning` (neutral is `Badge.create`), recolored from the palette
  roles. A badge shows nothing else and takes no focus. It sits over the corner of another widget with a `Stack` and
  `align(Alignment.TOP_RIGHT)`, as in the example below (no new class: the stack stacks, the alignment places). In a
  `Stack` the **first child is on top**: add the badge before the widget it covers, or it is hidden behind it.
- **`Chip`**: a tag, with a text and an optional cross. `removable(true)` shows the cross (its tooltip is translated)
  and takes **Delete** and **Backspace**; `selectable(true)` makes a click, **Space** or **Enter** toggle it
  (`isChecked()`). Either makes the chip a tab stop. `onChange(Boolean)` and `onRemove` fire for the user only, and the
  chip never removes itself: `onRemove` is the application's cue to take it out of its row (`row.remove(chip)`). A
  `Row` does not wrap: a long list of chips does not flow to a second line (`MultiSelect` below wraps its own).
  `icon(name)` puts an icon before the text.
- **`Rating`**: stars from 0 to `max(n)` (5 by default). Hovering previews the value, a click sets it, and a click on
  the current value clears it when `clearable(true)`. `half(true)` allows half stars. Left and Right change the value,
  Home and End go to the first (or 0, when clearable) and the last star. `readOnly(true)` shows a value without
  taking the focus. `onChange(Double)` fires for the user only; `setValue` never emits.

The stars are drawn in the theme's colors (`star-color`, `empty-color`, `hover-color`), no image is needed.

<!-- example: SmallWidgets.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Badge;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Chip;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Rating;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spinner;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Window;

public final class SmallWidgets {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("No tag removed").id("status");
		// a tag: removable (the cross, Delete, Backspace), selectable (a click, Space, Enter)
		final Row tags = Row.of().gap(6).id("tags");
		for (final String name : new String[] {"Java", "Kotlin", "Rust"}) {
			final Chip chip = Chip.create(name).removable(true).selectable(true);
			chip.onRemove(() -> {                      // the chip never removes itself: the application does
				tags.remove(chip);
				status.setText(name + " removed");
			});
			tags.add(chip);
		}
		// a badge over the corner of another widget: a Stack, aligned to the corner; the first child is on top
		final Badge unread = Badge.danger("").max(99).hideAtZero(true).count(120).id("unread");
		final Stack inbox = Stack.create().add(
				unread.align(Alignment.TOP_RIGHT),
				Button.create("Inbox", () -> unread.setCount(0)));    // a setter never emits
		// stars: hover previews, click sets, Left and Right step; onChange is for the user only
		final Label score = Label.create("Score: 0").id("score");
		final Rating rating = Rating.create().max(5).half(true).clearable(true).id("rating")
				.onChange(value -> score.setText("Score: " + value));
		// a busy sign: it turns while shown, still with the animations off
		final Spinner busy = Spinner.create("Loading…").id("busy");
		return Window.create("Small widgets").size(460, 320).content(Column.of(
				tags,
				Row.of(inbox, Badge.create("beta"), Badge.success("ok").max(9)).gap(14).align(Alignment.LEFT),
				Row.of(rating, score).gap(12),
				busy,
				status
		).gap(14).padding(14));
	}
}
```

### Progress, dials and timers

`ProgressBar` (a line), `ProgressCircle` (a ring), `AngleSlider` (a dial) and `Timer` (a clock) share one habit: the
look is the theme's (`ThemeKeys`, "Progress, dials and timers" in `THEMES.md`), a setter never emits, and what moves
only moves while the widget is shown and the animations are on.

- **`ProgressBar`**: `progress(v)` sets the value in `range(min, max)` (0 to 1 by default: the old calls keep their
  meaning). `indeterminate(true)` shows a stripe sliding to and fro for a wait of unknown length; with the animations
  off it is a still pattern, never a value. `label(ProgressLabel.INSIDE)` or `BESIDE` writes the value (a percentage;
  `label(mode, formatter)` writes what the formatter returns). `size(ProgressSize.SMALL | MEDIUM | LARGE)` picks the
  style `ProgressBar.small` or `.large` (thickness and text). The size and the style of the application do not
  overwrite each other: `style("Upload").size(ProgressSize.LARGE)` takes the style `Upload.large` when the theme
  defines it, else `ProgressBar.large`, whatever the order of the two calls. A bar with a label is at least as high as
  its text; a bar thinner than the text (a height forced by the layout) writes it in `label-color`.
- **`ProgressCircle`**: the same value and range, drawn as an arc growing clockwise from the top over a faint ring;
  `showValue(true)` (or `showValue(formatter)`) writes it in the middle. `indeterminate(true)` turns an arc, still with
  the animations off. It shares the keys of the `Spinner` (`size`, `stroke-width`, `arc-length`, `arc-color`,
  `track-color`, `period`): the spinner is the busy sign with a text beside it, the circle is the one that can also
  show a value.
- **`AngleSlider`**: a dial with a handle on the ring and the value in the middle. The angle is in degrees clockwise
  from the top. Dragging sets it, a click on the ring jumps to it, Left/Down and Right/Up move by `step` (1 degree
  without a step), PageUp/PageDown by a twelfth of the span, Home and End to the ends. `range(min, max)` is 0 to 360
  by default, and wraps (a turn past the end comes back to the start); a span under 360 is a gauge that stops at its
  ends. `step(15)` snaps (the grid starts at the minimum; a `max` off the grid stays a value of its own, and on a
  gauge the two ends are always reachable), a key goes the same distance both ways around the ends of a whole dial, `startAngle` and `direction(AngleDirection.COUNTERCLOCKWISE)` place the zero.
  `onChange` fires while dragging, `onChangeEnd` on release; `setValue` emits nothing.
- **`Timer`**: `Timer.countdown(Duration)` or `Timer.stopwatch()`, with `start()`, `pause()`, `resume()`, `reset()`.
  `format(TimerFormat.MINUTES_SECONDS | HOURS_MINUTES_SECONDS | TENTHS)`, `buttons(true)` adds a start/pause button
  and a reset button, `onEnd` fires once when a countdown reaches 0 and `onTick` at each step; an error thrown by a listener is logged and does not stop the timer. The time label
  and the start/pause button keep the width of their widest text, so the digits and the text changing never move
  what is next to them. `setDuration` on an ended countdown brings it back to idle, silently. The time is read from
  a clock of nanoseconds, so it is exact whatever the frame rate; a test gives its own with `clock(LongSupplier)` and
  calls `tick()`, without any sleep.

<!-- example: ProgressAndDials.java -->
```java
import java.time.Duration;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.AngleSlider;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.ProgressCircle;
import org.atriasoft.ewol.widget.ProgressLabel;
import org.atriasoft.ewol.widget.ProgressSize;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Timer;
import org.atriasoft.ewol.widget.TimerFormat;
import org.atriasoft.ewol.widget.Window;

public final class ProgressAndDials {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label heading = Label.create("Heading: 0°").id("heading");
		// a dial: drag the handle, click the ring, arrows and Home/End; snapped to 15 degrees
		final AngleSlider dial = AngleSlider.create().step(15).id("dial")
				.onChange(angle -> heading.setText("Heading: " + Math.round(angle) + "°"));
		// a bar with its value written in it, and one for a wait of unknown length
		final ProgressBar download = ProgressBar.create().range(0, 200).progress(50)
				.label(ProgressLabel.INSIDE).size(ProgressSize.LARGE).stretch().id("download");
		final ProgressBar waiting = ProgressBar.create().indeterminate(true).stretch().id("waiting");
		// a round one: the arc of a value, with the value in the middle
		final ProgressCircle level = ProgressCircle.create().progress(0.4f).showValue(true).id("level");
		final ProgressCircle busy = ProgressCircle.create().indeterminate(true).size(ProgressSize.SMALL);
		// a countdown with its own buttons; onEnd fires once, when it reaches 0
		final Label end = Label.muted("Running").id("end");
		final Timer countdown = Timer.countdown(Duration.ofSeconds(90)).buttons(true).id("countdown")
				.onEnd(() -> end.setText("Time is up"));
		final Timer stopwatch = Timer.stopwatch().format(TimerFormat.TENTHS).id("stopwatch");
		return Window.create("Progress and dials").size(520, 480).content(Column.of(
				Row.of(dial, heading).gap(12),
				download,
				waiting,
				Row.of(level, busy).gap(12),
				Row.of(countdown, end).gap(12),
				stopwatch
		).gap(12).padding(14));
	}
}
```

### A ring of choices: `RadialMenu`

`RadialMenu` is a ring of 2 to 12 choices round a point of the window, for a game or a tool whose actions are one
gesture away: a right click, a held key, a gamepad stick. It is a pop-up (above the page, under the dim of the
`RadialMenu` style, focus kept in it) opened with `open(window, x, y)` and closed by a choice, a cancel or `close()`.
The items are `RadialItem.of(label, icon)` (the icon is a name of the theme or an `Uri`; the label is the text as shown,
translate it first), with `shortcut(char)` (shown after the label), `disabled(true)` (dimmed, skipped by every way of
choosing) and `sub(items...)` (a ring of its own in place of the first, one level only). They are spread evenly, the
first at the top, then clockwise, as the angles of `AngleSlider`.

- **Geometry**: the dead zone (`inner-radius`) shows the label of the slice under the pointer and what a click there
  does (cancel, or back in a sub-ring), the ring goes to `outer-radius`; the radii, the gap, the colors, the icon size
  and the dim come from the theme. The ring is shifted to stay whole inside the window.
- **Click mode** (the default): hover a slice, click it to choose; a click in the dead zone goes back one level (and
  cancels at the first), a click outside the ring or Escape cancels (Escape runs the `cancelAction` instead when one
  is set, as for every pop-up).
- **Hold mode**, `selectOnRelease(true)`: the ring opens while a button or a key is held; the direction of the pointer
  from the centre picks the slice, even far beyond the outer radius; the release chooses it, and a release in the dead
  zone cancels. The menu hears the release of a button over it (not a wheel notch) and, with `releaseKey('q')`, of
  that key (the repeated downs of a held key are ignored; outside a hold the key is an ordinary one). When the
  widget that got the press keeps the pointer (a drag), it forwards `pointAt(position)` for the moves and calls
  `release()` when the button goes up. A release on a slice with a sub-ring opens it, and the ring goes on in click
  mode.
- **Keyboard and gamepad**: Left/Up and Right/Down (also Tab and Shift+Tab) move the highlight round the ring, Enter
  chooses it, the digits 1 to 9 and the shortcuts choose at once, Backspace goes back. `aim(dx, dy)` is a stick (a push
  under a quarter of the full travel points at nothing), `confirm()` and `back()` the buttons.
- **Events**, for the user only: `onSelect(item)` once the menu is closed, `onCancel()`, and `onHover(item)` when the
  pointer, the keys or the stick move onto an item. Choosing an item that opens a sub-ring emits nothing. `open`,
  `close`, `cancel`, `items` and `highlight` never emit, and `RadialItem.data(object)` carries what the application
  attached to a choice back to `onSelect`.
- **Motion**: the ring fades and scales in (and fades out) with the animations on, and shows at once without
  (`open-animation` and `close-animation` of the style).

<!-- example: RadialChoices.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadialItem;
import org.atriasoft.ewol.widget.RadialMenu;
import org.atriasoft.ewol.widget.Window;

public final class RadialChoices {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Nothing chosen").id("status");
		// from 2 to 12 items, the first at the top then clockwise; one has a sub-ring, one is disabled
		final RadialMenu ring = RadialMenu.create(
				RadialItem.of("Attack", "edit").shortcut('a'),
				RadialItem.of("Heal", "plus"),
				RadialItem.of("Spells", "settings").sub(RadialItem.of("Fire"), RadialItem.of("Ice"), RadialItem.of("Light")),
				RadialItem.of("Drop", "delete").disabled(true))
				.onSelect(item -> status.setText("Chose " + item.getLabel()))
				.onCancel(() -> status.setText("Cancelled"));
		final Window window = Window.create("Radial menu").size(520, 360);
		// the ring opens around a point of the window: the pointer of a right click, or here the middle
		final Button open = Button.create("Open the ring").id("open")
				.onClick(() -> ring.open(window, 260, 180));
		return window.content(Column.of(open, status).gap(12).padding(14));
	}
}
```

### Navigation: `Drawer` and `Sidebar`

- **`Drawer`**: a panel that slides in from a side (`DrawerSide.LEFT`, `RIGHT`, `TOP`, `BOTTOM`) next to the page
  (`content(widget)`, the panel is `panel(widget)`). In `DrawerMode.OVER` it covers the page under a dimmed backdrop and
  holds the keyboard focus (Tab stays inside, Escape and a click on the backdrop close it, `closeOnBackdrop(false)`
  keeps it open on a click); in `DrawerMode.PUSH` the page gives up room and stays usable. `open()` and `setOpen(b)`
  open and close it from the code, `hamburger()` returns a button (the Material `menu` icon) that opens it, and the focus
  goes back to where it was when it closes. The size is `panelSize(px)` or `panelFraction(f)` of the window (the `size`
  key of the `Drawer` style by default). `onOpen` and `onClose` run for the user's actions only; `setOpen` emits nothing.
  The slide follows the motion setting (`slide-animation` of the `Drawer` style): at once with the animations off.
- **`Sidebar`**: a navigation panel with a `header`, groups of items and a `footer`, and the page beside it
  (`setContent`). `SidebarGroup.create("label")` holds `SidebarItem`s (an icon, a label, an optional `badge(n)` count and
  an optional `action(icon, runnable)` button shown on hover or focus). An item with sub-items (`add(items...)`) is a
  folder: a click, Enter or Right unfolds it, Left folds it, and it is never chosen. `active(key)` highlights an item
  (and unfolds its folders) without emitting; `onSelect(key)` runs for the user's choice only. The key of an item is
  `key(...)`, its label otherwise.
- The panel collapses to an icon rail (the labels hide, a tooltip says them) with `collapsed(true)`, the widget given
  by `trigger()` or **Ctrl+B** (`collapseShortcut(...)` changes it, `null` turns it off). The collapse is animated under
  the motion setting. In the rail a click on a folder expands the sidebar and opens the folder, and the rail marks
  the folder that holds the active sub-item. `side(DrawerSide.RIGHT)` puts it at the right, `variant(SidebarVariant.FLOATING)` or `INSET`
  changes its look (they are styles: `Sidebar.floating`, `Sidebar.inset`). The user resizes it by dragging its inner
  edge (`resizable(false)` turns it off); `panelWidth(px)`, `widthRange(min, max)` and `onResize(Float)` read and
  follow the width. Under `breakpoint(px)` of window width (720 by default, `0` never) it becomes a drawer opened
  by the trigger, and comes back when the window is wide. **Tab** enters the list, **Up** and **Down** walk the items,
  **Left** and **Right** fold and unfold, **Enter** chooses.
- Give the page beside a sidebar room with `stretch()`: a widget that does not stretch is centered in the free space.

<!-- example: Navigation.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Drawer;
import org.atriasoft.ewol.widget.DrawerMode;
import org.atriasoft.ewol.widget.DrawerSide;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Sidebar;
import org.atriasoft.ewol.widget.SidebarGroup;
import org.atriasoft.ewol.widget.SidebarItem;
import org.atriasoft.ewol.widget.SidebarVariant;
import org.atriasoft.ewol.widget.Window;

public final class Navigation {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label page = Label.create("Home").id("page").stretch();
		// the sidebar: groups of items, a count, an action shown on hover, sub-items that fold
		final Sidebar sidebar = new Sidebar().id("sidebar")
				.header(Label.heading("My app"))
				.add(SidebarGroup.create("Platform").add(
						SidebarItem.create("home", "Home").key("home"),
						SidebarItem.create("folder", "Inbox").key("inbox").badge(12)
								.action("plus", () -> page.setText("New message")),
						SidebarItem.create("folder", "Projects").add(
								SidebarItem.create(null, "Atria").key("atria"),
								SidebarItem.create(null, "Ewol").key("ewol"))))
				.add(SidebarItem.create("settings", "Settings").key("settings"))
				.variant(SidebarVariant.PLAIN)
				.side(DrawerSide.LEFT)
				.active("home");
		// onSelect is for the user only: setActive("home") above emitted nothing
		sidebar.onSelect(key -> page.setText(key));
		// the trigger collapses it to a rail (Ctrl+B does too); under 720 pixels it opens it as a drawer
		final Button trigger = sidebar.trigger().id("trigger");
		sidebar.setContent(Column.of(trigger, page).stretch());
		return Window.create("Navigation").size(900, 500).content(sidebar);
	}

	/** A drawer for the filters of a page: over the content, dimmed, closed by Escape, a click outside or its button. */
	static Window drawerWindow() {
		final Drawer drawer = new Drawer().id("drawer").side(DrawerSide.RIGHT).mode(DrawerMode.OVER).panelSize(280)
				.panel(Label.create("Filters"))
				.content(Label.create("The page").stretch());
		drawer.onOpen(() -> System.out.println("opened by the user"));   // setOpen(true) emits nothing
		final Button filters = drawer.hamburger().id("filters");
		return Window.create("Drawer").size(600, 400).content(Column.of(Row.of(filters), drawer.grow(1.0f)));
	}
}
```

### Multiple choice: `MultiSelect`

A field that shows what is chosen as `Chip`s and opens a searchable list, like `Select` but with several values.

- **Options**: `option(value, label)`, or `option(MultiSelect.Option.of(value, label).icon(name).disabled(true).group("Title"))`;
  `options(list)` replaces them. The options of a group go together under one title row, the groups in the order they first appear, the options with no group last.
  A chosen disabled option stays: its chip has no cross, Delete, Backspace and "clear all" leave it.
- **Chosen**: `setChosen(list)` / `getChosen()`. The list is **in the order chosen** (not the order of the options): the
  chips show in that order. A value set before its option exists is kept and shows once the option arrives
  (`getChosen()` returns the values that have an option). `maxChosen(n)` limits the count (0: no limit): once reached,
  the unchosen options are disabled, `setChosen` keeps the first `n`.
- **Events**: `onChange(List<T>)` fires for the user only (a click, a key, a cross, "clear all"); `setChosen`,
  `setOptions`, `setMaxChosen`, `setSearchable` and the other setters never emit.
- **Chips**: they wrap onto lines, `maxLines(n)` (2 by default, 0 for no limit) caps them: the chips that would make
  another line collapse into a `+N` chip. Each chip has a cross (tooltip "Remove X"); a cross on the right clears all.
  With nothing chosen, `placeholder(text)` shows (a translated default otherwise). The field wants a width: `stretch()`
  or `minWidth`.
- **Search**: with `searchable(true)` (the default) text typed in the field filters the list; case and accents are
  ignored, the text matches anywhere in the label, the matched part is highlighted, "No result" shows when none matches.
  A search never changes what is chosen. It is kept when the list closes.
- **Mouse**: a click on the field opens the list; a click on an option toggles it and the list **stays open**; a click
  outside closes it, and goes on to the widget under the pointer (the cross of a chip, "clear all", a button: one click
  is enough). The list follows the field when it grows with its chips, and closes when the field gets disabled (by itself or by a
  widget around it).
- **Keyboard**: one tab stop, the field (the chips take no focus of their own). **Down**, **Enter** or typing opens the
  list; **Up**/**Down**, **Home**/**End**, **PageUp**/**PageDown** move; **Enter** (and **Space** while the search is
  empty) toggles the highlighted option; **Escape** closes the list, a second **Escape** clears the search.
  With the search empty, **Left**/**Right** put a cursor on the chips (shown as the `checked` state of the chip),
  the cursor stops on the chips shown, then on the `+N` chip (Delete does nothing there). **Delete** or **Backspace**
  removes the one under the cursor, and **Backspace** with no cursor removes the last chip that has a cross.

<!-- example: MultiChoice.java -->
```java
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.MultiSelect;
import org.atriasoft.ewol.widget.Window;

public final class MultiChoice {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Nothing chosen").id("status");
		// the chosen values show as chips, the options (with a group, an icon, a disabled one) in a list that stays open
		final MultiSelect<String> skills = MultiSelect.<String>create()
				.option(MultiSelect.Option.of("java", "Java").group("Languages"))
				.option(MultiSelect.Option.of("kotlin", "Kotlin").group("Languages"))
				.option(MultiSelect.Option.of("rust", "Rust").group("Languages"))
				.option(MultiSelect.Option.of("cobol", "Cobol").group("Languages").disabled(true))
				.option(MultiSelect.Option.of("sql", "SQL").group("Data"))
				.option(MultiSelect.Option.of("nosql", "NoSQL").group("Data"))
				.placeholder("Pick up to three skills")
				.maxChosen(3)                                  // at three, the other options are disabled
				.stretch()
				.id("skills")
				.onChange(chosen -> status.setText(chosen.isEmpty() ? "Nothing chosen" : String.join(", ", chosen)));
		skills.setChosen(List.of("java"));                      // a setter never emits: the status is not touched
		return Window.create("Multiple choice").size(460, 440).content(Column.of(skills, status).gap(14).padding(14));
	}
}
```

### Free tags: `TagsInput`

A field of free text tags, next to `MultiSelect`: the chips are the same and wrap the same way, but the user types
them. Any text is a tag, within the rules the application gives.

- **Tags**: `tags("a", "b")` / `setTags(list)` / `getTags()` (in the order added), `addTag` / `removeTag` from code.
  The code calls never emit, and skip the rules of the user (validator, suggestions, maximum): only an empty text and
  a duplicate are left out.
- **Typing**: Enter or a separator (`separators(",;")` by default) adds the text as a tag, after `normalizer` (default:
  trimmed, the runs of spaces made one). An empty text adds nothing, and Enter goes on to the window (the default
  button of a form). A paste is cut at the separators and the line ends, each part is checked alone, the parts refused
  stay in the text. Leaving the field adds the text (`addOnBlur(false)` to keep it).
- **Keyboard**: one tab stop, the field. **Backspace** in an empty text removes the last tag; **Left**/**Right** put
  a cursor on the tags (the `checked` state of the chip), **Delete** or **Backspace** removes the one under it;
  **Enter**, **F2** or a double click on a tag puts its text back in the field to edit it (the tag leaves the list).
  The keys of the cursor act only while the text is empty (typing or deleting a letter takes the cursor off the
  tags), and do nothing on the "+N" chip.
- **Refusals**: a duplicate (`caseSensitive(false)` by default), one more than `maxTags(n)`, a text that is not a
  suggestion with `onlySuggested(true)`, a text the `validator` answers a reason for. The text stays, the field takes
  the invalid look and the reason as tooltip until the text changes; a duplicate also puts the cursor on the tag that is
  there. `onRefuse(TagRefusal)` tells it (`text`, `reason`, `message`). A paste with several parts refused tells it
  once: the first refusal's `text`, `reason` and `message`, and every part refused in `texts()`.
- **Suggestions**: `suggestions(list)` or `suggest(text -> list)` open a list under the field while a text is typed
  (**Down** in an empty text shows all): case and accents ignored, the match highlighted, the tags already there left
  out, `max-suggestions` of the theme (8) at most. The keyboard stays with the field: **Up**/**Down** move the
  highlight, **Enter** or **Tab** takes the highlighted one, a click takes one, **Escape** closes the list and a
  second one clears the text. Nothing is highlighted before Down, so Enter adds the text as typed (with
  `onlySuggested`, the first suggestion is highlighted at once).
- **Events**: `onChange(List<String>)` and `onRefuse(TagRefusal)` fire for the user only. `maxLines(n)` is the one of
  `MultiSelect`, but all the chips show by default (0), the field growing with them.
- **Width**: a tag is one line and is cut where the field ends (it ends with "…", and the whole text is its tooltip),
  so a field that keeps its minimum width cuts the long tags of free text: give it the width of its row with
  `stretch()`.

<!-- example: TagLabels.java -->
```java
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TagsInput;
import org.atriasoft.ewol.widget.Window;

public final class TagLabels {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("No label").id("status");
		final Label refused = Label.muted("").id("refused");
		// free texts as chips: Enter or a comma adds one, a suggestion list helps, a validator and a maximum refuse
		final TagsInput labels = TagsInput.create()
				.suggestions(List.of("bug", "feature", "docs", "ui", "ux", "performance"))
				.validator(text -> text.length() > 16 ? "16 characters at most" : null)
				.maxTags(5)
				.placeholder("Add a label")
				.stretch()
				.id("labels")
				.onChange(tags -> status.setText(tags.isEmpty() ? "No label" : String.join(", ", tags)))
				.onRefuse(refusal -> refused.setText(refusal.message()));
		labels.setTags(List.of("bug"));                         // a setter never emits: the status is not touched
		return Window.create("Labels").size(460, 440).content(Column.of(labels, status, refused).gap(14).padding(14));
	}
}
```

### Groups and placeholders: avatar, button group, input group, pin input, skeleton

Five widgets that group others, or stand for them while they load.

- **`Avatar`**: a disc with a picture (`Avatar.of(name, uri)`, cropped to fill it) or the initials of a name
  (`Avatar.of("Ada Lovelace")` shows `AL`). Its color comes from the theme palette and is the same every time for a
  name (case and spaces do not count); `colorByName(false)` keeps the style's own. `variant(AvatarSize.SMALL | MEDIUM |
  LARGE)` chooses the size (the styles `Avatar.small`, `Avatar`, `Avatar.large`), `status(AvatarStatus.ONLINE | AWAY |
  BUSY | OFFLINE)` adds a presence dot in a corner. It shows a name or a picture and takes no focus.
- **`AvatarGroup`**: avatars side by side, each under the end of the previous one (the first is on top). `max(n)` shows the first `n` and a
  "+N" avatar for the others, its tooltip lists their names. The group sets the size of its avatars.
- **`ButtonGroup`**: attached buttons, square inner corners, one border between two. `ButtonGroup.of(buttons)` keeps
  the buttons as plain actions (each one has its own `onClick`); `single("Day", "Week", "Month")` is a segmented
  choice (one checked button, Tab reaches the checked one and the arrows move and choose, as a `RadioGroup` does);
  `multiple(...)` makes each button a toggle. `onChange(Integer)` gives the index of the button the user pressed and
  fires for the user only: `setSelectedIndex`, `setSelected` and the other setters never emit.
- **`InputGroup`**: a field with parts around it: `InputGroup.of(field).prefix("https://").suffix(".org")`, or
  an `Icon` or a `Button` as a part. The parts are joined (the inner corners are square, one border between two) and
  the focus ring goes around the whole group, whichever part has the focus. It works with `TextField` and
  `NumberField`. It has no event and no value: each part keeps its own, and Tab goes from one part to the next.
- **`PinInput`**: a code in boxes, `PinInput.create(6)` (digits; `alphanumeric(true)` accepts letters). Typing fills the
  box and moves to the next one, Backspace clears it and goes back, the arrows, Home and End move, Ctrl+V fills all the
  boxes from the first one. `secret(true)` shows dots. `onChange(String)` fires after each edit of the user,
  `onComplete(String)` when the last box is full; `setValue` never emits. The code is one tab stop.
- **`Calendar`**: a month grid on `java.time` (`LocalDate`, `YearMonth`). The header has the previous and next month
  buttons, and the month and the year as two buttons that open a list of months and a page of twenty years in the
  calendar itself. The names of the months and of the days, the first day of the week and the week numbers come from the
  language of ewol (`ETranslate.getLocale()`, so Monday first in French; in English the region of the machine decides, Sunday first for en_US and Monday first for en_GB) and follow a change of
  language; `DateLocale.setFirstDayOfWeek(DayOfWeek.MONDAY)` sets the first day of the week of the whole application
  (null gives the language's back; every calendar follows at once); `firstDayOfWeek(DayOfWeek)` on a widget wins over it,
  and `weekNumbers(true)` shows the numbers. Today is marked, the chosen day is filled
  with the accent color, the days of the neighbour months are dimmed and chosen like the others. `minDate`, `maxDate`,
  `forbidden(Predicate<LocalDate>)` and `forbiddenDates(...)` grey the days nobody may choose: a click does nothing and
  the keys skip them. `rangeMode(RangeMode.RANGE)` chooses two days (the first click starts the range, the cells
  between follow the pointer, the second click ends it; a second click before the start swaps them) and tells
  `onRangeChange(DateRange)`. A range with a forbidden day inside is refused: the preview stops before the first
  forbidden day, a second click beyond it does nothing and the first day stays chosen. It is one tab stop: the arrows move by a day or a week, PageUp and PageDown by a month
  (Shift: a year), Home and End to the start and the end of the week, Enter or Space chooses. `onChange(LocalDate)`
  fires for the user only: `setDate`, `showMonth` and the other setters never emit.
- **`DatePicker`**: a field that shows the date as the language writes it (`6 déc. 2026`, `Dec 6, 2026`) and a calendar
  button that opens a `Calendar` in a popover under it. Choosing a day closes it, Escape closes it and the focus goes back
  to the field; Enter, Space, Down or Alt+Down open it from the keyboard. The rules of the field
  (`minDate`, `maxDate`, `forbidden`, `firstDayOfWeek`, `weekNumbers`) are the calendar's. `clearable(true)` adds a clear
  button (and Backspace); `onChange(LocalDate)` then tells null. A click on the button or the field while the calendar
  is open closes it (the button toggles); Escape, a click elsewhere or a choice close it too. Escape in the lists of
  months and years goes back to the days first.
- **`DateInput`**: a typed date, three segments in the order of the language (`dd/MM/yyyy` in French, `MM/dd/yyyy` in
  English) with the placeholders `jj/mm/aaaa` and `dd/mm/yyyy`. Digits fill the active segment and move on when it is
  full or when no digit can follow (a day that starts with 4 or more), the separator, Left and Right move between
  segments, Up and Down step the segment and wrap, Backspace clears it. A date that does not exist (31/02) or that the
  rules forbid shows the invalid state with a tooltip that says why, and the field gives no date (`getDate()` is
  null) until it is corrected. A calendar button opens the same calendar as `DatePicker`. `onChange(LocalDate)` tells
  each date the user makes, and null when a valid date stops being one.
- **`Skeleton`**: a grey placeholder with a light band moving across it: `Skeleton.lines(3)` (the last line is
  shorter), `Skeleton.circle(40)`, `Skeleton.block(200, 120)`. The shimmer runs only while the skeleton is shown and
  animated: a hidden, disposed or detached skeleton, or one with the animations off
  (`ThemeManager.setAnimations(false)`), runs no timer and stays plain grey. `SkeletonLoader.of(placeholder)` swaps
  it for the real content in the same place with `ready(content)` (`loading()` brings the placeholder back).

<!-- example: GroupedWidgets.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Avatar;
import org.atriasoft.ewol.widget.AvatarGroup;
import org.atriasoft.ewol.widget.AvatarSize;
import org.atriasoft.ewol.widget.AvatarStatus;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.InputGroup;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.PinInput;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Skeleton;
import org.atriasoft.ewol.widget.SkeletonLoader;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

public final class GroupedWidgets {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Nothing yet").id("status");
		// people: initials from the name, a color from the palette that stays the same for a name
		final Avatar ada = Avatar.of("Ada Lovelace").status(AvatarStatus.ONLINE).id("ada");
		final AvatarGroup team = AvatarGroup.of(ada, Avatar.of("Grace Hopper"), Avatar.of("Alan Turing"),
				Avatar.of("Linus Torvalds")).max(3).variant(AvatarSize.SMALL).id("team");   // "+1", its tooltip names it
		// attached buttons: one choice among several (arrows move and choose), or several choices
		final ButtonGroup view = ButtonGroup.single("Day", "Week", "Month").id("view")
				.onChange(index -> status.setText("View " + index));      // user actions only
		view.setSelectedIndex(1);                                         // a setter never emits
		final ButtonGroup style = ButtonGroup.multiple("Bold", "Italic").id("style");
		// a field with parts: one frame, one focus ring over all of it
		final NumberField weight = NumberField.create().id("weight");
		final InputGroup url = InputGroup.of(TextField.create().placeholder("example")).prefix("https://")
				.suffix(".org");
		final InputGroup mass = InputGroup.of(weight).suffix("kg");
		// a code of N boxes: typing advances, Backspace goes back, a paste fills all
		final PinInput code = PinInput.create(4).id("code")
				.onComplete(value -> status.setText("Code " + value));
		// grey shapes while the data loads, then the content takes their place
		final SkeletonLoader card = SkeletonLoader.of(Skeleton.lines(3)).id("card");
		final Row profile = Row.of(Skeleton.circle(40), card).gap(12);
		return Window.create("Grouped widgets").size(520, 460).content(Column.of(
				Row.of(ada, team).gap(16),
				Row.of(view, style).gap(16),
				url,
				mass,
				code,
				profile,
				Button.create("Loaded", () -> card.ready(Label.create("Ada Lovelace, mathematician"))),
				status
		).gap(12).padding(14));
	}
}
```

### The mouse cursor

<!-- example: Cursors.java -->
```java
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;

public final class Cursors {
	/** A widget of the application whose cursor depends on where the pointer is: a crosshair left, a hand right. */
	static final class Picker extends Widget {
		Picker() {
			setMinWidth(160);
			setMinHeight(40);
		}

		@Override
		protected Cursor getCursorAt(final Vector2f pos) {
			return pos.x() < getOrigin().x() + getSize().x() * 0.5f ? Cursor.crossHair : Cursor.pointer;
		}
	}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// the theme gives each widget its cursor: a hand on a button, an I-beam on a text field, the arrow on a label
		final Button open = Button.create("Open");
		final TextField name = TextField.create().placeholder("Name");
		// the code gives another one: a fluent setter, shown over the widget and its children
		final Box handle = Box.panel(Label.create("Drag me")).cursor(Cursor.move).minSize(120, 40);
		final Box help = Box.panel(Label.create("What is this?")).cursor(Cursor.help).minSize(120, 40);
		// a disabled widget shows the arrow, as it does nothing
		final Button off = Button.create("Not now").disabled(true);
		return Window.create("Cursors").size(520, 320).content(Column.of(
				Row.of(open, name, off).gap(8),
				Row.of(handle, help, new Picker()).gap(8)
		).gap(12).padding(12));
	}
}
```

- The theme gives each widget its cursor with the `mouse-cursor` key of its style, a word of the CSS `cursor`
  property: a hand (`pointer`) over buttons, check boxes, radio buttons, switches, selects, menu items, ratings and
  sliders (a closed hand, `grabbing`, while the knob is held), an I-beam (`text`) over text fields and areas, a column or
  a row resize over the bar of a `SplitPane`. A widget without one shows the arrow. A style of the application sets
  it for its own widgets ([THEMES](THEMES.md)).
- The code gives one with `cursor(Cursor)` (`setCursor`, `null` gives it back to the theme): it wins over the theme's,
  and shows over the widget and its children that have none. A widget whose cursor depends on the place of the pointer
  overrides `getCursorAt(Vector2f)` (a `Resizable` does).
- The window shows the cursor of the deepest widget under the pointer that has one, else of its nearest parent that
  has one, else the arrow. During a drag (a button held, `grabEvents`) the widget that holds the pointer keeps its
  cursor wherever the pointer goes. A disabled widget shows the arrow, unless the `disabled` state of its style gives
  a cursor.
- The cursor follows the pointer, and a change of `setCursor` or `setDisabled` under it. A layout that moves a widget
  under a still pointer shows the new cursor at the next move.
- A test reads it with `HeadlessUi.cursor()` after `pointerMove`, `pointerDown`, `pointerDrag` and `pointerUp` (or
  `drag(from, to)`), as in [17](#17-testing-without-a-screen).

### The grabbed pointer: a view that aims

A game view that turns with the mouse takes the pointer with `grabCursor()` (a public call of any widget) and gives it
back with `unGrabCursor()`; `getGrabStatus()` tells whether the widget holds it.

- Grabbed, gale hides the pointer and hands each move as an offset `(-dx, +dy)`, not a position: a move to the right
  or up has a negative coordinate, out of the window, and still reaches the widget. The widget gets every move and
  every button (no click is generated); once gale applied the grab, nothing else of the window hears the pointer.
- `grabCursor()` asks gale for the grab itself (nothing to call on gale). Gale applies it a frame later: the moves of
  the free pointer still queued before it are positions, not offsets, and the widget hears none of them. That is not
  enough: gale decides "free or grabbed" for each motion on the event thread, when the motion happens, so one motion
  made after `grabCursor()` and before gale served it is still an absolute position and reaches the widget as an
  offset. A widget that reads the moves as deltas guards against one stale absolute position right after it took the
  grab (a jump larger than any real move, ignored once), as a game's aim does.
- ewol gives the grab back, and gale's, on its own when the widget (or a container above it) is removed or disposed,
  when the window shown is replaced (`show`), and when the widget loses the keyboard focus. It does not grab again when
  the focus comes back: the application decides, from `onFocus` for instance. A grab taken without the focus does not
  follow the focus of the other widgets.
- The window losing the focus (Alt+Tab) keeps the grab: gale suspends it, drops the motions meanwhile and gives it
  back with the window.
- A test drives it with `pointerMove(new Vector2f(-40, 0))` after `grabCursor()`, and checks the aim with
  `getGrabStatus()`; `delayGaleGrab(true)` and `applyGaleGrab()` of `HeadlessUi` play the frame gale waits, for the grab and for the release.

### Dates: calendar, date picker, date input

The dates: a calendar with rules, a range, a picker and a typed field.

<!-- example: Dates.java -->
```java
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Calendar;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.DateInput;
import org.atriasoft.ewol.widget.DatePicker;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RangeMode;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class Dates {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("No date yet").id("status");
		// a month grid: no weekend, nothing before the 5th, the week starts as the language says
		final Calendar planning = Calendar.create()
				.minDate(LocalDate.of(2026, 12, 5))
				.forbidden(day -> day.getDayOfWeek() == DayOfWeek.SATURDAY || day.getDayOfWeek() == DayOfWeek.SUNDAY)
				.weekNumbers(true).id("planning")
				.onChange(day -> status.setText("Planning " + day));       // user actions only
		planning.setDate(LocalDate.of(2026, 12, 8));                      // a setter never emits
		// a range: the first click starts it, the second ends it
		final Calendar stay = Calendar.create().rangeMode(RangeMode.RANGE).id("stay")
				.month(YearMonth.of(2026, 12))                            // the month shown, today's by default
				.onRangeChange(range -> status.setText("Stay " + range.start() + " to " + range.end()));
		// a field with the calendar in a popover: the date is written as the language writes it
		final DatePicker birthday = DatePicker.create().clearable(true).maxDate(LocalDate.of(2026, 12, 6)).id("birthday")
				.onChange(day -> status.setText("Birthday " + day));       // null when the user cleared it
		// a typed date: segments in the order of the language (dd/MM/yyyy, MM/dd/yyyy), digits advance
		final DateInput arrival = DateInput.create().id("arrival")
				.onChange(day -> status.setText("Arrival " + day));        // null while the date is not complete or valid
		return Window.create("Dates").size(760, 520).content(Column.of(
				Row.of(planning, stay).gap(16),
				Row.of(birthday, arrival).gap(16),
				status
		).gap(12).padding(14));
	}
}
```

### Charts: bars and lines

`Chart` (package `org.atriasoft.ewol.widget.chart`) draws bars, lines, or both on the same axes. It is drawn with
ewol's own shapes and text, and nothing else in ewol uses it.

- **The data** is a `ChartModel`: categories shared by the series (`ChartModel.of("Jan", "Feb", ...)`) and
  `ChartSeries`. `ChartSeries.of(name, values...)` is a value for each category; `ChartSeries.xy(name, xs, ys)` is a
  list of points (x, y), and makes the x axis numeric. A series has a color (the theme's palette of eight by default),
  can be hidden (`setVisible`), and can be drawn as the other kind (`kind(ChartType.LINE)` over bars: a mixed chart).
  `setValues`, `setPoints` and `push(value, keep)` (a live series: keep the last `keep` values) change it. Every
  change of the model or of a series redraws the charts that show it; no setter emits an event.
- **Bars** are side by side in each category, or `stacked(true)`: the positive values pile up from zero, the negative
  ones down from it. They always start at zero; the bars under the crosshair are highlighted.
- **Lines** join the values: `showPoints(true)` marks them, `area(true)` fills down to the zero line (half transparent),
  `smooth(true)` draws a smooth curve through them. A series of thousands of points is drawn by its first, last,
  lowest and highest point of each column of pixels.
- **The axes**: the y axis follows the data, widened to "nice" ticks (steps of 1, 2 or 5 times a power of ten), unless
  `yRange(min, max)` fixes it (`null` for an end that follows the data). `yTicks(n)` sets the number of intervals
  wanted, `yFormat(value -> ...)` the labels (and the values of the crosshair box), `yTitle` a title above the axis.
  A numeric x axis has the same (`xRange`, `xTicks`, `xFormat`, `xTitle`); categories write their names under the
  plot, fewer of them when they would overlap.
- **The legend** is at the `TOP` (default), `BOTTOM`, `RIGHT` or `NONE` (`legend(LegendPosition)`). A click on a
  series hides it (its swatch and name turn grey, the axis follows the visible series) or shows it again, and tells
  `onSeriesToggle(ChartSeries)`.
- **The crosshair**: a vertical line follows the pointer, snapped to the nearest category (or x), with a box that
  gives the value of each visible series there. `onPointAt(Integer)` gives the index when it moves (-1 when it
  leaves), `onSelect(Integer)` a click in the plot or Enter. The chart is a tab stop: Left and Right move the
  crosshair point by point, Home and End go to the first and the last one. `setPoint(index)` places it from the code,
  without event; `getCrosshairValues()` reads the box ("North: 9").
- Without data the chart says so ("No data to show", translated; `emptyText` changes it). When the shape of the data
  changes (a series added, hidden or shown, the type), the values grow in from the zero line for a moment, if the
  animations of the theme are on; new values (a live series) are drawn at once.

<!-- example: Charts.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.chart.Chart;
import org.atriasoft.ewol.widget.chart.ChartModel;
import org.atriasoft.ewol.widget.chart.ChartSeries;
import org.atriasoft.ewol.widget.chart.ChartType;
import org.atriasoft.ewol.widget.chart.LegendPosition;

public final class Charts {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Nothing yet").id("status");
		// the data: categories shared by the series; a change of the model redraws the charts that show it
		final ChartModel sales = ChartModel.of("Jan", "Feb", "Mar", "Apr", "May", "Jun")
				.add(ChartSeries.of("North", 12, 18, 9, 24, 20, 27))
				.add(ChartSeries.of("South", 7, 11, -4, 15, 12, 9))                 // below zero: under the zero line
				.add(ChartSeries.of("Target", 15, 15, 18, 20, 22, 25).kind(ChartType.LINE));   // a line over the bars
		final Chart bars = Chart.create(sales).yTitle("k€").id("bars")
				.onSelect(index -> status.setText("Month " + sales.getCategory(index)))     // a click or Enter
				.onSeriesToggle(series -> status.setText(series.getName() + (series.isVisible() ? " shown" : " hidden")));
		final ButtonGroup layout = ButtonGroup.single("Grouped", "Stacked").id("layout")
				.onChange(index -> bars.setStacked(index == 1));
		layout.setSelectedIndex(0);
		// points (x, y): a numeric x axis; fixed limits, the label of a value
		final Chart speed = Chart.create(new ChartModel()
				.add(ChartSeries.xy("Speed", new double[] { 0, 1, 2, 4, 6, 9 }, new double[] { 0, 12, 30, 41, 38, 50 })))
				.type(ChartType.LINE).showPoints(true).area(true).smooth(true).legend(LegendPosition.NONE)
				.yRange(0.0, 60.0).yFormat(value -> Math.round(value) + " km/h").xTitle("Time (s)").id("speed")
				.onPointAt(index -> status.setText(index < 0 ? "Left" : "Point " + index));    // -1: the pointer left
		return Window.create("Charts").size(820, 420).content(Column.of(
				layout,
				Row.of(bars.grow().stretch(), speed.grow().stretch()).gap(16).grow().stretch(),
				status
		).gap(12).padding(14));
	}
}
```

### Sunburst: a pie on several rings

`Sunburst` (package `org.atriasoft.ewol.widget.chart`) draws a tree of `ChartNode` (a name, and a value or children)
as a pie chart on 1 to 4 rings. It is a widget of its own and not a `ChartType`: a `Chart` is made of categories,
series and axes, a tree has none of them; the sunburst takes the palette, the tooltip and the highlight of the
`Chart` style.

- **The tree**: `ChartNode.of("Lab A", 40)` is a leaf, `ChartNode.of("Research", a, b)` is the sum of its children
  (`setValue` gives a parent a value of its own: the children then take their share of it). The root is the centre;
  its children are the first ring. `setRings(n)` draws 1 to 4 rings, **the levels under the last one are not drawn**
  (a zoom brings them in). The angle of a section is its share of its parent. A change of the nodes is read by
  `setRoot(root)` again.
- **Colors**: the first ring takes the palette (`series-0..7`), the rings under it the colour of their parent, lighter
  (or darker on the dark themes) ring after ring (`shade-color`, `shade-step`).
- **Labels**: a section shows its name and its value (as `valueFormat` writes it, the format of the chart by
  default) on two lines when they fit, else its name alone. Each section tries, in this order: straight; turned along
  the arc (tangential, upright: never upside down); turned along the radius (from the centre on the right half, towards
  it on the left half); then the same three at a smaller font size, down to `label-min-size` of the style. Only when
  none fits does the tooltip alone have the text: the name, the value, the share of its parent and of the total. A
  larger chart names more sections. A test reads the choice with `getSections()` (`SectionInfo.label()`: the
  orientation, the angle, the font size).
- **Zoom**: a click on a section makes it the centre (a leaf is only selected), a click on the centre goes up one
  level; Left and Right move between the sections of a ring, Up goes to the parent, Down to the first child, Enter
  zooms in, Backspace or Escape goes up. The zoom is an animation when the animations of the theme are on, a jump
  otherwise. `setCenter(node)` zooms from the code.
- **Event**: `onSelect(ChartNode)`, for the user's actions only (a click, Enter, Backspace, Escape); `setCenter`,
  `setSelected`, `setRoot` and `setRings` emit nothing. It is a tab stop.

<!-- example: Sunbursts.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.chart.ChartNode;
import org.atriasoft.ewol.widget.chart.Sunburst;

public final class Sunbursts {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Click a section").id("status");
		// a tree: a parent is the sum of its children; the root is the centre, its children the first ring
		final ChartNode budget = ChartNode.of("Budget",
				ChartNode.of("Research", ChartNode.of("Lab A", 40), ChartNode.of("Lab B", 25)),
				ChartNode.of("Sales", ChartNode.of("North", 18), ChartNode.of("South", 12)),
				ChartNode.of("Ops", ChartNode.of("Team X", ChartNode.of("Item 1", 10), ChartNode.of("Item 2", 5)), ChartNode.of("Team Y", 15)));
		// up to 4 rings; a click zooms into a section, the centre goes up; onSelect is for the user's actions only
		final Sunburst chart = Sunburst.create(budget).rings(3).valueFormat(value -> Math.round(value) + " k€").id("sunburst")
				.onSelect(node -> status.setText(node.getName() + ": " + Math.round(node.getValue()) + " k€"));
		return Window.create("Sunburst").size(480, 520).content(Column.of(chart.grow().stretch(), status).gap(12).padding(14));
	}
}
```

### Media: crop an image, sign

Two widgets of the package `org.atriasoft.ewol.widget.media`; nothing of ewol uses them. Both emit their events for
the user only: a setter, `clear()`, `undo()` or a rotation from the code emits nothing.

**`ImageCropper`** shows a `BufferedImage` (read by the application with `ImageIO`) with a crop frame: eight handles
resize it, a drag inside moves it, the part outside is dimmed. Colors and sizes are the `ImageCropper` style.

- **The crop** is a `Rectangle` in pixels of the image as shown, after the rotations and flips: `getCrop()`, and
  `setCrop(x, y, w, h)` (silent). The frame is always kept inside the image and at least `minCropSize` (16) wide and
  high. `crop()` gives the pixels, a `BufferedImage` copy, `null` without an image.
- **The ratio**: `setAspectRatio(16.0 / 9.0)` fixes the width over the height (the frame is cut to it around its
  center, and keeps it when the user resizes it and when the image turns), `0` frees it.
- **Zoom and pan**: the wheel zooms around the pointer (it is taken even inside a `ScrollView`), `zoomIn()`,
  `zoomOut()`, `resetView()`, `setViewZoom(z)` (1 to the `max-zoom` of the theme) for the buttons of the
  application. Zoomed, a drag outside the frame (or the middle button) pans the view. Zoom and pan never emit.
- **Turns**: `rotateRight()`, `rotateLeft()`, `flipHorizontal()`, `flipVertical()` turn the image, and the frame
  with it; the image is changed in place (`getImage()` is the image as shown).
- **A free angle**: `angle(degrees)` / `setAngle(degrees)` (silent) and `getAngle()` turn the image under the
  upright frame, from -45 to 45 degrees (clockwise; a value outside is clamped), the straightening of a photo
  editor. The frame is the one asked for (by the user or the code) cut down to the largest one of the same ratio whose
  four corners stay inside the turned image, so it shrinks and moves with the angle and comes back to what was asked
  when the angle goes back to 0 (the angle itself stops where the minimum crop size no longer fits). A flip negates the
  angle, a new image resets it. The user turns the image by a
  drag in the ring beyond a corner of the frame (`rotate-ring` of the style, 30 px; the cursor turns; `rotateByDrag(false)`
  turns it off and the drag beside a corner then resizes as before) and by the keys
  `[` and `]` (1 degree), `{` and `}` or Shift with them (0.1 degree). `angleControls(true)` adds a slider
  (-45 to 45, with its value) and a reset button under the image; they are off by default, so the layout of a cropper
  is unchanged unless the application asks.
- **`crop()` at an angle**: the quarter turns and the flips come first (they change the image), then the free angle
  about the center of that image. The result is the turned image cut by the frame, sampled bilinearly at the
  resolution of the source (`ImageCropper.crop(image, degrees, area)` does the same on any image). At 0 degrees it is
  the exact pixels of the image.
- **Keyboard** (a tab stop): the arrows move the frame, Shift+arrows resize it from its bottom right corner,
  Alt+arrows pan, `+` and `-` zoom, `0` resets the view, `r` and `R` turn right and left, `h` and `v` flip,
  `[`, `]`, `{`, `}` turn by a free angle.
- **Events**: `onCropChange(Rectangle)`, each time a drag or a key changed the frame, and `onAngleChange(Double)`, each
  time the user changed the angle (drag, keys, slider, reset). A disabled cropper shows the
  image and takes no input; without an image it shows "No image to crop" (translated).

The toolbar is the application's: buttons that call `zoomIn()`, `rotateRight()`, `setAspectRatio(...)`.

**`SignaturePad`** is a paper to sign with the pointer. A drag draws a stroke, a click a dot.

- **The line**: points are kept every 1.5 logical pixels at least, and a Catmull-Rom curve is drawn through them
  (`setSmoothing(false)` for segments); `setVariableWidth(true)` makes the pen thinner where it goes fast. The pen is
  the `pen-color` and `pen-width` of the style, or `setPenColor` and `setPenWidth` (`null` and `0` give the theme's back).
  The background shows a baseline (`setBaseline`) and, while empty, a hint, "Sign here" translated (`setHint`).
- **The result as data**: `getStrokes()` is a read-only list of `SignatureStroke` (points in logical pixels from the
  top left of the pad, with their time in ms); `setStrokes(list)` draws them again, silently, to restore a
  signature. `isEmpty()` tells whether there is something to save.
- **The result as an image**: `toImage(scale)` is the area of the pad, ink on transparent, at a scale (2 for twice
  the pixels); `toInkImage(scale, margin)` is tight on the ink plus a margin, `null` while empty.
- **Undo**: `undo()` removes the last stroke and `clear()` all of them, from the code and silent. A focused pad
  takes Ctrl+Z (undo) and Delete or Backspace (clear) from the user, which emit `onUndo(SignatureStroke)` and
  `onClear()`. `onStrokeEnd(SignatureStroke)` is the pen going up.
- A disabled pad shows its strokes and takes no input.

<!-- example: Media.java -->
```java
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.media.ImageCropper;
import org.atriasoft.ewol.widget.media.SignaturePad;

public final class Media {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	/** A picture to crop: in an application it comes from ImageIO.read(file). */
	static BufferedImage picture() {
		final BufferedImage image = new BufferedImage(400, 240, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = image.createGraphics();
		graphics.setPaint(new GradientPaint(0, 0, new Color(0x2A6FB0), 400, 240, new Color(0xF0B040)));
		graphics.fillRect(0, 0, 400, 240);
		graphics.dispose();
		return image;
	}

	static Window window() {
		final Label status = Label.muted("Nothing yet").id("status");
		// the frame of the crop, in pixels of the image; the events are the user's, the setters are silent
		// angleControls adds a slider and a reset under the image: the picture turns under the upright frame
		final ImageCropper cropper = ImageCropper.create(picture()).minCropSize(20).id("cropper").angleControls(true)
				.onCropChange(crop -> status.setText("Crop " + crop.width + " x " + crop.height + " at " + crop.x + ", " + crop.y));
		final ButtonGroup ratio = ButtonGroup.single("Free", "1:1", "16:9").id("ratio")
				.onChange(index -> cropper.setAspectRatio(index == 1 ? 1.0 : index == 2 ? 16.0 / 9.0 : 0.0));
		ratio.setSelectedIndex(0);
		final Row tools = Row.of(ratio, Button.create("+").onClick(cropper::zoomIn), Button.create("-").onClick(cropper::zoomOut),
				Button.create("Rotate").id("rotate").onClick(cropper::rotateRight)).gap(8);
		// the pad keeps the strokes as data and gives an image; clear and undo from the code emit nothing
		final SignaturePad pad = SignaturePad.create().id("pad")
				.onStrokeEnd(stroke -> status.setText("Stroke of " + stroke.points().size() + " points"))
				.onClear(() -> status.setText("Cleared"));
		final Row buttons = Row.of(Button.create("Clear").id("clear").onClick(pad::clear),
				Button.create("Undo").id("undo").onClick(pad::undo),
				Button.create("Export").id("export").onClick(() -> {
					final BufferedImage png = pad.toInkImage(2.0f, 4.0f);     // transparent, null while empty
					final Rectangle crop = cropper.getCrop();
					status.setText(png == null ? "Nothing signed" : "Signature " + png.getWidth() + " x " + png.getHeight()
							+ ", crop " + crop.width + " x " + crop.height);
				})).gap(8);
		return Window.create("Media").size(640, 640).content(Column.of(
				tools,
				cropper.grow().stretch(),
				pad.grow().stretch(),
				buttons,
				status
		).gap(10).padding(14));
	}
}
```

### A QR code: `QrCode`

`QrCode` (package `org.atriasoft.ewol.widget.qr`, a leaf: nothing else of ewol uses it) draws the QR code of a text
with ewol's own encoder (`QrEncoder`, ISO/IEC 18004, versions 1 to 40, no library). The text is encoded when it or the
level changes (`setText`, `setErrorCorrection`, MEDIUM by default; the level is raised while the data still fits),
never at a layout or a frame. `getMatrix()` gives the code (`getVersion()`, `getSize()`, `getMask()`,
`getErrorCorrection()`, `isDark(x, y)`, `toImage(...)` for a file), null when the text is too long: the widget then
shows "Too long for a QR code" in the language of the application. A widget smaller than the code (under one pixel a
module) draws no code and shows "Too small for this QR code" instead; `getMatrix()` still returns the code.

The code is dark on light in every theme (a reader expects it; style `QrCode`: `dark-color`, `light-color`, 7:1 at
least). Its least size is the code and its quiet zone (`quietZone(int)`, 4 modules by the theme) at `module-size`
pixels a module; with `grow()` and `stretch()` it fills the room it is given, a module always a whole number of
pixels and the code centred on whole pixels, so that a phone reads it sharp. It takes no focus and no input.
`QrEncoder.encode(text, level)` alone gives a `QrMatrix` without a widget.

<!-- example: QrCodes.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.qr.QrCode;
import org.atriasoft.ewol.widget.qr.QrErrorCorrection;
import org.atriasoft.ewol.widget.qr.QrMatrix;

public final class QrCodes {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	/** What a code is made of, or why there is none. */
	static String describe(final QrMatrix matrix) {
		if (matrix == null) {
			return "Too long";
		}
		return "Version " + matrix.getVersion() + ", " + matrix.getSize() + " x " + matrix.getSize() + ", level "
				+ matrix.getErrorCorrection();
	}

	static Window window() {
		// the code of a text, encoded when the text or the level changes; it grows with the room, its modules whole pixels
		final QrCode code = QrCode.create("https://github.com/atria-soft/ewol")
				.errorCorrection(QrErrorCorrection.QUARTILE).id("code");
		final Label info = Label.muted(describe(code.getMatrix())).id("info");
		final TextField text = TextField.create().id("text").stretch();
		text.setText(code.getText());
		text.onChange(value -> {
			code.setText(value);
			info.setText(describe(code.getMatrix()));
		});
		return Window.create("QR code").size(420, 520).content(Column.of(text, code.grow().stretch(), info).gap(10).padding(14));
	}
}
```

### A map: `MapView`

`MapView` (package `org.atriasoft.ewol.widget.map`, a leaf like the charts and the media widgets) is a slippy map of
square tiles in Web Mercator: a drag pans it, the wheel zooms around the pointer, double click zooms in, and zoom
buttons, a scale bar and the attribution of the source are drawn over it.

- **The view**: `view(GeoPoint.of(lat, lon), zoom)` (a fractional zoom is fine), `setCenter`, `setMapZoom`,
  `zoomIn()`, `zoomOut()`. `onViewChange(Viewport)` carries the center and the zoom; like the setters of the other
  widgets, only the user's gestures emit it.
- **Markers and tracks**: `addMarker(MapMarker.of(point, "label"))` (`withIcon`, `withColor`), `addPolyline(MapPolyline.of(points))`
  (`withColor`, `withWidth`). `onMarkerClick(MapMarker)` and `onMapClick(GeoPoint)` are the user's clicks;
  `screenPosition(point)` and `geoAt(local)` convert in both ways.
- **The source** is a `TileSource`: `source(TileSources.osm())`. `TileSources.all()` lists the ready ones (`osm`,
  `osmHumanitarian`, `openTopoMap`, `cartoLight`, `cartoDark`, `esriWorldImagery`, `debug`), `followTheme(light, dark)`
  switches with the theme, `folder(path)` reads tiles `z/x/y.png` from disk (offline), `TileSource.xyz(id, name, url, attribution)`
  builds your own.
- **The default source is `TileSources.debug()`**: tiles drawn locally in the colors of the theme, with the number of the
  tile; no network, which is what the tests and the first run use. You pick a backend with `source(...)`.
- **The real backends reach the network.** Each one is a public tile server with a usage policy: the attribution of
  the source stays visible (the widget draws it), at most 2 requests are in flight at once for a server, the tiles are kept
  on disk (`setDiskCache(path)`, by default a folder under the user's cache; a week of validity) and the
  requests carry a User-Agent that names the application (`setUserAgent("MyApp/1.0 (contact)")`: set your own, some
  servers refuse a generic one). `setOffline(true)` reads the caches only and never opens a connection.
  A heavy or commercial use needs your own tile server or a provider's key, not the free servers.

<!-- example: Maps.java -->
```java
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.map.GeoPoint;
import org.atriasoft.ewol.widget.map.MapMarker;
import org.atriasoft.ewol.widget.map.MapPolyline;
import org.atriasoft.ewol.widget.map.MapView;
import org.atriasoft.ewol.widget.map.TileSources;

public final class Maps {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Click the map").id("status");
		final GeoPoint paris = GeoPoint.of(48.8566, 2.3522);
		final GeoPoint lyon = GeoPoint.of(45.7640, 4.8357);
		// the default source is TileSources.debug(): tiles drawn locally, no network. A real backend
		// (TileSources.osm(), cartoLight()...) reaches a tile server: keep its attribution visible
		final MapView map = new MapView().source(TileSources.debug()).view(paris, 5).id("map")
				.onViewChange(view -> status.setText("Center " + view.center() + ", zoom " + view.zoom()))
				.onMapClick(point -> status.setText("Clicked " + point))
				.onMarkerClick(marker -> status.setText("Marker " + marker.label()));
		map.addMarker(MapMarker.of(paris, "Paris"));
		map.addMarker(MapMarker.of(lyon, "Lyon"));
		// a track: the points are joined by a line that follows the map
		map.addPolyline(MapPolyline.of(List.of(paris, GeoPoint.of(47.32, 5.04), lyon)));
		return Window.create("Maps").size(640, 480).content(Column.of(
				map.grow().stretch(),
				status
		).gap(8).padding(10));
	}
}
```

## 6. Forms

`Form` lines up labels and fields in two columns, and holds the state of an edit: what is required, the rules of the
fields, whether the user modified them, and the buttons that save or cancel.

- **Required**: `form.required(field)` puts the `required-mark` of the theme (" *") after the label; an empty field
  (no text, nothing chosen, a box not checked; a `NumberField` never is) is in error, "Required" (translated).
- **Rules**: `form.validate(field, value -> message or null)`, typed by the field (`String` for a text, `Double` for a
  number, the value of a `Select` or a `RadioGroup`, `Boolean` for a box). When they run: nothing shows while the
  user types a first time; the message shows when the focus leaves a field the user changed, then follows each
  change of that field, live; a submit checks every field. The rules do not run on an empty text or choice (that is
  `required`'s business), but they do run on a box not checked: a rule of a `CheckBox` or a `Switch` sees `false`
  too (`ok -> ok ? null : "Accept the terms"`), only `required` counts `false` as empty. A rule that reads another
  field (a confirmation of a password) is checked again when that field changes with
  `password.onChange(text -> form.recheck(confirm))`.
- **Messages**: the field takes the danger color of the theme and the message shows under it, wrapped on the width of
  its field; a valid field takes no room for it, so the rows stay evenly spaced. `form.summary()` is a widget to
  place (above the form): "Correct these fields:", then one line per message, which gives the focus to its field when
  clicked; it hides while there is no error, and follows a change of language. `form.error(field, "message")` is
  the application's own message (a value the server refused), `null` clears it; on a field with rules or required,
  it goes at the next change of the user in that field, and `isValid()` is false while it shows.
- **Modified**: the start values are the ones of the fields when their rows are added, then the last `load(values)`,
  `save()` or submit. `isModified()` compares with them: a field typed back to its start value is not modified. A
  field filled from the code after its `row` keeps its old start value: fill the fields first, or call `save()` (or
  `load(values)`, which checks every field and value type before giving any) once the setup is done.
- **Buttons**: `submitButton(save)` and `resetButton(cancel)` are enabled while the form is modified (not disabled by
  an error: a press on Save shows the messages and puts the focus on the first field in error). Save checks the form;
  valid, `onSubmit(values)` gets the values (field to value, in the order of the rows), then they become the start
  values, unless a listener gave a field an `error`. Cancel brings the start values back and clears the messages.
  `form.submit()` does what Save does (on Enter in a field).
- **Events**, for the user only: `onModifiedChange(modified -> ...)` and `onSubmit` follow a change of a field, Save
  and Cancel. `load`, `save()`, `reset()` and the setters of the fields from the code emit nothing, and the buttons
  catch up at the next change of the user (call `save()` after setting the values from the code, or `load` them).

The fields that take the danger color are `TextField` (and `ColorField`), `TextArea`, `NumberField`, `Select` (its
frame), `CheckBox` (its box), `Switch` and `RadioGroup` (the ring of each radio); another widget shows the message
only. A password (`password(true)`) shows one dot per character (the `password-char` of the theme), refuses copy and
cut, and `revealable(true)` adds an eye that shows or hides the text.

<!-- example: Forms.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

public final class Forms {
	enum Contact { EMAIL, PHONE }

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final TextField name = TextField.create().id("name");
		final TextField email = TextField.create().placeholder("name@example.com");
		final TextField password = TextField.create().password(true).revealable(true);   // dots, and an eye
		final Select<String> country = Select.create("France", "Germany", "Italy").value("France");
		final RadioGroup<Contact> contact = RadioGroup.<Contact>horizontal()
				.add(Contact.EMAIL, "E-mail").add(Contact.PHONE, "Phone").value(Contact.EMAIL);
		final CheckBox newsletter = CheckBox.create("Send me the newsletter");
		final Button save = Button.primary("Save");
		final Button cancel = Button.create("Cancel");
		final Label result = Label.muted("");
		final Form form = Form.create()
				.row("Name", name)
				.row("E-mail", email)
				.row("Password", password)
				.row("Country", country)
				.row("Contact by", contact)
				.row(newsletter)                               // a widget alone: in the column of the fields
				.required(name)                                // " *" after the label; "Required" when empty
				.validate(email, text -> text.contains("@") ? null : "An e-mail address has an @")
				.validate(password, text -> text.length() >= 8 ? null : "At least 8 characters")
				.submitButton(save)                            // enabled while modified; checks, then submits
				.resetButton(cancel);                          // enabled while modified; back to the start values
		form.onSubmit(values -> {                             // a valid form; saved after the listeners
			if (name.getText().equals("root")) {
				form.error(name, "This name is taken");         // the application's own check: stays modified
				return;
			}
			result.setText(values.get(name) + ", " + values.get(country) + ", by " + values.get(contact)
					+ (newsletter.isChecked() ? ", newsletter" : ""));
		});
		name.onSubmit(text -> form.submit());                 // Enter in the field submits too
		return Window.create("Form").size(520, 480).content(Column.of(
				form.summary(),                                // the errors; a click on one focuses its field
				form,
				Row.of(Spacer.flex(), cancel, save).gap(8),
				result
		).gap(12).padding(12));
	}
}
```

- `Select.create(values...)` and `RadioGroup.<T>vertical()` / `horizontal()` hold values of any type; a value's text
  is its `toString()`, or `itemText(function)` for a `Select`, or the text given to `add(value, text)`.
- In a `Form`, `row(label, field)` adds a line, `row(widget)` a widget in the column of the fields.
- Outside a form, `field.invalid(true)` gives those fields the danger color and `Label.error(text)` is the message
  alone: it is hidden, and takes no room, while its text is empty (and stays hidden if you hid it with
  `visible(false)`).

### An inspector: `PropertyGrid`

`PropertyGrid` (package `org.atriasoft.ewol.widget.property`) is a table of typed rows bound live to an object: the
names on the left, an editor on the right, by sections. A `Form` collects values to submit; the grid has no submit,
each edit goes to the setter of its row at once. It binds by code, with a getter and a setter: no reflection, no
annotation.

<!-- example: PropertyGrids.java -->
```java
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector3f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.property.Property;
import org.atriasoft.ewol.widget.property.PropertyChange;
import org.atriasoft.ewol.widget.property.PropertyGrid;

public final class PropertyGrids {
	enum Kind { POINT, SPOT, SUN }

	/** The object the grid edits: its fields change only through the setters the rows call. */
	static final class Light {
		String name = "Lamp";
		boolean enabled = true;
		Kind kind = Kind.POINT;
		Color color = Color.ORANGE;
		double intensity = 0.8;
		Vector3f position = new Vector3f(0, 2, 0);
	}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Light light = new Light();
		final Label last = Label.create("Nothing changed yet");
		final PropertyChange[] lastChange = new PropertyChange[1];
		final PropertyGrid grid = PropertyGrid.create()
				.add(Property.text("Name", () -> light.name, text -> light.name = text)
						.validate(text -> text.isBlank() ? "A name is needed" : null))     // a message keeps the setter from being called
				.section("Light",
						Property.bool("Enabled", () -> light.enabled, value -> light.enabled = value),
						Property.choice("Kind", Kind.class, () -> light.kind, value -> light.kind = value),
						Property.color("Color", () -> light.color, value -> light.color = value),
						Property.slider("Intensity", () -> light.intensity, value -> light.intensity = value)
								.help("1 is the sun at noon").defaultValue(0.8).range(0, 2).step(0.05).decimals(2),
						Property.vector3("Position", () -> light.position, value -> light.position = value).step(0.1))
				.onChange(change -> {
					lastChange[0] = change;
					last.setText(change.property().name() + ": " + change.oldValue() + " -> " + change.newValue());
				});
		final Button undo = Button.create("Undo", () -> {
			if (lastChange[0] != null) {
				lastChange[0].undo();     // the setter gets the old value if nothing changed since, the grid emits nothing
				grid.refresh();           // the grid reads the getters again
				lastChange[0] = null;
			}
		});
		return Window.create("Properties").size(420, 420).content(Column.of(grid.grow(), Row.of(last.grow(), undo)).gap(8).padding(12));
	}
}
```

- A row is made by a factory of `Property`: `text`, `bool`, `integer`, `number`, `slider`, `choice` (a list, or an
  enum class), `color`, `vector2`, `vector3`, `angle` (degrees), `info` (a read only text), `action` (a button) and
  `custom(name, widget)`. The name is given translated. A `null` setter makes a read only row.
- The kinds that need it take `range(min, max)`, `step`, `decimals` and `unit` (numbers), `alpha(true)` (colors) and
  `label(function)` (choices). With `help(text)` (the tooltip of the name), `enabled(supplier)`, `visible(supplier)`,
  `defaultValue(v)` and `validate(rule)` they chain in any order. A `null` name, getter, list, widget or action is
  refused at once (`NullPointerException` with a message).
- `add(rows...)` puts rows above the first section; `section(title, rows...)` adds a header with a chevron that folds
  its rows (click, Enter, Space, Left, Right); `collapsed(title, true)` starts it folded. One level only.
- Text and number fields commit on Enter or when they lose the focus (Escape brings the old value back); the other
  editors commit at once. A rule of `validate` that returns a message keeps the setter from being called and shows the
  message under the row. Dragging the name of a numeric row (or the X, Y, Z letter of a vector) scrubs its value;
  Escape cancels the scrub (the value of the object comes back, nobody is told), wherever the focus is.
- A row with a `defaultValue` shows its name in the modified style while it differs, with a reset button.
- `onChange(listener)` gets a `PropertyChange(property, oldValue, newValue)` for a user action only (an edit, a reset,
  the end of a scrub, the end of a slider drag: the setter follows the drag, one change comes at its end with the
  value before it), which is what an undo stack wants; `newValue` is what the getter reads back
  after the setter (a setter that rounds or clamps is undone all the same). `change.undo()` gives the old value back to the setter (and
  emits no change), then call `grid.refresh()` to show it. It applies the checks of an edit and returns `false`,
  writing nothing, when the row has no setter or is not enabled now, when the rule of `validate` refuses the old value,
  or when the getter no longer gives the value of the change (a later edit would be overwritten: undo in the reverse
  order); `change.canUndo()` tells it without writing, to disable an undo button. The getters are read when the grid
  is built, after every edit and on `refresh()`; `refresh()` calls no setter and emits nothing.
- `searchable(true)` adds a search field over the names and the helps. The user drags the line between names and
  editors to change the split (`name-share` in the theme). Its look is the theme's (`PropertyGrid` in `THEMES.md`), its
  texts the keys `ewol.property.*` (`I18N.md`).

## 7. Lists and trees

<!-- example: Lists.java -->
```java
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Window;

public final class Lists {
	record City(String name, String country) {}

	static final List<City> CITIES = List.of(new City("Paris", "France"), new City("Lyon", "France"),
			new City("Berlin", "Germany"), new City("Hamburg", "Germany"), new City("Rome", "Italy"));

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Select a city");
		// a list of records: itemText says what a row shows
		final ListView<City> cities = ListView.<City>create().items(CITIES).itemText(City::name)
				.placeholder("No city matches")
				.onSelect(city -> status.setText(city.name() + " is in " + city.country()))
				.onActivate(city -> status.setText("Opened " + city.name()));    // double click or Enter
		// a filter: the list shows a new list of items, the selection follows its item; a setter never fires onSelect,
		// so the code that takes the selected item out says it itself
		final TextField filter = TextField.create().placeholder("Filter").stretch().onChange(text -> {
			final City before = cities.getSelectedItem();
			cities.setItems(CITIES.stream().filter(city -> city.name().toLowerCase().contains(text.toLowerCase())).toList());
			if (before != null && cities.getSelectedItem() == null) {
				status.setText("Select a city");
			}
		});
		// a tree: a model of nodes (data, label); a change of the model redraws the view
		final TreeNode<City> root = new TreeNode<>(null, "Cities");
		for (final String country : List.of("France", "Germany", "Italy")) {
			final TreeNode<City> group = new TreeNode<>(null, country);
			CITIES.stream().filter(city -> city.country().equals(country))
					.forEach(city -> group.addChild(new TreeNode<>(city, city.name(), true)));   // true: a leaf
			root.addChild(group);
		}
		final TreeView<City> tree = TreeView.create(root).showRoot(false)
				.onSelect(node -> status.setText(node.getData() == null ? node.getLabel() : node.getData().name()));
		tree.expandAll();
		return Window.create("Lists").size(560, 420).content(Column.of(
				filter,                                         // stretch(): the whole width of the column
				Row.of(cities, tree).gap(8).grow(),             // the row takes the free height, the lists fill it
				status
		).gap(8).padding(12));
	}
}
```

- `ListView<T>`: `items(list)` / `setItems(list)`, `itemText(function)`, `placeholder(text)` while it is empty.
  The arrows, Home/End and Page Up/Down move the selection; Enter or a double click activates.
- `TreeView<T>`: a model of `TreeNode<T>` (data, label, leaf); `expandAll()`, `showRoot(false)`. A node needs no
  data: `onSelect` and `onActivate` fire for every node the user chooses, a group made with `new TreeNode<>(null,
  "France")` included (its `getData()` is then null: test it before use). Changing the model
  (`addChild`, `setExpanded`) redraws the view. `column(...)` turns it into a tree table (see REFERENCE.md).
- **The selection and its events.** `onSelect` and `onActivate` report what the user did, never what the code did,
  as everywhere in ewol: `setSelectedIndex`, `setSelectedItem`, `TreeView.setSelectedNode`, `Select.setSelectedIndex`
  and `RadioGroup.setSelectedIndex` fire nothing. `setItems` keeps the selected item if the new list holds it (its
  row may move), else selects nothing, silently: no `onSelect(null)`. The code that changes the items reads
  `getSelectedItem()` after, as the filter above does, and updates what showed the old selection.

### Table, toolbar and status bar

<!-- example: Tables.java -->
```java
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.atriasoft.etranslate.Formats;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.SortDirection;
import org.atriasoft.ewol.widget.StatusBar;
import org.atriasoft.ewol.widget.Table;
import org.atriasoft.ewol.widget.TableColumn;
import org.atriasoft.ewol.widget.Toolbar;
import org.atriasoft.ewol.widget.Window;

public final class Tables {
	record Entry(String name, long size) {}

	static final List<Entry> ENTRIES = entries(2000);

	static List<Entry> entries(final int count) {
		final List<Entry> list = new ArrayList<>();
		for (int i = 0; i < count; i++) {
			list.add(new Entry(String.format("file-%04d.txt", (i * 7919) % count), (i * 4099L) % 100_000));
		}
		return list;
	}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// a table: a column is a header, a text from a row, and the way to compare two rows (what a click on its header sorts)
		final Table<Entry> table = Table.<Entry>create().multiSelect(true).rows(ENTRIES).grow()
				.column(TableColumn.<Entry>of("Name", Entry::name).width(200).comparator(Comparator.comparing(Entry::name)))
				.column(TableColumn.<Entry>of("Size", entry -> Formats.bytes(entry.size())).width(100)
						.comparator(Comparator.comparingLong(Entry::size)))
				.emptyText("Nothing to show");
		// a status bar: sections named by an id, a text each; the last one is pushed to the right
		final StatusBar status = StatusBar.create().flexSection("selection", "No selection").rightSection("sort", "Not sorted");
		table.onSelectionChange(rows -> status.setText("selection", rows.size() + " selected"));    // the user's choice only
		table.onSortChange(change -> status.setText("sort", change.direction() == SortDirection.NONE ? "Not sorted"
				: "Sorted on column " + change.column()));
		// a toolbar: an icon, the text of its tooltip, the keys; a toggle tells its new state when the user presses it
		final Toolbar tools = Toolbar.horizontal().stretch()
				.button("clear", "delete", "Clear the selection", () -> {
					table.clearSelection();                          // a setter fires nothing: say it to the status bar
					status.setText("selection", "No selection");
				})
				.separator()
				.toggle("zebra", "view-sidebar", "Striped rows", null, true, table::setZebra);
		return Window.create("Tables").size(520, 420).content(Column.of(tools, table, status.stretch()));
	}
}
```

- `Table<R>`: a list of records shown in columns, over a flat `TreeView` whose cells are painted, so 10,000 rows
  cost what the window shows. `TableColumn.of(header, row -> text)` for a text, `TableColumn.painted(header, painter)`
  to draw the cell yourself; `width`, `minWidth`, `fixedWidth` (the user cannot drag it), `flex()` (takes the free
  width), `align`, `comparator` (without one, or with `unsortable()`, a click on the header sorts nothing).
- **Sort.** A click on a header cycles ascending, descending, none; the table keeps the sort and the selection (the
  selected rows stay selected as they move). `getRows()` is the rows as you gave them, `getSortedRows()` as shown.
  `setSort(column, direction)` is silent, `onSortChange` reports the user's click.
- **Columns.** The border of a header is dragged to resize the column, a double click on it fits the column to its
  content. A flex column stops being flex once the user drags or fits it.
- **Selection.** `multiSelect(true)` for Ctrl+click (toggle), Shift+click (range) and Ctrl+A; the arrows, Page Up and
  Page Down, Home and End move it; Enter or a double click fires `onActivate`. `onSelectionChange` and `onActivate`
  report the user; `setSelectedRows`, `clearSelection` and `setRows` fire nothing. `emptyText(...)` is shown while
  there is no row (by default "No items", translated).
- **Editing.** `editable(true)` and a `CellEditor` on a column (`TableColumn.editor(...)`) make its cells editable:
  `CellEditor.text(setter)` (with `validate(text -> message or null)`), `number(getter, setter)` (`range`, `step`,
  `decimals`), `choice(items, getter, label, setter)` and `bool(getter, setter)`. F2 on the selected row, or a double
  click on a cell, puts the editor over the cell; Enter writes it, Tab and Shift+Tab write it and go to the next or
  previous editable cell, Escape drops it, and a click elsewhere, a scroll that hides the row, a sort or the loss of the
  focus write it. A text the validation refuses keeps the editor open, red, with the message under the cell. A bool
  cell is a check mark that a click or Space toggles. The setter has written the row when `onCellEdit` reports
  (`CellEdit(row, column, oldText, newText)`): the user's edits only, never a setter called by the code. Enter and a
  double click on a cell that is not editable stay `onActivate`.

<!-- example: EditableTable.java -->
```java
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.CellEditor;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Table;
import org.atriasoft.ewol.widget.TableColumn;
import org.atriasoft.ewol.widget.Window;

public final class EditableTable {
	static final class Task {
		String title;
		double hours;
		String priority;
		boolean done;

		Task(final String title, final double hours, final String priority, final boolean done) {
			this.title = title;
			this.hours = hours;
			this.priority = priority;
			this.done = done;
		}
	}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final List<Task> tasks = new ArrayList<>(List.of(new Task("Write the guide", 3, "High", false), new Task("Fix the theme", 1.5, "Low", true)));
		final Label log = Label.create("Nothing edited yet");
		// a column is edited when it has an editor: text, number, choice or check mark; F2 or a double click starts, Enter writes, Escape drops
		final Table<Task> table = Table.<Task>create().editable(true).rows(tasks).grow().stretch()
				.column(TableColumn.<Task>of("Title", task -> task.title).width(200)
						.editor(CellEditor.<Task>text((task, text) -> task.title = text).validate(text -> text.isBlank() ? "A title is needed" : null)))
				.column(TableColumn.<Task>of("Hours", task -> String.valueOf(task.hours)).width(80)
						.editor(CellEditor.<Task>number(task -> task.hours, (task, hours) -> task.hours = hours).range(0, 100).step(0.5).decimals(1)))
				.column(TableColumn.<Task>of("Priority", task -> task.priority).width(100)
						.editor(CellEditor.<Task, String>choice(List.of("Low", "Normal", "High"), task -> task.priority, value -> value,
								(task, value) -> task.priority = value)))
				.column(TableColumn.<Task>of("Done", task -> task.done ? "yes" : "no").width(60)
						.editor(CellEditor.<Task>bool(task -> task.done, (task, done) -> task.done = done)));
		// the setter has already written the row when this is told, and only the user's edits are told, never a setter of the code
		table.onCellEdit(edit -> log.setText("Column " + edit.column() + ": " + edit.oldText() + " -> " + edit.newText()));
		return Window.create("Editable table").size(520, 320).content(Column.of(table, log.stretch()));
	}
}
```

- `Toolbar`: `button(id, icon, label, action)` (the label is the tooltip, the keys follow it: `Save [Ctrl+S]`),
  `toggle(id, icon, label, keys, on, onChange)`, `separator()`, `spacer()` (pushes what follows to the end) and
  `widget(...)`. The id finds an item again: `getItemWidget`, `setToggled`, `setItemDisabled`, `setItemVisible`; the
  setters fire nothing. An item hidden by the application (`setItemVisible(id, false)`, or `setVisible(false)` on its
  widget) stays hidden, takes no room and has no entry in the menu. What does not fit is left out from the end and a
  `>>` button opens a menu of it (a widget that does not fit is hidden, with no entry: put the ones that must stay
  first).
- **The keys of a toolbar** work while the focus is in it. For them to work everywhere, register the same keys on the
  window: `window.shortcut("ctrl+s", action)`. The toolbar is one tab stop: the arrows, Home and End move along the
  buttons, Space presses one.
- `StatusBar`: sections named by an id, `section`, `flexSection` (takes the free width), `fixedSection`,
  `rightSection`, `spinner`; `setText(id, text)` changes one (a `_T{key}` follows the language), `setWidget(id, widget)`
  puts a widget in its place (a progress bar): the text is kept and `setText` brings it back. `grip(true)` draws the
  resize grip of the window: dragging it resizes the window.

## Drag and drop

<!-- example: DragAndDrop.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.DragPayload;
import org.atriasoft.ewol.widget.DragSource;
import org.atriasoft.ewol.widget.DropTarget;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class DragAndDrop {
	static final String TASK = "guide/task";

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Drag a task");
		// two lists of one kind: a drag moves a task from one to the other, Ctrl held at the release copies it;
		// reorderable: a drag inside a list (or Ctrl+Up/Down on the selected row) reorders it. The list changes its
		// own items, onMove tells the application what the user did (a setter or the code never emits it)
		final ListView<String> todo = ListView.create("Write", "Test", "Ship").reorderable(true).dragKind(TASK)
				.onMove(move -> status.setText((move.copy() ? "Copied " : "Moved ") + move.item() + " to row " + move.toIndex()));
		final ListView<String> done = ListView.create("Plan").reorderable(true).dragKind(TASK)
				.onMove(move -> status.setText((move.copy() ? "Copied " : "Moved ") + move.item() + " to row " + move.toIndex()));
		// a widget of your own as the source of a drag: a payload (a kind, the object, its text), the text of the ghost
		final Label note = Label.create("Drag this note");
		DragSource.of(note, DragPayload.text("Buy bread")).label("Buy bread")
				.onDragEnd(end -> status.setText(end.dropped() ? "The note was taken" : "Nobody took the note"));
		// and as a target: the kinds it takes; the style shows drop-ok or drop-refused while a drag is over it
		final Label inbox = Label.create("Drop text here");
		DropTarget.of(inbox, DragPayload.TEXT, DragPayload.FILES).onDrop(drop -> {
			inbox.setText(drop.payload().is(DragPayload.FILES) ? drop.payload().files().size() + " files"
					: drop.payload().text());
		});
		return Window.create("Drag and drop").size(560, 420).content(Column.of(
				Row.of(todo, done).gap(8).grow(),
				note,
				inbox,
				status
		).gap(8).padding(12));
	}
}
```

- **A source and a target.** `DragSource.of(widget, payload)` lets the user drag a widget, `DropTarget.of(widget,
  kinds...)` lets it take drops. A `DragPayload` is a kind (a word like a MIME type, `"app/task"`), the object carried
  and its text: `DragPayload.of(kind, value, text)`, `DragPayload.text(...)`, `DragPayload.files(...)`. A target takes
  the kinds it names (`"*"`: any) and, for a finer choice, `accept(payload -> ...)`. `onDragStart`, `onDragEnd(End)`
  (`end.dropped()`: a target took it), `onDragEnter`, `onDragLeave` and `onDrop(Drop)` (the payload, the position, the
  source widget, `copy`) are events of the user: the setters and the code that changes a list emit nothing.
- **What the user sees.** The drag starts when the pointer has moved by the `threshold` of the theme (4 pixels), so a
  click stays a click. A ghost follows the pointer (a chip with the text of the payload, `label(text)` to change it, or
  `ghost(() -> widget)` for a widget of yours); the cursor is the closed hand, and the not-allowed sign over a target
  that refuses; Escape cancels. A target over which a drag is held is in the style state `drop-ok` when it takes the
  payload and `drop-refused` when it does not (a style can set a background on each, as for `hover`), and the window
  draws a frame of `ok-color` or `refused-color` around it. With the motion off, the ghost disappears at once at the
  release; otherwise it goes back to its place when nobody took the drop.
- **Lists.** `ListView.reorderable(true)` reorders by a drag (a line shows where the row goes) and with Ctrl+Up and
  Ctrl+Down on the selected row; `onMove(Move)` reports the item, its old and new index. The list changes its items
  itself. A list reorders only itself, unless two lists share a `dragKind(kind)`: the item then moves from one to the
  other, and Ctrl held at the release copies it. A drop that changes nothing emits nothing. One `dragKind` means one
  type of item. A `DragSource` or a `DropTarget` you set on the list yourself is kept: the list installs its own only
  where there is none. A press on the scrollbar scrolls, it never starts a drag.
- **Trees.** `TreeView.reorderable(true)`: a node dropped on the middle of a folder goes at the end of its children,
  on the top or the bottom of a row it goes before or after it (after an open folder: its first child); a node never
  goes into itself or its descendants. `onMove(Move)` gives the node, the old and the new parent and index.
  `TreeNode.insertChild(index, child)` is the matching model method (it emits nothing).
- **Near the edges.** A list or a tree scrolls by itself while a drag is held within `scroll-zone`
  pixels of its edge, at `scroll-speed` pixels per second (keys of the theme, see THEMES.md).
- **From other programs.** Files and text dragged from the file manager or another window reach the `DropTarget`
  under the pointer as the kinds `DragPayload.FILES` and `DragPayload.TEXT`; a target that does not name them refuses.
  In a test, `HeadlessUi.dropFiles(point, files)` and `dropText(point, text)` do it, `drag(from, to)` and
  `pointerUpWithCtrl(point)` drive a drag of the user, `isDragging()` tells.
- **Not done:** dragging out to other programs (ewol takes drops from them, it gives none).

## Uploads and floating panels

### Uploads: `FileUpload`

A drop zone with an icon, "Drop files here or" and a Browse button that opens the `FileChooser`. It takes files
dropped from the file manager (`DragPayload.FILES`) and those the chooser confirms, keeps the ones that pass the
filters and limits, and lists the others with a reason.

<!-- example: Uploads.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FileUpload;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class Uploads {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Nothing chosen yet").id("status");
		// images and PDF files, 5 MB each, three at most: the others are listed with their reason
		final FileUpload upload = FileUpload.create().accept("image/*", ".pdf").maxSize(5L * 1024 * 1024).maxFiles(3)
				// the user's actions only, never a setter: the files kept, the file removed, the files refused
				.onFilesAdded(files -> status.setText(files.size() + " file(s) added"))
				.onFileRemoved(file -> status.setText(file.getFileName() + " removed"))
				.onRejected(refused -> status.setText(refused.size() + " file(s) refused: " + refused.get(0).reason()));
		return Window.create("Upload").size(640, 420).content(Column.of(upload, status).gap(12).padding(16));
	}
}
```

- **Options.** `multiple(false)` keeps one file (a new one replaces it), `accept(...)` names the types (an
  extension `.pdf` or `*.pdf`, a type `image/png` or `image/*`), `maxSize(bytes)` and `maxFiles(n)` bound each file
  and the number of files; 0 means no limit.
- **Refused files.** The files that fail are not added: `getRejections()` and `onRejected(List<Rejection>)` give each
  one with its `Reason` (`TYPE`, `SIZE`, `COUNT`) and a translated sentence; the zone lists them under the files.
  While a drag hovers the zone only the kind is known (files or text): the final check is at the drop.
- **The list.** Each file shows its name, its size and a remove button. The application can show a progress bar
  under a file with `setProgress(path, fraction)` (a negative fraction hides it); the zone never uploads anything.
  A long name is shortened in the middle (the whole name is in the tooltip) and a long refusal wraps, so the widget
  keeps its width. A remove button that has the focus keeps it when a bar appears on another file; when its file
  goes the focus moves to the next remove button, else to the zone.
- **Single mode.** Choosing the file already kept does nothing (no event, its progress stays). `setMultiple(false)` with
  several files keeps the first and drops the others without an event (a setter never emits: read `getFiles()`).
- **Chooser filter.** The Browse chooser filters on the types of `accept(...)`; when one of them (an unusual type such
  as `application/x-foo`, or `*/*`) cannot be written as extensions, the chooser shows every file.
- **Events.** `onFilesAdded(List<Path>)`, `onFileRemoved(Path)` and `onRejected(...)` are the user's actions only.
  `setFiles`, `removeFile`, `clear` and the other setters say nothing.
- **Keyboard.** The zone is a tab stop: Enter or Space opens the chooser. `setDisabled(true)` greys it out and
  refuses drops.

### Floating panels: `FloatingPanel`

A small tool window inside the window, above the content: a title bar that drags it, optional minimise, maximise
and close buttons, resizable from its edges and corners (the `Resizable` logic). Several panels coexist; a click on
one puts it in front and the focus goes into it. The panel is shown with `show(window)` and taken off with
`close()` (nothing is emitted for it); the window keeps the shown ones in `getFloatingPanels()`.

<!-- example: FloatingPanels.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FloatingPanel;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class FloatingPanels {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label state = Label.create("The panel is closed").id("state");
		final Window window = Window.create("Floating panels").size(760, 480);
		// a small tool window above the content: the title bar drags it, the edges resize it, a click raises it
		final FloatingPanel tools = FloatingPanel.create("Tools")
				.content(Column.of(Label.create("Brush"), Button.create("Clear")).gap(8).padding(8))
				.bounds(40, 80, 260, 180)
				// the user's actions only, never a setter: the new bounds, the close, the new state
				.onMove(bounds -> state.setText("Moved to " + Math.round(bounds.x()) + ", " + Math.round(bounds.y())))
				.onResize(bounds -> state.setText("Resized to " + Math.round(bounds.width()) + " x " + Math.round(bounds.height())))
				.onMinimise(minimised -> state.setText(minimised ? "Minimised" : "Restored"))
				.onClose(() -> state.setText("The panel is closed"));
		return window.content(Column.of(Button.create("Show the panel", () -> tools.show(window)), state).gap(12).padding(16));
	}
}
```

- **Bounds.** `bounds(x, y, width, height)` and `getBounds()`, in logical pixels from the top left corner of the
  window (y down). A width or height of 0 is the natural size of the content. The panel stays inside the window
  when it is moved, resized, or when the window shrinks. `getBounds()` is the restored rectangle, also while the
  panel is minimised or maximised.
- **States.** Minimise collapses the panel to its title bar; maximise fills the window and restore brings back the
  previous bounds. `minimised(b)` and `maximised(b)` set them silently. Both are animated only when
  `ThemeManager.isAnimations()` is on and the user did it.
- **Buttons.** `minimisable`, `maximisable`, `closable` and `resizable` (all true) show or hide each control.
- **Events.** `onMove(Bounds)`, `onResize(Bounds)`, `onMinimise(Boolean)`, `onMaximise(Boolean)` and `onClose()`
  tell what the user did, never what a setter did.
- **Keyboard.** The panel is not modal: Escape does nothing. Ctrl+F4 closes the panel that has the focus (when it is
  closable). The Tab key reaches the panels as soon as one is shown and no dialog or popover is open.
- **Test.** The parts have the ids `FloatingPanel.HEADER_ID`, `MINIMISE_ID`, `MAXIMISE_ID` and `CLOSE_ID`
  (`panel.findById(...)`).

## 8. Dialogs, file chooser, toasts

Every overlay (`Dialog`, `Popup`, `Menu`, `Popover`, `Toast`) works the same: `show()` puts it over the window,
`close()` takes it away, `onClose(result -> ...)` hears `CloseResult.CONFIRMED` or `CANCELLED`. An overlay can be
shown again with its content and listeners; `dispose()` is for good.

<!-- example: Dialogs.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.notification.Toast;

public final class Dialogs {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label name = Label.create("valley");
		final Button rename = Button.create("Rename", () -> Dialog.prompt("Rename", "New name")
				.text(name.getText())
				.validator(text -> text.isBlank() ? "Give a name" : null)    // a message keeps it open
				.onConfirm(text -> name.setText(text))
				.show());
		final Button delete = Button.danger("Delete", () -> Dialog.confirm("Delete the map?", "This cannot be undone.")
				.confirmButton("Delete", ButtonVariant.DANGER)
				.onConfirm(() -> Toast.info("Deleted", name.getText() + " is deleted").show())
				.show());
		final Button about = Button.create("About", () -> Dialog.alert("About", "A guide example").show());
		final Button settings = Button.create("Settings", Dialogs::showSettings);
		final Button open = Button.create("Open", () -> FileChooser.open()
				.filter("Images", "*.png", "*.jpg")
				.folderTree(true)                                   // the folders in a tree at the left, read when expanded
				.onConfirm(path -> name.setText(path.getFileName().toString()))    // a java.nio.file.Path
				.show());
		return Window.create("Dialogs").size(640, 400).content(Column.of(
				name,
				Row.of(rename, delete, about, settings, open).gap(8)
		).gap(12).padding(12));
	}

	/** A dialog of its own: a title, a content, buttons; each button closes it after its action. */
	static void showSettings() {
		final TextField server = TextField.create().text("localhost").id("server");
		Dialog.create()
				.title("Settings")
				.content(Form.create().row("Server", server))
				.cancelButton()                                  // Escape does the same
				.primaryButton("Save", () -> Toast.info("Saved", server.getText()).show())   // Enter presses it
				.onClose(result -> System.out.println("closed: " + result))   // CONFIRMED or CANCELLED
				.show();
	}
}
```

- `Dialog.confirm(title, text)`, `Dialog.alert(title, text)` and `Dialog.prompt(title, label)` are ready-made;
  `Dialog.create()` takes a `content(...)` and buttons: `primaryButton(text, action)` (Enter), `cancelButton()`
  (Escape), `button(text, action)`. A button closes the dialog after its action.
- `FileChooser.open()`, `save()`, `openFolder()`: `onConfirm(Path)`, or `multiSelect(true)` and
  `onConfirmAll(List<Path>)`. `folderTree(true)` (the example above) adds the folders in a tree at the left of the
  list, in a split the user resizes: its roots are the home, the `bookmark(...)`s and the roots of the file system, a
  folder is read when it is expanded, and the hidden ones follow `showHidden(...)`. The tree and the list follow each
  other (a folder chosen in one is shown in the other); Left / Right collapse and expand, Tab goes from the tree to the
  list. Its width at the opening is the `width` of the style `FileChooser.tree`.
- `Toast.info(title, text)`, `warning(...)`, `error(...)`: `show()`; it goes by itself after a few seconds
  (`overrideTimeout(seconds)`).

### Where a dialog sits

A `Dialog` (and a `Popup`) is centered in the window with its natural size. Three settings place it elsewhere, and
they hold when the window or the content changes size:

- `placement(Alignment)`: the anchor, one of the nine `Alignment` values (`CENTER`, `TOP`, `TOP_LEFT`,
  `BOTTOM_RIGHT`...).
- `windowMargin(20)` (or `windowMargin(vertical, horizontal)`, or `windowMargin(top, right, bottom, left)`): the
  room kept between the frame and the edges of the window, in logical pixels. The margin is also what the frame
  may not take: it is cut to the room that is left.
- `sizePercent(97, 80)`: the size as a part of the window (not of the room), cut to the room the margin leaves.
  `minWidth` / `maxWidth` / `minHeight` / `maxHeight` bound it in pixels, as for every widget.

A style can give the same: the `placement` and `window-margin` keys of `Dialog` and `Popup`
(`doc/THEMES.md`); what the code sets wins.

<!-- example: DialogPlacements.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class DialogPlacements {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// centered, its natural size: the default
		final Button centered = Button.create("Centered", () -> Dialog.alert("Centered", "The default").show());
		// a corner, 20 px from the edges of the window, 97 % of its width and 80 % of its height at most
		final Button corner = Button.create("Bottom right", () -> Dialog.create()
				.title("Bottom right")
				.content(Label.create("20 px from the edges, up to 97 % x 80 % of the window"))
				.placement(Alignment.BOTTOM_RIGHT)
				.windowMargin(20)
				.sizePercent(97, 80)
				.cancelButton()
				.show());
		// a bar along the top: the full width less the margin, as high as its content, never narrower than 300 px
		final Button bar = Button.create("Top bar", () -> Dialog.create()
				.content(Label.create("A bar along the top"))
				.placement(Alignment.TOP)
				.windowMargin(8)
				.sizePercent(100, 0)
				.minWidth(300)
				.cancelButton()
				.show());
		return Window.create("Placements").size(640, 400).content(Row.of(centered, corner, bar).gap(8).padding(12));
	}
}
```

### The blurred backdrop

Under a `Dialog` (and a `Drawer` in the `over` mode) the window is blurred, then dimmed by the veil: a frosted glass,
as `backdrop-filter: blur()` in CSS. It is a style key, `backdrop-blur` (8 logical pixels in the built-in themes,
0 for the plain veil), not a setting of the code: a theme or an application style changes it for every dialog
(`doc/THEMES.md`, "Blurred backdrop"). It costs one capture of the window when the dialog opens, and one more when
the window is resized or what is under the dialog changes (at most every 300 ms), never one per frame. It blurs
on OpenGL and on Vulkan (on Vulkan the pixels of the capture come back at the end of the frame, so the blur shows one
frame later). Over a 3D view of ege, the veil stays plain.

### Keeping the focus in a container: `FocusScope`

A dialog, a popup, a drawer over the content and a popover keep Tab inside themselves. `FocusScope` gives the same to
any container: a form that must be finished first, a step of a wizard, a panel that is modal for the keyboard only.

<!-- example: FocusScopes.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FocusScope;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;

public final class FocusScopes {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final TextField name = TextField.create().placeholder("Name").id("name");
		final TextField email = TextField.create().placeholder("E-mail").id("email");
		final Button save = Button.create("Save").id("save");
		final Box form = Box.panel(Column.of(name, email, save).gap(6).padding(8));
		// the container keeps its scope: Tab and Shift+Tab go round name, email and save only, once it is on
		final FocusScope scope = FocusScope.of(form).initialFocus(email);
		final Switch trap = Switch.create("Trap focus").id("trap").onChange(on -> scope.trap(on));
		return Window.create("Focus scope").size(400, 360).content(Column.of(
				Label.create("Outside"), TextField.create().placeholder("Before").id("before"),
				form,
				TextField.create().placeholder("After").id("after"), trap
		).gap(8).padding(12));
	}
}
```

- `FocusScope.of(container)` is the scope of the container (always the same one; nothing is added to the tree, so
  the layout does not change). It does nothing until `trap(true)` (or `activate()`); `trap(false)` (or `deactivate()`)
  frees it.
- **On**: the focus goes to the widget given to `initialFocus(widget)`, else to the first tab stop of the container
  (a focus already inside stays). Tab and Shift+Tab go round the tab stops of the container only, and a Tab pressed
  from outside enters it. The mouse is not trapped: a click outside moves the focus there, the next Tab brings it back.
  The container must be in the content of a window (`IllegalStateException` otherwise), shown or not: the scope
  belongs to that window. The focus moves only when the container is reachable now (window shown, container shown, no
  dialog on top); otherwise the scope waits, and the next Tab from outside enters it.
- **Off, or removed**: when the scope is turned off, or when the container (or a widget around it) leaves its parent
  or ends while the scope is on, the focus goes back to the widget that had it when the scope started, if that widget
  is still in the window (one that left with the container is not given the focus). A focus the user moved outside
  meanwhile is left alone. On a removal the scope stops trapping at once and the focus goes back at the start of the
  next frame, so a focus or blur listener never runs inside the container's own loop.
- **Nesting**: of two scopes on, the inner one keeps Tab; when it ends, the outer one takes over. A scope on a hidden
  or disabled container is as if it were not there until the container is shown again. A scope inside a dialog or a
  popup works inside it.

## 9. Menus and shortcuts

<!-- example: Menus.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.atriasoft.ewol.widget.menu.MenuItem;

public final class Menus {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Ready");
		// a menu bar: each menu is built when it opens; the shortcut of an item runs it from anywhere in the window
		final MenuBar bar = MenuBar.create()
				.menu("File", () -> Menu.create()
						.item("New", "add", "ctrl+n", () -> status.setText("New"))     // text, icon, shortcut, action
						.shortcutItem("Save", "ctrl+s", () -> status.setText("Saved"))   // no icon
						.item(MenuItem.create("Export").shortcut("ctrl+e")                // the general form: any item
								.onClick(() -> status.setText("Exported")))
						.separator()
						.item("Quit", () -> Ewol.getContext().exit(0)))
				.menu("Edit", () -> Menu.create()
						.shortcutItem("Undo", "ctrl+z", () -> status.setText("Undone"))
						.disabledItem("Redo"));
		// a menu under a button
		final Button more = Button.create("More");
		more.onClick(() -> Menu.create()
				.item("Rename", () -> status.setText("Rename"))
				.item("Delete", "delete", () -> status.setText("Delete"))
				.anchorBelow(more)
				.show());
		return Window.create("Menus").size(480, 320)
				.content(Column.of(bar, Column.of(more, status).gap(8).padding(12)))
				.shortcut("F5", () -> status.setText("Refreshed"));                // a shortcut of the whole window
	}
}
```

- An item is `item(text, action)`, `item(text, icon, action)`, `shortcutItem(text, shortcut, action)` (no icon) or
  `item(text, icon, shortcut, action)`; the general form is any item built by hand,
  `item(MenuItem.create(text).shortcut(keys).onClick(action))`.
- A shortcut is its keys joined by `+`, in any case: `ctrl+s`, `Ctrl+Shift+Z`, `alt+F4`, `F2`, `escape`, `delete`.
  The modifiers must match exactly (`ctrl+s` is not Ctrl+Shift+S). The names are the modifiers `ctrl` (`control`),
  `shift`, `alt` and `meta`, then one key: a character (`s`, `1`), `F1` to `F12`, `left`, `right`, `up`, `down`,
  `pageup`, `pagedown`, `home` (`start`), `end`, `insert`, `print`, `contextmenu`, `numlock`, `caplock`, `wait`,
  `arretdefil`, `delete` (`del`), `backspace`, `escape` (`esc`), `enter` (`return`), `tab` or `space`. A text that
  is no shortcut (`ctrl+ss`) throws an `IllegalArgumentException` that lists these names, from `widget.shortcut`, a
  `window.shortcut`, a menu item and `HeadlessUi.press` alike.
- `widget.shortcut(keys, action)` works while that widget (or one inside it) has the focus: the widget that has the
  focus is asked first, then its containers from the nearest to the farthest, so `column.shortcut("ctrl+s", save)`
  works while any field of the column has the focus, and not while a widget outside it has. The shortcuts of
  `window.shortcut(keys, action)` and those shown by the items of a `MenuBar` work anywhere in the window: the
  window's are asked before the widget that has the focus, the menu bar's after it (when neither that widget nor its
  containers used the key, on a press with Ctrl, Alt, Meta or an F key). The shortcuts of a `MenuBar` work before
  its menu was ever opened: the
  bar builds each menu from its factory at the first key press to learn its shortcuts (so the factory runs then, and
  must have no effect of its own), and an item that is disabled at times (Undo) is given its shortcut when disabled too.
- A key a text field uses to edit (a letter, Delete, Backspace, the arrows, Home, End, and Enter when the field has
  `onSubmit`; a `NumberField` also Up, Down, Page Up, Page Down) runs no shortcut of the window or of a container
  while that field has the focus, so a `window.shortcut("delete", ...)` does not fire as the user types; a shortcut
  with Ctrl, Alt or Meta, and the function keys, always do. The shortcut of the field itself runs.
- A dialog (or any pop-up: a menu, the list of a `Select`) holds the keyboard while it is open: the shortcuts of the
  window and of what is under it do not run (Delete does not delete the selection behind a "Delete?" question); those
  of the dialog and of its content do. A popover and a toast block nothing.
- A menu opens with `show()` under a widget (`anchorBelow(widget)`) or at a point (`anchorAt(position)`); the arrows
  move in it, Enter chooses, Escape closes.

### Every command in one place: `CommandPalette`

`CommandPalette` (package `org.atriasoft.ewol.widget.command`, a leaf like `MapView`) is the Ctrl+K search of an
application: a field over the list of its commands.

<!-- example: CommandPalettes.java -->
```java
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.command.Command;
import org.atriasoft.ewol.widget.command.CommandPalette;

public final class CommandPalettes {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Press Ctrl+K");
		final CommandPalette palette = CommandPalette.create()
				.commands(
						Command.of("file.open", "Open").category("File").shortcut("ctrl+o")
								.action(() -> status.setText("Open")),
						Command.of("file.save", "Save").category("File").shortcut("ctrl+s")
								.action(() -> status.setText("Saved")),
						Command.of("theme", "Change theme").keywords("dark", "light")
								.choices(() -> List.of(
										Command.of("theme.light", "Light").action(() -> status.setText("Light")),
										Command.of("theme.dark", "Dark").action(() -> status.setText("Dark")))))
				.onRun(command -> status.setText("Ran " + command.getId()));    // after the palette closed and the command ran
		final Window window = Window.create("Command palette").size(480, 320)
				.content(Column.of(status).padding(12));
		palette.install(window);                    // Ctrl+K on the window; install(window, "ctrl+shift+p") for other keys
		palette.bindShortcuts(window);              // the shortcuts shown in the list work with the palette closed too
		return window;
	}
}
```

- A `Command` is an id and a title, then what it needs: `category` (shown before the title, muted), `keywords` (words the
  search finds it by), `icon`, `shortcut` (shown as key caps, and run by `bindShortcuts(window)`), `enabled(supplier)` (a
  disabled command is not listed) and an `action`.
- The search is fuzzy: "fo" finds "File: Open", the letters it matched are drawn in the accent color. A match in the
  title ranks above one in "Category: Title", above one in a keyword; ties go to the commands run last. With no text,
  the last five commands run come first (`recent()` and `setRecent(ids)` keep them across runs).
- A command with `choices(supplier)` runs nothing: it opens a second step with the commands the supplier returns (a
  breadcrumb shows the way). Backspace on an empty field goes back; Escape closes whatever the step.
- Up, Down, Page up and Page down move (the arrows wrap), Enter or a click runs, Escape closes and the focus goes back
  to the widget that had it. The command runs after the palette closed, then `onRun` fires: only for the user's
  choice, never for an action run by its shortcut.
- It is a pop-up: the shortcuts of the window are silent while it is open. Its look is the theme's (`CommandPalette` and
  `CommandList` in `THEMES.md`), its texts the keys `ewol.command.*` (`I18N.md`).

### A log and a command line: `Console`

`Console` (package `org.atriasoft.ewol.widget.console`, a leaf too) is a monospace log with a line under it to type
commands. Put it in a layout as any widget, or make it a drop-down over a window with `dropDown(window)`.

<!-- example: Consoles.java -->
```java
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.console.Console;

public final class Consoles {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.create("Press the key under Escape");
		final Console console = Console.create()
				.command("echo", "Print the words", call -> call.print(String.join(" ", call.args())))
				.command("color", "Change the color of the label", call -> status.setText("Color " + call.arg(0)),
						words -> List.of("red", "green", "blue"))     // Tab completes the words after the name
				.onInput(line -> status.setText("Last line: " + line))   // observes every line; an unknown command still prints an error
				.fallback(call -> call.error("No such thing: " + call.name()));   // or takes the lines that are no command
		console.info("Type help");                      // log, debug, info, warn, error: from any thread
		final Window window = Window.create("Console").size(640, 360)
				.content(Column.of(status).padding(12));
		console.dropDown(window);                        // slides from the top on ` or ²; dropDown(window, "f1") for another key
		return window;
	}
}
```

- The log takes lines from any thread: `log(level, text)`, `debug`, `info`, `warn`, `error` queue the line and the UI
  thread takes it once a frame. The levels (`ConsoleLevel`: DEBUG, INFO, WARN, ERROR, and INPUT for the echo of what
  was typed) have a color each in the theme. It keeps 1000 lines (`maxLines(n)`), draws the ones that show, and sticks
  to its bottom until the user scrolls up (a mark "N new lines" says lines came; a click on it, or `scrollToBottom()`,
  goes back). Drag selects lines, Ctrl+C copies them, Ctrl+L (or `clear`) empties the log.
- Enter echoes the line, adds it to the history (100 lines, no duplicate in a row; `history()` and `setHistory(list)`
  keep it across runs), then runs the command. Up and Down browse the history and the line being typed comes back at
  the end of it.
- `command(name, help, handler)` adds a command; the handler gets a `ConsoleCall` (`name()`, `args()`, `arg(i)`, the
  words split on spaces with "quoted words" kept whole, and `print` / `error` to answer in the console). `help` and
  `clear` exist. A third argument, a function from the words typed so far to the candidates, completes the arguments.
- Tab completes the name of a command then its arguments: one candidate completes, several complete their common prefix,
  and a second Tab lists them in the log.
- `onInput(listener)` sees every line. An unknown name prints an error line, except when somebody listens on `onInput`
  (the application answers then).
- `dropDown(window)` makes it slide from the top of the window (a third of its height, `drop-down-height` in the
  theme) on the key under Escape; the key is never typed into the line, and a text field being typed in keeps its keys.
  The slide follows the animation setting. A drop-down console must not be put in a layout too.
- Its look is the theme's (`Console`, `ConsolePrompt`, `ConsoleInput` and `ConsoleDropDown` in `THEMES.md`), its texts
  the keys `ewol.console.*` (`I18N.md`).

## 10. Tooltips and popovers

<!-- example: Popovers.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.PopoverPosition;
import org.atriasoft.ewol.widget.meta.PopoverTrigger;

public final class Popovers {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// a tooltip: a text shown after a short hover
		final Button save = Button.icon("save", () -> {}).tooltip("Save the map (Ctrl+S)");
		// a popover: any content next to the widget, while the mouse is over it (or the keyboard focus)
		final PopoverTrigger help = PopoverTrigger.create(Label.create("What is a seed?"))
				.position(PopoverPosition.RIGHT)
				.popoverContent(() -> Column.of(
						Label.heading("Seed"),
						Label.create("The number the map is generated from.")).gap(4).padding(8));
		return Window.create("Popovers").size(480, 240).content(Column.of(save, help).gap(12).padding(12));
	}
}
```

## 11. Threads and timers

All widget calls happen on the UI thread: `onCreate`, the listeners, the timers. A slow task runs on a thread of
its own and hands its results over with `Ewol.runLater(() -> ...)`. With `-ea` a widget built or changed from another
thread throws, instead of failing at random later.

<!-- example: Loading.java -->
```java
import java.time.Duration;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.notification.Toast;

public final class Loading {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final ProgressBar progress = ProgressBar.create().stretch();
		final ListView<String> items = ListView.create();
		final Button load = Button.primary("Load", () -> {});
		load.onClick(() -> {
			load.setDisabled(true);
			// the slow work on a thread of its own; every widget call goes back to the UI thread
			new Thread(() -> {
				final List<String> loaded = new ArrayList<>();
				for (int iii = 1; iii <= 20; iii++) {
					loaded.add("Item " + iii);
					sleep(50);                                   // the slow part
					final float done = iii / 20.0f;
					Ewol.runLater(() -> progress.setProgress(done));
				}
				Ewol.runLater(() -> {
					items.setItems(loaded);
					load.setDisabled(false);
					Toast.info("Loaded", loaded.size() + " items").show();
				});
			}, "loader").start();
		});
		// a timer of a widget: it runs while the label is shown, and goes with it
		final Label clock = Label.muted("");
		clock.every(Duration.ofSeconds(1),
				() -> clock.setText(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm:ss"))));
		return Window.create("Loading").size(480, 360).content(
				Column.of(load, progress, items, clock).gap(8).padding(12));
	}

	private static void sleep(final long millis) {
		try {
			Thread.sleep(millis);
		} catch (final InterruptedException ex) {
			Thread.currentThread().interrupt();
		}
	}
}
```

- `widget.every(period, action)`: a timer held by the widget, run only while it is shown, stopped with it; it
  returns a `Subscription`.
- `Ewol.every(period, action)`: a timer of the application (a poll); it holds its action until `unsubscribe()`, so
  never use it to refresh a widget.

## 12. Themes and styles

Colors, borders, corner radii and paddings come from the theme: `ThemeManager.set(Theme.LIGHT)` or `Theme.DARK`
switches the theme and redraws everything. A widget takes a style by name (`style("Button.success")`); `Button.primary`,
`Button.danger`, `variant(ButtonVariant.FLAT)`, `Label.title`, `Label.muted`, `Box.panel` are styles of the theme.
A value the application sets (`textColor`, `background`...) wins over the theme; `null` gives it back.
`ThemeManager.followSystem()` makes the theme follow the light or dark preference of the desktop (Linux: the
freedesktop portal, else `gsettings`, else light; macOS and Windows: their own setting), now and at each change, until
a theme is chosen with `set`: the platforms and fallbacks are in THEMES.md ("Following the light or dark preference of
the system").

<!-- example: Theming.java -->
```java
import org.atriasoft.etk.Color;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class Theming {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// a style of the application: it follows the palette of the theme, light or dark
		ThemeManager.defineStyle("Button.success", StyleDefinition.create()
				.extend("Button.primary")
				.set("background", "@success")
				.set(StyleState.HOVER, "background", "mix(@base, @shade, 0.12)"));
		return Window.create("Themes").size(480, 300).content(Column.of(
				Label.title("Settings"),
				Row.of(
						Button.create("Light", () -> ThemeManager.set(Theme.LIGHT)),
						Button.create("Dark", () -> ThemeManager.set(Theme.DARK))).gap(8),
				Button.create("Confirm", () -> {}).style("Button.success"),            // a style by its name
				Box.panel(Label.create("A card of the theme")),
				Label.create("A color set by the application wins").textColor(Color.ORANGE)
		).gap(12).padding(16));
	}
}
```

A style of the application names colors of the palette (`@primary`, `@success`, `@danger`, `@surface`, `@text`...)
so that it follows the theme. The palette, the style keys of each widget and the theme file format are in
[THEMES.md](THEMES.md).

**Motion and sound.** A theme animates the change of state of a box with the `transition` of CSS
(`"background 150ms ease-out"`), the opening of a dialog, a menu, a popover or a toast with `open-animation`
(`"fade scale(0.96) 150ms ease-out"`), and names sounds: `sound-click`, `sound-hover`, `sound-open`, `sound-close`,
`sound-error`. ewol plays no sound and depends on no audio library: the application plugs its player in with
`ThemeManager.setSoundPlayer` (`null`, the default, is silent). The light and dark themes animate, and play nothing.

<!-- example: MotionSound.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Window;

public final class MotionSound {
	public static void main(final String[] args) {
		// ewol plays nothing itself: give it what plays a file of the theme (the audio stack of the application,
		// a mixer of a game...). Called on the UI thread: hand the file over, do not block.
		ThemeManager.setSoundPlayer(sound -> System.out.println("play " + sound));
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		ThemeManager.defineStyle("Button.chime", StyleDefinition.create()
				.extend("Button.primary")
				.set("transition", "background 400ms ease-in-out, glow-color 400ms")
				.set("sound-hover", "url(DATA:/sounds/hover.wav)")       // once per entry of the pointer
				.set("sound-click", "url(DATA:/sounds/click.wav)")       // on the release that clicks
				.set(StyleState.HOVER, "glow-color", "alpha(@primary, 0.6)")
				.set(StyleState.HOVER, "glow-blur", 12));
		return Window.create("Motion").size(480, 240).content(Column.of(
				Button.create("Chime", () -> Dialog.alert("Done", "It opened with a fade").show()).style("Button.chime"),
				Button.create("Slow", () -> {}).transition("background 800ms ease")   // its own, over the theme's
		).gap(12).padding(16));
	}
}
```

The player is called on the UI thread with the file the theme names (`Theme.fileUri`): it starts the sound and
returns. `ThemeManager.setAnimations(false)` makes every change instant (an option of the application for who is
bothered by motion); `HeadlessUi` starts with the animations off, so that a test reads the final look at once. The
keys and how each value moves are in [THEMES.md](THEMES.md#motion-and-sound).

**Theme packs.** A look of its own (a game, a brand) is a folder: `theme.json` and its files (images, SVG fonts,
sounds), each named relative to it (`url(images/frame.png)`). **The way to ship one is in the resources, so in the
jar**: put it under `myapp/data/theme/medieval/`, call `Uri.setApplication(Main.class, "myapp/")` once, and load
`new Uri("DATA", "theme/medieval")`. Its files become `DATA:` URIs read from the jar like the `theme.json`; never
turn a resource into a `Path` (`Path.of(getResource(...).toURI())` fails inside a jar). A pack the user drops on the
disk (a mod) is read with `ThemeManager.load(Path)`: a folder or a `.zip` of it. `ThemeManager.load(...)` reads it
and switches in one call; `"extends"` takes a stock theme (`"dark"`) or another pack (`"../wood"`), whose files stay
its own. A theme never stops the program: a wrong key or value is logged with its fix and dropped, and
`theme.validate()` (or `ThemeManager.validate(...)`, without switching) lists them, missing files included.

<!-- example: ThemePack.java -->
```java
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class ThemePack {
	// in the resources, so in the jar: guide/data/theme/medieval/theme.json and its files (images/, fonts/, sounds/)
	static final Uri MEDIEVAL = new Uri("DATA", "theme/medieval");

	public static void main(final String[] args) {
		Uri.setApplication(ThemePack.class, "guide/");                // DATA: is guide/data/ in the resources
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label problems = Label.create("");
		return Window.create("Theme packs").size(480, 240).content(Column.of(
				Label.title("A game"),
				Button.create("Medieval", () -> {
					final Theme theme = ThemeManager.load(MEDIEVAL);      // every widget restyles itself
					// what was wrong, each with its fix: "Button 'border-radus': unknown key, did you mean ...?"
					problems.setText(String.join("\n", theme.validate()));
				}),
				Button.create("Light", () -> ThemeManager.set(Theme.LIGHT)),
				problems
		).gap(12).padding(16));
	}
}
```

Every key, its type, the value of the light theme and the widgets that read it: [THEME_KEYS.md](THEME_KEYS.md)
(generated). The pack format and the messages: [THEMES.md](THEMES.md#theme-packs).

## 13. Text

`Label.create(text)` and `setText` show the text as it is. `markup(text)` / `setMarkup` read `<b>`, `<i>`,
`<font color='...'>` and `<br/>`; a text that comes from the user goes through `TextBase.escapeMarkup` first. The
default font is FreeSans, 12 logical pixels.

<!-- example: Texts.java -->
```java
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.TextBase;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;

public final class Texts {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final String userName = "Bob <admin>";
		return Window.create("Texts").size(480, 320).content(Column.of(
				Label.create(userName),                                     // plain text: shown as it is
				Label.create("").markup("<b>Bold</b>, <i>italic</i>, <font color='red'>red</font>"),
				Label.create("").markup("First line<br/>Second line"),      // a line break is <br/>
				Label.create("").markup("Hello <b>" + TextBase.escapeMarkup(userName) + "</b>"),   // a user text in markup
				Label.title("A title"), Label.heading("A heading"), Label.muted("A quiet note"),
				Label.create("Large").fontSize(24)                         // logical pixels
		).gap(8).padding(12));
	}
}
```

`getFontSize()` is the size set with `fontSize(...)` (0 when the theme decides); `getEffectiveFontSize()` is the size
the label draws with (its own, else its style's or the one around it, else the system size).

## 14. Images and icons

<!-- example: Pictures.java -->
```java
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class Pictures {
	public static void main(final String[] args) {
		// the resources of the application: src/main/resources/guide/data/photo.png is DATA:photo.png
		Uri.setApplication(Pictures.class, "guide/");
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		return Window.create("Pictures").size(480, 320).content(Column.of(
				// an image (PNG or JPEG), drawn at a size of 160 x 120 logical pixels; the ratio is kept
				Image.create(new Uri("DATA", "photo.png")).imageSize(160, 120),
				// an SVG: drawn at its size on the screen, sharp at any UI scale
				Image.create(new Uri("DATA", "logo.svg")).imageSize(48, 48),
				// icons of the theme, by name, tinted and sized
				Row.of(Icon.create("home"), Icon.create("settings").iconSize(32),
						Icon.create("alert").tint(Color.ORANGE)).gap(8)
		).gap(12).padding(12));
	}
}
```

- `Icon.create(name)` draws an icon of the theme, in the text color unless `tint(color)`; `Button.icon(name, action)`
  is a button with an icon. The names (`add`, `save`, `delete`, `home`, `settings`...) are listed at the end of
  [REFERENCE.md](REFERENCE.md#icons-of-the-theme).
- `Image.create(uri)`: `imageSize(w, h)` in logical pixels, the ratio kept.

## 15. Translations

A text the user reads comes from a file per language: `translate/<name>/EN.json`, `FR.json`... in the resources of
the application, flat JSON objects of keys and texts.

<!-- example: Translations.java -->
```java
import org.atriasoft.etk.Uri;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class Translations {
	public static void main(final String[] args) {
		// guide/translate/guide/EN.json, FR.json... in the resources: { "guide.hello": "Hello", ... }
		Uri.setApplication(Translations.class, "guide/");
		ETranslate.addPath("guide", new Uri("TRANSLATE", "guide"));
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final int files = 3;
		// a text with arguments or a count comes from tr / trn: the code writes it again when the language changes
		final Label count = Label.create(ETranslate.trn("guide.files", files));
		ETranslate.onLanguageChange(count, (label, language) -> label.setText(ETranslate.trn("guide.files", files)));
		final Window window = Window.create(ETranslate.tr("guide.title")).size(400, 220).content(Column.of(
				Label.create("_T{guide.hello}"),             // a _T{key} marker follows the language by itself
				count,
				Button.create("_T{guide.quit}", () -> Ewol.getContext().exit(0)),
				Row.of(Button.create("English", () -> ETranslate.setLanguage("EN")),
						Button.create("Français", () -> ETranslate.setLanguage("FR"))).gap(8)
		).gap(8).padding(12));
		// the listener is held until its owner is collected: use the owner it is given (self), never capture the owner
		// or a widget that holds it (this would keep it alive); widgets inside it and plain values (files) may be captured
		ETranslate.onLanguageChange(window, (self, language) -> self.title(ETranslate.tr("guide.title")));
		return window;
	}
}
```

- **A plain text: the `_T{key}` marker.** A `Label` (a button's text included) and a tooltip translate the markers
  of their text, and a label translates them again at each change of language: the window follows by itself, laid
  out again. A marker takes no argument.
- **A text with arguments or a count: `tr` / `trn`.** `ETranslate.tr(key, args...)` (`{0}`, `{1}` are its
  arguments) and `trn(key, count)` (`key.one` / `key.other`) give a string, which the widget keeps: write it again in
  `ETranslate.onLanguageChange(widget, (w, language) -> w.setText(...))`, the owner given back to the listener
  (the owner is held weakly, the listener until the owner is collected: use the `w` it is given, never capture the
  owner itself nor a widget that holds it, such as its window, which would keep it alive; the widgets inside the owner
  and plain values are fine to capture). The
  title of a window is such a text.
- The language: `ETranslate.setLanguage("fr")` (live, from a menu; `"fr"`, `"FR"`, `"fr_FR"` all work), else
  `-Dewol.lang=fr`, else the one of the machine, else English; on Linux a running application also follows the
  language the user picks in the desktop (`~/.config/locale.conf`), unless it set its language, the property is set or
  `-Dewol.lang.follow=false`. `ETranslate.getLanguageLoaded()` (and `getLanguage()`)
  returns it upper-case: `"FR"`, compare with `"FR".equals(...)`. A key missing in a language comes from English. Details in [I18N.md](I18N.md).

### Sizes, numbers, times and lists

`org.atriasoft.etranslate.Formats` writes a value the way the language of the user writes it. Its words ("kB" or
"ko", "ago", "yesterday", "and") follow the language that is loaded, its numbers (the decimal mark, the grouping)
follow the locale of that language (`java.text`); every method has an overload with a `Locale`, which changes the
numbers and the list, never the words (only the current language is loaded).

<!-- example: Formatting.java -->
```java
import java.time.Duration;
import java.time.Instant;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.etranslate.Formats;
import org.atriasoft.etranslate.Formats.ByteUnits;
import org.atriasoft.etranslate.Formats.DurationStyle;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RelativeTimeLabel;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Window;

public final class Formatting {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label size = Label.create("").id("size");
		final Label count = Label.create("").id("count");
		final Label elapsed = Label.create("").id("elapsed");
		final Label items = Label.create("").id("items");
		// a label that tells "3 minutes ago" and keeps it right as time passes, and when the language changes
		final RelativeTimeLabel sent = new RelativeTimeLabel(Instant.now().minus(Duration.ofMinutes(3))).id("sent");
		final Runnable write = () -> {
			size.setText(Formats.bytes(1_500_000) + " / " + Formats.bytes(1_572_864, ByteUnits.BINARY));
			count.setText(Formats.number(1234567.891, 2) + " / " + Formats.percent(0.256));
			elapsed.setText(Formats.duration(Duration.ofMinutes(65)) + " / "
					+ Formats.duration(Duration.ofSeconds(7509), DurationStyle.CLOCK) + " / "
					+ Formats.duration(Duration.ofDays(3), DurationStyle.LONG));
			items.setText(Formats.list(List.of("red", "green", "blue")));
		};
		write.run();
		final Window window = Window.create("Formats").size(520, 260).content(Column.of(
				size, count, elapsed, items, sent,
				Row.of(Button.create("English", () -> ETranslate.setLanguage("EN")),
						Button.create("Français", () -> ETranslate.setLanguage("FR"))).gap(8)
		).gap(8).padding(12));
		// a text written by Formats is a string the widget keeps: write it again when the language changes
		ETranslate.onLanguageChange(window, (self, language) -> write.run());
		return window;
	}
}
```

- **Sizes**: `Formats.bytes(1_500_000)` is "1.5 MB" (French: "1,5 Mo"); `bytes(n, ByteUnits.BINARY)` counts by 1024
  ("1.5 MiB", "1,5 Mio"). One decimal under 10, none above; a value that rounds up to the next unit moves to it.
- **Numbers**: `number(x)` (two decimals at most), `number(x, decimals)`, `integer(n)`, `percent(ratio)` and
  `percent(ratio, decimals)`: "1,234,567.89", "1 234 567,89", "26%", "26 %". A value that rounds to zero has no sign.
- **Durations**: `duration(d)` gives the two main units ("1 h 05 min", "3 d"), `duration(d, DurationStyle.CLOCK)`
  "2:05:09" (the hours are not cut at 24), `DurationStyle.LONG` the words ("1 hour, 5 minutes"). The seconds are cut,
  not rounded; a negative duration has its sign.
- **Relative times**: `relative(instant)` is "just now" (under 45 seconds), "3 minutes ago", "2 hours ago", "yesterday",
  "in 2 days", "3 weeks ago", "5 months ago", "2 years ago". `relative(instant, now)` and `relative(instant, clock)`
  take the moment it is told from (a test gives a fixed one). The days are calendar days of the time zone (the
  system's, or the clock's): yesterday is the day before even 36 hours ago, and 22 hours ago on the same day is still
  hours; `relative(instant, now, locale, zone)` gives the zone.
- **Lists**: `list(items)` is "a, b, and c" ("a, b et c" in French), `list(items, ListKind.OR)` "a, b, or c".
- A text from `Formats` is a string the widget keeps: write it again when the language changes
  (`ETranslate.onLanguageChange`, as above). `RelativeTimeLabel` does it by itself, and tells the time again each
  second while it is shown.
- A language of the application brings its own words: the keys `ewol.format.*` of its file (they are listed in
  [I18N.md](I18N.md)); one missing comes from English.

## 16. Your own widget

A widget that draws itself extends `Widget`; one made of other widgets extends `CompoundWidget` and gives them with
`setPart(...)`.

<!-- example: CustomWidgets.java -->
```java
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.CompoundWidget;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyStatus;

public final class CustomWidgets {
	/** A widget that draws itself: a bar filled to its value; a click sets the value. */
	public static final class Gauge extends Widget {
		public static final WidgetEvent<Double> CHANGE = WidgetEvent.of(Gauge.class, "CHANGE");
		private final CompositingGC painter = new CompositingGC();
		private double value = 0.5;

		public Gauge() {
			setMaxClickCount(1);                        // each click is a pressSingle, a quick second one too
		}

		public double getValue() {
			return this.value;
		}

		public Gauge value(final double value) {
			this.value = Math.max(0, Math.min(1, value));
			requestRedraw();                            // a setter redraws and never emits
			return this;
		}

		public Gauge onChange(final Consumer<Double> listener) {
			subscribe(CHANGE, listener);
			return this;
		}

		@Override
		protected void measure() {
			super.measure();
			this.minSize = px(new Vector2f(120, 16));   // logical pixels to pixels of the screen
		}

		@Override
		protected void onRegenerateDisplay() {
			if (!consumeRedraw()) {                     // true after a change, a resize or a theme switch
				return;
			}
			final Vector2f size = getSize();            // pixels of the screen; (0, 0) is the bottom left corner
			this.painter.clear();
			this.painter.setPaintFillColor(ThemeManager.color("surfaceVariant", Color.GRAY));
			this.painter.addRectangle(Vector2f.ZERO, size);
			this.painter.setPaintFillColor(ThemeManager.color("primary", Color.BLUE));
			this.painter.addRectangle(Vector2f.ZERO, new Vector2f((float) (size.x() * this.value), size.y()));
			this.painter.flush();
		}

		@Override
		protected void onDraw() {
			this.painter.draw();
		}

		@Override
		protected boolean onEventInput(final EventInput event) {
			if (event.inputId() == 1 && event.status() == KeyStatus.pressSingle) {   // 1: the left button
				value(relativePosition(event.pos()).x() / getSize().x());
				emit(CHANGE, this.value);               // only the user's input emits
				return true;
			}
			return false;
		}
	}

	/** A widget built from widgets: a name, and a value the application sets. */
	public static final class Readout extends CompoundWidget {
		private final Label value = Label.create("");

		public Readout(final String name) {
			setPart(Row.of(Label.muted(name), Spacer.flex(), this.value).gap(8));
		}

		public Readout value(final String text) {
			this.value.setText(text);
			return this;
		}
	}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Readout readout = new Readout("Level").value("50 %");
		final Gauge gauge = new Gauge().onChange(level -> readout.value(Math.round(level * 100) + " %"));
		// stretch() comes from Widget and returns a Widget: call it last, where a Widget is enough
		return Window.create("Custom widgets").size(400, 160).content(
				Column.of(gauge.stretch(), readout.stretch()).gap(12).padding(12));
	}
}
```

- `measure()` sets `minSize` (and `maxSize`) in pixels of the screen: `px(...)` turns logical pixels into them.
- `onRegenerateDisplay()` builds what is drawn when `consumeRedraw()` says something changed (`requestRedraw()`
  asks for it); `onDraw()` draws it. The y axis goes up: (0, 0) is the bottom left corner of the widget.
- `onEventInput(event)` gets the mouse (`inputId()` 1 is the left button, `relativePosition(event.pos())` the
  point in the widget); `onEventEntry(event)` the keyboard while it has the focus (`setFocusable(true)`).
- An event is `WidgetEvent.of(MyWidget.class, "NAME")`; `emit(EVENT, value)` sends it, from the user's input only.
- The fluent methods it inherits (`grow`, `stretch`, `minSize`...) return `Widget`: call them last in a chain.

What `onEventInput(EventInput event)` receives (`event.status()` is a `KeyStatus`, `event.inputId()` the button):

| `inputId()` | `status()` | When |
|---|---|---|
| 0 | `enter`, `move`, `leave` | the pointer moves without a button: over the widget, or out of it |
| 1 (left), 2 (middle), 3 (right) | `down`, `move`, `up` | a button pressed, the pointer dragged, the button released |
| 1, 2, 3 | `pressSingle`, `pressDouble`... then `upAfter` | after `up`: a click, a double click (up to `getMaxClickCount()`; `setMaxClickCount(1)`: every click is a `pressSingle`) |
| 4, 5 | `down` | the wheel, up and down |
| any | `abort` | the pointer state is reset (a popup opens), another widget takes the press: forget a press under way, as for `leave` |

Return `true` to use the event (the widgets around it get it first: the outermost one can take it). Hover needs no
input code: the base widget follows the pointer over every widget, `isHovered()` tells it, and `getStyleState()`
holds `StyleState.HOVER` (not while disabled). `onHoverChange(boolean)` is told each change, once per move of the
pointer. To watch the input without taking it, override
`protected boolean systemEventInput(final InputSystem event)` (`event.event()` is the `EventInput`) and return
`super.systemEventInput(event)`.

A widget of its own takes the style named after its class (`Swatch` takes the style "Swatch") when the theme, or the
application with `ThemeManager.defineStyle`, has it; else the style of its ewol class (`Widget`, `Box`...). It reads
its keys in its states with `getStyle().color(key, getStyleState(), fallback)`, and declares them once with
`ThemeKeys.declare` (a theme that sets them is checked, not reported). A key read with nothing in the style gives the
fallback, logged once at debug level. The states are `int` flags: `getStyleState(boolean disabled)` adds its own with
`super.getStyleState(disabled) | StyleState.CHECKED`; [THEMES.md](THEMES.md) "Which style a widget takes" gives the
whole rule.

**Where the style of the widget goes.** The static block of the class only declares the keys (`ThemeKeys.declare`).
Their defaults go in one `ThemeManager.defineStyle("Swatch", ...)` run once at startup, before the window is shown (in
`main` or `onCreate`, as below), with palette colors (`@primary`, `mix(...)`) so that it follows every theme: that is
the advised place. A theme file of the application (`"styles": { "Swatch": { ... } }`) is for a theme that gives the
widget a look of its own; a key set by both comes from `defineStyle`, which is merged on top of the theme's style, so
a default left out of `defineStyle` can be set by the theme alone.

<!-- example: ThemedWidget.java -->
```java
import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeKeys;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;

public final class ThemedWidget {
	/** A square in a color of its style: lighter under the pointer, with no input code. */
	public static final class Swatch extends Widget {
		static {
			// a key of its own: a theme that sets it is not reported, and its value is checked as a color
			ThemeKeys.declare("Swatch", "swatch-color", ThemeKeys.Type.COLOR);
		}

		private final CompositingGC painter = new CompositingGC();

		public Color getSwatchColor() {
			// the style "Swatch" (named after the class), in the states of the widget: hover comes from the base widget
			return getStyle().color("swatch-color", getStyleState(), Color.GRAY);
		}

		@Override
		protected void measure() {
			super.measure();
			this.minSize = px(new Vector2f(48, 48));
		}

		@Override
		protected void onRegenerateDisplay() {
			if (!consumeRedraw()) {                     // hover, a theme switch: drawn again
				return;
			}
			this.painter.clear();
			this.painter.setPaintFillColor(getSwatchColor());
			this.painter.addRectangle(Vector2f.ZERO, getSize());
			this.painter.flush();
		}

		@Override
		protected void onDraw() {
			this.painter.draw();
		}
	}

	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		// the style of the class, in every theme (a theme file of the application may write it instead)
		ThemeManager.defineStyle("Swatch", StyleDefinition.create()
				.set("swatch-color", "@primary")
				.set(StyleState.HOVER, "swatch-color", "mix(@primary, @surface, 0.4)"));
		return Window.create("Swatch").size(240, 160).content(
				Column.of(new Swatch(), Label.create("Hover the square")).gap(12).padding(12));
	}
}
```

## 17. Testing without a screen

`HeadlessUi` shows a window without a display, under a plain `mvn test` (with JUnit), and drives it as the
user would. The loop an AI agent follows with it (write, test, read the layout, look once) and what to put in a
project for its agent are on the AI tab of the site: <https://atria-soft.github.io/ewol/ai.html>.

<!-- example: FormsTest.java -->
```java
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextField;
import org.junit.jupiter.api.Test;

class FormsTest {
	@Test
	void theNameIsRequired() {
		// built, shown at its size and laid out; it fails here if a widget gets no room or is cut
		final HeadlessUi ui = HeadlessUi.show(Forms::window);
		final TextField name = ui.findById(TextField.class, "name");  // its id(...) in Forms
		assertTrue(ui.button("Save").isDisabled());                   // nothing modified: nothing to save
		ui.click(ui.findAll(TextField.class).get(1)).type("alice@example.com");
		assertFalse(ui.button("Save").isDisabled());                  // modified: Save is enabled
		ui.click(ui.button("Save"));                                  // checks: the name is required
		assertTrue(name.isInvalid());
		ui.find(Label.class, label -> label.getDisplayedText().equals("Name: Required"));   // the summary
		ui.type("root").press("enter");                               // the focus went to the name; Enter submits
		ui.find(Label.class, label -> label.getText().equals("This name is taken"));
		ui.clear(name).type("Alice").press("enter");
		assertFalse(name.isInvalid());
		// the message is hidden once cleared: findAll gives the shown widgets only
		assertTrue(ui.findAll(Label.class, label -> label.getText().equals("This name is taken")).isEmpty());
		ui.find(Label.class, label -> label.getText().equals("Alice, France, by EMAIL"));
		assertTrue(ui.button("Save").isDisabled());                   // saved: the values are the start ones
	}
}
```

A list is driven like a user drives it: `select(item)` clicks the row (scrolled to first), `activate(item)` double
clicks it. A setter calls no listener (`list.setSelectedIndex(1)` does not run `onSelect`): in a test, act as the user.

<!-- example: ListsTest.java -->
```java
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.junit.jupiter.api.Test;

class ListsTest {
	@Test
	void aClickOnACityShowsItsCountry() {
		final HeadlessUi ui = HeadlessUi.show(Lists::window);
		final ListView<Lists.City> cities = ui.find(ListView.class);
		ui.select(cities, Lists.CITIES.get(2));                       // clicks the row of Berlin: onSelect runs
		ui.find(Label.class, label -> label.getText().equals("Berlin is in Germany"));
		ui.activate(cities, Lists.CITIES.get(0));                     // a double click on Paris: onActivate runs
		ui.find(Label.class, label -> label.getText().equals("Opened Paris"));
	}
}
```

A dialog is driven the same way: the pop-up on top is searched first. `findById` finds a widget by its `id(...)`,
`clear(field)` empties a text field as a user does (it selects all, as Ctrl+A, then presses Backspace: its
`onChange` listeners run, and one may refill the field), and `toasts()` gives the toasts shown (not the ones queued
behind them).

<!-- example: DialogsTest.java -->
```java
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.notification.Toast;
import org.junit.jupiter.api.Test;

class DialogsTest {
	@Test
	void theSettingsSaveTheServer() {
		final HeadlessUi ui = HeadlessUi.show(Dialogs::window);
		assertTrue(ui.toasts().isEmpty());
		ui.click(ui.button("Settings"));                              // the dialog opens on top
		final TextField server = ui.findById(TextField.class, "server");
		ui.clear(server).type("example.org");
		ui.click(ui.button("Save"));
		final List<Toast> toasts = ui.toasts();                       // the toasts shown now, the oldest first
		assertEquals(1, toasts.size());
		assertEquals("Saved", toasts.get(0).getTitle());
		assertEquals("example.org", toasts.get(0).getDescription());
	}
}
```

- `HeadlessUi.show(MyApp::window)` builds, shows and lays out the window, and fails when the layout cuts a widget
  (smaller than its content, out of its container or of the window), naming the line that built it. Its sizes are
  pixels of the screen; its last line gives the window and what its content needs in pixels and in logical pixels,
  with the UI scale (`The window is 180x120 px (120x80 logical) at UI scale 1.5; its content needs ...`), and the
  logical `Window.size` that would hold it. A test that builds widgets itself calls `HeadlessUi.start()` first.
- `hover(widget)` rests the pointer on a widget (`waitFor` lets the delay of its tooltip or popover pass).
- `pointerMove(point)`, `pointerDown(point)`, `pointerDrag(point)`, `pointerUp(point)` and `drag(from, to)` drive the pointer by
  pixels (`widget.getOrigin()` and `getSize()` give them), as the user does with a drag; `cursor()` reads the mouse
  cursor the window shows. `delayGaleGrab(boolean)` and `applyGaleGrab()` play the frame gale takes to apply the pointer
  grab of `grabCursor()` ([5](#the-grabbed-pointer-a-view-that-aims)), release included (gale keeps serving offsets until
  it takes it); by default both are applied at once. `galeGrabRequests()` lists what gale was asked (`true` grab,
  `false` release).
- `click(widget)`, `doubleClick(widget)` go through the hit-test: they fail on a hidden widget or one under a
  dialog. `type(text)` goes to the focused widget, `press("enter")`, `press("ctrl+s")` to the shortcuts and the
  focused widget. `selectMenuItem(text)` picks an item of the open menu. `clear(field)` empties a `TextField`
  (select all, Backspace) before a `type(text)`.
- The keys of `press` are those of a shortcut, in any case, joined by `+`: the modifiers `ctrl`, `shift`, `alt`,
  `meta`, then one key: a character (`s`, `1`), `enter` (`return`), `tab`, `escape` (`esc`), `space`, `backspace`,
  `delete` (`del`), `left`, `right`, `up`, `down`, `pageup`, `pagedown`, `home` (`start`), `end`, `insert`, `F1` to
  `F12`, e.g. `press("shift+tab")`, `press("ctrl+alt+delete")`; any other text throws and lists them
  ([9](#9-menus-and-shortcuts)).
- A button is enabled when `button.isDisabled()` is false: `assertFalse(ui.button("Save").isDisabled())`. It is true
  for a widget disabled by itself or by a container it is in (a click on it does nothing).
- After each click the pointer is reset, as when a pop-up opens: two clicks are never one double click, and the
  widget under the pointer gets `KeyStatus.abort`, never `leave`. A test of a hover calls `hover(widget)` after its
  clicks.
- `select(listView, item)`, `select(treeView, node)`, `select(select, value)` and `select(radioGroup, value)` choose
  as a click does (the `onSelect` or `onChange` listeners run); `activate(listView, item)` and
  `activate(treeView, node)` double click. An item that is not there throws, and names the items there are. Expand
  a node before choosing one under it.
- `find(Type.class)`, `find(Type.class, predicate)`, `findById(Type.class, id)`, `findAll(Type.class)`,
  `findAll(Type.class, predicate)`, `button(text)` look in the pop-up on top first, then the window (a shown tooltip
  or popover first of all); `getFocusedWidget()` is the focused widget. They see the shown widgets only: a hidden one
  is not found, so `findAll(...).isEmpty()` tells that a widget is not shown. A `Label.error(text)` (the message
  of `Form.error(field, text)` too) is shown while its text is not empty: `find(Label.class, l ->
  l.getText().equals(text))` finds it, and once it is cleared `findAll` with the same predicate is empty
  (`label.isVisible()` says the same on a label the test holds).
- `toasts()` gives the toasts shown now, the oldest first (`getTitle()`, `getDescription()`); a toast leaves after
  its duration (`waitFor`).
  A text with a marker (`_T{key}`) is found by what the user reads, `label.getDisplayedText()`, as well as by `getText()`.
- The eyedropper of a `ColorPicker` picks from a screen a test does not have: `supportScreenPick(true)` (after `show`,
  before the popup opens) plays a platform that can pick, `isScreenPickPending()` tells that the eyedropper waits, and
  `pickScreenColor(color)`, `cancelScreenPick()` and `failScreenPick(message)` answer it.
- Each action runs a frame (the tasks of `Ewol.runLater`, the timers, the layout); `waitUntil(condition, timeout)`
  waits for the result of another thread (`waitUntil(condition, timeout, "the contacts are loaded")` names it when it
  fails), `waitFor(duration)` lets time pass.
- A window, the theme, the UI scale and the language are shared by the whole process: tests run one after the other
  (JUnit's default; do not turn on parallel execution for UI tests), and the second `HeadlessUi.show` replaces the
  window of the first, whose driver is then stale. `HeadlessUi.reset()` in an `@AfterEach` gives back the default
  theme, scale 1 and the detected language to a test that changed them; `Uri.setApplication` is set again where it
  is needed.

It needs JUnit Jupiter and a surefire 3 in the `pom.xml` of the application (the `junit-jupiter-api` of ewol's own
tests; surefire finds the engine itself):

```xml
<dependency>
	<groupId>org.junit.jupiter</groupId>
	<artifactId>junit-jupiter-api</artifactId>
	<version>6.1.0-M1</version>
	<scope>test</scope>
</dependency>
<!-- and in the build: org.apache.maven.plugins:maven-surefire-plugin 3.2.5 or later -->
```

To look at an interactive state (a dialog, an open menu, a toast), a test checks what it holds: `ui.find(Dialog.class)`,
`ui.find(Menu.class)`, `ui.toasts()`. `HeadlessUi` draws nothing, so it has no
`screenshot`: a picture needs a real window. Run the application under a virtual screen (`xvfb-run`), drive it with
`xdotool` (a click, a key), and capture the screen with `import -window root state.png` (ImageMagick); or, from the
code, ask gale for the frame with `FrameCapture.request(image -> ...)`, as `tools/author-render.sh` does.

### Checking a layout in text

`ui.dump()` gives the layout of the window shown as text, to check a page without a screenshot, and `ui.dumpProblems()`
only the widgets that have a flag, each with its path:

<!-- example: LayoutCheckTest.java -->
```java
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.junit.jupiter.api.Test;

class LayoutCheckTest {
	@Test
	void theSettingsWindowHasNoProblemOfLayout() {
		final HeadlessUi ui = HeadlessUi.show(Dialogs::window);
		// one line per widget: Class#name x,y wxh min wxh "text" .style [state] FLAGS
		assertTrue(ui.dump().contains("\"Settings\""));
		// only the widgets with a flag, each with its path, then "N widgets, M problems"
		final String problems = ui.dumpProblems();
		assertTrue(problems.endsWith(", 0 problems"), problems);
	}
}
```

One line per widget shown, indented by its depth: `Class#name  x,y wxh  min wxh  "text"  .styleClass [state]  FLAGS`.
The numbers are integers in logical pixels (the screen's pixels divided by the UI scale), `y` grows upward as the
layout does; `min wxh` is the least size the widget needs; the text is cut at 40 characters; a hidden widget is not
listed, its parent says `(N hidden)`. The last line is `N widgets, M problems`. `LayoutDump.of(widget, problemsOnly,
maxDepth)` does the same for any widget, with a deepest level to list; a fourth argument lists the flags to leave out.
The text read is the one the labels display now (a language set since the last frame shows after it).

| Flag | The widget... |
|------|---------------|
| `CUT` | is smaller than its least size on an axis (a pixel of rounding is no cut) |
| `OUT(x,y,wxh)` | sticks out of its container (given) by more than 1 pixel; the content of a scroll view or a list is not checked on the axes they scroll, nor the children of a container that stacks them |
| `OVERLAP(Class#name)` | overlaps a sibling shown before it (one report per pair, on the later one), except in a container meant to stack its children (`Stack`, the layers of a window) |
| `TEXT(w>w)` | has a text, as measured, wider than itself (a widget capped by a maximum size: a smaller one is `CUT`) |
| `CONTRAST(ratio)` | has a text color under 4.5:1 (3:1 for a large text: 18 points, or 14 points in bold) against the background below it, where both are known from the style (a disabled widget, a gradient or shadowed text, a background image are not judged) |
| `FOCUS-HIDDEN` | has the keyboard focus and is hidden, or out of the window |

`HeadlessUi.show` fails on `CUT` and `OUT` only, naming the path (`Window > Column > Row`) and the line that built the
widget; the other flags are for the eye: an overlap or a pale text can be wanted, so they stop nothing.
`HeadlessUi.showUnchecked(window)` shows a window without that failure, to dump a layout that is cut. For the
Showcase, `ewol/tools/showcase-dump.sh --page=form --theme=dark --lang=fr [--size=1280x900] [--problems]` dumps a page
without a window, and `--all` goes over every page in every theme and language and prints the problems. Both exit with
1 when problems are left, 0 when none, 2 for a wrong option (usage on stderr); `--ignore=CONTRAST,OVERLAP` leaves
those kinds out of the dump, the count and the exit code. `showcase.sh --dump=FILE` writes the dump of the real window
after its first layout and at each Ctrl+Shift+D.

A container of an application that layers its children (a HUD, an overlay) overrides `protected boolean
childrenStack()` to return true: no `OVERLAP` between its children, no `OUT` for them. One that scrolls its content
overrides `scrollsHorizontally()` / `scrollsVertically()`: no `OUT` for its content on that axis.

## 18. Pitfalls

- A widget built before `Ewol.run` (in `main`, in a static field) throws: build the interface in the lambda of
  `Ewol.run`, or after `HeadlessUi.start()` in a test.
- A widget changed from another thread: hand the change over with `Ewol.runLater`.
- A widget missing or squeezed on the screen: it was given no room. Nothing propagates up: the container on the way
  needs `grow()` or `stretch()` too. `-ea` names it; `HeadlessUi.show` fails on it.
- `onChange(...)` adds a listener at each call; keep the `Subscription` of `subscribe(...)` to remove one.
- A setter emits nothing: after `field.setText(...)`, call what your `onChange` would have called if you need it.
- In a chain on your own widget, an inherited fluent method returns `Widget`: call it last.
- `Ewol.every` keeps its action (and what it captures) alive until `unsubscribe()`: a widget uses `widget.every`.
- Custom drawing: the y axis goes up, and sizes in `measure()` are pixels of the screen (`px(...)`).

## 19. Not there yet

What ewol does not have, so that nobody looks for it:

- **Dragging out to other programs.** A drag stays in the window: files and text come in from other programs
  (`DropTarget.accept(DragPayload.FILES)`), nothing goes out to them.
- **Submenus.** A menu holds items, separators and shortcuts, not another menu.
- **Context menu.** No `contextMenu(...)` on a widget: build a `Menu` and open it where the pointer is,
  `Menu.create()....anchorAt(position).show()`, from the input of your own widget ([16](#16-your-own-widget)).
- **Clipboard of the system.** Ctrl+C, Ctrl+X and Ctrl+V of a `TextField` and a `TextArea` go through gale's
  clipboard: the one of the system under the SDL window (a text copied in another program pastes here and the other
  way round; nothing pastes when the system holds no text), the last text copied in the process under another window.
  The middle button of a `TextField` pastes the primary selection at the cursor. No call copies or pastes a text from
  the code.
- **Undo.** No input has one: Ctrl+Z and Ctrl+Y are caught and do nothing (they never reach the Undo of a menu).
- **Preferences.** Nothing stores the size of the window, the theme or the language between two runs: the application
  keeps them itself (a file, `java.util.prefs`) and sets them at the start ([12](#12-themes-and-styles),
  [15](#15-translations)).
- **Choice of the font.** The size of a text is set (`fontSize`), its weight and slant by markup
  ([13](#13-text)); the family comes from the theme.
- **Full screen.** gale has `setFullScreen`, ewol does not wrap it: no call of `EwolContext`, so no example here.

More: the widget-by-widget API in [REFERENCE.md](REFERENCE.md), the theme in [THEMES.md](THEMES.md), the
translations in [I18N.md](I18N.md). `tools/showcase.sh` opens a window with a page per family of widgets. Its
**Gallery** page (`--page=gallery`) shows every public widget live beside the code that builds it, in a searchable list
by family: the code shown is read from `samples/src/main/sample/atriasoft/ewol/gallery/`, between the
`// gallery:begin NAME` and `// gallery:end` markers, so it is the code that runs. To add an entry, write a method of
the family class there, with its markers, and a line in `entries()`. The same list makes the showcase site
(`tools/site-capture.sh`): a picture of each entry in the two themes (light and dark), and a GIF for the entries that have a scenario.
To give an entry a scenario, add `.scenario(GalleryX::nameScenario)` to its line in `entries()` and write the steps as
a method `private static void nameScenario(final GalleryDriver user)`, with the gestures of a user (`user.click(user.button("File"))`,
`user.type("Ada")`, `user.press("enter")`, `user.drag(widget, 70, 0)`, `user.pause(Duration.ofMillis(400))`; a widget is found
by `find(Type.class)`, `findById` or `button(text)`). `GalleryTest` plays every scenario on `HeadlessUi`: a scenario
that cannot find its widget fails. `.canvas(width, height)` gives an entry a picture of another size than 560 x 320.
