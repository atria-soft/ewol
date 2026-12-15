/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.internal.OverlayMotion;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.Contrast;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.ScrollView;
import org.atriasoft.ewol.widget.Spacer;
import org.atriasoft.ewol.widget.TabView;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.PopoverPosition;
import org.atriasoft.ewol.widget.tour.Tour;
import org.atriasoft.ewol.widget.tour.TourStep;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

/**
 * The tour: steps by widget, by id and centred, the card beside the target and following it, the buttons, the keys,
 * the events (only on a user action), the modality, {@code beforeShow} and the warning of a missing target.
 */
class TourTest {
	private final ListAppender<ILoggingEvent> appender = new ListAppender<>();
	private Logger logger;
	private Button first;
	private Button second;
	private final AtomicInteger firstClicks = new AtomicInteger();

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@BeforeEach
	void attach() {
		this.logger = (Logger) LoggerFactory.getLogger(Tour.class);
		this.appender.start();
		this.logger.addAppender(this.appender);
		this.logger.setLevel(Level.WARN);
	}

	@AfterEach
	void tearDown() {
		this.logger.detachAppender(this.appender);
		this.appender.stop();
		ThemeManager.setAnimations(false);
		HeadlessUi.reset();
	}

	private HeadlessUi show() {
		this.first = Button.create("First", () -> this.firstClicks.incrementAndGet()).id("first");
		this.second = Button.create("Second").id("second");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tour").size(800, 600)
				.content(Column.of(Row.of(this.first, Spacer.flex()), Spacer.flex(), Row.of(Spacer.flex(), this.second))));
		ui.frame();
		ui.frame();
		return ui;
	}

	private static Button button(final HeadlessUi ui, final String id) {
		return ui.findById(Button.class, id);
	}

	private static boolean shown(final HeadlessUi ui, final String id) {
		return ui.findAll(Button.class, (final Button found) -> id.equals(found.getId())).size() > 0;
	}

	private static Label label(final HeadlessUi ui, final String text) {
		return ui.find(Label.class, (final Label found) -> text.equals(found.getText()));
	}

	private List<String> warnings() {
		final List<String> found = new ArrayList<>();
		for (final ILoggingEvent event : this.appender.list) {
			if (event.getLevel() == Level.WARN) {
				found.add(event.getFormattedMessage());
			}
		}
		return found;
	}

	private static Tour threeSteps() {
		return Tour.create().step(TourStep.at("first").title("One").text("The first button"))
				.step(TourStep.centered().title("Two").text("In the middle"))
				.step(TourStep.at("second").title("Three").text("The last one"));
	}

	@Test
	void aTourWithoutStepDoesNotStart() {
		final HeadlessUi ui = show();
		assertThrows(IllegalStateException.class, () -> Tour.create().start(ui.getWindow()));
	}

	@Test
	void stepsKnowTheirTargetByWidgetAndById() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.at(this.first).title("ByWidget")).step(TourStep.at("second").title("ById"));
		tour.start(ui.getWindow());
		ui.frame();
		assertTrue(tour.isRunning());
		assertEquals(0, tour.getCurrent());
		final Label title = label(ui, "ByWidget");
		// the card is beside the first button (which is at the top left): below it
		assertTrue(title.getOrigin().y() + title.getSize().y() <= this.first.getOrigin().y() + 1.0f, "the card is under its target");
		assertTrue(warnings().isEmpty());
		tour.next();
		ui.frame();
		ui.frame();
		final Label other = label(ui, "ById");
		// the second button is at the bottom right: the card is above it
		assertTrue(other.getOrigin().y() >= this.second.getOrigin().y() + this.second.getSize().y() - 1.0f, "the card is over its target");
		assertTrue(warnings().isEmpty());
	}

	@Test
	void theCardStaysInsideTheWindowAndFollowsTheTarget() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.at("first").title("Follow").text("Look"));
		tour.start(ui.getWindow());
		ui.frame();
		ui.frame();
		final Label title = label(ui, "Follow");
		final float before = title.getOrigin().y();
		final float beforeX = title.getOrigin().x();
		assertTrue(title.getOrigin().x() >= 0.0f);
		assertTrue(title.getOrigin().x() + title.getSize().x() <= 800.5f);
		ui.resize(800, 400);
		ui.frame();
		ui.frame();
		ui.frame();
		final Label moved = label(ui, "Follow");
		assertTrue(Math.abs(moved.getOrigin().y() - before) > 100.0f, "the card went with the target");
		assertEquals(beforeX, moved.getOrigin().x(), 1.0f);
		assertTrue(moved.getOrigin().y() + moved.getSize().y() <= this.first.getOrigin().y() + 1.0f, "still under its target");
		assertTrue(moved.getOrigin().y() + moved.getSize().y() <= 400.5f);
	}

	@Test
	void aCentredStepHasItsCardInTheMiddle() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.centered().title("Welcome").text("Hello"));
		tour.start(ui.getWindow());
		ui.frame();
		ui.frame();
		final Label title = label(ui, "Welcome");
		final Vector2f centre = new Vector2f(title.getOrigin().x() + title.getSize().x() / 2.0f, title.getOrigin().y());
		assertTrue(centre.x() > 250.0f && centre.x() < 550.0f, "centred sideways");
		assertTrue(centre.y() > 150.0f && centre.y() < 550.0f, "centred high");
		assertTrue(warnings().isEmpty(), "a centred step is not a missing target");
	}

	@Test
	void aMissingTargetCentresTheStepWithOneWarning() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.at("nothing").title("Lost").text("Nowhere"));
		tour.start(ui.getWindow());
		ui.frame();
		ui.frame();
		ui.frame();
		final Label title = label(ui, "Lost");
		assertTrue(title.getOrigin().x() > 200.0f && title.getOrigin().x() < 600.0f, "shown centred");
		assertEquals(1, warnings().size(), "one warning: " + warnings());
	}

	@Test
	void theButtonsFollowThePlaceOfTheStep() {
		final HeadlessUi ui = show();
		final Tour tour = threeSteps();
		tour.start(ui.getWindow());
		ui.frame();
		assertTrue(shown(ui, "ewol-tour-skip"));
		assertFalse(shown(ui, "ewol-tour-previous"), "no Previous on the first step");
		assertEquals("Next", button(ui, "ewol-tour-next").getText());
		tour.next();
		ui.frame();
		assertTrue(shown(ui, "ewol-tour-previous"));
		tour.next();
		ui.frame();
		assertFalse(shown(ui, "ewol-tour-skip"), "no Skip on the last step");
		assertEquals("Finish", button(ui, "ewol-tour-next").getText());
	}

	@Test
	void nextTextReplacesTheLabelOfTheButton() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.centered().title("A").nextText("Go on")).step(TourStep.centered().title("B"));
		tour.start(ui.getWindow());
		ui.frame();
		assertEquals("Go on", button(ui, "ewol-tour-next").getText());
	}

	@Test
	void nextHasTheFocusWhenAStepShows() {
		final HeadlessUi ui = show();
		final Tour tour = threeSteps();
		tour.start(ui.getWindow());
		ui.frame();
		assertSame(button(ui, "ewol-tour-next"), ui.getFocusedWidget());
		tour.next();
		ui.frame();
		assertSame(button(ui, "ewol-tour-next"), ui.getFocusedWidget());
	}

	@Test
	void buttonsAndKeysEmitTheEvents() {
		final HeadlessUi ui = show();
		final Tour tour = threeSteps();
		final List<Integer> changes = new ArrayList<>();
		final List<Integer> skips = new ArrayList<>();
		final AtomicInteger finishes = new AtomicInteger();
		tour.onStepChange((final int index) -> changes.add(index));
		tour.onSkip((final int index) -> skips.add(index));
		tour.onFinish(() -> finishes.incrementAndGet());
		tour.start(ui.getWindow());
		ui.frame();
		ui.click(button(ui, "ewol-tour-next"));
		ui.frame();
		assertEquals(List.of(1), changes);
		ui.press("right");
		ui.frame();
		assertEquals(List.of(1, 2), changes);
		ui.press("right");
		ui.frame();
		assertEquals(List.of(1, 2), changes, "Right on the last step does nothing");
		ui.press("left");
		ui.frame();
		assertEquals(List.of(1, 2, 1), changes);
		ui.click(button(ui, "ewol-tour-previous"));
		ui.frame();
		assertEquals(0, tour.getCurrent());
		assertEquals(List.of(1, 2, 1, 0), changes);
		tour.goTo(2);
		ui.frame();
		ui.click(button(ui, "ewol-tour-next"));
		ui.frame();
		assertEquals(1, finishes.get());
		assertFalse(tour.isRunning());
		assertTrue(skips.isEmpty());
		assertFalse(shown(ui, "ewol-tour-next"));
	}

	@Test
	void skipCrossAndEscapeSayWhereTheyLeft() {
		final HeadlessUi ui = show();
		final Tour tour = threeSteps();
		final List<Integer> skips = new ArrayList<>();
		final AtomicInteger finishes = new AtomicInteger();
		tour.onSkip((final int index) -> skips.add(index));
		tour.onFinish(() -> finishes.incrementAndGet());
		tour.start(ui.getWindow());
		ui.frame();
		ui.click(button(ui, "ewol-tour-skip"));
		ui.frame();
		assertFalse(tour.isRunning());
		tour.start(1);
		ui.frame();
		ui.click(button(ui, "ewol-tour-close"));
		ui.frame();
		tour.start(2);
		ui.frame();
		ui.press("escape");
		ui.frame();
		assertEquals(List.of(0, 1, 2), skips);
		assertEquals(0, finishes.get());
		assertFalse(tour.isRunning());
	}

	@Test
	void escapeCanBeTurnedOff() {
		final HeadlessUi ui = show();
		final Tour tour = threeSteps().closeOnEscape(false);
		tour.start(ui.getWindow());
		ui.frame();
		ui.press("escape");
		ui.frame();
		assertTrue(tour.isRunning());
		assertTrue(shown(ui, "ewol-tour-next"));
	}

	@Test
	void callsFromCodeEmitNothing() {
		final HeadlessUi ui = show();
		final Tour tour = threeSteps();
		final AtomicInteger events = new AtomicInteger();
		tour.onStepChange((final int index) -> events.incrementAndGet());
		tour.onSkip((final int index) -> events.incrementAndGet());
		tour.onFinish(() -> events.incrementAndGet());
		tour.start(ui.getWindow());
		ui.frame();
		tour.next();
		tour.previous();
		tour.goTo(2);
		assertEquals(2, tour.getCurrent());
		tour.next();
		assertEquals(2, tour.getCurrent(), "next on the last step stays there");
		tour.close();
		ui.frame();
		assertFalse(tour.isRunning());
		assertEquals(-1, tour.getCurrent());
		tour.start(1);
		ui.frame();
		assertEquals(1, tour.getCurrent());
		tour.close();
		assertEquals(0, events.get());
		assertThrows(IllegalArgumentException.class, () -> tour.goTo(9));
	}

	@Test
	void theTourIsModal() {
		final HeadlessUi ui = show();
		final Tour tour = threeSteps();
		tour.start(ui.getWindow());
		ui.frame();
		assertThrows(AssertionError.class, () -> ui.click(this.first), "the tour takes the click");
		ui.click(this.first.getOrigin().add(this.first.getSize().multiply(0.5f)));
		ui.frame();
		assertEquals(0, this.firstClicks.get(), "a click on the target does nothing");
		ui.click(new Vector2f(400.0f, 300.0f));
		ui.frame();
		assertTrue(tour.isRunning());
		assertEquals(0, tour.getCurrent());
		ui.press("tab");
		ui.frame();
		final Button focused = (Button) ui.getFocusedWidget();
		assertTrue(focused.getId().startsWith("ewol-tour-"), "the focus stays in the card: " + focused.getId());
		tour.close();
		ui.frame();
		ui.click(this.first);
		ui.frame();
		assertEquals(1, this.firstClicks.get(), "the window works again once the tour is closed");
	}

	@Test
	void beforeShowRunsBeforeTheTargetIsLooked() {
		final HeadlessUi ui = show();
		final List<String> order = new ArrayList<>();
		final Tour tour = Tour.create().step(TourStep.at("second").title("S").beforeShow(() -> {
			order.add("before");
			this.second.setVisible(true);
		}));
		tour.start(ui.getWindow());
		ui.frame();
		assertEquals(List.of("before"), order);
		tour.close();
		this.second.setVisible(false);
		ui.frame();
		final Tour revealing = Tour.create().step(TourStep.at("second").title("Revealed").beforeShow(() -> this.second.setVisible(true)));
		revealing.start(ui.getWindow());
		ui.frame();
		ui.frame();
		ui.frame();
		assertTrue(warnings().isEmpty(), "the target showed in beforeShow: " + warnings());
	}

	@Test
	void theCardGlidesBetweenStepsWhenAnimationsAreOn() {
		final HeadlessUi ui = show();
		ThemeManager.setAnimations(true);
		final Tour tour = Tour.create().step(TourStep.at("first").title("Glide").text("a")).step(TourStep.at("second").title("Glide2").text("b"));
		tour.start(ui.getWindow());
		ui.frame();
		ui.frame();
		final float startY = label(ui, "Glide").getOrigin().y();
		tour.next();
		ui.frame();
		final float justAfter = label(ui, "Glide2").getOrigin().y();
		ui.waitFor(Duration.ofMillis(400));
		ui.frame();
		ui.frame();
		final float end = label(ui, "Glide2").getOrigin().y();
		assertTrue(Math.abs(end - startY) > 100.0f, "the card went to the other target");
		assertTrue(Math.abs(justAfter - end) > 10.0f, "it was still on its way one frame after the step");
	}

	@Test
	void theCardPositionCanBeForced() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.at("second").title("Left").position(PopoverPosition.LEFT));
		tour.start(ui.getWindow());
		ui.frame();
		ui.frame();
		final Label title = label(ui, "Left");
		assertTrue(title.getOrigin().x() + title.getSize().x() <= this.second.getOrigin().x() + 1.0f, "left of its target");
	}

	@Test
	void aRunningTourFollowsTheListOfSteps() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.centered().title("One"));
		tour.start(ui.getWindow());
		ui.frame();
		tour.step(TourStep.centered().title("Two"));
		ui.frame();
		assertEquals(2, tour.getStepCount());
		assertTrue(shown(ui, "ewol-tour-next"));
		assertEquals("Next", button(ui, "ewol-tour-next").getText());
	}

	private HeadlessUi showContent(final Widget content, final float width, final float height) {
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Tour").size(width, height).content(content));
		ui.frame();
		ui.frame();
		return ui;
	}

	private static float area(final float[] rect) {
		return Math.max(0.0f, rect[2] - rect[0]) * Math.max(0.0f, rect[3] - rect[1]);
	}

	private static float overlap(final float[] one, final float[] other) {
		return area(new float[] { Math.max(one[0], other[0]), Math.max(one[1], other[1]), Math.min(one[2], other[2]), Math.min(one[3], other[3]) });
	}

	private static float[] frameOf(final Widget widget) {
		return new float[] { widget.getOrigin().x(), widget.getOrigin().y(), widget.getOrigin().x() + widget.getSize().x(),
				widget.getOrigin().y() + widget.getSize().y() };
	}

	private static void assertInside(final float[] inner, final float[] outer, final String what) {
		assertTrue(inner[0] >= outer[0] - 0.5f && inner[1] >= outer[1] - 0.5f && inner[2] <= outer[2] + 0.5f && inner[3] <= outer[3] + 0.5f,
				what + " " + Arrays.toString(inner) + " is not inside " + Arrays.toString(outer));
	}

	@Test
	void aTargetShownByBeforeShowIsFoundOnceLaidOut() {
		final Button deep = Button.create("Deep").id("deep");
		final TabView tabs = TabView.create();
		tabs.addTab("One", Label.create("the first page"));
		tabs.addTab("Two", Column.of(Label.create("the second page"), deep));
		final HeadlessUi ui = showContent(tabs, 800, 600);
		final Tour tour = Tour.create().step(TourStep.at("deep").title("Deep").beforeShow(() -> tabs.select(1)));
		tour.start(ui.getWindow());
		for (int i = 0; i < 5; i++) {
			ui.frame();
		}
		assertTrue(warnings().isEmpty(), "the target was laid out once the page showed: " + warnings());
		final Tour.Drawn drawn = tour.getDrawn();
		assertTrue(drawn != null && drawn.hole() != null, "a hole around the target");
		assertInside(frameOf(deep), drawn.hole(), "the target");
	}

	@Test
	void aTargetThatNeverGetsASizeWarnsOnceAndCentres() {
		final Button never = Button.create("Never").id("never");
		final Column content = Column.of(this.first = Button.create("First").id("first"), Spacer.flex());
		final HeadlessUi ui = showContent(content, 800, 600);
		final Tour tour = Tour.create().step(TourStep.at("never").title("Never").beforeShow(() -> content.add(never)));
		never.setVisible(false);
		tour.start(ui.getWindow());
		for (int i = 0; i < 6; i++) {
			ui.frame();
		}
		assertEquals(1, warnings().size(), "one warning: " + warnings());
		assertTrue(tour.getDrawn().hole() == null, "centred, no hole");
	}

	/** A column with a button and a target of no size (shown, but laid out at 0x0) the tour is asked to point at. */
	private HeadlessUi showWithAnEmptyTarget(final Spacer late) {
		final Column content = Column.of(this.first = Button.create("First").id("first"), late, Spacer.flex());
		return showContent(content, 800, 600);
	}

	@Test
	void aTargetWithoutSizeIsLookedUpAgainEachFrameUntilItHasOne() {
		final Spacer late = Spacer.create().id("late").maxSize(0.0f, 0.0f);
		final HeadlessUi ui = showWithAnEmptyTarget(late);
		final Tour tour = Tour.create().step(TourStep.at("late").title("Late"));
		tour.start(ui.getWindow());
		for (int i = 0; i < 6; i++) {
			ui.frame();
		}
		assertTrue(warnings().isEmpty(), "still waiting for a size, no warning: " + warnings());
		assertTrue(tour.getDrawn().hole() == null, "no hole while the target has no size");
		late.clearMaxSize().minSize(120.0f, 40.0f);
		for (int i = 0; i < 4; i++) {
			ui.frame();
		}
		assertTrue(warnings().isEmpty(), "the target got its size: " + warnings());
		final Tour.Drawn drawn = tour.getDrawn();
		assertTrue(drawn != null && drawn.hole() != null, "a hole around the target once it has a size");
		assertInside(frameOf(late), drawn.hole(), "the target");
	}

	@Test
	void aTargetThatStaysWithoutSizeIsGivenUpAfterTenFramesWithOneWarning() {
		final Spacer late = Spacer.create().id("late").maxSize(0.0f, 0.0f);
		final HeadlessUi ui = showWithAnEmptyTarget(late);
		final Tour tour = Tour.create().step(TourStep.at("late").title("Late"));
		tour.start(ui.getWindow());
		for (int i = 0; i < 7; i++) {
			ui.frame();
		}
		assertTrue(warnings().isEmpty(), "under ten frames, the tour still waits: " + warnings());
		for (int i = 0; i < 8; i++) {
			ui.frame();
		}
		assertEquals(1, warnings().size(), "one warning once given up: " + warnings());
		assertTrue(tour.getDrawn().hole() == null, "centred, no hole");
		assertTrue(label(ui, "Late") != null, "the step shows");
	}

	private static void assertArrowReadsOnTheVeil(final String theme) {
		final Color border = ThemeManager.style("Tour.card").color("border-color", StyleState.NORMAL, Color.NONE);
		final Color veil = ThemeManager.style("Tour.veil").color("background", StyleState.NORMAL, Color.NONE);
		for (final String ground : new String[] { "background", "surface" }) {
			final Color under = Contrast.over(veil, ThemeManager.color(ground, null));
			final float ratio = Contrast.ratio(border, under);
			assertTrue(ratio >= 3.0f, theme + ": the border of the card and the arrow reach 3:1 on the veil over the " + ground + ": " + ratio);
		}
	}

	@Test
	void theArrowAndTheBorderOfTheCardReadOnTheVeilInEachTheme() {
		final Path medieval = Path.of("samples/src/resources/test-ewol/data/theme/medieval");
		try {
			assertArrowReadsOnTheVeil("light");
			ThemeManager.set("dark");
			assertArrowReadsOnTheVeil("dark");
			ThemeManager.load(medieval);
			assertArrowReadsOnTheVeil("medieval");
		} finally {
			ThemeManager.reset();
		}
	}

	@Test
	void theVeilAndTheCardFadeInAndOutWhenTheAnimationsAreOn() {
		final HeadlessUi ui = show();
		ThemeManager.setAnimations(true);
		try {
			final Tour tour = Tour.create().step(TourStep.at("first").title("Fade"));
			tour.start(ui.getWindow());
			ui.frame();
			assertTrue(OverlayMotion.isRunning(), "the tour fades in");
			ui.waitFor(Duration.ofMillis(400));
			ui.frame();
			assertFalse(OverlayMotion.isRunning(), "shown");
			tour.close();
			assertTrue(OverlayMotion.isRunning(), "the tour fades out as a ghost");
			ui.waitFor(Duration.ofMillis(400));
			ui.frame();
			assertFalse(OverlayMotion.isRunning(), "gone");
		} finally {
			OverlayMotion.clear();
		}
	}

	@Test
	void theTourDoesNotFadeWhenTheAnimationsAreOff() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.at("first").title("Plain"));
		tour.start(ui.getWindow());
		ui.frame();
		assertFalse(OverlayMotion.isRunning(), "no fade in");
		tour.close();
		assertFalse(OverlayMotion.isRunning(), "no fade out");
	}

	@Test
	void theFocusComesBackToTheFieldFocusedBeforeTheTour() {
		final HeadlessUi ui = show();
		this.first.requestFocus();
		ui.frame();
		assertSame(this.first, ui.getFocusedWidget());
		final Tour tour = threeSteps();
		tour.start(ui.getWindow());
		ui.frame();
		assertSame(button(ui, "ewol-tour-next"), ui.getFocusedWidget());
		tour.close();
		ui.frame();
		assertSame(this.first, ui.getFocusedWidget(), "the window gave the focus back");
	}

	@Test
	void aWidgetThatCannotTakeTheFocusIsNotGivenIt() {
		final HeadlessUi ui = show();
		this.first.requestFocus();
		ui.frame();
		final Tour tour = threeSteps();
		tour.start(ui.getWindow());
		ui.frame();
		this.first.setDisabled(true);
		tour.close();
		ui.frame();
		assertTrue(ui.getFocusedWidget() != this.first, "a disabled widget is not focused");
		this.first.setDisabled(false);
		this.first.requestFocus();
		ui.frame();
		tour.start(ui.getWindow());
		ui.frame();
		this.first.setVisible(false);
		tour.close();
		ui.frame();
		assertTrue(ui.getFocusedWidget() != this.first, "a hidden widget is not focused");
	}

	@Test
	void theVeilAndTheHoleDoNotOverlapNorLeaveAGap() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.at("first").title("A")).step(TourStep.at("second").title("B")).step(TourStep.centered().title("C"));
		tour.start(ui.getWindow());
		final float[] window = { 0.0f, 0.0f, 800.0f, 600.0f };
		for (int step = 0; step < 3; step++) {
			tour.goTo(step);
			ui.frame();
			ui.frame();
			final Tour.Drawn drawn = tour.getDrawn();
			float total = 0.0f;
			for (int i = 0; i < drawn.veil().size(); i++) {
				final float[] rect = drawn.veil().get(i);
				assertInside(rect, window, "a veil rectangle");
				total += area(rect);
				for (int j = i + 1; j < drawn.veil().size(); j++) {
					assertEquals(0.0f, overlap(rect, drawn.veil().get(j)), 0.01f, "two veil rectangles overlap");
				}
			}
			final float holeArea = drawn.hole() == null ? 0.0f : overlap(drawn.hole(), window);
			assertEquals(800.0f * 600.0f - holeArea, total, 1.0f, "the veil and the hole cover the window, step " + step);
			if (drawn.hole() != null) {
				assertTrue(drawn.spotRadius() >= 0.0f);
				assertInside(frameOf(step == 0 ? this.first : this.second), drawn.hole(), "the target");
			}
		}
	}

	@Test
	void theTargetIsScrolledIntoView() {
		final Button target = Button.create("Far").id("far");
		final HeadlessUi ui = showContent(ScrollView.create().content(Column.of(Spacer.create().minSize(10, 1500), target)), 800, 600);
		assertTrue(target.getOrigin().y() < 0.0f || target.getOrigin().y() > 600.0f, "the target starts out of the window");
		final Tour tour = Tour.create().step(TourStep.at("far").title("Far"));
		tour.start(ui.getWindow());
		for (int i = 0; i < 6; i++) {
			ui.frame();
		}
		assertInside(frameOf(target), new float[] { 0, 0, 800, 600 }, "the target");
		assertTrue(tour.getDrawn().hole() != null);
		assertInside(frameOf(target), tour.getDrawn().hole(), "the target");
	}

	@Test
	void theTargetIsScrolledIntoViewThroughNestedScrollViews() {
		final Button target = Button.create("Deep").id("deepest");
		final ScrollView inner = ScrollView.create().content(Column.of(Spacer.create().minSize(10, 900), target));
		inner.maxSize(400, 200);
		final HeadlessUi ui = showContent(ScrollView.create().content(Column.of(Spacer.create().minSize(10, 1000), inner)), 800, 600);
		final Tour tour = Tour.create().step(TourStep.at("deepest").title("Deep"));
		tour.start(ui.getWindow());
		for (int i = 0; i < 8; i++) {
			ui.frame();
		}
		assertInside(frameOf(target), new float[] { 0, 0, 800, 600 }, "the target");
	}

	@Test
	void aGlideKeepsTheSizeOfTheCard() {
		final HeadlessUi ui = show();
		ThemeManager.setAnimations(true);
		final Tour tour = Tour.create().step(TourStep.at("first").title("G1").text("a")).step(TourStep.at("second").title("G2").text("b"));
		tour.start(ui.getWindow());
		ui.frame();
		ui.frame();
		tour.next();
		ui.frame();
		ui.frame();
		final float[] midway = tour.getDrawn().card();
		ui.waitFor(Duration.ofMillis(500));
		ui.frame();
		ui.frame();
		final float[] end = tour.getDrawn().card();
		assertEquals(end[2] - end[0], midway[2] - midway[0], 0.5f, "the width is the goal's");
		assertEquals(end[3] - end[1], midway[3] - midway[1], 0.5f, "the height is the goal's");
		assertTrue(Math.abs(end[1] - midway[1]) > 1.0f, "it was still on its way");
	}

	@Test
	void aGlideCutByANextEndsOnTheLastStep() {
		final HeadlessUi ui = show();
		ThemeManager.setAnimations(true);
		final Tour tour = Tour.create().step(TourStep.at("first").title("Q1")).step(TourStep.centered().title("Q2")).step(TourStep.at("second").title("Q3"));
		tour.start(ui.getWindow());
		ui.frame();
		ui.frame();
		tour.next();
		ui.frame();
		tour.next();
		ui.frame();
		ui.waitFor(Duration.ofMillis(600));
		ui.frame();
		ui.frame();
		final float[] settled = tour.getDrawn().card();
		ui.waitFor(Duration.ofMillis(200));
		ui.frame();
		assertEquals(Arrays.toString(settled), Arrays.toString(tour.getDrawn().card()), "the card stopped");
		final float[] hole = tour.getDrawn().hole();
		assertInside(frameOf(this.second), hole, "the target of the last step");
		assertEquals(PopoverPosition.TOP, tour.getDrawn().side());
	}

	@Test
	void aBeforeShowThatThrowsDoesNotStopTheTour() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.at("first").title("T1").beforeShow(() -> {
			throw new IllegalStateException("boom");
		})).step(TourStep.centered().title("T2"));
		tour.start(ui.getWindow());
		ui.frame();
		ui.frame();
		assertTrue(tour.isRunning());
		assertTrue(tour.getDrawn().hole() != null, "the step shows with its target");
		tour.next();
		ui.frame();
		assertEquals(1, tour.getCurrent());
	}

	@Test
	void aBeforeShowThatClosesTheTourEndsIt() {
		final HeadlessUi ui = show();
		final AtomicReference<Tour> holder = new AtomicReference<>();
		final List<Integer> changes = new ArrayList<>();
		final Tour tour = Tour.create().step(TourStep.centered().title("S1"))
				.step(TourStep.at("second").title("S2").beforeShow(() -> holder.get().close()));
		holder.set(tour);
		tour.onStepChange((final int index) -> changes.add(index));
		tour.start(ui.getWindow());
		ui.frame();
		ui.click(button(ui, "ewol-tour-next"));
		ui.frame();
		ui.frame();
		assertFalse(tour.isRunning());
		assertTrue(changes.isEmpty(), "no event for a step that closed the tour: " + changes);
		assertFalse(shown(ui, "ewol-tour-next"));
	}

	@Test
	void startOutOfRangeAndWhileRunning() {
		final HeadlessUi ui = show();
		final Tour tour = threeSteps();
		assertThrows(IllegalArgumentException.class, () -> tour.start(7));
		assertThrows(IllegalArgumentException.class, () -> tour.start(-1));
		assertFalse(tour.isRunning());
		tour.start(ui.getWindow());
		ui.frame();
		tour.start(2);
		ui.frame();
		assertEquals(2, tour.getCurrent());
		assertEquals(1, ui.findAll(Button.class, (final Button found) -> "ewol-tour-next".equals(found.getId())).size(), "one card only");
		tour.close();
		ui.frame();
		assertFalse(shown(ui, "ewol-tour-next"));
	}

	@Test
	void aTourIsNotRunningOnceItsWindowIsReplaced() {
		final HeadlessUi ui = show();
		final AtomicInteger shownLast = new AtomicInteger();
		final Tour tour = threeSteps().step(TourStep.centered().title("Last").beforeShow(shownLast::incrementAndGet));
		tour.start(ui.getWindow());
		ui.frame();
		assertTrue(tour.isRunning());
		final HeadlessUi other = HeadlessUi.show(() -> Window.create("Other").size(300, 200));
		other.frame();
		assertFalse(tour.isRunning());
		assertEquals(-1, tour.getCurrent());
		assertTrue(tour.getDrawn() == null);
		// the tour of a window not displayed does not move: no step of it runs on the hidden window
		tour.goTo(3);
		tour.next();
		tour.previous();
		assertEquals(0, shownLast.get());
		assertEquals(-1, tour.getCurrent());
	}

	@Test
	void aTargetThatLeavesTheWindowCentresTheCardWithOneWarning() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.at("first").title("Lose"));
		tour.start(ui.getWindow());
		ui.frame();
		ui.frame();
		assertTrue(tour.getDrawn().hole() != null);
		this.first.setVisible(false);
		for (int i = 0; i < 5; i++) {
			ui.frame();
		}
		assertTrue(tour.getDrawn().hole() == null, "the hole is gone");
		assertEquals(1, warnings().size(), "one warning: " + warnings());
	}

	@Test
	void aTinyWindowKeepsTheCardInside() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.at("first").title("Tiny").text("A text that is a little long to wrap on a small window"));
		tour.start(ui.getWindow());
		ui.frame();
		ui.resize(200, 150);
		for (int i = 0; i < 4; i++) {
			ui.frame();
		}
		final float[] card = tour.getDrawn().card();
		assertTrue(card[0] >= 0.0f && card[2] <= 200.5f, "inside on the sides: " + Arrays.toString(card));
		assertTrue(card[2] - card[0] <= 200.0f - 16.0f + 0.5f, "narrower than the window less the insets");
		assertTrue(card[3] <= 150.5f, "the top edge is inside: " + Arrays.toString(card));
	}

	@Test
	void aTargetLargerThanTheWindowStillShowsTheCard() {
		final Button big = Button.create("Big").id("big");
		big.stretch();
		final HeadlessUi ui = showContent(big, 800, 600);
		final Tour tour = Tour.create().step(TourStep.at("big").title("Big"));
		tour.start(ui.getWindow());
		for (int i = 0; i < 4; i++) {
			ui.frame();
		}
		assertTrue(warnings().isEmpty(), "" + warnings());
		final float[] card = tour.getDrawn().card();
		assertInside(card, new float[] { 0, 0, 800, 600 }, "the card");
		float total = 0.0f;
		for (final float[] rect : tour.getDrawn().veil()) {
			total += area(rect);
		}
		assertEquals(800.0f * 600.0f - overlap(tour.getDrawn().hole(), new float[] { 0, 0, 800, 600 }), total, 1.0f);
	}

	@Test
	void aCardStaysInsideOnTheRightAndTopEdges() {
		final HeadlessUi ui = show();
		final Tour right = Tour.create().step(TourStep.at("second").title("Right").position(PopoverPosition.TOP));
		right.start(ui.getWindow());
		ui.frame();
		ui.frame();
		final float[] onTop = right.getDrawn().card();
		assertTrue(onTop[2] <= 800.0f + 0.5f && onTop[0] >= 0.0f, "the right edge: " + Arrays.toString(onTop));
		right.close();
		ui.frame();
		final Tour top = Tour.create().step(TourStep.at("first").title("Top").position(PopoverPosition.RIGHT));
		top.start(ui.getWindow());
		ui.frame();
		ui.frame();
		final float[] beside = top.getDrawn().card();
		assertTrue(beside[3] <= 600.0f + 0.5f && beside[1] >= 0.0f, "the top edge: " + Arrays.toString(beside));
		assertEquals(PopoverPosition.RIGHT, top.getDrawn().side());
	}

	@Test
	void autoTakesTheFirstSideWithRoomThenTheOneWithTheMostRoom() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.at("first").title("Auto")).step(TourStep.at("second").title("Auto2"));
		tour.start(ui.getWindow());
		ui.frame();
		ui.frame();
		assertEquals(PopoverPosition.BOTTOM, tour.getDrawn().side(), "room below the first button");
		tour.next();
		ui.frame();
		ui.frame();
		assertEquals(PopoverPosition.TOP, tour.getDrawn().side(), "no room below the second one, then above");
		tour.close();
		ui.frame();
		ui.resize(260, 150);
		ui.frame();
		ui.frame();
		final Tour cramped = Tour.create().step(TourStep.at("second").title("Cramped"));
		cramped.start(ui.getWindow());
		for (int i = 0; i < 4; i++) {
			ui.frame();
		}
		final float[] hole = cramped.getDrawn().hole();
		final float[] rooms = { 150.0f - hole[3], hole[1], hole[0], 260.0f - hole[2] };
		final PopoverPosition[] sides = { PopoverPosition.TOP, PopoverPosition.BOTTOM, PopoverPosition.LEFT, PopoverPosition.RIGHT };
		int best = 0;
		for (int i = 1; i < rooms.length; i++) {
			if (rooms[i] > rooms[best]) {
				best = i;
			}
		}
		assertEquals(sides[best], cramped.getDrawn().side(), "the side with the most room: " + Arrays.toString(rooms));
	}

	@Test
	void theArrowPointsAtTheTargetWhenTheCardIsShifted() {
		final HeadlessUi ui = show();
		final Tour tour = Tour.create().step(TourStep.at("second").title("Shift").position(PopoverPosition.TOP));
		tour.start(ui.getWindow());
		ui.frame();
		ui.frame();
		final Tour.Drawn drawn = tour.getDrawn();
		final Vector2f tip = drawn.arrow().get(0);
		final float[] hole = drawn.hole();
		final float[] card = drawn.card();
		assertTrue(tip.x() >= hole[0] - 0.5f && tip.x() <= hole[2] + 0.5f, "the tip is over the target: " + tip + " " + Arrays.toString(hole));
		assertTrue(Math.abs(tip.y() - hole[3]) < 30.0f, "the tip is close to the target");
		assertTrue(card[2] < hole[2] + 50.0f, "the card was shifted toward the window");
		final float half = Math.abs(drawn.arrow().get(2).x() - drawn.arrow().get(1).x()) * 0.5f;
		assertTrue(half > 0.0f && tip.x() - half >= card[0] - 0.5f && tip.x() + half <= card[2] + 0.5f, "the base of the arrow is on the card");
	}
}
