package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** The pixel shortcuts of a Box go through the property setters: an application value wins over the theme. */
class BoxFluentTest {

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
	void pixelShortcutsSetTheProperties() {
		final Color red = new Color(1.0f, 0.0f, 0.0f, 1.0f);
		final Color blue = new Color(0.0f, 0.0f, 1.0f, 1.0f);
		final Box box = new Box().background(red).border(2, blue).cornerRadius(7).padding(3);
		assertEquals(red, box.getBackground());
		assertEquals(blue, box.getBorderColor());
		assertEquals(new DimensionInsets(2), box.getBorderWidth());
		assertEquals(new DimensionBorderRadius(7), box.getCornerRadius());
		assertEquals(new DimensionInsets(3), box.getPadding());
	}

	@Test
	void insetsTakeOneTwoOrFourValues() {
		final Box box = new Box();
		box.padding(4, 8);
		assertEquals(new DimensionInsets(4, 8, 4, 8), box.getPadding());
		box.padding(1, 2, 3, 4);
		assertEquals(new DimensionInsets(1, 2, 3, 4), box.getPadding());
		box.margin(5);
		assertEquals(new DimensionInsets(5), box.getMargin());
		box.margin(1, 2);
		assertEquals(new DimensionInsets(1, 2, 1, 2), box.getMargin());
		box.margin(1, 2, 3, 4);
		assertEquals(new DimensionInsets(1, 2, 3, 4), box.getMargin());
	}

	@Test
	void anApplicationValueWinsOverTheThemeAndNullGivesItBack() {
		final Box box = new Box();
		final DimensionInsets themePadding = box.getPadding();
		final float other = themePadding.size().top() + 11;
		box.padding(other);
		assertEquals(new DimensionInsets(other), box.getPadding());
		ThemeManager.set(Theme.DARK);
		assertEquals(new DimensionInsets(other), box.getPadding(), "kept after a theme switch");
		box.setPadding(null);
		assertNotEquals(new DimensionInsets(other), box.getPadding());
	}
}
