package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.RadioButton;
import org.atriasoft.ewol.widget.Spacer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/** The templates of the theme: the Panel card, and the Label styles with their own font. */
class ThemeTemplatesTest {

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

	private static Vector2f minSize(final Label label) {
		label.calculateMinMaxSize();
		return label.getCalculateMinSize();
	}

	@Test
	void thePanelIsACardOfTheTheme() {
		final Spacer content = new Spacer();
		final Box panel = Box.panel(content);
		assertEquals("Panel", panel.getPropertyStyle());
		assertEquals(ThemeManager.color("surface", null), panel.getPropertyColor());
		assertEquals(ThemeManager.color("border", null), panel.getPropertyBorderColor());
		assertEquals(new DimensionInsets(1), panel.getPropertyBorderWidth());
		assertEquals(new DimensionInsets(16), panel.getPropertyPadding());
		assertTrue(panel.getPropertyBorderRadius().getPixel().topLeft() > 0.0f);
		assertSame(content, panel.getSubWidget());
		// The dark theme brings its own surface to the same style.
		ThemeManager.set(Theme.DARK);
		assertEquals(ThemeManager.color("surface", null), panel.getPropertyColor());
		// A value set on the panel wins.
		panel.padding(4);
		assertEquals(new DimensionInsets(4), panel.getPropertyPadding());
	}

	@Test
	void aTitleIsLargerThanAHeadingWhichIsLargerThanTheText() {
		final Vector2f text = minSize(new Label("Hello"));
		final Vector2f heading = minSize(Label.heading("Hello"));
		final Vector2f title = minSize(Label.title("Hello"));
		assertTrue(heading.y() > text.y(), "heading " + heading + " text " + text);
		assertTrue(title.y() > heading.y(), "title " + title + " heading " + heading);
		assertTrue(title.x() > heading.x() && heading.x() > text.x());
		assertEquals("Label.muted", Label.muted("x").getPropertyStyle());
	}

	@Test
	void aFontSizeSetOnTheLabelWinsOverTheStyle() {
		final Vector2f plain12 = minSize(new Label("Hello").fontSize(12));
		final Label title = Label.title("Hello");
		title.setPropertyFontSize(12);
		assertEquals(plain12.y(), minSize(title).y(), 0.01f);
		// Back to the theme's: larger again.
		title.setPropertyFontSize(0);
		assertTrue(minSize(title).y() > plain12.y());
	}

	@Test
	void theMinSizeFollowsAThemeSwitch() throws Exception {
		final Label title = Label.title("Hello");
		final float before = minSize(title).y();
		ThemeManager.set(Theme.parse("""
				{ "name": "huge", "extends": "light",
				  "styles": { "Label.title": { "font-size": 40 } } }
				"""));
		assertEquals(40, Math.round(title.getStyle().number("font-size", StyleState.NORMAL, 0.0f)));
		final float huge = minSize(title).y();
		assertTrue(huge > before, "huge " + huge + " before " + before);
		ThemeManager.set(Theme.LIGHT);
		assertEquals(before, minSize(title).y(), 0.01f);
	}

	@Test
	void aLabelWithoutStyleKeepsTheSystemFont() {
		final Label label = new Label("Hello");
		final Vector2f first = minSize(label);
		ThemeManager.set(Theme.DARK);
		assertEquals(first, minSize(label));
	}

	@Test
	void theSpaceBetweenATickAndItsLabelComesFromTheTheme() throws Exception {
		final CheckBox check = new CheckBox("Option");
		final RadioButton radio = new RadioButton("Choice");
		check.calculateMinMaxSize();
		radio.calculateMinMaxSize();
		final float checkWidth = check.getCalculateMinSize().x();
		final float radioWidth = radio.getCalculateMinSize().x();
		ThemeManager.set(Theme.parse("""
				{ "name": "airy", "extends": "light",
				  "metrics": { "label-gap": 20 } }
				"""));
		check.calculateMinMaxSize();
		radio.calculateMinMaxSize();
		assertEquals(checkWidth + 12, check.getCalculateMinSize().x(), 0.01f);
		assertEquals(radioWidth + 12, radio.getCalculateMinSize().x(), 0.01f);
	}
}
