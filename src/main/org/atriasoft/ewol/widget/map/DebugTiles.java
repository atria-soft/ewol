package org.atriasoft.ewol.widget.map;

import java.awt.BasicStroke;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

import org.atriasoft.etk.Color;
import org.atriasoft.ewol.theme.ThemeManager;

/** The tiles of {@link TileSources#debug()}: a checker of the colors of the theme, a grid and the number of the tile. */
final class DebugTiles {
	/**
	 * The colors of the tiles, read from the palette of the theme on the thread of the interface.
	 * @param even the fill of a tile whose x + y is even
	 * @param odd the fill of the other tiles
	 * @param line the grid
	 * @param text the number of the tile
	 */
	record Palette(java.awt.Color even, java.awt.Color odd, java.awt.Color line, java.awt.Color text) {
	}

	private DebugTiles() {
	}

	/** @return the colors of the theme in use (call it on the thread of the interface) */
	static Palette palette() {
		return new Palette(awt(ThemeManager.color("surface", Color.WHITE)), awt(ThemeManager.color("surfaceVariant", Color.WHITE_SMOKE)),
				awt(ThemeManager.color("border", Color.BLACK)), awt(ThemeManager.color("textMuted", Color.BLACK)));
	}

	private static java.awt.Color awt(final Color color) {
		return new java.awt.Color(clamp(color.r()), clamp(color.g()), clamp(color.b()), 1.0f);
	}

	private static float clamp(final float value) {
		return Math.max(0.0f, Math.min(1.0f, value));
	}

	/**
	 * Draw a tile.
	 * @param key the tile
	 * @param size its size, in pixels
	 * @param palette the colors
	 * @return the picture
	 */
	static BufferedImage render(final TileKey key, final int size, final Palette palette) {
		final BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D g = image.createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setColor((key.x() + key.y()) % 2 == 0 ? palette.even() : palette.odd());
			g.fillRect(0, 0, size, size);
			// a finer grid: the quarters of the tile
			g.setColor(new java.awt.Color(palette.line().getRed(), palette.line().getGreen(), palette.line().getBlue(), 60));
			g.setStroke(new BasicStroke(1.0f));
			for (int i = 1; i < 4; i++) {
				final int at = size * i / 4;
				g.drawLine(at, 0, at, size);
				g.drawLine(0, at, size, at);
			}
			g.setColor(palette.line());
			g.setStroke(new BasicStroke(2.0f));
			g.drawRect(1, 1, size - 2, size - 2);
			final String label = key.toString();
			g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, Math.max(10, size / 12)));
			final FontMetrics metrics = g.getFontMetrics();
			g.setColor(palette.text());
			g.drawString(label, (size - metrics.stringWidth(label)) / 2, (size + metrics.getAscent() - metrics.getDescent()) / 2);
		} finally {
			g.dispose();
		}
		return image;
	}
}
