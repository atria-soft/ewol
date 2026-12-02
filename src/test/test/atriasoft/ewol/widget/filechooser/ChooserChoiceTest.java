package test.atriasoft.ewol.widget.filechooser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.atriasoft.ewol.widget.meta.FileChooser.Mode;
import org.atriasoft.ewol.widget.meta.filechooser.ChooserChoice;
import org.atriasoft.ewol.widget.meta.filechooser.ChooserChoice.Action;
import org.atriasoft.ewol.widget.meta.filechooser.ChooserChoice.Outcome;
import org.atriasoft.ewol.widget.meta.filechooser.FileEntry;
import org.atriasoft.ewol.widget.meta.filechooser.FileTypeFilter;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * What the primary button of the file chooser does, headless: a typed name, a selection, the
 * mode, the extension of a saved name, replacing a file.
 */
class ChooserChoiceTest {
	private static final FileTypeFilter MAPS = FileTypeFilter.of("Maps", "*.emap");

	private static FileEntry file(final Path path) {
		return FileEntry.of(path, false, 10, 1);
	}

	private static FileEntry folder(final Path path) {
		return FileEntry.of(path, true, 0, 1);
	}

	@Test
	void aTypedFolderNameOpensItWhenOpeningAFile(@TempDir final Path dir) throws IOException {
		Files.createDirectories(dir.resolve("maps"));
		final Outcome outcome = ChooserChoice.decide(Mode.OPEN, true, dir, null, "maps", List.of(), null);
		assertEquals(Action.OPEN_FOLDER, outcome.action());
		assertEquals(dir.resolve("maps"), outcome.folder());
		assertTrue(outcome.clearName());
	}

	@Test
	void aTypedTextIsIgnoredWhenChoosingAFolder(@TempDir final Path dir) throws IOException {
		Files.createDirectories(dir.resolve("maps"));
		final Outcome outcome = ChooserChoice.decide(Mode.OPEN_FOLDER, false, dir, null, "maps", List.of(), null);
		assertEquals(Action.CHOOSE, outcome.action());
		assertEquals(List.of(dir), outcome.paths());
	}

	@Test
	void aFolderSelectedIsOpenedToOpenAFileAndChosenToChooseAFolder(@TempDir final Path dir) {
		final List<FileEntry> selection = List.of(folder(dir.resolve("maps")));
		final Outcome open = ChooserChoice.decide(Mode.OPEN, false, dir, null, "", selection, null);
		assertEquals(Action.OPEN_FOLDER, open.action());
		assertEquals(dir.resolve("maps"), open.folder());
		assertFalse(open.clearName());
		final Outcome chosen = ChooserChoice.decide(Mode.OPEN_FOLDER, false, dir, null, "", selection, null);
		assertEquals(Action.CHOOSE, chosen.action());
		assertEquals(List.of(dir.resolve("maps")), chosen.paths());
		// files selected with folders are not folders to choose
		final Outcome mixed = ChooserChoice.decide(Mode.OPEN_FOLDER, false, dir, null, "",
				List.of(file(dir.resolve("a.emap")), folder(dir.resolve("b")), folder(dir.resolve("c"))), null);
		assertEquals(List.of(dir.resolve("b"), dir.resolve("c")), mixed.paths());
	}

	@Test
	void theFolderShownIsChosenWhenNoFolderIsSelected(@TempDir final Path dir) {
		// after going up, nothing is selected in folder mode: the folder shown is the one chosen
		final Outcome outcome = ChooserChoice.decide(Mode.OPEN_FOLDER, false, dir, null, "", List.of(), null);
		assertEquals(Action.CHOOSE, outcome.action());
		assertEquals(List.of(dir), outcome.paths());
	}

	@Test
	void filesSelectedAreOpenedAndNothingSelectedDoesNothing(@TempDir final Path dir) {
		final List<FileEntry> selection = List.of(file(dir.resolve("a.emap")), folder(dir.resolve("b")),
				file(dir.resolve("c.emap")));
		final Outcome outcome = ChooserChoice.decide(Mode.OPEN, false, dir, null, "ignored", selection, null);
		assertEquals(Action.CHOOSE, outcome.action());
		assertEquals(List.of(dir.resolve("a.emap"), dir.resolve("c.emap")), outcome.paths());
		assertEquals(Action.NOTHING, ChooserChoice.decide(Mode.OPEN, false, dir, null, "", List.of(), null).action());
	}

