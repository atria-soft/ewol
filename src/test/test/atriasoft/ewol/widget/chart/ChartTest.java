/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget.chart;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.StyleDefinition;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.chart.Chart;
import org.atriasoft.ewol.widget.chart.ChartModel;
import org.atriasoft.ewol.widget.chart.ChartScale;
import org.atriasoft.ewol.widget.chart.ChartSeries;
import org.atriasoft.ewol.widget.chart.ChartType;
import org.atriasoft.ewol.widget.chart.LegendPosition;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.UserInput;

/** The chart: the scale of its axes, bars and lines, the legend, the crosshair by pointer and keys, its events. */
class ChartTest {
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

	private static HeadlessUi show(final Chart chart) {
		return HeadlessUi.show(() -> Window.create("Chart").size(640, 420).content(Column.of(chart, Button.create("Other"))));
	}

	/** Four months, two series; the second goes below zero. */
	private static ChartModel sales() {
		return ChartModel.of("Jan", "Feb", "Mar", "Apr").add(ChartSeries.of("North", 12, 18, 9, 24))
				.add(ChartSeries.of("South", 7, 11, -4, 15));
	}

	private static void moveTo(final Chart chart, final Vector2f point) {
		UserInput.mouse(chart, KeyStatus.move, 0, point);
	}

	// ========================================================================
	// The scale
	// ========================================================================

	@Test
	void theStepsAreOneTwoOrFiveTimesAPowerOfTen() {
		assertEquals(2.0, ChartScale.niceStep(10, 5), 1e-12);
		assertEquals(0.2, ChartScale.niceStep(1, 5), 1e-12);
		assertEquals(20.0, ChartScale.niceStep(73, 5), 1e-12);
		assertEquals(5.0, ChartScale.niceStep(24, 5), 1e-12);
		assertEquals(1000.0, ChartScale.niceStep(4200, 5), 1e-12);
		assertEquals(1.0, ChartScale.niceStep(0, 5), 1e-12, "a span of zero still has a step");
	}

	@Test
	void anAutomaticAxisWidensToTheTicks() {
		final ChartScale.Ticks ticks = ChartScale.auto(3, 97, 5);
		assertEquals(0.0, ticks.min(), 1e-12);
		assertEquals(100.0, ticks.max(), 1e-12);
		assertEquals(20.0, ticks.step(), 1e-12);
		assertArrayEquals(new double[] { 0, 20, 40, 60, 80, 100 }, ticks.values(), 1e-9);
		final ChartScale.Ticks negative = ChartScale.auto(-23, 41, 5);
		assertEquals(-40.0, negative.min(), 1e-12);
		assertEquals(60.0, negative.max(), 1e-12);
		final ChartScale.Ticks flat = ChartScale.auto(5, 5, 5);
		assertTrue(flat.min() < 5 && flat.max() > 5, "a flat series gets room around it");
		assertTrue(flat.min() >= 0, "and does not go below zero for it");
	}

	@Test
	void aFixedAxisKeepsItsLimits() {
		final ChartScale.Ticks ticks = ChartScale.fixed(0, 7, 5);
		assertEquals(0.0, ticks.min(), 1e-12);
		assertEquals(7.0, ticks.max(), 1e-12);
		assertArrayEquals(new double[] { 0, 2, 4, 6 }, ticks.values(), 1e-9);
	}

	@Test
	void theLabelsTakeTheDecimalsOfTheStep() {
		assertEquals("20", ChartScale.format(20, 5));
		assertEquals("0.4", ChartScale.format(0.4, 0.2));
		assertEquals("0.0", ChartScale.format(-0.0000001, 0.5), "no -0");
		assertEquals("9", ChartScale.formatValue(9));
		assertEquals("-4.25", ChartScale.formatValue(-4.25));
		assertEquals("51.74", ChartScale.formatValue(51.74381));
		assertEquals("0.0123", ChartScale.formatValue(0.012345));
	}

