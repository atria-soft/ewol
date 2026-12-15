package guide;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.fail;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.GenericArrayType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.lang.reflect.TypeVariable;
import java.lang.reflect.WildcardType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.object.EwolObject;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeKeys;
import org.atriasoft.ewol.widget.AbstractBox;
import org.atriasoft.ewol.widget.Accordion;
import org.atriasoft.ewol.widget.Badge;
import org.atriasoft.ewol.widget.Breadcrumb;
import org.atriasoft.ewol.widget.Pagination;
import org.atriasoft.ewol.widget.Stepper;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Carousel;
import org.atriasoft.ewol.widget.chart.Chart;
import org.atriasoft.ewol.widget.chart.Sunburst;
import org.atriasoft.ewol.widget.command.CommandPalette;
import org.atriasoft.ewol.widget.console.Console;
import org.atriasoft.ewol.widget.map.MapView;
import org.atriasoft.ewol.widget.media.ImageCropper;
import org.atriasoft.ewol.widget.media.SignaturePad;
import org.atriasoft.ewol.widget.qr.QrCode;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Chip;
import org.atriasoft.ewol.widget.code.CodeBlock;
import org.atriasoft.ewol.widget.MultiSelect;
import org.atriasoft.ewol.widget.TagsInput;
import org.atriasoft.ewol.widget.Timeline;
import org.atriasoft.ewol.widget.ColorPicker;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Drawer;
import org.atriasoft.ewol.widget.Sidebar;
import org.atriasoft.ewol.widget.SidebarGroup;
import org.atriasoft.ewol.widget.SidebarItem;
import org.atriasoft.ewol.widget.Form;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.Image;
import org.atriasoft.ewol.widget.KeyField;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.MultiContainer;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.PromptDialog;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.RadioGroup;
import org.atriasoft.ewol.widget.Rating;
import org.atriasoft.ewol.widget.FileUpload;
import org.atriasoft.ewol.widget.FloatingPanel;
import org.atriasoft.ewol.widget.Resizable;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Section;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.SingleContainer;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Spinner;
import org.atriasoft.ewol.widget.SkeletonLoader;
import org.atriasoft.ewol.widget.Skeleton;
import org.atriasoft.ewol.widget.PinInput;
import org.atriasoft.ewol.widget.Calendar;
import org.atriasoft.ewol.widget.DateField;
import org.atriasoft.ewol.widget.DateInput;
import org.atriasoft.ewol.widget.DatePicker;
import org.atriasoft.ewol.widget.InputGroup;
import org.atriasoft.ewol.widget.ButtonGroup;
import org.atriasoft.ewol.widget.AvatarGroup;
import org.atriasoft.ewol.widget.Avatar;
import org.atriasoft.ewol.widget.AngleSlider;
import org.atriasoft.ewol.widget.RadialMenu;
import org.atriasoft.ewol.widget.ProgressCircle;
import org.atriasoft.ewol.widget.RelativeTimeLabel;
import org.atriasoft.ewol.widget.Timer;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.SvgLabel;
import org.atriasoft.ewol.widget.Switch;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.StatusBar;
import org.atriasoft.ewol.widget.Table;
import org.atriasoft.ewol.widget.Toolbar;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuBar;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.menu.MenuSeparator;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.PopoverTrigger;
import org.atriasoft.ewol.widget.notification.Toast;
import org.junit.jupiter.api.Test;

/**
 * The reference of the widgets ({@code doc/REFERENCE.md}) is generated from the compiled classes: how each widget is
 * built, its value, its events and its own properties. This test fails when the file and the code differ, or when a
 * public widget class is in neither list below; {@code -Dewol.guide.update=true} writes the file again.
 */
