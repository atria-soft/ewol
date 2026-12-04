package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.PopoverManager;
import org.atriasoft.ewol.widget.meta.PopoverPosition;
import org.atriasoft.ewol.widget.meta.PopoverTrigger;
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
 * The popover of a trigger: it opens on hover or on the keyboard focus, closes when the pointer left
 * both the trigger and the popover (the popover receives no mouse event), and on Escape. An unmanaged
 * popover that stays open does not block the window.
 */
class PopoverTriggerTest {
	private static final Vector2f WINDOW = new Vector2f(800, 600);
	private static final Vector2f ON_TRIGGER = new Vector2f(150, 515);
	/** In the gap under the trigger, where the arrow of the popover is. */
	private static final Vector2f ON_POPOVER = new Vector2f(150, 492);
	private static final Vector2f FAR = new Vector2f(700, 50);
	private static long clockNanos = System.nanoTime() + 1_000_000_000_000L;

	private Window windows;
	private PopoverManager manager;
	private PopoverTrigger trigger;
	private Button button;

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
		WidgetInternals.onLayout(this.windows);
		this.manager = this.windows.getPopoverManager();
		this.button = Button.create("Hover me");
		this.trigger = PopoverTrigger.create(this.button).popoverContent(() -> new Label("tip"))
				.position(PopoverPosition.AUTO).hoverDelay(0.2f);
		WidgetInternals.setOrigin(this.trigger, new Vector2f(100, 500));
		WidgetInternals.setSize(this.trigger, new Vector2f(100, 30));
		// let the pointer position be known before the first tick
		point(FAR);
		// a frame that tells no time: the first frame of a loop has no delta, so it must not be one of the ticks
		UiLoop.frame(Clock.systemUTC(), clockNanos);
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

	private void mouse(final KeyStatus status, final Vector2f pos) {
		WidgetInternals.systemEventInput(this.trigger, new InputSystem(KeyType.mouse, status, 0, pos, this.button, 0, new KeySpecial()));
	}

	private void hoverTheTrigger() {
		point(ON_TRIGGER);
		mouse(KeyStatus.move, ON_TRIGGER);
		tick(0.3f);
	}

