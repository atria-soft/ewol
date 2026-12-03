package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * expandIfFree: along the axis of the sizer, a child takes the free space when no sibling expands along it, keeps its
 * size when one does, wherever it is in the sizer; never a size out of the sizer.
 */
class LinearLayoutExpandIfFreeTest {

	private static final float DELTA = 0.01f;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static Spacer block() {
		final Spacer spacer = new Spacer();
		spacer.minSizePixel(50, 20);
		return spacer;
	}

	private static void layOut(final LinearLayout sizer, final Vector2f size) {
		sizer.calculateMinMaxSize();
		sizer.setSize(size);
		sizer.onChangeSize();
	}

	private static LinearLayout column(final Widget... children) {
		final Column sizer = Column.of(children);
		layOut(sizer, new Vector2f(50, 300));
		return sizer;
	}

	@Test
	void theFirstChildOfAColumnTakesTheFreeSpace() {
		final Spacer free = block().expandIfFree(false, true);
		final Spacer other = block();
		column(free, other, block());
		assertEquals(260, free.getSize().y(), DELTA);
		assertEquals(20, other.getSize().y(), DELTA);
	}

	@Test
	void theLastChildOfAColumnTakesTheFreeSpace() {
		final Spacer free = block().expandIfFree(false, true);
		column(block(), block(), free);
		assertEquals(260, free.getSize().y(), DELTA);
	}

	@Test
	void twoChildrenThatExpandIfFreeShareTheFreeSpace() {
		final Spacer one = block().expandIfFree(false, true);
		final Spacer two = block().expandIfFree(false, true);
		column(one, block(), two);
		// 240 px free, 120 each
		assertEquals(140, one.getSize().y(), DELTA);
		assertEquals(140, two.getSize().y(), DELTA);
	}

	@Test
	void aSiblingThatExpandsAlongTheAxisTakesTheFreeSpace() {
		final Spacer free = block().expandIfFree(false, true);
		final Spacer expanding = block().expand(false, true);
		column(free, expanding);
		assertEquals(20, free.getSize().y(), DELTA);
		assertEquals(280, expanding.getSize().y(), DELTA);
	}

	@Test
	void aSiblingThatExpandsAcrossTheAxisLeavesTheFreeSpace() {
		// it used to divide the free space by zero: the first child was 2 147 483 647 px high
		final Spacer free = block().expandIfFree(false, true);
		final Spacer wide = block().expand(true, false);
		column(free, wide);
		assertEquals(280, free.getSize().y(), DELTA);
		assertEquals(20, wide.getSize().y(), DELTA);
	}

	@Test
	void aRowGivesTheFreeWidthToItsChildThatExpandsIfFree() {
		final Spacer free = block().expandIfFree(true, false);
		final Spacer tall = block().expand(false, true);
		final Row row = Row.of(free, tall, block());
		layOut(row, new Vector2f(400, 40));
		assertEquals(300, free.getSize().x(), DELTA);
		assertEquals(50, tall.getSize().x(), DELTA);
	}
}
