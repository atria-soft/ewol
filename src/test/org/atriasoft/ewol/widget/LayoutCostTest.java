/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.management.ManagementFactory;
import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.gale.context.GaleContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * What a change of a widget costs in a window of some hundreds of them: how many labels are measured, placed and built
 * again in a frame, run as the loop of gale runs it (its queue, then the frame of ewol).
 */
class LayoutCostTest {
	private static final int PANELS = 8;
	private static final int HIDDEN_PANELS = 4;
	private static final int ROWS = 10;
	private static final int CELLS = 5;
	private static final int FRAMES = 200;

	private static int measures = 0;
	private static int placements = 0;
	private static int redraws = 0;

	/** A label that counts what is done to it. */
	private static final class Probe extends Label {
		Probe(final String text) {
			super(text);
		}

		@Override
		protected void measure() {
			measures++;
			super.measure();
		}

		@Override
		protected void onLayout() {
			placements++;
			super.onLayout();
		}

		@Override
		protected void onRegenerateDisplay() {
			redraws += isRedrawNeeded() ? 1 : 0;
			super.onRegenerateDisplay();
		}
	}

	/** A panel (it draws a background) that counts what is done to it. */
	private static final class Panel extends Box {
		@Override
		protected void measure() {
			measures++;
			super.measure();
		}

		@Override
		protected void onLayout() {
			placements++;
			super.onLayout();
		}

		@Override
		protected void onRegenerateDisplay() {
			redraws += isRedrawNeeded() ? 1 : 0;
			super.onRegenerateDisplay();
		}
	}

	private final List<Probe> labels = new ArrayList<>();
	private final List<Probe> hidden = new ArrayList<>();
	private HeadlessUi ui;

	private Widget panel(final List<Probe> into) {
		final Column rows = new Column();
		for (int row = 0; row < ROWS; row++) {
			final Row line = new Row();
			for (int cell = 0; cell < CELLS; cell++) {
				final Probe label = new Probe("1234");
				into.add(label);
				line.add(label);
			}
			rows.add(line);
		}
		return new Panel().content(rows);
	}

	@BeforeEach
	void show() {
		HeadlessUi.start();
		final Row panels = new Row();
		for (int iii = 0; iii < PANELS; iii++) {
			panels.add(panel(this.labels));
		}
		for (int iii = 0; iii < HIDDEN_PANELS; iii++) {
			panels.add(panel(this.hidden).visible(false));
		}
		this.ui = HeadlessUi.show(() -> Window.create("cost").size(2400.0f, 700.0f).content(panels));
		// the queue of gale is served once a frame, as its loop does, and not at each request
		this.ui.delayGaleGrab(true);
		GaleContext.getContext().operatingSystemResize(new Vector2f(2400.0f, 700.0f));
		frame();
		frame();
	}

	@AfterEach
	void end() {
		GaleContext.getContext().operatingSystemResize(Vector2f.ZERO);
		this.ui.delayGaleGrab(false);
		HeadlessUi.reset();
	}

	/** A turn of the loop of gale: what is queued, then the frame of ewol. */
	private void frame() {
		this.ui.applyGaleGrab();
		Ewol.getContext().onRegenerateDisplay(GaleContext.getContext());
	}

	/** Play a change at each frame, and tell what a frame cost. */
	private double[] cost(final String name, final IntConsumer change) {
		for (int iii = 0; iii < 20; iii++) {
			change.accept(iii);
			frame();
		}
		measures = 0;
		placements = 0;
		redraws = 0;
		final com.sun.management.ThreadMXBean threads = (com.sun.management.ThreadMXBean) ManagementFactory.getThreadMXBean();
		final long bytes = threads.getCurrentThreadAllocatedBytes();
		final long start = System.nanoTime();
		for (int iii = 0; iii < FRAMES; iii++) {
			change.accept(iii);
			frame();
		}
		final double micros = (System.nanoTime() - start) / 1000.0 / FRAMES;
		final double kilobytes = (threads.getCurrentThreadAllocatedBytes() - bytes) / 1024.0 / FRAMES;
		final double[] out = { (double) measures / FRAMES, (double) placements / FRAMES,
				(double) redraws / FRAMES };
		System.out.printf("LAYOUT-COST %-34s measured %6.1f, placed %6.1f, drawn again %6.1f, %7.0f us, %6.0f kB%n",
				name, out[0], out[1], out[2], micros, kilobytes);
		return out;
	}

	/** The most a change may cost: what it touches, and not the 400 labels of the window. */
	private void costsAtMost(
			final String name,
			final double mostMeasured,
			final double mostPlaced,
			final double mostRedrawn,
			final IntConsumer change) {
		final double[] cost = cost(name, change);
		assertTrue(cost[0] <= mostMeasured, name + ": " + cost[0] + " measures a frame, " + mostMeasured + " at most");
		assertTrue(cost[1] <= mostPlaced, name + ": " + cost[1] + " placements a frame, " + mostPlaced + " at most");
		assertTrue(cost[2] <= mostRedrawn, name + ": " + cost[2] + " drawings a frame, " + mostRedrawn + " at most");
	}

	@Test
	void aChangeCostsWhatItTouches() {
		costsAtMost("nothing changes", 0, 0, 0, frame -> {});
		// the label, and its panel (it measures its children itself, so it is always told)
		costsAtMost("a text of the same size", 2, 2, 2,
				frame -> this.labels.get(57).setText(frame % 2 == 0 ? "1243" : "1234"));
		// the panels after it move for real
		costsAtMost("a text of another size", 2, PANELS * (ROWS * CELLS + 1), PANELS * (ROWS * CELLS + 1),
				frame -> this.labels.get(57).setText(frame % 2 == 0 ? "12345" : "1234"));
		// the labels after it in its row take its room
		costsAtMost("a label shown and hidden", 2, CELLS + 1, CELLS + 1,
				frame -> this.labels.get(57).setVisible(frame % 2 == 0));
		costsAtMost("ten texts of the same size", 10 + PANELS, 10 + PANELS, 10 + PANELS, frame -> {
			for (int iii = 0; iii < 10; iii++) {
				this.labels.get(iii * 31).setText(frame % 2 == 0 ? "1243" : "1234");
			}
		});
		costsAtMost("a text in a hidden panel", 0, 0, 0,
				frame -> this.hidden.get(57).setText(frame % 2 == 0 ? "12345" : "1234"));
	}
}
