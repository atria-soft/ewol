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
import java.util.Set;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Resizable;
import org.atriasoft.ewol.widget.Resizable.Edge;
import org.atriasoft.ewol.widget.Resizable.Resize;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A {@link Resizable} is resized by the user with a drag on an edge or a corner (or with the keys), within its minimum
 * and maximum, and says so with {@code onResize}; a setter never does. The y axis of the pointer goes up: the top edge
 * is at the high y.
 */
class ResizableTest {
	private final List<Resize> seen = new ArrayList<>();
	private final List<String> clicks = new ArrayList<>();
	private final Button inside = Button.create("inside", () -> this.clicks.add("inside"));
	private Resizable box;
	private HeadlessUi ui;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	/** A box of 200 x 150 between 100 x 80 and 300 x 250, in a window with room around it. */
	private void show(final Edge... edges) {
		this.box = Resizable.of(this.inside).width(200).height(150).minSize(100, 80).maxSize(300, 250).onResize(this.seen::add);
		if (edges.length > 0) {
			this.box.edges(edges);
		}
		this.ui = HeadlessUi.show(Window.create("resizable")
				.content(Column.of(this.box, Label.create("below")).gap(10)).size(700, 600));
	}

	private float left() {
		return this.box.getOrigin().x();
	}

	private float right() {
		return this.box.getOrigin().x() + this.box.getSize().x();
	}

	private float bottom() {
		return this.box.getOrigin().y();
	}

	private float top() {
		return this.box.getOrigin().y() + this.box.getSize().y();
	}

	private float midX() {
		return (left() + right()) * 0.5f;
	}

	private float midY() {
		return (bottom() + top()) * 0.5f;
	}

	@Test
	void theBoxStartsAtItsFixedSize() {
		show();
		assertEquals(200.0f, this.box.getWidth(), 0.5f);
		assertEquals(150.0f, this.box.getHeight(), 0.5f);
		assertEquals(Set.of(Edge.RIGHT, Edge.BOTTOM), this.box.getEdges());
		assertTrue(this.box.isGripVisible());
		assertTrue(this.seen.isEmpty());
	}

	@Test
	void draggingTheRightEdgeWidensTheBox() {
		show();
		this.ui.drag(new Vector2f(right() - 2, midY()), new Vector2f(right() + 48, midY()));
		assertEquals(250.0f, this.box.getWidth(), 0.5f);
		assertEquals(150.0f, this.box.getHeight(), 0.5f);
		assertEquals(250.0f, this.box.getSize().x(), 1.0f, "the layout follows");
		assertEquals(1, this.seen.size());
		assertEquals(Set.of(Edge.RIGHT), this.seen.get(0).edges());
		assertEquals(250.0f, this.seen.get(0).width(), 0.5f);
		assertFalse(this.box.isResizing(), "the button went up");
	}

	@Test
	void draggingTheBottomEdgeGrowsTheBoxDownward() {
		show();
		this.ui.drag(new Vector2f(midX(), bottom() + 2), new Vector2f(midX(), bottom() - 38));
		assertEquals(190.0f, this.box.getHeight(), 0.5f);
		assertEquals(200.0f, this.box.getWidth(), 0.5f);
		assertEquals(Set.of(Edge.BOTTOM), this.seen.get(0).edges());
	}

	@Test
	void draggingACornerResizesBothWays() {
		show();
		this.ui.drag(new Vector2f(right() - 2, bottom() + 2), new Vector2f(right() + 28, bottom() - 18));
		assertEquals(230.0f, this.box.getWidth(), 0.5f);
		assertEquals(170.0f, this.box.getHeight(), 0.5f);
		assertEquals(1, this.seen.size());
		assertEquals(Set.of(Edge.RIGHT, Edge.BOTTOM), this.seen.get(0).edges());
	}

	@Test
	void theTopAndTheLeftEdgesGrowTheOtherWay() {
		show(Edge.LEFT, Edge.TOP);
		this.ui.drag(new Vector2f(left() + 2, midY()), new Vector2f(left() - 28, midY()));
		assertEquals(230.0f, this.box.getWidth(), 0.5f, "dragging the left edge to the left widens");
		this.ui.drag(new Vector2f(midX(), top() - 2), new Vector2f(midX(), top() + 18));
		assertEquals(168.0f, this.box.getHeight(), 3.0f, "dragging the top edge up makes it higher");
		assertEquals(2, this.seen.size());
	}

