package sample.atriasoft.ewol.site;

import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.List;

/** Cuts a picture to its content: what differs from the empty window of the same theme, plus a margin. */
final class Trim {
	/** The most a channel may differ from the background and still be the background (the noise of the filtering). */
	private static final int TOLERANCE = 3;

	private Trim() {
	}

	/**
	 * The box of what differs between a picture and the empty window.
	 * @param image the picture
	 * @param background the empty window, same size
	 * @return the box, null when the two are the same
	 */
	static Rectangle content(final BufferedImage image, final BufferedImage background) {
		final int width = Math.min(image.getWidth(), background.getWidth());
		final int height = Math.min(image.getHeight(), background.getHeight());
		int minX = width;
		int minY = height;
		int maxX = -1;
		int maxY = -1;
		for (int yyy = 0; yyy < height; yyy++) {
			for (int xxx = 0; xxx < width; xxx++) {
				if (differs(image.getRGB(xxx, yyy), background.getRGB(xxx, yyy))) {
					minX = Math.min(minX, xxx);
					maxX = Math.max(maxX, xxx);
					minY = Math.min(minY, yyy);
					maxY = Math.max(maxY, yyy);
				}
			}
		}
		if (maxX < 0) {
			return null;
		}
		return new Rectangle(minX, minY, maxX - minX + 1, maxY - minY + 1);
	}

	/**
	 * @param boxes boxes, null ones are ignored
	 * @return the smallest box that holds them all, null when there is none
	 */
	static Rectangle union(final List<Rectangle> boxes) {
		Rectangle out = null;
		for (final Rectangle box : boxes) {
			if (box != null) {
				out = out == null ? new Rectangle(box) : out.union(box);
			}
		}
		return out;
	}

	/**
	 * @param box a box
	 * @param margin the pixels added on each side
	 * @param width the width of the picture it lies in
	 * @param height the height of the picture it lies in
	 * @return the box grown by the margin, kept inside the picture
	 */
	static Rectangle grow(final Rectangle box, final int margin, final int width, final int height) {
		final int left = Math.max(0, box.x - margin);
		final int top = Math.max(0, box.y - margin);
		final int right = Math.min(width, box.x + box.width + margin);
		final int bottom = Math.min(height, box.y + box.height + margin);
		return new Rectangle(left, top, right - left, bottom - top);
	}

	/**
	 * @param image a picture
	 * @param box the part to keep
	 * @return a copy of that part (the opaque RGB of the window)
	 */
	static BufferedImage crop(final BufferedImage image, final Rectangle box) {
		final BufferedImage out = new BufferedImage(box.width, box.height, BufferedImage.TYPE_INT_RGB);
		final Graphics2D graphics = out.createGraphics();
		graphics.drawImage(image.getSubimage(box.x, box.y, box.width, box.height), 0, 0, null);
		graphics.dispose();
		return out;
	}

	private static boolean differs(final int first, final int second) {
		return Math.abs((first >> 16 & 0xFF) - (second >> 16 & 0xFF)) > TOLERANCE
				|| Math.abs((first >> 8 & 0xFF) - (second >> 8 & 0xFF)) > TOLERANCE
				|| Math.abs((first & 0xFF) - (second & 0xFF)) > TOLERANCE;
	}
}
