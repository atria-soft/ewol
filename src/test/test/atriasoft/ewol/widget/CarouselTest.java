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
import java.util.concurrent.atomic.AtomicLong;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.OpenAnimation;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Carousel;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The carousel: arrows, dots and keys move the slides, CHANGE for the user only, auto-play that pauses on hover. */
class CarouselTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	private static Carousel threeSlides(final List<Integer> events) {
		return Carousel.create()
				.slide(Label.create("First slide"))
				.slide(Label.create("Second slide"))
				.slide(Label.create("Third slide"))
				.onChange(events::add);
	}

	private static boolean shown(final HeadlessUi ui, final String text) {
		return !ui.findAll(Label.class, label -> text.equals(label.getText())).isEmpty();
	}

	private static List<Button> arrows(final HeadlessUi ui) {
		return ui.findAll(Button.class, button -> Carousel.ARROW_STYLE.equals(button.getStyleName()));
	}

	private static List<Button> dots(final HeadlessUi ui) {
		return ui.findAll(Button.class, button -> Carousel.DOT_STYLE.equals(button.getStyleName()));
	}

	@Test
	void theArrowsMoveAndStopAtTheEnds() {
		final List<Integer> events = new ArrayList<>();
		final Carousel carousel = threeSlides(events);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Carousel").size(500, 300).content(carousel));
		assertEquals(2, arrows(ui).size());
		final Button previous = arrows(ui).get(0);
		final Button next = arrows(ui).get(1);
		assertTrue(shown(ui, "First slide"));
		assertTrue(previous.isDisabled());
		ui.click(next);
		assertEquals(1, carousel.getSelectedIndex());
		assertTrue(shown(ui, "Second slide"));
		assertFalse(shown(ui, "First slide"));
		ui.click(next);
		assertEquals(2, carousel.getSelectedIndex());
		assertTrue(next.isDisabled());
		ui.click(previous);
		assertEquals(1, carousel.getSelectedIndex());
		assertEquals(List.of(1, 2, 1), events);
		ui.checkLayout();
	}

	@Test
	void theDotsJumpAndShowTheCurrentSlide() {
		final List<Integer> events = new ArrayList<>();
		final Carousel carousel = threeSlides(events);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Carousel").size(500, 300).content(carousel));
		final List<Button> dots = dots(ui);
		assertEquals(3, dots.size());
		assertTrue(dots.get(0).isChecked());
		ui.click(dots.get(2));
		assertEquals(2, carousel.getSelectedIndex());
		assertTrue(dots.get(2).isChecked());
		assertFalse(dots.get(0).isChecked());
		assertTrue(shown(ui, "Third slide"));
		assertEquals(List.of(2), events);
	}

	@Test
	void wrapGoesAroundTheEnds() {
		final List<Integer> events = new ArrayList<>();
		final Carousel carousel = threeSlides(events).wrap(true);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Carousel").size(500, 300).content(carousel));
		final Button previous = arrows(ui).get(0);
		assertFalse(previous.isDisabled());
		ui.click(previous);
		assertEquals(2, carousel.getSelectedIndex());
		ui.click(arrows(ui).get(1));
		assertEquals(0, carousel.getSelectedIndex());
		assertEquals(List.of(2, 0), events);
	}

	@Test
	void theKeysMoveWhenFocused() {
		final List<Integer> events = new ArrayList<>();
		final Carousel carousel = threeSlides(events);
		final Button other = Button.create("Other");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Carousel").size(500, 300)
				.content(Column.of(carousel, other)));
		other.requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(0, carousel.getSelectedIndex());
		carousel.requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(1, carousel.getSelectedIndex());
		ui.press("end");
		assertEquals(2, carousel.getSelectedIndex());
		ui.press("home");
		assertEquals(0, carousel.getSelectedIndex());
		ui.press("left");
		assertEquals(0, carousel.getSelectedIndex());
		assertEquals(List.of(1, 2, 0), events);
	}

	@Test
	void theSettersNeverEmit() {
		final List<Integer> events = new ArrayList<>();
		final Carousel carousel = threeSlides(events);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Carousel").size(500, 300).content(carousel));
		carousel.select(2);
		ui.frame();
		assertTrue(shown(ui, "Third slide"));
		carousel.previous();
		ui.frame();
		assertEquals(1, carousel.getSelectedIndex());
		carousel.next();
		ui.frame();
		assertEquals(2, carousel.getSelectedIndex());
		assertEquals(List.of(), events);
		assertThrows(IndexOutOfBoundsException.class, () -> carousel.select(3));
		assertThrows(IllegalArgumentException.class, () -> carousel.autoPlay(Duration.ofMillis(-1)));
	}

	@Test
	void autoPlayAdvancesAndLoopsWithoutEmitting() {
		final List<Integer> events = new ArrayList<>();
		final Carousel carousel = threeSlides(events).autoPlay(Duration.ofMillis(40));
		final Button other = Button.create("Other");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Carousel").size(500, 300)
				.content(Column.of(carousel, other)));
		ui.hover(other);
		ui.waitUntil(() -> carousel.getSelectedIndex() == 2, Duration.ofSeconds(5), "auto-play reaches the last slide");
		// without wrap, auto-play still goes back to the first slide
		ui.waitUntil(() -> carousel.getSelectedIndex() == 0, Duration.ofSeconds(5), "auto-play loops");
		assertEquals(List.of(), events);
		carousel.autoPlay(null);
		final int stopped = carousel.getSelectedIndex();
		ui.waitFor(Duration.ofMillis(200));
		assertEquals(stopped, carousel.getSelectedIndex());
	}

	@Test
	void autoPlayPausesUnderThePointer() {
		final List<Integer> events = new ArrayList<>();
		final Carousel carousel = threeSlides(events);
		final Button other = Button.create("Other");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Carousel").size(500, 300)
				.content(Column.of(carousel, other)));
		ui.hover(carousel);
		assertTrue(carousel.isHovered());
		// from now on only: the first frames of a busy machine take longer than a period
		carousel.autoPlay(Duration.ofMillis(40));
		ui.waitFor(Duration.ofMillis(300));
		assertEquals(0, carousel.getSelectedIndex());
		ui.hover(other);
		ui.waitUntil(() -> carousel.getSelectedIndex() != 0, Duration.ofSeconds(5), "auto-play goes on");
	}

	@Test
	void autoPlayGoesOnAfterAClickOnceThePointerLeaves() {
		final List<Integer> events = new ArrayList<>();
		final Carousel carousel = threeSlides(events).wrap(true);
		final Button other = Button.create("Other");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Carousel").size(500, 300)
				.content(Column.of(carousel, other)));
		ui.click(arrows(ui).get(1));
		assertEquals(1, carousel.getSelectedIndex());
		assertTrue(carousel.isFocused(), "the click gives the carousel its keys");
		carousel.autoPlay(Duration.ofMillis(40));
		ui.hover(other);
		// two periods and more: the focus of the click does not pause it
		ui.waitUntil(() -> carousel.getSelectedIndex() != 1, Duration.ofSeconds(5), "auto-play goes on after a click");
		// the keyboard's focus pauses it
		carousel.requestFocus(FocusCause.KEYBOARD);
		ui.frame();
		final int paused = carousel.getSelectedIndex();
		ui.waitFor(Duration.ofMillis(300));
		assertEquals(paused, carousel.getSelectedIndex());
	}

	@Test
	void aSlideHiddenByTheCodeGivesItsFocusAway() {
		final TextField field = TextField.create();
		final Carousel carousel = Carousel.create().slide(field).slide(Label.create("Second slide"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Carousel").size(500, 300).content(carousel));
		field.requestFocus();
		ui.frame();
		assertTrue(field.isFocused());
		carousel.select(1);
		ui.frame();
		assertFalse(field.isFocused(), "no focus on a widget the user cannot see");
		assertSame(carousel, ui.getFocusedWidget());
		carousel.select(0);
		field.requestFocus();
		ui.frame();
		carousel.removeSlide(0);
		ui.frame();
		assertFalse(field.isFocused());
	}

	@Test
	void theSlideMovesThePagesThenPlacesThem() {
		final AtomicLong clock = new AtomicLong(1_000_000_000L);
		final Label second = Label.create("Second slide");
		final Carousel carousel = Carousel.create().slide(Label.create("First slide")).slide(second);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Carousel").size(500, 300).content(carousel));
		try {
			ThemeManager.setAnimations(true);
			ThemeManager.setAnimationClock(clock::get);
			carousel.select(1);
			ui.frame();
			final float placed = second.getOrigin().x();
			carousel.select(0);
			ui.frame();
			carousel.next();
			ui.frame();
			assertEquals(1, carousel.getSelectedIndex());
			clock.addAndGet(50_000_000L);
			ui.frame();
			final float early = second.getOrigin().x();
			clock.addAndGet(100_000_000L);
			ui.frame();
			final float later = second.getOrigin().x();
			assertTrue(early > later && later > placed, "the page comes from the right: " + early + " > " + later
					+ " > " + placed);
			clock.addAndGet(1_000_000_000L);
			ui.frame();
			ui.frame();
			assertEquals(placed, second.getOrigin().x(), 0.5f, "in place at the end");
			ui.checkLayout();
		} finally {
			ThemeManager.setAnimations(false);
			ThemeManager.setAnimationClock(null);
		}
	}

	@Test
	void aDisposedCarouselMovesWithoutThrowing() {
		final Carousel carousel = threeSlides(new ArrayList<>());
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Carousel").size(500, 300).content(carousel));
		ThemeManager.setAnimations(true);
		try {
			carousel.dispose();
			carousel.next();
			assertEquals(1, carousel.getSelectedIndex(), "shown at once");
			ui.frame();
		} finally {
			ThemeManager.setAnimations(false);
		}
	}

	@Test
	void theSlideAnimationIsAThemeWord() {
		final OpenAnimation slide = OpenAnimation.parse("slide 300ms ease-in-out");
		assertTrue(slide.isSlide());
		assertFalse(slide.isNone());
		assertTrue(OpenAnimation.isKey(OpenAnimation.SLIDE_KEY));
		assertTrue(OpenAnimation.parse("none").isNone());
		assertFalse(OpenAnimation.parse("fade 120ms").isSlide());
	}

	@Test
	void oneSlideHasNoArrowsNorDots() {
		final Carousel carousel = Carousel.create().slide(Label.create("Alone"));
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Carousel").size(500, 300).content(carousel));
		assertTrue(arrows(ui).isEmpty());
		assertTrue(dots(ui).isEmpty());
		carousel.slide(Label.create("Second"));
		ui.frame();
		assertEquals(2, arrows(ui).size());
		assertEquals(2, dots(ui).size());
		carousel.removeSlide(0);
		ui.frame();
		assertEquals(1, carousel.getSlideCount());
		assertTrue(shown(ui, "Second"));
		assertTrue(dots(ui).isEmpty());
	}
}
