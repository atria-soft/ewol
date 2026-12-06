/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Rating;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.UserInput;

/** The rating: stars from 0 to n; hover previews, click sets, keys step; events for the user only. */
class RatingTest {
	/** The left padding of the stars and the pitch of a star (size 20 + gap 2) of the stock theme. */
	private static final float PAD = 2.0f;
	private static final float PITCH = 22.0f;
	private static final float STAR = 20.0f;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	private static HeadlessUi show(final Rating rating) {
		return HeadlessUi.show(() -> Window.create("Rating").size(400, 200)
				.content(Column.of(rating, Button.create("Other"))));
	}

	/** The point at a fraction of the star {@code index} (0 based), in the coordinates of the window. */
	private static Vector2f at(final Rating rating, final int index, final float fraction) {
		final Vector2f origin = rating.getOrigin();
		final Vector2f size = rating.getSize();
		return new Vector2f(origin.x() + PAD + index * PITCH + fraction * STAR, origin.y() + size.y() * 0.5f);
	}

	private static void click(final Rating rating, final int index, final float fraction) {
		UserInput.mouse(rating, KeyStatus.pressSingle, 1, at(rating, index, fraction));
	}

	private static void hover(final Rating rating, final int index, final float fraction) {
		UserInput.mouse(rating, KeyStatus.move, 0, at(rating, index, fraction));
	}

	@Test
	void aClickSetsTheValueForTheUser() {
		final List<Double> events = new ArrayList<>();
		final Rating rating = Rating.create().onChange(events::add);
		final HeadlessUi ui = show(rating);
		click(rating, 3, 0.5f);
		assertEquals(4.0, rating.getValue());
		assertTrue(rating.isFocused());
		click(rating, 0, 0.5f);
		assertEquals(1.0, rating.getValue());
		assertEquals(List.of(4.0, 1.0), events);
		ui.checkLayout();
	}

	@Test
	void theCodeNeverEmits() {
		final List<Double> events = new ArrayList<>();
		final Rating rating = Rating.create().onChange(events::add);
		show(rating);
		rating.setValue(3);
		rating.value(4).max(7).half(true).clearable(true);
		assertTrue(events.isEmpty());
		assertEquals(7, rating.getMax());
		assertEquals(4.0, rating.getValue());
	}

	@Test
	void theValueIsClampedToTheMax() {
		final Rating rating = Rating.create().max(3);
		rating.setValue(9);
		assertEquals(3.0, rating.getValue());
		rating.setValue(-2);
		assertEquals(0.0, rating.getValue());
		rating.setValue(2);
		rating.setMax(1);
		assertEquals(1.0, rating.getValue(), "a smaller max cuts the value");
	}

	@Test
	void theHoverPreviewsWithoutChangingTheValue() {
		final List<Double> events = new ArrayList<>();
		final Rating rating = Rating.create().value(2).onChange(events::add);
		show(rating);
		hover(rating, 3, 0.5f);
		assertEquals(4.0, rating.getHoverValue());
		assertEquals(2.0, rating.getValue());
		UserInput.mouse(rating, KeyStatus.leave, 0, at(rating, 3, 0.5f));
		assertTrue(rating.getHoverValue() < 0, "the preview ends with the pointer");
		assertTrue(events.isEmpty());
	}

	@Test
	void aClickOnTheCurrentValueClearsItWhenClearable() {
		final List<Double> events = new ArrayList<>();
		final Rating rating = Rating.create().clearable(true).onChange(events::add);
		show(rating);
		click(rating, 2, 0.5f);
		click(rating, 2, 0.5f);
		assertEquals(0.0, rating.getValue());
		assertEquals(List.of(3.0, 0.0), events);
	}

	@Test
	void aClickOnTheCurrentValueKeepsItWhenNotClearable() {
		final List<Double> events = new ArrayList<>();
		final Rating rating = Rating.create().onChange(events::add);
		show(rating);
		click(rating, 2, 0.5f);
		click(rating, 2, 0.5f);
		assertEquals(3.0, rating.getValue());
		assertEquals(List.of(3.0), events, "no change, no event");
	}

