/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.attribute.BasicFileAttributes;

/**
 * One entry of a folder, read once when the folder is listed: what a row draws
 * and sorts on, without asking the file system again.
 *
 * @param path      the full path
 * @param name      its name
 * @param directory whether it is a folder (a link to a folder is one)
 * @param size      its size in bytes (0 for a folder)
 * @param modified  its last modification, in milliseconds since the epoch
 * @param hidden    whether it is hidden (a name starting with a dot; the hidden flag on Windows)
 * @param kind      what it is
 */
public record FileEntry(
		Path path,
		String name,
		boolean directory,
		long size,
		long modified,
		boolean hidden,
		FileKind kind) {
	private static final boolean WINDOWS = File.separatorChar == '\\';

	/**
	 * An entry made of what is known of it (tests, an entry the application adds).
	 * @param path      the full path
	 * @param directory whether it is a folder
	 * @param size      its size in bytes
	 * @param modified  its last modification, in milliseconds since the epoch
	 * @return the entry
	 */
	public static FileEntry of(final Path path, final boolean directory, final long size, final long modified) {
		final String name = nameOf(path);
		return new FileEntry(path, name, directory, directory ? 0L : size, modified, name.startsWith("."),
				FileKind.of(name, directory));
	}

	/**
	 * Read an entry: one call to the file system (two for a broken link).
	 * @param path the path of the entry
	 * @return the entry, null when it vanished or cannot be read at all
	 */
	public static FileEntry read(final Path path) {
		final String name = nameOf(path);
		BasicFileAttributes attributes;
		try {
			attributes = Files.readAttributes(path, BasicFileAttributes.class);
		} catch (final IOException ex) {
			// A broken link: show the link itself
			try {
				attributes = Files.readAttributes(path, BasicFileAttributes.class, LinkOption.NOFOLLOW_LINKS);
			} catch (final IOException ex2) {
				return null;
			}
		}
		boolean hidden = name.startsWith(".");
		if (WINDOWS && !hidden) {
			try {
				hidden = Files.isHidden(path);
			} catch (final IOException ex) {
				hidden = false;
			}
		}
		final boolean directory = attributes.isDirectory();
		return new FileEntry(path, name, directory, directory ? 0L : attributes.size(),
				attributes.lastModifiedTime().toMillis(), hidden, FileKind.of(name, directory));
	}

	private static String nameOf(final Path path) {
		final Path fileName = path.getFileName();
		return fileName == null ? path.toString() : fileName.toString();
	}
}
