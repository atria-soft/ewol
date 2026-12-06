/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.FloatingPanel;
import org.atriasoft.ewol.widget.FloatingPanel.Bounds;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A {@link FloatingPanel} is a small tool window inside the window: dragged by its title bar, resized from its edges,
 * clamped inside the window, raised by a click. Its events tell what the user did; a setter says nothing. The bounds
 * are in logical pixels from the top-left corner, y down; the pointer of the tests has its y up.
 */
class FloatingPanelTest {
	private static final float WINDOW_WIDTH = 800.0f;
	private static final float WINDOW_HEIGHT = 600.0f;

	private final List<String> seen = new ArrayList<>();
	private HeadlessUi ui;
	private Window window;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private void start() {
		this.ui = HeadlessUi.show(Window.create("panels").content(Label.create("background")).size(WINDOW_WIDTH, WINDOW_HEIGHT));
		this.window = this.ui.getWindow();
	}

	/** A panel of 300 x 200 at (100, 80), shown, with its events recorded. */
	private FloatingPanel panel(final String title, final float x, final float y) {
		final FloatingPanel panel = FloatingPanel.create(title).content(Label.create(title + " content").id(title + "-content"))
				.bounds(x, y, 300, 200);
		panel.onMove(b -> this.seen.add("move"));
		panel.onResize(b -> this.seen.add("resize"));
		panel.onClose(() -> this.seen.add("close"));
		panel.onMinimise(b -> this.seen.add("minimise " + b));
		panel.onMaximise(b -> this.seen.add("maximise " + b));
		panel.show(this.window);
		this.ui.frame();
		return panel;
	}

	private static Vector2f center(final Widget widget) {
		return new Vector2f(widget.getOrigin().x() + widget.getSize().x() * 0.5f, widget.getOrigin().y() + widget.getSize().y() * 0.5f);
	}

	/** The pointer position of a point given in the logical pixels of the window (y down). */
	private static Vector2f at(final float x, final float y) {
		return new Vector2f(x, WINDOW_HEIGHT - y);
	}

	private Widget part(final FloatingPanel panel, final String id) {
		final Widget found = (Widget) panel.findById(id);
		assertNotNull(found, id);
		return found;
	}

	private void assertBounds(final FloatingPanel panel, final float x, final float y, final float width, final float height) {
		final Bounds bounds = panel.getBounds();
		assertEquals(x, bounds.x(), 1.0f, "x");
		assertEquals(y, bounds.y(), 1.0f, "y");
		assertEquals(width, bounds.width(), 1.0f, "width");
		assertEquals(height, bounds.height(), 1.0f, "height");
	}

