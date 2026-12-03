/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.widget.meta.FileChooser;

/**
 * What the primary button of the file chooser does (or Enter in its name field), from what is
 * shown, selected and typed: open a folder, choose paths, ask before replacing a file, or say
 * why not. No widget: the dialog applies the outcome.
 */
public final class ChooserChoice {
	/** What to do. */
	public enum Action {
		/** Nothing to choose yet. */
		NOTHING,
		/** Show a folder (a folder was typed, or selected alone in open or save mode). */
		OPEN_FOLDER,
		/** Give the paths and close. */
		CHOOSE,
		/** Ask before replacing the file, then give it. */
		ASK_REPLACE,
		/** Say what is wrong. */
		ERROR
	}

	/**
	 * The outcome.
	 * @param action    what to do
	 * @param folder    the folder to show ({@link Action#OPEN_FOLDER})
	 * @param paths     the paths chosen ({@link Action#CHOOSE}, {@link Action#ASK_REPLACE})
	 * @param error     the message ({@link Action#ERROR})
	 * @param clearName the name typed led there: empty the name field
	 */
	public record Outcome(
			Action action,
			Path folder,
			List<Path> paths,
			String error,
			boolean clearName) {
		static Outcome nothing() {
			return new Outcome(Action.NOTHING, null, List.of(), null, false);
		}

		static Outcome openFolder(final Path folder, final boolean clearName) {
			return new Outcome(Action.OPEN_FOLDER, folder, List.of(), null, clearName);
		}

		static Outcome choose(final List<Path> paths) {
			return new Outcome(Action.CHOOSE, null, List.copyOf(paths), null, false);
		}

		static Outcome askReplace(final Path target) {
			return new Outcome(Action.ASK_REPLACE, null, List.of(target), null, false);
		}

		static Outcome error(final String message) {
			return new Outcome(Action.ERROR, null, List.of(), message, false);
		}
	}

	private ChooserChoice() {}

	/**
	 * The type whose extension a typed name takes when it has none: to save, the type chosen
	 * ("All files" is not offered to save when types are given); for the legacy open dialog with a
	 * name field, the type chosen, or the legacy extension when "All files" is chosen; none
	 * otherwise.
	 * @param mode            the mode of the dialog
	 * @param nameField       whether the name field is shown
	 * @param current         the type chosen in the list
	 * @param legacyExtension the legacy {@code filterExtension} (".emf"), null for none
	 * @return the type, null for none
	 */
	public static FileTypeFilter extensionFilter(final FileChooser.Mode mode, final boolean nameField,
			final FileTypeFilter current, final String legacyExtension) {
		if (mode == FileChooser.Mode.SAVE) {
			return current;
		}
		if (mode != FileChooser.Mode.OPEN || !nameField) {
			return null;
		}
		if (current != null && !current.acceptsAll()) {
			return current;
		}
		if (legacyExtension == null || legacyExtension.isBlank()) {
			return null;
		}
		final FileTypeFilter legacy = FileTypeFilter.forExtension(legacyExtension);
		return legacy.acceptsAll() ? null : legacy;
	}

	/**
	 * Decide.
	 * @param mode            the mode of the dialog
	 * @param nameField       whether the name field is shown (save, legacy open)
	 * @param folder          the folder shown
	 * @param home            the home folder ("~/" in a typed name)
	 * @param typed           the text of the name field ("" when there is none)
	 * @param selection       the entries selected, in the order of the list
	 * @param extensionFilter the type whose extension a typed name takes when it has none (the
	 *                        type to save, the legacy filterExtension), null for none
	 * @return what to do
	 */
	public static Outcome decide(final FileChooser.Mode mode, final boolean nameField, final Path folder, final Path home,
			final String typed, final List<FileEntry> selection, final FileTypeFilter extensionFilter) {
		final String text = nameField && typed != null ? typed : "";
		return switch (mode) {
			case OPEN_FOLDER -> decideFolder(folder, selection);
			case OPEN -> decideOpen(nameField, folder, home, text, selection, extensionFilter);
			case SAVE -> decideSave(folder, home, text, selection, extensionFilter);
		};
	}

	/** The folders selected, else the folder shown. */
	private static Outcome decideFolder(final Path folder, final List<FileEntry> selection) {
		final List<Path> folders = new ArrayList<>();
		for (final FileEntry entry : selection) {
			if (entry.directory()) {
				folders.add(entry.path());
			}
		}
		return Outcome.choose(folders.isEmpty() ? List.of(folder) : folders);
	}

	private static Outcome decideOpen(final boolean nameField, final Path folder, final Path home, final String typed,
			final List<FileEntry> selection, final FileTypeFilter extensionFilter) {
		final boolean typedIsSelection = selection.size() == 1 && selection.get(0).name().equals(typed);
		if (nameField && !typed.isBlank() && !typedIsSelection) {
			final Path target = SaveTarget.resolve(folder, typed, home);
			if (target == null || target.getFileName() == null) {
				return target == null ? Outcome.nothing() : Outcome.openFolder(target, true);
			}
			if (Files.isDirectory(target)) {
				return Outcome.openFolder(target, true);
			}
			return Outcome.choose(List.of(target.resolveSibling(
					SaveTarget.withExtension(target.getFileName().toString(), extensionFilter))));
		}
		if (selection.size() == 1 && selection.get(0).directory()) {
			return Outcome.openFolder(selection.get(0).path(), false);
		}
		final List<Path> files = new ArrayList<>();
		for (final FileEntry entry : selection) {
			if (!entry.directory()) {
				files.add(entry.path());
			}
		}
		return files.isEmpty() ? Outcome.nothing() : Outcome.choose(files);
	}

	private static Outcome decideSave(final Path folder, final Path home, final String typed,
			final List<FileEntry> selection, final FileTypeFilter extensionFilter) {
		if (typed.isBlank()) {
			if (selection.size() == 1 && selection.get(0).directory()) {
				return Outcome.openFolder(selection.get(0).path(), false);
			}
			return Outcome.nothing();
		}
		final Path resolved = SaveTarget.resolve(folder, typed, home);
		if (resolved == null || resolved.getFileName() == null) {
			return Outcome.error(ETranslate.tr("ewol.filechooser.error.badName"));
		}
		if (Files.isDirectory(resolved)) {
			return Outcome.openFolder(resolved, true);
		}
		final Path target = resolved.resolveSibling(SaveTarget.withExtension(resolved.getFileName().toString(),
				extensionFilter));
		final Path parent = target.getParent();
		if (parent == null || !Files.isDirectory(parent)) {
			return Outcome.error(ETranslate.tr("ewol.filechooser.error.parentMissing", parent == null ? "" : parent.getFileName()));
		}
		if (SaveTarget.replacesAFile(target)) {
			return Outcome.askReplace(target);
		}
		return Outcome.choose(List.of(target));
	}
}
