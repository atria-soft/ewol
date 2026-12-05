package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.widget.Grid;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.Widget;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/** A grid: rows from the top, columns as wide as their widest cell, the free width by the column weights. */
class GridTest {
	private static final float DELTA = 0.01f;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	/** A fixed-size child. */
	private static Spacer box(final float x, final float y) {
		return Spacer.create().minSize(x, y);
	}

	private static void layout(final Grid grid, final Vector2f size) {
		WidgetInternals.measure(grid);
		WidgetInternals.setOrigin(grid, Vector2f.ZERO);
		WidgetInternals.setSize(grid, size);
		WidgetInternals.onLayout(grid);
	}

	@Test
	void aWidgetAddedOnATakenCellReplacesTheOldOne() {
		final Grid grid = new Grid();
		final Widget first = new Spacer();
		final Widget second = new Spacer();
		grid.add(first, 0, 0).add(second, 0, 0);
		assertEquals(List.of(second), grid.getChildren(), "the cell is replaced, not added again");
	}

	@Test
	void theCellsAreInTheOrderOfReading() {
		final Widget a = new Spacer();
		final Widget b = new Spacer();
		final Widget c = new Spacer();
		final Grid grid = Grid.create().add(c, 1, 0).add(b, 0, 1).add(a, 0, 0);
		assertEquals(List.of(a, b, c), grid.getChildren(), "by row, then by column: the order of Tab");
		assertEquals(2, grid.getColumnCount());
		assertEquals(2, grid.getRowCount());
		assertSame(b, grid.removeAt(0, 1));
		assertNull(grid.getAt(0, 1));
		assertThrows(IllegalArgumentException.class, () -> grid.add(new Spacer(), -1, 0));
	}

	@Test
	void rowZeroIsAtTheTopAndEachColumnIsAsWideAsItsWidestCell() {
		final Spacer name = box(40, 10);
		final Spacer field = box(100, 20);
		final Spacer mail = box(60, 10);
		final Spacer mailField = box(80, 20);
		final Grid grid = Grid.create().gap(4).addRow(name, field).addRow(mail, mailField);
		WidgetInternals.measure(grid);
		assertEquals(new Vector2f(60 + 4 + 100, 20 + 4 + 20), grid.getMeasuredMinSize());
		layout(grid, new Vector2f(164, 44));
		// the y axis goes up: row 0 is the highest
		assertEquals(24, field.getOrigin().y(), DELTA, "row 0 at the top");
		assertEquals(0, mailField.getOrigin().y(), DELTA, "row 1 under it");
		assertEquals(64, field.getOrigin().x(), DELTA, "column 1 after the widest cell of column 0 and the gap");
		assertEquals(64, mailField.getOrigin().x(), DELTA, "the columns line up");
		// a cell smaller than its slot sits on the left, vertically centered (a label next to an entry)
		assertEquals(0, name.getOrigin().x(), DELTA);
		assertEquals(24 + 5, name.getOrigin().y(), DELTA);
		assertEquals(new Vector2f(40, 10), name.getSize(), "a widget that does not grow keeps its size");
	}

	@Test
	void theColumnWeightsShareTheFreeWidthAndAStretchedWidgetFillsItsCell() {
		final Spacer label = box(50, 10);
		final Spacer field = box(100, 10).stretch();
		final Grid grid = Grid.create().columns(0, 1).addRow(label, field);
		layout(grid, new Vector2f(400, 10));
		assertEquals(50, label.getSize().x(), DELTA, "a column of weight 0 keeps the width of its widest cell");
		assertEquals(350, field.getSize().x(), DELTA, "the column of weight 1 takes the rest, its widget fills it");
		assertEquals(50, field.getOrigin().x(), DELTA);
	}

	@Test
	void theWeightsShareInProportionAndTheLastPixelsGoToTheLastWeightedColumn() {
		final Spacer first = box(10, 10).stretch();
		final Spacer second = box(10, 10).stretch();
		final Spacer third = box(10, 10);
		final Grid grid = Grid.create().columns(1, 2, 0).addRow(first, second, third);
		layout(grid, new Vector2f(110, 10));
		// 80 px free: a third is 26 (rounded down), two thirds 53, the pixel left goes to the column of weight 2
		assertEquals(36, first.getSize().x(), DELTA);
		assertEquals(64, second.getSize().x(), DELTA);
		assertEquals(36, second.getOrigin().x(), DELTA);
		assertEquals(100, third.getOrigin().x(), DELTA, "a column of weight 0 keeps its width, at the end");
	}

	@Test
	void aColumnOfFixedWidthAndAWeightedOneShareTheGrid() {
		final Spacer label = box(30, 10);
		final Spacer field = box(20, 10).stretch();
		final Grid grid = Grid.create().columns(0, 1).columnWidth(0, 50).addRow(label, field);
		layout(grid, new Vector2f(200, 10));
		assertEquals(50, field.getOrigin().x(), DELTA, "column 0 has the width set on it");
		assertEquals(150, field.getSize().x(), DELTA, "column 1 takes the rest");
	}

	@Test
	void aNegativeOrNotANumberWeightIsAWeightOfZero() {
		final Spacer first = box(10, 10).stretch();
		final Spacer second = box(10, 10).stretch();
		final Spacer third = box(10, 10).stretch();
		final Grid grid = Grid.create().columns(2, -1, Float.NaN).addRow(first, second, third);
		layout(grid, new Vector2f(100, 10));
		assertEquals(80, first.getSize().x(), DELTA, "the only weighted column takes all the free width");
		assertEquals(10, second.getSize().x(), DELTA, "a negative weight never gives a negative width");
		assertEquals(10, third.getSize().x(), DELTA);
	}

	@Test
	void anEmptyGridHasOnlyItsPadding() {
		final Grid grid = Grid.create().columns(1, 1).gap(4).padding(5);
		layout(grid, new Vector2f(100, 100));
		assertEquals(new Vector2f(10 + 4, 10), grid.getMeasuredMinSize(), "two empty columns, no row");
		final Grid none = Grid.create();
		layout(none, new Vector2f(100, 100));
		assertEquals(Vector2f.ZERO, none.getMeasuredMinSize());
	}

	@Test
	void withoutWeightsTheColumnsKeepTheirWidthOnTheLeft() {
		final Spacer a = box(30, 10);
		final Spacer b = box(20, 10);
		final Grid grid = Grid.create().columnWidth(0, 50).padding(5).addRow(a, b);
		layout(grid, new Vector2f(300, 20));
		assertEquals(5, a.getOrigin().x(), DELTA);
		assertEquals(5 + 50, b.getOrigin().x(), DELTA, "the width set on column 0");
	}

	@Test
	void aRowOfHiddenWidgetsTakesNeitherHeightNorGap() {
		final Spacer top = box(50, 20);
		final Spacer hidden = box(50, 20);
		final Spacer bottom = box(50, 20);
		final Grid grid = Grid.create().add(top, 0, 0).add(hidden, 1, 0).add(bottom, 2, 0);
		grid.setGap(0, 10);
		hidden.setVisible(false);
		layout(grid, new Vector2f(100, 200));
		assertEquals(20 + 10 + 20, grid.getMeasuredMinSize().y(), DELTA);
		assertEquals(10.0f, top.getOrigin().y() - (bottom.getOrigin().y() + bottom.getSize().y()), DELTA);
		hidden.setVisible(true);
		layout(grid, new Vector2f(100, 200));
		assertEquals(20 + 10 + 20 + 10 + 20, grid.getMeasuredMinSize().y(), DELTA);
	}
}
