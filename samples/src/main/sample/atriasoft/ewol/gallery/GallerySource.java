package sample.atriasoft.ewol.gallery;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reads the code the gallery shows from the source files of the gallery themselves: the Showcase carries them as
 * resources (the pom of the samples, and the {@code tools/showcase*.sh} classpath), so the text shown is the code that
 * runs, never a copy.
 */
public final class GallerySource {
	private static final String BEGIN = "// gallery:begin ";
	private static final String END = "// gallery:end";
	private static final Logger LOGGER = LoggerFactory.getLogger(GallerySource.class);
	private static final Map<Class<?>, List<String>> FILES = new ConcurrentHashMap<>();
	private static final Set<Class<?>> WARNED = ConcurrentHashMap.newKeySet();

	private GallerySource() {
	}

	/** Only the files found are cached: a missing one is looked for again, and warned about once. */
	private static List<String> lines(final Class<?> source) {
		final List<String> known = FILES.get(source);
		if (known != null) {
			return known;
		}
		final String path = "/" + source.getName().replace('.', '/') + ".java";
		try (InputStream stream = source.getResourceAsStream(path)) {
			if (stream != null) {
				final List<String> read = List.of(new String(stream.readAllBytes(), StandardCharsets.UTF_8).split("\\R", -1));
				FILES.put(source, read);
				return read;
			}
		} catch (final IOException ex) {
			LOGGER.warn("Gallery source {} cannot be read: {}", path, ex.toString());
		}
		if (WARNED.add(source)) {
			LOGGER.warn("Gallery source {} is not on the class path: the gallery shows no code", path);
		}
		return List.of();
	}

	/**
	 * @param source the class whose source file holds the code
	 * @return true when the source file is available as a resource
	 */
	public static boolean available(final Class<?> source) {
		return !lines(source).isEmpty();
	}

	/**
	 * @param source the class whose source file holds the code
	 * @param id the name of the marker
	 * @return the lines between {@code // gallery:begin ID} and {@code // gallery:end}, without their common
	 *         indentation; an empty text when the file or the marker is missing
	 */
	public static String snippet(final Class<?> source, final String id) {
		return snippet(lines(source), id);
	}

	/**
	 * @param file the lines of a source file
	 * @param id the name of the marker
	 * @return the marked lines, as {@link #snippet(Class, String)}
	 * @throws IllegalStateException when the marker has no {@code // gallery:end}
	 */
	public static String snippet(final List<String> file, final String id) {
		final List<String> kept = new ArrayList<>();
		boolean inside = false;
		boolean closed = false;
		for (final String line : file) {
			final String trimmed = line.strip();
			if (!inside) {
				inside = trimmed.equals(BEGIN + id);
			} else if (trimmed.equals(END)) {
				closed = true;
				break;
			} else if (trimmed.startsWith(BEGIN)) {
				break;
			} else {
				kept.add(line);
			}
		}
		if (inside && !closed) {
			throw new IllegalStateException("gallery:begin " + id + " has no gallery:end");
		}
		int indent = Integer.MAX_VALUE;
		for (final String line : kept) {
			if (!line.isBlank()) {
				int tabs = 0;
				while (tabs < line.length() && line.charAt(tabs) == '\t') {
					tabs++;
				}
				indent = Math.min(indent, tabs);
			}
		}
		final StringBuilder text = new StringBuilder();
		for (final String line : kept) {
			text.append(line.isBlank() ? "" : line.substring(indent)).append('\n');
		}
		return text.toString().strip().isEmpty() ? "" : text.toString();
	}

	/**
	 * @param source the class whose source file holds the code
	 * @return every name marked in the file, in order (the test checks that each has an entry)
	 */
	public static List<String> markers(final Class<?> source) {
		final List<String> ids = new ArrayList<>();
		for (final String line : lines(source)) {
			final String trimmed = line.strip();
			if (trimmed.startsWith(BEGIN)) {
				ids.add(trimmed.substring(BEGIN.length()));
			}
		}
		return ids;
	}

	/**
	 * @param source the class whose source file holds the code
	 * @return the number of {@code // gallery:end} lines of the file (the test checks it equals the number of markers)
	 */
	public static int endCount(final Class<?> source) {
		int count = 0;
		for (final String line : lines(source)) {
			if (line.strip().equals(END)) {
				count++;
			}
		}
		return count;
	}
}
