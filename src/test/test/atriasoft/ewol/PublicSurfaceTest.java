package test.atriasoft.ewol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.CompoundWidget;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.SingleContainer;
import org.atriasoft.ewol.widget.Table;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The rules of the public surface (doc/API_CONVENTIONS.md, "Public surface: the precise rules (lot 7)"), checked on
 * the compiled classes of ewol: the internals of a widget are no public method, the old names of the rename table
 * are gone, and a public widget class is final unless it is made to be extended (the list below: a new open class
 * is a decision, written here and in the doc).
 */
class PublicSurfaceTest {
	/**
	 * What the framework calls on a widget, by name: protected (the author surface) or package-private, never public.
	 * The patterns below catch the families ({@code system*}, the {@code on*} hooks); this list holds the rest.
	 */
	private static final Set<String> INTERNALS = Set.of("getWidgetAtPos", "getWidgetAtPosForInspection", "getTooltipOwner",
			"isInside", "ringRadius", "getFrameBounds", "treeChildren", "focusAfterLayerClosed", "measure", "onLayout", "setSize", "setOrigin", "setOffset",
			"layoutInSlot", "consumeRedraw", "setFocus", "setParent", "removeParent", "requestDestroyFromChild",
			"drawWidgetTree", "grabEvents", "unGrabEvents", "sysDraw", "addPopup", "removePopup", "regenerateDisplay");
	/** The methods the framework calls to deliver an event or a frame: {@code systemDraw}, {@code systemEventInput}... */
	private static final Pattern SYSTEM = Pattern.compile("system[A-Z].*");
	/**
	 * The hooks a widget author overrides ({@code onDraw}, {@code onRegenerateDisplay}, {@code onEventInput},
	 * {@code onGetFocus}...): an {@code on*} method that registers no listener (see {@link #isListener(Method)}).
	 */
	private static final Pattern HOOK = Pattern.compile("on[A-Z].*");
	/** The accessors and the events of before lot 2 and lot 4: {@code setPropertyX}, {@code signalX}. */
	private static final Pattern OLD_PATTERN = Pattern.compile("(set|get|is)Property[A-Z].*|signal[A-Z].*");
	/**
	 * The old names of the rename table: no public or protected method of a widget, an object or the context keeps
	 * one (a text of compositing still has its calculateSize: the size of a text).
	 */
	private static final Set<String> OLD_NAMES = Set.of("keepFocus", "keepFocusFromKeyboard", "rmFocus", "markToRedraw",
			"markToRedrawTree", "requestUpdateSize", "needRedraw", "calculateMinMaxSize", "calculateMinMaxSizeChild",
			"calculateMinMaxSizeWidget", "getCalculateMinSize", "getCalculateMaxSize", "onChangeSize", "setMouseLimit",
			"getMouseLimit", "getWindows", "getChildWidgets", "calculateSize", "autoDestroy", "isDestroyed",
			"getSubObjectNamed", "getObjectNamed", "getStatusResource", "setStatusResource", "setSubWidget", "getSubWidget",
			"subWidgetAdd", "subWidgetAddBack", "subWidgetAddEnd", "subWidgetAddStart", "subWidgetAddFront",
			"subWidgetRemove", "subWidgetUnLink", "subWidgetRemoveAll", "subWidgetRemoveAllDelayed", "subWidgetReplace",
			"getSubWidgets", "setSubWidgets", "setFirstWidget", "setSecondWidget", "getFirstWidget", "getSecondWidget",
			"setInitImage", "updateDisplayLabel", "popUpWidgetPush", "popUpWidgetPop", "popUpCount", "isPopUp",
			"getNotification", "getNotificationManager", "setContentWidget", "child", "pushPopup", "setWindows",
			"expand", "fill", "gravity", "hide", "canFocus", "minSizePixel", "setNoMinSize", "setNoMaxSize",
			"keepConnection", "shortCutAdd", "shortCutClean", "shortCutRemove");
	/** The widget classes made to be extended by an application: the bases and the containers. */
	private static final Set<String> BASES = qualified("Widget", "SingleContainer", "MultiContainer", "Box", "LinearLayout",
			"Row", "Column", "Stack", "Grid", "ScrollView", "ScrollableWidget", "AbstractCellList", "Window",
			"Popup", "Dialog", "TextField", "Select");
	/** The widget classes made to be extended that are out of the package of the widgets. */
	private static final Set<String> BASES_ELSEWHERE = Set.of("org.atriasoft.ewol.widget.meta.filechooser.FileList");
	/** The leaves an application may extend (a label of its own, an icon, a slider drawn otherwise). */
	private static final Set<String> LEAVES = qualified("Label", "Icon", "Image", "SvgLabel", "Slider", "ProgressBar",
			"Spacer");
	/**
	 * The protected fields of the widget classes: the state an author reads and writes in {@code measure()} and
	 * {@code onLayout()} ({@code minSize}, {@code maxSize}, {@code size}, {@code origin}, {@code offset}), the scroll
	 * of a scrollable widget. Any other field of a widget is private or package-private: a subclass changes the state
	 * through the setters, which redraw and lay out (a field written by hand compiles and shows nothing).
	 */
	private static final Set<String> AUTHOR_FIELDS = Set.of("Widget.minSize", "Widget.maxSize", "Widget.size",
			"Widget.origin", "Widget.offset", "ScrollableWidget.scrollOrigin", "ScrollableWidget.maxSize");

