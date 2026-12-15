package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.widget.Accordion;
import org.atriasoft.ewol.widget.Badge;
import org.atriasoft.ewol.widget.Breadcrumb;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Pagination;
import org.atriasoft.ewol.widget.Stepper;
import org.atriasoft.ewol.widget.Carousel;
import org.atriasoft.ewol.widget.Table;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.CheckMark;
import org.atriasoft.ewol.widget.Chip;
import org.atriasoft.ewol.widget.code.CodeBlock;
import org.atriasoft.ewol.widget.SkeletonLoader;
import org.atriasoft.ewol.widget.Skeleton;
import org.atriasoft.ewol.widget.PinInput;
import org.atriasoft.ewol.widget.Calendar;
import org.atriasoft.ewol.widget.DateInput;
import org.atriasoft.ewol.widget.DatePicker;
import org.atriasoft.ewol.widget.InputGroup;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.AvatarGroup;
import org.atriasoft.ewol.widget.Avatar;
import org.atriasoft.ewol.widget.AngleSlider;
import org.atriasoft.ewol.widget.RadialItem;
import org.atriasoft.ewol.widget.RadialMenu;
import org.atriasoft.ewol.widget.ProgressCircle;
import org.atriasoft.ewol.widget.Timer;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Drawer;
import org.atriasoft.ewol.widget.Sidebar;
import org.atriasoft.ewol.widget.SidebarGroup;
import org.atriasoft.ewol.widget.SidebarItem;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.KeyField;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.MultiSelect;
import org.atriasoft.ewol.widget.TagsInput;
import org.atriasoft.ewol.widget.Timeline;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.RadioMark;
import org.atriasoft.ewol.widget.Rating;
import org.atriasoft.ewol.widget.chart.Chart;
import org.atriasoft.ewol.widget.chart.Sunburst;
import org.atriasoft.ewol.widget.command.CommandPalette;
import org.atriasoft.ewol.widget.console.Console;
import org.atriasoft.ewol.widget.property.PropertyGrid;
import org.atriasoft.ewol.widget.map.MapView;
import org.atriasoft.ewol.widget.media.ImageCropper;
import org.atriasoft.ewol.widget.media.SignaturePad;
import org.atriasoft.ewol.widget.qr.QrCode;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.Spinner;
import org.atriasoft.ewol.widget.FileUpload;
import org.atriasoft.ewol.widget.FloatingPanel;
import org.atriasoft.ewol.widget.Resizable;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.SvgLabel;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.SwitchMark;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.TestEvents;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeColumnAction;
import org.atriasoft.ewol.widget.TreeNode;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.MultiSelectList;
import org.atriasoft.ewol.widget.meta.MultiSelectPopup;
import org.atriasoft.ewol.widget.meta.SelectList;
import org.atriasoft.ewol.widget.meta.SelectPopup;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorField;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorPlane;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorPreview;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorStrip;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorSwatches;
import org.atriasoft.ewol.widget.meta.colorpicker.HsvColor;
import org.atriasoft.ewol.widget.meta.filechooser.FileEntry;
import org.atriasoft.ewol.widget.meta.filechooser.FileList;
import org.atriasoft.ewol.widget.meta.filechooser.PathBar;
import org.atriasoft.ewol.widget.meta.filechooser.Place;
import org.atriasoft.ewol.widget.meta.filechooser.PlacesList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * A listener given to an {@code onX(...)} lives as long as its widget, with nothing to keep. Exhaustive: for every
 * event constant of every widget class, the {@code onX} method exists, returns its widget, and its listener is still
 * there after a garbage collection and runs once per emission. A widget class that declares an event has to be in the
 * list of this test. The widget does not keep itself alive through a listener that captures it, and a destroyed widget
 * lets its listeners go.
 */
class FluentListenerTest {

	/** The extra methods that listen to an event, besides the {@code on} + the name of the constant. */
	private static final Map<String, String> EXTRA_METHODS = Map.of("FileChooser.CONFIRM", "onConfirmAll");

