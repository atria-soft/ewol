/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.colorpicker;

import java.util.Objects;

import org.atriasoft.etk.Color;

/**
 * A color as the color picker edits it: hue, saturation, value and alpha.
 *
 * <p>The picker keeps this model, not the RGB value, so that a grey (no saturation) or a black (no value)
 * does not lose its hue: dragging the cursor to the edge of the square and back gives the same hue again.
 * Immutable: every {@code with...} gives another color.</p>
 *
 * <p>The hue is in degrees ([0, 360], 360 is red like 0), the others between 0 and 1.</p>
 */
public final class HsvColor {
	/** Opaque white, the color of a new picker. */
	public static final HsvColor WHITE = new HsvColor(0.0f, 0.0f, 1.0f, 1.0f);

	private final float hue;
	private final float saturation;
	private final float value;
	private final float alpha;

	/**
	 * @param hue the hue in degrees (wrapped into [0, 360])
	 * @param saturation the saturation (clamped to [0, 1])
	 * @param value the value, the brightness (clamped to [0, 1])
	 * @param alpha the opacity (clamped to [0, 1])
	 */
	public HsvColor(final float hue, final float saturation, final float value, final float alpha) {
		this.hue = wrapHue(hue);
		this.saturation = clamp01(saturation);
		this.value = clamp01(value);
		this.alpha = clamp01(alpha);
	}

	private static float clamp01(final float number) {
		if (!(number > 0.0f)) {
			return 0.0f;
		}
		return Math.min(number, 1.0f);
	}

	private static float wrapHue(final float degrees) {
		if (degrees >= 0.0f && degrees <= 360.0f) {
			return degrees;
		}
		if (Float.isNaN(degrees) || Float.isInfinite(degrees)) {
			return 0.0f;
		}
		final float wrapped = degrees % 360.0f;
		return wrapped < 0.0f ? wrapped + 360.0f : wrapped;
	}

	/**
	 * The channel of a color on 8 bits, rounded (not truncated).
	 * @param channel the channel, 0 to 1
	 * @return 0 to 255
	 */
	public static int to8(final float channel) {
		return Math.max(0, Math.min(255, Math.round(channel * 255.0f)));
	}

	/**
	 * The color of an RGB value on 8 bits per channel.
	 * @param red 0 to 255
	 * @param green 0 to 255
	 * @param blue 0 to 255
	 * @param alpha 0 to 255
	 * @return the color
	 */
	public static Color rgb8(final int red, final int green, final int blue, final int alpha) {
		return new Color(red / 255.0f, green / 255.0f, blue / 255.0f, alpha / 255.0f);
	}

	/**
	 * The color with every channel rounded to 8 bits: what a hex code can say.
	 * @param color the color
	 * @return the color on 8 bits
	 */
	public static Color quantize(final Color color) {
		return rgb8(to8(color.r()), to8(color.g()), to8(color.b()), to8(color.a()));
	}

	/**
	 * Whether two colors are the same on 8 bits per channel.
	 * @param first a color
	 * @param second another
	 * @return true if they give the same hex code
	 */
	public static boolean same8(final Color first, final Color second) {
		return to8(first.r()) == to8(second.r()) && to8(first.g()) == to8(second.g())
				&& to8(first.b()) == to8(second.b()) && to8(first.a()) == to8(second.a());
	}

	/**
	 * The model of a color.
	 * @param color the color
	 * @return its hue (0 for a grey), saturation, value and alpha
	 */
	public static HsvColor fromColor(final Color color) {
		return fromColor(color, null);
	}