	private static Set<String> qualified(final String... names) {
		final Set<String> out = new TreeSet<>();
		for (final String name : names) {
			out.add("org.atriasoft.ewol.widget." + name);
		}
		return out;
	}

	/** Every class of ewol, public or not (the compound widgets, whatever their nested parts). */
	private static final List<Class<?>> ALL = new ArrayList<>();
	/** The public classes of ewol. */
	private static final List<Class<?>> CLASSES = new ArrayList<>();
	/** The classes a subclass of another package reaches: the public ones and the protected nested ones. */
	private static final List<Class<?>> REACHABLE = new ArrayList<>();

	@BeforeAll
	static void loadTheClasses() throws URISyntaxException {
		final Path root = Path.of(Widget.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		final Path ewol = root.resolve("org/atriasoft/ewol");
		try (Stream<Path> files = Files.walk(ewol)) {
			for (final Path file : files.filter(p -> p.toString().endsWith(".class")).toList()) {
				final String name = root.relativize(file).toString().replace('/', '.').replace(".class", "");
				final Class<?> type = Class.forName(name, false, Widget.class.getClassLoader());
				ALL.add(type);
				if (Modifier.isPublic(type.getModifiers())) {
					CLASSES.add(type);
				}
				if (Modifier.isPublic(type.getModifiers()) || Modifier.isProtected(type.getModifiers())) {
					REACHABLE.add(type);
				}
			}
		} catch (final IOException ex) {
			throw new UncheckedIOException(ex);
		} catch (final ClassNotFoundException ex) {
			throw new IllegalStateException(ex);
		}
		assertTrue(CLASSES.size() > 100, "the classes of ewol are found: " + CLASSES.size());
	}

	/**
	 * Whether an {@code on*} method registers a listener ({@code onClick(Runnable)}, {@code onChange(Consumer)}): it
	 * takes a listener (an interface) and returns the widget for the chain. A hook takes an event or nothing.
	 * @param method the method
	 * @return true for a listener registration
	 */
	private static boolean isListener(final Method method) {
		if (method.getReturnType() == void.class || method.getReturnType() == boolean.class) {
			return false;
		}
		for (final Class<?> parameter : method.getParameterTypes()) {
			if (parameter.isInterface()) {
				return true;
			}
		}
		return false;
	}

	@Test
	void theInternalsOfAWidgetAreNoPublicMethod() {
		final Set<String> found = new TreeSet<>();
		for (final Class<?> type : CLASSES) {
			if (!Widget.class.isAssignableFrom(type)) {
				continue;
			}
			for (final Method method : type.getMethods()) {
				final String name = method.getName();
				if (INTERNALS.contains(name) || SYSTEM.matcher(name).matches()
						|| HOOK.matcher(name).matches() && !isListener(method)) {
					found.add(method.getDeclaringClass().getSimpleName() + "." + name);
				}
			}
		}
		assertEquals(Set.of(), found, "internals left public");
	}

	@Test
	void theOldNamesAreGone() {
		final Set<String> found = new TreeSet<>();
		for (final Class<?> type : CLASSES) {
			if (!EwolObject.class.isAssignableFrom(type) && !type.getPackageName().equals("org.atriasoft.ewol.context")) {
				continue;
			}
			for (final Method method : type.getDeclaredMethods()) {
				final int modifiers = method.getModifiers();
				if ((Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers))
						&& (OLD_NAMES.contains(method.getName()) || OLD_PATTERN.matcher(method.getName()).matches())) {
					found.add(type.getSimpleName() + "." + method.getName());
				}
				// destroy() of a widget is dispose() (the context keeps its own lifecycle)
				if (Widget.class.isAssignableFrom(type) && method.getName().equals("destroy") && Modifier.isPublic(modifiers)) {
					found.add(type.getSimpleName() + ".destroy");
				}
			}
		}
		assertEquals(Set.of(), found, "old names of the rename table");
	}

