package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.internal.UiLoop;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Overlay;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.Menu;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.Popover;
import org.atriasoft.ewol.widget.meta.SelectPopup;
import org.atriasoft.ewol.widget.notification.NotificationManager;
import org.atriasoft.ewol.widget.notification.Toast;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * The contract shared by every overlay (Popup, Dialog, Menu, the list of a select, Popover, Toast): show over the
 * window of the context or a given one, close once with a result, onClose after it left, shown again with its
 * listeners, and the errors that name the fix. The window's own pop-up calls too.
 */
class OverlayTest {
	private Window windows;
	private Window previous;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.previous = Ewol.getContext().getWindow();
		this.windows = new Window() {};
		WidgetInternals.setSize(this.windows, new Vector2f(800, 600));
		EwolTestContext.setCurrentWindow(this.windows);
	}

	@AfterEach
	void tearDown() {
		EwolTestContext.setCurrentWindow(this.previous);
	}

	private static EntrySystem escape() {
		return new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), (char) 0x1B);
	}

	/** Every overlay, built afresh: the rules below hold for each. */
	private static List<Overlay> overlays() {
		return List.of(Popup.create().content(new Label("popup")), Menu.create().item("Open", () -> {}),
				SelectPopup.create(List.of("a", "b"), 0), Popover.create().content(new Label("tip")),
				Toast.info("Saved", "The map is saved"), ColorPickerDialog.create(Color.RED));
	}

	@Test
	void showUsesTheWindowOfTheContextAndShowingTwiceDoesNothing() {
		for (final Overlay overlay : overlays()) {
			final String who = overlay.getClass().getSimpleName();
			assertFalse(overlay.isShowing(), who);
			assertSame(overlay, overlay.show(), who);
			assertTrue(overlay.isShowing(), who);
			overlay.show();
			overlay.show(this.windows);
			assertTrue(overlay.isShowing(), who);
			overlay.close();
			assertFalse(overlay.isShowing(), who);
		}
	}

	@Test
	void closeRunsTheListenersOnceWithTheResultAfterTheOverlayLeft() {
		for (final Overlay overlay : overlays()) {
			final String who = overlay.getClass().getSimpleName();
			final List<CloseResult> results = new ArrayList<>();
			final List<Boolean> showingThen = new ArrayList<>();
			overlay.onClose(result -> {
				results.add(result);
				showingThen.add(overlay.isShowing());
			});
			// not shown: nothing to close
			overlay.close();
			assertEquals(List.of(), results, who);
			overlay.show();
			overlay.close();
			overlay.close();
			assertEquals(List.of(CloseResult.CANCELLED), results, who);
			assertEquals(List.of(false), showingThen, who + ": the listener runs once it left the window");
			// shown again: same listeners, another closing
			overlay.show();
			overlay.close(CloseResult.CONFIRMED);
			assertEquals(List.of(CloseResult.CANCELLED, CloseResult.CONFIRMED), results, who);
		}
	}

	@Test
	void theWrongCallsNameTheFix() {
		for (final Overlay overlay : overlays()) {
			final String who = overlay.getClass().getSimpleName();
			final IllegalArgumentException nullWindow = assertThrows(IllegalArgumentException.class, () -> overlay.show(null), who);
			assertTrue(nullWindow.getMessage().contains("show()"), nullWindow.getMessage());
			final IllegalArgumentException nullResult = assertThrows(IllegalArgumentException.class, () -> overlay.close(null), who);
			assertTrue(nullResult.getMessage().contains("close()"), nullResult.getMessage());
			overlay.show();
			final IllegalStateException other = assertThrows(IllegalStateException.class, () -> overlay.show(new Window() {}), who);
			assertTrue(other.getMessage().contains("close()"), other.getMessage());
			overlay.close();
		}
		// no window shown yet: show() says how to give one
		EwolTestContext.setCurrentWindow(null);
		for (final Overlay overlay : overlays()) {
			final IllegalStateException none = assertThrows(IllegalStateException.class, overlay::show);
			assertTrue(none.getMessage().contains("show(window)"), none.getMessage());
		}
	}

	@Test
	void anOverlayDestroyedWhileShownClosesCancelledAndCannotBeShownAgain() {
		for (final Overlay overlay : overlays()) {
			if (!(overlay instanceof final Widget widget)) {
				continue;
			}
			final String who = overlay.getClass().getSimpleName();
			final List<CloseResult> results = new ArrayList<>();
			overlay.onClose(results::add);
			overlay.show();
			widget.dispose();
			assertEquals(List.of(CloseResult.CANCELLED), results, who + ": onClose runs when a shown overlay is destroyed");
			assertFalse(overlay.isShowing(), who);
			assertEquals(0, this.windows.getPopupCount(), who);
			final IllegalStateException destroyed = assertThrows(IllegalStateException.class, overlay::show, who);
			assertTrue(destroyed.getMessage().contains("build a new one"), destroyed.getMessage());
			assertFalse(overlay.isShowing(), who);
		}
	}

	@Test
	void aCloseDuringTheOnCloseOfAClosingDoesNothingButOneAfterAReopeningCloses() {
		for (final Overlay overlay : overlays()) {
			final String who = overlay.getClass().getSimpleName();
			final List<String> events = new ArrayList<>();
			final boolean[] reopen = { true };
			overlay.onClose(result -> {
				events.add("first " + result);
				// a close() while the closing is told: it is closed already, nothing happens
				overlay.close();
			});
			overlay.onClose(result -> {
				if (reopen[0]) {
					reopen[0] = false;
					overlay.show();
					// shown again by a listener: a close() now is a real closing, heard by every listener
					overlay.close(CloseResult.CONFIRMED);
				}
			});
			overlay.show();
			overlay.close();
			assertFalse(overlay.isShowing(), who);
			assertEquals(List.of("first CANCELLED", "first CONFIRMED"), events, who);
		}
	}

	@Test
	void escapeClosesAPopupCancelled() {
		final Popup popup = Popup.create().content(new Label("popup"));
		final List<CloseResult> results = new ArrayList<>();
		popup.onClose(results::add);
		popup.show();
		assertTrue(WidgetInternals.systemEventEntry(popup, escape()));
		assertEquals(List.of(CloseResult.CANCELLED), results);
		// closed, it takes no key
		assertFalse(WidgetInternals.systemEventEntry(popup, escape()));
	}

	@Test
	void aCancelActionReplacesTheClosing() {
		final Popup popup = Popup.create().content(new Label("loading"));
		final int[] asked = new int[1];
		popup.cancelAction(() -> asked[0]++).show();
		WidgetInternals.systemEventEntry(popup, escape());
		assertEquals(1, asked[0]);
		assertTrue(popup.isShowing(), "the action decides: it did not close");
		popup.cancelAction(null);
		popup.cancel();
		assertFalse(popup.isShowing());
	}

	@Test
	void anItemOfAMenuClosesItConfirmed() {
		final List<String> done = new ArrayList<>();
		final Menu menu = Menu.create().item("Open", () -> done.add("open"));
		final List<CloseResult> results = new ArrayList<>();
		menu.onClose(results::add).show();
		WidgetInternals.systemEventEntry(menu, new EntrySystem(KeyKeyboard.DOWN, KeyStatus.down, new KeySpecial(), null));
		WidgetInternals.systemEventEntry(menu, new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r'));
		assertEquals(List.of("open"), done);
		assertEquals(List.of(CloseResult.CONFIRMED), results);
	}

	@Test
	void aChoiceInTheListOfASelectClosesItConfirmed() {
		final SelectPopup list = SelectPopup.create(List.of("a", "b"), 0);
		final List<Integer> chosen = new ArrayList<>();
		final List<CloseResult> results = new ArrayList<>();
		list.onChoose(chosen::add).onClose(results::add).show();
		WidgetInternals.systemEventEntry(list, new EntrySystem(KeyKeyboard.DOWN, KeyStatus.down, new KeySpecial(), null));
		WidgetInternals.systemEventEntry(list, new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r'));
		assertEquals(List.of(1), chosen);
		assertEquals(List.of(CloseResult.CONFIRMED), results);
	}

	@Test
	void aPickerShownAgainStartsFromItsCurrentColor() {
		final ColorPickerDialog picker = ColorPickerDialog.create(Color.RED);
		final List<Color> confirmed = new ArrayList<>();
		picker.onConfirm(confirmed::add).show();
		picker.pick(Color.BLUE);
		picker.select();
		assertEquals(List.of(Color.BLUE), confirmed);
		// shown again: the color it ended on is the original one, a cancel goes back to it
		picker.show();
		assertEquals(Color.BLUE, picker.getOriginalColor());
		picker.pick(Color.GREEN);
		picker.cancel();
		assertEquals(Color.BLUE, picker.getCurrentColor());
		assertEquals(List.of(Color.BLUE), confirmed);
	}

	@Test
	void aToastClosesCancelledAtTheEndOfItsDelay() {
		final Clock clock = Clock.systemUTC();
		final long start = System.nanoTime();
		UiLoop.frame(clock, start);
		final List<CloseResult> results = new ArrayList<>();
		final Toast toast = Toast.info("Saved", "The map is saved").overrideTimeout(1.0f).onClose(results::add).show();
		final NotificationManager manager = this.windows.notifications();
		assertTrue(manager.hasActiveToasts());
		// frames of 250 ms at most, as a real loop: a frame after a longer pause tells 250 ms only
		for (int frame = 1; frame <= 2; frame++) {
			UiLoop.frame(clock, start + frame * 250_000_000L);
		}
		assertTrue(toast.isShowing());
		for (int frame = 3; frame <= 6; frame++) {
			UiLoop.frame(clock, start + frame * 250_000_000L);
		}
		assertFalse(toast.isShowing());
		assertEquals(List.of(CloseResult.CANCELLED), results);
		assertFalse(manager.hasActiveToasts());
	}

	@Test
	void theWindowShowsAPlainWidgetAndClosesThePopUpOnTop() {
		final Widget pause = new Label("pause");
		this.windows.showPopup(pause);
		this.windows.showPopup(pause);
		assertEquals(1, this.windows.getPopupCount());
		assertTrue(this.windows.isPopup(pause));
		// an overlay given to showPopup shows itself
		final Popup popup = Popup.create().content(new Label("popup"));
		final List<CloseResult> results = new ArrayList<>();
		popup.onClose(results::add);
		this.windows.showPopup(popup);
		assertTrue(popup.isShowing());
		assertEquals(2, this.windows.getPopupCount());
		// the top one: the overlay closes (its listeners run), then the plain widget is taken away
		this.windows.closeTopPopup();
		assertEquals(List.of(CloseResult.CANCELLED), results);
		this.windows.closeTopPopup();
		assertEquals(0, this.windows.getPopupCount());
		this.windows.closeTopPopup();
		final IllegalArgumentException none = assertThrows(IllegalArgumentException.class, () -> this.windows.showPopup(null));
		assertTrue(none.getMessage().contains("showPopup"), none.getMessage());
	}

	@Test
	void theNotificationsOfAWindowAreAlwaysThere() {
		final NotificationManager manager = this.windows.notifications();
		assertSame(manager, this.windows.notifications());
		final Toast toast = manager.info("Saved", "The map is saved");
		assertTrue(toast.isShowing());
		toast.close();
		assertFalse(manager.hasActiveToasts());
	}

	private static Widget focused() {
		return Ewol.getContext().getWidgetManager().focusGet();
	}

	@Test
	void aDialogDestroyedWhileStackedGivesTheFocusBackLikeAClose() {
		final TextField main = TextField.create();
		this.windows.setContent(Column.of(main));
		main.requestFocus();
		final TextField field1 = TextField.create();
		final Popup popup1 = Popup.create().content(field1);
		popup1.show();
		field1.requestFocus();
		final TextField field2 = TextField.create();
		final Popup popup2 = Popup.create().content(field2);
		popup2.show();
		field2.requestFocus();
		assertSame(field2, focused());
		// dispose() ends like close(): the dialog below has the focus again, in its field
		popup2.dispose();
		assertSame(field1, focused());
		// the last one: the widget that had the focus before the dialog
		popup1.dispose();
		assertSame(main, focused());
	}

	@Test
	void aDialogDestroyedAloneGivesTheFocusBackToTheWidgetBeforeIt() {
		final TextField main = TextField.create();
		this.windows.setContent(Column.of(main));
		main.requestFocus();
		final TextField field = TextField.create();
		final Popup popup = Popup.create().content(field);
		popup.show();
		field.requestFocus();
		popup.dispose();
		assertSame(main, focused());
	}

	@Test
	void anOrdinaryWidgetDestroyedWithTheFocusDoesNotKeepIt() {
		final TextField field = TextField.create();
		final Column column = Column.of(field);
		this.windows.setContent(column);
		field.requestFocus();
		assertSame(field, focused());
		field.dispose();
		assertTrue(focused() != field);
		final TextField other = TextField.create();
		final Column second = Column.of(other);
		this.windows.setContent(second);
		other.requestFocus();
		second.dispose();
		assertTrue(focused() != other);
	}

	/** A window with a field that has the focus, and a popover shown with a field of its own that has the focus. */
	private TextField mainField;
	private TextField popoverField;

	private Popover focusedPopover() {
		this.mainField = TextField.create();
		this.windows.setContent(Column.of(this.mainField));
		this.mainField.requestFocus();
		this.popoverField = TextField.create();
		final Popover popover = Popover.create().content(this.popoverField);
		popover.show(this.windows);
		this.popoverField.requestFocus();
		assertSame(this.popoverField, focused());
		return popover;
	}

	@Test
	void aClosedPopoverGivesTheFocusBackToTheWidgetThatHadItBeforeIt() {
		focusedPopover().close();
		assertSame(this.mainField, focused());
		// the other ways to close it: the window, Escape, the end of the popover
		final Popover byWindow = focusedPopover();
		assertTrue(this.windows.closePopup(byWindow));
		assertSame(this.mainField, focused());
		final Popover disposed = focusedPopover();
		disposed.dispose();
		assertSame(this.mainField, focused());
	}

	@Test
	void aClosedPopoverTakesTheFocusAwayWhenTheWidgetBeforeIsGone() {
		final Popover popover = focusedPopover();
		this.mainField.setVisible(false);
		popover.close();
		assertTrue(focused() != this.popoverField, "the keys must not reach the field of a closed popover");
		assertTrue(focused() != this.mainField, "and not the hidden field either");
		final Popover second = focusedPopover();
		this.mainField.dispose();
		second.close();
		assertTrue(focused() != this.popoverField);
	}

	@Test
	void aPopoverClosedWhileTheFocusIsElsewhereLeavesIt() {
		final TextField main = TextField.create();
		final TextField other = TextField.create();
		this.windows.setContent(Column.of(main, other));
		main.requestFocus();
		final Popover popover = Popover.create().content(new Label("tip"));
		popover.show(this.windows);
		other.requestFocus();
		popover.close();
		assertSame(other, focused());
	}

	@Test
	void aPopoverOverADialogGivesTheFocusBackInTheDialog() {
		final TextField main = TextField.create();
		this.windows.setContent(Column.of(main));
		main.requestFocus();
		final TextField dialogField = TextField.create();
		final Popup dialog = Popup.create().content(dialogField);
		dialog.show();
		dialogField.requestFocus();
		final TextField inner = TextField.create();
		final Popover popover = Popover.create().content(inner);
		popover.show(this.windows);
		inner.requestFocus();
		popover.close();
		assertSame(dialogField, focused());
		// the dialog goes while a popover has its focus: nothing of the popover keeps it
		dialog.close();
		assertSame(main, focused());
	}

	@Test
	void aClosedMenuAndAClosedSelectListGiveTheFocusBack() {
		final TextField main = TextField.create();
		this.windows.setContent(Column.of(main));
		main.requestFocus();
		final Menu menu = Menu.create().item("Open", () -> {});
		menu.show();
		assertTrue(focused() != main, "an open menu has the focus");
		menu.close();
		assertSame(main, focused());
		final SelectPopup list = SelectPopup.create(List.of("a", "b"), 0);
		list.show();
		list.close();
		assertSame(main, focused());
		// a toast never takes the focus
		final Toast toast = Toast.info("Saved", "The map is saved");
		toast.show();
		assertSame(main, focused());
		toast.close();
		assertSame(main, focused());
	}
}
