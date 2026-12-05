/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.ListView;
import org.atriasoft.ewol.widget.NumberField;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A shortcut of the window does not run on a key the focused widget uses to edit a text (a letter, Delete, Backspace,
 * the arrows, Enter of a field that submits); a key held with Control, Alt or Meta and a function key always do.
 */
class TextShortcutTest {
	private final AtomicInteger delete = new AtomicInteger();
	private final AtomicInteger letter = new AtomicInteger();
	private final AtomicInteger save = new AtomicInteger();
	private final AtomicInteger enter = new AtomicInteger();
	private final AtomicInteger left = new AtomicInteger();
	private final AtomicInteger alt = new AtomicInteger();
	private final AtomicInteger ctrlDelete = new AtomicInteger();
	private final AtomicInteger refresh = new AtomicInteger();
	private final AtomicInteger own = new AtomicInteger();
	private final TextField field = TextField.create();
	private final TextField submitting = TextField.create().onSubmit(text -> {});
	private final NumberField number = NumberField.create();
	private final ListView<String> list = ListView.create("Alice", "Bob");

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	private HeadlessUi show() {
		return HeadlessUi.show(() -> Window.create("Keys").size(400, 300)
				.content(Column.of(this.field, this.submitting, this.number, this.list))
				.shortcut("delete", this.delete::incrementAndGet)
				.shortcut("x", this.letter::incrementAndGet)
				.shortcut("ctrl+s", this.save::incrementAndGet)
				.shortcut("enter", this.enter::incrementAndGet)
				.shortcut("left", this.left::incrementAndGet)
				.shortcut("alt+x", this.alt::incrementAndGet)
				.shortcut("ctrl+delete", this.ctrlDelete::incrementAndGet)
				.shortcut("F5", this.refresh::incrementAndGet));
	}

	@Test
	void deleteAndALetterEditTheFieldAndRunNoShortcut() {
		final HeadlessUi ui = show();
		ui.click(this.field).type("abx");
		ui.press("delete").press("backspace").press("left").press("x");
		assertEquals(0, this.delete.get());
		assertEquals(0, this.letter.get());
		assertEquals(0, this.left.get());
		assertEquals("axb", this.field.getText());
	}

	@Test
	void controlAltMetaAndFunctionKeysStayShortcutsInAField() {
		final HeadlessUi ui = show();
		ui.click(this.field);
		ui.press("ctrl+s").press("alt+x").press("F5").press("ctrl+delete");
		assertEquals(1, this.save.get());
		assertEquals(1, this.alt.get());
		assertEquals(1, this.refresh.get());
		assertEquals(1, this.ctrlDelete.get());
	}

	@Test
	void theSameShortcutsRunWhenTheListHasTheFocus() {
		final HeadlessUi ui = show();
		ui.click(this.list);
		ui.press("delete").press("x").press("left");
		assertEquals(1, this.delete.get());
		assertEquals(1, this.letter.get());
		assertEquals(1, this.left.get());
	}

	@Test
	void enterIsTextOnlyForAFieldThatSubmits() {
		final HeadlessUi ui = show();
		ui.click(this.field).press("enter");
		assertEquals(1, this.enter.get());
		ui.click(this.submitting).press("enter");
		assertEquals(1, this.enter.get());
	}

	@Test
	void theEntryOfANumberFieldEditsToo() {
		final HeadlessUi ui = show();
		ui.click(this.number).press("delete").press("x");
		assertEquals(0, this.delete.get());
		assertEquals(0, this.letter.get());
	}

	@Test
	void theArrowsOfANumberFieldStepItAndRunNoShortcutOfTheWindow() {
		final AtomicInteger up = new AtomicInteger();
		final AtomicInteger down = new AtomicInteger();
		final AtomicInteger pageUp = new AtomicInteger();
		final NumberField steps = NumberField.create().range(0, 100).value(10);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Steps").size(400, 300)
				.content(Column.of(steps))
				.shortcut("up", up::incrementAndGet)
				.shortcut("down", down::incrementAndGet)
				.shortcut("pageup", pageUp::incrementAndGet));
		steps.requestFocus();
		ui.press("up");
		assertEquals(11.0, steps.getValue(), "Up is a step of the field");
		ui.press("down").press("down").press("pageup");
		assertEquals(19.0, steps.getValue(), "Down and Page Up too");
		assertEquals(0, up.get());
		assertEquals(0, down.get());
		assertEquals(0, pageUp.get());
	}

	@Test
	void theFocusedWidgetKeepsItsOwnShortcutOnAnEditKey() {
		final HeadlessUi ui = show();
		this.field.shortcut("delete", this.own::incrementAndGet);
		ui.click(this.field).press("delete");
		assertEquals(1, this.own.get());
		assertEquals(0, this.delete.get());
	}

	/** A window that sees every key offered to it. */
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
	void theReleaseOfATextKeyStillReachesTheWindow() {
		final SpyWindow window = new SpyWindow();
		window.setTitle("Spy");
		window.size(400, 300);
		window.setContent(Column.of(this.field));
		final HeadlessUi ui = HeadlessUi.show(window);
		ui.click(this.field).type("a");
		assertEquals(List.of("up:a"), window.seen, "the press is the field's, the release is offered to the window");
		assertEquals("a", this.field.getText());
	}
}
