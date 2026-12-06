package test.atriasoft.ewol.theme;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.ewol.theme.Contrast;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.theme.Theme;
import org.atriasoft.ewol.theme.ThemeKeys;
import org.junit.jupiter.api.Test;

/**
 * The theme model alone: files, palette, references, variants and states (no widget, no GL).
 */
class ThemeTest {

	private static Color hex(final String value) throws Exception {
		return Color.valueOf(value);
	}

	@Test
	void builtinLightLoads() throws Exception {
		final Theme light = Theme.builtin(Theme.LIGHT);
		assertEquals("light", light.getName());
		assertEquals(hex("#2563EB"), light.color("primary"));
		assertEquals(6.0f, light.metric("radius", -1));
		assertTrue(light.hasStyle("Button"));
		assertTrue(light.hasStyle("Button.primary"));
	}

	@Test
	void builtinDarkExtendsLightWithItsOwnPalette() throws Exception {
		final Theme light = Theme.builtin(Theme.LIGHT);
		final Theme dark = Theme.builtin(Theme.DARK);
		assertEquals("dark", dark.getName());
		assertEquals(light.styleNames(), dark.styleNames());
		assertNotEquals(light.color("background"), dark.color("background"));
		// The styles follow the palette of their theme.
		assertEquals(dark.color("surface"), dark.style("Button").color("background", StyleState.NORMAL));
		assertEquals(light.color("surface"), light.style("Button").color("background", StyleState.NORMAL));
	}

	@Test
	void everyBuiltinStyleCompiles() {
		for (final String themeName : new String[] { Theme.LIGHT, Theme.DARK }) {
			final Theme theme = Theme.builtin(themeName);
			for (final String name : theme.styleNames()) {
				assertNotNull(theme.style(name), themeName + " " + name);
			}
			for (final String token : theme.paletteNames()) {
				assertNotNull(theme.color(token), themeName + " palette " + token);
			}
		}
	}

	/**
	 * The text of both built-in themes reaches WCAG AA (4.5:1) on the surfaces it is written on, a
	 * control's frame 3:1 (non-text contrast), and a raised surface casts a shadow.
	 */
	@Test
	void builtinThemesKeepTheirTextReadable() {
		final String[][] textOn = { { "text", "background" }, { "text", "surface" }, { "text", "surfaceRaised" },
				{ "text", "surfaceVariant" }, { "textMuted", "surface" }, { "textMuted", "surfaceRaised" },
				{ "primaryText", "surface" }, { "dangerText", "background" }, { "dangerText", "surface" },
				{ "onPrimary", "primary" }, { "onDanger", "danger" },
				{ "onSuccess", "success" }, { "onWarning", "warning" }, { "onInfo", "info" },
				{ "onTooltip", "tooltip" } };
		for (final String themeName : new String[] { Theme.LIGHT, Theme.DARK }) {
			final Theme theme = Theme.builtin(themeName);
			for (final String[] pair : textOn) {
				final float ratio = Contrast.ratio(theme.color(pair[0]), theme.color(pair[1]));
				assertTrue(ratio >= Contrast.AA, themeName + " " + pair[0] + " on " + pair[1] + ": " + ratio);
			}
			assertTrue(Contrast.ratio(theme.color("borderStrong"), theme.color("surface")) >= 3.0f,
					themeName + " borderStrong on surface");
			final Style frame = theme.style("SelectPopup.frame");
			assertTrue(frame.color("shadow-color", StyleState.NORMAL).a() > 0.0f, themeName + " popup shadow");
			assertTrue(frame.number("shadow-blur", StyleState.NORMAL, 0.0f) > 0.0f, themeName + " popup blur");
		}
	}

	@Test
	void themeFileExtendsAndOverridesThePalette() throws Exception {
		final Theme theme = Theme.parse("""
				{
					"name": "violet",
					"extends": "light",
					"palette": { "primary": "#7C3AED" },
					"metrics": { "radius": 10 },
					"styles": { "Button": { "padding": [2, 3, 4, 5] } }
				}
				""");
		assertEquals("violet", theme.getName());
		final Style primary = theme.style("Button.primary");
		assertEquals(hex("#7C3AED"), primary.color("background", StyleState.NORMAL));
		// A style merged property by property: the padding changed, the rest stays.
		assertEquals(new Insets(2, 3, 4, 5), primary.insets("padding", StyleState.NORMAL, null));
		assertEquals(10.0f, primary.radius("border-radius", StyleState.NORMAL, null).topLeft());
		assertEquals(theme.color("onPrimary"), primary.color("text-color", StyleState.NORMAL));
	}