	@Test
	void aLongSeriesKeepsFourPointsAColumn() {
		final int count = 2000;
		final double[] xs = new double[count];
		final double[] ys = new double[count];
		for (int iii = 0; iii < count; iii++) {
			xs[iii] = iii;
			ys[iii] = Math.sin(iii * 0.05) * 100.0;
		}
		ys[777] = 1000.0;
		final int[] kept = ChartScale.decimate(xs, ys, 0, count - 1, 300);
		assertTrue(kept.length <= 300 * 4, "at most four points a column: " + kept.length);
		assertEquals(0, kept[0]);
		assertEquals(count - 1, kept[kept.length - 1]);
		boolean peak = false;
		for (int iii = 0; iii < kept.length; iii++) {
			peak |= kept[iii] == 777;
			if (iii > 0) {
				assertTrue(kept[iii] > kept[iii - 1], "the order of the points stays");
			}
		}
		assertTrue(peak, "a peak is never lost");
		assertEquals(50, ChartScale.decimate(new double[50], new double[50], 0, 1, 300).length, "a short series is whole");
	}

	// ========================================================================
	// The axes of a chart
	// ========================================================================

	@Test
	void theAxisFollowsTheDataOrTheApplication() {
		final Chart chart = Chart.create(ChartModel.of("A", "B", "C", "D").add(ChartSeries.of("One", 12, 18, 9, 24)));
		show(chart);
		assertEquals(0.0, chart.getYAxis().min(), 1e-9, "bars start at zero");
		assertEquals(25.0, chart.getYAxis().max(), 1e-9);
		chart.setYRange(0.0, 100.0);
		assertEquals(0.0, chart.getYAxis().min(), 1e-9);
		assertEquals(100.0, chart.getYAxis().max(), 1e-9);
		chart.setYRange(null, 50.0);
		assertEquals(0.0, chart.getYAxis().min(), 1e-9, "the free end follows the data");
		assertEquals(50.0, chart.getYAxis().max(), 1e-9);
		chart.setYRange(null, null);
		chart.setType(ChartType.LINE);
		assertTrue(chart.getYAxis().min() > 0.0, "a line need not start at zero: " + chart.getYAxis().min());
		assertNull(chart.getXAxis(), "the x axis of categories has no ticks");
	}

	@Test
	void negativeValuesGoBelowTheZeroLine() {
		final Chart chart = Chart.create(sales());
		show(chart);
		final ChartScale.Ticks axis = chart.getYAxis();
		// -4 to 24: a step of 10
		assertEquals(-10.0, axis.min(), 1e-9);
		assertEquals(30.0, axis.max(), 1e-9);
		boolean zero = false;
		for (final double value : axis.values()) {
			zero |= Math.abs(value) < 1e-9;
		}
		assertTrue(zero, "zero is a tick");
	}

	@Test
	void stackedBarsAddUp() {
		final Chart chart = Chart.create(sales()).stacked(true);
		show(chart);
		// the highest stack is 24 + 15, the lowest -4
		assertEquals(40.0, chart.getYAxis().max(), 1e-9);
		assertEquals(-10.0, chart.getYAxis().min(), 1e-9);
		chart.setStacked(false);
		assertEquals(30.0, chart.getYAxis().max(), 1e-9, "side by side, the highest bar");
	}

	@Test
	void pointsMakeANumericAxis() {
		final Chart chart = Chart.create(new ChartModel()
				.add(ChartSeries.xy("Speed", new double[] { 0, 1.5, 4, 10 }, new double[] { 3, 5, 2, 8 })))
				.type(ChartType.LINE);
		show(chart);
		assertNotNull(chart.getXAxis());
		assertEquals(0.0, chart.getXAxis().min(), 1e-9);
		assertEquals(10.0, chart.getXAxis().max(), 1e-9);
		assertEquals(4, chart.getPointCount(), "the crosshair snaps to each x");
		chart.setXRange(0.0, 5.0);
		assertEquals(3, chart.getPointCount(), "the x out of the axis are not points of it");
	}

