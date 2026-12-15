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

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Spacer;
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
}