class ReferenceTest {
	/** Methods that return their widget for chaining but are no property: they act. */
	private static final Set<String> SELF_RETURNING_ACTIONS = Set.of("show", "close");
	private static final Path REFERENCE = Path.of("doc/REFERENCE.md");
	/** The keys of the styles, generated from {@link ThemeKeys}. */
	private static final Path THEME_KEYS = Path.of("doc/THEME_KEYS.md");
	private static final Path ICONS = Path.of("src/resources/resources/ewol/theme/icon");
	/** What every widget, every box, every layout and every single-child container has: described once. */
	private static final List<Class<?>> BASES = List.of(Widget.class, AbstractBox.class, SingleContainer.class,
			MultiContainer.class, LinearLayout.class);
	/** The widgets of the guide, in its order. */
	private static final List<Class<?>> WIDGETS = List.of(Window.class, Row.class, Column.class, Grid.class,
			Stack.class, Box.class, ScrollView.class, SplitPane.class, Resizable.class, Section.class, TabView.class, Carousel.class, Accordion.class, Breadcrumb.class, Pagination.class, Stepper.class, Drawer.class,
			Sidebar.class, SidebarGroup.class, SidebarItem.class,
			Spacer.class, Label.class,
			Button.class, TextField.class, TextArea.class, NumberField.class, CheckBox.class, Switch.class, RadioButton.class,
			RadioGroup.class, Slider.class, KeyField.class, ProgressBar.class, ProgressCircle.class, Spinner.class, AngleSlider.class, RadialMenu.class, Timer.class, RelativeTimeLabel.class, Badge.class, Chip.class, CodeBlock.class, Rating.class, Avatar.class, AvatarGroup.class, ButtonGroup.class, InputGroup.class, PinInput.class, Calendar.class, DateField.class, DatePicker.class, DateInput.class, Skeleton.class, SkeletonLoader.class, Chart.class, Sunburst.class, ImageCropper.class, MapView.class, CommandPalette.class, Console.class, SignaturePad.class, QrCode.class, ColorPicker.class, Select.class, MultiSelect.class, TagsInput.class, Timeline.class, Form.class, ListView.class,
			TreeView.class, Table.class, Toolbar.class, StatusBar.class, Icon.class, Image.class, SvgLabel.class, Popup.class, Dialog.class, PromptDialog.class,
			ColorPickerDialog.class, FileChooser.class, Menu.class, MenuBar.class, MenuItem.class, MenuSeparator.class,
			Popover.class, PopoverTrigger.class, Toast.class, FileUpload.class, FloatingPanel.class);
	/** The public widget classes that are no widget of an application: the bases above, and parts of others. */
	private static final List<String> NOT_LISTED = List.of("Widget", "AbstractBox", "SingleContainer",
			"MultiContainer", "LinearLayout", "CompoundWidget", "ScrollableWidget", "AbstractCellList", "CheckMark",
			"RadioMark", "SwitchMark", "SelectList", "SelectPopup", "MultiSelectList", "MultiSelectPopup", "ShortcutBadge");
	/**
	 * Public methods that are no part of the API of an application: the framework (the inspector, the input, the style
	 * lookup, the layout) calls them, they are still public (doc/API_CONVENTIONS.md): {@code Class.method}, any overload.
	 */
	private static final Set<String> INTERNAL = Set.of("Widget.getWidgetManager",
			"Widget.getStyleState", "Widget.setZoom", "Widget.getZoom", "AbstractBox.getBorderAggregation",
			"AbstractBox.getBorderInsideAggregation");
	/** A method that a widget has from a class that is no widget of the reference, and an application calls on it. */
	private static final List<String> FROM_OBJECT = List.of("dispose", "getId");
	/** The value of a widget: the first of these getters it has. */
	private static final List<String> VALUE_GETTERS = List.of("getValue", "getSelectedItem", "getSelectedNode",
			"isChecked", "getProgress", "getText", "getSplitPosition");

	@Test
	void theReferenceIsTheCode() throws IOException {
		final String generated = generate();
		if (Boolean.getBoolean("ewol.guide.update")) {
			Files.writeString(REFERENCE, generated, StandardCharsets.UTF_8);
			return;
		}
		final String current = Files.exists(REFERENCE) ? Files.readString(REFERENCE, StandardCharsets.UTF_8) : "";
		assertEquals(generated, current, "doc/REFERENCE.md is not the code any more: -Dewol.guide.update=true writes it");
	}

