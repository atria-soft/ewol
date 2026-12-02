package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The theme seen from the widgets: the choice of a style by class.
 */
class ThemeWidgetsTest {
	/** An application class named like a widget of ewol: it must not take that widget's style. */
	private static final class Select extends Box {}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@BeforeEach
	void setUp() {
		ThemeManager.set(Theme.LIGHT);
	}

	@AfterEach
	void tearDown() {
		ThemeManager.reset();
	}

	@Test
	void onlyTheClassesOfEwolNameTheirStyle() {
		// The application class "Select" takes the style of Box, not the one of ewol's Select.
		final Select mine = new Select();
		assertEquals(Color.NONE, mine.getPropertyColor());
		assertEquals(DimensionInsets.ZERO, mine.getPropertyPadding());
		// An application chooses a style by its name.
		mine.setPropertyStyle("Select");
		assertEquals(ThemeManager.style("Select").color("background", StyleState.NORMAL), mine.getPropertyColor());
	}
}
