/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * What the file list shows of a folder: its entries (read once), the hidden ones or not, the
 * type filter (files only), the search text (folders and files), folders first, sorted by name
 * (natural order: "map2" before "map10"), size or date. The shown list is made again only when
 * one of these changes, never while drawing.
 */
public class FileListModel {
	/** The column the list is sorted on. */
	public enum SortKey {
		NAME,
		SIZE,
		MODIFIED
	}

	private List<FileEntry> entries = List.of();
	private List<FileEntry> visible = List.of();
	/** The row of each entry shown: the list looks a path up in constant time (a selection of thousands). */
	private Map<Path, Integer> rows = Map.of();
	private boolean showHidden = false;
	private boolean foldersOnly = false;
	private boolean filesOnly = false;
	private FileTypeFilter filter = FileTypeFilter.ALL;
	private String query = "";
	private SortKey sortKey = SortKey.NAME;
	private boolean ascending = true;

	/**
	 * Show the entries of another folder.
	 * @param entries the entries, in any order
	 */
	public void setEntries(final List<FileEntry> entries) {
		this.entries = List.copyOf(entries);
		refresh();
	}

	/**
	 * @return every entry of the folder, hidden and filtered ones included
	 */
	public List<FileEntry> entries() {
		return this.entries;
	}

	/**
	 * @return the entries shown, in their order
	 */
	public List<FileEntry> visible() {
		return this.visible;
	}

	/**
	 * @return the number of entries shown
	 */
	public int size() {
		return this.visible.size();
	}

	/**
	 * @param index the row
	 * @return the entry of a row
	 */
	public FileEntry get(final int index) {
		return this.visible.get(index);
	}

	/**
	 * @param path a path
	 * @return the row of that path, -1 when it is not shown
	 */
	public int indexOf(final Path path) {
		if (path == null) {
			return -1;
		}
		final Integer index = this.rows.get(path);
		return index == null ? -1 : index;
	}

	/**
	 * @param path a path
	 * @return whether it is shown
	 */
	public boolean contains(final Path path) {
		return path != null && this.rows.containsKey(path);
	}

	public boolean isShowHidden() {
		return this.showHidden;
	}

	public void setShowHidden(final boolean showHidden) {
		if (this.showHidden != showHidden) {
			this.showHidden = showHidden;
			refresh();
		}
	}

	public boolean isFoldersOnly() {
		return this.foldersOnly;
	}

	/**
	 * Show the folders alone (to choose a folder). Exclusive with {@link #setFilesOnly}: setting
	 * one clears the other.
	 * @param foldersOnly true to hide the files
	 */
	public void setFoldersOnly(final boolean foldersOnly) {
		if (this.foldersOnly != foldersOnly || (foldersOnly && this.filesOnly)) {
			this.foldersOnly = foldersOnly;
			if (foldersOnly) {
				this.filesOnly = false;
			}
			refresh();
		}
	}

	public boolean isFilesOnly() {
		return this.filesOnly;
	}

	/**
	 * Show the files alone (a list of files to pick, no folder to enter). Exclusive with
	 * {@link #setFoldersOnly}: setting one clears the other.
	 * @param filesOnly true to hide the folders
	 */
	public void setFilesOnly(final boolean filesOnly) {
		if (this.filesOnly != filesOnly || (filesOnly && this.foldersOnly)) {
			this.filesOnly = filesOnly;
			if (filesOnly) {
				this.foldersOnly = false;
			}
			refresh();
		}
	}

	public FileTypeFilter getFilter() {
		return this.filter;
	}

	/**
	 * @param filter the type filter of the files (folders always pass), null for every file
	 */
	public void setFilter(final FileTypeFilter filter) {
		final FileTypeFilter value = filter == null ? FileTypeFilter.ALL : filter;
		if (!value.equals(this.filter)) {
			this.filter = value;
			refresh();
		}
	}

	public String getQuery() {
		return this.query;
	}

	/**
	 * @param query the text the names must hold (no case), empty for every name
	 */
	public void setQuery(final String query) {
		final String value = query == null ? "" : query.strip();
		if (!value.equals(this.query)) {
			this.query = value;
			refresh();
		}
	}

	public SortKey getSortKey() {
		return this.sortKey;
	}

	public boolean isAscending() {
		return this.ascending;
	}

	/**
	 * Sort on a column (folders stay first).
	 * @param key       the column
	 * @param ascending the order
	 */
	public void setSort(final SortKey key, final boolean ascending) {
		if (this.sortKey != key || this.ascending != ascending) {
			this.sortKey = key;
			this.ascending = ascending;
			refresh();
		}
	}

	/**
	 * Sort on a column; on the column already sorted, turn the order over. A new column starts
	 * ascending for names, descending for sizes and dates (the biggest, the newest first).
	 * @param key the column clicked
	 */
	public void toggleSort(final SortKey key) {
		if (this.sortKey == key) {
			setSort(key, !this.ascending);
		} else {
			setSort(key, key == SortKey.NAME);
		}
	}