	@Test
	void aPanelIsShownAtItsBounds() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		assertTrue(panel.isShowing());
		assertBounds(panel, 100, 80, 300, 200);
		assertTrue(this.window.getFloatingPanels().contains(panel));
		assertTrue(this.seen.isEmpty(), "showing is not a user action");
		panel.close();
		this.ui.frame();
		assertFalse(panel.isShowing());
		assertTrue(this.seen.isEmpty(), "closing from the API says nothing");
	}

	@Test
	void theTitleBarDragsThePanel() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		final Vector2f from = center(part(panel, FloatingPanel.HEADER_ID));
		this.ui.drag(from, new Vector2f(from.x() + 50, from.y() - 40));
		assertBounds(panel, 150, 120, 300, 200);
		assertTrue(this.seen.contains("move"));
		assertFalse(this.seen.contains("resize"));
	}

	@Test
	void aPanelCannotLeaveTheWindow() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		final Vector2f from = center(part(panel, FloatingPanel.HEADER_ID));
		this.ui.drag(from, new Vector2f(from.x() + 5000, from.y() - 5000));
		assertBounds(panel, WINDOW_WIDTH - 300, WINDOW_HEIGHT - 200, 300, 200);
		final Vector2f again = center(part(panel, FloatingPanel.HEADER_ID));
		this.ui.drag(again, new Vector2f(again.x() - 5000, again.y() + 5000));
		assertBounds(panel, 0, 0, 300, 200);
	}

	@Test
	void aPanelIsPulledBackWhenTheWindowShrinks() {
		start();
		final FloatingPanel panel = panel("one", 450, 350);
		this.ui.resize(600, 400);
		this.ui.frame();
		final Bounds bounds = panel.getBounds();
		assertTrue(bounds.x() + bounds.width() <= 600.5f, "inside on the right: " + bounds);
		assertTrue(bounds.y() + bounds.height() <= 400.5f, "inside at the bottom: " + bounds);
	}

	@Test
	void theRightEdgeAndTheBottomEdgeResize() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		this.ui.drag(at(100 + 300 - 2, 80 + 100), at(100 + 300 + 48, 80 + 100));
		assertBounds(panel, 100, 80, 350, 200);
		assertTrue(this.seen.contains("resize"));
		assertFalse(this.seen.contains("move"));
		this.ui.drag(at(100 + 150, 80 + 200 - 2), at(100 + 150, 80 + 200 + 38));
		assertBounds(panel, 100, 80, 350, 240);
	}

	@Test
	void theLeftEdgeKeepsTheRightEdgeInPlace() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		this.ui.drag(at(100 + 2, 80 + 100), at(100 - 28, 80 + 100));
		assertBounds(panel, 70, 80, 330, 200);
	}

	@Test
	void aCornerResizesBothWays() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		this.ui.drag(at(100 + 300 - 2, 80 + 200 - 2), at(100 + 300 + 28, 80 + 200 + 18));
		assertBounds(panel, 100, 80, 330, 220);
		this.ui.drag(at(100 + 2, 80 + 2), at(100 - 20, 80 - 10));
		assertBounds(panel, 78, 68, 352, 232);
	}

	@Test
	void aPanelDoesNotGrowOutOfTheWindow() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		this.ui.drag(at(100 + 300 - 2, 80 + 200 - 2), at(5000, 5000));
		final Bounds bounds = panel.getBounds();
		assertTrue(bounds.x() + bounds.width() <= WINDOW_WIDTH + 0.5f, "" + bounds);
		assertTrue(bounds.y() + bounds.height() <= WINDOW_HEIGHT + 0.5f, "" + bounds);
	}

	@Test
	void minimiseCollapsesToTheTitleBarAndRestores() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		this.ui.click(part(panel, FloatingPanel.MINIMISE_ID));
		assertTrue(panel.isMinimised());
		assertTrue(this.seen.contains("minimise true"), this.seen.toString());
		assertEquals(200.0f, panel.getBounds().height(), 1.0f, "the bounds keep the restored height");
		assertTrue(panel.getSize().y() < 100.0f, "collapsed to the bar: " + panel.getSize().y());
		this.ui.click(part(panel, FloatingPanel.MINIMISE_ID));
		assertFalse(panel.isMinimised());
		assertTrue(this.seen.contains("minimise false"), this.seen.toString());
		assertTrue(panel.getSize().y() > 150.0f);
	}

	@Test
	void maximiseFillsTheWindowAndRestoreBringsTheBoundsBack() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		this.ui.click(part(panel, FloatingPanel.MAXIMISE_ID));
		assertTrue(panel.isMaximised());
		assertTrue(this.seen.contains("maximise true"), this.seen.toString());
		assertTrue(panel.getSize().x() >= WINDOW_WIDTH - 40.0f, "wide: " + panel.getSize().x());
		assertTrue(panel.getSize().y() >= WINDOW_HEIGHT - 40.0f, "high: " + panel.getSize().y());
		assertBounds(panel, 100, 80, 300, 200);
		this.ui.click(part(panel, FloatingPanel.MAXIMISE_ID));
		assertFalse(panel.isMaximised());
		assertTrue(this.seen.contains("maximise false"), this.seen.toString());
		assertBounds(panel, 100, 80, 300, 200);
		assertTrue(panel.getSize().x() < 400.0f);
	}

	@Test
	void aMaximisedPanelFollowsTheWindow() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		panel.setMaximised(true);
		this.ui.frame();
		this.ui.resize(700, 500);
		this.ui.frame();
		assertTrue(panel.getSize().x() >= 660.0f, "" + panel.getSize().x());
		assertTrue(panel.getSize().x() <= 720.0f, "" + panel.getSize().x());
	}

	@Test
	void aClickRaisesThePanelAndTheFocusFollows() {
		start();
		final FloatingPanel back = panel("back", 100, 80);
		final FloatingPanel front = panel("front", 300, 160);
		assertSame(front, this.window.getFloatingPanels().get(1));
		assertTrue(front.isFront());
		assertFalse(back.isFront());
		// a point of the back panel that the front one does not cover
		this.ui.click(part(back, FloatingPanel.HEADER_ID));
		assertSame(back, this.window.getFloatingPanels().get(1));
		assertTrue(back.isFront());
		assertFalse(front.isFront());
		assertSame(back, this.ui.getFocusedWidget());
	}

	@Test
	void theFrontPanelReceivesTheClicksOfTheOverlap() {
		start();
		panel("back", 100, 80);
		panel("front", 150, 100);
		final Widget hit = WidgetInternals.getWidgetAtPosForInspection(this.window, at(300, 220));
		assertNotNull(hit);
		assertEquals("front-content", hit.getId());
	}

	@Test
	void theCloseButtonHidesThePanelAndSaysSo() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		this.ui.click(part(panel, FloatingPanel.CLOSE_ID));
		assertFalse(panel.isShowing());
		assertEquals(List.of("close"), this.seen);
		assertTrue(this.window.getFloatingPanels().isEmpty());
	}

	@Test
	void controlF4ClosesTheFocusedPanelAndEscapeDoesNot() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		this.ui.click(part(panel, FloatingPanel.HEADER_ID));
		this.ui.press("escape");
		assertTrue(panel.isShowing(), "the panel is not modal");
		this.ui.press("ctrl+f4");
		assertFalse(panel.isShowing());
		assertEquals(List.of("close"), this.seen);
	}

	@Test
	void closingAPanelGivesTheFocusBackToTheWidgetThatHadIt() {
		final Button content = Button.create("content");
		this.ui = HeadlessUi.show(Window.create("panels").content(content).size(WINDOW_WIDTH, WINDOW_HEIGHT));
		this.window = this.ui.getWindow();
		content.requestFocus();
		this.ui.frame();
		assertSame(content, this.ui.getFocusedWidget());
		final TextArea area = TextArea.create();
		final FloatingPanel panel = FloatingPanel.create("notes").content(area).bounds(100, 80, 300, 200);
		panel.show(this.window);
		this.ui.frame();
		this.ui.click(area);
		assertSame(area, this.ui.getFocusedWidget());
		this.ui.press("ctrl+f4");
		this.ui.frame();
		assertFalse(panel.isShowing());
		assertSame(content, this.ui.getFocusedWidget(), "the focus is not lost with the panel");
	}

	@Test
	void closingAPanelGivesTheFocusToThePanelInFrontOfTheOthers() {
		start();
		final FloatingPanel one = panel("one", 100, 80);
		final FloatingPanel two = panel("two", 300, 200);
		this.ui.click(part(two, FloatingPanel.HEADER_ID));
		this.ui.press("ctrl+f4");
		this.ui.frame();
		assertFalse(two.isShowing());
		assertTrue(one.isShowing());
		Widget focused = this.ui.getFocusedWidget();
		assertNotNull(focused, "the focus is not lost with the panel");
		while (focused != null && focused != one) {
			focused = WidgetInternals.parentOf(focused);
		}
		assertSame(one, focused, "the focus goes to the panel that is left");
	}

	@Test
	void aPanelThatIsNotShownIsNotInFront() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		assertTrue(panel.isFront());
		panel.close();
		this.ui.frame();
		assertFalse(panel.isFront());
	}

	@Test
	void aPanelWithoutCloseButtonCannotBeClosed() {
		start();
		final FloatingPanel panel = FloatingPanel.create("fixed").content(Label.create("x")).bounds(100, 80, 300, 200).closable(false)
				.onClose(() -> this.seen.add("close"));
		panel.show(this.window);
		this.ui.frame();
		this.ui.click(part(panel, FloatingPanel.HEADER_ID));
		this.ui.press("ctrl+f4");
		assertTrue(panel.isShowing());
		assertFalse(part(panel, FloatingPanel.CLOSE_ID).isVisible());
		assertTrue(this.seen.isEmpty());
	}

	@Test
	void theSettersSayNothing() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		panel.setBounds(200, 150, 320, 220);
		panel.setMinimised(true);
		panel.setMinimised(false);
		panel.setMaximised(true);
		panel.setMaximised(false);
		panel.setTitle("renamed");
		this.ui.frame();
		assertTrue(this.seen.isEmpty(), this.seen.toString());
		assertBounds(panel, 200, 150, 320, 220);
		assertEquals("renamed", panel.getTitle());
	}

	@Test
	void aPanelThatCannotResizeKeepsItsSize() {
		start();
		final FloatingPanel panel = panel("one", 100, 80);
		panel.setResizable(false);
		this.ui.frame();
		this.ui.drag(at(100 + 300 - 2, 80 + 100), at(100 + 300 + 48, 80 + 100));
		assertBounds(panel, 100, 80, 300, 200);
		assertFalse(this.seen.contains("resize"));
	}
}
