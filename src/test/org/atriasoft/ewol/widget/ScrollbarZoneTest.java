package org.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** The click zone of a scrollbar is the drawn bar: it follows the inset kept along the edges, like the arrow cursor. */
class ScrollbarZoneTest {
	private static final float INSET = 20.0f;

	/** A scrollable widget of 200x100 holding 1000 rows of height, whose bars lie {@link #INSET} inside the edges. */
	private static final class Inset extends ScrollableWidget {
		Inset() {
			this.size = new Vector2f(200.0f, 100.0f);
			this.maxSize = new Vector2f(200.0f, 1000.0f);
		}

		@Override
		protected float scrollbarInset() {
			return INSET;
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static boolean press(final Inset widget, final float xxx, final float yyy) {
		return widget.onEventInput(new EventInput(KeyType.mouse, KeyStatus.down, 1, new Vector2f(xxx, yyy), new KeySpecial()));
	}

	@Test
	void theClickZoneOfTheVerticalBarFollowsTheInset() {
		final Inset widget = new Inset();
		final float bar = ScrollableWidget.SCROLLBAR_WIDTH;
		assertTrue(widget.isOnScrollbar(new Vector2f(200.0f - INSET - 1.0f, 50.0f)), "on the drawn bar, 1 px inside its edge");
		assertTrue(widget.isOnScrollbar(new Vector2f(200.0f - INSET - bar, 50.0f)), "at the left edge of the drawn bar");
		assertFalse(widget.isOnScrollbar(new Vector2f(200.0f - INSET - bar - 2.0f, 50.0f)), "left of the drawn bar");
		assertTrue(press(widget, 200.0f - INSET - 1.0f, 50.0f), "a press on the drawn bar scrolls");
		assertTrue(TestAccess.scrollOrigin(widget).y() > 0.0f, "the thumb jumped to the press: " + TestAccess.scrollOrigin(widget));
	}

	@Test
	void aPressLeftOfTheDrawnBarDoesNotGrabIt() {
		final Inset widget = new Inset();
		assertFalse(press(widget, 200.0f - INSET - ScrollableWidget.SCROLLBAR_WIDTH - 2.0f, 50.0f));
		assertEquals(0.0f, TestAccess.scrollOrigin(widget).y());
	}

	@Test
	void theClickZoneOfTheHorizontalBarFollowsTheInset() {
		final Inset widget = new Inset();
		widget.maxSize = new Vector2f(1000.0f, 100.0f);
		final float bar = ScrollableWidget.SCROLLBAR_WIDTH;
		assertTrue(widget.isOnScrollbar(new Vector2f(100.0f, INSET + bar - 1.0f)), "inside the drawn bar");
		assertFalse(widget.isOnScrollbar(new Vector2f(100.0f, INSET + bar + 2.0f)), "above the drawn bar");
	}

	@Test
	void aPressOnTheHorizontalBarWithAnInsetScrollsAndOneBesideItDoesNot() {
		final Inset widget = new Inset();
		widget.maxSize = new Vector2f(1000.0f, 100.0f);
		assertFalse(press(widget, 100.0f, INSET + ScrollableWidget.SCROLLBAR_WIDTH + 2.0f), "beside the drawn bar");
		assertEquals(0.0f, TestAccess.scrollOrigin(widget).x());
		assertTrue(press(widget, 100.0f, INSET + ScrollableWidget.SCROLLBAR_WIDTH - 1.0f), "on the drawn bar");
		assertTrue(TestAccess.scrollOrigin(widget).x() > 0.0f, "the thumb jumped to the press: " + TestAccess.scrollOrigin(widget));
	}
}