	/**
	 * The model of a color, taking what the color cannot say from a previous model: a grey has no hue,
	 * a black no saturation either. If the color is what {@code previous} already gives (on 8 bits), the
	 * previous model is kept as it is (with the alpha of the color), so that a round trip through the RGB
	 * fields does not move the cursor.
	 * @param color the color
	 * @param previous the model the color comes from, null if none
	 * @return the model of the color
	 */
	public static HsvColor fromColor(final Color color, final HsvColor previous) {
		if (previous != null) {
			final Color before = previous.toColor();
			if (to8(before.r()) == to8(color.r()) && to8(before.g()) == to8(color.g())
					&& to8(before.b()) == to8(color.b())) {
				return previous.withAlpha(color.a());
			}
		}
		final float red = color.r();
		final float green = color.g();
		final float blue = color.b();
		final float max = Math.max(red, Math.max(green, blue));
		final float min = Math.min(red, Math.min(green, blue));
		final float chroma = max - min;
		final float newSaturation = max <= 0.0f ? 0.0f : chroma / max;
		float newHue;
		if (chroma <= 0.0f) {
			newHue = previous != null ? previous.hue : 0.0f;
		} else if (max == red) {
			newHue = 60.0f * (((green - blue) / chroma) % 6.0f);
		} else if (max == green) {
			newHue = 60.0f * ((blue - red) / chroma + 2.0f);
		} else {
			newHue = 60.0f * ((red - green) / chroma + 4.0f);
		}
		if (newHue < 0.0f) {
			newHue += 360.0f;
		}
		float keptSaturation = newSaturation;
		if (max <= 0.0f && previous != null) {
			// black: any saturation gives it, keep the one the user had
			keptSaturation = previous.saturation;
		}
		return new HsvColor(newHue, keptSaturation, max, color.a());
	}

	/**
	 * @return the color of this model, with the channels as the conversion gives them (not rounded)
	 */
	public Color toColor() {
		final float chroma = this.value * this.saturation;
		final float sector = (this.hue >= 360.0f ? 0.0f : this.hue) / 60.0f;
		final float second = chroma * (1.0f - Math.abs(sector % 2.0f - 1.0f));
		float red = 0.0f;
		float green = 0.0f;
		float blue = 0.0f;
		switch ((int) sector) {
			case 0:
				red = chroma;
				green = second;
				break;
			case 1:
				red = second;
				green = chroma;
				break;
			case 2:
				green = chroma;
				blue = second;
				break;
			case 3:
				green = second;
				blue = chroma;
				break;
			case 4:
				red = second;
				blue = chroma;
				break;
			default:
				red = chroma;
				blue = second;
				break;
		}
		final float base = this.value - chroma;
		return new Color(red + base, green + base, blue + base, this.alpha);
	}

	/**
	 * @return the color of this model rounded to 8 bits per channel: what is emitted and written as hex
	 */
	public Color toColor8() {
		return quantize(toColor());
	}

	/**
	 * The pure color of a hue, at full saturation and value (opaque).
	 * @param degrees the hue
	 * @return the color
	 */
	public static Color hueColor(final float degrees) {
		return new HsvColor(degrees, 1.0f, 1.0f, 1.0f).toColor();
	}

	public float hue() {
		return this.hue;
	}

	public float saturation() {
		return this.saturation;
	}

	public float value() {
		return this.value;
	}

	public float alpha() {
		return this.alpha;
	}

	public HsvColor withHue(final float degrees) {
		return new HsvColor(degrees, this.saturation, this.value, this.alpha);
	}

	public HsvColor withSaturationValue(final float newSaturation, final float newValue) {
		return new HsvColor(this.hue, newSaturation, newValue, this.alpha);
	}

	public HsvColor withAlpha(final float newAlpha) {
		return new HsvColor(this.hue, this.saturation, this.value, newAlpha);
	}

	@Override
	public boolean equals(final Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof HsvColor)) {
			return false;
		}
		final HsvColor that = (HsvColor) other;
		return this.hue == that.hue && this.saturation == that.saturation && this.value == that.value
				&& this.alpha == that.alpha;
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.hue, this.saturation, this.value, this.alpha);
	}

	@Override
	public String toString() {
		return "HsvColor[h=" + this.hue + ", s=" + this.saturation + ", v=" + this.value + ", a=" + this.alpha + "]";
	}
}
