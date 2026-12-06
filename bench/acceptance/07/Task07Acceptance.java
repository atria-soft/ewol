package bench.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.Test;

class Task07Acceptance extends AcceptanceBase {
	private static Object call(final Widget lamp, final String method) {
		try {
			final Method m = lamp.getClass().getMethod(method);
			return m.invoke(lamp);
		} catch (final NoSuchMethodException ex) {
			throw new AssertionError("the class " + lamp.getClass().getName() + " has no public method " + method + "()");
		} catch (final InvocationTargetException ex) {
			throw new AssertionError(method + "() threw " + ex.getCause(), ex.getCause());
		} catch (final IllegalAccessException ex) {
			throw new AssertionError(method + "() is not accessible (public class, public method)");
		}
	}

	private static Widget lamp(final HeadlessUi ui) {
		final Widget lamp = byId(ui, Widget.class, "lamp");
		assertEquals("bench.Lamp", lamp.getClass().getName(), "the widget with the id lamp is a bench.Lamp");
		return lamp;
	}

	private static boolean isOn(final Widget lamp) {
		return (Boolean) call(lamp, "isOn");
	}

	private static String color(final Widget lamp) {
		return String.valueOf(call(lamp, "getLampColor"));
	}

	private static String hex(final String hex) {
		final int rgb = Integer.parseInt(hex.substring(1), 16);
		return new Color((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 255).toString();
	}

	private static void defineLamp(final String off, final String hover, final String on) {
		ThemeManager.defineStyle("Lamp", StyleDefinition.create()
				.set("lamp-color", off)
				.set(StyleState.HOVER, "lamp-color", hover)
				.set(StyleState.CHECKED, "lamp-color", on));
	}

	private static String state(final HeadlessUi ui) {
		return byId(ui, Label.class, "state").getText();
	}

	@Test
	void theLampTogglesWithTheMouse() {
		final HeadlessUi ui = show("bench.Task07");
		final Widget lamp = lamp(ui);
		assertFalse(isOn(lamp), "the lamp starts off");
		assertEquals("Lamp: off", state(ui));
		ui.click(lamp);
		assertTrue(isOn(lamp), "a click turns the lamp on");
		assertEquals("Lamp: on", state(ui));
		ui.click(lamp);
		assertFalse(isOn(lamp), "a second click turns it off");
		assertEquals("Lamp: off", state(ui));
		assertTrue(lamp.getSize().x() >= 32 && lamp.getSize().y() >= 32, "the lamp is at least 32 x 32: " + lamp.getSize());
		ui.checkLayout();
	}

	@Test
	void theColorsComeFromTheStyleOfTheTheme() {
		final HeadlessUi ui = show("bench.Task07");
		final Widget lamp = lamp(ui);
		defineLamp("#444444", "#888888", "#FFCC00");
		ui.frame();
		assertEquals(hex("#444444"), color(lamp), "off, the pointer elsewhere: the base lamp-color");
		ui.hover(lamp);
		assertEquals(hex("#888888"), color(lamp), "the pointer over the lamp: the hover lamp-color");
		ui.hover(byId(ui, Label.class, "state"));
		assertEquals(hex("#444444"), color(lamp), "the pointer left the lamp: the base lamp-color again");
		ui.click(lamp);
		assertTrue(isOn(lamp));
		assertEquals(hex("#FFCC00"), color(lamp), "on, the pointer elsewhere: the checked lamp-color");
		ui.click(lamp);
		assertEquals(hex("#444444"), color(lamp), "off again");
	}

	@Test
	void aRedefinedStyleChangesTheColorAtOnce() {
		final HeadlessUi ui = show("bench.Task07");
		final Widget lamp = lamp(ui);
		defineLamp("#444444", "#888888", "#FFCC00");
		ui.frame();
		assertEquals(hex("#444444"), color(lamp));
		defineLamp("#112233", "#445566", "#778899");
		ui.frame();
		assertEquals(hex("#112233"), color(lamp), "the lamp follows a style redefined by the application");
		ui.click(lamp);
		assertEquals(hex("#778899"), color(lamp));
		ThemeManager.set("dark");
		ui.frame();
		assertEquals(hex("#778899"), color(lamp), "the style of the application survives a switch of theme");
		ui.checkLayout();
	}

	@Test
	void theWidgetDrawsItselfWithThePainter() throws Exception {
		final String src = System.getProperty("bench.src");
		assertTrue(src != null, "bench.src is set by run.sh");
		boolean found = false;
		try (Stream<Path> files = Files.walk(Path.of(src))) {
			for (final Path file : (Iterable<Path>) files.filter(path -> path.toString().endsWith("Lamp.java"))::iterator) {
				found |= Files.readString(file).contains("CompositingGC");
			}
		}
		assertTrue(found, "src/bench/Lamp.java draws the widget with CompositingGC (see the custom widget section of the guide)");
	}
}