	@Test
	void theLegacyDialogAddsItsExtensionEvenWithAllFiles(@TempDir final Path dir) {
		final FileTypeFilter legacy = ChooserChoice.extensionFilter(Mode.OPEN, true, FileTypeFilter.ALL, ".mapFactory");
		final Outcome typed = ChooserChoice.decide(Mode.OPEN, true, dir, null, "level", List.of(), legacy);
		assertEquals(List.of(dir.resolve("level.mapFactory")), typed.paths());
		final Outcome kept = ChooserChoice.decide(Mode.OPEN, true, dir, null, "level.mapFactory", List.of(), legacy);
		assertEquals(List.of(dir.resolve("level.mapFactory")), kept.paths());
		// the type chosen wins over the legacy extension
		assertEquals(MAPS, ChooserChoice.extensionFilter(Mode.OPEN, true, MAPS, ".mapFactory"));
		// the modern open dialog (no name field) and the folder dialog take no extension
		assertNull(ChooserChoice.extensionFilter(Mode.OPEN, false, MAPS, ".mapFactory"));
		assertNull(ChooserChoice.extensionFilter(Mode.OPEN_FOLDER, true, MAPS, ".mapFactory"));
		assertNull(ChooserChoice.extensionFilter(Mode.OPEN, true, FileTypeFilter.ALL, null));
		// to save, the type chosen
		assertEquals(MAPS, ChooserChoice.extensionFilter(Mode.SAVE, true, MAPS, null));
	}

	@Test
	void theTypedNameOfTheSelectedFileOpensIt(@TempDir final Path dir) {
		final Path selected = dir.resolve("valley.emap");
		final Outcome outcome = ChooserChoice.decide(Mode.OPEN, true, dir, null, "valley.emap", List.of(file(selected)),
				MAPS);
		assertEquals(List.of(selected), outcome.paths());
	}

	@Test
	void savingANewNameTakesTheExtensionOfTheType(@TempDir final Path dir) {
		final Outcome outcome = ChooserChoice.decide(Mode.SAVE, true, dir, null, "valley", List.of(), MAPS);
		assertEquals(Action.CHOOSE, outcome.action());
		assertEquals(List.of(dir.resolve("valley.emap")), outcome.paths());
	}

	@Test
	void savingOverAFileOrALinkAsksFirst(@TempDir final Path dir) throws IOException {
		Files.writeString(dir.resolve("valley.emap"), "x");
		final Outcome existing = ChooserChoice.decide(Mode.SAVE, true, dir, null, "valley", List.of(), MAPS);
		assertEquals(Action.ASK_REPLACE, existing.action());
		assertEquals(List.of(dir.resolve("valley.emap")), existing.paths());
		Files.createSymbolicLink(dir.resolve("broken.emap"), dir.resolve("gone.emap"));
		final Outcome broken = ChooserChoice.decide(Mode.SAVE, true, dir, null, "broken.emap", List.of(), MAPS);
		assertEquals(Action.ASK_REPLACE, broken.action());
		assertEquals(List.of(dir.resolve("broken.emap")), broken.paths());
	}

	@Test
	void savingInAFolder(@TempDir final Path dir) throws IOException {
		Files.createDirectories(dir.resolve("maps"));
		final Outcome typedFolder = ChooserChoice.decide(Mode.SAVE, true, dir, null, "maps", List.of(), MAPS);
		assertEquals(Action.OPEN_FOLDER, typedFolder.action());
		assertTrue(typedFolder.clearName());
		final Outcome selectedFolder = ChooserChoice.decide(Mode.SAVE, true, dir, null, " ",
				List.of(folder(dir.resolve("maps"))), MAPS);
		assertEquals(Action.OPEN_FOLDER, selectedFolder.action());
		assertEquals(dir.resolve("maps"), selectedFolder.folder());
		assertEquals(Action.NOTHING, ChooserChoice.decide(Mode.SAVE, true, dir, null, "", List.of(), MAPS).action());
		final Outcome missing = ChooserChoice.decide(Mode.SAVE, true, dir, null, "nope/valley", List.of(), MAPS);
		assertEquals(Action.ERROR, missing.action());
		assertEquals("The folder “nope” does not exist", missing.error());
		final Outcome home = ChooserChoice.decide(Mode.SAVE, true, dir.resolve("maps"), dir, "~/valley", List.of(),
				MAPS);
		assertEquals(List.of(dir.resolve("valley.emap")), home.paths());
	}
}