	// ========================================================================
	// The legend
	// ========================================================================

	@Test
	void aClickOnTheLegendHidesTheSeries() {
		final List<ChartSeries> toggled = new ArrayList<>();
		final ChartModel model = sales();
		final Chart chart = Chart.create(model).onSeriesToggle(toggled::add);
		final HeadlessUi ui = show(chart);
		final Vector2f item = chart.getLegendItemPosition(1);
		assertNotNull(item);
		UserInput.mouse(chart, KeyStatus.pressSingle, 1, item);
		assertEquals(List.of(model.getSeries(1)), toggled);
		assertFalse(model.getSeries(1).isVisible());
		ui.frame();
		// the chart is built again without it: the axis of North alone, no value of South
		assertEquals(0.0, chart.getYAxis().min(), 1e-9);
		chart.setPoint(2);
		assertEquals(List.of("North: 9"), chart.getCrosshairValues());
		UserInput.mouse(chart, KeyStatus.pressSingle, 1, chart.getLegendItemPosition(1));
		assertTrue(model.getSeries(1).isVisible(), "a second click shows it again");
		assertEquals(2, toggled.size());
		assertEquals(List.of("North: 9", "South: -4"), chart.getCrosshairValues());
	}

	@Test
	void theLegendCanMoveOrGo() {
		final Chart chart = Chart.create(sales()).legend(LegendPosition.RIGHT);
		show(chart);
		assertTrue(chart.getLegendItemPosition(0).x() > chart.getPointPosition(3).x(), "right of the plot");
		chart.setLegend(LegendPosition.BOTTOM);
		assertTrue(chart.getLegendItemPosition(0).y() < chart.getPointPosition(0).y(), "under the plot");
		chart.setLegend(LegendPosition.NONE);
		assertNull(chart.getLegendItemPosition(0));
	}

	// ========================================================================
	// The crosshair
	// ========================================================================

	@Test
	void thePointerSnapsTheCrosshairToTheNearestCategory() {
		final List<Integer> points = new ArrayList<>();
		final List<Integer> selected = new ArrayList<>();
		final Chart chart = Chart.create(sales()).onPointAt(points::add).onSelect(selected::add);
		final HeadlessUi ui = show(chart);
		final Vector2f second = chart.getPointPosition(2);
		final float band = chart.getPointPosition(3).x() - second.x();
		moveTo(chart, new Vector2f(second.x() + band * 0.3f, second.y()));
		assertEquals(2, chart.getPoint());
		assertEquals(List.of("North: 9", "South: -4"), chart.getCrosshairValues());
		moveTo(chart, new Vector2f(second.x() - band * 0.2f, second.y() + 10));
		assertEquals(List.of(2), points, "the same point does not emit again");
		moveTo(chart, new Vector2f(second.x() + band * 0.7f, second.y()));
		assertEquals(3, chart.getPoint());
		ui.frame();
		UserInput.mouse(chart, KeyStatus.pressSingle, 1, chart.getPointPosition(0));
		assertEquals(List.of(0), selected);
		assertTrue(chart.isFocused());
		UserInput.mouse(chart, KeyStatus.leave, 0, chart.getPointPosition(0));
		assertEquals(-1, chart.getPoint());
		assertEquals(List.of(2, 3, 0, -1), points);
		assertTrue(chart.getCrosshairValues().isEmpty());
		ui.checkLayout();
	}

