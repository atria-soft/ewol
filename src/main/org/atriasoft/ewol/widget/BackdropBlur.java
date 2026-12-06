/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/**
 * The blur of the image under a pop-up with a veil: a gaussian made of two passes, one along the rows and one along
 * the columns, on opaque ARGB pixels. The image is small (a quarter of the window on each side), and blurred once
 * when the pop-up opens, never at each frame.
 */
final class BackdropBlur {
	/** How far the kernel goes, in sigmas: past 3, a weight is under 0.5 % of the center one. */
	private static final float REACH = 3.0f;

	/**
	 * Blur an image, its edges repeated outward (no dark border).
	 * @param argb the pixels, row by row (not changed)
	 * @param width the width of the image
	 * @param height the height of the image
	 * @param sigma the spread of the gaussian, in pixels of the image; 0 or less gives a copy
	 * @return the blurred pixels, opaque
	 */
	static int[] gaussian(final int[] argb, final int width, final int height, final float sigma) {
		if (argb.length < width * height) {
			throw new IllegalArgumentException("BackdropBlur: " + argb.length + " pixels for " + width + " x " + height);
		}
		if (sigma <= 0.0f || width <= 0 || height <= 0) {
			return argb.clone();
		}
		final float[] kernel = kernel(sigma);
		final int[] across = new int[width * height];
		final int[] out = new int[width * height];
		pass(argb, across, width, height, kernel, true);
		pass(across, out, width, height, kernel, false);
		return out;
	}

	/** The weights of the kernel from its center outward, their sum (both sides) being 1. */
	static float[] kernel(final float sigma) {
		final int half = Math.max(1, (int) Math.ceil(REACH * sigma));
		final float[] weights = new float[half + 1];
		float sum = 0.0f;
		for (int i = 0; i <= half; i++) {
			weights[i] = (float) Math.exp(-(i * i) / (2.0 * sigma * sigma));
			sum += i == 0 ? weights[i] : 2.0f * weights[i];
		}
		for (int i = 0; i <= half; i++) {
			weights[i] /= sum;
		}
		return weights;
	}

	/** One pass of the kernel, along the rows or the columns. */
	private static void pass(final int[] in, final int[] out, final int width, final int height, final float[] kernel,
			final boolean alongRows) {
		final int half = kernel.length - 1;
		final int lines = alongRows ? height : width;
		final int length = alongRows ? width : height;
		final int step = alongRows ? 1 : width;
		for (int line = 0; line < lines; line++) {
			final int start = alongRows ? line * width : line;
			for (int at = 0; at < length; at++) {
				float red = 0.0f;
				float green = 0.0f;
				float blue = 0.0f;
				for (int k = -half; k <= half; k++) {
					final int index = Math.min(length - 1, Math.max(0, at + k));
					final int pixel = in[start + index * step];
					final float weight = kernel[Math.abs(k)];
					red += weight * ((pixel >> 16) & 0xFF);
					green += weight * ((pixel >> 8) & 0xFF);
					blue += weight * (pixel & 0xFF);
				}
				out[start + at * step] = 0xFF000000 | channel(red) << 16 | channel(green) << 8 | channel(blue);
			}
		}
	}

	private static int channel(final float value) {
		return Math.min(255, Math.max(0, Math.round(value)));
	}

	private BackdropBlur() {}
}
