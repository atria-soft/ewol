/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.locks.LockSupport;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.meta.SelectPopup;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import test.atriasoft.ewol.EwolTestContext;

/** What a layout of what changed touches ({@link LayoutPass}), and that the widgets end where a whole layout puts them. */
class LayoutPassTest {
	/** What was measured ("m:name") and placed ("p:name") since the last clear. */
	private static final List<String> DONE = new ArrayList<>();

	/** A square that says its size, and what is done to it. */
	private static class Square extends Widget {
		private final String name;
		private float side;

		Square(final String name, final float side) {
			this.name = name;
			this.side = side;
		}

		void side(final float value) {
			this.side = value;
			requestRedraw();
			requestLayout();
		}

		@Override
		protected void measure() {
			DONE.add("m:" + this.name);
			super.measure();
			this.minSize = new Vector2f(this.side, this.side);
		}

		@Override
		protected void onLayout() {
			DONE.add("p:" + this.name);
			super.onLayout();
		}
	}

	/** A row of ewol that says what is done to it (it does not count as a container with a layout of its own). */
	private static Row row(final Widget... children) {
		final Row out = new Row();
		out.add(children);
		return out;
	}

	/** A container of an application that is as wide as a widget two levels under it. */
	private static final class Deep extends SingleContainer {
		private final Square deep;
		private final AtomicInteger measures = new AtomicInteger();

		Deep(final Square deep, final Widget content) {
			this.deep = deep;
			setContent(content);
		}

		@Override
		protected void measure() {
			this.measures.incrementAndGet();
			super.measure();
			this.minSize = new Vector2f(10.0f + this.deep.side, this.minSize.y());
		}
	}

	/** A panel that measures a widget held by another container, to know its size at once, and that keeps its own size. */
	private static final class Beside extends SingleContainer {
		private final Widget other;
		private float seen = 0.0f;

		Beside(final Widget other, final Widget content) {
			this.other = other;
			setContent(content);
		}

		@Override
		protected void measure() {
			measureChild(this.other);
			this.seen = this.other.getMeasuredMinSize().y();
			super.measure();
			this.minSize = new Vector2f(50.0f, 50.0f);
		}
	}

	private HeadlessUi ui;

	@BeforeAll
	static void start() {
		assumeFalse(Boolean.getBoolean("ewol.layout.check"), "the check lays the whole window out at each frame");
		HeadlessUi.start();
	}

	@BeforeEach
	void clear() {
		DONE.clear();
	}

	@AfterEach
	void end() {
		HeadlessUi.reset();
	}

	private void show(final Widget content) {
		this.ui = HeadlessUi.show(() -> Window.create("layout").size(800.0f, 600.0f).content(content));
		this.ui.frame();
		this.ui.frame();
		DONE.clear();
	}

	@Test
	void aWidgetThatKeepsItsSizeIsAloneInTheLayout() {
		final Square first = new Square("first", 20.0f);
		final Square second = new Square("second", 30.0f);
		show(row(first, second));
		first.side(20.0f);
		this.ui.frame();
		assertEquals(List.of("m:first", "p:first"), DONE);
		DONE.clear();
		this.ui.frame();
		assertEquals(List.of(), DONE, "nothing asked: nothing is laid out");
	}

	@Test
	void aWidgetThatGrowsMovesTheNextOnesAndNothingAboveTheFirstThatKeepsItsSize() {
		final Square first = new Square("first", 20.0f);
		final Square second = new Square("second", 30.0f);
		final Square elsewhere = new Square("elsewhere", 30.0f);
		final Row inside = row(first, second);
		inside.width(200.0f).height(100.0f);
		show(row(inside, elsewhere));
		final float before = second.getOrigin().x();
		first.side(50.0f);
		this.ui.frame();
		assertEquals(List.of("m:first", "p:first", "p:second"), DONE,
				"the second one is placed again, not measured; what is out of the fixed row is not touched");
		assertEquals(before + 30.0f, second.getOrigin().x(), 0.01f);
	}

