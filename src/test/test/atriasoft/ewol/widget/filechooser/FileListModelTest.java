package test.atriasoft.ewol.widget.filechooser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.widget.meta.filechooser.DirectoryListing;
import org.atriasoft.ewol.widget.meta.filechooser.FileEntry;
import org.atriasoft.ewol.widget.meta.filechooser.FileKind;
import org.atriasoft.ewol.widget.meta.filechooser.FileList;
import org.atriasoft.ewol.widget.meta.filechooser.FileListModel;
import org.atriasoft.ewol.widget.meta.filechooser.FileListModel.SortKey;
import org.atriasoft.ewol.widget.meta.filechooser.FileTypeFilter;
import org.atriasoft.ewol.widget.meta.TypeAhead;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The list of the file chooser: a folder read once, then shown hidden or not, filtered by type
 * and by the search text, folders first, sorted in memory; type-ahead jumps to a name.
 */
class FileListModelTest {
	private static final Path DIR = Path.of("/data");

	private static FileEntry file(final String name, final long size, final long modified) {
		return FileEntry.of(DIR.resolve(name), false, size, modified);
	}

	private static FileEntry folder(final String name, final long modified) {
		return FileEntry.of(DIR.resolve(name), true, 0, modified);
	}

	private static List<String> names(final FileListModel model) {
		final List<String> out = new ArrayList<>();
		for (final FileEntry entry : model.visible()) {
			out.add(entry.name());
		}
		return out;
	}

	private static FileListModel sample() {
		final FileListModel model = new FileListModel();
		model.setEntries(List.of( //
				file("map10.emap", 300, 5), //
				file("Map2.emap", 100, 9), //
				folder("zeta", 1), //
				file(".hidden", 5, 2), //
				folder("Alpha", 3), //
				file("notes.txt", 200, 7), //
				folder(".config", 4)));
		return model;
	}

	@Test
	void foldersComeFirstThenNamesInNaturalOrder() {
		assertEquals(List.of("Alpha", "zeta", "Map2.emap", "map10.emap", "notes.txt"), names(sample()));
	}

	@Test
	void theRowOfAPathFollowsTheShownList() {
		final FileListModel model = sample();
		assertEquals(2, model.indexOf(DIR.resolve("Map2.emap")));
		assertTrue(model.contains(DIR.resolve("notes.txt")));
		assertEquals(-1, model.indexOf(DIR.resolve(".hidden")));
		assertFalse(model.contains(DIR.resolve(".hidden")));
		assertEquals(-1, model.indexOf(null));
		assertFalse(model.contains(null));
		model.setQuery("map");
		assertEquals(0, model.indexOf(DIR.resolve("Map2.emap")));
		assertFalse(model.contains(DIR.resolve("notes.txt")));
		model.setSort(SortKey.SIZE, false);
		assertEquals(0, model.indexOf(DIR.resolve("map10.emap")));
		assertEquals(1, model.indexOf(DIR.resolve("Map2.emap")));
		model.setShowHidden(true);
		model.setQuery("");
		for (int iii = 0; iii < model.size(); iii++) {
			assertEquals(iii, model.indexOf(model.get(iii).path()));
		}
	}

	@Test
	void hiddenEntriesShowOnDemand() {
		final FileListModel model = sample();
		model.setShowHidden(true);
		assertEquals(List.of(".config", "Alpha", "zeta", ".hidden", "Map2.emap", "map10.emap", "notes.txt"),
				names(model));
	}

	@Test
	void sortsBySizeAndDateAndTurnsTheOrderOver() {
		final FileListModel model = sample();
		model.toggleSort(SortKey.SIZE);
		// a new size column starts with the biggest; folders stay first
		assertEquals(List.of("Alpha", "zeta", "map10.emap", "notes.txt", "Map2.emap"), names(model));
		model.toggleSort(SortKey.SIZE);
		assertEquals(List.of("Alpha", "zeta", "Map2.emap", "notes.txt", "map10.emap"), names(model));
		model.setSort(SortKey.MODIFIED, false);
		assertEquals(List.of("Alpha", "zeta", "Map2.emap", "notes.txt", "map10.emap"), names(model));
		model.setSort(SortKey.MODIFIED, true);
		assertEquals(List.of("zeta", "Alpha", "map10.emap", "notes.txt", "Map2.emap"), names(model));
		model.toggleSort(SortKey.NAME);
		assertTrue(model.isAscending());
	}

