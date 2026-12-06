/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

import org.atriasoft.etk.Uri;

/**
 * The files of a theme pack: a zip unpacked, the bare paths of a pack made absolute as it is read (so that a theme
 * extending a pack keeps the files of that pack).
 */
final class ThemePacks {
	/** A {@code url(...)}, its path quoted or not. */
	private static final Pattern URL = Pattern.compile("url\\(\\s*(['\"]?)([^'\")]*)\\1\\s*\\)",
			Pattern.CASE_INSENSITIVE);

	private ThemePacks() {}

	/**
	 * Unpack a zipped pack in a temporary folder, removed when the program ends.
	 * @param zip the zip, on the disk
	 * @return the folder of the pack: the one holding {@value Theme#PACK_FILE} (the root of the zip, or its single
	 *     folder)
	 * @throws IllegalArgumentException if the zip can not be read or holds a path out of its folder
	 */
	static synchronized Path unzip(final Path zip) {
		try {
			// the same zip, unchanged: its folder of the last time (/tmp is often in memory: one copy per zip)
			final String stamp = zip + "@" + Files.getLastModifiedTime(zip).toMillis();
			final Path known = UNPACKED.get(zip);
			if (known != null && stamp.equals(UNPACKED_STAMP.get(zip)) && Files.exists(known.resolve(Theme.PACK_FILE))) {
				return known;
			}
			final Path root = Files.createTempDirectory("ewol-theme-");
			final Path pack;
			try {
				extract(zip, root);
				pack = packFolder(zip, root);
			} catch (final IOException | RuntimeException ex) {
				delete(root);
				throw ex;
			}
			final Path previous = UNPACKED.put(zip, pack);
			UNPACKED_STAMP.put(zip, stamp);
			UNPACKED_ROOT.put(pack, root);
			if (previous != null) {
				// the zip changed: its older copy goes now (a theme still reading it has its images loaded)
				delete(UNPACKED_ROOT.remove(previous));
			}
			deleteOnExit(root);
			return pack;
		} catch (final IOException ex) {
			throw new IllegalArgumentException("Can not unpack the theme pack " + zip + ": " + ex.getMessage(), ex);
		}
	}

	/** The folder of each zip unpacked, by zip; the zip and its date when unpacked; the temporary root of a folder. */
	private static final Map<Path, Path> UNPACKED = new HashMap<>();
	private static final Map<Path, String> UNPACKED_STAMP = new HashMap<>();
	private static final Map<Path, Path> UNPACKED_ROOT = new HashMap<>();

	private static void extract(final Path zip, final Path root) throws IOException {
		try (InputStream file = Files.newInputStream(zip); ZipInputStream input = new ZipInputStream(file)) {
			ZipEntry entry = input.getNextEntry();
			while (entry != null) {
				final Path target = root.resolve(entry.getName()).normalize();
				if (!target.startsWith(root)) {
					throw new IllegalArgumentException("The theme pack " + zip + " holds a path out of its folder: "
							+ entry.getName());
				}
				// the extras of an archiver (__MACOSX/ of the Finder, .DS_Store, hidden folders) are not of the pack
				if (!skipped(root.relativize(target))) {
					if (entry.isDirectory()) {
						Files.createDirectories(target);
					} else {
						Files.createDirectories(target.getParent());
						Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
					}
				}
				entry = input.getNextEntry();
			}
		}
	}

	/** A path of a zip that is not of the pack: under {@code __MACOSX}, or a hidden file or folder. */
	private static boolean skipped(final Path relative) {
		for (final Path part : relative) {
			final String name = part.toString();
			if (name.equals("__MACOSX") || name.startsWith(".")) {
				return true;
			}
		}
		return false;
	}

	private static Path packFolder(final Path zip, final Path root) throws IOException {
		if (Files.exists(root.resolve(Theme.PACK_FILE))) {
			return root;
		}
		try (Stream<Path> children = Files.list(root)) {
			final List<Path> folders = children.filter(Files::isDirectory).toList();
			if (folders.size() == 1 && Files.exists(folders.get(0).resolve(Theme.PACK_FILE))) {
				return folders.get(0);
			}
		}
		throw new IllegalArgumentException("The theme pack " + zip + " holds no " + Theme.PACK_FILE + " at its root");
	}