	@Test
	void aPublicWidgetClassIsFinalUnlessMadeToBeExtended() {
		final Set<String> open = new TreeSet<>();
		for (final Class<?> type : CLASSES) {
			final int modifiers = type.getModifiers();
			if (!Widget.class.isAssignableFrom(type) || Modifier.isFinal(modifiers) || Modifier.isAbstract(modifiers)) {
				continue;
			}
			// by the qualified name, nested classes too: a public nested widget class is a public class like the others
			if (!BASES.contains(type.getName()) && !LEAVES.contains(type.getName())
					&& !BASES_ELSEWHERE.contains(type.getName())) {
				open.add(type.getName());
			}
		}
		assertEquals(Set.of(), open, "open widget classes: make them final, or add them to a list here and in the doc");
	}

	@Test
	void theFieldsOfAWidgetAreNoSurfaceButTheAuthorState() {
		final Set<String> found = new TreeSet<>();
		for (final Class<?> type : REACHABLE) {
			final Class<?> outer = type.getEnclosingClass() == null ? type : type.getEnclosingClass();
			if (!EwolObject.class.isAssignableFrom(outer)) {
				continue;
			}
			for (final Field field : type.getDeclaredFields()) {
				final int modifiers = field.getModifiers();
				final String name = type.getSimpleName() + "." + field.getName();
				if (field.isSynthetic() || !Modifier.isPublic(modifiers) && !Modifier.isProtected(modifiers)) {
					continue;
				}
				if (field.getName().startsWith("signal")) {
					found.add(name + " (an event: a WidgetEvent constant and onX)");
				} else if (Modifier.isStatic(modifiers)) {
					if (!Modifier.isFinal(modifiers)) {
						found.add(name + " (static, not final)");
					}
				} else if (Modifier.isPublic(modifiers)) {
					found.add(name + " (public)");
				} else if (!AUTHOR_FIELDS.contains(name)) {
					found.add(name + " (protected)");
				}
			}
		}
		assertEquals(Set.of(), found, "fields of the widget classes: private or package-private, or in AUTHOR_FIELDS and the doc");
	}

	@Test
	void theBridgeTakesItsImplementationFromTheWidgetsAlone() throws ClassNotFoundException {
		// a call of the internal bridge from outside, before the widgets are loaded or after, is refused...
		final IllegalStateException refused = assertThrows(IllegalStateException.class, () -> WidgetInternals.register(null));
		assertTrue(refused.getMessage().contains("not an API"), refused.getMessage());
		// ...and leaves the loading of the widgets working
		assertEquals(Widget.class, Class.forName(Widget.class.getName(), true, Widget.class.getClassLoader()));
	}

	@Test
	void theChildrenOfTheContainersAreReachedThroughTheirMethods() throws NoSuchFieldException {
		for (final Class<?> type : List.of(CompoundWidget.class, MultiContainer.class, Window.class)) {
			final Field field = type.getDeclaredField("subWidget");
			final int modifiers = field.getModifiers();
			assertTrue(!Modifier.isPublic(modifiers) && !Modifier.isProtected(modifiers),
					type.getSimpleName() + ".subWidget is package-private: getContent() / getChildren()");
		}
	}

