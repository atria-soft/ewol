package test.atriasoft.ewol.widget.colorpicker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.widget.meta.colorpicker.ColorHex;
import org.atriasoft.ewol.widget.meta.colorpicker.HsvColor;
import org.atriasoft.ewol.widget.meta.colorpicker.RecentColors;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * The model of the color picker: HSV and RGB, the hex code, the recent colors.
 */
class ColorModelTest {

	@BeforeEach
	@AfterEach
	void clearRecents() {
		RecentColors.clear();
	}

	private static void assertRgb(final int red, final int green, final int blue, final Color color) {
		assertEquals(red, HsvColor.to8(color.r()), "red");
		assertEquals(green, HsvColor.to8(color.g()), "green");
		assertEquals(blue, HsvColor.to8(color.b()), "blue");
	}

	@Test
	void everyRgbColorSurvivesTheRoundTripThroughHsv() {
		// every value of each channel, on a coprime stride so that all the combinations are mixed
		for (int red = 0; red < 256; red += 3) {
			for (int green = 0; green < 256; green += 5) {
				for (int blue = 0; blue < 256; blue += 7) {
					final Color color = HsvColor.rgb8(red, green, blue, 255);
					final HsvColor model = HsvColor.fromColor(color);
					assertRgb(red, green, blue, model.toColor());
				}
			}
		}
		// the 8 bits of each channel alone, which the stride above skips
		for (int level = 0; level < 256; level++) {
			assertRgb(level, 0, 0, HsvColor.fromColor(HsvColor.rgb8(level, 0, 0, 255)).toColor());
			assertRgb(0, level, 0, HsvColor.fromColor(HsvColor.rgb8(0, level, 0, 255)).toColor());
			assertRgb(0, 0, level, HsvColor.fromColor(HsvColor.rgb8(0, 0, level, 255)).toColor());
			assertRgb(level, level, level, HsvColor.fromColor(HsvColor.rgb8(level, level, level, 255)).toColor());
		}
	}

	@Test
	void knownColorsGiveTheirHsv() {
		final HsvColor red = HsvColor.fromColor(HsvColor.rgb8(255, 0, 0, 255));
		assertEquals(0.0f, red.hue(), 1e-4f);
		assertEquals(1.0f, red.saturation(), 1e-6f);
		assertEquals(1.0f, red.value(), 1e-6f);
		assertEquals(120.0f, HsvColor.fromColor(HsvColor.rgb8(0, 255, 0, 255)).hue(), 1e-3f);
		assertEquals(240.0f, HsvColor.fromColor(HsvColor.rgb8(0, 0, 255, 255)).hue(), 1e-3f);
		assertEquals(60.0f, HsvColor.fromColor(HsvColor.rgb8(255, 255, 0, 255)).hue(), 1e-3f);
		assertEquals(300.0f, HsvColor.fromColor(HsvColor.rgb8(255, 0, 255, 255)).hue(), 1e-3f);
		final HsvColor half = HsvColor.fromColor(HsvColor.rgb8(128, 0, 0, 128));
		assertEquals(0.5f, half.value(), 0.01f);
		assertEquals(128 / 255.0f, half.alpha(), 1e-6f);
	}

	@Test
	void hsvToRgbRoundsInsteadOfTruncating() {
		// 0.5 of full value is 127.5: 128 rounded, 127 truncated
		final Color half = new HsvColor(0.0f, 0.0f, 0.5f, 1.0f).toColor8();
		assertRgb(128, 128, 128, half);
		assertEquals(128, HsvColor.to8(0.5f));
		assertEquals(255, HsvColor.to8(1.0f));
		assertEquals(0, HsvColor.to8(-1.0f));
		assertEquals(255, HsvColor.to8(2.0f));
		assertEquals(77, HsvColor.to8(0.3f));
	}