	@Test
	void numericPointsSnapToTheNearestX() {
		final Chart chart = Chart.create(new ChartModel()
				.add(ChartSeries.xy("A", new double[] { 0, 1, 2, 10 }, new double[] { 1, 2, 3, 4 }))
				.add(ChartSeries.xy("B", new double[] { 0, 10 }, new double[] { 0, 10 }))).type(ChartType.LINE);
		show(chart);
		final Vector2f one = chart.getPointPosition(1);
		final Vector2f last = chart.getPointPosition(3);
		moveTo(chart, new Vector2f(one.x() + (last.x() - one.x()) * 0.8f, one.y()));
		assertEquals(3, chart.getPoint());
		chart.setPoint(1);
		assertEquals(List.of("A: 2", "B: 1"), chart.getCrosshairValues(), "B is read between its points");
	}

	@Test
	void keysMoveTheCrosshairPointByPoint() {
		final List<Integer> points = new ArrayList<>();
		final List<Integer> selected = new ArrayList<>();
		final Chart chart = Chart.create(sales()).onPointAt(points::add).onSelect(selected::add);
		final HeadlessUi ui = show(chart);
		chart.requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(0, chart.getPoint(), "Right starts at the first point");
		ui.press("right");
		ui.press("right");
		assertEquals(2, chart.getPoint());
		assertEquals(List.of("North: 9", "South: -4"), chart.getCrosshairValues());
		ui.press("end");
		assertEquals(3, chart.getPoint());
		ui.press("right");
		assertEquals(3, chart.getPoint(), "stops at the last");
		ui.press("home");
		ui.press("left");
		assertEquals(0, chart.getPoint(), "stops at the first");
		ui.press("enter");
		assertEquals(List.of(0, 1, 2, 3, 0), points);
		assertEquals(List.of(0), selected);
	}

	// ========================================================================
	// The rest
	// ========================================================================

	@Test
	void theCodeNeverEmits() {
		final List<Object> events = new ArrayList<>();
		final ChartModel model = sales();
		final Chart chart = Chart.create(model).onPointAt(events::add).onSelect(events::add).onSeriesToggle(events::add);
		final HeadlessUi ui = show(chart);
		chart.setPoint(1);
		chart.point(2).type(ChartType.LINE).showPoints(true).area(true).smooth(true).stacked(true).yTitle("k€").xTitle("Month")
				.yRange(-10.0, 30.0).yTicks(4).yFormat(value -> (int) value + "!").legend(LegendPosition.BOTTOM);
		model.getSeries(0).setVisible(false);
		model.getSeries(1).setValues(1, 2, 3, 4);
		model.add(ChartSeries.of("West", 5, 5, 5, 5).kind(ChartType.BAR));
		ui.frame();
		assertTrue(events.isEmpty(), "events are for the user only: " + events);
		assertEquals(2, chart.getPoint());
		assertEquals(List.of("South: 3!", "West: 5!"), chart.getCrosshairValues());
		ui.checkLayout();
	}

	@Test
	void aChangeOfTheModelRedrawsTheChart() {
		final ChartModel model = sales();
		final Chart chart = Chart.create(model);
		final HeadlessUi ui = show(chart);
		ui.frame();
		model.getSeries(0).setValues(120, 180, 90, 240);
		assertEquals(250.0, chart.getYAxis().max(), 1e-9);
		final ChartSeries live = ChartSeries.of("Live");
		model.add(live);
		for (int iii = 0; iii < 30; iii++) {
			live.push(iii * 10.0, 20);
		}
		assertEquals(20, live.size(), "a live series keeps its last values");
		assertEquals(290.0, live.getY(19), 1e-9);
		assertEquals(300.0, chart.getYAxis().max(), 1e-9);
		ui.frame();
	}

	@Test
	void withoutDataTheChartSaysSo() {
		final Chart chart = Chart.create();
		final HeadlessUi ui = show(chart);
		ui.frame();
		assertEquals("No data to show", chart.getEmptyText());
		assertEquals(0, chart.getPointCount());
		chart.setPoint(0);
		assertTrue(chart.getCrosshairValues().isEmpty());
		chart.requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(-1, chart.getPoint(), "no key moves a crosshair without data, and none stays past the end of it");
		chart.setEmptyText("Nothing yet");
		assertEquals("Nothing yet", chart.getEmptyText());
		chart.getModel().add(ChartSeries.of("A", 1, 2));
		assertEquals(2, chart.getPointCount());
		ui.frame();
	}