	@Test
	void aSizeGoesUpAsFarAsItChangesOne() {
		final Square first = new Square("first", 20.0f);
		final Square last = new Square("last", 30.0f);
		show(row(row(row(first)), last));
		final float before = last.getOrigin().x();
		first.side(70.0f);
		this.ui.frame();
		assertEquals(before + 50.0f, last.getOrigin().x(), 0.01f);
		assertEquals(70.0f, first.getSize().x(), 0.01f);
		assertTrue(!DONE.contains("m:last"), "what did not change is not measured: " + DONE);
	}

	/** A row reads the stretch of a child across it, whatever its grow. */
	@Test
	void aChildThatGrowsAndStretchesFillsTheOtherAxisToo() {
		final Square child = new Square("child", 20.0f);
		child.setGrow(1.0f);
		final Row content = row(child);
		show(content);
		assertEquals(20.0f, child.getSize().y(), 0.01f);
		child.setStretch(true);
		this.ui.frame();
		assertEquals(600.0f, child.getSize().y(), 0.01f);
		assertPlaced(content);
		child.setStretch(false);
		this.ui.frame();
		assertEquals(20.0f, child.getSize().y(), 0.01f);
		assertPlaced(content);
	}

	@Test
	void severalChangesOfAFrameAreOneLayout() {
		final Square first = new Square("first", 20.0f);
		final Square second = new Square("second", 30.0f);
		show(row(first, second));
		for (int iii = 0; iii < 10; iii++) {
			first.side(40.0f + iii);
			second.side(50.0f + iii);
		}
		this.ui.frame();
		assertEquals(1, DONE.stream().filter("m:first"::equals).count(), "one measure: " + DONE);
		assertEquals(1, DONE.stream().filter("m:second"::equals).count(), "one measure: " + DONE);
		assertEquals(1, DONE.stream().filter("p:first"::equals).count(), "one placement: " + DONE);
		assertEquals(1, DONE.stream().filter("p:second"::equals).count(), "one placement: " + DONE);
	}

	@Test
	void aHiddenWidgetIsMeasuredWhenItShows() {
		final Square shown = new Square("shown", 20.0f);
		final Square inside = new Square("inside", 30.0f);
		final Row hidden = row(inside);
		hidden.setVisible(false);
		show(row(shown, hidden));
		inside.side(60.0f);
		this.ui.frame();
		this.ui.resize(700.0f, 500.0f);
		assertTrue(DONE.stream().noneMatch(it -> it.endsWith("inside")), "hidden: neither measured nor placed: " + DONE);
		DONE.clear();
		hidden.setVisible(true);
		this.ui.frame();
		assertEquals(60.0f, inside.getSize().x(), 0.01f, "the size asked while it was hidden");
		assertEquals(1, DONE.stream().filter("m:inside"::equals).count(), DONE.toString());
		DONE.clear();
		hidden.setVisible(false);
		this.ui.frame();
		assertTrue(DONE.stream().noneMatch(it -> it.endsWith("inside")), DONE.toString());
	}

	private static long measures(final String name) {
		return DONE.stream().filter(("m:" + name)::equals).count();
	}

	/** The frame that lays out, then those that measure ahead what it found hidden. */
	private void framesAhead() {
		for (int i = 0; i < 4; i++) {
			this.ui.frame();
		}
	}

