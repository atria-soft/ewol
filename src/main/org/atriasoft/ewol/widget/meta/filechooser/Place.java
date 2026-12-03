/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.atriasoft.etranslate.ETranslate;

/**
 * An entry of the sidebar of the file chooser.
 *
 * @param label   what is written
 * @param icon    its icon in theme/icon/
 * @param path    the folder it opens
 * @param section the group it is shown in
 */
public record Place(
		String label,
		String icon,
		Path path,
		Section section) {
	/** The groups of the sidebar, in their order. */
	public enum Section {
		PLACES("places"),
		DEVICES("devices"),
		BOOKMARKS("bookmarks"),
		RECENT("recent");

		private final String key;

		Section(final String key) {
			this.key = key;
		}

		/**
		 * @return the title of the group
		 */
		public String title() {
			return ETranslate.tr("ewol.filechooser.section." + this.key);
		}
	}

	private static final String[][] USER_DIRS = { //
			{ "DESKTOP", "Desktop", "desktop", "desktop" }, //
			{ "DOCUMENTS", "Documents", "documents", "documents" }, //
			{ "DOWNLOAD", "Downloads", "download", "downloads" }, //
			{ "PICTURES", "Pictures", "pictures", "pictures" }, //
			{ "MUSIC", "Music", "music", "music" }, //
			{ "VIDEOS", "Videos", "videos", "videos" } };

	/**
	 * The places of a home folder: Home, then Desktop, Documents, Downloads, Pictures, Music and
	 * Videos when they exist (named by the XDG file {@code ~/.config/user-dirs.dirs} when there is
	 * one, so a localized "Téléchargements" is found).
	 * @param home the home folder
	 * @return the places
	 */
	public static List<Place> standard(final Path home) {
		final List<Place> out = new ArrayList<>();
		if (home == null || !Files.isDirectory(home)) {
			return out;
		}
		out.add(new Place(ETranslate.tr("ewol.filechooser.place.home"), "home", home, Section.PLACES));
		final Map<String, Path> userDirs = readUserDirs(home);
		for (final String[] dir : USER_DIRS) {
			Path path = userDirs.get(dir[0]);
			if (path == null) {
				path = home.resolve(dir[1]);
			}
			if (!path.equals(home) && Files.isDirectory(path)) {
				out.add(new Place(ETranslate.tr("ewol.filechooser.place." + dir[3]), dir[2], path, Section.PLACES));
			}
		}
		return out;
	}

	/**
	 * The devices: the root of each file system ("Computer" for "/"), then the volumes mounted in
	 * the usual places of Linux ({@code /media/<user>}, {@code /run/media/<user>}, {@code /media},
	 * {@code /mnt}). They are read from {@code /proc/mounts} when it exists, without touching the
	 * volumes (a stale network mount would block); else the sub-folders of those places are listed.
	 * @param user the name of the user
	 * @return the devices
	 */
	public static List<Place> devices(final String user) {
		final List<Path> mountParents = new ArrayList<>();
		if (File.separatorChar == '/' && user != null && !user.isEmpty()) {
			mountParents.add(Path.of("/media", user));
			mountParents.add(Path.of("/run/media", user));
			mountParents.add(Path.of("/media"));
			mountParents.add(Path.of("/mnt"));
		}
		final Path mounts = Path.of("/proc/mounts");
		if (File.separatorChar == '/' && Files.isReadable(mounts)) {
			try {
				return devicesFromMounts(FileSystems.getDefault().getRootDirectories(), mountParents,
						Files.readAllLines(mounts, StandardCharsets.UTF_8));
			} catch (final IOException ex) {
				// fall back to the listing of the folders
			}
		}
		return devices(FileSystems.getDefault().getRootDirectories(), mountParents);
	}

	/**
	 * The devices of a table of mounts ({@code /proc/mounts}): the roots, then each mount point
	 * that sits directly in one of the mount folders. Nothing is read from the disk.
	 * @param roots        the roots of the file systems
	 * @param mountParents the folders whose sub-folders are mounted volumes
	 * @param mountLines   the lines of the table: "device mount-point type options 0 0", the
	 *                     blanks of the mount point written {@code \040}
	 * @return the devices
	 */
	public static List<Place> devicesFromMounts(final Iterable<Path> roots, final List<Path> mountParents,
			final List<String> mountLines) {
		final List<Place> out = new ArrayList<>();
		for (final Path root : roots) {
			out.add(new Place(PathCrumb.rootLabel(root), "computer", root, Section.DEVICES));
		}
		final List<Path> seen = new ArrayList<>();
		for (final String line : mountLines) {
			final String[] fields = line.strip().split("\\s+");
			if (fields.length < 2) {
				continue;
			}
			final Path point;
			try {
				point = Path.of(unescapeMount(fields[1]));
			} catch (final RuntimeException ex) {
				continue;
			}
			if (point.getParent() == null || !mountParents.contains(point.getParent()) || mountParents.contains(point)
					|| seen.contains(point)) {
				continue;
			}
			seen.add(point);
			out.add(new Place(point.getFileName().toString(), "drive", point, Section.DEVICES));
		}
		return out;
	}

	/**
	 * @param field a field of {@code /proc/mounts}
	 * @return the field, its octal escapes ({@code \040} for a blank) decoded
	 */
	static String unescapeMount(final String field) {
		final StringBuilder out = new StringBuilder(field.length());
		for (int iii = 0; iii < field.length(); iii++) {
			final char value = field.charAt(iii);
			if (value == '\\' && isOctal(field, iii + 1)) {
				out.append((char) Integer.parseInt(field.substring(iii + 1, iii + 4), 8));
				iii += 3;
			} else {
				out.append(value);
			}
		}
		return out.toString();
	}

	private static boolean isOctal(final String text, final int start) {
		if (start + 3 > text.length()) {
			return false;
		}
		for (int iii = start; iii < start + 3; iii++) {
			if (text.charAt(iii) < '0' || text.charAt(iii) > '7') {
				return false;
			}
		}
		return true;
	}

	/**
	 * The devices of given roots and mount folders.
	 * @param roots        the roots of the file systems
	 * @param mountParents the folders whose sub-folders are mounted volumes
	 * @return the devices
	 */
	public static List<Place> devices(final Iterable<Path> roots, final List<Path> mountParents) {
		final List<Place> out = new ArrayList<>();
		for (final Path root : roots) {
			out.add(new Place(PathCrumb.rootLabel(root), "computer", root, Section.DEVICES));
		}
		for (final Path parent : mountParents) {
			if (!Files.isDirectory(parent)) {
				continue;
			}
			try (DirectoryStream<Path> stream = Files.newDirectoryStream(parent, Files::isDirectory)) {
				for (final Path volume : stream) {
					if (!mountParents.contains(volume)) {
						out.add(new Place(volume.getFileName().toString(), "drive", volume, Section.DEVICES));
					}
				}
			} catch (final IOException ex) {
				// not readable: no volume from there
			}
		}
		return out;
	}

	/**
	 * Read the XDG user folders: {@code XDG_DOWNLOAD_DIR="$HOME/Téléchargements"}.
	 * @param home the home folder
	 * @return the folders by their XDG name (DESKTOP, DOCUMENTS, DOWNLOAD...), empty when the file
	 *         is missing
	 */
	public static Map<String, Path> readUserDirs(final Path home) {
		final Map<String, Path> out = new LinkedHashMap<>();
		final Path file = home.resolve(".config").resolve("user-dirs.dirs");
		if (!Files.isRegularFile(file)) {
			return out;
		}
		final List<String> lines;
		try {
			lines = Files.readAllLines(file, StandardCharsets.UTF_8);
		} catch (final IOException ex) {
			return out;
		}
		for (final String raw : lines) {
			final String line = raw.strip();
			if (!line.startsWith("XDG_") || !line.contains("_DIR=")) {
				continue;
			}
			final int equal = line.indexOf('=');
			final String key = line.substring(4, line.indexOf("_DIR="));
			String value = line.substring(equal + 1).strip();
			if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
				value = value.substring(1, value.length() - 1);
			}
			final Path path;
			if (value.startsWith("$HOME/")) {
				path = home.resolve(value.substring(6));
			} else if ("$HOME".equals(value)) {
				path = home;
			} else if (value.startsWith("/")) {
				path = Path.of(value);
			} else {
				continue;
			}
			out.put(key, path);
		}
		return out;
	}
}