	@Test
	void twoThousandPointsDrawQuickly() {
		final int count = 2000;
		final double[] values = new double[count];
		for (int iii = 0; iii < count; iii++) {
			values[iii] = Math.sin(iii * 0.01) * 50.0 + (iii % 7);
		}
		final ChartSeries series = ChartSeries.of("Signal", values);
		final Chart chart = Chart.create(ChartModel.of().add(series)).type(ChartType.LINE).area(true).showPoints(true);
		final HeadlessUi ui = show(chart);
		ui.frame();
		final long start = System.nanoTime();
		for (int iii = 0; iii < 20; iii++) {
			values[iii] += 1.0;
			series.setValues(values);
			ui.frame();
		}
		final long perFrame = (System.nanoTime() - start) / 20 / 1_000_000;
		assertTrue(perFrame < 50, "a frame of 2000 points takes " + perFrame + " ms");
		assertEquals(count, chart.getPointCount());
		chart.requestFocus();
		ui.frame();
		ui.press("end");
		assertEquals(count - 1, chart.getPoint());
	}

	@Test
	void aNewShapeGrowsInWhenAnimated() {
		final AtomicLong clock = new AtomicLong(1_000_000_000L);
		final ChartModel model = sales();
		final Chart chart = Chart.create(model);
		final HeadlessUi ui = show(chart);
		ThemeManager.setAnimations(true);
		ThemeManager.setAnimationClock(clock::get);
		ui.frame();
		assertFalse(chart.isGrowing(), "the first display was not animated");
		model.getSeries(1).setVisible(false);
		assertTrue(chart.isGrowing(), "a series shown or hidden grows in");
		ui.frame();
		clock.addAndGet(100_000_000L);
		ui.frame();
		assertTrue(chart.isGrowing(), "for a moment");
		clock.addAndGet(1_000_000_000L);
		ui.frame();
		assertFalse(chart.isGrowing());
		model.getSeries(0).setValues(1, 2, 3, 4);
		assertFalse(chart.isGrowing(), "new values are drawn at once");
		model.getSeries(0).setVisible(false);
		assertTrue(chart.isGrowing());
		ThemeManager.setAnimations(false);
		assertFalse(chart.isGrowing(), "never without the animations");
	}

	// ========================================================================
	// The review of the lot: theme, language, stacking, zoom, tiny ranges, listeners
	// ========================================================================

	/** The frame the chart keeps (its geometry, built for a theme, a language, a size and the insets). */
	private static Object frameOf(final Chart chart) throws ReflectiveOperationException {
		final Field field = Chart.class.getDeclaredField("frame");
		field.setAccessible(true);
		return field.get(chart);
	}

	@Test
	void aNewThemeBuildsTheChartAgain() {
		final Chart chart = Chart.create(sales());
		final HeadlessUi ui = show(chart);
		ui.frame();
		final float before = chart.getPointPosition(0).x();
		// the same theme with a bigger font: the labels of the y axis are wider, the plot starts further right
		ThemeManager.defineStyle("Chart", StyleDefinition.create().set("font-size", 30));
		assertTrue(chart.getPointPosition(0).x() > before + 5.0f, "the geometry follows the new style at once");
		ui.frame();
		assertTrue(chart.getPointPosition(0).x() > before + 5.0f);
		ThemeManager.removeStyle("Chart");
		assertEquals(before, chart.getPointPosition(0).x(), 0.5f, "and back with the old one");
	}

	@Test
	void theInsetsAreInTheKeyOfTheFrame() {
		final Chart chart = Chart.create(sales());
		final HeadlessUi ui = show(chart);
		ui.frame();
		final float before = chart.getPointPosition(0).x();
		chart.margin(30.0f);
		ui.frame();
		assertTrue(chart.getPointPosition(0).x() > before + 20.0f, "a margin moves the plot: " + before + " -> "
				+ chart.getPointPosition(0).x());
	}