	@Test
	void theTypeFilterKeepsTheFolders() {
		final FileListModel model = sample();
		model.setFilter(FileTypeFilter.of("Maps", "*.EMAP"));
		assertEquals(List.of("Alpha", "zeta", "Map2.emap", "map10.emap"), names(model));
		model.setFoldersOnly(true);
		assertEquals(List.of("Alpha", "zeta"), names(model));
	}

	@Test
	void theFilesOnlyHideTheFolders() {
		final FileListModel model = sample();
		model.setFilesOnly(true);
		assertEquals(List.of("Map2.emap", "map10.emap", "notes.txt"), names(model));
		model.setFilesOnly(false);
		assertEquals(List.of("Alpha", "zeta", "Map2.emap", "map10.emap", "notes.txt"), names(model));
	}

	@Test
	void filesOnlyAndFoldersOnlyExcludeEachOther() {
		final FileListModel model = sample();
		model.setFoldersOnly(true);
		assertEquals(List.of("Alpha", "zeta"), names(model));
		model.setFilesOnly(true);
		assertTrue(model.isFilesOnly());
		assertFalse(model.isFoldersOnly());
		assertEquals(List.of("Map2.emap", "map10.emap", "notes.txt"), names(model));
		model.setFoldersOnly(true);
		assertTrue(model.isFoldersOnly());
		assertFalse(model.isFilesOnly());
		assertEquals(List.of("Alpha", "zeta"), names(model));
		model.setFoldersOnly(false);
		assertEquals(5, model.size());
	}

	@Test
	void filesOnlyKeepsTheSearchAndTheTypeFilter() {
		final FileListModel model = sample();
		model.setFilesOnly(true);
		model.setQuery("map");
		assertEquals(List.of("Map2.emap", "map10.emap"), names(model));
		model.setQuery("a");
		assertEquals(List.of("Map2.emap", "map10.emap"), names(model));
		model.setQuery("");
		model.setFilter(FileTypeFilter.of("Text", "*.txt"));
		assertEquals(List.of("notes.txt"), names(model));
		model.setShowHidden(true);
		assertEquals(List.of("notes.txt"), names(model));
	}

	@Test
	void theEmptyStateTellsWhyNothingIsShown() {
		final FileListModel model = sample();
		model.setFilesOnly(true);
		assertEquals(FileList.EmptyReason.ERROR, FileList.emptyReason(model, "denied"));
		model.setQuery("zzz");
		assertEquals(FileList.EmptyReason.NO_MATCH, FileList.emptyReason(model, null));
		model.setQuery("");
		model.setFilter(FileTypeFilter.of("Pictures", "*.png"));
		// a type filter hides the files: the type is the reason, not the lack of files
		assertEquals(FileList.EmptyReason.NO_FILE_OF_TYPE, FileList.emptyReason(model, null));
		model.setFilter(FileTypeFilter.ALL);
		model.setEntries(List.of(folder("Alpha", 3)));
		assertEquals(FileList.EmptyReason.NO_FILE, FileList.emptyReason(model, null));
		model.setFilesOnly(false);
		model.setFoldersOnly(true);
		model.setEntries(List.of(file("notes.txt", 200, 7)));
		assertEquals(FileList.EmptyReason.NO_FOLDER, FileList.emptyReason(model, null));
		model.setEntries(List.of());
		assertEquals(FileList.EmptyReason.FOLDER_EMPTY, FileList.emptyReason(model, null));
	}

	@Test
	void theSearchTextFiltersFoldersAndFiles() {
		final FileListModel model = sample();
		model.setQuery("  A ");
		assertEquals(List.of("Alpha", "zeta", "Map2.emap", "map10.emap"), names(model));
		model.setQuery("map1");
		assertEquals(List.of("map10.emap"), names(model));
		model.setQuery("nothing");
		assertEquals(0, model.size());
		assertFalse(model.isFolderEmpty());
	}