	@Test
	void theMinimumAndTheMaximumHold() {
		show();
		this.ui.drag(new Vector2f(right() - 2, bottom() + 2), new Vector2f(right() + 900, bottom() - 900));
		assertEquals(300.0f, this.box.getWidth(), 0.5f);
		assertEquals(250.0f, this.box.getHeight(), 0.5f);
		this.ui.drag(new Vector2f(right() - 2, bottom() + 2), new Vector2f(right() - 900, bottom() + 900));
		assertEquals(100.0f, this.box.getWidth(), 0.5f);
		assertEquals(80.0f, this.box.getHeight(), 0.5f);
		assertEquals(Set.of(Edge.RIGHT, Edge.BOTTOM), this.seen.get(this.seen.size() - 1).edges());
	}

	@Test
	void aDragThatChangesNothingSaysNothing() {
		show();
		this.ui.drag(new Vector2f(right() - 2, midY()), new Vector2f(right() - 2, midY()));
		assertTrue(this.seen.isEmpty());
		// already at the maximum: pushing further changes nothing
		this.box.setWidth(300);
		this.ui.frame();
		this.ui.drag(new Vector2f(right() - 2, midY()), new Vector2f(right() + 100, midY()));
		assertTrue(this.seen.isEmpty(), "no change, no event: " + this.seen);
	}

	@Test
	void anEdgeThatIsNotActiveIsTheContent() {
		show();
		this.ui.drag(new Vector2f(left() + 2, midY()), new Vector2f(left() - 40, midY()));
		this.ui.drag(new Vector2f(midX(), top() - 2), new Vector2f(midX(), top() + 40));
		assertTrue(this.seen.isEmpty());
		assertEquals(200.0f, this.box.getWidth(), 0.5f);
	}

	@Test
	void theBandIsNotTheContent() {
		show();
		this.ui.click(this.inside);
		assertEquals(List.of("inside"), this.clicks, "the middle of the content is a click");
		this.clicks.clear();
		final Vector2f band = new Vector2f(right() - 2, midY());
		this.ui.pointerDown(band);
		this.ui.pointerUp(band);
		assertTrue(this.clicks.isEmpty(), "the band of the edge does not click what is under it");
	}

	@Test
	void anInvisibleGripStillResizes() {
		show();
		this.box.setGripVisible(false);
		assertFalse(this.box.isGripVisible());
		this.ui.drag(new Vector2f(right() - 2, midY()), new Vector2f(right() + 20, midY()));
		assertEquals(222.0f, this.box.getWidth(), 0.5f);
	}

	@Test
	void aDisabledBoxDoesNotResize() {
		show();
		this.box.setDisabled(true);
		this.ui.frame();
		this.ui.drag(new Vector2f(right() - 2, midY()), new Vector2f(right() + 50, midY()));
		assertEquals(200.0f, this.box.getWidth(), 0.5f);
		assertTrue(this.seen.isEmpty());
	}

	@Test
	void settersNeverEmit() {
		show();
		this.box.setWidth(250);
		this.box.setHeight(120);
		this.box.setMinWidth(50);
		this.box.setEdges(List.of(Edge.LEFT, Edge.TOP));
		this.box.edges(Edge.RIGHT);
		this.box.setGripVisible(false);
		this.box.gripVisible(true);
		this.ui.frame();
		assertTrue(this.seen.isEmpty(), "only the user resizes: " + this.seen);
		assertEquals(250.0f, this.box.getWidth(), 0.5f);
		assertEquals(Set.of(Edge.RIGHT), this.box.getEdges());
	}

	@Test
	void theCursorSaysWhatADragWouldDo() {
		show(Edge.LEFT, Edge.RIGHT, Edge.TOP, Edge.BOTTOM);
		this.ui.pointerMove(new Vector2f(midX(), midY()));
		assertEquals(Cursor.pointer, this.ui.cursor(), "the content's own: a button");
		this.ui.pointerMove(new Vector2f(right() - 2, midY()));
		assertEquals(Cursor.resizeColumn, this.ui.cursor());
		this.ui.pointerMove(new Vector2f(left() + 2, midY()));
		assertEquals(Cursor.resizeColumn, this.ui.cursor());
		this.ui.pointerMove(new Vector2f(midX(), bottom() + 2));
		assertEquals(Cursor.resizeRow, this.ui.cursor());
		this.ui.pointerMove(new Vector2f(midX(), top() - 2));
		assertEquals(Cursor.resizeRow, this.ui.cursor());
		this.ui.pointerMove(new Vector2f(right() - 2, bottom() + 2));
		assertEquals(Cursor.resizeNwSe, this.ui.cursor(), "bottom right");
		this.ui.pointerMove(new Vector2f(left() + 2, top() - 2));
		assertEquals(Cursor.resizeNwSe, this.ui.cursor(), "top left");
		this.ui.pointerMove(new Vector2f(left() + 2, bottom() + 2));
		assertEquals(Cursor.resizeNeSw, this.ui.cursor(), "bottom left");
		this.ui.pointerMove(new Vector2f(right() - 2, top() - 2));
		assertEquals(Cursor.resizeNeSw, this.ui.cursor(), "top right");
	}

