/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.DirectoryIteratorException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.NotDirectoryException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etranslate.ETranslate;

/**
 * The entries of a folder, read once per visit: the chooser sorts and filters them in memory.
 *
 * @param folder  the folder
 * @param entries its entries, in the order of the file system
 * @param error   why it could not be read, null when it was
 */
public record DirectoryListing(
		Path folder,
		List<FileEntry> entries,
		String error) {

	/**
	 * @return whether the folder could not be read
	 */
	public boolean failed() {
		return this.error != null;
	}

	/**
	 * Read a folder: one pass, one call to the file system per entry.
	 * @param folder the folder to read
	 * @return its entries, or the reason it cannot be read
	 */
	public static DirectoryListing read(final Path folder) {
		final List<FileEntry> out = new ArrayList<>();
		try (DirectoryStream<Path> stream = Files.newDirectoryStream(folder)) {
			for (final Path child : stream) {
				final FileEntry entry = FileEntry.read(child);
				if (entry != null) {
					out.add(entry);
				}
			}
		} catch (final AccessDeniedException ex) {
			return new DirectoryListing(folder, List.of(), ETranslate.tr("ewol.filechooser.error.permission"));
		} catch (final NoSuchFileException ex) {
			return new DirectoryListing(folder, List.of(), ETranslate.tr("ewol.filechooser.error.gone"));
		} catch (final NotDirectoryException ex) {
			return new DirectoryListing(folder, List.of(), ETranslate.tr("ewol.filechooser.error.notFolder"));
		} catch (final IOException | DirectoryIteratorException ex) {
			return new DirectoryListing(folder, List.of(), ETranslate.tr("ewol.filechooser.error.unreadable"));
		}
		return new DirectoryListing(folder, List.copyOf(out), null);
	}
}