	/** Remove a folder and its files now (quietly: a file still open stays until the end). */
	private static void delete(final Path root) {
		if (root == null || !Files.exists(root)) {
			return;
		}
		try (Stream<Path> walk = Files.walk(root)) {
			walk.sorted(Comparator.reverseOrder()).forEach(path -> path.toFile().delete());
		} catch (final IOException ex) {
			// left to deleteOnExit
		}
	}

	/** Remove a folder and its files when the program ends. */
	private static void deleteOnExit(final Path root) throws IOException {
		final List<Path> paths = new ArrayList<>();
		try (Stream<Path> walk = Files.walk(root)) {
			walk.sorted(Comparator.naturalOrder()).forEach(paths::add);
		}
		// deleteOnExit removes in the reverse order of the calls: the folders after their files
		for (final Path path : paths) {
			path.toFile().deleteOnExit();
		}
	}

	/**
	 * Make the bare paths of a pack absolute: each {@code url(path)} of the palette, the metrics and the styles, and
	 * each icon.
	 * @param palette the palette, changed in place
	 * @param metrics the metrics, changed in place
	 * @param styles the styles, changed in place
	 * @param icons the icons, changed in place
	 * @param folder the folder of the pack
	 */
	static void rebase(final Map<String, Object> palette, final Map<String, Object> metrics,
			final Map<String, StyleDefinition> styles, final Map<String, String> icons, final Uri folder) {
		palette.replaceAll((key, value) -> rebaseValue(value, folder));
		metrics.replaceAll((key, value) -> rebaseValue(value, folder));
		styles.replaceAll((name, style) -> rebaseStyle(style, folder));
		icons.replaceAll((name, value) -> {
			final String text = value.trim();
			if (text.toLowerCase(Locale.ROOT).startsWith("url(")) {
				return rebaseText(text, folder);
			}
			return text.isEmpty() || text.contains(":") ? value : Theme.resolveFile(folder, text).toString();
		});
	}

	private static StyleDefinition rebaseStyle(final StyleDefinition style, final Uri folder) {
		final StyleDefinition out = style.copy();
		for (final Map.Entry<String, Object> entry : style.getProperties().entrySet()) {
			out.set(entry.getKey(), rebaseEntry(entry.getKey(), entry.getValue(), folder));
		}
		for (final int state : StyleState.PRIORITY) {
			for (final Map.Entry<String, Object> entry : style.getStateProperties(state).entrySet()) {
				out.set(state, entry.getKey(), rebaseEntry(entry.getKey(), entry.getValue(), folder));
			}
		}
		return out;
	}

	/** A value of a style: a sound also takes a bare path ({@code "sounds/click.wav"}), made absolute as a url. */
	private static Object rebaseEntry(final String key, final Object value, final Uri folder) {
		if (key.startsWith(SOUND_PREFIX) && value instanceof final String text) {
			final String path = text.trim();
			if (!path.isEmpty() && !path.contains(":") && !path.contains("(") && !path.startsWith("@")
					&& !path.equalsIgnoreCase("none") && path.chars().noneMatch(Character::isWhitespace)) {
				return Theme.resolveFile(folder, path).toString();
			}
		}
		return rebaseValue(value, folder);
	}

	/** The keys of the sounds ({@link SoundPlayer#CLICK_KEY}...). */
	private static final String SOUND_PREFIX = "sound-";

	private static Object rebaseValue(final Object value, final Uri folder) {
		if (value instanceof final String text) {
			return rebaseText(text, folder);
		}
		if (value instanceof final List<?> list) {
			final List<Object> out = new ArrayList<>(list.size());
			for (final Object element : list) {
				out.add(rebaseValue(element, folder));
			}
			return out;
		}
		return value;
	}

	/** A text with each {@code url(bare path)} made {@code url("GROUP:absolute path")}. */
	static String rebaseText(final String text, final Uri folder) {
		if (!text.toLowerCase(Locale.ROOT).contains("url(")) {
			return text;
		}
		final Matcher matcher = URL.matcher(text);
		final StringBuilder out = new StringBuilder();
		while (matcher.find()) {
			final String path = matcher.group(2).trim();
			final String replaced = path.isEmpty() || path.contains(":") ? matcher.group()
					: "url(\"" + Theme.resolveFile(folder, path) + "\")";
			matcher.appendReplacement(out, Matcher.quoteReplacement(replaced));
		}
		matcher.appendTail(out);
		return out.toString();
	}
}