	@Test
	void halfStars() {
		final List<Double> events = new ArrayList<>();
		final Rating rating = Rating.create().half(true).onChange(events::add);
		show(rating);
		click(rating, 2, 0.25f);
		assertEquals(2.5, rating.getValue());
		click(rating, 2, 0.75f);
		assertEquals(3.0, rating.getValue());
		assertEquals(List.of(2.5, 3.0), events);
		rating.setValue(2.3);
		assertEquals(2.5, rating.getDisplayedValue(), "shown to the nearest half star");
	}

	@Test
	void keysStepFromTheFocusedRating() {
		final List<Double> events = new ArrayList<>();
		final Rating rating = Rating.create().value(2).onChange(events::add);
		final HeadlessUi ui = show(rating);
		rating.requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(3.0, rating.getValue());
		ui.press("left");
		ui.press("left");
		assertEquals(1.0, rating.getValue());
		ui.press("end");
		assertEquals(5.0, rating.getValue());
		ui.press("right");
		assertEquals(5.0, rating.getValue(), "stops at the max");
		ui.press("home");
		assertEquals(1.0, rating.getValue(), "Home is the first star when the rating is not clearable");
		assertEquals(List.of(3.0, 2.0, 1.0, 5.0, 1.0), events);
	}

	@Test
	void leftNeverRaisesTheValue() {
		final List<Double> events = new ArrayList<>();
		final Rating rating = Rating.create().onChange(events::add);
		final HeadlessUi ui = show(rating);
		rating.requestFocus();
		ui.frame();
		ui.press("left");
		assertEquals(0.0, rating.getValue(), "Left at 0 of a rating that cannot be cleared stays at 0");
		assertEquals(List.of(), events);
		rating.setValue(1);
		ui.press("left");
		assertEquals(1.0, rating.getValue(), "Left on the first star stays on it");
		assertEquals(List.of(), events);
	}

	@Test
	void aClickIsComparedWithTheStoredValue() {
		final List<Double> events = new ArrayList<>();
		final Rating rating = Rating.create().onChange(events::add);
		show(rating);
		rating.setValue(4.2);
		click(rating, 3, 0.5f);
		assertEquals(4.0, rating.getValue(), "4.2 is shown as 4: a click on star 4 sets 4, it is a change");
		assertEquals(List.of(4.0), events);
		rating.setClearable(true);
		rating.setValue(4.2);
		click(rating, 3, 0.5f);
		assertEquals(0.0, rating.getValue(), "clearable: a click on the star shown as the value clears it");
	}

	@Test
	void homeClearsAClearableRatingAndHalfStarsStepByHalf() {
		final Rating rating = Rating.create().clearable(true).half(true).value(2);
		final HeadlessUi ui = show(rating);
		rating.requestFocus();
		ui.frame();
		ui.press("right");
		assertEquals(2.5, rating.getValue());
		ui.press("home");
		assertEquals(0.0, rating.getValue());
	}

	@Test
	void aReadOnlyRatingIsInertAndNotATabStop() {
		final List<Double> events = new ArrayList<>();
		final Rating rating = Rating.create().value(3).readOnly(true).onChange(events::add);
		final HeadlessUi ui = show(rating);
		assertFalse(rating.isFocusable());
		assertFalse(rating.isTabStop());
		click(rating, 4, 0.5f);
		hover(rating, 4, 0.5f);
		assertEquals(3.0, rating.getValue());
		assertTrue(rating.getHoverValue() < 0, "no preview on a read-only rating");
		assertTrue(events.isEmpty());
		rating.setReadOnly(false);
		assertTrue(rating.isTabStop());
		ui.checkLayout();
	}

	@Test
	void anEditableRatingIsATabStop() {
		final Rating rating = Rating.create();
		final HeadlessUi ui = show(rating);
		assertTrue(rating.isTabStop());
		final Button other = ui.button("Other");
		other.requestFocus();
		ui.frame();
		ui.press("shift+tab");
		assertTrue(ui.getFocusedWidget() == rating, "Shift+Tab reaches the rating");
	}

	@Test
	void aDisabledRatingIsInert() {
		final Rating rating = Rating.create().value(1);
		rating.setDisabled(true);
		show(rating);
		click(rating, 3, 0.5f);
		assertEquals(1.0, rating.getValue());
	}
}
