package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckMark;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.LinearLayout;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.SplitPane;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.TreeView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * The one layout model: grow along the parent's axis, stretch across it, align in the slot; sizes in logical pixels,
 * percents of the slot the parent hands out; nothing propagates up.
 */
class LayoutModelTest {
	private static final float DELTA = 0.01f;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static Spacer box(final float x, final float y) {
		return Spacer.create().minSize(x, y);
	}

	private static void layout(final Widget widget, final Vector2f size) {
		WidgetInternals.measure(widget);
		WidgetInternals.setOrigin(widget, Vector2f.ZERO);
		WidgetInternals.setSize(widget, size);
		WidgetInternals.onLayout(widget);
	}

	@Test
	void aButtonKeepsItsNaturalSizeUnlessItGrowsOrStretches() {
		final Button natural = Button.create("OK");
		final Button grows = Button.create("Grow").grow();
		final Button stretches = Button.create("Stretch").stretch();
		final Column column = Column.of(natural, grows, stretches);
		layout(column, new Vector2f(400, 300));
		final Vector2f least = natural.getMeasuredMinSize();
		assertEquals(new Vector2f((float) Math.ceil(least.x()), (float) Math.ceil(least.y())), natural.getSize(),
				"a control is at its natural size by default (in whole pixels)");
		assertEquals(0, natural.getOrigin().x(), DELTA, "a column puts its children on the left");
		assertEquals(300 - least.y(), natural.getOrigin().y(), DELTA, "and from the top");
		assertEquals((float) Math.ceil(grows.getMeasuredMinSize().x()), grows.getSize().x(), DELTA, "grow is along the axis only");
		assertEquals(300 - least.y() - stretches.getMeasuredMinSize().y(), grows.getSize().y(), DELTA,
				"the grower takes the rest of the height");
		assertEquals(400, stretches.getSize().x(), DELTA, "stretch is across the axis");
	}

	@Test
	void aTextFieldIsAboutTwentyCharactersWideAndANumberFieldAsWideAsItsRange() {
		final TextField empty = TextField.create();
		WidgetInternals.measure(empty);
		final float natural = empty.getMeasuredMinSize().x();
		assertTrue(natural >= TextField.NATURAL_TEXT_WIDTH, "an empty entry is wide enough to type a word: " + natural);
		final TextField hinted = TextField.create().placeholder("a placeholder that is much longer than twenty characters");
		WidgetInternals.measure(hinted);
		assertTrue(hinted.getMeasuredMinSize().x() > natural, "a longer placeholder widens it");
		final NumberField port = NumberField.create().range(1, 65535);
		WidgetInternals.measure(port);
		final NumberField large = NumberField.create().range(1, 999_999_999L);
		WidgetInternals.measure(large);
		assertTrue(port.getMeasuredMinSize().x() < large.getMeasuredMinSize().x(), "the widest number sets the width");
	}

	@Test
	void theGrowWeightsShareTheFreeSpaceWithinTheLargestSizes() {
		final Spacer one = box(0, 10).grow(1);
		final Spacer two = box(0, 10).grow(2);
		final Row row = Row.of(one, two);
		layout(row, new Vector2f(300, 10));
		assertEquals(100, one.getSize().x(), DELTA);
		assertEquals(200, two.getSize().x(), DELTA);
		one.maxWidth(40);
		layout(row, new Vector2f(300, 10));
		assertEquals(40, one.getSize().x(), DELTA, "never over its largest width");
		assertEquals(260, two.getSize().x(), DELTA, "the rest goes to the others");
	}

	@Test
	void aRowCentersItsChildrenVerticallyAndTheAlignPlacesTheGroup() {
		final Spacer small = box(10, 10);
		final Spacer tall = box(10, 30);
		final Row row = Row.of(small, tall);
		layout(row, new Vector2f(100, 30));
		assertEquals(10, small.getOrigin().y(), DELTA, "a row puts its children on the left, vertically centered");
		assertEquals(0, small.getOrigin().x(), DELTA);
		row.align(Alignment.RIGHT);
		layout(row, new Vector2f(100, 30));
		assertEquals(80, small.getOrigin().x(), DELTA, "the row's align places the group when nothing grows");
		small.align(Alignment.TOP);
		layout(row, new Vector2f(100, 30));
		assertEquals(20, small.getOrigin().y(), DELTA, "a child's own align wins in its slot (y up: top is 20)");
	}