	/** A listener given to an event of a widget, and the calls it got. */
	private record Probe(String name, Widget widget, WidgetEvent<?> event, Object value, AtomicInteger calls) {}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/**
	 * Run the garbage collector until a weakly reachable object is collected: whatever a widget would hold only weakly
	 * is cleared by the same collection.
	 */
	private static void collectGarbage() {
		collectGarbageUntilCleared(new WeakReference<>(new Object()));
	}

	private static void collectGarbageUntilCleared(final WeakReference<?> reference) {
		for (int iii = 0; iii < 50 && reference.get() != null; iii++) {
			System.gc();
			// allocations push a collection even when System.gc() is only a hint
			final List<byte[]> pressure = new ArrayList<>();
			for (int jjj = 0; jjj < 64; jjj++) {
				pressure.add(new byte[64 * 1024]);
			}
			assertEquals(64, pressure.size());
		}
		System.gc();
	}

	/** One instance of each widget class that declares events (Widget's own FOCUS and BLUR come with each). */
	private static List<Widget> widgets() {
		final List<Widget> widgets = new ArrayList<>();
		widgets.add(Button.create("b"));
		widgets.add(new CheckBox("c"));
		widgets.add(CheckMark.create());
		widgets.add(RadioMark.create());
		widgets.add(RadioButton.create("r"));
		widgets.add(RadioGroup.<String>vertical());
		widgets.add(Label.create("l"));
		widgets.add(Icon.create("add"));
		widgets.add(Image.create());
		widgets.add(SvgLabel.create("l"));
		widgets.add(TextField.create());
		widgets.add(TextArea.create());
		widgets.add(NumberField.create());
		widgets.add(Slider.create());
		widgets.add(Switch.create("s"));
		widgets.add(SwitchMark.create());
		widgets.add(KeyField.create());
		widgets.add(Spinner.create("s"));
		widgets.add(Badge.create("1"));
		widgets.add(Chip.create("c"));
		widgets.add(new Drawer());
		widgets.add(new Sidebar());
		widgets.add(SidebarGroup.create("g"));
		widgets.add(SidebarItem.create("home", "h"));
		widgets.add(CodeBlock.create());
		widgets.add(Rating.create());
		widgets.add(Chart.create());
		widgets.add(Sunburst.create());
		widgets.add(AngleSlider.create());
		widgets.add(RadialMenu.create(RadialItem.of("a"), RadialItem.of("b")));
		widgets.add(ProgressCircle.create());
		widgets.add(Timer.stopwatch());
		widgets.add(ImageCropper.create());
		widgets.add(SignaturePad.create());
		widgets.add(QrCode.create("QR"));
		widgets.add(new MapView());
		widgets.add(CommandPalette.create());
		widgets.add(Console.create());
		widgets.add(PropertyGrid.create());
		widgets.add(Form.create());
		widgets.add(Avatar.of("Ada Lovelace"));
		widgets.add(AvatarGroup.of(Avatar.of("Ada Lovelace")));
		widgets.add(ButtonGroup.single("a", "b"));
		widgets.add(InputGroup.of(TextField.create()));
		widgets.add(PinInput.create());
		widgets.add(Calendar.create());
		widgets.add(DatePicker.create());
		widgets.add(DateInput.create());
		widgets.add(Skeleton.lines(2));
		widgets.add(SkeletonLoader.of(Skeleton.lines(1)));
		widgets.add(Select.<String>create());
		widgets.add(MultiSelect.<String>create());
		widgets.add(TagsInput.create());
		widgets.add(SplitPane.create());
		widgets.add(Resizable.create());
		widgets.add(FileUpload.create());
		widgets.add(FloatingPanel.create());
		widgets.add(Section.create("s"));
		widgets.add(TabView.create());
		widgets.add(Carousel.create());
		widgets.add(Accordion.create());
		widgets.add(Breadcrumb.create());
		widgets.add(Pagination.create());
		widgets.add(Stepper.create());
		widgets.add(Timeline.create());
		widgets.add(ColorPicker.create());
		widgets.add(ColorPickerDialog.create());
		widgets.add(TreeView.<String>create());
		widgets.add(ListView.<String>create());
		widgets.add(Table.<String>create());
		widgets.add(MenuItem.create("m"));
		widgets.add(Menu.create());
		widgets.add(Dialog.create());
		widgets.add(Dialog.prompt("title", "label"));
		widgets.add(FileChooser.create());
		widgets.add(Popover.create());
		widgets.add(SelectPopup.create(List.of("a", "b"), 0));
		widgets.add(new SelectList());
		widgets.add(MultiSelectPopup.create());
		widgets.add(new MultiSelectList());
		widgets.add(ColorPlane.create());
		widgets.add(ColorStrip.hue());
		widgets.add(new ColorField());
		widgets.add(ColorPreview.create());
		widgets.add(ColorSwatches.colors(4));
		widgets.add(new PlacesList());
		widgets.add(new FileList());
		widgets.add(new PathBar());
		return widgets;
	}

