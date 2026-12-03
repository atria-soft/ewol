package test.atriasoft.ewol.widget;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import org.atriasoft.etk.Color;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Dialog;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.meta.ColorPickerDialog;
import org.atriasoft.ewol.widget.meta.FileChooser;
import org.atriasoft.ewol.widget.meta.filechooser.DirectoryListing;
import org.atriasoft.ewol.widget.meta.filechooser.FileFormat;
import org.atriasoft.ewol.widget.meta.filechooser.FileKind;
import org.atriasoft.ewol.widget.meta.filechooser.FileTypeFilter;
import org.atriasoft.ewol.widget.meta.filechooser.PathCrumb;
import org.atriasoft.ewol.widget.meta.filechooser.Place;
import org.atriasoft.ewol.widget.meta.filechooser.SaveTarget;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import test.atriasoft.ewol.EwolTestContext;

/**
 * The texts of the widgets of ewol come in the language of {@link ETranslate}: the file chooser, its dates and
 * sizes, and the color picker, in French and in English.
 */
class BuiltInTranslationTest {
	private static final ZoneId ZONE = ZoneId.of("UTC");
	private static final ZonedDateTime NOW = ZonedDateTime.of(2026, 12, 3, 12, 0, 0, 0, ZONE);

	@BeforeAll
	static void setUpClass() {
		EwolTestContext.init();
	}

	@AfterEach
	void backToTheDefault() {
		ETranslate.setLanguage(null);
	}

	private static long at(final int year, final int month, final int day, final int hour, final int minute) {
		return ZonedDateTime.of(year, month, day, hour, minute, 0, 0, ZONE).toInstant().toEpochMilli();
	}

	private static Object field(final Object owner, final String name) throws ReflectiveOperationException {
		final java.lang.reflect.Field one = owner.getClass().getDeclaredField(name);
		one.setAccessible(true);
		return one.get(owner);
	}

	private static String textOf(final Button button) {
		return ((Label) button.getSubWidget()).getPropertyValue();
	}

	@Test
	void aFileChooserBuiltInFrenchShowsFrenchLabels() throws ReflectiveOperationException {
		ETranslate.setLanguage("FR");
		final FileChooser save = FileChooser.save();
		assertEquals("Enregistrer le fichier", save.getPropertyLabelTitle());
		assertEquals("Enregistrer le fichier", save.getPropertyTitle());
		assertEquals("Enregistrer", save.getPropertyLabelValidate());
		assertEquals("Annuler", save.getPropertyLabelCancel());
		assertEquals("Enregistrer", textOf((Button) field(save, "validateButton")));
		assertEquals("Annuler", textOf((Button) field(save, "cancelButton")));
		assertEquals("Nom", ((Label) field(save, "nameLabel")).getPropertyValue());
		assertEquals("Nom du fichier", ((TextField) field(save, "nameEntry")).getPropertyTextWhenNothing());
		assertEquals("Rechercher dans ce dossier", ((TextField) field(save, "searchEntry")).getPropertyTextWhenNothing());
		assertEquals("Saisir un chemin", ((TextField) field(save, "pathEntry")).getPropertyTextWhenNothing());
		assertEquals("Ouvrir un fichier", FileChooser.open().getPropertyLabelTitle());
		assertEquals("Ouvrir", FileChooser.open().getPropertyLabelValidate());
		assertEquals("Sélectionner un dossier", FileChooser.openFolder().getPropertyLabelTitle());
		assertEquals("Sélectionner", FileChooser.openFolder().getPropertyLabelValidate());
		// a label set by the application is kept as it is
		assertEquals("Exporter", FileChooser.save().validateLabel("Exporter").getPropertyLabelValidate());
		// the tooltips are keys, translated when shown
		assertEquals("Précédent", ETranslate.get(((Widget) field(save, "backButton")).getPropertyTooltip()));
		assertEquals("Dossier parent", ETranslate.get(FileChooser.TIP_UP));
		assertEquals("Nouveau dossier", ETranslate.get(FileChooser.TIP_NEW_FOLDER));
		assertEquals("Afficher les fichiers cachés", ETranslate.get(FileChooser.TIP_HIDDEN));
		assertEquals("Afficher l'aperçu", ETranslate.get(FileChooser.TIP_PREVIEW));
	}

	@Test
	void theSameFileChooserInEnglishKeepsItsWords() throws ReflectiveOperationException {
		ETranslate.setLanguage("EN");
		final FileChooser save = FileChooser.save();
		assertEquals("Save File", save.getPropertyLabelTitle());
		assertEquals("Save", textOf((Button) field(save, "validateButton")));
		assertEquals("Cancel", textOf((Button) field(save, "cancelButton")));
		assertEquals("Search this folder", ((TextField) field(save, "searchEntry")).getPropertyTextWhenNothing());
		assertEquals("Back", ETranslate.get(FileChooser.TIP_BACK));
	}

