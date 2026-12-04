package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;
import org.atriasoft.ewol.internal.WidgetInternals;

/** The characters an entry inserts: text, not the shortcuts typed with Control (gale hands Ctrl+Z as a z). */
class TextFieldTest {

	private TextField entry;

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		this.entry = new TextField();
		this.entry.setText("abc");
	}

	private static KeySpecial keys(final boolean ctrlLeft, final boolean shift, final boolean altLeft,
			final boolean altGr) {
		final KeySpecial special = new KeySpecial();
		special.setCtrlLeft(ctrlLeft);
		special.setShiftLeft(shift);
		special.setAltLeft(altLeft);
		special.setAltRight(altGr);
		return special;
	}

	private boolean type(final KeySpecial special, final char typed) {
		return TestAccess.onEventEntry(this.entry, new EventEntry(special, KeyKeyboard.CHARACTER, KeyStatus.down, typed));
	}

	@Test
	void aLetterIsInserted() {
		type(keys(false, false, false, false), 'd');
		type(keys(false, true, false, false), 'E');
		assertEquals("abcdE", this.entry.getText());
	}

	@Test
	void aLetterTypedWithControlIsAShortcutNotText() {
		for (final char letter : new char[] { 'z', 's', 'b', 'f', 'm', 'h', 'q' }) {
			assertFalse(type(keys(true, false, false, false), letter), "ctrl+" + letter);
		}
		type(keys(true, true, false, false), 'S');
		final KeySpecial ctrlRight = new KeySpecial();
		ctrlRight.setCtrlRight(true);
		type(ctrlRight, 'z');
		assertEquals("abc", this.entry.getText());
	}

	@Test
	void altGrTypesItsSymbols() {
		// X11: AltGr comes alone (VK_ALT_GRAPH), without Control.
		type(keys(false, false, false, true), '#');
		type(keys(false, true, false, true), '€');
		// Windows: AltGr comes with Control.
		type(keys(true, false, false, true), '@');
		type(keys(true, true, false, true), '[');
		assertEquals("abc#€@[", this.entry.getText());
	}

	@Test
	void controlWithTheLeftAltIsAShortcut() {
		// X11: a real Control+Alt chord; gale hands what AWT typed (the 1 of the key, the control code of T).
		assertFalse(type(keys(true, false, true, false), '1'));
		assertFalse(type(keys(true, false, true, false), '\u0014'));
		assertEquals("abc", this.entry.getText());
	}

	@Test
	void controlCharactersAreNotInserted() {
		// Escape, Tab, the control codes AWT types for Ctrl+T to Ctrl+Z, and the U+FFFF of a key that types
		// nothing (a dead key, AltGr on a key without third symbol).
		type(keys(false, false, false, false), '\u001b');
		type(keys(false, false, false, false), '\t');
		type(keys(true, false, false, false), '\u0014');
		type(keys(true, false, false, false), '\u001a');
		type(keys(false, false, false, false), '\uffff');
		type(keys(true, false, false, true), '\uffff');
		assertEquals("abc", this.entry.getText());
	}

	@Test
	void backspaceStillErasesWithControl() {
		type(keys(true, false, false, false), '\b');
		assertEquals("ab", this.entry.getText());
	}

	@Test
	void theShortcutsOfTheEntryAreCaught() {
		// ctrl+w/x/c/v/a reach the entry as letters now: caught as shortcuts, without any error, press and release.
		for (final char letter : new char[] { 'w', 'x', 'c', 'v', 'a' }) {
			assertTrue(WidgetInternals.onEventShortCut(this.entry, keys(true, false, false, false), letter, KeyKeyboard.CHARACTER, true),
					"ctrl+" + letter);
			assertTrue(WidgetInternals.onEventShortCut(this.entry, keys(true, false, false, false), letter, KeyKeyboard.CHARACTER, false),
					"release of ctrl+" + letter);
		}
		assertTrue(WidgetInternals.onEventShortCut(this.entry, keys(true, true, false, false), 'A', KeyKeyboard.CHARACTER, true));
		// Undo and redo are the field's too, though it has no undo: they never reach the Undo of a menu
		for (final char letter : new char[] { 'z', 'y' }) {
			assertTrue(WidgetInternals.onEventShortCut(this.entry, keys(true, false, false, false), letter, KeyKeyboard.CHARACTER, true),
					"ctrl+" + letter);
		}
		assertTrue(WidgetInternals.onEventShortCut(this.entry, keys(true, true, false, false), 'Z', KeyKeyboard.CHARACTER, true),
				"ctrl+shift+z");
		// A letter alone is no shortcut.
		assertFalse(WidgetInternals.onEventShortCut(this.entry, keys(false, false, false, false), 'c', KeyKeyboard.CHARACTER, true));
	}

	@Test
	void theShortcutsOfTheEntryDoNothingUntilTheClipboardWorks() {
		// To wire once gale's ClipBoard exists (a stub today): a cut must never erase a selection it did not copy.
		final KeySpecial ctrl = keys(true, false, false, false);
		WidgetInternals.onEventShortCut(this.entry, ctrl, 'a', KeyKeyboard.CHARACTER, true);
		WidgetInternals.onEventShortCut(this.entry, ctrl, 'x', KeyKeyboard.CHARACTER, true);
		WidgetInternals.onEventShortCut(this.entry, ctrl, 'w', KeyKeyboard.CHARACTER, true);
		assertEquals("abc", this.entry.getText(), "nothing cut nor cleaned");
		// Nothing selected by ctrl+a: a letter goes after the text.
		type(keys(false, false, false, false), 'd');
		assertEquals("abcd", this.entry.getText());
	}
}