	@Test
	void theThemeKeysAreTheCode() throws IOException {
		final String generated = ThemeKeys.markdown(Theme.builtin(Theme.LIGHT));
		if (Boolean.getBoolean("ewol.guide.update")) {
			Files.writeString(THEME_KEYS, generated, StandardCharsets.UTF_8);
			return;
		}
		final String current = Files.exists(THEME_KEYS) ? Files.readString(THEME_KEYS, StandardCharsets.UTF_8) : "";
		assertEquals(generated, current, "doc/THEME_KEYS.md is not the code any more: -Dewol.guide.update=true writes it");
	}

	@Test
	void everyPublicWidgetIsInTheReferenceOrNamedAsAPart() throws IOException {
		final List<String> missing = new ArrayList<>();
		for (final String pkg : List.of("widget", "widget/chart", "widget/code", "widget/command", "widget/console", "widget/map", "widget/menu", "widget/media", "widget/meta", "widget/qr")) {
			try (Stream<Path> files = Files.list(Path.of("target/classes/org/atriasoft/ewol/" + pkg))) {
				for (final Path file : files.toList()) {
					final String name = file.getFileName().toString();
					if (!name.endsWith(".class") || name.contains("$")) {
						continue;
					}
					final String className = "org.atriasoft.ewol." + pkg.replace('/', '.') + "."
							+ name.substring(0, name.length() - 6);
					final Class<?> type;
					try {
						type = Class.forName(className, false, getClass().getClassLoader());
					} catch (final ClassNotFoundException ex) {
						throw new IllegalStateException(ex);
					}
					if (Modifier.isPublic(type.getModifiers()) && Widget.class.isAssignableFrom(type)
							&& !WIDGETS.contains(type) && !NOT_LISTED.contains(type.getSimpleName())) {
						missing.add(type.getName());
					}
				}
			}
		}
		if (!missing.isEmpty()) {
			fail("public widgets in neither ReferenceTest.WIDGETS nor NOT_LISTED: " + missing);
		}
	}

	private static String generate() throws IOException {
		final StringBuilder out = new StringBuilder();
		out.append("# ewol widget reference\n\n");
		out.append("Generated from the code by `ReferenceTest` (`src/test/guide`): do not edit, run the test with\n");
		out.append("`-Dewol.guide.update=true`.\n");
		out.append("Generated by `guide` (GuideExamplesTest/ReferenceTest with -Dewol.guide.update=true): ");
		out.append("on a conflict take either side and regenerate.\nHow to use them: doc/GUIDE.md. Every size is a `float` in logical pixels.\n");
		out.append("A widget has the properties of its bases too (below, then its `extends`). What the framework calls\n");
		out.append("(the managers, the style lookup) is public but no API of an application: not listed.\n\n");
		out.append("## Bases\n\n");
		for (final Class<?> base : BASES) {
			section(out, base);
		}
		out.append("## Widgets\n\n");
		for (final Class<?> widget : WIDGETS) {
			section(out, widget);
		}
		out.append("## Icons of the theme\n\n");
		out.append("`Icon.create(name)`, `Button.icon(name, action)`, `Menu.item(text, icon, ...)`, `Section.icon(name)`:\n\n");
		final TreeSet<String> icons = new TreeSet<>(Comparator.comparing((final String text) -> text.toLowerCase(Locale.ROOT))
				.thenComparing(Comparator.naturalOrder()));
		try (Stream<Path> files = Files.list(ICONS)) {
			files.map(file -> file.getFileName().toString()).filter(name -> name.endsWith(".svg"))
					.forEach(name -> icons.add(name.substring(0, name.length() - 4)));
		}
		out.append(icons.stream().map(name -> "`" + name + "`").collect(Collectors.joining(", "))).append("\n");
		return out.toString();
	}

