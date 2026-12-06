/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Icon;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** A password: dots from the theme, no copy nor cut, paste works, the eye shows or hides the text. */
class TextFieldSecretTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		ETranslate.setLanguage(null);
	}

	private static HeadlessUi show(final TextField secret, final TextField other) {
		return HeadlessUi.show(() -> Window.create("Secret").size(400, 200)
				.content(Column.of(secret, other, Button.create("Other")).gap(8).padding(8)));
	}

	@Test
	void aPasswordShowsOneDotPerCharacter() {
		final TextField secret = TextField.create().password(true).text("abc def");
		show(secret, TextField.create());
		assertEquals("•••••••", secret.getDisplayedText(), "the dot of the theme");
		assertEquals("abc def", secret.getText());
		secret.setPassword(false);
		assertEquals("abc def", secret.getDisplayedText());
	}

	@Test
	void copyAndCutAreRefusedPasteWorks() {
		final TextField secret = TextField.create().password(true).revealable(true).text("hidden");
		final TextField other = TextField.create().text("clip");
		final HeadlessUi ui = show(secret, other);
		// the clipboard holds "clip"
		ui.click(other).press("ctrl+a").press("ctrl+c");
		ui.click(secret).press("ctrl+a").press("ctrl+c");
		ui.press("ctrl+x");
		assertEquals("hidden", secret.getText(), "a cut of a password does nothing");
		secret.setRevealed(true);
		ui.press("ctrl+a").press("ctrl+c").press("ctrl+x");
		assertEquals("hidden", secret.getText(), "nor when its text shows");
		ui.clear(other).press("ctrl+v");
		assertEquals("clip", other.getText(), "the clipboard still holds what was copied before");
		ui.click(secret).press("ctrl+a").press("ctrl+v");
		assertEquals("clip", secret.getText(), "a paste in a password works");
	}

	@Test
	void aDoubleClickSelectsTheWholePassword() {
		final TextField secret = TextField.create().password(true).text("two words");
		final HeadlessUi ui = show(secret, TextField.create());
		ui.doubleClick(secret);
		ui.type("x");
		assertEquals("x", secret.getText(), "the whole text was selected, no word of it");
	}

	@Test
	void theEyeShowsAndHidesTheText() {
		final List<String> changes = new ArrayList<>();
		final TextField secret = TextField.create().password(true).revealable(true).text("abc").onChange(changes::add);
		final HeadlessUi ui = show(secret, TextField.create());
		final Icon eye = ui.find(Icon.class);
		assertTrue(eye.isVisible());
		assertEquals("_T{ewol.textfield.show}", eye.getTooltip());
		ui.click(eye);
		assertTrue(secret.isRevealed());
		assertEquals("abc", secret.getDisplayedText());
		assertEquals("_T{ewol.textfield.hide}", eye.getTooltip());
		ui.click(eye);
		assertFalse(secret.isRevealed());
		assertEquals("•••", secret.getDisplayedText());
		assertTrue(changes.isEmpty(), "the eye changes no text");
		ui.checkLayout();
	}

	@Test
	void theEyeIsAPartOfARevealablePasswordOnly() {
		final TextField secret = TextField.create().revealable(true);
		final HeadlessUi ui = show(secret, TextField.create());
		assertTrue(ui.findAll(Icon.class).isEmpty(), "no eye on a field that is no password");
		secret.setPassword(true);
		ui.frame();
		assertEquals(1, ui.findAll(Icon.class).size());
		secret.setRevealable(false);
		ui.frame();
		assertTrue(ui.findAll(Icon.class).isEmpty());
	}

	@Test
	void theEyeMakesRoomForItself() {
		final TextField plain = TextField.create().password(true).text("abc");
		final TextField withEye = TextField.create().password(true).revealable(true).text("abc");
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Secret").size(400, 200)
				.content(Column.of(plain, withEye).gap(8).padding(8)));
		assertTrue(withEye.getMeasuredMinSize().x() > plain.getMeasuredMinSize().x(), "the eye adds its width");
		final Icon eye = ui.find(Icon.class);
		// the eye lies inside the field, at its right
		assertTrue(eye.getOrigin().x() > withEye.getOrigin().x() + withEye.getSize().x() / 2);
		assertTrue(eye.getOrigin().x() + eye.getSize().x() <= withEye.getOrigin().x() + withEye.getSize().x());
		assertTrue(eye.getOrigin().y() >= withEye.getOrigin().y());
		assertTrue(eye.getOrigin().y() + eye.getSize().y() <= withEye.getOrigin().y() + withEye.getSize().y());
	}

	@Test
	void theTooltipsAreTranslated() {
		assertEquals("Show the text", ETranslate.tr("ewol.textfield.show"));
		assertEquals("Hide the text", ETranslate.tr("ewol.textfield.hide"));
		ETranslate.setLanguage("FR");
		assertEquals("Afficher le texte", ETranslate.tr("ewol.textfield.show"));
		assertEquals("Masquer le texte", ETranslate.tr("ewol.textfield.hide"));
	}
}