	/** Every {@code public static final WidgetEvent} of a class and of the classes above it. */
	private static List<Field> eventsOf(final Class<?> type) {
		final List<Field> fields = new ArrayList<>();
		for (Class<?> up = type; up != null; up = up.getSuperclass()) {
			fields.addAll(declaredEvents(up));
		}
		return fields;
	}

	private static List<Field> declaredEvents(final Class<?> type) {
		final List<Field> fields = new ArrayList<>();
		for (final Field field : type.getDeclaredFields()) {
			final int modifiers = field.getModifiers();
			if (Modifier.isPublic(modifiers) && Modifier.isStatic(modifiers) && Modifier.isFinal(modifiers)
					&& field.getType() == WidgetEvent.class) {
				fields.add(field);
			}
		}
		return fields;
	}

	/** The name of the method that listens to an event: INDEX_CHANGE gives onIndexChange. */
	private static String methodNameOf(final String constant) {
		final StringBuilder name = new StringBuilder("on");
		for (final String part : constant.split("_")) {
			name.append(part.substring(0, 1).toUpperCase(Locale.ROOT)).append(part.substring(1).toLowerCase(Locale.ROOT));
		}
		return name.toString();
	}

	/** The class of the value of an event ({@code WidgetEvent<List<Path>>} gives the type {@code List<Path>}). */
	private static Type valueTypeOf(final Field field) {
		return ((ParameterizedType) field.getGenericType()).getActualTypeArguments()[0];
	}

	private static Class<?> rawOf(final Type type) {
		if (type instanceof final Class<?> raw) {
			return raw;
		}
		return (Class<?>) ((ParameterizedType) type).getRawType();
	}

	/** A value of a type of event, null for a type this test cannot build (the listener is called with null). */
	private static Object sampleOf(final Type type) {
		final Class<?> raw = rawOf(type);
		if (raw == Boolean.class) {
			return Boolean.TRUE;
		}
		if (raw == Integer.class) {
			return 3;
		}
		if (raw == Double.class) {
			return 2.5;
		}
		if (raw == Float.class) {
			return 0.25f;
		}
		if (raw == String.class) {
			return "x";
		}
		if (raw == Color.class) {
			return Color.RED;
		}
		if (raw == HsvColor.class) {
			return HsvColor.fromColor(Color.RED);
		}
		if (raw == Path.class) {
			return Path.of("a");
		}
		if (raw == List.class) {
			return List.of(Path.of("a"));
		}
		if (raw == TreeNode.class) {
			return new TreeNode<>("n", "n");
		}
		if (raw == TreeColumnAction.class) {
			return new TreeColumnAction<>(new TreeNode<>("n", "n"), 0);
		}
		if (raw == FileEntry.class) {
			return FileEntry.of(Path.of("a"), false, 1, 1);
		}
		if (raw == Place.class) {
			return new Place("p", "home", Path.of("a"), Place.Section.PLACES);
		}
		if (raw == ListView.Move.class) {
			return new ListView.Move("x", null, 0, 1, false);
		}
		if (raw == TreeView.Move.class) {
			return new TreeView.Move(new TreeNode<>("n", "n"), null, 0, null, 1);
		}
		return null;
	}