	@Test
	void aPercentIsOfTheSlotTheParentHandsOut() {
		final Spacer half = box(10, 10).widthPercent(50);
		final Row row = Row.of(half, box(20, 10));
		layout(row, new Vector2f(400, 10));
		assertEquals(200, half.getSize().x(), DELTA, "50 % of the row's width");
		final Spacer quarter = box(10, 10).widthPercent(25).heightPercent(50);
		final Box frame = new Box().padding(10).content(quarter);
		layout(frame, new Vector2f(220, 120));
		assertEquals(new Vector2f(50, 50), quarter.getSize(), "of the inside of the box, not of the window");
	}

	@Test
	void aFixedSizeWinsOverTheContentAndTheLeastSizeOverTheLargest() {
		final Label label = Label.create("A long text that is wider than forty pixels").width(40);
		WidgetInternals.measure(label);
		assertEquals(40, label.getMeasuredMinSize().x(), DELTA);
		assertEquals(40, label.getMeasuredMaxSize().x(), DELTA);
		final Spacer spacer = box(0, 0).minWidth(60).maxWidth(30);
		WidgetInternals.measure(spacer);
		assertEquals(60, spacer.getMeasuredMinSize().x(), DELTA, "the least size wins");
		assertEquals(60, spacer.getMeasuredMaxSize().x(), DELTA);
	}

	@Test
	void listsTreesAndScrollViewsGrowByDefaultAndNothingPropagatesUp() {
		final ScrollView scroll = new ScrollView();
		scroll.setContent(box(50, 1000));
		final TreeView tree = new TreeView();
		assertEquals(1.0f, scroll.getGrow(), DELTA);
		assertTrue(scroll.isStretch());
		assertEquals(1.0f, tree.getGrow(), DELTA);
		final Label title = Label.create("title");
		final Button ok = Button.create("OK");
		final Column inner = Column.of(title, scroll);
		final Column outer = Column.of(inner, ok);
		layout(outer, new Vector2f(300, 400));
		assertEquals(0.0f, inner.getGrow(), DELTA, "the column does not grow for its scroll view");
		assertEquals(300, scroll.getSize().x(), DELTA);
		assertTrue(scroll.getSize().y() > 0.0f, "never 0x0");
		inner.grow();
		layout(outer, new Vector2f(300, 400));
		assertEquals(400 - ok.getSize().y() - title.getSize().y(), scroll.getSize().y(), DELTA,
				"once its column grows, the view takes the rest");
	}

	@Test
	void aContentLargerThanTheScrollViewOnBothAxesKeepsItsLeastSize() {
		final Spacer big = box(300, 400);
		final Column content = Column.of(big);
		final ScrollView scroll = new ScrollView();
		scroll.setContent(content);
		layout(scroll, new Vector2f(200, 200));
		// both bars show: the content is never fitted under its least size, what does not fit scrolls
		assertEquals(400, content.getSize().y(), DELTA, "its whole height");
		assertEquals(300, content.getSize().x(), DELTA, "its whole width");
	}

	@Test
	void theLeastSizeOfABoxIsTheWholeBoxAndAControlKeepsItsContentInsideTheTheme() {
		final CheckMark mark = new CheckMark();
		WidgetInternals.measure(mark);
		final Insets around = mark.getBorderAggregation();
		assertEquals(16 + around.left() + around.right(), mark.getMeasuredMinSize().x(), DELTA,
				"a 16 px square inside the padding and the border of the theme");
		final Box box = new Box().padding(10).minSize(50, 40);
		WidgetInternals.measure(box);
		assertEquals(new Vector2f(50, 40), box.getMeasuredMinSize(), "the least size the application sets is the whole box");
	}

