package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.menu.MenuItem;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.TooltipManager;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.widget.FocusCause;

/**
 * The tooltips: the delay, the warm mode, what closes one, where the card goes, and that a widget holds
 * nothing but a text until it is shown. The pointer and the clock go through the context, as in the
 * application.
 */
class TooltipTest {
	private static final Vector2f WINDOW = new Vector2f(800, 600);
	private static final Vector2f FAR = new Vector2f(790, 5);
	private static long clockNanos = System.nanoTime() + 2_000_000_000_000L;

	private Window windows;
	private TooltipManager manager;
	private Button first;
	private Button second;
	private Button plain;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.windows = new Window() {
		};
		EwolTestContext.setCurrentWindow(this.windows);
		WidgetInternals.setSize(this.windows, WINDOW);
		this.first = Button.create("First").tooltip("Tip of the first");
		this.second = Button.create("Second").tooltip("Tip of the second");
		this.plain = Button.create("Plain");
		for (final Button button : new Button[] { this.first, this.second, this.plain }) {
			compact(button);
		}
		this.windows.setContent(Row.of(this.first, this.second, this.plain).gap(40));
		layOut();
		this.manager = this.windows.getTooltipManager();
		// the clicks of the previous test must not count with the next ones
		Ewol.getContext().resetIOEvent();
		point(FAR);
		tick(0.0f);
	}

	/** A button of its own size: a small widget. */
	private static void compact(final Button button) {
	}

	/** Lay the window out and draw it once, as the context does (a box knows where it is inside after that). */
	private void layOut() {
		WidgetInternals.onLayout(this.windows);
		WidgetInternals.systemRegenerateDisplay(this.windows);
	}

	private static void point(final Vector2f pos) {
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 0, pos, KeyStatus.move);
	}

	/**
	 * Make the periodic call of the objects run for that long: in frames of at most 250 ms, as a real loop (a frame
	 * after a longer pause tells the listeners 250 ms only).
	 */
	private static void tick(final float seconds) {
		long remaining = (long) (seconds * 1e9f);
		while (remaining > 0) {
			final long step = Math.min(remaining, 250_000_000L);
			clockNanos += step;
			UiLoop.frame(Clock.systemUTC(), clockNanos);
			remaining -= step;
		}
	}

	private static Vector2f center(final Widget widget) {
		return widget.getOrigin().add(widget.getSize().multiply(0.5f));
	}

	private void hover(final Widget widget) {
		point(center(widget));
	}

	/** Rest on a widget for the whole delay. */
	private void rest(final Widget widget) {
		hover(widget);
		tick(0.35f);
		tick(0.35f);
	}

	private static void press(final int id, final Vector2f pos) {
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, id, pos, KeyStatus.down);
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, id, pos, KeyStatus.up);
	}

	// ---- the API ----

	@Test
	void theTooltipIsAPropertyThatNullOrEmptyRemoves() {
		final Button button = new Button();
		assertNull(button.getTooltip());
		assertSame(button, button.tooltip("Save"));
		assertEquals("Save", button.getTooltip());
		button.setTooltip("");
		assertNull(button.getTooltip());
		button.setTooltip("Again");
		button.setTooltip(null);
		assertNull(button.getTooltip());
	}

	@Test
	void aWidgetHoldsOnlyATextBeforeItsTooltipIsShown() {
		for (int iii = 0; iii < 200; iii++) {
			new Button().tooltip("Tip " + iii);
		}
		assertNull(this.manager.getFrame(), "no card is built for them");
		// even the delay builds nothing
		hover(this.first);
		tick(0.3f);
		assertTrue(this.manager.isPending());
		assertNull(this.manager.getFrame(), "nothing is built before the tooltip is shown");
		assertFalse(this.windows.getPopoverManager().hasActivePopovers(), "and it is no popover");
		tick(0.4f);
		assertNotNull(this.manager.getFrame());
	}

	// ---- the delay ----

	@Test
	void itShowsAfterTheDelayOfRest() {
		hover(this.first);
		tick(0.5f);
		assertFalse(this.manager.isShown(), "too early");
		tick(0.2f);
		assertTrue(this.manager.isShown());
		assertSame(this.first, this.manager.getOwner());
	}

	@Test
	void movingRestartsTheDelay() {
		hover(this.first);
		tick(0.5f);
		point(center(this.first).add(10, 0));
		tick(0.5f);
		assertFalse(this.manager.isShown(), "the pointer moved: the delay starts again");
		tick(0.2f);
		assertTrue(this.manager.isShown());
	}

	@Test
	void aTinyShakeIsStillRest() {
		hover(this.first);
		tick(0.4f);
		point(center(this.first).add(1, 1));
		tick(0.4f);
		assertTrue(this.manager.isShown());
	}

	@Test
	void aWidgetInsideOneWithATooltipGivesTheOneOfItsParent() {
		final Button holder = Button.create("Holder");
		final Label inside = Label.create("Inside");
		holder.setContent(inside);
		holder.setTooltip("Of the holder");
		assertSame(holder, WidgetInternals.getTooltipOwner(inside));
		assertNull(WidgetInternals.getTooltipOwner(this.plain));
	}

	@Test
	void aWidgetWithoutTooltipShowsNothing() {
		rest(this.plain);
		assertFalse(this.manager.isPending());
		assertFalse(this.manager.isShown());
	}

	// ---- warm mode ----

	@Test
	void afterOneTheNextShowsAtOnce() {
		rest(this.first);
		assertSame(this.first, this.manager.getOwner());
		hover(this.second);
		assertTrue(this.manager.isShown(), "warm: no delay");
		assertSame(this.second, this.manager.getOwner());
	}

	@Test
	void theWarmModeSurvivesAShortGapAndEndsAfterwards() {
		rest(this.first);
		// the pointer goes to a widget without tooltip: the card goes, the warm mode runs
		hover(this.plain);
		assertFalse(this.manager.isShown());
		assertTrue(this.manager.isWarm());
		tick(0.3f);
		hover(this.second);
		assertTrue(this.manager.isShown(), "back in time: at once");

		hover(this.plain);
		tick(0.3f);
		tick(0.3f);
		assertFalse(this.manager.isWarm(), "ended after about 500 ms");
		hover(this.first);
		assertFalse(this.manager.isShown(), "cold again: the delay applies");
		assertTrue(this.manager.isPending());
	}

	// ---- what closes it ----

	@Test
	void itGoesWhenThePointerLeaves() {
		rest(this.first);
		assertTrue(this.manager.isShown());
		point(FAR);
		assertFalse(this.manager.isShown());
		assertNull(this.manager.getFrame());
	}

	@Test
	void itGoesWhenThePointerLeavesWithoutAnyEventOnTheWidget() {
		rest(this.first);
		// the clock alone notices, when the move events no more reach the widget
		Ewol.getContext().getMousePosition();
		point(FAR);
		tick(0.1f);
		assertFalse(this.manager.isShown());
	}

	@Test
	void aPressClosesItAndItStaysClosedUntilThePointerLeaves() {
		final int[] clicks = new int[1];
		this.first.onClick(() -> clicks[0]++);
		rest(this.first);
		press(1, center(this.first));
		assertFalse(this.manager.isShown());
		assertEquals(1, clicks[0], "the click went through");
		hover(this.first);
		tick(0.35f);
		tick(0.35f);
		assertFalse(this.manager.isShown(), "not again while the pointer stays on the widget");
		assertFalse(this.manager.isPending());
		point(FAR);
		rest(this.first);
		assertTrue(this.manager.isShown(), "back after the pointer left");
	}

	@Test
	void aPressWhileTheDelayRunsCancelsIt() {
		hover(this.first);
		tick(0.4f);
		press(1, center(this.first));
		tick(0.5f);
		assertFalse(this.manager.isShown());
	}

	@Test
	void theWheelClosesIt() {
		rest(this.first);
		assertTrue(this.manager.isShown());
		// gale sends a notch up as the pointer 5
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 5, center(this.first), KeyStatus.down);
		assertFalse(this.manager.isShown());
	}

	@Test
	void aKeyClosesIt() {
		rest(this.first);
		assertTrue(this.manager.isShown());
		Ewol.getContext().onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, 'a', KeyStatus.down);
		assertFalse(this.manager.isShown());
	}

	@Test
	void theReleaseOfAKeyDoesNotCloseTheTooltipTheKeyOpened() {
		// Tab: the key closes the old one, the focus moves, the new one shows, the key is released
		Ewol.getContext().onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, 'a', KeyStatus.down);
		this.first.requestFocus(FocusCause.KEYBOARD);
		assertTrue(this.manager.isShown());
		Ewol.getContext().onKeyboard(new KeySpecial(), KeyKeyboard.CHARACTER, 'a', KeyStatus.up);
		assertTrue(this.manager.isShown());
	}

	@Test
	void disablingTheWidgetClosesIt() {
		rest(this.first);
		this.first.setDisabled(true);
		assertFalse(this.manager.isShown());
	}

	@Test
	void hidingTheWidgetClosesIt() {
		rest(this.first);
		this.first.setVisible(false);
		assertFalse(this.manager.isShown());
	}

	@Test
	void destroyingTheWidgetClosesIt() {
		rest(this.first);
		this.first.dispose();
		assertFalse(this.manager.isShown());
		assertNull(this.manager.getFrame());
	}

	@Test
	void aDisabledWidgetShowsNone() {
		this.first.setDisabled(true);
		rest(this.first);
		assertFalse(this.manager.isShown());
		assertFalse(this.manager.isPending());
	}

	@Test
	void removingTheTextClosesItAndChangingItFollows() {
		rest(this.first);
		this.first.setTooltip("Another text");
		assertTrue(this.manager.isShown());
		assertSame(this.first, this.manager.getOwner());
		this.first.setTooltip(null);
		assertFalse(this.manager.isShown());
	}

	@Test
	void theWindowLeavingClosesIt() {
		rest(this.first);
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 0, FAR, KeyStatus.leave);
		assertFalse(this.manager.isShown());
	}

	// ---- the keyboard focus ----

	@Test
	void aFocusOfTheKeyboardShowsItAtOnceAndLosingItCloses() {
		this.first.requestFocus(FocusCause.KEYBOARD);
		assertTrue(this.manager.isShown());
		assertSame(this.first, this.manager.getOwner());
		// the pointer is elsewhere: only the focus holds it
		tick(1.0f);
		assertTrue(this.manager.isShown());
		this.plain.requestFocus();
		assertFalse(this.manager.isShown());
	}

	@Test
	void aFocusGivenByCodeShowsNone() {
		this.first.requestFocus();
		assertFalse(this.manager.isShown());
	}

	// ---- placement ----

	@Test
	void theCardIsUnderASmallWidgetAndInsideTheWindow() {
		rest(this.first);
		final Vector2f origin = this.manager.getFrameOrigin();
		final Vector2f size = this.manager.getFrameSize();
		assertTrue(size.x() > 20 && size.y() > 10, "a card of the size of its text: " + size);
		assertTrue(origin.y() + size.y() <= this.first.getOrigin().y() + 0.01f, "under the widget: " + origin + size + this.first.getOrigin());
		assertTrue(origin.x() >= 0 && origin.x() + size.x() <= WINDOW.x());
		assertTrue(origin.y() >= 0 && origin.y() + size.y() <= WINDOW.y());
	}

	@Test
	void placementGoesUnderThePointerOrTheWidgetCenteredOnIt() {
		final Vector2f frame = new Vector2f(100, 20);
		final Vector2f origin = TooltipManager.placeFrame(new Vector2f(400, 300), new Vector2f(40, 30), frame, WINDOW, 4);
		assertEquals(420 - 50, origin.x(), 0.6f);
		assertEquals(300 - 4 - 20, origin.y(), 0.6f);
	}

	@Test
	void placementFlipsAboveWhenThereIsNoRoomBelow() {
		final Vector2f frame = new Vector2f(100, 20);
		final Vector2f origin = TooltipManager.placeFrame(new Vector2f(400, 10), new Vector2f(40, 30), frame, WINDOW, 4);
		assertEquals(10 + 30 + 4, origin.y(), 0.6f, "above the anchor");
	}

	@Test
	void placementIsClampedInTheWindow() {
		final Vector2f frame = new Vector2f(100, 20);
		final Vector2f left = TooltipManager.placeFrame(new Vector2f(0, 300), new Vector2f(10, 30), frame, WINDOW, 4);
		assertEquals(0, left.x(), 0.01f);
		final Vector2f right = TooltipManager.placeFrame(new Vector2f(790, 300), new Vector2f(10, 30), frame, WINDOW, 4);
		assertEquals(WINDOW.x() - 100, right.x(), 0.01f);
		// no room above nor below: the one with more, kept inside
		final Vector2f tall = TooltipManager.placeFrame(new Vector2f(400, 280), new Vector2f(10, 40),
				new Vector2f(100, 590), WINDOW, 4);
		assertTrue(tall.y() >= 0 && tall.y() + 590 <= WINDOW.y());
	}

	@Test
	void theCardAtTheEdgeOfTheWindowStaysInside() {
		final Button edge = Button.create("Edge").tooltip("A tooltip rather long to be wider than the button it is on");
		compact(edge);
		this.windows.setContent(Row.of(edge).gap(0));
		layOut();
		// the sizer centers it: put the pointer on its left end
		rest(edge);
		final Vector2f origin = this.manager.getFrameOrigin();
		final Vector2f size = this.manager.getFrameSize();
		assertTrue(origin.x() >= 0 && origin.x() + size.x() <= WINDOW.x() && origin.y() >= 0);
	}

	@Test
	void aLongTextWrapsAtTheMaxWidth() {
		final StringBuilder text = new StringBuilder();
		for (int iii = 0; iii < 60; iii++) {
			text.append("word").append(iii).append(' ');
		}
		this.first.setTooltip(text.toString());
		rest(this.first);
		final Vector2f size = this.manager.getFrameSize();
		assertTrue(size.x() <= 322, "wraps at about 320: " + size);
		assertTrue(size.y() > 40, "on several lines: " + size);
	}

	@Test
	void theCardTakesTheInvertedColorsOfTheThemeInBoth() {
		for (final Theme theme : new Theme[] { Theme.builtin(Theme.LIGHT), Theme.builtin(Theme.DARK) }) {
			ThemeManager.set(theme);
			try {
				rest(this.first);
				assertTrue(this.manager.isShown());
				final Color background = this.manager.getFrame().getStyle().color("background", StyleState.NORMAL, Color.RED);
				assertEquals(theme.color("tooltip"), background, theme.getName());
				assertEquals(theme.color("onTooltip"), this.manager.getFrame().getStyle().color("text-color", StyleState.NORMAL, Color.RED));
				point(FAR);
				tick(0.1f);
			} finally {
				ThemeManager.reset();
			}
		}
	}


	// ---- inside the popups ----

	@Test
	void aTooltipOnAMenuItemShows() {
		final MenuItem item = MenuItem.create("Open").tooltip("Open a file");
		final Menu menu = Menu.create().item(item).item("Close", () -> {
		}).anchorAt(new Vector2f(300, 300));
		menu.show(this.windows);
		WidgetInternals.onLayout(this.windows);
		WidgetInternals.systemRegenerateDisplay(this.windows);
		rest(item);
		assertTrue(this.manager.isShown(), "the menu forwards the event of the pointer to its item");
		assertSame(item, this.manager.getOwner());
		// the pointer goes to another item, with no tooltip
		point(FAR);
		assertFalse(this.manager.isShown());
	}

	@Test
	void aTooltipOnAButtonInAPopoverShows() {
		final Button inside = Button.create("Inside").tooltip("In a popover");
		compact(inside);
		Popover.create().content(inside).anchor(new Vector2f(300, 300), new Vector2f(50, 20)).show();
		WidgetInternals.onLayout(this.windows);
		WidgetInternals.systemRegenerateDisplay(this.windows);
		rest(inside);
		assertTrue(this.manager.isShown());
		assertSame(inside, this.manager.getOwner());
	}

	// ---- the focus ----

	@Test
	void aFocusTooltipGoesWithThePanelThatHoldsItAndNeedsNoClock() {
		final Button inPanel = Button.create("In panel").tooltip("Focus tip");
		compact(inPanel);
		final Column panel = Column.of(inPanel);
		final Row root = Row.of(panel, this.plain).gap(10);
		this.windows.setContent(root);
		layOut();
		inPanel.requestFocus(FocusCause.KEYBOARD);
		assertTrue(this.manager.isShown());
		tick(2.0f);
		assertTrue(this.manager.isShown(), "it stays while the focus stays");
		root.remove(panel);
		assertFalse(this.manager.isShown(), "its panel is gone");
	}

	@Test
	void aFocusTooltipGoesWhenItsPanelIsHidden() {
		final Button inPanel = Button.create("In panel").tooltip("Focus tip");
		final Column panel = Column.of(inPanel);
		this.windows.setContent(Row.of(panel, this.plain));
		layOut();
		inPanel.requestFocus(FocusCause.KEYBOARD);
		assertTrue(this.manager.isShown());
		panel.setVisible(false);
		assertFalse(this.manager.isShown());
	}

	// ---- the title, the wrapping ----

	private String markup() {
		return ((Label) this.manager.getFrame().getContent()).getText();
	}

	@Test
	void aTitleIsABoldLineOverTheTextAndBothAreEscaped() {
		this.first.setTooltip("Save & quit", "Writes <all> the files");
		assertEquals("Save & quit", this.first.getTooltipTitle());
		assertEquals("Writes <all> the files", this.first.getTooltip());
		rest(this.first);
		assertEquals("<b>Save &amp; quit</b><br/>Writes &lt;all&gt; the files", markup());
	}

	@Test
	void aTitleAloneIsBold() {
		this.first.setTooltip("Only a title", null);
		assertTrue(this.first.hasTooltip());
		rest(this.first);
		assertEquals("<b>Only a title</b>", markup());
		this.first.setTooltip(null, null);
		assertFalse(this.manager.isShown());
		assertFalse(this.first.hasTooltip());
	}

	@Test
	void aWordWiderThanTheCardIsCut() {
		this.first.setTooltip("W".repeat(120));
		rest(this.first);
		assertTrue(markup().contains("<br/>"), markup());
		assertTrue(this.manager.getFrameSize().x() <= 322, "the card does not overflow: " + this.manager.getFrameSize());
		// nothing is lost
		assertEquals(120, markup().replace("<br/>", "").length());
	}

	@Test
	void aLineFeedStartsALineWhateverItsForm() {
		for (final String separator : new String[] { "\n", "\r\n", "\r" }) {
			this.first.setTooltip("one" + separator + "two");
			rest(this.first);
			assertEquals("one<br/>two", markup(), "separator " + separator.replace("\r", "\\r").replace("\n", "\\n"));
			point(FAR);
			tick(1.0f);
		}
	}

	// ---- no obstacle ----

	@Test
	void theCardTakesNoEventAndAClickGoesToWhatIsUnderIt() {
		// a small button with a tooltip over a big one
		final Button top = Button.create("Top").tooltip("Over the big one");
		final Button big = Button.create("Big");
		big.grow().stretch();
		final int[] clicks = new int[1];
		big.onClick(() -> clicks[0]++);
		compact(top);
		this.windows.setContent(Column.of(top, big).gap(0));
		layOut();
		rest(top);
		assertTrue(this.manager.isShown());
		final Vector2f spot = this.manager.getFrameOrigin().add(this.manager.getFrameSize().multiply(0.5f));
		assertTrue(spot.y() < top.getOrigin().y(), "the card is over the big button");
		assertFalse(TestAccess.getWidgetAtPos(this.windows, spot) == null, "something is under the card");
		point(spot);
		press(1, spot);
		assertEquals(1, clicks[0], "the click reached the widget under the card");
		assertFalse(this.manager.isShown());
	}
}