	private static EntrySystem escape() {
		return new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), (char) 0x1B);
	}

	private static void layOut(final Widget popover) {
		WidgetInternals.measure(popover);
		WidgetInternals.setSize(popover, WINDOW);
		WidgetInternals.onLayout(popover);
	}

	@Test
	void hoveringTheTriggerOpensThePopover() {
		assertFalse(this.manager.hasActivePopovers());
		hoverTheTrigger();
		assertTrue(this.manager.hasActivePopovers());
	}

	@Test
	void thePopoverStaysWhileThePointerIsOnIt() {
		hoverTheTrigger();
		// the mouse goes from the trigger onto the popover: the trigger sees a leave inside the popover
		point(ON_POPOVER);
		mouse(KeyStatus.leave, ON_POPOVER);
		tick(0.1f);
		tick(0.5f);
		assertTrue(this.manager.hasActivePopovers());
	}

	@Test
	void thePopoverClosesAfterAGraceWhenThePointerLeavesBoth() {
		hoverTheTrigger();
		point(ON_POPOVER);
		mouse(KeyStatus.leave, ON_POPOVER);
		tick(0.5f);
		assertTrue(this.manager.hasActivePopovers());
		// no event reaches the trigger any more, the pointer goes away
		point(FAR);
		tick(0.05f);
		assertTrue(this.manager.hasActivePopovers(), "a short while is allowed");
		tick(0.2f);
		assertFalse(this.manager.hasActivePopovers(), "the popover stayed open forever");
	}

	@Test
	void backOnThePopoverInTimeKeepsIt() {
		hoverTheTrigger();
		point(ON_POPOVER);
		mouse(KeyStatus.leave, ON_POPOVER);
		point(FAR);
		tick(0.1f);
		point(ON_POPOVER);
		tick(0.1f);
		point(FAR);
		tick(0.1f);
		assertTrue(this.manager.hasActivePopovers(), "the grace restarts");
	}

	@Test
	void leavingTheTriggerForTheOutsideClosesAfterTheGrace() {
		hoverTheTrigger();
		point(FAR);
		mouse(KeyStatus.leave, FAR);
		assertTrue(this.manager.hasActivePopovers());
		tick(0.3f);
		assertFalse(this.manager.hasActivePopovers());
	}

	@Test
	void escapeClosesThePopoverAndItDoesNotComeBackUntilTheMouseLeft() {
		hoverTheTrigger();
		assertTrue(this.manager.hasActivePopovers());
		// a tooltip closes and the key goes on (to the dialog, menu or entry the user is in)
		assertFalse(WidgetInternals.systemEventEntry(this.windows, escape()));
		assertFalse(this.manager.hasActivePopovers());
		// still on the trigger
		mouse(KeyStatus.move, ON_TRIGGER);
		tick(0.5f);
		assertFalse(this.manager.hasActivePopovers());
		// out and in again
		point(FAR);
		mouse(KeyStatus.leave, FAR);
		point(ON_TRIGGER);
		mouse(KeyStatus.move, ON_TRIGGER);
		tick(0.3f);
		assertTrue(this.manager.hasActivePopovers());
	}

	@Test
	void escapeWithoutPopoverIsLeftToTheOthers() {
		assertFalse(WidgetInternals.systemEventEntry(this.windows, escape()));
	}

	@Test
	void theKeyboardFocusOnTheTriggerOpensThePopoverAndLosingItClosesIt() {
		this.button.requestFocus(FocusCause.KEYBOARD);
		assertTrue(this.manager.hasActivePopovers());
		// the mouse is elsewhere: only the focus holds it
		point(FAR);
		tick(1.0f);
		assertTrue(this.manager.hasActivePopovers());
		final TextField other = TextField.create();
		other.requestFocus();
		assertFalse(this.manager.hasActivePopovers());
	}

	@Test
	void aFocusGivenByCodeDoesNotOpenThePopover() {
		// a select taking the focus back, the first widget of a dialog...
		this.button.requestFocus();
		assertFalse(this.manager.hasActivePopovers());
		point(FAR);
		tick(1.0f);
		assertFalse(this.manager.hasActivePopovers());
	}

	@Test
	void theMouseTakesOverFromTheFocusAndClosesItAfterLeaving() {
		this.button.requestFocus(FocusCause.KEYBOARD);
		assertTrue(this.manager.hasActivePopovers());
		point(ON_TRIGGER);
		mouse(KeyStatus.move, ON_TRIGGER);
		tick(0.3f);
		assertTrue(this.manager.hasActivePopovers());
		point(FAR);
		mouse(KeyStatus.leave, FAR);
		tick(0.3f);
		assertFalse(this.manager.hasActivePopovers(), "the focus still on the button does not hold it");
	}

	@Test
	void aTriggerRemovedFromItsParentClosesItsPopover() {
		final Column holder = Column.of(this.trigger);
		hoverTheTrigger();
		assertTrue(this.manager.hasActivePopovers());
		holder.remove(this.trigger);
		assertFalse(this.manager.hasActivePopovers());
		// and nothing runs any more
		tick(1.0f);
		assertFalse(this.manager.hasActivePopovers());
	}

	@Test
	void aDestroyedTriggerClosesItsPopover() {
		hoverTheTrigger();
		this.trigger.dispose();
		assertFalse(this.manager.hasActivePopovers());
	}

	@Test
	void removingAllThePopoversTellsTheTrigger() {
		hoverTheTrigger();
		this.manager.removeAll();
		assertFalse(this.manager.hasActivePopovers());
		// the trigger forgot it: the mouse leaving and entering opens a new one
		point(FAR);
		mouse(KeyStatus.leave, FAR);
		point(ON_TRIGGER);
		mouse(KeyStatus.move, ON_TRIGGER);
		tick(0.3f);
		assertTrue(this.manager.hasActivePopovers());
	}

	@Test
	void escapeIsUsedByAPopoverShownByTheApplication() {
		Popover.create().content(new Label("x")).anchor(new Vector2f(100, 500), new Vector2f(100, 30)).show();
		assertTrue(this.manager.hasActivePopovers());
		assertTrue(WidgetInternals.systemEventEntry(this.windows, escape()));
		assertFalse(this.manager.hasActivePopovers());
	}

	@Test
	void anOpenTooltipDoesNotEatTheEscapeOfADialog() {
		final Dialog dialog = Dialog.create();
		final int[] closed = new int[1];
		dialog.onClose(result -> closed[0]++);
		dialog.show(this.windows);
		hoverTheTrigger();
		assertTrue(this.manager.hasActivePopovers());
		final Widget focused = Ewol.getContext().getFocusedWidget();
		assertTrue(focused != null && WidgetInternals.systemEventEntry(focused, escape()));
		assertFalse(this.manager.hasActivePopovers());
		assertEquals(1, closed[0], "the same Escape closed the dialog too");
	}

	@Test
	void anUnmanagedPopoverThatStaysOpenDoesNotBlockTheWindow() {
		final Popover popover = Popover.create().content(new Label("x"))
				.anchor(new Vector2f(100, 500), new Vector2f(100, 30)).closeOnOutsideClick(false).closeOnHoverLeave(false);
		layOut(popover);
		assertNull(TestAccess.getWidgetAtPos(popover, FAR), "the popover captures the whole window");
		assertSame(popover, TestAccess.getWidgetAtPos(popover, new Vector2f(150, 515)));
	}

	@Test
	void aPopoverThatClosesOnAnOutsideClickSeesTheWholeWindow() {
		final Popover popover = Popover.create().content(new Label("x"))
				.anchor(new Vector2f(100, 500), new Vector2f(100, 30));
		layOut(popover);
		assertSame(popover, TestAccess.getWidgetAtPos(popover, FAR));
	}

	@Test
	void aContentFactoryThatReturnsNullNamesTheFactoryAndWhatToReturn() {
		this.trigger.popoverContent(() -> null);
		point(ON_TRIGGER);
		mouse(KeyStatus.move, ON_TRIGGER);
		// the popover opens after the hover delay: the error comes out of the frame that opens it
		final IllegalStateException thrown = assertThrows(IllegalStateException.class, () -> tick(0.3f));
		assertTrue(thrown.getMessage().contains("PopoverTrigger.popoverContent(factory)"), thrown.getMessage());
		assertTrue(thrown.getMessage().contains("return the widget"), thrown.getMessage());
		assertFalse(thrown.getMessage().contains("setContent(null)"), thrown.getMessage());
		assertFalse(this.manager.hasActivePopovers());
	}
}
