package test.atriasoft.ewol.widget.filechooser;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.event.EntrySystem;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.TestAccess;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import test.atriasoft.ewol.EwolTestContext;
import test.atriasoft.ewol.UserInput;
import org.atriasoft.ewol.internal.WidgetInternals;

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
		final FileChooser chooser = FileChooser.create().title("Open Project").confirmLabel("Open")
				.filterExtension(".mapFactory");
		assertEquals("Open Project", chooser.getTitle());
		assertEquals("Open Project", chooser.getTitle());
		assertEquals("Open", chooser.getConfirmLabel());
		assertEquals(".mapFactory", chooser.getFilterExtension());
		assertEquals(FileChooser.Mode.OPEN, chooser.getMode());
		chooser.directoryOnly(true);
		assertTrue(chooser.isDirectoryOnly());
		assertEquals(FileChooser.Mode.OPEN_FOLDER, chooser.getMode());
		chooser.setDirectoryOnly(false);
		assertFalse(chooser.isDirectoryOnly());
		assertEquals(FileChooser.Mode.OPEN, chooser.getMode());
		chooser.cancelLabel("Close");
		assertEquals("Close", chooser.getCancelLabel());
	}

	@Test
	void eachModeHasItsWords() {
		assertEquals("Open File", FileChooser.open().getTitle());
		assertEquals("Open", FileChooser.open().getConfirmLabel());
		assertEquals("Select Folder", FileChooser.openFolder().getTitle());
		assertEquals("Select", FileChooser.openFolder().getConfirmLabel());
		assertEquals("Save File", FileChooser.save().getTitle());
		assertEquals("Save", FileChooser.save().getConfirmLabel());
		// a label set by the application survives a change of mode
		assertEquals("Export", FileChooser.save().confirmLabel("Export").mode(FileChooser.Mode.SAVE)
				.getConfirmLabel());
	}

	@Test
	void theFolderIsReadWhenTheDialogIsShown(@TempDir final Path dir) throws IOException {
		Files.createDirectories(dir.resolve("maps"));
		Files.writeString(dir.resolve("maps/valley.emap"), "x");
		final FileChooser chooser = FileChooser.save().path(dir.resolve("maps")).file("valley.emap");
		assertEquals(dir.resolve("maps").toString(), chooser.getPath());
		assertEquals(dir.resolve("maps/valley.emap").toString(), chooser.getFullPath());
		chooser.show(EwolTestContext.window());
		TestAccess.onGetFocus(chooser);
		assertEquals(dir.resolve("maps").toString(), chooser.getPath());
		assertEquals("valley.emap", chooser.getFile());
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
		chooser.show(EwolTestContext.window());
		TestAccess.onGetFocus(chooser);
		final List<Path> chosen = new ArrayList<>();
		chooser.onConfirmAll(chosen::addAll);
		chooser.goUp();
		assertEquals(dir.resolve("maps").toString(), chooser.getPath());
		// the folder left is not selected: Select gives the folder shown, not "valley"
		chooser.validate();
		assertEquals(List.of(dir.resolve("maps")), chosen);
	}

	@Test
	void goingUpToOpenAFileSelectsTheFolderLeft(@TempDir final Path dir) throws IOException {
		Files.createDirectories(dir.resolve("maps/valley"));
		final FileChooser chooser = FileChooser.open().path(dir.resolve("maps/valley"));
		chooser.show(EwolTestContext.window());
		TestAccess.onGetFocus(chooser);
		chooser.goUp();
		assertEquals(dir.resolve("maps").toString(), chooser.getPath());
		// the folder left is selected, to find one's way: Open goes back in
		chooser.validate();
		assertEquals(dir.resolve("maps/valley").toString(), chooser.getPath());
	}

	@Test
	void theLegacyDialogAddsItsExtensionToATypedName(@TempDir final Path dir) {
		final FileChooser chooser = FileChooser.create().filterExtension(".mapFactory").path(dir).file("level");
		chooser.show(EwolTestContext.window());
		TestAccess.onGetFocus(chooser);
		final List<Path> chosen = new ArrayList<>();
		chooser.onConfirmAll(chosen::addAll);
		chooser.validate();
		assertEquals(List.of(dir.resolve("level.mapFactory")), chosen);
	}

	private static Button buttonOf(final FileChooser chooser, final String field) throws ReflectiveOperationException {
		final java.lang.reflect.Field one = FileChooser.class.getDeclaredField(field);
		one.setAccessible(true);
		return (Button) one.get(chooser);
	}

	@Test
	void theIconOnlyButtonsOfTheToolBarHaveTheirTooltip() throws ReflectiveOperationException {
		final FileChooser chooser = FileChooser.open();
		assertEquals(FileChooser.TIP_BACK, buttonOf(chooser, "backButton").getTooltip());
		assertEquals(FileChooser.TIP_FORWARD, buttonOf(chooser, "forwardButton").getTooltip());
		assertEquals(FileChooser.TIP_UP, buttonOf(chooser, "upButton").getTooltip());
		assertEquals(FileChooser.TIP_NEW_FOLDER, buttonOf(chooser, "newFolderButton").getTooltip());
		assertEquals(FileChooser.TIP_HIDDEN, buttonOf(chooser, "hiddenButton").getTooltip());
		assertEquals(FileChooser.TIP_PREVIEW, buttonOf(chooser, "previewButton").getTooltip());
		// the buttons with a word on them need none
		assertEquals(null, buttonOf(chooser, "cancelButton").getTooltip());
		assertEquals(null, buttonOf(chooser, "validateButton").getTooltip());
	}

	private static TextField entryOf(final FileChooser chooser, final String field) throws ReflectiveOperationException {
		final java.lang.reflect.Field one = FileChooser.class.getDeclaredField(field);
		one.setAccessible(true);
		return (TextField) one.get(chooser);
	}

	private static boolean enter(final TextField entry) {
		return WidgetInternals.systemEventEntry(entry, new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r'));
	}

	@Test
	void enterInTheNameFieldOfASaveDialogValidatesOnceThroughThePrimaryButton(@TempDir final Path dir)
			throws ReflectiveOperationException {
		final FileChooser chooser = FileChooser.save().path(dir).file("level.emap");
		chooser.show(EwolTestContext.window());
		TestAccess.onGetFocus(chooser);
		final List<Path> chosen = new ArrayList<>();
		chooser.onConfirmAll(chosen::addAll);
		final TextField name = entryOf(chooser, "nameEntry");
		name.requestFocus();
		// the entry only passes Enter on: the field has no wiring of its own, the primary button validates
		name.setSubmitPassesToDialog(false);
		assertTrue(enter(name));
		assertTrue(chosen.isEmpty());
		name.setSubmitPassesToDialog(true);
		assertTrue(enter(name));
		assertEquals(List.of(dir.resolve("level.emap")), chosen);
	}

	@Test
	void enterInThePathFieldGoesToTheFolderAndValidatesNothing(@TempDir final Path dir) throws Exception {
		Files.createDirectories(dir.resolve("maps"));
		final FileChooser chooser = FileChooser.save().path(dir).file("level.emap");
		chooser.show(EwolTestContext.window());
		TestAccess.onGetFocus(chooser);
		final List<Path> chosen = new ArrayList<>();
		chooser.onConfirmAll(chosen::addAll);
		final java.lang.reflect.Method start = FileChooser.class.getDeclaredMethod("startPathEdit");
		start.setAccessible(true);
		final TextField path = entryOf(chooser, "pathEntry");
		// a folder: the chooser goes there, nothing is saved
		start.invoke(chooser);
		path.setText(dir.resolve("maps").toString());
		assertTrue(enter(path));
		assertEquals(dir.resolve("maps").toString(), chooser.getPath());
		assertTrue(chosen.isEmpty());
		// a folder that does not exist: an error, nothing is saved
		start.invoke(chooser);
		path.setText(dir.resolve("nope").toString());
		assertTrue(enter(path));
		assertEquals(dir.resolve("maps").toString(), chooser.getPath());
		assertTrue(chosen.isEmpty());
	}

	@Test
	void enterInTheSearchFieldJumpsToTheMatchAndValidatesNothing(@TempDir final Path dir) throws Exception {
		Files.writeString(dir.resolve("level.emap"), "x");
		Files.writeString(dir.resolve("other.emap"), "x");
		final FileChooser chooser = FileChooser.open().path(dir);
		chooser.show(EwolTestContext.window());
		TestAccess.onGetFocus(chooser);
		final List<Path> chosen = new ArrayList<>();
		chooser.onConfirmAll(chosen::addAll);
		final TextField search = entryOf(chooser, "searchEntry");
		search.requestFocus();
		UserInput.type(search, 'l');
		UserInput.type(search, 'e');
		UserInput.type(search, 'v');
		assertEquals("lev", search.getText());
		assertTrue(enter(search));
		assertTrue(chosen.isEmpty());
		assertEquals(dir.toString(), chooser.getPath());
	}

	@Test
	void escapeCancelsAndEnterValidatesWithTheKeysOfTheDialog(@TempDir final Path dir) {
		final FileChooser chooser = FileChooser.save().path(dir).file("level.emap");
		chooser.show(EwolTestContext.window());
		TestAccess.onGetFocus(chooser);
		final List<Path> chosen = new ArrayList<>();
		final int[] cancelled = new int[1];
		chooser.onConfirmAll(chosen::addAll);
		chooser.onCancel(() -> cancelled[0]++);
		// Enter in the name field validates
		assertTrue(WidgetInternals.systemEventEntry(chooser, new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r')));
		assertEquals(List.of(dir.resolve("level.emap")), chosen);
		assertEquals(0, cancelled[0]);
		// the chooser is closed: a late key does nothing more
		assertFalse(WidgetInternals.systemEventEntry(chooser, new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), '\r')));
		assertEquals(1, chosen.size());
		// Escape cancels
		final FileChooser other = FileChooser.save().path(dir).file("level.emap");
		other.show(EwolTestContext.window());
		TestAccess.onGetFocus(other);
		other.onCancel(() -> cancelled[0]++);
		assertTrue(WidgetInternals.systemEventEntry(other, new EntrySystem(KeyKeyboard.CHARACTER, KeyStatus.down, new KeySpecial(), (char) 0x1B)));
		assertEquals(1, cancelled[0]);
		assertTrue(other.getPrimaryButton() != null);
	}

	@Test
	void aNullPathIsRefusedAndTheDefaultFolderStays() {
		final FileChooser chooser = FileChooser.create();
		final String defaultFolder = chooser.getPath();
		assertThrows(IllegalArgumentException.class, () -> chooser.path((String) null));
		assertThrows(IllegalArgumentException.class, () -> chooser.path((Path) null));
		// without a path: the last folder chosen during the run, else the home folder
		assertEquals(defaultFolder, chooser.getPath());
		assertEquals(FileChooser.create().getPath(), chooser.getPath());
	}
}