	@Test
	void aNewLanguageBuildsTheChartAgain() throws ReflectiveOperationException {
		final Chart chart = Chart.create();
		final HeadlessUi ui = show(chart);
		ui.frame();
		assertEquals("No data to show", chart.getEmptyText());
		final Object english = frameOf(chart);
		ETranslate.setLanguage("FR");
		ui.frame();
		assertEquals("Aucune donnée à afficher", chart.getEmptyText());
		assertTrue(english != frameOf(chart), "the frame of the plot was built again, with the message in French");
	}

	@Test
	void everyThemeGivesTheEightColorsOfTheSeries() {
		for (final String name : List.of("light", "dark")) {
			for (int iii = 0; iii < 8; iii++) {
				assertTrue(Theme.builtin(name).style("Chart").color("series-" + iii, 0, Color.NONE) != Color.NONE,
						name + " has series-" + iii);
			}
		}
	}

	@Test
	void stackedBarsOfANumericAxisAddUpToo() {
		final Chart chart = Chart.create(new ChartModel()
				.add(ChartSeries.xy("A", new double[] { 0, 1, 2 }, new double[] { 10, 20, 5 }))
				.add(ChartSeries.xy("B", new double[] { 0, 1, 2 }, new double[] { 15, 30, 5 }))).type(ChartType.BAR).stacked(true);
		final HeadlessUi ui = show(chart);
		ui.frame();
		// the highest stack is 20 + 30
		assertTrue(chart.getYAxis().max() >= 50.0, "the axis holds the sums: " + chart.getYAxis().max());
		chart.setStacked(false);
		assertTrue(chart.getYAxis().max() < 50.0, "side by side: the highest bar " + chart.getYAxis().max());
		chart.setStacked(true);
		chart.setXRange(0.0, 1.0);
		assertTrue(chart.getYAxis().max() >= 50.0 && chart.getYAxis().max() < 60.0);
		chart.setXRange(1.5, 2.0);
		assertTrue(chart.getYAxis().max() < 20.0, "an x out of the axis is not drawn, so not counted: " + chart.getYAxis().max());
		ui.frame();
	}

	@Test
	void aZoomedLineStopsAtTheEdgesOfThePlot() {
		final List<float[]> path = List.of(new float[] { 0, 0 }, new float[] { 10, 100 }, new float[] { 20, 0 },
				new float[] { 30, 100 });
		final List<float[]> clipped = ChartScale.clip(path, 5, 25);
		assertEquals(4, clipped.size(), "the edges cut the first and the last segment");
		assertArrayEquals(new float[] { 5, 50 }, clipped.get(0), 1e-4f);
		assertArrayEquals(new float[] { 10, 100 }, clipped.get(1), 1e-4f);
		assertArrayEquals(new float[] { 20, 0 }, clipped.get(2), 1e-4f);
		assertArrayEquals(new float[] { 25, 50 }, clipped.get(3), 1e-4f);
		for (final float[] point : clipped) {
			assertTrue(point[0] >= 5 && point[0] <= 25);
		}
		final List<float[]> across = ChartScale.clip(List.of(new float[] { 0, 0 }, new float[] { 30, 30 }), 10, 20);
		assertEquals(2, across.size(), "a segment from one side to the other keeps both edges");
		assertArrayEquals(new float[] { 10, 10 }, across.get(0), 1e-4f);
		assertArrayEquals(new float[] { 20, 20 }, across.get(1), 1e-4f);
		assertTrue(ChartScale.clip(List.of(new float[] { 0, 0 }, new float[] { 4, 9 }), 5, 25).isEmpty(), "none inside");
		final List<float[]> edge = ChartScale.clip(List.of(new float[] { 5, 1 }, new float[] { 25, 2 }), 5, 25);
		assertEquals(2, edge.size(), "points on the edges stay, once");
	}

