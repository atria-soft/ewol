package bench.acceptance;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.notification.DefaultNotificationManager;
import org.atriasoft.ewol.widget.notification.Toast;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/**
 * What the hidden acceptance tests of the bench have in common: the entry point of the agent's screen is found by
 * name (so that the tests compile whatever the agent wrote), widgets are found by id or by text, and an error logged
 * during the test fails it.
 */
public abstract class AcceptanceBase {
	private ListAppender<ILoggingEvent> logs;

	@BeforeEach
	void startLogWatch() {
		final Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
		this.logs = new ListAppender<>();
		this.logs.start();
		root.addAppender(this.logs);
	}

	@AfterEach
	void checkLogsAndReset() {
		final Logger root = (Logger) LoggerFactory.getLogger(Logger.ROOT_LOGGER_NAME);
		root.detachAppender(this.logs);
		HeadlessUi.reset();
		final List<String> problems = new ArrayList<>();
		for (final ILoggingEvent event : this.logs.list) {
			final boolean error = event.getLevel().isGreaterOrEqual(Level.ERROR);
			final boolean theme = event.getLevel().isGreaterOrEqual(Level.WARN) && event.getLoggerName().contains(".theme.");
			if (error || theme || event.getThrowableProxy() != null) {
				final String throwable = event.getThrowableProxy() == null ? "" : " [" + event.getThrowableProxy().getClassName()
						+ ": " + event.getThrowableProxy().getMessage() + "]";
				problems.add(event.getLevel() + " " + event.getLoggerName() + ": " + event.getFormattedMessage() + throwable);
			}
		}
		assertTrue(problems.isEmpty(), "an error or a theme problem was logged while the test ran (an exception in a listener "
				+ "is logged, not thrown): " + problems);
	}

	/** Build and show the screen of the agent: the class {@code bench.TaskNN}, its method {@code public static Window window()}. */
	protected static HeadlessUi show(final String className) {
		return HeadlessUi.show(() -> build(className));
	}

	/** Build the screen of the agent (after {@code HeadlessUi.start()}). */
	protected static Window build(final String className) {
		final Class<?> type;
		try {
			type = Class.forName(className);
		} catch (final ClassNotFoundException ex) {
			throw new AssertionError("the class " + className + " does not exist: the screen must be built by "
					+ "`public static Window window()` of " + className + " (file src/" + className.replace('.', '/') + ".java)");
		}
		final Method method;
		try {
			method = type.getMethod("window");
		} catch (final NoSuchMethodException ex) {
			throw new AssertionError(className + " has no `public static Window window()`");
		}
		if (!Modifier.isStatic(method.getModifiers()) || !Window.class.isAssignableFrom(method.getReturnType())) {
			throw new AssertionError(className + ".window() must be static and return a Window");
		}
		try {
			return (Window) method.invoke(null);
		} catch (final InvocationTargetException ex) {
			if (ex.getCause() instanceof final RuntimeException runtime) {
				throw runtime;
			}
			if (ex.getCause() instanceof final Error error) {
				throw error;
			}
			throw new AssertionError(className + ".window() threw " + ex.getCause(), ex.getCause());
		} catch (final IllegalAccessException ex) {
			throw new AssertionError(className + ".window() is not public");
		}
	}

	/** The widget of a type that has this id (set with {@code .id("...")}). */
	protected static <W extends Widget> W byId(final HeadlessUi ui, final Class<W> type, final String id) {
		final List<W> all = where(ui, type, widget -> id.equals(widget.getId()));
		if (all.isEmpty()) {
			final List<String> ids = new ArrayList<>();
			for (final Widget widget : ui.findAll(Widget.class)) {
				if (widget.getId() != null && !widget.getId().isEmpty()) {
					ids.add(widget.getClass().getSimpleName() + " '" + widget.getId() + "'");
				}
			}
			throw new AssertionError("no " + type.getSimpleName() + " with the id \"" + id + "\" is shown (the task names it with "
					+ "`.id(\"" + id + "\")`); the ids of the widgets shown: " + ids);
		}
		return all.get(0);
	}

	/** The displayed text of a label (what the user reads). */
	protected static String text(final Label label) {
		return label.getDisplayedText();
	}

