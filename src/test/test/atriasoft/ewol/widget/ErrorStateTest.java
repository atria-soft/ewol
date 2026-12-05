/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextField;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * A form marks the field the user must correct ({@code TextField.invalid}) and says why ({@code Label.error}): both
 * take the danger color of the theme.
 */
class ErrorStateTest {
	/** A field that tells the state its style is read with. */
	private static final class ProbeField extends TextField {
		int styleState() {
			return getStyleState(false);
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void anInvalidFieldTakesTheDangerFrameUntilItIsValidAgain() {
		final ProbeField field = new ProbeField();
		assertFalse(field.isInvalid());
		final Color normal = ThemeManager.style("TextField").color("border-color", field.styleState());
		field.invalid(true);
		assertTrue(field.isInvalid());
		assertTrue((field.styleState() & StyleState.INVALID) != 0);
		final Color invalid = ThemeManager.style("TextField").color("border-color", field.styleState());
		assertEquals(ThemeManager.color("danger", null), invalid);
		assertNotEquals(normal, invalid);
		field.setInvalid(false);
		assertEquals(0, field.styleState() & StyleState.INVALID);
	}

	@Test
	void anErrorMessageIsInTheDangerColor() {
		final Label error = Label.error("Give a name");
		assertEquals(Label.ERROR_STYLE, error.getStyleName());
		assertEquals("Give a name", error.getText());
		assertEquals(ThemeManager.color("dangerText", null), ThemeManager.style(Label.ERROR_STYLE).color("text-color", 0));
	}
}
