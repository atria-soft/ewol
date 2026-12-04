package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/** How a sizer lays its children out: each once, in its own share, never in the whole sizer first. */
class LinearLayoutTest {

	private static final float DELTA = 0.01f;
	/** A panel of a lab: the window high, a footer under a scrolling column of controls. */
	private static final Vector2f PANEL = new Vector2f(330, 760);
	private static final float FOOTER = 138;
	private static final float CONTENT = 2204;

	/** A spacer that tells every size it was laid out in. */
	private static final class SizeProbe extends Spacer {
		private final List<Vector2f> sizes = new ArrayList<>();

		@Override
		public void onLayout() {
			super.onLayout();
			this.sizes.add(getSize());
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static void minSize(final Widget widget, final float x, final float y) {
		widget.minSize(x, y);
	}

	/** Lays {@code sizer} out as a window does: its least sizes measured, then placed in {@code size}. */
	private static void layout(final LinearLayout sizer, final Vector2f size) {
		WidgetInternals.measure(sizer);
		WidgetInternals.setOrigin(sizer, Vector2f.ZERO);
		WidgetInternals.setSize(sizer, size);
		WidgetInternals.onLayout(sizer);
	}

	@Test
	void eachChildIsLaidOutOnceInItsOwnShare() {
		final LinearLayout column = new LinearLayout(LinearLayout.DisplayMode.VERTICAL);
		final SizeProbe top = new SizeProbe();
		top.grow().stretch();
		final SizeProbe bottom = new SizeProbe();
		minSize(bottom, 50, FOOTER);
		column.add(top);
		column.add(bottom);
		layout(column, PANEL);
		assertEquals(List.of(new Vector2f(PANEL.x(), PANEL.y() - FOOTER)), top.sizes,
				"the piece that expands gets the rest, and only that");
		assertEquals(List.of(new Vector2f(50, FOOTER)), bottom.sizes, "the other one its least size, and only that");
	}

	@Test
	void aScrollViewKeepsItsOffsetWhenTheSizerIsLaidOutAgain() {
		final LinearLayout panel = new LinearLayout(LinearLayout.DisplayMode.VERTICAL);
		final ScrollView scroll = new ScrollView();
		scroll.setShowHorizontal(false);
		// a scroll view grows and stretches by default
		final Spacer content = new Spacer();
		minSize(content, 300, CONTENT);
		scroll.setContent(content);
		final Spacer footer = new Spacer();
		minSize(footer, 300, FOOTER);
		panel.add(scroll);
		panel.add(footer);
		layout(panel, PANEL);
		scroll.scrollToBottom();
		final float bottom = CONTENT - (PANEL.y() - FOOTER);
		assertEquals(bottom, scroll.getScrollOffset().y(), DELTA, "scrolled to the bottom");
		// A click changed a text: the window is laid out again, nothing moved.
		layout(panel, PANEL);
		assertEquals(bottom, scroll.getScrollOffset().y(), DELTA, "the offset kept, the content where it was");
	}

	/** Lays {@code sizer} out in exactly its least size, so that the alignment moves nothing. */
	private static void layoutTight(final LinearLayout sizer) {
		WidgetInternals.measure(sizer);
		layout(sizer, sizer.getMeasuredMinSize());
	}

	/** A fixed-size child. */
	private static Spacer box(final float x, final float y) {
		final Spacer spacer = new Spacer();
		minSize(spacer, x, y);
		return spacer;
	}

	/** A child that takes the clicks of its rectangle, like a button or a field, unless it is hidden. */
	private static final class Clickable extends Spacer {
		@Override
		protected Widget getWidgetAtPos(final Vector2f pos) {
			return isVisible() ? this : null;
		}
	}

	private static Clickable clickable(final float x, final float y) {
		final Clickable widget = new Clickable();
		minSize(widget, x, y);
		return widget;
	}

	@Test
	void aClickInTheAreaOfAHiddenChildReachesTheWidgetThatTookItsPlace() {
		final Clickable banner = clickable(100, 40);
		final Clickable field = clickable(100, 30);
		final Clickable button = clickable(100, 20);
		final Column column = Column.of(banner, field, button);
		final Vector2f size = new Vector2f(100, 90);
		layout(column, size);
		// the banner is on top: y from 50 to 90
		final Vector2f oldCorner = banner.getOrigin();
		assertEquals(new Vector2f(0, 50), oldCorner);
		assertEquals(banner, TestAccess.getWidgetAtPos(column, new Vector2f(50, 70)), "the banner takes the click before");
		banner.setVisible(false);
		layout(column, size);
		assertEquals(60, field.getOrigin().y(), DELTA, "the field moved up, into the area of the banner");
		assertEquals(field, TestAccess.getWidgetAtPos(column, new Vector2f(50, 75)), "a click in the old area of the banner");
		// A hidden widget has no size but keeps its old origin: the pixel of that origin was a dead spot, the
		// hit-test stopped on the hidden banner there (the button is under this pixel now).
		assertEquals(button, TestAccess.getWidgetAtPos(column, oldCorner), "the pixel where the banner began");
	}

	@Test
	void aVerticalGapSitsBetweenTheChildrenOnly() {
		final Spacer a = box(40, 10);
		final Spacer b = box(40, 20);
		final Spacer c = box(40, 30);
		final Column column = Column.of(a, b, c).gap(6);
		layoutTight(column);
		assertEquals(10 + 20 + 30 + 2 * 6, column.getMeasuredMinSize().y(), DELTA, "two gaps for three children");
		assertEquals(40, column.getMeasuredMinSize().x(), DELTA, "none across");
		// The y axis goes up and the first child is on top: the last one is at 0.
		assertEquals(0, c.getOrigin().y(), DELTA, "no gap after the last");
		assertEquals(30 + 6, b.getOrigin().y(), DELTA);
		assertEquals(30 + 6 + 20 + 6, a.getOrigin().y(), DELTA);
		assertEquals(a.getOrigin().y() + 10, column.getMeasuredMinSize().y(), DELTA, "no gap before the first");
	}

	@Test
	void aHorizontalGapSitsBetweenTheChildrenOnly() {
		final Spacer a = box(10, 40);
		final Spacer b = box(20, 30);
		final Row row = Row.of(a, b).gap(5);
		layoutTight(row);
		assertEquals(10 + 20 + 5, row.getMeasuredMinSize().x(), DELTA, "one gap for two children");
		assertEquals(40, row.getMeasuredMinSize().y(), DELTA);
		assertEquals(0, a.getOrigin().x(), DELTA);
		assertEquals(15, b.getOrigin().x(), DELTA);
	}

	@Test
	void aSingleChildAndAHiddenOneAddNoGap() {
		final Spacer a = box(10, 10);
		final Column one = Column.of(a).gap(9);
		layoutTight(one);
		assertEquals(10, one.getMeasuredMinSize().y(), DELTA);
		final Spacer hidden = box(10, 10);
		hidden.setVisible(false);
		final Spacer b = box(10, 10);
		final Spacer top = box(10, 10);
		final Column column = Column.of(top, hidden, b).gap(4);
		layoutTight(column);
		assertEquals(10 + 4 + 10, column.getMeasuredMinSize().y(), DELTA, "the hidden child costs no gap");
		assertEquals(0, b.getOrigin().y(), DELTA);
		assertEquals(14, top.getOrigin().y(), DELTA);
	}

	@Test
	void theGapIsTakenOutOfTheSpaceTheExpandingChildGets() {
		final Spacer fixed = box(10, 20);
		final SizeProbe grow = new SizeProbe();
		grow.grow().stretch();
		final Spacer last = box(10, 30);
		final Column column = Column.of(fixed, grow, last).gap(7);
		layout(column, new Vector2f(100, 200));
		assertEquals(List.of(new Vector2f(100, 200 - 20 - 30 - 2 * 7)), grow.sizes);
		assertEquals(0, last.getOrigin().y(), DELTA, "the last one is at the bottom edge");
		assertEquals(200 - 20, fixed.getOrigin().y(), DELTA, "the first one is at the top edge");
		// The same row: the gap comes out of the width.
		final SizeProbe growX = new SizeProbe();
		growX.grow().stretch();
		final Row row = Row.of(box(20, 10), growX, box(30, 10)).gap(7);
		layout(row, new Vector2f(200, 50));
		assertEquals(200 - 20 - 30 - 2 * 7, growX.getSize().x(), DELTA);
	}

	@Test
	void aFlexibleSpacerPushesTheLastChildToTheEnd() {
		final Spacer left = box(30, 10);
		final Spacer right = box(30, 10);
		final Row row = Row.of(left, Spacer.flex(), right).gap(4);
		layout(row, new Vector2f(300, 40));
		assertEquals(0, left.getOrigin().x(), DELTA);
		assertEquals(270, right.getOrigin().x(), DELTA);
		assertEquals(0.0f, row.getGrow(), "nothing propagates up: the row does not grow for its spacer");
		final Spacer flex = Spacer.flex();
		final Column column = Column.of(box(10, 10), flex);
		layout(column, new Vector2f(50, 100));
		assertEquals(90, flex.getSize().y(), DELTA, "the spacer takes the rest of the column's height");
		assertEquals(0, flex.getSize().x(), DELTA, "and nothing across: it does not stretch");
	}

	@Test
	void paddingIsTheBorderOfTheSizerAndTheFactoriesAddTheirChildren() {
		final Spacer a = box(10, 10);
		final Column column = Column.of(a, box(10, 10)).padding(5);
		layoutTight(column);
		assertEquals(2, column.getChildren().size());
		assertEquals(10 + 10 + 10, column.getMeasuredMinSize().y(), DELTA, "the border on both sides");
		assertEquals(5 + 10, a.getOrigin().y(), DELTA);
	}

	@Test
	void theGapIsRoundedToWholePixels() {
		assertEquals(8, Column.create().gap(7.5f).getGap(), 0.0f);
		assertEquals(7, Column.create().gap(7.4f).getGap(), 0.0f);
		assertEquals(0, Column.create().gap(-3).getGap(), 0.0f);
		final Spacer a = box(10, 10);
		final Spacer b = box(10, 10);
		final Spacer c = box(10, 10);
		final Row row = Row.of(a, b, c).gap(7.5f);
		layoutTight(row);
		assertEquals(10 + 8, b.getOrigin().x() - a.getOrigin().x(), 0.0f, "the same space between a and b");
		assertEquals(10 + 8, c.getOrigin().x() - b.getOrigin().x(), 0.0f, "and between b and c");
	}
}
