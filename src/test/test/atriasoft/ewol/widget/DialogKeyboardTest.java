package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.TestEvents;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/**
 * The keys of a dialog (Escape cancels, Enter presses the primary button, unless the focused widget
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
		WidgetInternals.measure(popup);
		WidgetInternals.setSize(popup, WINDOW);
		WidgetInternals.onLayout(popup);
	}

	private static InputSystem mouse(final Widget dest, final KeyStatus status, final int button, final Vector2f pos) {
		return new InputSystem(KeyType.mouse, status, button, pos, dest, 0, new KeySpecial());
	}

	private static InputSystem click(final Widget dest, final Vector2f pos) {
		return mouse(dest, KeyStatus.pressSingle, 1, pos);
	}

	/** A dialog subclass chooses its primary button among its own buttons (setPrimaryButton is protected). */
	private static final class ProbeDialog extends Dialog {
		void primary(final Button button) {
			setPrimaryButton(button);
		}
	}

	/** A dialog shown over a window, with a Cancel and a primary OK that do not close it, and what it did. */
	private static final class Probe {
		final ProbeDialog dialog = new ProbeDialog();
		final int[] closed = new int[1];
		final int[] clicked = new int[1];
		final Button ok = Button.create("OK");
		final Button cancel = Button.create("Cancel");

		Probe() {
			this(EwolTestContext.window());
		}

		Probe(final Window windows) {
			this.dialog.onClose(result -> this.closed[0]++);
			this.ok.onClick(() -> this.clicked[0]++);
			this.dialog.addFooter(this.cancel).addFooter(this.ok);
			this.dialog.primary(this.ok);
			this.dialog.show(windows);
		}
	}

	@Test
	void escapeClosesTheDialog() {
		final Probe probe = new Probe();
		assertTrue(WidgetInternals.systemEventEntry(probe.dialog, escape()));
		assertEquals(1, probe.closed[0]);
		assertEquals(0, probe.clicked[0]);
	}

	@Test
	void escapeRunsTheCancelActionInsteadOfClosing() {
		final Probe probe = new Probe();
		final int[] cancelled = new int[1];
		probe.dialog.cancelAction(() -> cancelled[0]++);
		assertTrue(WidgetInternals.systemEventEntry(probe.dialog, escape()));
		assertEquals(1, cancelled[0]);
		assertEquals(0, probe.closed[0]);
		// without it, it closes again
		probe.dialog.cancelAction(null);
		probe.dialog.cancel();
		assertEquals(1, probe.closed[0]);
	}

	@Test
	void escapeReachesTheDialogFromAFocusedChild() {
		final Probe probe = new Probe();
		final TextField entry = TextField.create();
		probe.dialog.content(entry);
		entry.requestFocus();
		assertTrue(entry.isFocused());
		// the TextField does not use Escape: the dialog does
		assertTrue(WidgetInternals.systemEventEntry(entry, escape()));
		assertEquals(1, probe.closed[0]);
	}

	@Test
	void enterPressesThePrimaryButton() {
		final Probe probe = new Probe();
		assertTrue(WidgetInternals.systemEventEntry(probe.dialog, enter()));
		assertEquals(1, probe.clicked[0]);
		assertEquals(0, probe.closed[0]);
		// the line feed too
		assertTrue(WidgetInternals.systemEventEntry(probe.dialog, key('\n')));
		assertEquals(2, probe.clicked[0]);
	}

	@Test
	void enterFromAFocusedWidgetThatIgnoresItPressesThePrimaryButton() {
		final Probe probe = new Probe();
		final Label label = new Label("text");
		label.setFocusable(true);
		probe.dialog.content(label);
		label.requestFocus();
		assertTrue(label.isFocused());
		assertTrue(WidgetInternals.systemEventEntry(label, enter()));
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void enterInAFocusedEntryValidatesItThenPressesThePrimaryButtonOnce() {
		final Probe probe = new Probe();
		final TextField entry = TextField.create().text("typed");
		final List<String> events = new ArrayList<>();
		entry.onSubmit(text -> events.add("enter:" + text));
		probe.ok.onClick(() -> events.add("click"));
		probe.dialog.content(entry);
		entry.requestFocus();
		assertTrue(WidgetInternals.systemEventEntry(entry, enter()));
		// the entry validated first, the primary button then, once
		assertEquals(List.of("enter:typed", "click"), events);
		assertEquals(1, probe.clicked[0]);
		// a held Enter does not press it again
		final EntrySystem held = new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r', true);
		WidgetInternals.systemEventEntry(entry, held);
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void enterConsumedByAListenerOfTheEntryDoesNotPressThePrimaryButton() {
		final Probe probe = new Probe();
		final TextField entry = TextField.create().text("typed");
		final List<String> validated = new ArrayList<>();
		entry.onSubmit(text -> {
			validated.add(text);
			entry.consumeEnter();
		});
		probe.dialog.content(entry);
		entry.requestFocus();
		assertTrue(WidgetInternals.systemEventEntry(entry, enter()));
		assertEquals(List.of("typed"), validated);
		assertEquals(0, probe.clicked[0]);
		// the consumption is for one Enter only
		final TextField plain = TextField.create().text("other");
		probe.dialog.content(plain);
		plain.requestFocus();
		WidgetInternals.systemEventEntry(plain, enter());
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void anEntryThatKeepsItsEnterDoesNotPressThePrimaryButton() {
		final Probe probe = new Probe();
		final TextField entry = TextField.create().text("typed").submitPassesToDialog(false);
		final List<String> validated = new ArrayList<>();
		entry.onSubmit(validated::add);
		probe.dialog.content(entry);
		entry.requestFocus();
		assertTrue(WidgetInternals.systemEventEntry(entry, enter()));
		assertEquals(List.of("typed"), validated);
		assertEquals(0, probe.clicked[0]);
	}

	/** A number input in a dialog. */
	private static TextField entry(final NumberField field) {
		return TestAccess.numberEntry(field);
	}

	/** The text of the entry changed, as its input handling reports it when the user types. */
	private static void type(final NumberField field, final String text) {
		entry(field).setText(text);
		TestEvents.emit(entry(field), TextField.CHANGE, text);
	}

	@Test
	void enterInANumberInputCommitsItThenPressesThePrimaryButton() {
		final Probe probe = new Probe();
		final NumberField input = new NumberField();
		input.range(0, 100).value(10);
		final List<String> events = new ArrayList<>();
		input.onChange(value -> events.add("value:" + value));
		probe.ok.onClick(() -> events.add("click"));
		probe.dialog.content(input);
		entry(input).requestFocus();
		type(input, "42");
		assertTrue(WidgetInternals.systemEventEntry(entry(input), enter()));
		// the listener of the value saw the committed value before the button action
		assertEquals(42, input.getValue());
		assertEquals(List.of("value:42.0", "click"), events);
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void enterInANumberInputWithNothingTypedPressesThePrimaryButton() {
		final Probe probe = new Probe();
		final NumberField input = new NumberField();
		input.range(0, 100).value(10);
		probe.dialog.content(input);
		entry(input).requestFocus();
		assertTrue(WidgetInternals.systemEventEntry(entry(input), enter()));
		assertEquals(10, input.getValue());
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void enterInANumberInputWithAnInvalidValueOnlyCorrectsIt() {
		final Probe probe = new Probe();
		final NumberField input = new NumberField();
		input.range(0, 100).value(10);
		probe.dialog.content(input);
		entry(input).requestFocus();
		// out of the range: clamped, the button is not pressed
		type(input, "500");
		assertTrue(WidgetInternals.systemEventEntry(entry(input), enter()));
		assertEquals(100, input.getValue());
		assertEquals("100", input.getText());
		assertEquals(0, probe.clicked[0]);
		// not a number: the last value comes back
		type(input, "abc");
		assertTrue(WidgetInternals.systemEventEntry(entry(input), enter()));
		assertEquals("100", input.getText());
		assertEquals(0, probe.clicked[0]);
		// the corrected value is now clean: the next Enter goes through
		assertTrue(WidgetInternals.systemEventEntry(entry(input), enter()));
		assertEquals(1, probe.clicked[0]);
	}

	@Test
	void enterInADecimalNumberInputThatRoundsOnlyCorrectsIt() {
		final Probe probe = new Probe();
		final NumberField input = new NumberField();
		input.range(0, 1000).value(0);
		probe.dialog.content(input);
		entry(input).requestFocus();
		type(input, "2.5");
		assertTrue(WidgetInternals.systemEventEntry(entry(input), enter()));
		assertEquals(3, input.getValue());
		assertEquals(0, probe.clicked[0]);
	}

	@Test
	void enterOnAFocusedButtonPressesThatButton() {
		final Probe probe = new Probe();
		final int[] cancelled = new int[1];
		probe.cancel.onClick(() -> cancelled[0]++);
		probe.cancel.setFocusable(true);
		probe.cancel.requestFocus();
		assertTrue(probe.cancel.isFocused());
		assertTrue(WidgetInternals.systemEventEntry(probe.cancel, enter()));
		assertEquals(1, cancelled[0]);
		assertEquals(0, probe.clicked[0]);
	}

	@Test
	void aDisabledOrMissingPrimaryButtonTakesNoEnter() {
		final Probe probe = new Probe();
		probe.ok.setDisabled(true);
		WidgetInternals.systemEventEntry(probe.dialog, enter());
		assertEquals(0, probe.clicked[0]);
		probe.ok.setDisabled(false);
		probe.dialog.primary(null);
		assertNull(probe.dialog.getPrimaryButton());
		WidgetInternals.systemEventEntry(probe.dialog, enter());
		assertEquals(0, probe.clicked[0]);
	}

	@Test
	void thePrimaryButtonHasThePrimaryLookAndIsLastOfTheFooter() {
		final ProbeDialog dialog = new ProbeDialog();
		final Button ok = Button.create("OK");
		final Button cancel = Button.create("Cancel");
		// added first, the others go before it
		dialog.addFooter(ok);
		dialog.primary(ok);
		dialog.addFooter(cancel).addFooter(Button.create("More"));
		assertSame(ok, dialog.getPrimaryButton());
		assertEquals(ButtonVariant.PRIMARY.styleName(), ok.getStyleName());
		assertSame(ok, last(dialog));
		dialog.addFooter(Button.create("Third"));
		assertSame(ok, last(dialog));
		assertEquals(4, dialog.getFooterWidgets().size());
		// chosen after: moved at the end, and the previous one is not primary any more
		dialog.primary(cancel);
		assertSame(cancel, last(dialog));
		assertEquals(4, dialog.getFooterWidgets().size());
		assertFalse(ButtonVariant.PRIMARY.styleName().equals(ok.getStyleName()));
	}

	@Test
	void aDangerousPrimaryButtonKeepsItsLook() {
		final ProbeDialog dialog = new ProbeDialog();
		final Button replace = Button.danger("Replace", () -> {});
		dialog.addFooter(replace);
		dialog.primary(replace);
		assertEquals(ButtonVariant.DANGER.styleName(), replace.getStyleName());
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
		assertNotSame(popup, TestAccess.getWidgetAtPos(popup, far));
		assertFalse(WidgetInternals.systemEventInput(popup, click(popup, far)));
		assertEquals(0, outside[0]);

		popup.closeOnOutsideClick(true);
		assertTrue(popup.isCloseOnOutsideClick());
		// outside, the pop-up takes the click
		assertSame(popup, TestAccess.getWidgetAtPos(popup, far));
		assertTrue(WidgetInternals.systemEventInput(popup, click(popup, far)));
		assertEquals(1, outside[0]);
		// another button, or the press itself, does not close
		assertFalse(WidgetInternals.systemEventInput(popup, mouse(popup, KeyStatus.pressSingle, 3, far)));
		assertFalse(WidgetInternals.systemEventInput(popup, mouse(popup, KeyStatus.down, 1, far)));
		// a click inside does not close
		assertFalse(WidgetInternals.systemEventInput(popup, click(popup, inside)));
		assertEquals(1, outside[0]);
	}

	@Test
	void aClickOnTheVeilOfADialogCancelsIt() {
		final Probe probe = new Probe();
		probe.dialog.content(new Label("content"));
		probe.dialog.sizePercent(50, 50);
		layOut(probe.dialog);
		final int[] cancelled = new int[1];
		probe.dialog.cancelAction(() -> cancelled[0]++);
		final Vector2f corner = new Vector2f(3, 3);
		final Vector2f center = new Vector2f(WINDOW.x() / 2.0f, WINDOW.y() / 2.0f);

		// by default a dialog stays open
		assertFalse(WidgetInternals.systemEventInput(probe.dialog, click(probe.dialog, corner)));
		assertEquals(0, cancelled[0]);

		probe.dialog.closeOnOutsideClick(true);
		assertSame(probe.dialog, TestAccess.getWidgetAtPos(probe.dialog, corner));
		assertTrue(WidgetInternals.systemEventInput(probe.dialog, click(probe.dialog, corner)));
		assertEquals(1, cancelled[0]);
		assertFalse(WidgetInternals.systemEventInput(probe.dialog, click(probe.dialog, center)));
		assertEquals(1, cancelled[0]);
		assertEquals(0, probe.closed[0]);
	}

	/** A widget that counts the keys it is offered. */
	private static final class Counter extends Label {
		int keys = 0;
		boolean takeEscape = false;

		Counter() {
			super("counter");
			setFocusable(true);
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
		counter.requestFocus();
		WidgetInternals.systemEventEntry(counter, enter());
		assertEquals(1, counter.keys);
		assertEquals(1, probe.clicked[0]);
		WidgetInternals.systemEventEntry(counter, escape());
		assertEquals(2, counter.keys);
		assertEquals(1, probe.closed[0]);
	}

	@Test
	void escapeTakenByTheFocusedWidgetDoesNotCloseTheDialog() {
		final Probe probe = new Probe();
		final Counter counter = new Counter();
		counter.takeEscape = true;
		probe.dialog.content(counter);
		counter.requestFocus();
		WidgetInternals.systemEventEntry(counter, escape());
		assertEquals(0, probe.closed[0]);
		counter.takeEscape = false;
		WidgetInternals.systemEventEntry(counter, escape());
		assertEquals(1, probe.closed[0]);
	}

	@Test
	void aHeldKeyDoesNotConfirmNorCancelButStaysForTheWidgets() {
		final Probe probe = new Probe();
		final Counter counter = new Counter();
		probe.dialog.content(counter);
		counter.requestFocus();
		final EntrySystem heldEnter = new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r', true);
		final EntrySystem heldEscape = new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), (char) 0x1B, true);
		WidgetInternals.systemEventEntry(counter, heldEnter);
		WidgetInternals.systemEventEntry(counter, heldEscape);
		assertEquals(0, probe.clicked[0]);
		assertEquals(0, probe.closed[0]);
		// the widget still gets the repeats (text editing, list navigation)
		assertEquals(2, counter.keys);
	}

	@Test
	void aClosedDialogTakesNoMoreKeys() {
		final Probe probe = new Probe();
		probe.dialog.close();
		assertEquals(1, probe.closed[0]);
		assertFalse(WidgetInternals.systemEventEntry(probe.dialog, enter()));
		assertFalse(WidgetInternals.systemEventEntry(probe.dialog, escape()));
		probe.dialog.cancel();
		assertFalse(probe.dialog.pressPrimaryButton());
		assertEquals(0, probe.clicked[0]);
		assertEquals(1, probe.closed[0]);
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
		final Probe parent = new Probe(windows);
		assertTrue(parent.dialog.isFocused());
		final Probe child = new Probe(windows);
		final TextField entry = TextField.create();
		child.dialog.content(entry);
		entry.requestFocus();
		assertTrue(entry.isFocused());
		// Escape on the child: it closes, the focus is the parent's
		assertTrue(WidgetInternals.systemEventEntry(entry, escape()));
		assertEquals(1, child.closed[0]);
		assertEquals(0, parent.closed[0]);
		assertEquals(1, windows.getPopupCount());
		assertFalse(entry.isFocused());
		assertTrue(parent.dialog.isFocused());
		assertSame(parent.dialog, parent.dialog.getWidgetManager().focusGet());
		// ... so Enter reaches the parent, and not the dead child
		WidgetInternals.systemEventEntry(parent.dialog.getWidgetManager().focusGet(), enter());
		assertEquals(1, parent.clicked[0]);
		assertEquals(0, child.clicked[0]);
		// the last one closing leaves no focus
		parent.dialog.cancel();
		assertNull(parent.dialog.getWidgetManager().focusGet());
	}
}
