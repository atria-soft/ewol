package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.meta.SelectPopup;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * A popup keeps room for its shadow in the margin of its box: its frame, not that margin, is
 * placed against what opens it, kept inside the window, and alone takes the clicks.
 */
class PopupPlacementTest {
	private static final Vector2f WINDOW = new Vector2f(800, 600);

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static void layOut(final Widget popup) {
		WidgetInternals.measure(popup);
		WidgetInternals.setSize(popup, WINDOW);
		WidgetInternals.onLayout(popup);
	}

	@Test
	void aSelectListAtTheLeftEdgeHasItsFrameUnderTheSelect() {
		final Vector2f anchor = new Vector2f(0, 400);
		final Vector2f anchorSize = new Vector2f(160, 32);
		final SelectPopup popup = SelectPopup.create(List.of("Red", "Green", "Blue"), 1)
				.anchorPosition(anchor, anchorSize);
		layOut(popup);
		final Vector2f frame = popup.getFrameOrigin();
		final Vector2f frameSize = popup.getFrameSize();
		// Aligned on the select, as wide as it, just under it.
		assertEquals(anchor.x(), frame.x(), 0.01f);
		assertEquals(anchorSize.x(), frameSize.x(), 0.01f);
		final float frameTop = frame.y() + frameSize.y();
		assertTrue(frameTop < anchor.y() && frameTop > anchor.y() - 4, "frame top " + frameTop);
		// The frame takes the clicks; the shadow under it and the select above it do not.
		assertTrue(popup.isInsideFrame(frame.add(frameSize.multiply(0.5f))));
		assertFalse(popup.isInsideFrame(new Vector2f(frame.x() + 10, frame.y() - 6)));
		assertFalse(popup.isInsideFrame(new Vector2f(frame.x() + 10, anchor.y() + 1)));
		assertFalse(popup.isInsideFrame(new Vector2f(frame.x() + frameSize.x(), frame.y() + 10)));
	}

	@Test
	void aSelectListAtTheRightEdgeStaysInTheWindow() {
		final Vector2f anchorSize = new Vector2f(160, 32);
		final SelectPopup popup = SelectPopup.create(List.of("Red", "Green"), 0)
				.anchorPosition(new Vector2f(WINDOW.x() - anchorSize.x(), 400), anchorSize);
		layOut(popup);
		assertEquals(WINDOW.x(), popup.getFrameOrigin().x() + popup.getFrameSize().x(), 0.01f);
	}

	@Test
	void aMenuOfTheFirstMenuBarButtonHasItsFrameUnderTheButton() {
		final Button file = new Button();
		WidgetInternals.setOrigin(file, new Vector2f(0, WINDOW.y() - 30));
		WidgetInternals.setSize(file, new Vector2f(48, 30));
		final Menu popup = Menu.create().item("New", () -> {}).item("Open", () -> {}).anchorBelow(file);
		layOut(popup);
		final Vector2f frame = popup.getFrameOrigin();
		final Vector2f frameSize = popup.getFrameSize();
		assertEquals(0.0f, frame.x(), 0.01f);
		final float frameTop = frame.y() + frameSize.y();
		assertTrue(frameTop < file.getOrigin().y() && frameTop > file.getOrigin().y() - 4, "frame top " + frameTop);
		assertTrue(popup.isInsideFrame(frame.add(frameSize.multiply(0.5f))));
		// 6 pixels under the frame: in its shadow, a click there closes the menu.
		assertFalse(popup.isInsideFrame(new Vector2f(frame.x() + 10, frame.y() - 6)));
	}

	@Test
	void aMouseOnTheLineBetweenTwoRowsHoversOneRow() {
		final MenuItem first = MenuItem.create("New");
		final MenuItem second = MenuItem.create("Open");
		final Menu popup = Menu.create().item(first).item(second).anchorAt(new Vector2f(100, 400));
		layOut(popup);
		// The rows touch: the bottom of the first is the top of the second (y goes up).
		final float line = first.getOrigin().y();
		assertEquals(second.getOrigin().y() + second.getSize().y(), line, 0.01f);
		final Vector2f pos = new Vector2f(first.getOrigin().x() + 10, line);
		WidgetInternals.systemEventInput(popup, new InputSystem(KeyType.mouse, KeyStatus.move, 0, pos, popup, 0, new KeySpecial()));
		assertTrue(first.isHovered() != second.isHovered(), "first " + first.isHovered() + ", second " + second.isHovered());
	}

	@Test
	void aContextMenuAtTheRightEdgeStaysInTheWindow() {
		final Menu popup = Menu.create().item("Cut", () -> {}).anchorAt(new Vector2f(WINDOW.x() - 2, 300));
		layOut(popup);
		assertEquals(WINDOW.x(), popup.getFrameOrigin().x() + popup.getFrameSize().x(), 0.01f);
	}
}