	/** The method {@code name} of a widget, public with one parameter (a bridge method is the last choice). */
	/**
	 * The public method {@code name(listener)} of a widget for an event: among its overloads, the one whose listener
	 * takes the value of the event (a Runnable for a Void event, a Consumer or an IntConsumer else): Dialog's
	 * onConfirm(Runnable) is not the onConfirm(Consumer) of ColorPickerDialog.CONFIRM.
	 */
	private static Method listenerMethod(final Widget widget, final String name, final Type valueType) {
		Method found = null;
		int best = Integer.MIN_VALUE;
		for (final Method method : widget.getClass().getMethods()) {
			if (!method.getName().equals(name) || method.getParameterCount() != 1) {
				continue;
			}
			final Class<?> parameter = method.getParameterTypes()[0];
			int score = method.isBridge() ? -1 : 0;
			if (valueType == Void.class ? parameter == Runnable.class
					: parameter == Consumer.class || parameter == IntConsumer.class) {
				score += 2;
			}
			if (score > best) {
				best = score;
				found = method;
			}
		}
		return found;
	}

	/** A listener for a parameter type of an {@code onX} method, which counts its calls. */
	private static Object listenerOf(final Class<?> parameter, final AtomicInteger calls) {
		if (parameter == Runnable.class) {
			return (Runnable) calls::incrementAndGet;
		}
		if (parameter == Consumer.class) {
			return (Consumer<Object>) value -> calls.incrementAndGet();
		}
		if (parameter == IntConsumer.class) {
			return (IntConsumer) value -> calls.incrementAndGet();
		}
		return null;
	}

	@SuppressWarnings("unchecked")
	private static void emit(final Probe probe) {
		if (probe.value() == null && valueTypeOfEvent(probe) == Void.class) {
			TestEvents.emit(probe.widget(), (WidgetEvent<Void>) probe.event());
		} else {
			TestEvents.emit(probe.widget(), (WidgetEvent<Object>) probe.event(), probe.value());
		}
	}

	private static Class<?> valueTypeOfEvent(final Probe probe) {
		for (final Field field : eventsOf(probe.widget().getClass())) {
			try {
				if (field.get(null) == probe.event()) {
					return rawOf(valueTypeOf(field));
				}
			} catch (final IllegalAccessException error) {
				throw new IllegalStateException(error);
			}
		}
		return null;
	}

	@Test
	void everyEventOfEveryWidgetHasAListenerThatLivesWithItsWidget() throws ReflectiveOperationException {
		final List<String> failures = new ArrayList<>();
		final List<Probe> probes = new ArrayList<>();
		for (final Widget widget : widgets()) {
			final String who = widget.getClass().getSimpleName();
			for (final Field field : eventsOf(widget.getClass())) {
				final WidgetEvent<?> event = (WidgetEvent<?>) field.get(null);
				final Type valueType = valueTypeOf(field);
				final Object value = valueType == Void.class ? null : sampleOf(valueType);
				final List<String> names = new ArrayList<>();
				names.add(methodNameOf(field.getName()));
				final String extra = EXTRA_METHODS.get(field.getDeclaringClass().getSimpleName() + "." + field.getName());
				if (extra != null) {
					names.add(extra);
				}
				for (final String name : names) {
					final Method method = listenerMethod(widget, name, valueType);
					if (method == null) {
						failures.add(who + " has no public " + name + "(listener) for " + event);
						continue;
					}
					final AtomicInteger calls = new AtomicInteger();
					final Object listener = listenerOf(method.getParameterTypes()[0], calls);
					if (listener == null) {
						failures.add(who + "." + name + " takes a " + method.getParameterTypes()[0].getSimpleName()
								+ ": expected a Runnable, a Consumer or an IntConsumer");
						continue;
					}
					final Object returned = method.invoke(widget, listener);
					if (returned != widget) {
						failures.add(who + "." + name + " does not return the widget itself");
					}
					probes.add(new Probe(who + "." + name, widget, event, value, calls));
				}
			}
		}
		collectGarbage();
		// an event with two listener methods (onValidate and onValidateAll) is emitted once
		final List<String> emitted = new ArrayList<>();
		for (final Probe probe : probes) {
			final String key = System.identityHashCode(probe.widget()) + " " + probe.event();
			if (!emitted.contains(key)) {
				emitted.add(key);
				emit(probe);
			}
		}
		for (final Probe probe : probes) {
			if (probe.calls().get() != 1) {
				failures.add(probe.name() + " got " + probe.calls().get() + " calls instead of 1 after the garbage collection"
						+ " (event " + probe.event() + ")");
			}
		}
		assertEquals(List.of(), failures, "the listeners of the events:\n" + String.join("\n", failures));
	}