	@Test
	void aGreyKeepsTheHueOfTheModelItComesFrom() {
		final HsvColor orange = new HsvColor(30.0f, 0.8f, 0.9f, 1.0f);
		// the user drags the saturation to zero: the square gives a grey, the hue stays
		final HsvColor grey = orange.withSaturationValue(0.0f, 0.9f);
		assertEquals(30.0f, grey.hue(), 0.0f);
		// the grey as a color, read back with the previous model: the same hue, not red
		final HsvColor again = HsvColor.fromColor(grey.toColor(), grey);
		assertEquals(30.0f, again.hue(), 0.0f);
		assertEquals(0.0f, again.saturation(), 0.0f);
		// from a grey typed in the fields while the model was orange
		final HsvColor typed = HsvColor.fromColor(HsvColor.rgb8(100, 100, 100, 255), orange);
		assertEquals(30.0f, typed.hue(), 0.0f);
		// without any model, a grey has hue 0
		assertEquals(0.0f, HsvColor.fromColor(HsvColor.rgb8(100, 100, 100, 255)).hue(), 0.0f);
	}

	@Test
	void aBlackKeepsTheHueAndTheSaturation() {
		final HsvColor teal = new HsvColor(180.0f, 0.7f, 0.6f, 1.0f);
		final HsvColor black = teal.withSaturationValue(0.7f, 0.0f);
		final HsvColor again = HsvColor.fromColor(black.toColor(), black);
		assertEquals(180.0f, again.hue(), 0.0f);
		assertEquals(0.7f, again.saturation(), 1e-6f);
		final HsvColor typed = HsvColor.fromColor(HsvColor.rgb8(0, 0, 0, 255), teal);
		assertEquals(180.0f, typed.hue(), 0.0f);
		assertEquals(0.7f, typed.saturation(), 1e-6f);
		assertEquals(0.0f, typed.value(), 0.0f);
	}

	@Test
	void theModelIsKeptWhenTheColorIsTheSameOn8Bits() {
		final HsvColor model = new HsvColor(200.0f, 0.5f, 0.5f, 0.5f);
		// the RGB fields give back the color they were filled with: nothing moves
		final HsvColor back = HsvColor.fromColor(model.toColor8(), model);
		assertEquals(model.hue(), back.hue(), 0.0f);
		assertEquals(model.saturation(), back.saturation(), 0.0f);
		assertEquals(model.value(), back.value(), 0.0f);
	}

	@Test
	void theValuesAreClampedAndTheHueWraps() {
		final HsvColor odd = new HsvColor(-30.0f, 2.0f, -1.0f, Float.NaN);
		assertEquals(330.0f, odd.hue(), 1e-4f);
		assertEquals(1.0f, odd.saturation(), 0.0f);
		assertEquals(0.0f, odd.value(), 0.0f);
		assertEquals(0.0f, odd.alpha(), 0.0f);
		assertEquals(10.0f, new HsvColor(370.0f, 0.0f, 0.0f, 1.0f).hue(), 1e-4f);
		// 360 is red, like 0
		assertRgb(255, 0, 0, new HsvColor(360.0f, 1.0f, 1.0f, 1.0f).toColor());
	}

	@Test
	void hexAcceptsTheFourFormsWithOrWithoutHash() {
		assertRgb(255, 0, 0, ColorHex.parse("#F00"));
		assertRgb(255, 0, 0, ColorHex.parse("f00"));
		assertRgb(18, 52, 86, ColorHex.parse("#123456"));
		assertRgb(18, 52, 86, ColorHex.parse("123456"));
		assertRgb(171, 205, 239, ColorHex.parse("#abcdef"));
		assertRgb(171, 205, 239, ColorHex.parse("  #ABCDEF  "));
		assertEquals(255, HsvColor.to8(ColorHex.parse("#123456").a()));
		final Color withAlpha = ColorHex.parse("#11223380");
		assertRgb(17, 34, 51, withAlpha);
		assertEquals(128, HsvColor.to8(withAlpha.a()));
		assertEquals(128, HsvColor.to8(ColorHex.parse("11223380").a()));
		// #RGBA
		assertEquals(136, HsvColor.to8(ColorHex.parse("#f008").a()));
		assertEquals(0, HsvColor.to8(ColorHex.parse("#FFFF0000").a()));
	}

