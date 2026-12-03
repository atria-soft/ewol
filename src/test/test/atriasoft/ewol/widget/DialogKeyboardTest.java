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
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.ButtonVariant;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Entry;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.PopUp;
import org.atriasoft.ewol.widget.Widget;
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
		final Entry entry = Entry.create();
		probe.dialog.content(entry);
		entry.keepFocus();
		assertTrue(entry.isFocused());
		// the Entry does not use Escape: the dialog does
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
	void enterTakenByTheFocusedEntryDoesNotPressTheDefaultButton() {
		final Probe probe = new Probe();
		final Entry entry = Entry.create().value("typed");
		final List<String> validated = new ArrayList<>();
		probe.connections.add(entry.signalEnter.connect(validated::add));
		probe.dialog.content(entry);
		entry.keepFocus();
		assertTrue(entry.systemEventEntry(enter()));
		assertEquals(List.of("typed"), validated);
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
		assertFalse(probe.dialog.systemEventEntry(enter()));
		probe.ok.setPropertyDisabled(false);
		probe.dialog.setDefaultButton(null);
		assertNull(probe.dialog.getDefaultButton());
		assertFalse(probe.dialog.systemEventEntry(enter()));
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
		final PopUp popup = new PopUp() {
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
}