	/** The classes of the main tree (a directory with Maven), in the package of ewol. */
	private static List<Class<?>> mainClasses() throws IOException, URISyntaxException {
		final Path root = Path.of(Widget.class.getProtectionDomain().getCodeSource().getLocation().toURI());
		assumeTrue(Files.isDirectory(root), "the classes of ewol are in a jar: nothing to walk");
		final List<Class<?>> classes = new ArrayList<>();
		try (Stream<Path> files = Files.walk(root.resolve("org/atriasoft/ewol"))) {
			final List<Path> found = files.filter(path -> path.toString().endsWith(".class")).collect(Collectors.toList());
			for (final Path file : found) {
				final String name = root.relativize(file).toString().replace('/', '.');
				try {
					classes.add(Class.forName(name.substring(0, name.length() - ".class".length()), false,
							Widget.class.getClassLoader()));
				} catch (final LinkageError | ClassNotFoundException error) {
					throw new IllegalStateException("cannot load " + name, error);
				}
			}
		}
		return classes;
	}

	@Test
	void everyWidgetClassThatDeclaresEventsIsInTheList() throws IOException, URISyntaxException {
		final List<Widget> widgets = widgets();
		final List<String> missing = new ArrayList<>();
		int declaring = 0;
		for (final Class<?> type : mainClasses()) {
			if (declaredEvents(type).isEmpty()) {
				continue;
			}
			declaring++;
			if (widgets.stream().noneMatch(type::isInstance)) {
				missing.add(type.getName());
			}
		}
		assertEquals(List.of(), missing,
				"a widget class with events has to be in widgets() of this test (add one instance):\n" + String.join("\n", missing));
		assertEquals(true, declaring > 30, "the walk found the widget classes: " + declaring);
	}

	private static WeakReference<Button> buttonListeningToItself() {
		final Button button = Button.create("b");
		button.onClick(() -> button.setStyleName("Button.flat"));
		return new WeakReference<>(button);
	}

	@Test
	void aListenerCapturingItsWidgetDoesNotKeepTheWidget() {
		final WeakReference<Button> button = buttonListeningToItself();
		collectGarbageUntilCleared(button);
		assertNull(button.get(), "the button is kept alive by its own listener");
	}

	private static WeakReference<Object> listenWithPayload(final Dialog dialog, final AtomicInteger calls) {
		final Object payload = new Object();
		dialog.onClose(result -> calls.addAndGet(payload.hashCode() == 0 ? 2 : 1));
		return new WeakReference<>(payload);
	}

	@Test
	void aDestroyedWidgetLetsItsListenersGo() {
		final Dialog dialog = Dialog.create();
		final AtomicInteger calls = new AtomicInteger();
		final WeakReference<Object> payload = listenWithPayload(dialog, calls);
		collectGarbage();
		assertNotNull(payload.get(), "the listener of a live widget was collected");
		// closed, a dialog can be shown again: it keeps its listener
		dialog.show(EwolTestContext.window());
		dialog.cancel();
		assertEquals(1, calls.get());
		collectGarbage();
		assertNotNull(payload.get(), "a closed dialog lost its listener");
		// destroyed, the dialog, still referenced here, holds its listener no more
		dialog.dispose();
		collectGarbageUntilCleared(payload);
		assertNull(payload.get(), "a destroyed dialog still holds its listener");
	}
}
