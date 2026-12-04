package test.atriasoft.ewol;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
import java.util.stream.Stream;

import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.SingleContainer;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The rules of the public surface (doc/API_CONVENTIONS.md, "Public surface: the precise rules (lot 7)"), checked on
 * the compiled classes of ewol: the internals of a widget are no public method, the old names of the rename table
 * are gone, and a public widget class is final unless it is made to be extended (the list below: a new open class
 * is a decision, written here and in the doc).
 */
class PublicSurfaceTest {
	/** What the framework calls on a widget: protected (author surface) or package-private, never public. */
	private static final Set<String> INTERNALS = Set.of("measure", "onLayout", "setSize", "setOrigin", "setOffset",
			"layoutInSlot", "systemDraw", "systemRegenerateDisplay", "systemEventInput", "systemEventEntry", "consumeRedraw",
			"setFocus", "onEventShortCut", "onEventClipboard", "setParent", "removeParent", "requestDestroyFromChild",
			"drawWidgetTree", "grabEvents", "unGrabEvents", "sysDraw", "addPopup", "removePopup", "onDispose");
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
			"setInitImage", "updateDisplayLabel", "popUpWidgetPush", "popUpWidgetPop");
	/** The widget classes made to be extended by an application: the bases and the containers. */
	private static final Set<String> BASES = Set.of("Widget", "SingleContainer", "MultiContainer", "Box", "LinearLayout",
			"Row", "Column", "Stack", "Grid", "ScrollView", "ScrollableWidget", "AbstractCellList", "FileList", "Window",
			"Popup", "Dialog", "TextField", "Select");
	/** The leaves an application may extend (a label of its own, an icon, a slider drawn otherwise). */
	private static final Set<String> LEAVES = Set.of("Label", "Icon", "Image", "SvgLabel", "Slider", "ProgressBar",
			"Spacer");
	/**
	 * Compounds still open because tests of ewol reach their parts through a subclass (lot 8 can test them through
	 * the user's input and close them).
	 */
	private static final Set<String> PROBED = Set.of("NumberField", "ListView", "TreeView", "ColorPicker", "SelectPopup");

	private static final List<Class<?>> CLASSES = new ArrayList<>();

	@BeforeAll
	static void loadTheClasses() throws URISyntaxException {
		final Path root = Path.of(Widget.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		final Path ewol = root.resolve("org/atriasoft/ewol");
		try (Stream<Path> files = Files.walk(ewol)) {
			for (final Path file : files.filter(p -> p.toString().endsWith(".class")).toList()) {
				final String name = root.relativize(file).toString().replace('/', '.').replace(".class", "");
				final Class<?> type = Class.forName(name, false, Widget.class.getClassLoader());
				if (Modifier.isPublic(type.getModifiers())) {
					CLASSES.add(type);
				}
			}
		} catch (final IOException ex) {
			throw new UncheckedIOException(ex);
		} catch (final ClassNotFoundException ex) {
			throw new IllegalStateException(ex);
		}
		assertTrue(CLASSES.size() > 100, "the classes of ewol are found: " + CLASSES.size());
	}

	@Test
	void theInternalsOfAWidgetAreNoPublicMethod() {
		final Set<String> found = new TreeSet<>();
		for (final Class<?> type : CLASSES) {
			if (!Widget.class.isAssignableFrom(type)) {
				continue;
			}
			for (final Method method : type.getMethods()) {
				if (INTERNALS.contains(method.getName())) {
					found.add(method.getDeclaringClass().getSimpleName() + "." + method.getName());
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
				if ((Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers)) && OLD_NAMES.contains(method.getName())) {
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
			if (!Widget.class.isAssignableFrom(type) || Modifier.isFinal(modifiers) || Modifier.isAbstract(modifiers)
					|| type.getEnclosingClass() != null) {
				continue;
			}
			final String name = type.getSimpleName();
			if (!BASES.contains(name) && !LEAVES.contains(name) && !PROBED.contains(name)) {
				open.add(type.getName());
			}
		}
		assertEquals(Set.of(), open, "open widget classes: make them final, or add them to a list here and in the doc");
	}

	@Test
	void theChildrenOfTheContainersAreReachedThroughTheirMethods() throws NoSuchFieldException {
		for (final Class<?> type : List.of(SingleContainer.class, MultiContainer.class)) {
			final Field field = type.getDeclaredField("subWidget");
			final int modifiers = field.getModifiers();
			assertTrue(!Modifier.isPublic(modifiers) && !Modifier.isProtected(modifiers),
					type.getSimpleName() + ".subWidget is package-private: getContent() / getChildren()");
		}
	}
}