	@Test
	void theContentOfAWindowFillsItWhenItIsALayoutElseItIsCentered() {
		final Column column = Column.of(Label.create("a"));
		final Window windows = new Window().content(column);
		WidgetInternals.setSize(windows, new Vector2f(640, 480));
		WidgetInternals.onLayout(windows);
		assertEquals(new Vector2f(640, 480), column.getSize(), "a layout stretches: it fills the window");
		final TextField field = TextField.create();
		windows.setContent(field);
		WidgetInternals.onLayout(windows);
		final Vector2f size = field.getSize();
		assertEquals((float) Math.ceil(field.getMeasuredMinSize().x()), size.x(), DELTA, "a control keeps its size");
		assertEquals((float) Math.floor((640 - size.x()) / 2), field.getOrigin().x(), DELTA, "centered");
	}

	@Test
	void aWidgetWithContentLaidOutAt0x0IsFound() {
		final LinearLayout column = Column.of(Label.create("lost"));
		WidgetInternals.measure(column);
		WidgetInternals.setOrigin(column, Vector2f.ZERO);
		WidgetInternals.setSize(column, Vector2f.ZERO);
		final List<Widget> empty = new ArrayList<>();
		TestAccess.collectEmptyWidgets(column, empty);
		assertEquals(List.of(column), empty);
		final List<Widget> none = new ArrayList<>();
		layout(column, new Vector2f(100, 100));
		TestAccess.collectEmptyWidgets(column, none);
		assertEquals(List.of(), none);
	}

	@Test
	void aLayoutWhoseChildrenAreAllHiddenIsRightlyEmpty() {
		final LinearLayout column = Column.of(Label.create("hidden").visible(false));
		WidgetInternals.measure(column);
		WidgetInternals.setOrigin(column, Vector2f.ZERO);
		WidgetInternals.setSize(column, Vector2f.ZERO);
		final List<Widget> empty = new ArrayList<>();
		TestAccess.collectEmptyWidgets(column, empty);
		assertEquals(List.of(), empty, "no warning for a layout that has nothing to show");
	}

	@Test
	void eachPaneOfASplitPaneIsASlotThatItsChildFillsOrSitsIn() {
		// 200 wide, a separator of 10 at half: two panes of 95, the second one from x = 105
		final Spacer stretched = box(10, 10).stretch().maxWidth(60);
		final Spacer corner = box(40, 20).align(Alignment.TOP_RIGHT);
		final SplitPane split = SplitPane.horizontal().separatorSize(10).splitPosition(0.5f).first(stretched)
				.second(corner);
		layout(split, new Vector2f(200, 100));
		assertEquals(new Vector2f(60, 100), stretched.getSize(), "it fills the pane, within its maximum width");
		assertEquals(17.5f, stretched.getOrigin().x(), 1.0f, "and sits in the pane by the alignment of the split pane");
		assertEquals(new Vector2f(40, 20), corner.getSize(), "a control keeps its natural size");
		assertEquals(new Vector2f(160, 80), corner.getOrigin(), "at the top right of its pane");
		// a vertical split: the first pane is at the bottom, 45 high; a percent of the pane, a fill
		final Spacer half = box(10, 10).stretch().heightPercent(50);
		final Spacer fill = box(10, 10).grow();
		final SplitPane vertical = SplitPane.vertical().separatorSize(10).splitPosition(0.5f).first(half)
				.second(fill);
		layout(vertical, new Vector2f(100, 100));
		assertEquals(new Vector2f(100, 23), half.getSize(), "half of the pane, rounded up to whole pixels");
		assertEquals(new Vector2f(100, 45), fill.getSize(), "the second pane is 45 high");
		assertEquals(55, fill.getOrigin().y(), DELTA, "above the separator");
	}

	@Test
	void aSizeAWeightOrAScaleThatIsNotANumberIsRefused() {
		final Spacer spacer = Spacer.create();
		assertThrows(IllegalArgumentException.class, () -> spacer.grow(Float.NaN));
		assertThrows(IllegalArgumentException.class, () -> spacer.minWidth(Float.NaN));
		assertThrows(IllegalArgumentException.class, () -> spacer.widthPercent(Float.NaN));
		assertThrows(IllegalArgumentException.class, () -> Ewol.setUiScale(Float.NaN));
		spacer.grow(-2);
		assertEquals(0.0f, spacer.getGrow(), DELTA, "a negative weight is 0");
	}
}
