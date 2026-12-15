package org.atriasoft.ewol.widget.qr;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.Objects;

/**
 * A QR code made by {@link QrEncoder}: its modules (true: dark), its version, its error correction level and its
 * mask. Immutable.
 */
public final class QrMatrix {
	private final int version;
	private final int size;
	private final QrErrorCorrection errorCorrection;
	private final int mask;
	private final boolean[] modules;

	QrMatrix(final int version, final QrErrorCorrection errorCorrection, final int mask, final boolean[] modules) {
		this.version = version;
		this.size = 17 + 4 * version;
		this.errorCorrection = errorCorrection;
		this.mask = mask;
		if (modules.length != this.size * this.size) {
			throw new IllegalArgumentException("Expected " + this.size * this.size + " modules, got " + modules.length);
		}
		this.modules = modules.clone();
	}

	/**
	 * @return the side of the code in modules: 17 + 4 × version (21 to 177), without the quiet zone
	 */
	public int getSize() {
		return this.size;
	}

	/**
	 * @return the version, 1 to 40
	 */
	public int getVersion() {
		return this.version;
	}

	/**
	 * @return the error correction level of the code (after the boost, when it was on)
	 */
	public QrErrorCorrection getErrorCorrection() {
		return this.errorCorrection;
	}

	/**
	 * @return the mask of the code, 0 to 7
	 */
	public int getMask() {
		return this.mask;
	}

	/**
	 * Whether a module is dark.
	 * @param x the column, 0 on the left
	 * @param y the row, 0 at the top
	 * @return true when the module is dark; false for a light one and outside the code
	 */
	public boolean isDark(final int x, final int y) {
		if (x < 0 || y < 0 || x >= this.size || y >= this.size) {
			return false;
		}
		return this.modules[y * this.size + x];
	}

	/**
	 * Draws the code into a new image, for an application that saves it (through {@code ImageIO}).
	 * @param moduleSize the side of a module in pixels (1 or more)
	 * @param quietZone the light margin around the code in modules (0 or more; the standard asks 4)
	 * @param dark the colour of the dark modules, ARGB
	 * @param light the colour of the light modules and of the quiet zone, ARGB
	 * @return an image of (size + 2 × quietZone) × moduleSize pixels a side, of type {@code TYPE_INT_ARGB}
	 */
	public BufferedImage toImage(final int moduleSize, final int quietZone, final int dark, final int light) {
		if (moduleSize < 1) {
			throw new IllegalArgumentException("moduleSize must be 1 or more: " + moduleSize);
		}
		if (quietZone < 0) {
			throw new IllegalArgumentException("quietZone must be 0 or more: " + quietZone);
		}
		final int side = (this.size + 2 * quietZone) * moduleSize;
		final BufferedImage image = new BufferedImage(side, side, BufferedImage.TYPE_INT_ARGB);
		for (int py = 0; py < side; py++) {
			final int y = py / moduleSize - quietZone;
			for (int px = 0; px < side; px++) {
				final int x = px / moduleSize - quietZone;
				image.setRGB(px, py, isDark(x, y) ? dark : light);
			}
		}
		return image;
	}

	@Override
	public boolean equals(final Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof final QrMatrix matrix)) {
			return false;
		}
		return this.version == matrix.version && this.mask == matrix.mask && this.errorCorrection == matrix.errorCorrection
				&& Arrays.equals(this.modules, matrix.modules);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.version, this.mask, this.errorCorrection) * 31 + Arrays.hashCode(this.modules);
	}

	/**
	 * @return the rows of the code, '#' for a dark module and '.' for a light one, each row ended by a line feed
	 */
	@Override
	public String toString() {
		final StringBuilder out = new StringBuilder(this.size * (this.size + 1));
		for (int y = 0; y < this.size; y++) {
			for (int x = 0; x < this.size; x++) {
				out.append(this.modules[y * this.size + x] ? '#' : '.');
			}
			out.append('\n');
		}
		return out.toString();
	}
}