	@Test
	void everyStockPaletteColorHasItsRole() {
		// the reference (THEME_KEYS.md, "Palette") is generated from ThemeKeys.paletteRoles(): it can not drift
		assertEquals(ThemeKeys.paletteRoles().keySet(), Theme.builtin(Theme.LIGHT).paletteNames());
		assertEquals(ThemeKeys.paletteRoles().keySet(), Theme.builtin(Theme.DARK).paletteNames());
	}

	@Test
	void aSameNamedStyleMergesKeyByKeyAndStateByState() throws Exception {
		final Theme light = Theme.builtin(Theme.LIGHT);
		final Theme theme = Theme.parse("""
				{
					"extends": "light",
					"styles": { "Button": { "text-color": "#112233", "states": { "hover": { "background": "#445566" } } } }
				}
				""");
		final Style button = theme.style("Button");
		final Style stock = light.style("Button");
		assertEquals(hex("#112233"), button.color("text-color", StyleState.NORMAL));
		// the keys it does not name stay, in the base and in each state
		assertEquals(stock.color("background", StyleState.NORMAL), button.color("background", StyleState.NORMAL));
		assertEquals(hex("#445566"), button.color("background", StyleState.HOVER));
		assertEquals(stock.color("border-color", StyleState.HOVER), button.color("border-color", StyleState.HOVER));
		assertEquals(stock.color("background", StyleState.PRESSED), button.color("background", StyleState.PRESSED));
	}

	@Test
	void variantInheritsItsBaseStyle() {
		final Theme light = Theme.builtin(Theme.LIGHT);
		final Style button = light.style("Button");
		final Style flat = light.style("Button.flat");
		assertEquals(button.insets("padding", StyleState.NORMAL, null), flat.insets("padding", StyleState.NORMAL, null));
		assertEquals(Color.NONE, flat.color("background", StyleState.NORMAL));
		// A variant nobody defined takes its parent.
		final Style unknown = light.style("Button.nobody");
		assertEquals(button.color("background", StyleState.NORMAL), unknown.color("background", StyleState.NORMAL));
		// A name with no definition at all gives an empty style.
		assertNull(light.style("Nothing").get("background", StyleState.NORMAL));
	}

	@Test
	void statesFollowThePriorityAndFallBackOnTheBase() {
		final Theme light = Theme.builtin(Theme.LIGHT);
		final Style button = light.style("Button");
		final Color base = button.color("background", StyleState.NORMAL);
		final Color hover = button.color("background", StyleState.HOVER);
		assertNotEquals(base, hover);
		// Hover and focus at once: the background of hover, the outline of focus.
		final int both = StyleState.HOVER | StyleState.FOCUSED;
		assertEquals(hover, button.color("background", both));
		assertEquals(light.color("focus"), button.color("outline-color", both));
		// Disabled wins over hover.
		assertEquals(light.color("disabled"),
				button.color("background", StyleState.HOVER | StyleState.DISABLED));
		// A state that does not set a property takes the base.
		assertEquals(button.color("text-color", StyleState.NORMAL),
				button.color("text-color", StyleState.HOVER));
	}

	@Test
	void baseReferenceFollowsTheVariant() {
		final Theme light = Theme.builtin(Theme.LIGHT);
		final Color primary = light.color("primary");
		final Color hover = light.style("Button.primary").color("background", StyleState.HOVER);
		assertEquals(Theme.mix(primary, light.color("shade"), 0.10f), hover);
		// The secondary variant does not redefine the background of hover: "mix(@base, ...)" of Button
		// applies to its own base.
		final Style secondary = light.style("Button.secondary");
		assertEquals(Theme.mix(light.color("surfaceVariant"), light.color("text"), 0.04f),
				secondary.color("background", StyleState.HOVER));
	}