	/**
	 * @return whether the folder itself holds nothing (hidden entries aside)
	 */
	public boolean isFolderEmpty() {
		for (final FileEntry entry : this.entries) {
			if (this.showHidden || !entry.hidden()) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Type-ahead: the first row shown, from a row on (and round), whose name starts with a text.
	 * @param prefix the text typed (no case)
	 * @param from   the row to start from
	 * @return the row, -1 when no name starts so
	 */
	public int find(final String prefix, final int from) {
		final int count = this.visible.size();
		if (count == 0 || prefix == null || prefix.isEmpty()) {
			return -1;
		}
		final String lower = prefix.toLowerCase(Locale.ROOT);
		final int start = Math.floorMod(from, count);
		for (int iii = 0; iii < count; iii++) {
			final int index = (start + iii) % count;
			if (this.visible.get(index).name().toLowerCase(Locale.ROOT).startsWith(lower)) {
				return index;
			}
		}
		return -1;
	}

	/** Make the shown list again from the entries and the settings. */
	private void refresh() {
		final String lowerQuery = this.query.toLowerCase(Locale.ROOT);
		final List<FileEntry> out = new ArrayList<>();
		for (final FileEntry entry : this.entries) {
			if (entry.hidden() && !this.showHidden) {
				continue;
			}
			if (entry.directory() && this.filesOnly) {
				continue;
			}
			if (!entry.directory()) {
				if (this.foldersOnly || !this.filter.matches(entry.name())) {
					continue;
				}
			}
			if (!lowerQuery.isEmpty() && !entry.name().toLowerCase(Locale.ROOT).contains(lowerQuery)) {
				continue;
			}
			out.add(entry);
		}
		out.sort(comparator(this.sortKey, this.ascending));
		this.visible = List.copyOf(out);
		final Map<Path, Integer> index = new HashMap<>(out.size() * 2);
		for (int iii = 0; iii < out.size(); iii++) {
			index.put(out.get(iii).path(), iii);
		}
		this.rows = index;
	}

	/**
	 * The order of the list: folders first, then the column, then the name.
	 * @param key       the column
	 * @param ascending the order of the column
	 * @return the comparator
	 */
	public static Comparator<FileEntry> comparator(final SortKey key, final boolean ascending) {
		final Comparator<FileEntry> byName = (a, b) -> compareNatural(a.name(), b.name());
		Comparator<FileEntry> column = switch (key) {
			case NAME -> byName;
			case SIZE -> Comparator.comparingLong(FileEntry::size);
			case MODIFIED -> Comparator.comparingLong(FileEntry::modified);
		};
		if (!ascending) {
			column = column.reversed();
		}
		final Comparator<FileEntry> foldersFirst = (a, b) -> Boolean.compare(b.directory(), a.directory());
		return foldersFirst.thenComparing(column).thenComparing(byName);
	}

	/**
	 * Compare two names as people do: without case, and the numbers by their value ("map2"
	 * before "map10"). Names equal so are ordered by their exact text, so the order is total.
	 * @param left  a name
	 * @param right another
	 * @return the order
	 */
	public static int compareNatural(final String left, final String right) {
		int ia = 0;
		int ib = 0;
		final int la = left.length();
		final int lb = right.length();
		while (ia < la && ib < lb) {
			final char ca = left.charAt(ia);
			final char cb = right.charAt(ib);
			if (Character.isDigit(ca) && Character.isDigit(cb)) {
				// compare the numbers: skip the leading zeros, the longer is bigger, else digit by digit
				int za = ia;
				while (za < la && left.charAt(za) == '0') {
					za++;
				}
				int zb = ib;
				while (zb < lb && right.charAt(zb) == '0') {
					zb++;
				}
				int ea = za;
				while (ea < la && Character.isDigit(left.charAt(ea))) {
					ea++;
				}
				int eb = zb;
				while (eb < lb && Character.isDigit(right.charAt(eb))) {
					eb++;
				}
				final int lengthA = ea - za;
				final int lengthB = eb - zb;
				if (lengthA != lengthB) {
					return Integer.compare(lengthA, lengthB);
				}
				for (int iii = 0; iii < lengthA; iii++) {
					final int diff = left.charAt(za + iii) - right.charAt(zb + iii);
					if (diff != 0) {
						return diff;
					}
				}
				ia = ea;
				ib = eb;
				continue;
			}
			final int diff = Character.compare(Character.toLowerCase(ca), Character.toLowerCase(cb));
			if (diff != 0) {
				return diff;
			}
			ia++;
			ib++;
		}
		if (ia < la || ib < lb) {
			return Integer.compare(la - ia, lb - ib);
		}
		return left.compareTo(right);
	}
}