	@Test
	void theSidebarAndTheCrumbsAreFrench(@TempDir final Path home) throws IOException {
		ETranslate.setLanguage("FR");
		for (final String name : List.of("Desktop", "Documents", "Downloads", "Pictures", "Music", "Videos")) {
			Files.createDirectories(home.resolve(name));
		}
		final List<String> labels = Place.standard(home).stream().map(Place::label).toList();
		assertEquals(List.of("Dossier personnel", "Bureau", "Documents", "Téléchargements", "Images", "Musique", "Vidéos"), labels);
		assertEquals("Emplacements", Place.Section.PLACES.title());
		assertEquals("Périphériques", Place.Section.DEVICES.title());
		assertEquals("Favoris", Place.Section.BOOKMARKS.title());
		assertEquals("Récents", Place.Section.RECENT.title());
		assertEquals("Dossier personnel", PathCrumb.split(home, home).get(0).label());
		assertEquals("Ordinateur", PathCrumb.split(Path.of("/usr"), home).get(0).label());
	}

	@Test
	void theSidebarFitsItsLabelsWithinItsBounds(@TempDir final Path home) throws ReflectiveOperationException, IOException {
		final String savedHome = System.getProperty("user.home");
		System.setProperty("user.home", home.toString());
		try {
			Files.createDirectories(home.resolve("Downloads"));
			ETranslate.setLanguage("EN");
			final FileChooser english = FileChooser.open().path(home);
			english.onGetFocus();
			final org.atriasoft.ewol.widget.meta.filechooser.PlacesList englishPlaces = (org.atriasoft.ewol.widget.meta.filechooser.PlacesList) field(english, "places");
			englishPlaces.calculateMinMaxSize();
			ETranslate.setLanguage("FR");
			final FileChooser french = FileChooser.open().path(home);
			french.onGetFocus();
			final org.atriasoft.ewol.widget.meta.filechooser.PlacesList frenchPlaces = (org.atriasoft.ewol.widget.meta.filechooser.PlacesList) field(french, "places");
			frenchPlaces.calculateMinMaxSize();
			// "Téléchargements" and "Dossier personnel" need more room than "Downloads" and "Home" (the metrics of
			// the headless font are crude: only the bounds are checked)
			assertTrue(englishPlaces.getCalculateMinSize().x() >= 180.0f);
			assertTrue(frenchPlaces.getCalculateMinSize().x() >= englishPlaces.getCalculateMinSize().x());
			assertTrue(frenchPlaces.getCalculateMinSize().x() <= 260.0f);
		} finally {
			System.setProperty("user.home", savedHome);
		}
	}

	@Test
	void theFiltersAndTheKindsOfFilesAreFrench() {
		ETranslate.setLanguage("FR");
		assertEquals("Tous les fichiers", FileTypeFilter.ALL.label());
		assertEquals("Fichiers PNG (*.png)", FileTypeFilter.forExtension(".png").label());
		assertEquals("Images (*.png)", FileTypeFilter.of("Images", "*.png").label());
		assertEquals("Image PNG", FileKind.of("a.png", false).describe("a.png"));
		assertEquals("Archive ZIP", FileKind.of("a.zip", false).describe("a.zip"));
		assertEquals("Dossier", FileKind.of("a", true).describe("a"));
		assertEquals("Fichier", FileKind.FILE.describe("noext"));
		assertEquals("Code source", FileKind.CODE.describe("noext"));
		assertEquals("Code source JAVA", FileKind.of("a.java", false).describe("a.java"));
		ETranslate.setLanguage("EN");
		assertEquals("All files", FileTypeFilter.ALL.label());
		assertEquals("PNG image", FileKind.of("a.png", false).describe("a.png"));
		// a filter is the same whatever the language it is read in
		final FileTypeFilter png = FileTypeFilter.forExtension("png");
		ETranslate.setLanguage("FR");
		assertEquals(png, FileTypeFilter.forExtension("png"));
	}

	@Test
	void relativeDatesAreFrench() {
		ETranslate.setLanguage("FR");
		assertEquals("Aujourd'hui 09:41", FileFormat.date(at(2026, 12, 3, 9, 41), NOW));
		assertEquals("Hier 18:20", FileFormat.date(at(2026, 12, 2, 18, 20), NOW));
		assertEquals("28 nov.", FileFormat.date(at(2026, 11, 28, 8, 0), NOW));
		assertEquals("14 mars 2025", FileFormat.date(at(2025, 3, 14, 8, 0), NOW));
		assertEquals("2 décembre 2026 à 09:41", FileFormat.longDate(at(2026, 12, 2, 9, 41), NOW));
		ETranslate.setLanguage("EN");
		assertEquals("Today 09:41", FileFormat.date(at(2026, 12, 3, 9, 41), NOW));
		assertEquals("Yesterday 18:20", FileFormat.date(at(2026, 12, 2, 18, 20), NOW));
		assertEquals("28 Nov", FileFormat.date(at(2026, 11, 28, 8, 0), NOW));
		assertEquals("14 Mar 2025", FileFormat.date(at(2025, 3, 14, 8, 0), NOW));
		assertEquals("2 December 2026, 09:41", FileFormat.longDate(at(2026, 12, 2, 9, 41), NOW));
	}