	private static void section(final StringBuilder out, final Class<?> type) {
		out.append("### ").append(type.getSimpleName()).append("\n\n");
		out.append("`").append(type.getName()).append("`");
		if (Modifier.isAbstract(type.getModifiers())) {
			out.append(", abstract");
		} else if (Modifier.isFinal(type.getModifiers())) {
			out.append(", final");
		}
		if (type.getSuperclass() != null && type.getSuperclass() != Object.class) {
			out.append(", extends `").append(type.getSuperclass().getSimpleName()).append("`");
		}
		out.append("\n\n");
		final List<String> build = new ArrayList<>();
		for (final Constructor<?> constructor : type.getConstructors()) {
			build.add("`new " + type.getSimpleName() + "(" + parameters(constructor.getGenericParameterTypes(),
					constructor.isVarArgs()) + ")`");
		}
		final List<String> events = new ArrayList<>();
		final List<String> properties = new ArrayList<>();
		final List<String> reads = new ArrayList<>();
		final List<String> actions = new ArrayList<>();
		final List<Method> methods = new ArrayList<>(Arrays.asList(type.getDeclaredMethods()));
		if (type == Widget.class) {
			for (final String name : FROM_OBJECT) {
				try {
					methods.add(EwolObject.class.getDeclaredMethod(name));
				} catch (final NoSuchMethodException ex) {
					throw new IllegalStateException(ex);
				}
			}
		}
		methods.sort(Comparator.comparing(Method::getName).thenComparing(method -> parameters(method.getGenericParameterTypes(),
				method.isVarArgs())));
		for (final Method method : methods) {
			if (!Modifier.isPublic(method.getModifiers()) || method.isSynthetic() || method.isBridge()
					|| INTERNAL.contains(type.getSimpleName() + "." + method.getName())) {
				continue;
			}
			final String signature = method.getName() + "(" + parameters(method.getGenericParameterTypes(),
					method.isVarArgs()) + ")";
			if (Modifier.isStatic(method.getModifiers())) {
				if (type.isAssignableFrom(method.getReturnType())) {
					build.add("`" + type.getSimpleName() + "." + signature + "`");
				}
				continue;
			}
			if (method.getDeclaringClass() == type && inheritedFromAbove(type, method)) {
				continue;
			}
			final String name = method.getName();
			if (name.length() > 2 && name.startsWith("on") && Character.isUpperCase(name.charAt(2))) {
				final String constant = constantOf(type, name.substring(2));
				events.add("`" + signature + "`" + (constant == null ? "" : " (`" + constant + "`)"));
			} else if (method.getParameterCount() == 0 && (name.startsWith("get") || name.startsWith("is"))
					&& method.getReturnType() != void.class) {
				reads.add("`" + signature + "`: `" + typeName(method.getGenericReturnType()) + "`");
			} else if (type.isAssignableFrom(method.getReturnType()) && !name.startsWith("set")
					&& !SELF_RETURNING_ACTIONS.contains(name)) {
				properties.add("`" + signature + "`");
			} else if (name.startsWith("set") && method.getParameterCount() > 0 && !hasFluent(type, method)) {
				properties.add("`" + signature + "`");
			} else if (!name.startsWith("set")) {
				actions.add("`" + signature + "`" + (method.getReturnType() == void.class ? ""
						: ": `" + typeName(method.getGenericReturnType()) + "`"));
			}
		}
		final List<String> rows = new ArrayList<>();
		row(rows, "Build", build);
		if (!BASES.contains(type)) {
			final String value = valueOf(type);
			if (value != null) {
				rows.add("| Value | " + value + " |");
			}
		}
		row(rows, "Events", events);
		row(rows, "Properties", properties);
		row(rows, "Reads", reads);
		row(rows, "Actions", actions);
		if (!rows.isEmpty()) {
			out.append("| | |\n|---|---|\n");
			for (final String line : rows) {
				out.append(line).append("\n");
			}
			out.append("\n");
		}
	}

