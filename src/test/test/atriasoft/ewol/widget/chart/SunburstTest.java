/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget.chart;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.chart.ChartNode;
import org.atriasoft.ewol.widget.chart.Sunburst;
import org.atriasoft.ewol.widget.chart.Sunburst.LabelOrientation;
import org.atriasoft.ewol.widget.chart.Sunburst.LabelPlacement;
import org.atriasoft.ewol.widget.chart.Sunburst.SectionInfo;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.UserInput;

/** The sunburst: the sums of its tree, the rings, the angles, the zoom by pointer and keys, the labels, the tooltip. */
class SunburstTest {
	private final ChartNode labA = ChartNode.of("Lab A", 40);
	private final ChartNode labB = ChartNode.of("Lab B", 25);
	private final ChartNode research = ChartNode.of("Research", this.labA, this.labB);
	private final ChartNode sales = ChartNode.of("Sales", 30);
	private final ChartNode item1 = ChartNode.of("Item 1", 10);
	private final ChartNode teamX = ChartNode.of("Team X", this.item1, ChartNode.of("Item 2", 5));
	private final ChartNode teamY = ChartNode.of("Team Y", 15);
	private final ChartNode ops = ChartNode.of("Ops", this.teamX, this.teamY);
	private final ChartNode budget = ChartNode.of("Budget", this.research, this.sales, this.ops);

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		ThemeManager.setAnimations(false);
		ThemeManager.setAnimationClock(null);
		HeadlessUi.reset();
	}

	private static HeadlessUi show(final Sunburst sunburst) {
		return HeadlessUi.show(() -> Window.create("Sunburst").size(640, 480).content(Column.of(sunburst, Button.create("Other"))));
	}

	private static SectionInfo info(final Sunburst sunburst, final ChartNode node) {
		for (final SectionInfo one : sunburst.getSections()) {
			if (one.node() == node) {
				return one;
			}
		}
		return null;
	}

	private static void click(final Sunburst sunburst, final Vector2f at) {
		UserInput.mouse(sunburst, KeyStatus.pressSingle, 1, at);
	}

	// ========================================================================
	// The tree
	// ========================================================================

	@Test
	void aParentIsTheSumOfItsChildrenUnlessGivenItsOwnValue() {
		assertEquals(65.0, this.research.getValue(), 1e-9);
		assertEquals(30.0, this.ops.getValue(), 1e-9);
		assertEquals(125.0, this.budget.getValue(), 1e-9);
		assertEquals(4, this.budget.getDepth());
		final ChartNode own = ChartNode.of("Own", ChartNode.of("a", 1), ChartNode.of("b", 2)).setValue(10);
		assertEquals(10.0, own.getValue(), 1e-9);
		assertEquals(0.0, ChartNode.of("neg", -5).getValue(), 1e-9);
	}

	@Test
	void depthIsCappedAtFourRings() {
		ChartNode deep = ChartNode.of("leaf", 1);
		for (int iii = 0; iii < 7; iii++) {
			deep = ChartNode.of("level " + iii, deep);
		}
		final Sunburst sunburst = Sunburst.create(deep).rings(9);
		assertEquals(4, sunburst.getRings());
		show(sunburst);
		int deepest = 0;
		for (final SectionInfo one : sunburst.getSections()) {
			deepest = Math.max(deepest, one.ring());
		}
		assertEquals(4, deepest);
		assertEquals(1, Sunburst.create().rings(0).getRings());
		sunburst.setRings(2);
		deepest = 0;
		for (final SectionInfo one : sunburst.getSections()) {
			deepest = Math.max(deepest, one.ring());
		}
		assertEquals(2, deepest);
	}

	@Test
	void theAngleOfASectionIsItsShare() {
		final Sunburst sunburst = Sunburst.create(this.budget);
		show(sunburst);
		assertEquals(65.0f / 125.0f, info(sunburst, this.research).share(), 1e-4f);
		assertEquals(30.0f / 125.0f, info(sunburst, this.sales).share(), 1e-4f);
		assertEquals(0.0f, info(sunburst, this.research).start(), 1e-6f);
		// the children share the angle of their parent
		assertEquals(info(sunburst, this.research).end(), info(sunburst, this.labB).end(), 1e-4f);
		assertEquals(40.0f / 125.0f, info(sunburst, this.labA).share(), 1e-4f);
		assertEquals(2, info(sunburst, this.labA).ring());
		assertEquals(3, info(sunburst, this.item1).ring());
	}

	// ========================================================================
	// The zoom
	// ========================================================================

	@Test
	void aClickZoomsIntoASectionAndTheCentreGoesUp() {
		final Sunburst sunburst = Sunburst.create(this.budget);
		final List<ChartNode> chosen = new ArrayList<>();
		sunburst.onSelect(chosen::add);
		show(sunburst);
		assertSame(this.budget, sunburst.getCenter());
		click(sunburst, sunburst.getSectionPosition(this.research));
		assertSame(this.research, sunburst.getCenter());
		assertEquals(1, info(sunburst, this.labA).ring(), "the children fill the first ring");
		assertEquals(40.0f / 65.0f, info(sunburst, this.labA).share(), 1e-4f);
		assertEquals(1, chosen.size());
		assertSame(this.research, chosen.get(0));
		click(sunburst, sunburst.getCenterPosition());
		assertSame(this.budget, sunburst.getCenter());
		assertEquals(2, chosen.size());
		assertSame(this.budget, chosen.get(1));
		// the centre of the root has nowhere to go
		click(sunburst, sunburst.getCenterPosition());
		assertEquals(2, chosen.size());
	}

	@Test
	void aLeafIsSelectedNotZoomed() {
		final Sunburst sunburst = Sunburst.create(this.budget);
		final List<ChartNode> chosen = new ArrayList<>();
		sunburst.onSelect(chosen::add);
		show(sunburst);
		click(sunburst, sunburst.getSectionPosition(this.sales));
		assertSame(this.budget, sunburst.getCenter());
		assertSame(this.sales, sunburst.getSelected());
		assertEquals(1, chosen.size());
	}

	@Test
	void theSettersEmitNothing() {
		final Sunburst sunburst = Sunburst.create(this.budget);
		final List<ChartNode> chosen = new ArrayList<>();
		sunburst.onSelect(chosen::add);
		show(sunburst);
		sunburst.setCenter(this.ops);
		sunburst.setSelected(this.teamY);
		sunburst.setRings(2);
		sunburst.setRoot(this.budget);
		assertTrue(chosen.isEmpty());
		assertSame(this.budget, sunburst.getCenter(), "a new root is the centre");
	}

	@Test
	void theKeysMoveZoomAndGoUp() {
		final Sunburst sunburst = Sunburst.create(this.budget);
		final List<ChartNode> chosen = new ArrayList<>();
		sunburst.onSelect(chosen::add);
		final HeadlessUi ui = show(sunburst);
		sunburst.requestFocus();
		ui.press("right");
		assertSame(this.research, sunburst.getSelected());
		ui.press("right");
		assertSame(this.sales, sunburst.getSelected());
		ui.press("left");
		assertSame(this.research, sunburst.getSelected());
		ui.press("down");
		assertSame(this.labA, sunburst.getSelected());
		ui.press("right");
		assertSame(this.labB, sunburst.getSelected());
		ui.press("right");
		assertSame(this.teamX, sunburst.getSelected(), "the next section of the ring, of the next parent");
		ui.press("up");
		assertSame(this.ops, sunburst.getSelected());
		ui.press("left");
		ui.press("left");
		ui.press("left");
		assertSame(this.research, sunburst.getSelected(), "left until the first section, then up is not needed");
		assertTrue(chosen.isEmpty(), "moving is not choosing");
		ui.press("enter");
		assertSame(this.research, sunburst.getCenter());
		assertEquals(1, chosen.size());
		ui.press("backspace");
		assertSame(this.budget, sunburst.getCenter());
		assertEquals(2, chosen.size());
		assertSame(this.research, sunburst.getSelected(), "the section we came from is selected");
		ui.press("enter");
		ui.press("escape");
		assertSame(this.budget, sunburst.getCenter());
		assertEquals(4, chosen.size());
		ui.press("escape");
		assertEquals(4, chosen.size(), "nowhere to go up");
	}

	@Test
	void theZoomIsAnAnimationWhenTheThemeAnimatesAndAJumpOtherwise() {
		final Sunburst sunburst = Sunburst.create(this.budget);
		final HeadlessUi ui = show(sunburst);
		sunburst.setCenter(this.research);
		assertFalse(sunburst.isZooming(), "a jump");
		sunburst.setCenter(this.budget);
		final AtomicLong clock = new AtomicLong(1_000_000_000L);
		ThemeManager.setAnimations(true);
		ThemeManager.setAnimationClock(clock::get);
		click(sunburst, sunburst.getSectionPosition(this.research));
		assertTrue(sunburst.isZooming());
		ui.frame();
		clock.addAndGet(100_000_000L);
		ui.frame();
		assertTrue(sunburst.isZooming(), "half way");
		clock.addAndGet(2_000_000_000L);
		ui.frame();
		assertFalse(sunburst.isZooming(), "done");
		assertSame(this.research, sunburst.getCenter());
	}

	// ========================================================================
	// The labels and the tooltip
	// ========================================================================

	@Test
	void aLabelIsDrawnOnlyWhenItFits() {
		final ChartNode tiny = ChartNode.of("Tiny", 0.4);
		final ChartNode big = ChartNode.of("Big", 60);
		final ChartNode other = ChartNode.of("Other", 40);
		final Sunburst sunburst = Sunburst.create(ChartNode.of("All", big, other, tiny)).rings(1);
		show(sunburst);
		assertTrue(info(sunburst, big).labelDrawn(), "a large section has its label");
		assertFalse(info(sunburst, tiny).labelDrawn(), "a thin one has none");
		assertNotNull(sunburst.getSectionPosition(tiny));
	}

	/** The chart given the room of the window (the labels of a large chart). */
	private static HeadlessUi showLarge(final Sunburst sunburst) {
		return HeadlessUi.show(() -> Window.create("Sunburst").size(640, 480).content(Column.of(sunburst.grow().stretch(), Button.create("Other"))));
	}

	@Test
	void aNarrowButLongSectionGetsARadialLabel() {
		final List<ChartNode> kids = new ArrayList<>();
		final ChartNode narrow = ChartNode.of("Narrow", 4);
		kids.add(narrow);
		kids.add(ChartNode.of("Rest", 96));
		final Sunburst sunburst = Sunburst.create(ChartNode.of("All", kids.toArray(new ChartNode[0]))).rings(1);
		showLarge(sunburst);
		final LabelPlacement place = info(sunburst, narrow).label();
		assertEquals(LabelOrientation.RADIAL, place.orientation(), place.toString());
	}

	@Test
	void aWideButThinSectionGetsATangentialLabel() {
		final ChartNode wide = ChartNode.of("A rather long section name", 50);
		final ChartNode other = ChartNode.of("Other", ChartNode.of("b1", 25), ChartNode.of("b2", 25));
		final Sunburst sunburst = Sunburst.create(ChartNode.of("All", wide, other)).rings(2);
		showLarge(sunburst);
		final LabelPlacement place = info(sunburst, wide).label();
		assertEquals(LabelOrientation.TANGENTIAL, place.orientation(), place.toString());
	}

	@Test
	void aLabelIsNeverUpsideDownAndTheRadialOnesReadFromTheCentreOnTheRightOnly() {
		final List<ChartNode> kids = new ArrayList<>();
		for (int iii = 0; iii < 20; iii++) {
			kids.add(ChartNode.of("Item " + iii, 5));
		}
		final Sunburst sunburst = Sunburst.create(ChartNode.of("All", kids.toArray(new ChartNode[0]))).rings(1);
		showLarge(sunburst);
		int turnedLower = 0;
		int turnedLeft = 0;
		for (final SectionInfo one : sunburst.getSections()) {
			final LabelPlacement place = one.label();
			if (place.orientation() == LabelOrientation.NONE) {
				continue;
			}
			assertTrue(Math.cos(place.angle()) >= -1e-6, "upright: " + place);
			final double middle = (one.start() + one.end()) * 0.5;
			if (place.orientation() == LabelOrientation.RADIAL) {
				final double outward = Math.cos(place.angle()) * Math.sin(middle) + Math.sin(place.angle()) * Math.cos(middle);
				assertTrue(Math.sin(middle) > 0.0 ? outward > 0.0 : outward < 0.0, "radial reads from the centre on the right: " + place);
			}
			if (place.orientation() != LabelOrientation.STRAIGHT) {
				turnedLower += Math.cos(middle) < 0.0 ? 1 : 0;
				turnedLeft += Math.sin(middle) < 0.0 ? 1 : 0;
			}
		}
		assertTrue(turnedLower > 0 && turnedLeft > 0, "some turned labels on the lower and left halves: " + turnedLower + " " + turnedLeft);
	}

	@Test
	void aSectionTooSmallForTheMinimumSizeHasNoLabelButItsTooltip() {
		final ChartNode tiny = ChartNode.of("Tiny", 0.2);
		final Sunburst sunburst = Sunburst.create(ChartNode.of("All", ChartNode.of("Big", 99.8), tiny)).rings(1);
		show(sunburst);
		assertEquals(LabelOrientation.NONE, info(sunburst, tiny).label().orientation());
		assertEquals("Tiny", sunburst.getTooltipLines(tiny).get(0));
		for (final SectionInfo one : sunburst.getSections()) {
			if (one.labelDrawn()) {
				assertTrue(one.label().fontSize() >= 8 && one.label().fontSize() <= 12, one.label().toString());
			}
		}
	}

	@Test
	void theTooltipGivesTheNameTheValueAndTheShares() {
		final Sunburst sunburst = Sunburst.create(this.budget).valueFormat(value -> value + " k");
		show(sunburst);
		final List<String> lines = sunburst.getTooltipLines(this.labA);
		assertEquals(4, lines.size(), lines.toString());
		assertEquals("Lab A", lines.get(0));
		assertEquals("40.0 k", lines.get(1));
		assertEquals("62% of Research", lines.get(2));
		assertEquals("32% of the total", lines.get(3));
		// a first ring section: its parent is the total
		final List<String> first = sunburst.getTooltipLines(this.research);
		assertEquals(3, first.size(), first.toString());
		assertEquals("52% of the total", first.get(2));
		assertTrue(sunburst.getTooltipLines().isEmpty(), "nothing under the pointer");
		sunburst.setSelected(this.sales);
		assertEquals("Sales", sunburst.getTooltipLines().get(0));
	}

	@Test
	void theSharesOfTheTooltipFollowTheDrawnAnglesWhenAParentIsSmallerThanItsChildren() {
		final ChartNode big = ChartNode.of("Big", 30);
		final ChartNode small = ChartNode.of("Small", 20);
		final ChartNode parent = ChartNode.of("P", big, small).setValue(10);
		final ChartNode root = ChartNode.of("Root", parent);
		final Sunburst sunburst = Sunburst.create(root);
		show(sunburst);
		// the children fill P (50 in all): 60%, not 300%
		assertEquals("60% of P", sunburst.getTooltipLines(big).get(2));
		assertEquals(0.6f, info(sunburst, big).share() / info(sunburst, parent).share(), 1e-4f);
		assertEquals("100% of the total", sunburst.getTooltipLines(parent).get(2));
		// the share of the circle, not 300%
		assertEquals("60% of the total", sunburst.getTooltipLines(big).get(3));
	}

	@Test
	void theEndOfAnAnimatedZoomIsDrawnWithItsLabels() throws ReflectiveOperationException {
		final Sunburst sunburst = Sunburst.create(this.budget);
		final HeadlessUi ui = show(sunburst);
		final AtomicLong clock = new AtomicLong(1_000_000_000L);
		ThemeManager.setAnimations(true);
		ThemeManager.setAnimationClock(clock::get);
		sunburst.setCenter(this.research);
		ui.frame();
		clock.addAndGet(100_000_000L);
		ui.frame();
		assertTrue(sunburst.isZooming());
		final Method count = Sunburst.class.getDeclaredMethod("plotBuildCount");
		count.setAccessible(true);
		final int during = (Integer) count.invoke(sunburst);
		clock.addAndGet(2_000_000_000L);
		ui.frame();
		assertFalse(sunburst.isZooming());
		assertTrue((Integer) count.invoke(sunburst) > during, "the plot is built again at progress 1");
		boolean anyLabel = false;
		for (final Sunburst.SectionInfo info : sunburst.getSections()) {
			anyLabel |= info.labelDrawn();
		}
		assertTrue(anyLabel, "the labels are drawn at the end of the zoom");
	}

	@Test
	void aNodeCannotMakeACycleNorHaveTwoParents() {
		final ChartNode first = ChartNode.of("a", 1);
		final ChartNode second = ChartNode.of("b", first);
		assertThrows(IllegalArgumentException.class, () -> first.add(second), "a cycle a, b, a");
		assertThrows(IllegalArgumentException.class, () -> first.add(first));
		assertThrows(IllegalArgumentException.class, () -> ChartNode.of("c").add(first), "first has a parent");
		assertEquals(1.0, second.getValue(), 1e-9);
		assertEquals(2, second.getDepth());
	}

	@Test
	void aHoverBuildsTheOverlayOnlyNotThePlotAgain() throws ReflectiveOperationException {
		final Sunburst sunburst = Sunburst.create(this.budget);
		final HeadlessUi ui = show(sunburst);
		ui.frame();
		final Method count = Sunburst.class.getDeclaredMethod("plotBuildCount");
		count.setAccessible(true);
		// entering the widget changes its style state (hover): the plot may be built once for it
		UserInput.mouse(sunburst, KeyStatus.move, 0, sunburst.getSectionPosition(this.ops));
		ui.frame();
		final int before = (Integer) count.invoke(sunburst);
		assertTrue(before > 0);
		UserInput.mouse(sunburst, KeyStatus.move, 0, sunburst.getSectionPosition(this.labA));
		ui.frame();
		UserInput.mouse(sunburst, KeyStatus.move, 0, sunburst.getSectionPosition(this.sales));
		ui.frame();
		assertEquals("Sales", sunburst.getTooltipLines().get(0));
		assertEquals(before, (Integer) count.invoke(sunburst), "the plot is not built again by a hover");
		sunburst.setRings(2);
		ui.frame();
		assertTrue((Integer) count.invoke(sunburst) > before, "a change of the data builds it");
	}

	@Test
	void aZoomDuringAZoomStartsFromTheLayoutOnScreenAndTheClicksWait() {
		final Sunburst sunburst = Sunburst.create(this.budget);
		final HeadlessUi ui = show(sunburst);
		final AtomicLong clock = new AtomicLong(1_000_000_000L);
		ThemeManager.setAnimations(true);
		ThemeManager.setAnimationClock(clock::get);
		sunburst.setCenter(this.research);
		ui.frame();
		clock.addAndGet(100_000_000L);
		ui.frame();
		assertTrue(sunburst.isZooming());
		sunburst.setCenter(this.ops);
		assertSame(this.ops, sunburst.getCenter());
		assertTrue(sunburst.isZooming());
		// a click in the middle of the animation is ignored: what it hits is not what is drawn
		click(sunburst, sunburst.getSectionPosition(this.teamX));
		assertSame(this.ops, sunburst.getCenter());
		ui.frame();
		clock.addAndGet(2_000_000_000L);
		ui.frame();
		assertFalse(sunburst.isZooming());
		click(sunburst, sunburst.getSectionPosition(this.teamX));
		assertSame(this.teamX, sunburst.getCenter());
	}

	@Test
	void thePointerShowsTheTooltipOfTheSectionUnderIt() {
		final Sunburst sunburst = Sunburst.create(this.budget);
		final HeadlessUi ui = show(sunburst);
		UserInput.mouse(sunburst, KeyStatus.move, 0, sunburst.getSectionPosition(this.ops));
		ui.frame();
		assertEquals("Ops", sunburst.getTooltipLines().get(0));
		UserInput.mouse(sunburst, KeyStatus.leave, 0, sunburst.getSectionPosition(this.ops));
		assertTrue(sunburst.getTooltipLines().isEmpty());
	}
}