	@Test
	void aBadPatternInATranslationNeverBreaksTheDates(@TempDir final Path dir) throws IOException {
		Files.writeString(dir.resolve("FR.json"),
				"{ \"ewol.format.day\": \"{day\", \"ewol.format.time\": \"HH:mm:ss ZZZZZZZZ\", \"ewol.format.date\": \"\" }");
		ETranslate.addPath("test", new org.atriasoft.etk.Uri("FILE", dir.toString()));
		try {
			ETranslate.setLanguage("FR");
			// the English patterns, in the French locale
			assertEquals("28 nov.", FileFormat.date(at(2026, 11, 28, 8, 0), NOW));
			assertEquals("14 mars 2025", FileFormat.date(at(2025, 3, 14, 8, 0), NOW));
			assertEquals("Aujourd'hui 09:41", FileFormat.date(at(2026, 12, 3, 9, 41), NOW));
		} finally {
			ETranslate.removePath("test");
		}
		// the good patterns are back with the translation
		assertEquals("28 nov.", FileFormat.date(at(2026, 11, 28, 8, 0), NOW));
	}

	@Test
	void aLanguageWithoutFileReadsEnglishWithTheEnglishLocale() {
		ETranslate.setLanguage("DE");
		assertEquals("DE", ETranslate.getLanguage());
		assertEquals("EN", ETranslate.getLanguageLoaded());
		assertEquals(java.util.Locale.ENGLISH, ETranslate.getLocale());
		assertEquals("Today 09:41", FileFormat.date(at(2026, 12, 3, 9, 41), NOW));
		assertEquals("28 Nov", FileFormat.date(at(2026, 11, 28, 8, 0), NOW));
		assertEquals("2.3 MB", FileFormat.size(2_400_000));
		assertEquals("2 December 2026, 09:41", FileFormat.longDate(at(2026, 12, 2, 9, 41), NOW));
	}

	@Test
	void sizesUseTheUnitsAndTheDecimalSeparatorOfTheLanguage() {
		ETranslate.setLanguage("FR");
		assertEquals("1 octet", FileFormat.size(1));
		assertEquals("640 octets", FileFormat.size(640));
		assertEquals("2,3 Mo", FileFormat.size(2_400_000));
		assertEquals("52 Mo", FileFormat.size(52L * 1024 * 1024));
		assertEquals("1,5 Ko", FileFormat.size(1536));
		ETranslate.setLanguage("EN");
		assertEquals("1 byte", FileFormat.size(1));
		assertEquals("640 bytes", FileFormat.size(640));
		assertEquals("2.3 MB", FileFormat.size(2_400_000));
		assertEquals("1.5 KB", FileFormat.size(1536));
	}

	@Test
	void theMessagesOfTheRulesAreFrench(@TempDir final Path dir) throws IOException {
		ETranslate.setLanguage("FR");
		assertEquals("Saisissez un nom.", SaveTarget.checkFolderName(" "));
		assertEquals("Ce nom est réservé.", SaveTarget.checkFolderName(".."));
		assertEquals("Un nom ne peut pas contenir «\u00a0/\u00a0».", SaveTarget.checkFolderName("a/b"));
		assertEquals("Remplacer «\u00a0a.emap\u00a0»\u00a0?", ETranslate.tr("ewol.filechooser.replace.title", "a.emap"));
		assertEquals("Le remplacer écrasera son contenu.", ETranslate.tr("ewol.filechooser.replace.detail"));
		assertEquals("Ce dossier n'existe plus.", DirectoryListing.read(dir.resolve("absent")).error());
		assertEquals("Ce n'est pas un dossier.", DirectoryListing.read(Files.writeString(dir.resolve("file.txt"), "x")).error());
	}

	@Test
	void aColorPickerBuiltInFrenchShowsFrenchLabels() throws ReflectiveOperationException {
		ETranslate.setLanguage("FR");
		final ColorPickerDialog popup = new ColorPickerDialog(Color.WHITE);
		assertEquals("Choisir une couleur", popup.getPropertyLabelTitle());
		assertEquals("Choisir une couleur", popup.getPropertyTitle());
		assertEquals("Sélectionner", popup.getPropertyLabelSelect());
		assertEquals("Annuler", popup.getPropertyLabelCancel());
		assertEquals("Sélectionner", textOf((Button) field(popup, "selectButton")));
		assertEquals("Annuler", textOf((Button) field(popup, "cancelButton")));
		assertEquals("Cliquez sur l'ancienne couleur pour la rétablir", ETranslate.get(ColorPickerDialog.TIP_OLD));
		final Widget preview = (Widget) field(popup, "preview");
		assertEquals(ColorPickerDialog.TIP_OLD, preview.getPropertyTooltip());
		ETranslate.setLanguage("EN");
		assertEquals("Choose a color", new ColorPickerDialog(Color.WHITE).getPropertyLabelTitle());
		assertEquals("Click the old color to restore it", ETranslate.get(ColorPickerDialog.TIP_OLD));
	}

	@Test
	void aDialogHasATitleInTheLanguage() {
		ETranslate.setLanguage("FR");
		assertEquals("Dialogue", new Dialog().getPropertyTitle());
		ETranslate.setLanguage("EN");
		assertEquals("Dialog", new Dialog().getPropertyTitle());
	}
}