	@Test
	void hexRefusesWhatIsNotAColor() {
		assertNull(ColorHex.parse(null));
		assertNull(ColorHex.parse(""));
		assertNull(ColorHex.parse("#"));
		assertNull(ColorHex.parse("#1"));
		assertNull(ColorHex.parse("#12"));
		assertNull(ColorHex.parse("#12345"));
		assertNull(ColorHex.parse("#1234567"));
		assertNull(ColorHex.parse("#123456789"));
		assertNull(ColorHex.parse("#GGGGGG"));
		assertNull(ColorHex.parse("##123456"));
		assertNull(ColorHex.parse("#12 456"));
		assertNull(ColorHex.parse("#12345٣"));
	}

	@Test
	void hexIsWrittenInCapitalsWithTheAlphaOnlyWhenNeeded() {
		assertEquals("#FF8000", ColorHex.format(HsvColor.rgb8(255, 128, 0, 255)));
		assertEquals("#FF800080", ColorHex.format(HsvColor.rgb8(255, 128, 0, 128)));
		assertEquals("#FF8000FF", ColorHex.formatWithAlpha(HsvColor.rgb8(255, 128, 0, 255)));
		assertEquals("#FF8000", ColorHex.formatOpaque(HsvColor.rgb8(255, 128, 0, 10)));
		// rounded, not truncated: 0.5 is 128
		assertEquals("#808080", ColorHex.format(new Color(0.5f, 0.5f, 0.5f, 1.0f)));
	}

	@Test
	void hexRoundTrips() {
		for (int level = 0; level < 256; level += 5) {
			final Color color = HsvColor.rgb8(level, 255 - level, (level * 7) % 256, level);
			final Color back = ColorHex.parse(ColorHex.formatWithAlpha(color));
			assertNotNull(back);
			assertTrue(HsvColor.same8(color, back));
		}
	}

	@Test
	void recentsKeepTheLatestFirstWithoutDuplicates() {
		assertTrue(RecentColors.get().isEmpty());
		RecentColors.push(HsvColor.rgb8(1, 2, 3, 255));
		RecentColors.push(HsvColor.rgb8(4, 5, 6, 255));
		RecentColors.push(HsvColor.rgb8(7, 8, 9, 255));
		List<Color> recents = RecentColors.get();
		assertEquals(3, recents.size());
		assertRgb(7, 8, 9, recents.get(0));
		assertRgb(1, 2, 3, recents.get(2));
		// a color already there moves to the front
		RecentColors.push(HsvColor.rgb8(1, 2, 3, 255));
		recents = RecentColors.get();
		assertEquals(3, recents.size());
		assertRgb(1, 2, 3, recents.get(0));
		assertRgb(7, 8, 9, recents.get(1));
		// the same hex code with another float is the same color
		RecentColors.push(new Color(4 / 255.0f + 0.0004f, 5 / 255.0f, 6 / 255.0f, 1.0f));
		assertEquals(3, RecentColors.get().size());
		assertRgb(4, 5, 6, RecentColors.get().get(0));
		// the same color with another alpha is another one
		RecentColors.push(HsvColor.rgb8(4, 5, 6, 100));
		assertEquals(4, RecentColors.get().size());
	}

	@Test
	void recentsAreBoundedAndTheCopyIsDetached() {
		for (int iii = 0; iii < RecentColors.MAX + 5; iii++) {
			RecentColors.push(HsvColor.rgb8(iii, 0, 0, 255));
		}
		final List<Color> recents = RecentColors.get();
		assertEquals(RecentColors.MAX, recents.size());
		assertRgb(RecentColors.MAX + 4, 0, 0, recents.get(0));
		assertRgb(5, 0, 0, recents.get(RecentColors.MAX - 1));
		recents.clear();
		assertFalse(RecentColors.get().isEmpty());
		RecentColors.push(null);
		assertEquals(RecentColors.MAX, RecentColors.get().size());
	}
}