	private static void row(final List<String> rows, final String title, final List<String> items) {
		if (!items.isEmpty()) {
			rows.add("| " + title + " | " + String.join(", ", items) + " |");
		}
	}

	/** A method that a class above declares too (the fluent overrides that keep the type of a widget). */
	private static boolean inheritedFromAbove(final Class<?> type, final Method method) {
		for (Class<?> above = type.getSuperclass(); above != null; above = above.getSuperclass()) {
			try {
				final Method same = above.getDeclaredMethod(method.getName(), method.getParameterTypes());
				if (Modifier.isPublic(same.getModifiers()) || Modifier.isProtected(same.getModifiers())) {
					return true;
				}
			} catch (final NoSuchMethodException ex) {
				// not there
			}
		}
		return false;
	}

	/** A setter whose fluent twin ({@code setX(v)} and {@code x(v)}) is listed instead. */
	private static boolean hasFluent(final Class<?> type, final Method setter) {
		final String fluent = Character.toLowerCase(setter.getName().charAt(3)) + setter.getName().substring(4);
		try {
			type.getMethod(fluent, setter.getParameterTypes());
			return true;
		} catch (final NoSuchMethodException ex) {
			return false;
		}
	}

	/** The event constant of an {@code onX} method: {@code onIndexChange} is {@code INDEX_CHANGE}. */
	private static String constantOf(final Class<?> type, final String event) {
		final String name = event.replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT);
		for (Class<?> it = type; it != null; it = it.getSuperclass()) {
			try {
				final Field field = it.getDeclaredField(name);
				if (Modifier.isStatic(field.getModifiers()) && WidgetEvent.class.isAssignableFrom(field.getType())) {
					return it.getSimpleName() + "." + name;
				}
			} catch (final NoSuchFieldException ex) {
				// not there
			}
		}
		return null;
	}

	private static String valueOf(final Class<?> type) {
		for (final String getter : VALUE_GETTERS) {
			try {
				final Method method = type.getMethod(getter);
				return "`" + getter + "()`: `" + typeName(method.getGenericReturnType()) + "`";
			} catch (final NoSuchMethodException ex) {
				// the next one
			}
		}
		return null;
	}

	private static String parameters(final Type[] types, final boolean varArgs) {
		final List<String> names = new ArrayList<>();
		for (int iii = 0; iii < types.length; iii++) {
			String name = typeName(types[iii]);
			if (varArgs && iii == types.length - 1 && name.endsWith("[]")) {
				name = name.substring(0, name.length() - 2) + "...";
			}
			names.add(name);
		}
		return String.join(", ", names);
	}

	private static String typeName(final Type type) {
		if (type instanceof final Class<?> clazz) {
			if (clazz.isArray()) {
				return typeName(clazz.getComponentType()) + "[]";
			}
			return clazz.getEnclosingClass() == null ? clazz.getSimpleName()
					: clazz.getEnclosingClass().getSimpleName() + "." + clazz.getSimpleName();
		}
		if (type instanceof final ParameterizedType parameterized) {
			return typeName(parameterized.getRawType()) + "<" + Arrays.stream(parameterized.getActualTypeArguments())
					.map(ReferenceTest::typeName).collect(Collectors.joining(", ")) + ">";
		}
		if (type instanceof final WildcardType wildcard) {
			if (wildcard.getLowerBounds().length > 0) {
				return "? super " + typeName(wildcard.getLowerBounds()[0]);
			}
			final Type upper = wildcard.getUpperBounds()[0];
			return upper == Object.class ? "?" : "? extends " + typeName(upper);
		}
		if (type instanceof final GenericArrayType array) {
			return typeName(array.getGenericComponentType()) + "[]";
		}
		if (type instanceof final TypeVariable<?> variable) {
			return variable.getName();
		}
		return type.getTypeName();
	}
}
