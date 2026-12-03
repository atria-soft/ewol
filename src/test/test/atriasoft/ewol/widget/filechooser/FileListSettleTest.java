package test.atriasoft.ewol.widget.filechooser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.widget.meta.filechooser.DirectoryListing;
import org.atriasoft.ewol.widget.meta.filechooser.FileEntry;
import org.atriasoft.ewol.widget.meta.filechooser.FileList;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The file list tells when its selection settled: at once for a selection made by the code (or a
 * click), after a still time when the keyboard moves it row by row; and the files-only mode.
 */
class FileListSettleTest {
	private static final Path DIR = Path.of("/data");

	/** Gives the tests the timing of the settle. */
	private static final class Probe extends FileList {
		final List<String> selected = new ArrayList<>();
		final List<String> settled = new ArrayList<>();

		Probe() {
			this.signalSelect.connect(entry -> this.selected.add(entry == null ? null : entry.name()));
			this.signalSettle.connect(entry -> this.settled.add(entry == null ? null : entry.name()));
			setListing(new DirectoryListing(DIR, List.of( //
					FileEntry.of(DIR.resolve("a.emf"), false, 1, 1), //
					FileEntry.of(DIR.resolve("b.emf"), false, 1, 1), //
					FileEntry.of(DIR.resolve("c.emf"), false, 1, 1), //
					FileEntry.of(DIR.resolve("sub"), true, 0, 1)), null));
		}

		void tick(final float seconds) {
			settleTick(seconds);
		}

		boolean settling() {
			return isSettling();
		}

		boolean key(final KeyKeyboard type) {
			return systemEventEntry(new EntrySystem(type, KeyStatus.down, new KeySpecial(), null));
		}
	}

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void aSelectionMadeByTheCodeSettlesAtOnce() {
		final Probe list = new Probe();
		list.select(DIR.resolve("b.emf"));
		assertEquals(List.of("b.emf"), list.selected);
		assertEquals(List.of("b.emf"), list.settled);
		assertFalse(list.settling());
	}

	@Test
	void theKeyboardSettlesOnceItIsStill() {
		final Probe list = new Probe();
		// folders first: "sub", then the files
		assertTrue(list.key(KeyKeyboard.DOWN));
		assertTrue(list.key(KeyKeyboard.DOWN));
		assertTrue(list.key(KeyKeyboard.DOWN));
		// every row reached is selected, none is settled while the keys keep coming
		assertEquals(List.of("sub", "a.emf", "b.emf"), list.selected);
		assertEquals(List.of(), list.settled);
		assertTrue(list.settling());
		list.tick(FileList.SETTLE_DELAY * 0.5f);
		assertEquals(List.of(), list.settled);
		// another key restarts the wait
		list.key(KeyKeyboard.UP);
		list.tick(FileList.SETTLE_DELAY * 0.5f);
		assertEquals(List.of(), list.settled);
		list.tick(FileList.SETTLE_DELAY * 0.6f);
		assertEquals(List.of("a.emf"), list.settled);
		assertFalse(list.settling());
		// nothing more is told
		list.tick(1.0f);
		assertEquals(List.of("a.emf"), list.settled);
	}

	@Test
	void aSelectionByTheCodeCancelsTheWaitOfTheKeyboard() {
		final Probe list = new Probe();
		list.key(KeyKeyboard.DOWN);
		list.select(DIR.resolve("c.emf"));
		assertEquals(List.of("c.emf"), list.settled);
		list.tick(1.0f);
		assertEquals(List.of("c.emf"), list.settled);
	}

	@Test
	void filesOnlyHidesTheFoldersOfTheList() {
		final Probe list = new Probe();
		assertEquals(4, list.getModel().size());
		list.setFilesOnly(true);
		assertEquals(3, list.getModel().size());
		assertTrue(list.getModel().isFilesOnly());
		list.setFoldersOnly(true);
		assertFalse(list.getModel().isFilesOnly());
		assertEquals(1, list.getModel().size());
	}
}