	@Test
	void aZoomedChartOfLinesDraws() {
		final double[] xs = new double[200];
		final double[] ys = new double[200];
		for (int iii = 0; iii < xs.length; iii++) {
			xs[iii] = iii;
			ys[iii] = Math.sin(iii * 0.2) * 10.0;
		}
		final Chart chart = Chart.create(new ChartModel().add(ChartSeries.xy("S", xs, ys))).type(ChartType.LINE).area(true)
				.showPoints(true).smooth(true).xRange(50.0, 80.0);
		final HeadlessUi ui = show(chart);
		ui.frame();
		assertEquals(31, chart.getPointCount());
		chart.setSmooth(false);
		ui.frame();
	}

	@Test
	void aSmoothCurveStaysBetweenItsPoints() {
		final List<float[]> points = List.of(new float[] { 0, 10 }, new float[] { 10, 10 }, new float[] { 20, 100 },
				new float[] { 30, 100 }, new float[] { 40, 0 });
		final List<float[]> curve = ChartScale.smooth(points);
		assertEquals(4 * 8 + 1, curve.size());
		for (int iii = 0; iii < curve.size(); iii++) {
			assertTrue(curve.get(iii)[1] >= 0.0f - 1e-3f && curve.get(iii)[1] <= 100.0f + 1e-3f, "no overshoot: " + curve.get(iii)[1]);
			if (iii > 0) {
				assertTrue(curve.get(iii)[0] >= curve.get(iii - 1)[0], "x grows");
			}
		}
		// the flat spans stay flat
		for (int iii = 0; iii <= 8; iii++) {
			assertEquals(10.0f, curve.get(iii)[1], 1e-3f);
		}
		assertArrayEquals(new float[] { 40, 0 }, curve.get(curve.size() - 1), 1e-6f);
	}

	@Test
	void aGapInAColumnStillBreaksTheLine() {
		final int count = 2000;
		final double[] xs = new double[count];
		final double[] ys = new double[count];
		for (int iii = 0; iii < count; iii++) {
			xs[iii] = iii;
			ys[iii] = Math.sin(iii * 0.05) * 100.0;
		}
		ys[0] = Double.NaN;
		ys[1000] = Double.NaN;
		ys[1001] = Double.NaN;
		ys[1500] = 5000.0;
		final int[] kept = ChartScale.decimate(xs, ys, 0, count - 1, 300);
		boolean gap = false;
		boolean peak = false;
		for (int iii = 0; iii < kept.length; iii++) {
			gap |= kept[iii] == 1000;
			peak |= kept[iii] == 1500;
			assertFalse(kept[iii] == 1001, "once for a run of them");
			if (iii > 0) {
				assertTrue(kept[iii] > kept[iii - 1]);
			}
		}
		assertEquals(0, kept[0], "the NaN of the first point stays");
		assertTrue(gap, "the NaN of the middle stays");
		assertTrue(peak, "the NaN of its column did not hide the highest point");
		// the lowest and the highest of the column of a first NaN are still found
		final double[] first = new double[count];
		final double[] firstX = new double[count];
		for (int iii = 0; iii < count; iii++) {
			firstX[iii] = iii;
			first[iii] = iii == 3 ? -9000.0 : iii == 4 ? 9000.0 : 1.0;
		}
		first[0] = Double.NaN;
		final int[] found = ChartScale.decimate(firstX, first, 0, count - 1, 100);
		boolean low = false;
		boolean high = false;
		for (final int index : found) {
			low |= index == 3;
			high |= index == 4;
		}
		assertTrue(low && high, "a NaN at the start of a column does not break its low and high");
	}

