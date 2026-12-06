/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A text longer than its field scrolls to keep the caret in sight (the eye of a revealable password apart): a click
 * lands on the character drawn under the pointer, wherever the text scrolled.
 */
class TextFieldScrollTest {
	private static final String LONG = "abcdefghijklmnopqrstuvwxyz0123456789abcdefghijklmnopqrstuvwxyz0123456789";

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	private static HeadlessUi show(final TextField field) {
		return HeadlessUi.show(() -> Window.create("Scroll").size(400, 200)
				.content(Column.of(field, Button.create("Other")).gap(8).padding(8)));
	}

	/** A click of the left button at a point of the window. */
	private static void clickAt(final HeadlessUi ui, final Vector2f point) {
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.down);
		Ewol.getContext().onPointer(new KeySpecial(), KeyType.mouse, 1, point, KeyStatus.up);
		Ewol.getContext().resetIOEvent();
		ui.frame();
	}

	/** @return where the caret is: the place of a letter typed there (then taken away) */
	private static int caret(final HeadlessUi ui, final TextField field) {
		ui.type("#");
		final int at = field.getText().indexOf('#');
		ui.press("backspace");
		return at;
	}

	private static float middleY(final TextField field) {
		return field.getOrigin().y() + field.getSize().y() * 0.5f;
	}

	/**
	 * End scrolls the text to its end, a click at the right then lands at its end; Home scrolls back, a click at the
	 * left lands at its start.
	 * @param field the field, its text set
	 * @param right the right of the text in the field (window coordinates)
	 */
	private static void checkScroll(final HeadlessUi ui, final TextField field, final float right) {
		ui.click(field);
		ui.press("end");
		clickAt(ui, new Vector2f(right - 2, middleY(field)));
		assertEquals(LONG.length(), caret(ui, field), "the end of the text is drawn at the right of the field");
		ui.press("home");
		clickAt(ui, new Vector2f(field.getOrigin().x() + field.getSize().x() * 0.1f, middleY(field)));
		assertTrue(caret(ui, field) < 4, "the start of the text is drawn at the left again");
		assertEquals(LONG, field.getText());
	}

	@Test
	void aLongTextScrollsToKeepTheCaretInSight() {
		final TextField field = TextField.create().text(LONG).maxWidth(150);
		final HeadlessUi ui = show(field);
		assertTrue(field.getSize().x() <= 150, "the field is narrower than its text");
		checkScroll(ui, field, field.getOrigin().x() + field.getSize().x() - 8);
	}

	@Test
	void aLongPasswordStopsBeforeTheEye() {
		final TextField field = TextField.create().password(true).revealable(true).revealed(true).text(LONG).maxWidth(150);
		final HeadlessUi ui = show(field);
		final Icon eye = ui.find(Icon.class);
		checkScroll(ui, field, eye.getOrigin().x() - 4);
		field.setRevealed(false);
		ui.frame();
		checkScroll(ui, field, eye.getOrigin().x() - 4);
	}

	@Test
	void aFieldThatIsNoLongerAPasswordIsNoLongerRevealed() {
		final TextField field = TextField.create().password(true).revealable(true).revealed(true).text("abc");
		show(field);
		field.setPassword(false);
		assertFalse(field.isRevealed());
		field.setPassword(true);
		assertEquals("•••", field.getDisplayedText(), "made a password again, it starts hidden");
	}
}