	@Test
	void theStateOfAWindowIsReachedThroughItsMethods() throws NoSuchFieldException {
		// writing the title field would not change the title of the system window: setTitle / getTitle
		for (final String name : List.of("propertyTitle", "popUpWidgetList", "subWidget")) {
			assertTrue(Modifier.isPrivate(Window.class.getDeclaredField(name).getModifiers()), "Window." + name + " is private");
		}
	}

	/**
	 * The public methods that give a widget (or a list of them) out of another one, each a decision: the application's
	 * own widgets (its content, its children, the field of a form), the controls a widget exposes on purpose
	 * ({@code getIndicator}, {@code getSelectedRadio}) and the managers still public (doc/API_CONVENTIONS.md). Not the
	 * parts of a compound widget: nothing here gives one.
	 */
	private static final Set<String> WIDGET_GIVERS = Set.of("AvatarGroup.getMoreAvatar", "ButtonGroup.getButton", "Calendar.getDayWidget", "Calendar.getMonthWidget",
			"Calendar.getYearWidget", "DateInput.getSegmentWidget", "InputGroup.getParts",
			"SkeletonLoader.getContent", "SkeletonLoader.getPlaceholder", "Box.getChildren", "Box.getContent", "Table.getChildren","ColorPickerDialog.getContent",
			"CompoundWidget.getChildren", "Dialog.getContent", "Drawer.getContent", "FloatingPanel.getContent", "Drawer.getPanel", "Drawer.hamburger", "Sidebar.findItem", "Sidebar.getContent", "Sidebar.getFooter", "Sidebar.getHeader", "Sidebar.trigger", "SidebarItem.getRow", "Dialog.getFooterWidgets", "Dialog.getPrimaryButton",
			"FileChooser.getContent", "Form.getField", "Form.getValues", "Form.summary", "Grid.getAt", "Grid.getChildren", "Grid.removeAt",
			"Menu.getHighlightedItem", "MultiContainer.getChildren", "Popover.getContent", "PromptDialog.getContent", "PromptDialog.getField",
			"RadioButton.getContent", "RadioButton.getIndicator", "RadioGroup.getSelectedRadio", "SingleContainer.getChildren",
			"SingleContainer.getContent", "SplitPane.getChildren", "SplitPane.getFirst", "SplitPane.getSecond",
			"StatusBar.getWidget", "TabView.getAfterTabs", "TabView.getBarEnd", "Toolbar.getItemWidget", "Widget.getChildren", "Widget.getWidgetManager", "Widget.getWindow", "Window.getChildren", "Window.getContent",
			"Window.getWidgetInspector");

	@Test
	void theWidgetsAMethodGivesAreTheApplicationsOwn() {
		final Set<String> found = new TreeSet<>();
		for (final Class<?> type : CLASSES) {
			if (!Widget.class.isAssignableFrom(type)) {
				continue;
			}
			for (final Method method : type.getDeclaredMethods()) {
				if (!Modifier.isPublic(method.getModifiers()) || Modifier.isStatic(method.getModifiers()) || method.isSynthetic()
						|| method.getReturnType() == type) {
					continue;
				}
				if (Widget.class.isAssignableFrom(method.getReturnType()) || method.getGenericReturnType().getTypeName().contains("Widget")) {
					found.add(type.getSimpleName() + "." + method.getName());
				}
			}
		}
		assertEquals(new TreeSet<>(WIDGET_GIVERS), found, "a method that gives a widget: a decision, written in WIDGET_GIVERS and the doc");
	}

	@Test
	void nothingOfEwolUsesTheCharts() throws IOException {
		// the charts are a leaf: they use ewol, nothing of ewol uses them (they could leave for a module of their own)
		final Path root = Path.of("src/main/org/atriasoft/ewol");
		final Path charts = root.resolve("widget/chart");
		final List<String> users = new ArrayList<>();
		try (Stream<Path> files = Files.walk(root)) {
			for (final Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
				if (!file.startsWith(charts) && Files.readString(file).contains("org.atriasoft.ewol.widget.chart")) {
					users.add(root.relativize(file).toString());
				}
			}
		}
		assertEquals(List.of(), users, "only org.atriasoft.ewol.widget.chart itself names the charts");
	}