	@Test
	void aTinyRangeKeepsItsTicks() {
		final ChartScale.Ticks ticks = ChartScale.auto(0, 1e-11, 5);
		assertTrue(ticks.max() > ticks.min(), "the axis has a width: " + ticks.min() + " .. " + ticks.max());
		assertTrue(ticks.values().length >= 3, "and ticks: " + ticks.values().length);
		for (int iii = 1; iii < ticks.values().length; iii++) {
			assertTrue(ticks.values()[iii] > ticks.values()[iii - 1], "each tick is above the last");
		}
		assertTrue(ChartScale.decimals(ticks.step()) >= 12);
		final Chart chart = Chart.create(ChartModel.of("A", "B").add(ChartSeries.of("Tiny", 0, 1e-11))).type(ChartType.LINE);
		final HeadlessUi ui = show(chart);
		ui.frame();
		assertTrue(chart.getYAxis().max() > chart.getYAxis().min());
		assertTrue(Float.isFinite(chart.getPointPosition(1).y()));
		assertEquals(1.0e5, ChartScale.auto(0, 1.0e5, 5).max(), 1e-6, "large values are not rounded to nothing either");
	}

	@Test
	void theCrosshairLeavesWhenTheDataShrinks() {
		final ChartModel model = ChartModel.of("A", "B", "C", "D").add(ChartSeries.of("One", 1, 2, 3, 4));
		final Chart chart = Chart.create(model);
		final List<Integer> events = new ArrayList<>();
		chart.onPointAt(events::add);
		final HeadlessUi ui = show(chart);
		chart.setPoint(3);
		ui.frame();
		assertEquals(3, chart.getPoint());
		model.getSeries(0).setValues(1, 2);
		model.setCategories(List.of("A", "B"));
		ui.frame();
		assertEquals(-1, chart.getPoint(), "no crosshair past the end");
		model.getSeries(0).setValues(1, 2, 3, 4);
		model.setCategories(List.of("A", "B", "C", "D"));
		assertEquals(-1, chart.getPoint(), "and it does not come back");
		assertTrue(events.isEmpty(), "silent: no event");
	}

	@Test
	void aFixedLimitWithTheDataOnTheOtherSideKeepsTheOrderOfTheAxis() {
		final Chart chart = Chart.create(ChartModel.of("A", "B", "C").add(ChartSeries.of("One", 10, 30, 50))).type(ChartType.LINE);
		show(chart);
		chart.setYRange(100.0, null);
		assertEquals(100.0, chart.getYAxis().min(), 1e-9);
		assertTrue(chart.getYAxis().max() > 100.0, "the top is above the fixed bottom: " + chart.getYAxis().max());
		chart.setYRange(null, -100.0);
		assertEquals(-100.0, chart.getYAxis().max(), 1e-9);
		assertTrue(chart.getYAxis().min() < -100.0, "the bottom is under the fixed top: " + chart.getYAxis().min());
		chart.setYRange(20.0, null);
		assertEquals(20.0, chart.getYAxis().min(), 1e-9);
		assertTrue(chart.getYAxis().max() >= 50.0, "data on the right side still widen the top");
	}

	@Test
	void aChartThatIsGoneLeavesNoListenerInTheModel() throws ReflectiveOperationException {
		final ChartModel model = sales();
		final Field field = ChartModel.class.getDeclaredField("listeners");
		field.setAccessible(true);
		final List<?> listeners = (List<?>) field.get(model);
		Chart.create(model);
		Chart.create(model);
		assertEquals(2, listeners.size());
		for (int iii = 0; iii < 50 && !listeners.isEmpty(); iii++) {
			System.gc();
			model.getSeries(0).setValues(1, 2, 3, 4);
			Thread.onSpinWait();
		}
		assertTrue(listeners.isEmpty(), "the model forgot the charts that are gone: " + listeners.size());
		final Chart alive = Chart.create(model);
		System.gc();
		model.getSeries(0).setValues(4, 3, 2, 1);
		assertEquals(1, listeners.size(), "a chart that lives keeps its listener");
		assertEquals(alive.getModel(), model);
	}
}
