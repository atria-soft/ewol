/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/**
 * A pop-up takes the keyboard from the field under it, except the suggestion list of a field, which leaves it to
 * its owner.
 */
class PopupOwnerFocusTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@Test
	void aPlainPopupTakesTheKeyboardFromTheFieldUnderIt() {
		final TextField field = TextField.create();
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("PopupFocus").size(500, 400).content(Column.of(field)));
		field.requestFocus();
		ui.frame();
		ui.type("ab");
		assertEquals("ab", field.getText());
		final Popup popup = Popup.create().content(new Label("modal"));
		popup.show();
		ui.frame();
		assertNotSame(field, ui.getFocusedWidget(), "the field under a modal pop-up does not keep the keyboard");
		ui.type("c");
		assertEquals("ab", field.getText(), "the typed character does not reach the hidden field");
		ui.press("escape");
		assertFalse(popup.isShowing(), "Escape goes to the pop-up");
		assertTrue(ui.getWindow().getPopupCount() == 0);
	}
}