	/** True when a visible label shows exactly this text. */
	protected static boolean shows(final HeadlessUi ui, final String text) {
		return !where(ui, Label.class, label -> text.equals(label.getText()) || text.equals(label.getDisplayedText())).isEmpty();
	}

	/** Fails when no visible label shows this text. */
	protected static void assertShows(final HeadlessUi ui, final String text) {
		if (!shows(ui, text)) {
			final List<String> texts = new ArrayList<>();
			for (final Label label : ui.findAll(Label.class)) {
				texts.add("\"" + label.getDisplayedText() + "\"");
			}
			throw new AssertionError("no label reads \"" + text + "\"; the labels shown read " + texts);
		}
	}

	/** Fails when a visible label shows this text. */
	protected static void assertNotShown(final HeadlessUi ui, final String text) {
		if (shows(ui, text)) {
			throw new AssertionError("a label reads \"" + text + "\" but it should not be shown now");
		}
	}

	/** Click a field, replace its text by typing (the field is emptied with Backspace first). */
	protected static void enter(final HeadlessUi ui, final TextField field, final String text) {
		ui.click(field);
		final int length = field.getText().length();
		for (int iii = 0; iii < length; iii++) {
			ui.press("end");
			ui.press("backspace");
		}
		ui.type(text);
	}

	/** Every widget shown of a type that matches. */
	protected static <W extends Widget> List<W> where(final HeadlessUi ui, final Class<W> type, final Predicate<? super W> test) {
		final List<W> out = new ArrayList<>();
		for (final W widget : ui.findAll(type)) {
			if (test.test(widget)) {
				out.add(widget);
			}
		}
		return out;
	}

	/**
	 * The toasts shown now, as "title | description". ewol has no public read of them (a finding of the bench): the
	 * list of the default notification manager is read by reflection.
	 */
	protected static List<String> toasts(final HeadlessUi ui) {
		final List<String> out = new ArrayList<>();
		try {
			final java.lang.reflect.Field field = DefaultNotificationManager.class.getDeclaredField("activeToasts");
			field.setAccessible(true);
			for (final Object entry : (List<?>) field.get(ui.getWindow().notifications())) {
				final java.lang.reflect.Field toastField = entry.getClass().getDeclaredField("toast");
				toastField.setAccessible(true);
				final Toast toast = (Toast) toastField.get(entry);
				out.add(toast.getTitle() + " | " + toast.getDescription());
			}
		} catch (final ReflectiveOperationException ex) {
			throw new AssertionError("the bench cannot read the toasts: " + ex);
		}
		return out;
	}

	protected static void assertToast(final HeadlessUi ui, final String title, final String description) {
		final List<String> all = toasts(ui);
		if (!all.contains(title + " | " + description)) {
			throw new AssertionError("no toast titled \"" + title + "\" with the text \"" + description + "\"; the toasts shown: " + all);
		}
	}

	/** Choose the entry of a Select (or a ListView-like list of items) whose displayed text is this one, as a user does. */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	protected static void choose(final HeadlessUi ui, final Select select, final String text) {
		final List<String> shown = new ArrayList<>();
		for (final Object item : (List<Object>) select.getItems()) {
			final String label = String.valueOf(select.getItemText().apply(item));
			if (label.equals(text)) {
				ui.select(select, item);
				return;
			}
			shown.add(label);
		}
		throw new AssertionError("the choice " + select.getId() + " has no entry \"" + text + "\"; its entries: " + shown);
	}

	/** The text the choice shows for its current value. */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	protected static String chosen(final Select select) {
		return String.valueOf(select.getItemText().apply(select.getValue()));
	}

	/** Fails unless the color is the one written {@code #RRGGBB} (alpha 1). */
	protected static void assertColor(final String hex, final org.atriasoft.etk.Color actual, final String what) {
		final int rgb = Integer.parseInt(hex.substring(1), 16);
		final float[] want = { ((rgb >> 16) & 0xFF) / 255f, ((rgb >> 8) & 0xFF) / 255f, (rgb & 0xFF) / 255f };
		final float[] got = { actual.r(), actual.g(), actual.b() };
		for (int i = 0; i < 3; i++) {
			if (Math.abs(want[i] - got[i]) > 0.01f || Math.abs(actual.a() - 1f) > 0.01f) {
				throw new AssertionError(what + ": expected " + hex + " but was " + actual);
			}
		}
	}
}
