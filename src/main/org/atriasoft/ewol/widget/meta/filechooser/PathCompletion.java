/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Tab in the path entry: complete the last name typed with the folders that start with it (the
 * case of what is typed first, else without case). One folder: its name and a "/"; several: the
 * start they share. Reads the folder once per Tab.
 */
public final class PathCompletion {
	private PathCompletion() {}

	/**
	 * Complete a path.
	 * @param typed  the text typed (a path, absolute or "~/...")
	 * @param folder the folder shown (for a relative path)
	 * @param home   the home folder, null for none
	 * @return the completed text, the text as it is when nothing completes it
	 */
	public static String complete(final String typed, final Path folder, final Path home) {
		final int slash = typed.lastIndexOf('/');
		final String head = slash < 0 ? "" : typed.substring(0, slash + 1);
		final String partial = typed.substring(slash + 1);
		final Path parent;
		if (head.isEmpty()) {
			parent = folder;
		} else {
			parent = SaveTarget.resolve(folder, head, home);
		}
		if (parent == null || !Files.isDirectory(parent)) {
			return typed;
		}
		final List<String> exact = new ArrayList<>();
		final List<String> loose = new ArrayList<>();
		final String lower = partial.toLowerCase(Locale.ROOT);
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(parent)) {
			for (final Path child : stream) {
				final String name = child.getFileName().toString();
				if (name.startsWith(".") && !partial.startsWith(".")) {
					continue;
				}
				if (!Files.isDirectory(child)) {
					continue;
				}
				if (name.startsWith(partial)) {
					exact.add(name);
				} else if (name.toLowerCase(Locale.ROOT).startsWith(lower)) {
					loose.add(name);
				}
			}
		} catch (final IOException ex) {
			return typed;
		}
		final List<String> found = exact.isEmpty() ? loose : exact;
		if (found.isEmpty()) {
			return typed;
		}
		if (found.size() == 1) {
			return head + found.get(0) + "/";
		}
		final String common = commonPrefix(found, !exact.isEmpty());
		if (common.length() <= partial.length()) {
			return typed;
		}
		return head + common;
	}

	/**
	 * @param names      names
	 * @param exactCase  whether to compare with case
	 * @return the start the names share
	 */
	static String commonPrefix(final List<String> names, final boolean exactCase) {
		String prefix = names.get(0);
		for (final String name : names) {
			int length = 0;
			while (length < prefix.length() && length < name.length()
					&& (exactCase ? prefix.charAt(length) == name.charAt(length)
							: Character.toLowerCase(prefix.charAt(length)) == Character.toLowerCase(name.charAt(length)))) {
				length++;
			}
			prefix = prefix.substring(0, length);
		}
		return prefix;
	}
}
