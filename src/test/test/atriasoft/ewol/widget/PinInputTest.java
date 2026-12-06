/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.PinInput;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The pin input: boxes of one character, typing, Backspace, arrows, paste, secret, events for the user only. */
class PinInputTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static HeadlessUi show(final PinInput pin) {
		return HeadlessUi.show(() -> Window.create("Pin").size(500, 200)
				.content(Column.of(Button.create("Before"), pin, Button.create("After"))));
	}

	@Test
	void typingFillsTheBoxesAndAdvances() {
		final List<String> changes = new ArrayList<>();
		final List<String> completes = new ArrayList<>();
		final PinInput pin = PinInput.create(4).onChange(changes::add).onComplete(completes::add);
		final HeadlessUi ui = show(pin);
		ui.click(pin);
		assertTrue(pin.isFocused());
		ui.type("12");
		assertEquals("12", pin.getValue());
		assertEquals(2, pin.getCurrentIndex());
		assertEquals("1", pin.getCellText(0));
		assertTrue(completes.isEmpty());
		ui.type("34");
		assertEquals("1234", pin.getValue());
		assertTrue(pin.isComplete());
		assertEquals(List.of("1234"), completes);
		assertEquals(List.of("1", "12", "123", "1234"), changes);
		ui.checkLayout();
	}

	@Test
	void digitsOnlyByDefaultAndAlphanumericOnRequest() {
		final PinInput pin = PinInput.create(4);
		final HeadlessUi ui = show(pin);
		pin.requestFocus();
		ui.frame();
		ui.type("a1b2");
		assertEquals("12", pin.getValue(), "letters are ignored");
		pin.clear();
		pin.setAlphanumeric(true);
		assertTrue(pin.isAlphanumeric());
		pin.setCurrentIndex(0);
		ui.type("a1-b");
		assertEquals("a1b", pin.getValue(), "a symbol is still ignored");
	}

	@Test
	void backspaceClearsThenGoesBack() {
		final List<String> changes = new ArrayList<>();
		final PinInput pin = PinInput.create(4).onChange(changes::add);
		final HeadlessUi ui = show(pin);
		pin.requestFocus();
		ui.frame();
		ui.type("123");
		assertEquals(3, pin.getCurrentIndex());
		ui.press("backspace");
		assertEquals("12", pin.getValue());
		assertEquals(2, pin.getCurrentIndex(), "back on the box it cleared");
		ui.press("backspace");
		assertEquals("1", pin.getValue());
		ui.press("backspace");
		ui.press("backspace");
		assertEquals("", pin.getValue());
		assertEquals(0, pin.getCurrentIndex());
	}

	@Test
	void arrowsMoveAndATypeReplacesTheBox() {
		final PinInput pin = PinInput.create(4);
		final HeadlessUi ui = show(pin);
		pin.requestFocus();
		ui.frame();
		ui.type("1234");
		ui.press("left");
		ui.press("left");
		assertEquals(1, pin.getCurrentIndex());
		ui.type("9");
		assertEquals("1934", pin.getValue());
		ui.press("home");
		assertEquals(0, pin.getCurrentIndex());
		ui.press("end");
		assertEquals(3, pin.getCurrentIndex());
		ui.press("right");
		assertEquals(3, pin.getCurrentIndex(), "no move past the last box");
	}

	@Test
	void secretShowsDotsButKeepsTheValue() {
		final PinInput pin = PinInput.create(4).secret(true);
		final HeadlessUi ui = show(pin);
		pin.requestFocus();
		ui.frame();
		ui.type("42");
		assertEquals("42", pin.getValue());
		assertEquals("•", pin.getCellText(0));
		assertEquals("", pin.getCellText(3));
		pin.setSecret(false);
		assertEquals("4", pin.getCellText(0));
	}

	@Test
	void theCodeNeverEmits() {
		final List<String> events = new ArrayList<>();
		final PinInput pin = PinInput.create(4).onChange(events::add).onComplete(events::add);
		show(pin);
		pin.setValue("1234");
		pin.value("12a").alphanumeric(false);
		pin.clear();
		pin.setValue("123456789");
		assertTrue(events.isEmpty(), "setters never emit");
		assertEquals("1234", pin.getValue(), "a value too long is cut");
	}

	@Test
	void oneTabStopForTheWholeCode() {
		final PinInput pin = PinInput.create(4);
		final Button before = Button.create("Before");
		final Button after = Button.create("After");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Pin").size(500, 200)
				.content(Column.of(before, pin, after)));
		before.requestFocus();
		ui.frame();
		ui.press("tab");
		assertSame(pin, ui.getFocusedWidget());
		ui.press("tab");
		assertSame(after, ui.getFocusedWidget());
		assertFalse(pin.isFocused());
	}

	/** Put a text on the clipboard the way a user does: copy it from a field. */
	private static void copyText(final HeadlessUi ui, final TextField source, final String text) {
		source.setText(text);
		source.requestFocus();
		ui.frame();
		source.selectAll();
		ui.press("ctrl+c");
	}

	@Test
	void pasteFillsAllTheBoxesFromTheFirst() {
		final List<String> completes = new ArrayList<>();
		final PinInput pin = PinInput.create(6).onComplete(completes::add);
		final TextField source = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Pin").size(500, 200)
				.content(Column.of(source, pin)));
		copyText(ui, source, "12 34-56");
		pin.requestFocus();
		ui.frame();
		ui.type("9");
		ui.press("ctrl+v");
		assertEquals("123456", pin.getValue());
		assertEquals(List.of("123456"), completes);
	}

	@Test
	void aShortPasteLeavesTheNextBoxCurrent() {
		final PinInput pin = PinInput.create(6);
		final TextField source = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Pin").size(500, 200)
				.content(Column.of(source, pin)));
		copyText(ui, source, "123");
		pin.requestFocus();
		ui.frame();
		ui.press("ctrl+v");
		assertEquals("123", pin.getValue());
		assertEquals(3, pin.getCurrentIndex());
	}

	@Test
	void aPasteWithNothingAcceptedLeavesTheBoxesAsTheyWere() {
		final List<String> changes = new ArrayList<>();
		final PinInput pin = PinInput.create(4).onChange(changes::add);
		final TextField source = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Pin").size(500, 200)
				.content(Column.of(source, pin)));
		copyText(ui, source, "abc");
		pin.requestFocus();
		ui.frame();
		ui.type("1");
		pin.setCurrentIndex(2);
		ui.type("3");
		assertEquals("1", pin.getCellText(0));
		assertEquals("", pin.getCellText(1));
		assertEquals("3", pin.getCellText(2));
		final int current = pin.getCurrentIndex();
		final int changed = changes.size();
		ui.press("ctrl+v");
		assertEquals("1", pin.getCellText(0));
		assertEquals("", pin.getCellText(1), "the gap is still a gap");
		assertEquals("3", pin.getCellText(2));
		assertEquals(current, pin.getCurrentIndex());
		assertEquals(changed, changes.size(), "nothing changed, nothing emitted");
	}
}
