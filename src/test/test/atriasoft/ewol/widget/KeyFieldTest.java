/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.KeyChord;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.KeyField;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.menu.ShortcutBadge;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * The key field: a click or Enter waits for a key, the next key or chord is the value, Escape cancels, Backspace
 * clears; no shortcut runs while it waits; the mouse when allowed; a validator refuses a key; CHANGE for the user only.
 */
class KeyFieldTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static HeadlessUi show(final KeyField field) {
		return HeadlessUi.show(() -> Window.create("Keys").size(400, 200)
				.content(Column.of(field, Button.create("Other"))));
	}

	private static List<String> badges(final HeadlessUi ui) {
		final List<String> out = new ArrayList<>();
		for (final ShortcutBadge badge : ui.findAll(ShortcutBadge.class)) {
			out.add(badge.getText());
		}
		return out;
	}

	private static boolean shows(final HeadlessUi ui, final String text) {
		return !ui.findAll(Label.class, label -> text.equals(label.getDisplayedText())).isEmpty();
	}

	/** A key of the keyboard as gale gives it, the modifiers it holds included. */
	private static void key(final HeadlessUi ui, final KeySpecial special, final KeyKeyboard type, final Character value,
			final KeyStatus status) {
		Ewol.getContext().onKeyboard(special, type, value, status);
		ui.frame();
	}

	@Test
	void aClickWaitsForAKeyAndTheChordIsTheValue() {
		final List<KeyChord> events = new ArrayList<>();
		final KeyField field = KeyField.create().value("w").onChange(events::add);
		final HeadlessUi ui = show(field);
		assertEquals(List.of("W"), badges(ui));
		ui.click(field);
		assertTrue(field.isCapturing());
		assertTrue(field.isFocused());
		assertTrue(shows(ui, "Press a key…"), "the prompt while it waits");
		ui.press("ctrl+shift+s");
		assertFalse(field.isCapturing());
		assertEquals("ctrl+shift+s", field.getValue().toString());
		assertEquals(List.of("Ctrl", "Shift", "S"), badges(ui));
		assertEquals(List.of(KeyChord.parse("ctrl+shift+s")), events);
		ui.checkLayout();
	}

	@Test
	void enterStartsTheCaptureAndEscapeCancelsIt() {
		final List<KeyChord> events = new ArrayList<>();
		final KeyField field = KeyField.create().value("F5").onChange(events::add);
		final HeadlessUi ui = show(field);
		field.requestFocus();
		ui.frame();
		ui.press("enter");
		assertTrue(field.isCapturing());
		ui.press("escape");
		assertFalse(field.isCapturing());
		assertEquals("F5", field.getValue().toString(), "Escape keeps the value");
		ui.press("enter");
		ui.press("F2");
		assertEquals("F2", field.getValue().toString());
		ui.press("enter");
		ui.press("tab");
		assertEquals("tab", field.getValue().toString(), "while it waits, Tab is a key to bind");
		assertTrue(field.isFocused());
		assertEquals(List.of(KeyChord.parse("F2"), KeyChord.parse("tab")), events);
	}

	@Test
	void backspaceClearsTheValueUnlessTheFieldKeepsOne() {
		final List<KeyChord> events = new ArrayList<>();
		final KeyField field = KeyField.create().value("space").onChange(events::add);
		final HeadlessUi ui = show(field);
		field.requestFocus();
		ui.frame();
		ui.press("backspace");
		assertNull(field.getValue());
		assertTrue(shows(ui, "None"));
		final List<KeyChord> expected = new ArrayList<>();
		expected.add(null);
		assertEquals(expected, events, "the user cleared it");
		field.setClearable(false);
		ui.press("enter");
		ui.press("backspace");
		assertEquals("backspace", field.getValue().toString(), "a field that keeps a value binds Backspace");
	}

	@Test
	void noShortcutRunsWhileTheFieldWaits() {
		final AtomicInteger saved = new AtomicInteger();
		final KeyField field = KeyField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Keys").size(400, 200)
				.content(Column.of(field, Button.create("Other"))).shortcut("ctrl+s", saved::incrementAndGet));
		ui.click(field);
		ui.press("ctrl+s");
		assertEquals(0, saved.get(), "the key went to the field");
		assertEquals("ctrl+s", field.getValue().toString());
		ui.press("ctrl+s");
		assertEquals(1, saved.get(), "once bound, the key is the window's shortcut again");
		ui.click(field);
		ui.press("F12");
		assertEquals("F12", field.getValue().toString(), "not even the inspector's key");
	}

	@Test
	void aModifierAloneIsBoundWhenReleased() {
		final KeyField field = KeyField.create();
		final HeadlessUi ui = show(field);
		ui.click(field);
		final KeySpecial shift = new KeySpecial();
		shift.setShiftLeft(true);
		key(ui, shift, KeyKeyboard.SHIFT_LEFT, null, KeyStatus.down);
		assertTrue(field.isCapturing(), "Shift may come with a key: it waits");
		key(ui, new KeySpecial(), KeyKeyboard.SHIFT_LEFT, null, KeyStatus.up);
		assertFalse(field.isCapturing());
		assertEquals("shift", field.getValue().toString());
		// a modifier then a key: the chord
		ui.click(field);
		final KeySpecial ctrl = new KeySpecial();
		ctrl.setCtrlLeft(true);
		key(ui, ctrl, KeyKeyboard.CTRL_LEFT, null, KeyStatus.down);
		key(ui, ctrl, KeyKeyboard.CHARACTER, 'e', KeyStatus.down);
		assertEquals("ctrl+e", field.getValue().toString());
		key(ui, new KeySpecial(), KeyKeyboard.CTRL_LEFT, null, KeyStatus.up);
		assertEquals("ctrl+e", field.getValue().toString(), "its release binds nothing more");
	}

	@Test
	void singleKeysDropTheModifiers() {
		final KeyField field = KeyField.create().allowModifiers(false);
		final HeadlessUi ui = show(field);
		ui.click(field);
		ui.press("ctrl+q");
		assertEquals("q", field.getValue().toString());
		ui.click(field);
		final KeySpecial ctrl = new KeySpecial();
		ctrl.setCtrlLeft(true);
		key(ui, ctrl, KeyKeyboard.CTRL_RIGHT, null, KeyStatus.down);
		assertEquals("ctrl", field.getValue().toString(), "a modifier is a key of its own, bound at once");
	}

	@Test
	void theMouseIsBoundWhenAllowed() {
		final KeyField field = KeyField.create().value("e");
		final HeadlessUi ui = show(field);
		ui.click(field);
		ui.click(field);
		assertTrue(field.isCapturing(), "a click is no key by default");
		assertEquals("e", field.getValue().toString());
		field.setAllowMouse(true);
		final Vector2f center = field.getOrigin().add(field.getSize().multiply(0.5f));
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 3, center, KeyStatus.down);
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 3, center, KeyStatus.up);
		Ewol.getContext().resetIOEvent();
		ui.frame();
		assertFalse(field.isCapturing());
		assertEquals("mouse-right", field.getValue().toString());
		assertEquals(List.of("Right click"), badges(ui));
		ui.click(field);
		ui.click(field);
		assertEquals("mouse-left", field.getValue().toString());
	}

	@Test
	void theValidatorRefusesAKeyBoundTwice() {
		final KeyField forward = KeyField.create().value("w");
		final KeyField back = KeyField.create().value("s");
		final List<KeyField> fields = List.of(forward, back);
		for (final KeyField field : fields) {
			field.validator(chord -> {
				for (final KeyField other : fields) {
					if (other != field && chord.equals(other.getValue())) {
						return "Already bound";
					}
				}
				return null;
			});
		}
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Keys").size(400, 200)
				.content(Column.of(forward, back)));
		ui.click(back);
		ui.press("w");
		assertTrue(back.isCapturing(), "refused: it waits on");
		assertTrue(shows(ui, "Already bound"));
		assertEquals("s", back.getValue().toString());
		ui.press("x");
		assertFalse(back.isCapturing());
		assertEquals("x", back.getValue().toString());
		assertFalse(shows(ui, "Already bound"));
	}

	@Test
	void leavingTheFieldCancelsTheCapture() {
		final KeyField field = KeyField.create().value("w");
		final HeadlessUi ui = show(field);
		ui.click(field);
		assertTrue(field.isCapturing());
		ui.click(ui.button("Other"));
		assertFalse(field.isCapturing());
		assertEquals("w", field.getValue().toString());
	}

	@Test
	void theSettersNeverEmitAndAWrongChordIsRefused() {
		final List<KeyChord> events = new ArrayList<>();
		final KeyField field = KeyField.create().onChange(events::add);
		field.setValue("ctrl+s");
		field.setValue((KeyChord) null);
		field.value(KeyChord.parse("F5"));
		assertEquals("F5", field.getValue().toString());
		assertTrue(events.isEmpty());
		assertThrows(IllegalArgumentException.class, () -> field.setValue("ctrl+ss"));
	}

	@Test
	void theTextsFollowTheLanguage() {
		final KeyField field = KeyField.create();
		final KeyField mouse = KeyField.create().value("mouse-left");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Keys").size(400, 200)
				.content(Column.of(field, mouse)));
		assertTrue(shows(ui, "None"));
		assertEquals(List.of("Left click"), badges(ui));
		ETranslate.setLanguage("FR");
		ui.frame();
		assertTrue(shows(ui, "Aucune"));
		assertEquals(List.of("Clic gauche"), badges(ui));
		ui.click(field);
		assertTrue(shows(ui, "Appuyez sur une touche…"));
		field.setPrompt("_T{ewol.common.cancel}");
		ui.frame();
		assertNotNull(ui.find(Label.class, label -> "Annuler".equals(label.getDisplayedText())));
		ui.press("escape");
	}

	@Test
	void theNamesOfSomeKeysAreTranslated() {
		final KeyField page = KeyField.create().value("pageup");
		final KeyField menu = KeyField.create().value("contextmenu");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Keys").size(400, 200)
				.content(Column.of(page, menu)));
		assertEquals(List.of("Page Up", "Menu"), badges(ui));
		ETranslate.setLanguage("FR");
		ui.frame();
		assertEquals(List.of("Page préc.", "Menu"), badges(ui));
		page.setValue("ctrl+caplock");
		menu.setValue("numlock");
		ui.frame();
		assertEquals(List.of("Ctrl", "Verr. maj.", "Verr. num."), badges(ui));
	}

	/** A window that sees every key offered to it, as a game sees its controls. */
	private static final class SpyWindow extends Window {
		final List<String> seen = new ArrayList<>();

		@Override
		protected boolean onEventShortCut(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove,
				final boolean isDown) {
			this.seen.add((isDown ? "down:" : "up:") + unicodeValue);
			return super.onEventShortCut(special, unicodeValue, kbMove, isDown);
		}
	}

	@Test
	void theReleaseOfAKeyHeldBeforeTheCaptureReachesTheWindow() {
		final KeyField field = KeyField.create().value("e");
		final SpyWindow window = new SpyWindow();
		window.setTitle("Spy");
		window.size(400, 200);
		window.setContent(Column.of(field, Button.create("Other")));
		final HeadlessUi ui = HeadlessUi.show(window);
		field.requestFocus();
		ui.frame();
		key(ui, new KeySpecial(), KeyKeyboard.CHARACTER, 'w', KeyStatus.down);
		assertEquals(List.of("down:w"), window.seen, "w walks");
		field.startCapture();
		ui.frame();
		assertTrue(field.isCapturing());
		key(ui, new KeySpecial(), KeyKeyboard.CHARACTER, 'w', KeyStatus.downRepeat);
		key(ui, new KeySpecial(), KeyKeyboard.CHARACTER, 'w', KeyStatus.up);
		assertEquals(List.of("down:w", "up:w"), window.seen, "the window lets w go");
		assertTrue(field.isCapturing(), "a release binds nothing");
		// a key pressed while it waits: its press and its release are the field's
		final KeySpecial shift = new KeySpecial();
		shift.setShiftLeft(true);
		key(ui, shift, KeyKeyboard.SHIFT_LEFT, null, KeyStatus.down);
		key(ui, new KeySpecial(), KeyKeyboard.SHIFT_LEFT, null, KeyStatus.up);
		assertEquals("shift", field.getValue().toString());
		assertEquals(List.of("down:w", "up:w"), window.seen);
	}

	@Test
	void aBlankKeyIsNoBinding() {
		final KeyField field = KeyField.create().value("e");
		final HeadlessUi ui = show(field);
		ui.click(field);
		key(ui, new KeySpecial(), KeyKeyboard.CHARACTER, '　', KeyStatus.down);
		key(ui, new KeySpecial(), KeyKeyboard.CHARACTER, '　', KeyStatus.up);
		assertTrue(field.isCapturing(), "an ideographic space binds nothing: the field waits on");
		assertEquals("e", field.getValue().toString());
		ui.press("escape");
		assertEquals(List.of("E"), badges(ui));
	}

	@Test
	void disablingOrHidingTheFieldCancelsTheCapture() {
		final KeyField field = KeyField.create().value("w");
		final HeadlessUi ui = show(field);
		ui.click(field);
		field.setDisabled(true);
		ui.frame();
		assertFalse(field.isCapturing(), "disabled");
		field.setDisabled(false);
		ui.frame();
		ui.click(field);
		assertTrue(field.isFocused(), "focused again");
		assertTrue(field.isCapturing());
		field.setVisible(false);
		ui.frame();
		assertFalse(field.isCapturing(), "hidden");
		field.setVisible(true);
		ui.frame();
		ui.click(field);
		assertTrue(field.isCapturing());
		// a widget around it hidden: the next key finds it waiting no more, and goes the usual way
		final Column column = (Column) ui.find(Column.class);
		column.setVisible(false);
		ui.press("x");
		assertFalse(field.isCapturing());
		assertEquals("w", field.getValue().toString());
		// a hidden field takes no focus: it does not wait
		column.setVisible(true);
		field.setVisible(false);
		ui.frame();
		field.startCapture();
		assertFalse(field.isCapturing(), "no focus, no capture");
	}

	@Test
	void aClickSpoilsAModifierHeldAlone() {
		final KeyField field = KeyField.create().value("e");
		final HeadlessUi ui = show(field);
		ui.click(field);
		final KeySpecial ctrl = new KeySpecial();
		ctrl.setCtrlLeft(true);
		key(ui, ctrl, KeyKeyboard.CTRL_LEFT, null, KeyStatus.down);
		final Vector2f center = field.getOrigin().add(field.getSize().multiply(0.5f));
		Ewol.getContext().onPointer(ctrl, KeyType.mouse, 1, center, KeyStatus.down);
		Ewol.getContext().onPointer(ctrl, KeyType.mouse, 1, center, KeyStatus.up);
		Ewol.getContext().resetIOEvent();
		ui.frame();
		key(ui, new KeySpecial(), KeyKeyboard.CTRL_LEFT, null, KeyStatus.up);
		assertTrue(field.isCapturing(), "Ctrl, a click, Ctrl let go: no \"ctrl\"");
		assertEquals("e", field.getValue().toString());
	}
}