	@Test
	void nothingOfEwolUsesTheMedia() throws IOException {
		// the image cropper and the signature pad are leaves: they use ewol, nothing of ewol uses them
		final Path root = Path.of("src/main/org/atriasoft/ewol");
		final Path media = root.resolve("widget/media");
		final List<String> users = new ArrayList<>();
		try (Stream<Path> files = Files.walk(root)) {
			for (final Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
				if (!file.startsWith(media) && Files.readString(file).contains("org.atriasoft.ewol.widget.media")) {
					users.add(root.relativize(file).toString());
				}
			}
		}
		assertEquals(List.of(), users, "only org.atriasoft.ewol.widget.media itself names the media widgets");
	}

	@Test
	void nothingOfEwolUsesTheQrCodes() throws IOException {
		// the QR code widget and its encoder are a leaf: they use ewol, nothing of ewol uses them
		final Path root = Path.of("src/main/org/atriasoft/ewol");
		final Path qr = root.resolve("widget/qr");
		final List<String> users = new ArrayList<>();
		try (Stream<Path> files = Files.walk(root)) {
			for (final Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
				if (!file.startsWith(qr) && Files.readString(file).contains("org.atriasoft.ewol.widget.qr")) {
					users.add(root.relativize(file).toString());
				}
			}
		}
		assertEquals(List.of(), users, "only org.atriasoft.ewol.widget.qr itself names the QR codes");
	}

	@Test
	void nothingOfEwolUsesTheMap() throws IOException {
		// the map view is a leaf: it uses ewol, nothing of ewol uses it
		final Path root = Path.of("src/main/org/atriasoft/ewol");
		final Path map = root.resolve("widget/map");
		final List<String> users = new ArrayList<>();
		try (Stream<Path> files = Files.walk(root)) {
			for (final Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
				if (!file.startsWith(map) && Files.readString(file).contains("org.atriasoft.ewol.widget.map")) {
					users.add(root.relativize(file).toString());
				}
			}
		}
		assertEquals(List.of(), users, "only org.atriasoft.ewol.widget.map itself names the map widgets");
	}

	@Test
	void nothingOfEwolUsesTheCommandPalette() throws IOException {
		// the command palette is a leaf: it uses ewol, nothing of ewol uses it
		final Path root = Path.of("src/main/org/atriasoft/ewol");
		final Path command = root.resolve("widget/command");
		final List<String> users = new ArrayList<>();
		try (Stream<Path> files = Files.walk(root)) {
			for (final Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
				if (!file.startsWith(command) && Files.readString(file).contains("org.atriasoft.ewol.widget.command")) {
					users.add(root.relativize(file).toString());
				}
			}
		}
		assertEquals(List.of(), users, "only org.atriasoft.ewol.widget.command itself names the command palette");
	}

	@Test
	void nothingOfEwolUsesTheConsole() throws IOException {
		// the console is a leaf: it uses ewol, nothing of ewol uses it
		final Path root = Path.of("src/main/org/atriasoft/ewol");
		final Path console = root.resolve("widget/console");
		final List<String> users = new ArrayList<>();
		try (Stream<Path> files = Files.walk(root)) {
			for (final Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
				if (!file.startsWith(console) && Files.readString(file).contains("org.atriasoft.ewol.widget.console")) {
					users.add(root.relativize(file).toString());
				}
			}
		}
		assertEquals(List.of(), users, "only org.atriasoft.ewol.widget.console itself names the console");
	}

	@Test
	void aCompoundWidgetGivesNoPartThroughGetChildren()throws ClassNotFoundException {
		// only the widgets that hold the application's content (a single container, a box) give children; any other
		// compound widget keeps getChildren() of CompoundWidget (nothing), and its parts stay its own
		for (final Class<?> type : ALL) {
			if (!CompoundWidget.class.isAssignableFrom(type) || SingleContainer.class.isAssignableFrom(type)
					|| Box.class.isAssignableFrom(type) || Table.class.isAssignableFrom(type)) {
				// a Table gives the editor of the cell being edited (a widget the application chose), never its rows
				continue;
			}
			try {
				assertEquals(CompoundWidget.class, type.getMethod("getChildren").getDeclaringClass(),
						type.getName() + " gives its parts through getChildren()");
			} catch (final NoSuchMethodException ex) {
				throw new IllegalStateException(ex);
			}
		}
	}
}