	@Test
	void theCursorStaysDuringTheDragAndLeavesAfterIt() {
		show();
		final Vector2f edge = new Vector2f(right() - 2, midY());
		this.ui.pointerMove(edge);
		this.ui.pointerDown(edge);
		assertTrue(this.box.isResizing());
		this.ui.pointerDrag(new Vector2f(midX(), midY()));
		assertEquals(Cursor.resizeColumn, this.ui.cursor(), "the pointer is over the content, the drag goes on");
		this.ui.pointerDrag(new Vector2f(right() + 400, midY() + 200));
		assertEquals(Cursor.resizeColumn, this.ui.cursor(), "far from the box");
		this.ui.pointerUp(new Vector2f(right() + 400, midY() + 200));
		assertEquals(Cursor.arrow, this.ui.cursor(), "released, far from the box");
	}

	@Test
	void anEdgeThatIsNotActiveGivesTheCursorOfTheContent() {
		show();
		this.ui.pointerMove(new Vector2f(left() + 2, midY()));
		assertEquals(Cursor.pointer, this.ui.cursor(), "the left edge is not a grip here: the button's hand");
	}

	@Test
	void theKeysResizeOnlyWhenTheBoxHasTheFocus() {
		show();
		this.ui.press("right");
		assertTrue(this.seen.isEmpty(), "the focus is elsewhere");
		this.box.requestFocus();
		this.ui.frame();
		assertTrue(this.box.isFocused());
		this.ui.press("right");
		assertEquals(216.0f, this.box.getWidth(), 0.5f);
		this.ui.press("down");
		assertEquals(166.0f, this.box.getHeight(), 0.5f);
		this.ui.press("left");
		this.ui.press("up");
		assertEquals(200.0f, this.box.getWidth(), 0.5f);
		assertEquals(150.0f, this.box.getHeight(), 0.5f);
		assertEquals(4, this.seen.size());
		this.ui.press("end");
		assertEquals(300.0f, this.box.getWidth(), 0.5f);
		assertEquals(250.0f, this.box.getHeight(), 0.5f);
		this.ui.press("home");
		assertEquals(100.0f, this.box.getWidth(), 0.5f, "the least size");
		assertEquals(80.0f, this.box.getHeight(), 0.5f);
	}

	@Test
	void theKeysOfTheContentAreNotTaken() {
		show();
		this.inside.requestFocus();
		this.ui.frame();
		this.ui.press("right");
		assertTrue(this.seen.isEmpty(), "the focus is in the content: the arrow is not ours");
		assertEquals(200.0f, this.box.getWidth(), 0.5f);
	}

	private static boolean keyUsed(final Resizable box, final KeyKeyboard key) {
		return WidgetInternals.systemEventEntry(box, new EntrySystem(key, KeyStatus.down, new KeySpecial(), null));
	}

	@Test
	void aKeyOfAnAxisWithoutActiveEdgeIsLeftToTheOthers() {
		show(Edge.RIGHT);
		this.box.requestFocus();
		this.ui.frame();
		assertTrue(keyUsed(this.box, KeyKeyboard.RIGHT), "a horizontal edge is active: the arrow is ours");
		assertFalse(keyUsed(this.box, KeyKeyboard.DOWN), "no top or bottom edge: a scroll view around may take it");
		assertFalse(keyUsed(this.box, KeyKeyboard.UP));
		assertFalse(keyUsed(this.box, KeyKeyboard.PAGE_DOWN));
		assertFalse(keyUsed(this.box, KeyKeyboard.PAGE_UP));
		assertEquals(150.0f, this.box.getHeight(), 0.5f, "the height did not change");
	}

	@Test
	void aVerticalOnlyBoxLeavesTheHorizontalArrows() {
		show(Edge.BOTTOM);
		this.box.requestFocus();
		this.ui.frame();
		assertFalse(keyUsed(this.box, KeyKeyboard.LEFT));
		assertFalse(keyUsed(this.box, KeyKeyboard.RIGHT));
		assertTrue(keyUsed(this.box, KeyKeyboard.DOWN));
	}
}
