package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Dimension2f;
import org.atriasoft.etk.Distance;
import org.atriasoft.etk.math.Vector2b;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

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
		public void onChangeSize() {
			super.onChangeSize();
			this.sizes.add(getSize());
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static void minSize(final Widget widget, final float x, final float y) {
		widget.setPropertyMinSize(new Dimension2f(new Vector2f(x, y), Distance.PIXEL));
	}

	/** Lays {@code sizer} out as a window does: its least sizes measured, then placed in {@code size}. */
	private static void layout(final LinearLayout sizer, final Vector2f size) {
		sizer.calculateMinMaxSize();
		sizer.setOrigin(Vector2f.ZERO);
		sizer.setSize(size);
		sizer.onChangeSize();
	}

	@Test
	void eachChildIsLaidOutOnceInItsOwnShare() {
		final LinearLayout column = new LinearLayout(LinearLayout.DisplayMode.VERTICAL);
		final SizeProbe top = new SizeProbe();
		top.setPropertyExpand(Vector2b.TRUE);
		top.setPropertyFill(Vector2b.TRUE);
		final SizeProbe bottom = new SizeProbe();
		minSize(bottom, 50, FOOTER);
		column.subWidgetAdd(top);
		column.subWidgetAdd(bottom);
		layout(column, PANEL);
		assertEquals(List.of(new Vector2f(PANEL.x(), PANEL.y() - FOOTER)), top.sizes,
				"the piece that expands gets the rest, and only that");
		assertEquals(List.of(new Vector2f(50, FOOTER)), bottom.sizes, "the other one its least size, and only that");
	}

	@Test
	void aScrollViewKeepsItsOffsetWhenTheSizerIsLaidOutAgain() {
		final LinearLayout panel = new LinearLayout(LinearLayout.DisplayMode.VERTICAL);
		final ScrollView scroll = new ScrollView();
		scroll.setPropertyShowHorizontal(false);
		scroll.setPropertyExpand(Vector2b.TRUE);
		scroll.setPropertyFill(Vector2b.TRUE);
		final Spacer content = new Spacer();
		minSize(content, 300, CONTENT);
		scroll.setSubWidget(content);
		final Spacer footer = new Spacer();
		minSize(footer, 300, FOOTER);
		panel.subWidgetAdd(scroll);
		panel.subWidgetAdd(footer);
		layout(panel, PANEL);
		scroll.scrollToBottom();
		final float bottom = CONTENT - (PANEL.y() - FOOTER);
		assertEquals(bottom, scroll.getScrollOffset().y(), DELTA, "scrolled to the bottom");
		// A click changed a text: the window is laid out again, nothing moved.
		layout(panel, PANEL);
		assertEquals(bottom, scroll.getScrollOffset().y(), DELTA, "the offset kept, the content where it was");
	}

	/** Lays {@code sizer} out in exactly its least size, so that the gravity moves nothing. */
	private static void layoutTight(final LinearLayout sizer) {
		sizer.calculateMinMaxSize();
		layout(sizer, sizer.getCalculateMinSize());
	}

	/** A fixed-size child. */
	private static Spacer box(final float x, final float y) {
		final Spacer spacer = new Spacer();
		minSize(spacer, x, y);
		return spacer;
	}

	@Test
	void aVerticalGapSitsBetweenTheChildrenOnly() {
		final Spacer a = box(40, 10);
		final Spacer b = box(40, 20);
		final Spacer c = box(40, 30);
		final Column column = Column.of(a, b, c).gap(6);
		layoutTight(column);
		assertEquals(10 + 20 + 30 + 2 * 6, column.getCalculateMinSize().y(), DELTA, "two gaps for three children");
		assertEquals(40, column.getCalculateMinSize().x(), DELTA, "none across");
		// The y axis goes up and the first child is on top: the last one is at 0.
		assertEquals(0, c.getOrigin().y(), DELTA, "no gap after the last");
		assertEquals(30 + 6, b.getOrigin().y(), DELTA);
		assertEquals(30 + 6 + 20 + 6, a.getOrigin().y(), DELTA);
		assertEquals(a.getOrigin().y() + 10, column.getCalculateMinSize().y(), DELTA, "no gap before the first");
	}

	@Test
	void aHorizontalGapSitsBetweenTheChildrenOnly() {
		final Spacer a = box(10, 40);
		final Spacer b = box(20, 30);
		final Row row = Row.of(a, b).gap(5);
		layoutTight(row);
		assertEquals(10 + 20 + 5, row.getCalculateMinSize().x(), DELTA, "one gap for two children");
		assertEquals(40, row.getCalculateMinSize().y(), DELTA);
		assertEquals(0, a.getOrigin().x(), DELTA);
		assertEquals(15, b.getOrigin().x(), DELTA);
	}

	@Test
	void aSingleChildAndAHiddenOneAddNoGap() {
		final Spacer a = box(10, 10);
		final Column one = Column.of(a).gap(9);
		layoutTight(one);
		assertEquals(10, one.getCalculateMinSize().y(), DELTA);
		final Spacer hidden = box(10, 10);
		hidden.setPropertyHide(true);
		final Spacer b = box(10, 10);
		final Spacer top = box(10, 10);
		final Column column = Column.of(top, hidden, b).gap(4);
		layoutTight(column);
		assertEquals(10 + 4 + 10, column.getCalculateMinSize().y(), DELTA, "the hidden child costs no gap");
		assertEquals(0, b.getOrigin().y(), DELTA);
		assertEquals(14, top.getOrigin().y(), DELTA);
	}

	@Test
	void theGapIsTakenOutOfTheSpaceTheExpandingChildGets() {
		final Spacer fixed = box(10, 20);
		final SizeProbe grow = new SizeProbe();
		grow.setPropertyExpand(Vector2b.TRUE);
		grow.setPropertyFill(Vector2b.TRUE);
		final Spacer last = box(10, 30);
		final Column column = Column.of(fixed, grow, last).gap(7);
		layout(column, new Vector2f(100, 200));
		assertEquals(List.of(new Vector2f(100, 200 - 20 - 30 - 2 * 7)), grow.sizes);
		assertEquals(0, last.getOrigin().y(), DELTA, "the last one is at the bottom edge");
		assertEquals(200 - 20, fixed.getOrigin().y(), DELTA, "the first one is at the top edge");
		// The same row: the gap comes out of the width.
		final SizeProbe growX = new SizeProbe();
		growX.setPropertyExpand(Vector2b.TRUE);
		growX.setPropertyFill(Vector2b.TRUE);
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
		assertEquals(Vector2b.TRUE_FALSE, row.canExpand(), "a row does not grow in height for it");
		final Column column = Column.of(box(10, 10), Spacer.flex());
		layout(column, new Vector2f(50, 100));
		assertEquals(Vector2b.FALSE_TRUE, column.canExpand());
	}

	@Test
	void paddingIsTheBorderOfTheSizerAndTheFactoriesAddTheirChildren() {
		final Spacer a = box(10, 10);
		final Column column = Column.of(a, box(10, 10)).padding(5);
		layoutTight(column);
		assertEquals(2, column.getSubWidgets().size());
		assertEquals(10 + 10 + 10, column.getCalculateMinSize().y(), DELTA, "the border on both sides");
		assertEquals(5 + 10, a.getOrigin().y(), DELTA);
	}

	@Test
	void theGapIsRoundedToWholePixels() {
		assertEquals(8, Column.create().gap(7.5f).getPropertyGap(), 0.0f);
		assertEquals(7, Column.create().gap(7.4f).getPropertyGap(), 0.0f);
		assertEquals(0, Column.create().gap(-3).getPropertyGap(), 0.0f);
		final Spacer a = box(10, 10);
		final Spacer b = box(10, 10);
		final Spacer c = box(10, 10);
		final Row row = Row.of(a, b, c).gap(7.5f);
		layoutTight(row);
		assertEquals(10 + 8, b.getOrigin().x() - a.getOrigin().x(), 0.0f, "the same space between a and b");
		assertEquals(10 + 8, c.getOrigin().x() - b.getOrigin().x(), 0.0f, "and between b and c");
	}
}
