package org.atriasoft.ewol.compositing;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;

import org.atriasoft.etk.math.Vector2i;
import org.atriasoft.ewol.internal.DiskCache;

/**
 * The pictures of the SVG already drawn, by text (so by colour) and size: an icon shown in ten places, or again each time a page
 * opens, is drawn once. To draw one takes some milliseconds, and the first one of the program much longer: batik is loaded.
 * <p>
 * In memory up to {@link #MAX_BYTES}, those not asked for the longest time leaving first; and on disk when the application asked
 * for it ({@code Ewol.cacheOnDisk()}). Every method may be called from any thread.
 */
final class SvgRenders {
	/** What is kept in memory, the texts with the pictures. */
	private static final long MAX_BYTES = 32L << 20;
	/** A picture over this, with its text, is not kept: it is no icon, and would push all of them out. */
	private static final long MAX_ONE = 4L << 20;
	private static final String KIND = "svg";
	/**
	 * What takes something out of the text itself, which may change while the text does not: another file, and the letters of
	 * the fonts of the machine.
	 */
	private static final Pattern OUTSIDE = Pattern.compile(
			"<(?:\\w+:)?(?:text|image|foreignObject|script)\\b|<!ENTITY|<\\?xml-stylesheet|@import|href\\s*=\\s*[\"'](?!\\s*#)|url\\(\\s*[\"']?(?!\\s*[\"']?#)");

	private record Key(String data, int width, int height) {}

	/** In the order they were last asked for, guarded by itself. */
	private static final Map<Key, BufferedImage> KEPT = new LinkedHashMap<>(64, 0.75f, true);
	private static long bytes = 0;

	/** What the pictures depend on beside their text, made at the first one: null when it cannot be told. */
	private static final class Renderer {
		private static final byte[] VERSION = Renderer.version();

		private static byte[] version() {
			final MessageDigest digest = DiskCache.digest();
			digest.update(System.getProperty("java.runtime.version", "").getBytes(StandardCharsets.UTF_8));
			final boolean known = DiskCache.addCode(digest, SvgRenders.class, "/com/twelvemonkeys/imageio/plugins/svg/SVGImageReader.class",
					"/org/apache/batik/Version.class", "/org/apache/batik/gvt/ShapeNode.class", "/org/apache/batik/gvt/renderer/StaticRenderer.class",
					"/org/apache/batik/bridge/PaintServer.class", "/org/apache/batik/bridge/SVGShapeElementBridge.class",
					"/org/apache/batik/parser/PathParser.class", "/org/apache/batik/css/engine/SVGCSSEngine.class", "CompositingSVG.class");
			return known ? digest.digest() : null;
		}
	}

	private SvgRenders() {}

	/**
	 * The picture of an SVG, drawn when it is not known.
	 * @param data the SVG text
	 * @param size the size asked, 0 for the SVG's own
	 * @return the picture, shared: never written; null when the SVG cannot be read
	 */
	static BufferedImage get(final String data, final Vector2i size) {
		if (SvgRenders.OUTSIDE.matcher(data).find()) {
			return CompositingSVG.rasterize(data, size);
		}
		final Key key = new Key(data, size.x(), size.y());
		synchronized (SvgRenders.KEPT) {
			final BufferedImage kept = SvgRenders.KEPT.get(key);
			if (kept != null) {
				return kept;
			}
		}
		final byte[] name = DiskCache.isOn() ? SvgRenders.digest(key) : null;
		final byte[] stored = name == null ? null : DiskCache.read(SvgRenders.KIND, name);
		final BufferedImage found = stored == null ? null : SvgRenders.read(stored);
		if (found != null) {
			SvgRenders.keep(key, found);
			return found;
		}
		final BufferedImage drawn = CompositingSVG.rasterize(data, size);
		if (drawn != null && drawn.getType() == BufferedImage.TYPE_INT_ARGB) {
			SvgRenders.keep(key, drawn);
			if (name != null) {
				DiskCache.write(SvgRenders.KIND, name, () -> SvgRenders.write(drawn));
			}
		}
		return drawn;
	}

	private static void keep(final Key key, final BufferedImage picture) {
		final long size = SvgRenders.weight(key, picture);
		if (size > SvgRenders.MAX_ONE) {
			return;
		}
		synchronized (SvgRenders.KEPT) {
			final BufferedImage before = SvgRenders.KEPT.put(key, picture);
			SvgRenders.bytes += size - (before == null ? 0 : SvgRenders.weight(key, before));
			final Iterator<Map.Entry<Key, BufferedImage>> eldest = SvgRenders.KEPT.entrySet().iterator();
			while (SvgRenders.bytes > SvgRenders.MAX_BYTES) {
				final Map.Entry<Key, BufferedImage> one = eldest.next();
				SvgRenders.bytes -= SvgRenders.weight(one.getKey(), one.getValue());
				eldest.remove();
			}
		}
	}

	/** What a picture takes with the text it is found by, at most: a letter of the text is one or two bytes. */
	private static long weight(final Key key, final BufferedImage picture) {
		return SvgRenders.size(picture) + 2L * key.data().length();
	}

	/** Forget what is in memory (for the tests). */
	static void clear() {
		synchronized (SvgRenders.KEPT) {
			SvgRenders.KEPT.clear();
			SvgRenders.bytes = 0;
		}
	}

	private static long size(final BufferedImage picture) {
		return 4L * picture.getWidth() * picture.getHeight();
	}

	/** The key on disk, null when the version of what draws is not known. */
	private static byte[] digest(final Key key) {
		if (Renderer.VERSION == null) {
			return null;
		}
		final MessageDigest digest = DiskCache.digest();
		digest.update(Renderer.VERSION);
		digest.update(ByteBuffer.allocate(8).putInt(key.width()).putInt(key.height()).array());
		digest.update(key.data().getBytes(StandardCharsets.UTF_8));
		return digest.digest();
	}

	private static byte[] write(final BufferedImage picture) {
		final int width = picture.getWidth();
		final int height = picture.getHeight();
		if (SvgRenders.size(picture) > SvgRenders.MAX_ONE) {
			return null;
		}
		final int[] pixels = (int[]) picture.getRaster().getDataElements(0, 0, width, height, null);
		final ByteBuffer out = ByteBuffer.allocate(8 + 4 * pixels.length).putInt(width).putInt(height);
		out.asIntBuffer().put(pixels);
		return out.array();
	}

	/** The picture kept, null when what is there is none. */
	private static BufferedImage read(final byte[] stored) {
		if (stored.length < 8) {
			return null;
		}
		final ByteBuffer in = ByteBuffer.wrap(stored);
		final int width = in.getInt();
		final int height = in.getInt();
		if (width <= 0 || height <= 0 || 4L * width * height != in.remaining()) {
			return null;
		}
		final int[] pixels = new int[width * height];
		in.asIntBuffer().get(pixels);
		final BufferedImage picture = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		picture.getRaster().setDataElements(0, 0, width, height, pixels);
		return picture;
	}
}
