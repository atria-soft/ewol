/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Set;

import javax.imageio.ImageIO;
import javax.imageio.ImageReadParam;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Read an image file as a thumbnail: subsampled while decoding when it is large, then scaled to
 * fit a box. Meant for a worker thread: it reads the disk.
 */
public final class Thumbnails {
	private static final Logger LOGGER = LoggerFactory.getLogger(Thumbnails.class);
	/** The largest file read for a thumbnail. */
	public static final long MAX_BYTES = 32L * 1024 * 1024;
	private static final Set<String> FORMATS = Set.of("png", "jpg", "jpeg", "bmp", "gif");

	/**
	 * A thumbnail.
	 * @param image  the picture, scaled to fit the box asked
	 * @param width  the width of the image file
	 * @param height the height of the image file
	 */
	public record Result(
			BufferedImage image,
			int width,
			int height) {}

	private Thumbnails() {}

	/**
	 * @param entry an entry of a folder
	 * @return whether a thumbnail is worth trying (an image in a format read, not too large)
	 */
	public static boolean accepts(final FileEntry entry) {
		return entry != null && !entry.directory() && entry.kind() == FileKind.IMAGE
				&& FORMATS.contains(FileKind.extension(entry.name())) && entry.size() <= MAX_BYTES;
	}

	/**
	 * Read a thumbnail. Only a regular file (or a link to one) is opened: a FIFO or a device named
	 * "*.png" would block the reader forever.
	 * @param path      the image file
	 * @param maxWidth  the width of the box
	 * @param maxHeight the height of the box
	 * @return the thumbnail, null when the file is not a regular image file of at most
	 *         {@link #MAX_BYTES}
	 */
	public static Result read(final Path path, final int maxWidth, final int maxHeight) {
		try {
			if (!Files.isRegularFile(path) || Files.size(path) > MAX_BYTES) {
				return null;
			}
		} catch (final IOException | SecurityException ex) {
			return null;
		}
		try (final ImageInputStream input = ImageIO.createImageInputStream(path.toFile())) {
			if (input == null) {
				return null;
			}
			final Iterator<ImageReader> readers = ImageIO.getImageReaders(input);
			if (!readers.hasNext()) {
				return null;
			}
			final ImageReader reader = readers.next();
			try {
				reader.setInput(input, true, true);
				final int width = reader.getWidth(0);
				final int height = reader.getHeight(0);
				final ImageReadParam param = reader.getDefaultReadParam();
				final int step = Math.max(1, Math.min(width / (2 * maxWidth), height / (2 * maxHeight)));
				param.setSourceSubsampling(step, step, 0, 0);
				final BufferedImage decoded = reader.read(0, param);
				final float scale = Math.min(1.0f,
						Math.min((float) maxWidth / decoded.getWidth(), (float) maxHeight / decoded.getHeight()));
				final int outWidth = Math.max(1, Math.round(decoded.getWidth() * scale));
				final int outHeight = Math.max(1, Math.round(decoded.getHeight() * scale));
				final BufferedImage out = new BufferedImage(outWidth, outHeight, BufferedImage.TYPE_INT_ARGB);
				final Graphics2D graphics = out.createGraphics();
				graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				graphics.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
				graphics.drawImage(decoded, 0, 0, outWidth, outHeight, null);
				graphics.dispose();
				return new Result(out, width, height);
			} finally {
				reader.dispose();
			}
		} catch (final IOException | RuntimeException ex) {
			LOGGER.debug("No thumbnail of {}: {}", path, ex.getMessage());
			return null;
		}
	}
}