	/** A page does not wait for what it hides: that is measured in the frames after it, a few at each. */
	@Test
	void whatIsHiddenIsMeasuredInTheFramesThatFollow() {
		final Row content = row(new Square("shown", 20.0f));
		final List<Row> panels = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			final Row panel = row(new Square("panel " + i, 30.0f) {
				@Override
				protected void measure() {
					super.measure();
					// longer than what a frame spends on them
					LockSupport.parkNanos(6_000_000L);
				}
			});
			panel.setVisible(false);
			panels.add(panel);
		}
		show(row(new Square("before", 10.0f)));
		framesAhead();
		DONE.clear();
		content.add(panels.toArray(Widget[]::new));
		this.ui.getWindow().setContent(content);
		assertTrue(measures("shown") >= 1, DONE.toString());
		assertEquals(0, panelsMeasured(), "the page comes without them: " + DONE);
		// one that is shown before its turn is laid out as any other, and not measured ahead after that
		panels.get(5).setVisible(true);
		this.ui.frame();
		assertEquals(1, measures("panel 5"), DONE.toString());
		assertEquals(1, panelsMeasured(), DONE.toString());
		assertEquals(30.0f, panels.get(5).getSize().x(), 0.01f);
		for (int i = 1; i <= 5; i++) {
			this.ui.frame();
			assertEquals(1 + i, panelsMeasured(), "one at each frame: " + DONE);
		}
		framesAhead();
		assertEquals(6, panelsMeasured(), "once each: " + DONE);
		assertTrue(!DONE.contains("p:panel 0"), "never placed: " + DONE);
		// one that left the window before its turn is not measured, and is when it comes back
		DONE.clear();
		panels.get(0).style("Label.title");
		this.ui.frame();
		content.remove(panels.get(0));
		framesAhead();
		assertEquals(0, measures("panel 0"), DONE.toString());
	}

	@Test
	void nothingWaitsForAWindowPutAway() {
		final List<Widget> panels = new ArrayList<>();
		for (int i = 0; i < 6; i++) {
			final Row panel = row(new Square("panel " + i, 30.0f) {
				@Override
				protected void measure() {
					super.measure();
					LockSupport.parkNanos(6_000_000L);
				}
			});
			panel.setVisible(false);
			panels.add(panel);
		}
		final Row content = row(new Square("shown", 20.0f));
		show(content);
		framesAhead();
		content.add(panels.toArray(Widget[]::new));
		this.ui.frame();
		assertTrue(LayoutPass.aheadCount() > 0, "a frame does not measure them all");
		EwolTestContext.setCurrentWindow(null);
		assertEquals(0, LayoutPass.aheadCount(), "they would be held as long as no other window is shown");
	}

	private static long panelsMeasured() {
		return DONE.stream().filter(it -> it.startsWith("m:panel")).count();
	}

	/** Its fonts are loaded then, and not at the click that shows it. */
	@Test
	void aHiddenWidgetIsMeasuredOnceAheadAndAgainForAnotherLook() {
		final Square inside = new Square("inside", 30.0f);
		final Row hidden = row(inside);
		hidden.setVisible(false);
		final Square shown = new Square("shown", 20.0f);
		DONE.clear();
		this.ui = HeadlessUi.show(() -> Window.create("ahead").size(800.0f, 600.0f).content(row(shown, hidden)));
		this.ui.frame();
		framesAhead();
		// once more when the start of the application sets its theme after the first layout
		assertTrue(measures("inside") >= 1, DONE.toString());
		DONE.clear();
		this.ui.resize(700.0f, 500.0f);
		framesAhead();
		assertTrue(measures("shown") >= 1, DONE.toString());
		assertEquals(0, measures("inside"), DONE.toString());
		assertTrue(!DONE.contains("p:inside"), "never placed: " + DONE);
		DONE.clear();
		inside.side(40.0f);
		this.ui.frame();
		assertEquals(0, measures("inside"), DONE.toString());
		inside.style("Label.title");
		framesAhead();
		assertEquals(1, measures("inside"), "another style, other fonts: " + DONE);
		DONE.clear();
		// a panel is filled while nobody sees it
		final Square late = new Square("late", 10.0f);
		hidden.add(late);
		framesAhead();
		assertEquals(1, measures("late"), DONE.toString());
		assertEquals(0, measures("inside"), DONE.toString());
		assertEquals(0, measures("shown"), DONE.toString());
		DONE.clear();
		Ewol.setUiScale(1.5f);
		try {
			framesAhead();
			assertEquals(1, measures("inside"), DONE.toString());
			assertEquals(1, measures("late"), DONE.toString());
		} finally {
			Ewol.setUiScale(1.0f);
		}
	}

	private static void rectangles(final Widget widget, final List<String> out) {
		if (!widget.isVisible()) {
			return;
		}
		out.add(widget.getClass().getSimpleName() + " " + widget.getOrigin() + " " + widget.getSize());
		for (final Widget child : widget.treeChildren()) {
			if (child != null) {
				rectangles(child, out);
			}
		}
	}

	/** The widgets are where a layout of the whole window puts them. */
	private static void assertPlaced(final Widget content) {
		final List<String> found = new ArrayList<>();
		rectangles(content, found);
		LayoutPass.whole(Ewol.getContext().getWindow());
		final List<String> expected = new ArrayList<>();
		rectangles(content, expected);
		assertEquals(String.join("\n", expected), String.join("\n", found));
	}

	private static Label labelOf(final Widget widget, final String text) {
		if (widget instanceof final Label label && text.equals(label.getText())) {
			return label;
		}
		for (final Widget child : widget.treeChildren()) {
			final Label found = child == null ? null : labelOf(child, text);
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** The message of a field wraps on its column, which the label of a row makes narrower. */
	@Test
	void theMessageOfAFormWrapsAgainWhenALabelOfItGrows() {
		final TextField name = TextField.create();
		final Form form = Form.create().row("Name", name);
		form.error(name, "A message long enough to be cut in several lines by the width of the column of the fields");
		show(Column.create().add(form.width(260.0f)));
		final float before = name.getSize().x();
		labelOf(form, "Name").setText("A longer name");
		this.ui.frame();
		this.ui.frame();
		assertNotEquals(before, name.getSize().x());
		assertPlaced(form);
	}

	/** The list of a select that is open follows its new choices. */
	@Test
	void anOpenListTakesTheSizeOfItsNewChoices() {
		show(row(new Square("shown", 20.0f)));
		final SelectPopup popup = SelectPopup.create(List.of("Red", "Green"), 0);
		popup.setAnchorPosition(new Vector2f(100.0f, 400.0f), new Vector2f(80.0f, 30.0f));
		popup.show(Ewol.getContext().getWindow());
		this.ui.frame();
		final Vector2f before = popup.getFrameSize();
		popup.setItems(List.of("Red", "Green", "Blue", "A choice that is much wider than the ones before it"));
		this.ui.frame();
		assertTrue(popup.getFrameSize().x() > before.x(), before + " then " + popup.getFrameSize());
		assertTrue(popup.getFrameSize().y() > before.y(), before + " then " + popup.getFrameSize());
	}

	@Test
	void aContainerWithItsOwnMeasureIsToldOfWhatIsDeepInIt() {
		final Square deep = new Square("deep", 20.0f);
		final Row fixed = row(deep);
		fixed.width(28.0f).height(80.0f);
		final Deep container = new Deep(deep, row(fixed));
		final Square next = new Square("next", 10.0f);
		show(row(container, next));
		final int measures = container.measures.get();
		deep.side(24.0f);
		this.ui.frame();
		assertEquals(measures + 1, container.measures.get(), "the fixed row keeps its size, the container is told all the same");
		assertEquals(34.0f, container.getSize().x(), 0.01f);
	}

	/** The container that measures it is deeper than its parent, so its turn comes first. */
	@Test
	void aWidgetMeasuredByAnotherOneThanItsParentStillMovesWhatIsBesideIt() {
		final Square inside = new Square("inside", 20.0f);
		final Square alone = new Square("alone", 10.0f);
		final Row shared = row(alone, inside);
		final Square next = new Square("next", 30.0f);
		final Square deep = new Square("deep", 5.0f);
		final Beside beside = new Beside(shared, deep);
		final Column aside = new Column();
		aside.add(shared, next);
		final Row content = row(aside, row(row(row(beside))));
		show(content);
		// the widget that asks is deeper than the one that is measured
		inside.side(90.0f);
		deep.side(6.0f);
		this.ui.frame();
		assertEquals(90.0f, beside.seen, 0.01f, "measured before the panel reads it");
		assertEquals(90.0f, inside.getSize().y(), 0.01f);
		assertPlaced(content);
		// the same size for its parent: what it holds is placed again all the same
		alone.side(40.0f);
		inside.side(60.0f);
		alone.setMinHeight(90.0f);
		deep.side(7.0f);
		this.ui.frame();
		assertPlaced(content);
		// it asks itself
		shared.setPadding(12.0f);
		deep.side(8.0f);
		this.ui.frame();
		assertPlaced(content);
		// hidden, the others take its room
		shared.setVisible(false);
		deep.side(9.0f);
		this.ui.frame();
		assertEquals(0.0f, beside.seen, 0.01f);
		assertPlaced(content);
		shared.setVisible(true);
		deep.side(10.0f);
		this.ui.frame();
		assertPlaced(content);
	}

	/** The container measures it when it is placed: its parent is told in the same frame. */
	@Test
	void aWidgetMeasuredWhileAnotherOneIsPlacedMovesWhatIsBesideIt() {
		final Square shared = new Square("shared", 20.0f);
		final Square next = new Square("next", 30.0f);
		final Column aside = new Column();
		aside.add(shared, next);
		final AtomicInteger layouts = new AtomicInteger();
		final SingleContainer beside = new SingleContainer() {
			@Override
			protected void onLayout() {
				layouts.incrementAndGet();
				if (this.size.x() > 60.0f && shared.side < 70.0f) {
					shared.side(70.0f);
				}
				measureChild(shared);
				super.onLayout();
			}
		};
		final Square inside = new Square("inside", 50.0f);
		beside.setContent(inside);
		final Row content = row(aside, beside);
		show(content);
		inside.side(80.0f);
		this.ui.frame();
		assertEquals(70.0f, shared.getSize().y(), 0.01f);
		assertPlaced(content);
		final int before = layouts.get();
		inside.side(80.0f);
		this.ui.frame();
		assertEquals(before + 1, layouts.get(), "nothing changed: one layout");
	}

	@Test
	void aChangeMadeByATimerIsLaidOutInItsFrame() {
		final Square first = new Square("first", 20.0f);
		show(row(first));
		final Subscription timer = Ewol.every(Duration.ZERO, () -> {
			if (first.side < 40.0f) {
				first.side(40.0f);
			}
		});
		this.ui.frame();
		timer.unsubscribe();
		assertEquals(40.0f, first.getSize().x(), 0.01f);
	}

	@Test
	void aWidgetTakenOutOrOfAnotherWindowIsForgotten() {
		final Square first = new Square("first", 20.0f);
		final Square second = new Square("second", 20.0f);
		final Row row = row(first, second);
		show(row);
		first.side(40.0f);
		row.remove(first);
		first.side(50.0f);
		this.ui.frame();
		assertTrue(DONE.stream().noneMatch(it -> it.endsWith("first")), "out of the window: " + DONE);
		second.side(30.0f);
		show(new Square("other", 10.0f));
		assertNotEquals(null, this.ui.frame());
		assertTrue(DONE.stream().noneMatch(it -> it.endsWith("second")), "in a window put away: " + DONE);
	}

	/** A window is laid out whole when it takes its content: what the shown one waits for stays. */
	@Test
	void aWindowBuiltInTheSameEventForgetsNothingOfTheOneShown() {
		final Square first = new Square("first", 20.0f);
		final Row content = row(first, new Square("second", 30.0f));
		show(content);
		final SelectPopup popup = SelectPopup.create(List.of("Red", "Green"), 0);
		popup.setAnchorPosition(new Vector2f(100.0f, 400.0f), new Vector2f(80.0f, 30.0f));
		popup.show(Ewol.getContext().getWindow());
		this.ui.frame();
		final Vector2f before = popup.getFrameSize();
		first.side(70.0f);
		popup.setItems(List.of("Red", "Green", "Blue", "A choice that is much wider than the ones before it"));
		final Square other = new Square("other", 10.0f);
		final Window built = Window.create("built").size(400.0f, 300.0f).content(row(other));
		other.side(15.0f);
		LayoutPass.whole(built);
		assertEquals(15.0f, other.getSize().x(), 0.01f);
		this.ui.frame();
		assertEquals(70.0f, first.getSize().x(), 0.01f);
		assertTrue(popup.getFrameSize().x() > before.x(), before + " then " + popup.getFrameSize());
		assertPlaced(content);
		// a layout of the window shown serves its own requests
		DONE.clear();
		first.side(80.0f);
		LayoutPass.whole(this.ui.getWindow());
		assertEquals(1, measures("first"), DONE.toString());
		this.ui.frame();
		assertEquals(1, measures("first"), DONE.toString());
	}

	/** A widget that asks for its layout each time it is laid out, so many times. */
	private static final class Restless extends Widget {
		private int layouts = 0;
		private int left;

		Restless(final int left) {
			this.left = left;
		}

		@Override
		protected void onLayout() {
			super.onLayout();
			this.layouts++;
			if (this.left > 0) {
				this.left--;
				requestLayout();
			}
		}
	}

	@Test
	void aWidgetThatAsksFromItsOwnLayoutIsNamedOnce() {
		assertTrue(Ewol.isDebug(), "the tests run with the assertions on");
		final Logger logger = (Logger) LoggerFactory.getLogger(LayoutPass.class);
		final ListAppender<ILoggingEvent> logged = new ListAppender<>();
		logged.start();
		logger.addAppender(logged);
		try {
			final Restless calm = new Restless(6);
			final Restless restless = new Restless(Integer.MAX_VALUE);
			restless.setId("the-restless-one");
			show(row(calm, restless));
			final int before = restless.layouts;
			for (int iii = 0; iii < 5; iii++) {
				this.ui.frame();
			}
			assertEquals(5 * 8, restless.layouts - before, "so many layouts a frame, not one without end");
			final List<String> warnings = logged.list.stream().filter(it -> it.getLevel() == Level.WARN)
					.map(ILoggingEvent::getFormattedMessage).toList();
			assertEquals(1, warnings.size(), "once, and not the one that stops: " + warnings);
			assertTrue(warnings.get(0).contains("Restless 'the-restless-one'"), warnings.toString());
			assertTrue(warnings.get(0).contains("onLayout()"), warnings.toString());
		} finally {
			logger.detachAppender(logged);
		}
	}

	/** A container whose measure, or whose layout, throws for as long as it is told to. */
	private static final class Fragile extends SingleContainer {
		private boolean measureThrows = false;
		private boolean layoutThrows = false;

		Fragile(final Widget content) {
			setContent(content);
		}

		@Override
		protected void measure() {
			if (this.measureThrows) {
				throw new IllegalStateException("broken measure (expected by the test)");
			}
			super.measure();
		}

		@Override
		protected void onLayout() {
			if (this.layoutThrows) {
				throw new IllegalStateException("broken layout (expected by the test)");
			}
			super.onLayout();
		}
	}

	@Test
	void aMeasureThatThrowsKeepsNoOtherWidgetFromItsLayout() {
		final Square inside = new Square("inside", 10.0f);
		final Fragile fragile = new Fragile(row(inside));
		final Square first = new Square("first", 20.0f);
		final Square hidden = new Square("hidden", 5.0f);
		hidden.setVisible(false);
		// the fragile one is deeper: its turn comes first
		final Row content = row(row(row(row(fragile))), row(first, hidden), new Square("last", 30.0f));
		show(content);
		fragile.measureThrows = true;
		inside.side(50.0f);
		first.side(70.0f);
		assertEquals("broken measure (expected by the test)",
				assertThrows(IllegalStateException.class, () -> this.ui.frame()).getMessage());
		assertEquals(70.0f, first.getSize().x(), 0.01f, "laid out in the frame of the error");
		// it is not tried again at each frame, nor when what is around it changes
		this.ui.frame();
		first.side(75.0f);
		this.ui.frame();
		assertEquals(75.0f, first.getSize().x(), 0.01f);
		// with a change under it, it is; the others are laid out then too
		inside.side(50.0f);
		first.side(80.0f);
		assertThrows(IllegalStateException.class, () -> this.ui.frame());
		assertEquals(80.0f, first.getSize().x(), 0.01f);
		// the change under it is not one of size for its row: it is told all the same
		fragile.measureThrows = false;
		inside.side(50.0f);
		this.ui.frame();
		assertEquals(50.0f, inside.getSize().x(), 0.01f);
		assertPlaced(content);
	}

	@Test
	void aLayoutThatThrowsKeepsNoOtherWidgetFromItsPlace() {
		final Square inside = new Square("inside", 10.0f);
		final Fragile fragile = new Fragile(row(inside));
		final Square first = new Square("first", 20.0f);
		final Row fixed = row(first);
		fixed.width(100.0f).height(100.0f);
		// the fragile one is placed first
		final Row content = row(fragile, row(row(row(fixed))));
		show(content);
		fragile.layoutThrows = true;
		inside.side(50.0f);
		first.side(70.0f);
		assertThrows(IllegalStateException.class, () -> this.ui.frame());
		assertEquals(70.0f, first.getSize().x(), 0.01f, "placed in the frame of the error");
		this.ui.frame();
		fragile.layoutThrows = false;
		inside.side(50.0f);
		this.ui.frame();
		assertPlaced(content);
	}

	@Test
	void aWholeLayoutThatThrowsLaysOutTheOtherWidgets() {
		final Fragile fragile = new Fragile(new Square("inside", 10.0f));
		final Square first = new Square("first", 20.0f);
		final Row content = row(fragile, first);
		show(content);
		first.side(70.0f);
		fragile.measureThrows = true;
		assertThrows(IllegalStateException.class, () -> LayoutPass.whole(this.ui.getWindow()));
		this.ui.frame();
		assertEquals(70.0f, first.getSize().x(), 0.01f);
		fragile.measureThrows = false;
		fragile.requestLayout();
		this.ui.frame();
		assertPlaced(content);
	}

	@Test
	void aDecoratedLabelHasTheSizeOfItsFontFromTheFirstFrame() {
		final SvgLabel label = SvgLabel.create("A title").fontSize(24.0f);
		final Row row = row(label);
		show(row);
		final Vector2f first = label.getSize();
		label.requestLayout();
		this.ui.frame();
		assertEquals(first.y(), label.getSize().y(), 0.01f);
		label.setFontSize(0.0f);
		this.ui.frame();
		assertTrue(label.getSize().y() < first.y(), "back to the default font: " + label.getSize());
	}

	@Test
	void aDialogFollowsWhatItHolds() {
		final Square under = new Square("under", 20.0f);
		show(row(under));
		final Square inside = new Square("inside", 120.0f);
		final Popup popup = new Popup();
		popup.setContent(inside);
		this.ui.getWindow().showPopup(popup);
		this.ui.frame();
		DONE.clear();
		inside.side(200.0f);
		this.ui.frame();
		assertEquals(200.0f, inside.getSize().x(), 0.01f);
		assertEquals(400.0f, inside.getOrigin().x() + inside.getSize().x() / 2.0f, 1.0f, "still in the middle of the window");
		assertTrue(DONE.stream().noneMatch(it -> it.endsWith("under")), "what is under it is not touched: " + DONE);
	}
}