	@Test
	void anEmptyFolderIsToldFromANoMatch() {
		final FileListModel model = new FileListModel();
		model.setEntries(List.of(file(".only-hidden", 1, 1)));
		assertTrue(model.isFolderEmpty());
		model.setShowHidden(true);
		assertFalse(model.isFolderEmpty());
	}

	@Test
	void naturalOrder() {
		assertTrue(FileListModel.compareNatural("map2", "map10") < 0);
		assertTrue(FileListModel.compareNatural("Map2", "map10") < 0);
		assertTrue(FileListModel.compareNatural("a", "B") < 0);
		assertTrue(FileListModel.compareNatural("file007", "file7") != 0);
		assertTrue(FileListModel.compareNatural("x", "x1") < 0);
		assertEquals(0, FileListModel.compareNatural("same", "same"));
	}

	@Test
	void typeAheadFindsTheNextName() {
		final FileListModel model = sample();
		// Alpha, zeta, Map2.emap, map10.emap, notes.txt
		assertEquals(2, model.find("m", 0));
		assertEquals(3, model.find("m", 3));
		assertEquals(2, model.find("m", 4));
		assertEquals(3, model.find("MAP1", 0));
		assertEquals(-1, model.find("q", 0));
	}

	@Test
	void typeAheadMakesAWordThenCyclesOnARepeatedLetter() {
		final TypeAhead typeAhead = new TypeAhead();
		final long second = TypeAhead.RESET_NANOS;
		assertEquals(new TypeAhead.Query("m", true), typeAhead.type('m', 0));
		assertEquals(new TypeAhead.Query("ma", false), typeAhead.type('a', second / 2));
		assertEquals(new TypeAhead.Query("n", true), typeAhead.type('n', 3 * second));
		assertEquals(new TypeAhead.Query("n", true), typeAhead.type('n', 3 * second + 10));
		typeAhead.reset();
		assertEquals(new TypeAhead.Query("z", true), typeAhead.type('z', 3 * second + 20));
	}

	@Test
	void kindsAndDescriptions() {
		assertEquals(FileKind.IMAGE, FileKind.of("Photo.PNG", false));
		assertEquals(FileKind.CODE, FileKind.of("Main.java", false));
		assertEquals(FileKind.ARCHIVE, FileKind.of("a.tar.gz", false));
		assertEquals(FileKind.FILE, FileKind.of(".profile", false));
		assertEquals(FileKind.FOLDER, FileKind.of("pictures.png", true));
		assertEquals("PNG image", FileKind.IMAGE.describe("a.png"));
		assertEquals("Folder", FileKind.FOLDER.describe("x"));
		assertEquals("File", FileKind.FILE.describe("Makefile"));
	}

	@Test
	void aFolderIsReadOnceWithItsAttributes(@TempDir final Path dir) throws IOException {
		Files.createDirectory(dir.resolve("sub"));
		Files.writeString(dir.resolve("a.txt"), "12345");
		Files.writeString(dir.resolve(".secret"), "x");
		Files.setLastModifiedTime(dir.resolve("a.txt"), FileTime.fromMillis(1_000_000L));
		final DirectoryListing listing = DirectoryListing.read(dir);
		assertNull(listing.error());
		assertEquals(3, listing.entries().size());
		final FileListModel model = new FileListModel();
		model.setEntries(listing.entries());
		assertEquals(List.of("sub", "a.txt"), names(model));
		final FileEntry text = model.get(1);
		assertEquals(5, text.size());
		assertEquals(1_000_000L, text.modified());
		assertFalse(text.hidden());
		assertTrue(model.get(0).directory());
	}

	@Test
	void aMissingFolderGivesAnError(@TempDir final Path dir) {
		final DirectoryListing listing = DirectoryListing.read(dir.resolve("missing"));
		assertTrue(listing.failed());
		assertNotNull(listing.error());
		assertTrue(listing.entries().isEmpty());
	}
}
