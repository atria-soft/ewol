/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Badge;
import org.atriasoft.ewol.widget.BadgeVariant;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Stack;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The badge: a count with a max, hidden at zero, variants by style, a pill never narrower than high. */
class BadgeTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	@Test
	void aCountShowsItsNumberThenTheMax() {
		final Badge badge = Badge.create("").count(3);
		assertEquals("3", badge.getText());
		assertEquals(3, badge.getCount());
		badge.setCount(99);
		assertEquals("99", badge.getText());
		badge.setCount(100);
		assertEquals("99+", badge.getText());
		badge.max(9).count(12);
		assertEquals("9+", badge.getText());
		badge.setMax(20);
		assertEquals("12", badge.getText(), "a new max shows the count again");
		badge.setCount(-4);
		assertEquals("0", badge.getText(), "a negative count is zero");
	}

	@Test
	void aTextEndsTheCount() {
		final Badge badge = Badge.create("new");
		assertEquals("new", badge.getText());
		assertEquals(-1, badge.getCount());
		badge.setCount(5);
		badge.setText("beta");
		assertEquals("beta", badge.getText());
		assertEquals(-1, badge.getCount());
	}

	@Test
	void hideAtZeroHidesTheBadgeUntilTheCountGrows() {
		final Badge badge = Badge.create().hideAtZero(true).count(2);
		assertTrue(badge.isVisible());
		badge.setCount(0);
		assertFalse(badge.isVisible(), "hidden at zero");
		badge.setCount(1);
		assertTrue(badge.isVisible(), "shown again");
		badge.setCount(0);
		badge.setHideAtZero(false);
		assertTrue(badge.isVisible(), "no more hiding: shown at zero");
		assertEquals("0", badge.getText());
	}

	@Test
	void aBadgeTheApplicationHidAloneStaysHiddenWhenTheCountGrows() {
		final Badge badge = Badge.create().count(2).hideAtZero(true);
		badge.setVisible(false);
		badge.setCount(5);
		assertFalse(badge.isVisible());
	}

	@Test
	void aBadgeTheApplicationHidStaysHiddenWhenTheCountGoesThroughZero() {
		final Badge badge = Badge.create().hideAtZero(true).count(2);
		badge.setVisible(false);
		badge.setCount(0);
		badge.setCount(5);
		assertFalse(badge.isVisible(), "the application's hide is not undone by the count");
		badge.setVisible(true);
		assertTrue(badge.isVisible());
		badge.setCount(0);
		assertFalse(badge.isVisible(), "hidden at zero again");
		badge.setVisible(true);
		assertFalse(badge.isVisible(), "shown by the application, but the zero count still hides it");
		badge.setCount(1);
		assertTrue(badge.isVisible());
	}

	@Test
	void aBadgeOverAButtonLetsTheClickThrough() {
		final AtomicInteger clicks = new AtomicInteger();
		final Button bell = Button.create("Bell", clicks::incrementAndGet);
		final Badge badge = Badge.danger("99+");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Badge").size(300, 200)
				.content(Stack.create().add(badge.align(Alignment.CENTER), bell)));
		// the badge is over the centre of the button
		ui.click(bell);
		assertEquals(1, clicks.get(), "the click goes to the button under the badge");
	}

	@Test
	void theVariantsAreStyles() {
		assertEquals("Badge.danger", Badge.danger("1").getStyleName());
		assertEquals("Badge.primary", Badge.primary("1").getStyleName());
		assertEquals("Badge.success", Badge.success("1").getStyleName());
		assertEquals("Badge.warning", Badge.warning("1").getStyleName());
		assertEquals("Badge", Badge.create("1").variant(BadgeVariant.DANGER).variant(BadgeVariant.NEUTRAL).getStyleName());
	}

	@Test
	void aOneDigitBadgeIsADiscAndAnotherWideOneIsAPill() {
		final Badge one = Badge.create().count(1);
		final Badge many = Badge.create().count(100);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Badge").size(300, 200)
				.content(org.atriasoft.ewol.widget.Row.of(one, many)));
		assertTrue(one.getSize().x() >= one.getSize().y(), "one digit: as wide as high at least");
		assertTrue(many.getSize().x() > many.getSize().y(), "99+: a pill");
		ui.checkLayout();
	}

	@Test
	void aBadgeTakesNoFocusAndTranslatesItsText() {
		final Badge badge = Badge.create("_T{ewol.common.cancel}");
		assertFalse(badge.isFocusable());
		assertFalse(badge.isTabStop());
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Badge").size(300, 200).content(badge));
		assertEquals("Cancel", ui.find(Label.class).getDisplayedText());
	}

	@Test
	void aBadgeSitsOverTheCornerOfAnotherWidget() {
		final Button bell = Button.create("Bell");
		final Badge badge = Badge.danger("3");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Badge").size(300, 200)
				.content(Stack.create().add(badge.align(Alignment.TOP_RIGHT), bell))); // the first child is on top
		assertTrue(badge.getOrigin().x() + badge.getSize().x() <= bell.getOrigin().x() + bell.getSize().x() + 1.0f
				|| badge.getOrigin().x() > bell.getOrigin().x());
		assertTrue(badge.getOrigin().y() + badge.getSize().y() >= bell.getOrigin().y() + bell.getSize().y() - 1.0f,
				"the top of the badge is the top of the stack");
		ui.checkLayout();
	}
}