	@Test
	void expressionsAndReferences() throws Exception {
		final Theme theme = Theme.parse("""
				{
					"palette": { "a": "#FF0000", "b": "@a", "c": "alpha(@b, 0.5)", "d": "mix(@a, #0000FF, 0.5)" },
					"metrics": { "unit": 4, "twice": "@unit" },
					"styles": { "S": { "padding": ["@unit", 8], "color": "red", "name": "hello", "flag": true } }
				}
				""");
		assertEquals(hex("#FF0000"), theme.color("b"));
		assertEquals(0.5f, theme.color("c").a(), 0.001f);
		assertEquals(0.5f, theme.color("d").r(), 0.01f);
		assertEquals(0.5f, theme.color("d").b(), 0.01f);
		assertEquals(4.0f, theme.metric("twice", -1));
		final Style style = theme.style("S");
		assertEquals(new Insets(4, 8, 4, 8), style.insets("padding", StyleState.NORMAL, null));
		assertEquals(hex("#FF0000"), style.color("color", StyleState.NORMAL));
		assertEquals("hello", style.text("name", StyleState.NORMAL, null));
		assertTrue(style.bool("flag", StyleState.NORMAL, false));
	}

	@Test
	void aThemeOverABuiltinOneKeepsItsPopupsAndFramesInTune() throws Exception {
		final Color sepia = hex("#F5ECD9");
		final Color sepiaBorder = hex("#D8C9A8");
		for (final String parent : new String[] { "light", "dark" }) {
			final Theme theme = Theme.parse("""
					{ "name": "sepia", "extends": "%s", "palette": { "surface": "#F5ECD9", "border": "#D8C9A8" } }
					""".formatted(parent));
			final Color raised = theme.style("Menu.frame").color("background", StyleState.NORMAL);
			final Color controlFrame = theme.style("Button").color("border-color", StyleState.NORMAL);
			// the popups float on the new surface, not on the white (or dark grey) of the parent
			assertEquals(theme.color("surfaceRaised"), raised, parent);
			assertTrue(Math.abs(raised.r() - sepia.r()) < 0.06f && Math.abs(raised.b() - sepia.b()) < 0.06f,
					parent + ": " + raised);
			// the frame of the controls is a step from the new border toward the text
			assertEquals(Theme.mix(sepiaBorder, theme.color("text"), 0.09f), controlFrame, parent);
		}
		assertEquals(sepia, Theme.parse("""
				{ "extends": "light", "palette": { "surface": "#F5ECD9" } }
				""").color("surfaceRaised"));
	}

	@Test
	void mixKeepsTheColorOfATransparentSide() {
		final Color white = new Color(1.0f, 1.0f, 1.0f, 1.0f);
		final Color out = Theme.mix(Color.NONE, white, 0.1f);
		assertEquals(0.1f, out.a(), 0.001f);
		assertEquals(1.0f, out.r(), 0.001f);
	}

	@Test
	void brokenReferencesAreDroppedNotThrown() {
		final Theme theme = Theme.parse("""
				{ "palette": { "loop": "@loop" }, "styles": { "S": { "background": "@missing", "padding": 3 } } }
				""");
		assertNull(theme.color("loop"));
		final Style style = theme.style("S");
		assertNull(style.color("background", StyleState.NORMAL));
		assertEquals(new Insets(3), style.insets("padding", StyleState.NORMAL, null));
	}

	@Test
	void badFilesAreRefused() {
		assertThrows(IllegalArgumentException.class, () -> Theme.parse("[1, 2]"));
		assertThrows(IllegalArgumentException.class,
				() -> Theme.parse("{ \"styles\": { \"S\": { \"states\": { \"dancing\": {} } } } }"));
		assertThrows(IllegalArgumentException.class, () -> Theme.builtin("no-such-theme"));
	}

	@Test
	void stylesAreCachedPerTheme() {
		final Theme light = Theme.builtin(Theme.LIGHT);
		assertSame(light.style("Button"), light.style("Button"));
		assertSame(light, Theme.builtin(Theme.LIGHT));
	}
}
