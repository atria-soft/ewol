package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextArea;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.gale.context.ClipBoard;
import org.atriasoft.gale.context.ClipboardList;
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
	void aCutWithNothingSelectedCutsNothing() {
		final KeySpecial ctrl = keys(true, false, false, false);
		WidgetInternals.onEventShortCut(this.entry, ctrl, 'x', KeyKeyboard.CHARACTER, true);
		WidgetInternals.onEventShortCut(this.entry, ctrl, 'w', KeyKeyboard.CHARACTER, true);
		assertEquals("abc", this.entry.getText(), "nothing cut nor cleaned");
		// Nothing selected: a letter goes after the text.
		type(keys(false, false, false, false), 'd');
		assertEquals("abcd", this.entry.getText());
	}

	@Test
	void ctrlASelectsTheWholeTextThatALetterReplaces() {
		final KeySpecial ctrl = keys(true, false, false, false);
		assertTrue(WidgetInternals.onEventShortCut(this.entry, ctrl, 'a', KeyKeyboard.CHARACTER, true));
		type(keys(false, false, false, false), 'd');
		assertEquals("d", this.entry.getText());
	}

	@Test
	void copyCutAndPasteGoThroughTheClipboardOfTheInputs() {
		final List<String> changes = new ArrayList<>();
		this.entry.onChange(changes::add);
		final KeySpecial ctrl = keys(true, false, false, false);
		this.entry.select(0, 2);
		WidgetInternals.onEventShortCut(this.entry, ctrl, 'c', KeyKeyboard.CHARACTER, true);
		assertEquals("abc", this.entry.getText(), "a copy changes nothing");
		WidgetInternals.onEventShortCut(this.entry, ctrl, 'x', KeyKeyboard.CHARACTER, true);
		assertEquals("c", this.entry.getText());
		WidgetInternals.onEventShortCut(this.entry, ctrl, 'v', KeyKeyboard.CHARACTER, true);
		WidgetInternals.onEventShortCut(this.entry, ctrl, 'v', KeyKeyboard.CHARACTER, true);
		assertEquals("ababc", this.entry.getText());
		assertEquals(List.of("c", "abc", "ababc"), changes);
		// a paste over the max length is refused whole
		this.entry.maxLength(6);
		WidgetInternals.onEventShortCut(this.entry, ctrl, 'v', KeyKeyboard.CHARACTER, true);
		assertEquals("ababc", this.entry.getText());
	}

	@Test
	void theMiddleClickInsertsTheWholeSelectionAtTheCursorAndKeepsTheSelectedText() {
		final List<String> changes = new ArrayList<>();
		this.entry.setText("abcdef");
		this.entry.onChange(changes::add);
		ClipBoard.set(ClipboardList.CLIPBOARD_SELECTION, "XYZ\nW");
		this.entry.select(1, 1);
		WidgetInternals.onEventClipboard(this.entry, ClipboardList.CLIPBOARD_SELECTION);
		assertEquals("aXYZ Wbcdef", this.entry.getText(), "the whole text, on one line, at the cursor");
		assertEquals(List.of("aXYZ Wbcdef"), changes);
		// the cursor is after the text: the next letter goes there, and nothing throws
		type(keys(false, false, false, false), '!');
		assertEquals("aXYZ W!bcdef", this.entry.getText());
	}

	@Test
	void theMiddleClickDoesNotDeleteTheSelection() {
		this.entry.setText("abcdef");
		ClipBoard.set(ClipboardList.CLIPBOARD_SELECTION, "--");
		this.entry.select(3, 6);
		WidgetInternals.onEventClipboard(this.entry, ClipboardList.CLIPBOARD_SELECTION);
		assertEquals(8, this.entry.getText().length());
		assertTrue(this.entry.getText().contains("abc") && this.entry.getText().contains("def"), "the selected text is still there");
	}

	@Test
	void aClipboardWithoutTextChangesNothing() {
		final List<String> changes = new ArrayList<>();
		this.entry.onChange(changes::add);
		// a buffer nobody set: gale gives null (the system may hold no text either)
		assertNull(ClipBoard.get(ClipboardList.CLIPBOARD_5));
		this.entry.select(0, 2);
		WidgetInternals.onEventClipboard(this.entry, ClipboardList.CLIPBOARD_5);
		assertEquals("abc", this.entry.getText(), "no exception, the text and the selection stay");
		assertEquals(List.of(), changes);
		ClipBoard.set(ClipboardList.CLIPBOARD_5, "");
		WidgetInternals.onEventClipboard(this.entry, ClipboardList.CLIPBOARD_5);
		assertEquals("abc", this.entry.getText());
		assertEquals(List.of(), changes);
	}

	@Test
	void theMiddleClickHonoursTheMaxLengthTheRegexAndAPassword() {
		ClipBoard.set(ClipboardList.CLIPBOARD_SELECTION, "123");
		this.entry.maxLength(4);
		WidgetInternals.onEventClipboard(this.entry, ClipboardList.CLIPBOARD_SELECTION);
		assertEquals("abc", this.entry.getText(), "refused whole over the max length");
		this.entry.maxLength(100);
		this.entry.regex("[a-z]*");
		WidgetInternals.onEventClipboard(this.entry, ClipboardList.CLIPBOARD_SELECTION);
		assertEquals("abc", this.entry.getText(), "refused whole by the regex");
		final TextField secret = new TextField();
		secret.password(true);
		secret.setText("ab");
		WidgetInternals.onEventClipboard(secret, ClipboardList.CLIPBOARD_SELECTION);
		assertEquals("ab123", secret.getText(), "a password takes a paste as a normal one does");
	}

	@Test
	void aPasteOfSeveralLinesMakesOneLine() {
		final TextArea area = TextArea.create().text("one\ntwo");
		area.selectAll();
		WidgetInternals.onEventShortCut(area, keys(true, false, false, false), 'c', KeyKeyboard.CHARACTER, true);
		this.entry.setText("");
		WidgetInternals.onEventShortCut(this.entry, keys(true, false, false, false), 'v', KeyKeyboard.CHARACTER, true);
		assertEquals("one two", this.entry.getText());
	}

	@Test
	void backspaceAndDeleteRemoveAPartialSelectionAlone() {
		this.entry.setText("abcdef");
		this.entry.select(1, 3);
		type(keys(false, false, false, false), (char) 0x08);
		assertEquals("adef", this.entry.getText(), "backspace deletes the selection, not one more letter");
		this.entry.select(1, 3);
		type(keys(false, false, false, false), (char) 0x7F);
		assertEquals("af", this.entry.getText(), "delete deletes the selection, not one more letter");
	}

	@Test
	void onlyAnEditThatChangesTheTextIsAChange() {
		final List<String> changes = new ArrayList<>();
		this.entry.setText("");
		this.entry.onChange(changes::add);
		type(keys(false, false, false, false), (char) 0x08);
		type(keys(false, false, false, false), (char) 0x7F);
		assertEquals(List.of(), changes, "backspace and delete in an empty field change nothing");
		this.entry.maxLength(2);
		type(keys(false, false, false, false), 'a');
		type(keys(false, false, false, false), 'b');
		type(keys(false, false, false, false), 'c');
		assertEquals("ab", this.entry.getText());
		assertEquals(List.of("a", "ab"), changes, "a letter past the maximum length is no change");
		this.entry.maxLength(10).regex("[a-z]*");
		type(keys(false, false, false, false), '7');
		assertEquals("ab", this.entry.getText());
		assertEquals(List.of("a", "ab"), changes, "a letter the regex refuses is no change");
		type(keys(false, false, false, false), 'z');
		assertEquals(List.of("a", "ab", "abz"), changes);
	}
}
