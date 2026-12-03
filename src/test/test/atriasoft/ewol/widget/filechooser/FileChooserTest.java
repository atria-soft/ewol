package test.atriasoft.ewol.widget.filechooser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.esignal.Connection;
import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.widget.Entry;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The dialog itself, headless: the legacy API keeps its meaning, each mode has its words, the
 * primary button chooses what is shown.
 */
class FileChooserTest {
	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@Test
	void theLegacyApiStays() {
		final FileChooser chooser = FileChooser.create().title("Open Project").validateLabel("Open")
				.filterExtension(".mapFactory");
		assertEquals("Open Project", chooser.getPropertyLabelTitle());
		assertEquals("Open Project", chooser.getPropertyTitle());
		assertEquals("Open", chooser.getPropertyLabelValidate());
		assertEquals(".mapFactory", chooser.getPropertyFilterExtension());
		assertEquals(FileChooser.Mode.OPEN, chooser.getMode());
		chooser.directoryOnly(true);
		assertTrue(chooser.isPropertyDirectoryOnly());
		assertEquals(FileChooser.Mode.OPEN_FOLDER, chooser.getMode());
		chooser.setPropertyDirectoryOnly(false);
		assertFalse(chooser.isPropertyDirectoryOnly());
		assertEquals(FileChooser.Mode.OPEN, chooser.getMode());
		chooser.cancelLabel("Close");
		assertEquals("Close", chooser.getPropertyLabelCancel());
	}

	@Test
	void eachModeHasItsWords() {
		assertEquals("Open File", FileChooser.open().getPropertyLabelTitle());
		assertEquals("Open", FileChooser.open().getPropertyLabelValidate());
		assertEquals("Select Folder", FileChooser.openFolder().getPropertyLabelTitle());
		assertEquals("Select", FileChooser.openFolder().getPropertyLabelValidate());
		assertEquals("Save File", FileChooser.save().getPropertyLabelTitle());
		assertEquals("Save", FileChooser.save().getPropertyLabelValidate());
		// a label set by the application survives a change of mode
		assertEquals("Export", FileChooser.save().validateLabel("Export").mode(FileChooser.Mode.SAVE)
				.getPropertyLabelValidate());
	}

	@Test
	void theFolderIsReadWhenTheDialogIsShown(@TempDir final Path dir) throws IOException {
		Files.createDirectories(dir.resolve("maps"));
		Files.writeString(dir.resolve("maps/valley.emap"), "x");
		final FileChooser chooser = FileChooser.save().path(dir.resolve("maps")).file("valley.emap");
		assertEquals(dir.resolve("maps").toString(), chooser.getPropertyPath());
		assertEquals(dir.resolve("maps/valley.emap").toString(), chooser.getFullPath());
		chooser.onGetFocus();
		assertEquals(dir.resolve("maps").toString(), chooser.getPropertyPath());
		assertEquals("valley.emap", chooser.getPropertyFile());
		chooser.showHidden(true);
		assertTrue(chooser.isShowHidden());
		chooser.showHidden(false);
		chooser.showPreview(true);
		assertTrue(chooser.isShowPreview());
		chooser.showPreview(false);
		assertFalse(chooser.isShowPreview());
	}

	@Test
	void theFolderShownAfterGoingUpIsTheFolderChosen(@TempDir final Path dir) throws IOException {
		Files.createDirectories(dir.resolve("maps/valley"));
		final FileChooser chooser = FileChooser.openFolder().path(dir.resolve("maps/valley"));
		chooser.onGetFocus();
		final List<Path> chosen = new ArrayList<>();
		final Connection connection = chooser.signalValidatePaths.connect(chosen::addAll);
		chooser.goUp();
		assertEquals(dir.resolve("maps").toString(), chooser.getPropertyPath());
		// the folder left is not selected: Select gives the folder shown, not "valley"
		chooser.validate();
		assertEquals(List.of(dir.resolve("maps")), chosen);
		connection.close();
	}

	@Test
	void goingUpToOpenAFileSelectsTheFolderLeft(@TempDir final Path dir) throws IOException {
		Files.createDirectories(dir.resolve("maps/valley"));
		final FileChooser chooser = FileChooser.open().path(dir.resolve("maps/valley"));
		chooser.onGetFocus();
		chooser.goUp();
		assertEquals(dir.resolve("maps").toString(), chooser.getPropertyPath());
		// the folder left is selected, to find one's way: Open goes back in
		chooser.validate();
		assertEquals(dir.resolve("maps/valley").toString(), chooser.getPropertyPath());
	}

	@Test
	void theLegacyDialogAddsItsExtensionToATypedName(@TempDir final Path dir) {
		final FileChooser chooser = FileChooser.create().filterExtension(".mapFactory").path(dir).file("level");
		chooser.onGetFocus();
		final List<Path> chosen = new ArrayList<>();
		final Connection connection = chooser.signalValidatePaths.connect(chosen::addAll);
		chooser.validate();
		assertEquals(List.of(dir.resolve("level.mapFactory")), chosen);
		connection.close();
	}

	@Test
	void enterInTheNameFieldOfASaveDialogValidatesOnce(@TempDir final Path dir) throws ReflectiveOperationException {
		final FileChooser chooser = FileChooser.save().path(dir).file("level.emap");
		chooser.onGetFocus();
		final List<Path> chosen = new ArrayList<>();
		final Connection validated = chooser.signalValidatePaths.connect(chosen::addAll);
		final java.lang.reflect.Field one = FileChooser.class.getDeclaredField("nameEntry");
		one.setAccessible(true);
		final Entry name = (Entry) one.get(chooser);
		name.keepFocus();
		assertTrue(name.systemEventEntry(new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r')));
		assertEquals(List.of(dir.resolve("level.emap")), chosen);
		validated.close();
	}

	@Test
	void escapeCancelsAndEnterValidatesWithTheKeysOfTheDialog(@TempDir final Path dir) {
		final FileChooser chooser = FileChooser.save().path(dir).file("level.emap");
		chooser.onGetFocus();
		final List<Path> chosen = new ArrayList<>();
		final int[] cancelled = new int[1];
		final Connection validated = chooser.signalValidatePaths.connect(chosen::addAll);
		final Connection cancel = chooser.signalCancel.connect(() -> cancelled[0]++);
		// Enter in the name field validates
		assertTrue(chooser.systemEventEntry(new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r')));
		assertEquals(List.of(dir.resolve("level.emap")), chosen);
		assertEquals(0, cancelled[0]);
		// the chooser is closed: a late key does nothing more
		assertFalse(chooser.systemEventEntry(new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r')));
		assertEquals(1, chosen.size());
		// Escape cancels
		final FileChooser other = FileChooser.save().path(dir).file("level.emap");
		other.onGetFocus();
		final Connection otherCancel = other.signalCancel.connect(() -> cancelled[0]++);
		assertTrue(other.systemEventEntry(new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), (char) 0x1B)));
		assertEquals(1, cancelled[0]);
		assertTrue(other.getDefaultButton() != null);
		otherCancel.close();
		validated.close();
		cancel.close();
	}
}
