package bench.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Slider;
import org.atriasoft.ewol.widget.TextField;
import org.junit.jupiter.api.Test;

class Task04Acceptance extends AcceptanceBase {
	private static String summary(final HeadlessUi ui) {
		return byId(ui, Label.class, "summary").getText();
	}

	private static Select<?> scale(final HeadlessUi ui) {
		return byId(ui, Select.class, "scale");
	}

	private static Select<?> theme(final HeadlessUi ui) {
		return byId(ui, Select.class, "theme");
	}

	private static void assertColor(final String what, final String hex, final Color actual) {
		final int rgb = Integer.parseInt(hex.substring(1), 16);
		final Color expected = new Color((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, 255);
		assertEquals(expected.toString(), actual.toString(), what + " must be " + hex);
	}

	@Test
	void startState() {
		final HeadlessUi ui = show("bench.Task04");
		assertEquals("Scale 100% | Theme Light | Volume 70 | Keys W S A D", summary(ui));
		assertEquals("100%", chosen(scale(ui)));
		assertEquals("Light", chosen(theme(ui)));
		assertEquals(70.0, byId(ui, Slider.class, "volume").getValue(), 0.5);
		assertEquals("Volume: 70", byId(ui, Label.class, "volume-text").getText());
		assertEquals("W", byId(ui, TextField.class, "key-forward").getText());
		assertEquals("D", byId(ui, TextField.class, "key-right").getText());
		assertEquals(1.0f, Ewol.getUiScale(), 0.001f);
	}

	@Test
	void theUiScaleScalesTheApplication() {
		final HeadlessUi ui = show("bench.Task04");
		choose(ui, scale(ui), "150%");
		assertEquals(1.5f, Ewol.getUiScale(), 0.001f, "150% scales the application by 1.5");
		assertEquals("Scale 150% | Theme Light | Volume 70 | Keys W S A D", summary(ui));
		ui.checkLayout();
		choose(ui, scale(ui), "125%");
		assertEquals(1.25f, Ewol.getUiScale(), 0.001f);
		ui.checkLayout();
		choose(ui, scale(ui), "100%");
		assertEquals(1.0f, Ewol.getUiScale(), 0.001f);
		assertEquals("Scale 100% | Theme Light | Volume 70 | Keys W S A D", summary(ui));
		ui.checkLayout();
	}

	@Test
	void theThemeSwitchesIncludingTheCustomOne() {
		final HeadlessUi ui = show("bench.Task04");
		final Color lightSurface = ThemeManager.get().color("surface");
		final Color lightText = ThemeManager.get().color("text");
		choose(ui, theme(ui), "Dark");
		assertEquals("dark", ThemeManager.get().getName(), "the dark theme is active");
		assertNotEquals(lightSurface.toString(), ThemeManager.get().color("surface").toString());
		assertEquals("Scale 100% | Theme Dark | Volume 70 | Keys W S A D", summary(ui));
		choose(ui, theme(ui), "Parchment");
		assertColor("the surface color of the parchment theme", "#F3E5C0", ThemeManager.get().color("surface"));
		assertColor("the primary color of the parchment theme", "#8B4513", ThemeManager.get().color("primary"));
		assertEquals(lightText.toString(), ThemeManager.get().color("text").toString(),
				"parchment is the light theme with two colors changed: its other colors are the light ones");
		assertEquals("Scale 100% | Theme Parchment | Volume 70 | Keys W S A D", summary(ui));
		ui.checkLayout();
		choose(ui, theme(ui), "Light");
		assertEquals(lightSurface.toString(), ThemeManager.get().color("surface").toString(), "back to the light theme");
	}

	@Test
	void theSliderUpdatesTheTexts() {
		final HeadlessUi ui = show("bench.Task04");
		final Slider volume = byId(ui, Slider.class, "volume");
		ui.click(volume);
		final int level = (int) Math.round(volume.getValue());
		assertTrue(level >= 40 && level <= 60, "a click in the middle of the slider puts it near 50, it is " + level);
		assertEquals("Volume: " + level, byId(ui, Label.class, "volume-text").getText());
		assertEquals("Scale 100% | Theme Light | Volume " + level + " | Keys W S A D", summary(ui));
	}

	@Test
	void theKeysAreEditedAndReset() {
		final HeadlessUi ui = show("bench.Task04");
		enter(ui, byId(ui, TextField.class, "key-forward"), "Z");
		assertEquals("Scale 100% | Theme Light | Volume 70 | Keys Z S A D", summary(ui));
		enter(ui, byId(ui, TextField.class, "key-left"), "Q");
		assertEquals("Scale 100% | Theme Light | Volume 70 | Keys Z S Q D", summary(ui));
		ui.click(ui.button("Reset keys"));
		assertEquals("W", byId(ui, TextField.class, "key-forward").getText());
		assertEquals("A", byId(ui, TextField.class, "key-left").getText());
		assertEquals("Scale 100% | Theme Light | Volume 70 | Keys W S A D", summary(ui), "the summary follows the reset");
		ui.checkLayout();
	}
}
