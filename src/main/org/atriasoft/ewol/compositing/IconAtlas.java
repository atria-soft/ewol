/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.theme.ThemeManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Icons of the theme ({@code THEME:/icon/<name>.svg?lib=ewol}) drawn once, white on transparent,
 * side by side in one image at one pixel size: a {@link CompositingIcons} tints them and draws
 * any number of them with one texture. An atlas is made once per size and set of names, and
 * shared.
 */
public final class IconAtlas {
	private static final Logger LOGGER = LoggerFactory.getLogger(IconAtlas.class);
	/** Room around each icon, so that the filtering of one never reaches its neighbour. */
	private static final int GAP = 2;
	private static final Map<String, IconAtlas> CACHE = new HashMap<>();

	private final int iconSize;
	private final BufferedImage image;
	/** The cell of each icon: x, y of its top left corner in the image. */
	private final Map<String, int[]> cells = new HashMap<>();

	private IconAtlas(final int iconSize, final List<String> names) {
		this.iconSize = iconSize;
		final int cell = iconSize + 2 * GAP;
		final int columns = Math.max(1, (int) Math.ceil(Math.sqrt(names.size())));
		final int rows = Math.max(1, (names.size() + columns - 1) / columns);
		this.image = new BufferedImage(columns * cell, rows * cell, BufferedImage.TYPE_INT_ARGB);
		final Graphics2D graphics = this.image.createGraphics();
		for (int iii = 0; iii < names.size(); iii++) {
			final String name = names.get(iii);
			final String data = Uri.getAllDataString(ThemeManager.iconUri(name));
			if (data == null) {
				LOGGER.warn("No icon '{}' in the theme", name);
				continue;
			}
			// White shapes: the color of each print tints them
			final String white = data.replace("#000000", "#FFFFFF").replace("\"#000\"", "\"#FFF\"")
					.replace("\"black\"", "\"white\"");
			final BufferedImage icon = CompositingSVG.render(white, new Vector2i(iconSize, iconSize));
			if (icon == null) {
				continue;
			}
			final int xxx = (iii % columns) * cell + GAP;
			final int yyy = (iii / columns) * cell + GAP;
			graphics.drawImage(icon, xxx, yyy, iconSize, iconSize, null);
			this.cells.put(name, new int[] { xxx, yyy });
		}
		graphics.dispose();
	}

	/**
	 * The atlas of icons at a size (made on the first request, then shared).
	 * @param iconSize the size of the icons, in pixels
	 * @param names    the names of the icons, in theme/icon/
	 * @return the atlas
	 */
	public static synchronized IconAtlas get(final int iconSize, final List<String> names) {
		// keyed by the images, not the names: a theme may give an icon an image of its own ("icons")
		final StringBuilder key = new StringBuilder().append(iconSize);
		for (final String name : names) {
			key.append(',').append(ThemeManager.iconUri(name));
		}
		return CACHE.computeIfAbsent(key.toString(), k -> new IconAtlas(iconSize, names));
	}

	/**
	 * @return the size of the icons, in pixels
	 */
	public int getIconSize() {
		return this.iconSize;
	}

	/**
	 * @return the image of the atlas
	 */
	public BufferedImage getImage() {
		return this.image;
	}

	/**
	 * @param name the name of an icon
	 * @return whether the atlas holds it
	 */
	public boolean has(final String name) {
		return this.cells.containsKey(name);
	}

	/**
	 * The place of an icon in the image, in texture coordinates (0 at the top).
	 * @param name the name of the icon
	 * @return u0, v0, u1, v1; null when the atlas does not hold it
	 */
	public float[] textureRect(final String name) {
		final int[] cell = this.cells.get(name);
		if (cell == null) {
			return null;
		}
		final float width = this.image.getWidth();
		final float height = this.image.getHeight();
		return new float[] { cell[0] / width, cell[1] / height, (cell[0] + this.iconSize) / width,
				(cell[1] + this.iconSize) / height };
	}
}
