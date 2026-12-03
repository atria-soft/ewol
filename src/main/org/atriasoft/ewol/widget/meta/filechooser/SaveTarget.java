/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.LinkOption;
import java.nio.file.Path;

import org.atriasoft.etranslate.ETranslate;

/**
 * The rules of a name typed in the chooser: where it points, the extension a saved file takes,
 * whether saving it replaces a file, whether a new folder may take it.
 */
public final class SaveTarget {
	private SaveTarget() {}

	/**
	 * The name with the extension of the filter when the filter does not accept it as it is:
	 * "map" with "*.mapFactory" gives "map.mapFactory", "map.mapFactory" stays.
	 * @param name   the name typed
	 * @param filter the type filter chosen, null for none
	 * @return the name to save
	 */
	public static String withExtension(final String name, final FileTypeFilter filter) {
		if (filter == null || filter.acceptsAll() || name.isEmpty() || filter.matches(name)) {
			return name;
		}
		final String extension = filter.defaultExtension();
		if (extension == null) {
			return name;
		}
		if (name.endsWith(".")) {
			return name + extension.substring(1);
		}
		return name + extension;
	}

	/**
	 * Where a typed text points: an absolute path stays, "~/" starts at home, anything else is in
	 * the folder shown (sub-folders allowed: "maps/new.emap").
	 * @param folder the folder shown
	 * @param typed  the text typed
	 * @param home   the home folder, null for none
	 * @return the path, null when the text is no path
	 */
	public static Path resolve(final Path folder, final String typed, final Path home) {
		final String text = typed.strip();
		if (text.isEmpty()) {
			return null;
		}
		try {
			if (home != null && ("~".equals(text) || text.startsWith("~/"))) {
				return home.resolve(text.length() <= 2 ? "" : text.substring(2)).normalize();
			}
			final Path path = Path.of(text);
			if (path.isAbsolute()) {
				return path.normalize();
			}
			return folder.resolve(path).normalize();
		} catch (final InvalidPathException ex) {
			return null;
		}
	}

	/**
	 * @param target the file about to be saved
	 * @return whether saving it replaces a file (the user is asked first): a file, or a link, even
	 *         a broken one; not a folder
	 */
	public static boolean replacesAFile(final Path target) {
		return Files.exists(target, LinkOption.NOFOLLOW_LINKS) && !Files.isDirectory(target);
	}

	/**
	 * Check the name of a new folder.
	 * @param name the name typed
	 * @return why it cannot be one, null when it can
	 */
	public static String checkFolderName(final String name) {
		final String text = name == null ? "" : name.strip();
		if (text.isEmpty()) {
			return ETranslate.tr("ewol.filechooser.name.empty");
		}
		if (".".equals(text) || "..".equals(text)) {
			return ETranslate.tr("ewol.filechooser.name.reserved");
		}
		if (text.indexOf('/') >= 0 || text.indexOf('\\') >= 0 || text.indexOf('\0') >= 0) {
			return ETranslate.tr("ewol.filechooser.name.slash");
		}
		if (text.length() > 255) {
			return ETranslate.tr("ewol.filechooser.name.tooLong");
		}
		return null;
	}
}
