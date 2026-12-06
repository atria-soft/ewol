package bench.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.ProgressBar;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.Test;

class Task05Acceptance extends AcceptanceBase {
	private static String text(final HeadlessUi ui, final String id) {
		return byId(ui, Label.class, id).getText();
	}

	private static double cx(final Widget w) {
		return w.getOrigin().x() + w.getSize().x() / 2.0;
	}

	/** The y axis of ewol goes up: the top of the window has the large y. */
	private static double cy(final Widget w) {
		return w.getOrigin().y() + w.getSize().y() / 2.0;
	}

	private static void assertBetween(final String what, final double actual, final double min, final double max) {
		assertTrue(actual >= min && actual <= max, what + ": " + actual + " is not between " + min + " and " + max);
	}

	private static void assertPlaced(final HeadlessUi ui) {
		final Vector2f window = ui.getWindow().getSize();
		final double w = window.x();
		final double h = window.y();
		final Widget scene = byId(ui, Widget.class, "scene");
		assertBetween("the width of the view placeholder", scene.getSize().x(), w * 0.97, w);
		assertBetween("the height of the view placeholder", scene.getSize().y(), h * 0.97, h);

		final Widget bar = byId(ui, ProgressBar.class, "health");
		assertBetween("the width of the health bar", bar.getSize().x(), w * 0.20, w * 0.30);
		assertBetween("the height of the health bar", bar.getSize().y(), 4, h * 0.08);
		assertTrue(cx(bar) < w / 3 && cy(bar) > h * 2 / 3, "the health bar is at the top left of the window (" + bar.getOrigin() + ")");
		final Widget barText = byId(ui, Label.class, "health-text");
		assertTrue(cx(barText) < w / 3 && cy(barText) > h * 2 / 3, "the health text is at the top left of the window");

		final Widget map = byId(ui, Widget.class, "minimap");
		assertBetween("the width of the minimap", map.getSize().x(), w * 0.16, w * 0.24);
		assertBetween("the height of the minimap", map.getSize().y(), h * 0.20, h * 0.30);
		assertTrue(cx(map) > w * 0.7 && cy(map) > h * 0.65, "the minimap is at the top right of the window (" + map.getOrigin() + ")");

		final Widget ammo = byId(ui, Label.class, "ammo");
		assertTrue(cx(ammo) > w * 2 / 3 && cy(ammo) < h / 3, "the ammunition counter is at the bottom right of the window (" + ammo.getOrigin() + ")");
		assertTrue(where(ui, Label.class, label -> "Map".equals(label.getText())).size() == 1, "the minimap reads Map");
	}

	@Test
	void startState() {
		final HeadlessUi ui = show("bench.Task05");
		assertEquals("HP 100", text(ui, "health-text"));
		assertEquals("Ammo 12/12", text(ui, "ammo"));
		assertEquals(1.0f, byId(ui, ProgressBar.class, "health").getProgress(), 0.001f);
		assertPlaced(ui);
	}

	@Test
	void thePlacesFollowTheWindow() {
		final HeadlessUi ui = show("bench.Task05");
		Ewol.getContext().setSize(new Vector2f(1200, 800));
		ui.frame();
		assertEquals(1200f, ui.getWindow().getSize().x(), 0.5f, "the window is resized");
		assertPlaced(ui);
		Ewol.getContext().setSize(new Vector2f(640, 480));
		ui.frame();
		assertPlaced(ui);
		ui.checkLayout();
	}

	@Test
	void ammunition() {
		final HeadlessUi ui = show("bench.Task05");
		ui.press("f").press("f").press("f");
		assertEquals("Ammo 9/12", text(ui, "ammo"));
		for (int iii = 0; iii < 20; iii++) {
			ui.press("f");
		}
		assertEquals("Ammo 0/12", text(ui, "ammo"), "the ammunition never goes below 0");
		ui.press("r");
		assertEquals("Ammo 12/12", text(ui, "ammo"));
	}

	@Test
	void health() {
		final HeadlessUi ui = show("bench.Task05");
		final ProgressBar bar = byId(ui, ProgressBar.class, "health");
		final String healthy = String.valueOf(bar.getFillColor());
		ui.press("x");
		assertEquals("HP 80", text(ui, "health-text"));
		assertEquals(0.8f, bar.getProgress(), 0.01f);
		assertEquals(healthy, String.valueOf(bar.getFillColor()), "above 30 the bar keeps its color");
		ui.press("x").press("x");
		assertEquals("HP 40", text(ui, "health-text"));
		assertEquals(healthy, String.valueOf(bar.getFillColor()), "above 30 the bar keeps its color");
		ui.press("x");
		assertEquals("HP 20", text(ui, "health-text"));
		assertEquals(0.2f, bar.getProgress(), 0.01f);
		assertNotEquals(healthy, String.valueOf(bar.getFillColor()), "at 30 or less the bar changes color");
		assertTrue(bar.getFillColor().r() > 0.6f && bar.getFillColor().g() < 0.4f, "the low health is red: " + bar.getFillColor());
		ui.press("x").press("x").press("x");
		assertEquals("HP 0", text(ui, "health-text"), "the health never goes below 0");
		assertEquals(0f, bar.getProgress(), 0.001f);
		ui.checkLayout();
	}
}
