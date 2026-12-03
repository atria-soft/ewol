package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.esignal.Connection;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The keys of a dialog (Escape cancels, Enter presses the default button, unless the focused widget
 * takes it), the place of its primary button, and the close on a click outside.
 */
class DialogKeyboardTest {
	private static final Vector2f WINDOW = new Vector2f(800, 600);

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	private static EntrySystem key(final char typed) {
		return new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), typed);
	}

	private static EntrySystem escape() {
		return key((char) 0x1B);
	}

	private static EntrySystem enter() {
		return key('\r');
	}

	private static void layOut(final Widget popup) {
		popup.calculateMinMaxSize();
		popup.setSize(WINDOW);
		popup.onChangeSize();
	}

	private static InputSystem mouse(final Widget dest, final KeyStatus status, final int button, final Vector2f pos) {
		return new InputSystem(KeyType.mouse, status, button, pos, dest, 0, new KeySpecial());
	}

	private static InputSystem click(final Widget dest, final Vector2f pos) {
		return mouse(dest, KeyStatus.pressSingle, 1, pos);
	}

	/** A dialog with a Cancel and a default OK, and what it did (the signals hold their callbacks weakly). */
	private static final class Probe {
		final Dialog dialog = Dialog.create();
		final int[] closed = new int[1];
		final int[] clicked = new int[1];
		final Button ok = Button.create("OK");
		final Button cancel = Button.create("Cancel");
		final List<Connection> connections = new ArrayList<>();

		Probe() {
			this.connections.add(this.dialog.signalClose.connect(() -> this.closed[0]++));
			this.connections.add(this.ok.signalClick.connect(() -> this.clicked[0]++));
			this.dialog.footer(this.cancel).footer(this.ok).defaultButton(this.ok);
		}
	}

	@Test
	void escapeClosesTheDialog() {
		final Probe probe = new Probe();
		assertTrue(probe.dialog.systemEventEntry(escape()));
		assertEquals(1, probe.closed[0]);
		assertEquals(0, probe.clicked[0]);
	}

	@Test
	void escapeRunsTheCancelActionInsteadOfClosing() {
		final Probe probe = new Probe();
		final int[] cancelled = new int[1];
		probe.dialog.onCancel(() -> cancelled[0]++);
		assertTrue(probe.dialog.systemEventEntry(escape()));
		assertEquals(1, cancelled[0]);
		assertEquals(0, probe.closed[0]);
		// without it, it closes again
		probe.dialog.onCancel(null);
		probe.dialog.cancel();
		assertEquals(1, probe.closed[0]);
	}

	@Test
	void escapeReachesTheDialogFromAFocusedChild() {
		final Probe probe = new Probe();
		final TextField entry = TextField.create();
		probe.dialog.content(entry);
		entry.keepFocus();
		assertTrue(entry.isFocused());
		// the TextField does not use Escape: the dialog does
		assertTrue(entry.systemEventEntry(escape()));
		assertEquals(1, probe.closed[0]);
	}

	@Test
	void enterPressesTheDefaultButton() {
		final Probe probe = new Probe();
		assertTrue(probe.dialog.systemEventEntry(enter()));
		assertEquals(1, probe.clicked[0]);
		assertEquals(0, probe.closed[0]);
		// the line feed too
		assertTrue(probe.dialog.systemEventEntry(key('\n')));
		assertEquals(2, probe.clicked[0]);
	}

	@Test
	void enterFromAFocusedWidgetThatIgnoresItPressesTheDefaultButton() {
		final Probe probe = new Probe();
		final Label label = new Label("text");
		label.setPropertyCanFocus(true);
		probe.dialog.content(label);
		label.keepFocus();
		assertTrue(label.isFocused());
		assertTrue(label.systemEventEntry(enter()));
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void enterInAFocusedEntryValidatesItThenPressesTheDefaultButtonOnce() {
		final Probe probe = new Probe();
		final TextField entry = TextField.create().value("typed");
		final List<String> events = new ArrayList<>();
		probe.connections.add(entry.signalEnter.connect(text -> events.add("enter:" + text)));
		probe.connections.add(probe.ok.signalClick.connect(() -> events.add("click")));
		probe.dialog.content(entry);
		entry.keepFocus();
		assertTrue(entry.systemEventEntry(enter()));
		// the entry validated first, the default button then, once
		assertEquals(List.of("enter:typed", "click"), events);
		assertEquals(1, probe.clicked[0]);
		// a held Enter does not press it again
		final EntrySystem held = new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r', true);
		entry.systemEventEntry(held);
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void enterConsumedByAListenerOfTheEntryDoesNotPressTheDefaultButton() {
		final Probe probe = new Probe();
		final TextField entry = TextField.create().value("typed");
		final List<String> validated = new ArrayList<>();
		probe.connections.add(entry.signalEnter.connect(text -> {
			validated.add(text);
			entry.consumeEnter();
		}));
		probe.dialog.content(entry);
		entry.keepFocus();
		assertTrue(entry.systemEventEntry(enter()));
		assertEquals(List.of("typed"), validated);
		assertEquals(0, probe.clicked[0]);
		// the consumption is for one Enter only
		final TextField plain = TextField.create().value("other");
		probe.dialog.content(plain);
		plain.keepFocus();
		plain.systemEventEntry(enter());
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void anEntryThatKeepsItsEnterDoesNotPressTheDefaultButton() {
		final Probe probe = new Probe();
		final TextField entry = TextField.create().value("typed").enterPassesOn(false);
		final List<String> validated = new ArrayList<>();
		probe.connections.add(entry.signalEnter.connect(validated::add));
		probe.dialog.content(entry);
		entry.keepFocus();
		assertTrue(entry.systemEventEntry(enter()));
		assertEquals(List.of("typed"), validated);
		assertEquals(0, probe.clicked[0]);
	}

	/** A number input in a dialog. */
	private static final class KeyboardNumberField extends NumberField {
		TextField entry() {
			return this.widgetEntry;
		}

		/** What the user does: types a text in the entry. */
		void type(final String text) {
			this.widgetEntry.setPropertyValue(text);
			this.widgetEntry.signalModify.emit(text);
		}
	}

	@Test
	void enterInANumberInputCommitsItThenPressesTheDefaultButton() {
		final Probe probe = new Probe();
		final KeyboardNumberField input = new KeyboardNumberField();
		input.range(0, 100).value(10);
		final List<String> events = new ArrayList<>();
		probe.connections.add(input.signalValue.connect(value -> events.add("value:" + value)));
		probe.connections.add(probe.ok.signalClick.connect(() -> events.add("click")));
		probe.dialog.content(input);
		input.entry().keepFocus();
		input.type("42");
		assertTrue(input.entry().systemEventEntry(enter()));
		// the listener of the value saw the committed value before the button action
		assertEquals(42, input.getPropertyValue());
		assertEquals(List.of("value:42", "click"), events);
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void enterInANumberInputWithNothingTypedPressesTheDefaultButton() {
		final Probe probe = new Probe();
		final KeyboardNumberField input = new KeyboardNumberField();
		input.range(0, 100).value(10);
		probe.dialog.content(input);
		input.entry().keepFocus();
		assertTrue(input.entry().systemEventEntry(enter()));
		assertEquals(10, input.getPropertyValue());
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void enterInANumberInputWithAnInvalidValueOnlyCorrectsIt() {
		final Probe probe = new Probe();
		final KeyboardNumberField input = new KeyboardNumberField();
		input.range(0, 100).value(10);
		probe.dialog.content(input);
		input.entry().keepFocus();
		// out of the range: clamped, the button is not pressed
		input.type("500");
		assertTrue(input.entry().systemEventEntry(enter()));
		assertEquals(100, input.getPropertyValue());
		assertEquals("100", input.getText());
		assertEquals(0, probe.clicked[0]);
		// not a number: the last value comes back
		input.type("abc");
		assertTrue(input.entry().systemEventEntry(enter()));
		assertEquals("100", input.getText());
		assertEquals(0, probe.clicked[0]);
		// the corrected value is now clean: the next Enter goes through
		assertTrue(input.entry().systemEventEntry(enter()));
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void enterInADecimalNumberInputThatRoundsOnlyCorrectsIt() {
		final Probe probe = new Probe();
		final KeyboardNumberField input = new KeyboardNumberField();
		input.range(0, 1000).value(0);
		probe.dialog.content(input);
		input.entry().keepFocus();
		input.type("2.5");
		assertTrue(input.entry().systemEventEntry(enter()));
		assertEquals(3, input.getPropertyValue());
		assertEquals(0, probe.clicked[0]);
	}

	@Test
	void enterOnAFocusedButtonPressesThatButton() {
		final Probe probe = new Probe();
		final int[] cancelled = new int[1];
		probe.connections.add(probe.cancel.signalClick.connect(() -> cancelled[0]++));
		probe.cancel.setPropertyCanFocus(true);
		probe.cancel.keepFocus();
		assertTrue(probe.cancel.isFocused());
		assertTrue(probe.cancel.systemEventEntry(enter()));
		assertEquals(1, cancelled[0]);
		assertEquals(0, probe.clicked[0]);
	}

	@Test
	void aDisabledOrMissingDefaultButtonTakesNoEnter() {
		final Probe probe = new Probe();
		probe.ok.setPropertyDisabled(true);
		probe.dialog.systemEventEntry(enter());
		assertEquals(0, probe.clicked[0]);
		probe.ok.setPropertyDisabled(false);
		probe.dialog.setDefaultButton(null);
		assertNull(probe.dialog.getDefaultButton());
		probe.dialog.systemEventEntry(enter());
		assertEquals(0, probe.clicked[0]);
	}

	@Test
	void theDefaultButtonIsPrimaryAndLastOfTheFooter() {
		final Dialog dialog = Dialog.create();
		final Button ok = Button.create("OK");
		final Button cancel = Button.create("Cancel");
		// added first, the others go before it
		dialog.footer(ok).defaultButton(ok);
		dialog.footer(cancel).footer(Button.create("More"));
		assertSame(ok, dialog.getDefaultButton());
		assertEquals(ButtonVariant.PRIMARY.styleName(), ok.getPropertyStyle());
		assertSame(ok, last(dialog));
		dialog.footer(Button.create("Third"));
		assertSame(ok, last(dialog));
		assertEquals(4, dialog.getFooterWidgets().size());
		// chosen after: moved at the end, and the previous one is not primary any more
		dialog.defaultButton(cancel);
		assertSame(cancel, last(dialog));
		assertEquals(4, dialog.getFooterWidgets().size());
		assertFalse(ButtonVariant.PRIMARY.styleName().equals(ok.getPropertyStyle()));
	}

	@Test
	void aDangerousDefaultButtonKeepsItsLook() {
		final Dialog dialog = Dialog.create();
		final Button replace = Button.danger("Replace", () -> {});
		dialog.footer(replace).defaultButton(replace);
		assertEquals(ButtonVariant.DANGER.styleName(), replace.getPropertyStyle());
	}

	private static Widget last(final Dialog dialog) {
		final List<Widget> footer = dialog.getFooterWidgets();
		return footer.get(footer.size() - 1);
	}

	@Test
	void aClickOutsideAPopUpClosesItOnlyWhenAsked() {
		final int[] outside = new int[1];
		final Popup popup = new Popup() {
			@Override
			protected void onOutsideClick() {
				outside[0]++;
			}
		};
		popup.content(new Label("content"));
		layOut(popup);
		final Vector2f inside = popup.getOrigin().add(popup.getSize().x() / 2.0f, popup.getSize().y() / 2.0f);
		final Vector2f far = new Vector2f(-5, -5);

		// not asked: the click outside belongs to nobody, nothing closes
		assertNotSame(popup, popup.getWidgetAtPos(far));
		assertFalse(popup.systemEventInput(click(popup, far)));
		assertEquals(0, outside[0]);

		popup.closeOnOutside(true);
		assertTrue(popup.isPropertyCloseOutEvent());
		// outside, the pop-up takes the click
		assertSame(popup, popup.getWidgetAtPos(far));
		assertTrue(popup.systemEventInput(click(popup, far)));
		assertEquals(1, outside[0]);
		// another button, or the press itself, does not close
		assertFalse(popup.systemEventInput(mouse(popup, KeyStatus.pressSingle, 3, far)));
		assertFalse(popup.systemEventInput(mouse(popup, KeyStatus.down, 1, far)));
		// a click inside does not close
		assertFalse(popup.systemEventInput(click(popup, inside)));
		assertEquals(1, outside[0]);
	}

	@Test
	void aClickOnTheVeilOfADialogCancelsIt() {
		final Probe probe = new Probe();
		probe.dialog.content(new Label("content"));
		probe.dialog.setDialogSizePercent(50, 50);
		layOut(probe.dialog);
		final int[] cancelled = new int[1];
		probe.dialog.onCancel(() -> cancelled[0]++);
		final Vector2f corner = new Vector2f(3, 3);
		final Vector2f center = new Vector2f(WINDOW.x() / 2.0f, WINDOW.y() / 2.0f);

		// by default a dialog stays open
		assertFalse(probe.dialog.systemEventInput(click(probe.dialog, corner)));
		assertEquals(0, cancelled[0]);

		probe.dialog.closeOnOutside(true);
		assertSame(probe.dialog, probe.dialog.getWidgetAtPos(corner));
		assertTrue(probe.dialog.systemEventInput(click(probe.dialog, corner)));
		assertEquals(1, cancelled[0]);
		assertFalse(probe.dialog.systemEventInput(click(probe.dialog, center)));
		assertEquals(1, cancelled[0]);
		assertEquals(0, probe.closed[0]);
	}

	/** A widget that counts the keys it is offered. */
	private static final class Counter extends Label {
		int keys = 0;
		boolean takeEscape = false;

		Counter() {
			super("counter");
			setPropertyCanFocus(true);
		}

		@Override
		protected boolean onEventEntry(final EventEntry event) {
			this.keys++;
			return this.takeEscape && event.getChar() != null && event.getChar() == 0x1B;
		}
	}

	@Test
	void aKeyNobodyTakesIsOfferedOnceToTheFocusedWidget() {
		final Probe probe = new Probe();
		final Counter counter = new Counter();
		probe.dialog.content(counter);
		counter.keepFocus();
		counter.systemEventEntry(enter());
		assertEquals(1, counter.keys);
		assertEquals(1, probe.clicked[0]);
		counter.systemEventEntry(escape());
		assertEquals(2, counter.keys);
		assertEquals(1, probe.closed[0]);
	}

	@Test
	void escapeTakenByTheFocusedWidgetDoesNotCloseTheDialog() {
		final Probe probe = new Probe();
		final Counter counter = new Counter();
		counter.takeEscape = true;
		probe.dialog.content(counter);
		counter.keepFocus();
		counter.systemEventEntry(escape());
		assertEquals(0, probe.closed[0]);
		counter.takeEscape = false;
		counter.systemEventEntry(escape());
		assertEquals(1, probe.closed[0]);
	}

	@Test
	void aHeldKeyDoesNotConfirmNorCancelButStaysForTheWidgets() {
		final Probe probe = new Probe();
		final Counter counter = new Counter();
		probe.dialog.content(counter);
		counter.keepFocus();
		final EntrySystem heldEnter = new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r', true);
		final EntrySystem heldEscape = new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), (char) 0x1B, true);
		counter.systemEventEntry(heldEnter);
		counter.systemEventEntry(heldEscape);
		assertEquals(0, probe.clicked[0]);
		assertEquals(0, probe.closed[0]);
		// the widget still gets the repeats (text editing, list navigation)
		assertEquals(2, counter.keys);
	}

	@Test
	void aClosedDialogTakesNoMoreKeys() {
		final Probe probe = new Probe();
		probe.dialog.destroy();
		assertFalse(probe.dialog.systemEventEntry(enter()));
		assertFalse(probe.dialog.systemEventEntry(escape()));
		probe.dialog.cancel();
		assertFalse(probe.dialog.activateDefaultButton());
		assertEquals(0, probe.clicked[0]);
		assertEquals(0, probe.closed[0]);
	}

	@Test
	void closingTwiceEmitsOnce() {
		final Probe probe = new Probe();
		probe.dialog.cancel();
		probe.dialog.cancel();
		assertEquals(1, probe.closed[0]);
	}

	@Test
	void theFocusGoesBackToTheDialogBelowWhenOneCloses() {
		final Window windows = new Window() {};
		final Probe parent = new Probe();
		final Probe child = new Probe();
		final TextField entry = TextField.create();
		child.dialog.content(entry);
		windows.popUpWidgetPush(parent.dialog);
		assertTrue(parent.dialog.isFocused());
		windows.popUpWidgetPush(child.dialog);
		entry.keepFocus();
		assertTrue(entry.isFocused());
		// Escape on the child: it closes, the focus is the parent's
		assertTrue(entry.systemEventEntry(escape()));
		assertEquals(1, child.closed[0]);
		assertEquals(0, parent.closed[0]);
		assertEquals(1, windows.popUpCount());
		assertFalse(entry.isFocused());
		assertTrue(parent.dialog.isFocused());
		assertSame(parent.dialog, parent.dialog.getWidgetManager().focusGet());
		// ... so Enter reaches the parent, and not the dead child
		parent.dialog.getWidgetManager().focusGet().systemEventEntry(enter());
		assertEquals(1, parent.clicked[0]);
		assertEquals(0, child.clicked[0]);
		// the last one closing leaves no focus
		parent.dialog.cancel();
		assertNull(parent.dialog.getWidgetManager().focusGet());
	}
}
