/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The bar of a {@link SplitPane}: a Tab stop moved with the arrows, and a resize cursor over it. */
class SplitPaneKeyboardTest {
	private final List<Float> seen = new ArrayList<>();
	private final TextField field = TextField.create();
	private SplitPane split;
	private HeadlessUi ui;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private void show(final boolean horizontal) {
		this.split = (horizontal ? SplitPane.horizontal() : SplitPane.vertical()).first(this.field)
				.second(Label.create("second")).onChange(this.seen::add);
		this.split.setSplitPosition(0.5f);
		this.ui = HeadlessUi.show(Window.create("split").content(this.split).size(500, 400));
	}

	@Test
	void theBarIsATabStopAndMovesWithTheArrows() {
		show(true);
		assertTrue(this.split.isTabStop());
		this.split.requestFocus();
		this.ui.frame();
		assertTrue(this.split.isFocused());
		this.ui.press("right");
		final float after = this.split.getSplitPosition();
		assertTrue(after > 0.5f, "to the right: " + after);
		assertEquals(0.5f + 16.0f / (500.0f - 4.0f), after, 0.03f);
		this.ui.press("left");
		this.ui.press("left");
		assertTrue(this.split.getSplitPosition() < 0.5f);
		assertEquals(3, this.seen.size(), "one CHANGE per step of the user");
		this.ui.press("up");
		assertEquals(3, this.seen.size(), "the vertical arrows are not for side by side panes");
	}

	@Test
	void homeEndAndThePagesGoFar() {
		show(true);
		this.split.requestFocus();
		this.ui.frame();
		this.ui.press("end");
		assertTrue(this.split.getSplitPosition() > 0.75f);
		this.ui.press("home");
		assertTrue(this.split.getSplitPosition() < 0.4f);
		final float low = this.split.getSplitPosition();
		this.ui.press("pagedown");
		assertTrue(this.split.getSplitPosition() > low + 0.2f, "ten steps");
	}

	@Test
	void stackedPanesUseUpAndDown() {
		show(false);
		this.split.requestFocus();
		this.ui.frame();
		this.ui.press("left");
		assertTrue(this.seen.isEmpty());
		this.ui.press("up");
		assertEquals(1, this.seen.size());
		// the first pane is the lower one (y goes up): a bar that goes up on the screen gives it more room
		assertTrue(this.split.getSplitPosition() > 0.5f, "Up moves the bar up on the screen");
		this.ui.press("down");
		this.ui.press("down");
		assertTrue(this.split.getSplitPosition() < 0.5f, "Down moves it down");
		final float low = this.split.getSplitPosition();
		this.ui.press("pageup");
		assertTrue(this.split.getSplitPosition() > low + 0.2f, "Page Up: ten steps up");
	}

	@Test
	void theKeysOfAWidgetInAPaneAreNotTaken() {
		show(true);
		this.field.requestFocus();
		this.ui.frame();
		this.ui.press("right");
		this.ui.press("end");
		assertTrue(this.seen.isEmpty());
		assertEquals(0.5f, this.split.getSplitPosition(), 0.001f);
	}

	@Test
	void aDisabledBarDoesNotMove() {
		show(true);
		this.split.requestFocus();
		this.split.setDisabled(true);
		this.ui.frame();
		this.ui.press("right");
		assertTrue(this.seen.isEmpty());
	}

	@Test
	void settersEmitNothing() {
		show(true);
		this.split.setSplitPosition(0.3f);
		this.split.setSplitPosition(0.7f);
		this.ui.frame();
		assertTrue(this.seen.isEmpty());
		assertEquals(0.7f, this.split.getSplitPosition(), 0.001f);
	}

	@Test
	void theCursorIsAColumnOrARowOverTheBarAndTheArrowElsewhere() {
		show(true);
		final float midY = this.split.getOrigin().y() + this.split.getSize().y() * 0.5f;
		final float barX = this.split.getOrigin().x() + (this.split.getSize().x() - 4) * 0.5f + 2;
		this.ui.pointerMove(new Vector2f(barX, midY));
		assertEquals(Cursor.resizeColumn, this.ui.cursor());
		this.ui.pointerMove(new Vector2f(barX + 150, midY));
		assertEquals(Cursor.arrow, this.ui.cursor(), "over the label of the second pane");

		show(false);
		final float midX = this.split.getOrigin().x() + this.split.getSize().x() * 0.5f;
		final float barY = this.split.getOrigin().y() + (this.split.getSize().y() - 4) * 0.5f + 2;
		this.ui.pointerMove(new Vector2f(midX, barY));
		assertEquals(Cursor.resizeRow, this.ui.cursor());
	}

	@Test
	void theCursorStaysAColumnDuringTheDrag() {
		show(true);
		final float midY = this.split.getOrigin().y() + this.split.getSize().y() * 0.5f;
		final float barX = this.split.getOrigin().x() + (this.split.getSize().x() - 4) * 0.5f + 2;
		this.ui.pointerMove(new Vector2f(barX, midY));
		this.ui.pointerDown(new Vector2f(barX, midY));
		this.ui.pointerDrag(new Vector2f(barX + 100, midY));
		assertEquals(Cursor.resizeColumn, this.ui.cursor());
		this.ui.pointerUp(new Vector2f(barX + 100, midY));
		assertFalse(this.seen.isEmpty());
		assertTrue(this.split.getSplitPosition() > 0.6f);
	}
}
