package test.atriasoft.ewol;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.atriasoft.etk.Uri;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.internal.WidgetInternals;
import org.atriasoft.ewol.widget.Label;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * The translations: lookup and fallback, the language chosen by a property, the machine or the application,
 * the files of an application, the plurals, and the French file keeping the keys of the English one.
 */
class ETranslateTest {
	private String savedProperty;
	private Locale savedLocale;

	@BeforeAll
	static void setUpClass() {
		Ewol.init();
	}

	@BeforeEach
	void remember() {
		this.savedProperty = System.getProperty(ETranslate.LANGUAGE_PROPERTY);
		this.savedLocale = Locale.getDefault();
	}

	@AfterEach
	void restore() {
		if (this.savedProperty == null) {
			System.clearProperty(ETranslate.LANGUAGE_PROPERTY);
		} else {
			System.setProperty(ETranslate.LANGUAGE_PROPERTY, this.savedProperty);
		}
		Locale.setDefault(this.savedLocale);
		ETranslate.removePath("test");
		ETranslate.setLanguage(null);
	}

	private static void writeBundle(final Path dir, final String lang, final String json) throws IOException {
		Files.writeString(dir.resolve(lang + ".json"), json);
	}

	@Test
	void theLanguageSwitchesBetweenEnglishAndFrench() {
		ETranslate.setLanguage("EN");
		assertEquals("Cancel", ETranslate.tr("ewol.common.cancel"));
		assertEquals("Open", ETranslate.tr("ewol.filechooser.button.open"));
		ETranslate.setLanguage("fr");
		assertEquals("FR", ETranslate.getLanguage());
		assertEquals("Annuler", ETranslate.tr("ewol.common.cancel"));
		assertEquals("Ouvrir", ETranslate.tr("ewol.filechooser.button.open"));
		ETranslate.setLanguage("EN");
		assertEquals("Cancel", ETranslate.tr("ewol.common.cancel"));
	}

	@Test
	void aLanguageListenerHearsEachRealChangeUntilItIsRemoved() {
		ETranslate.setLanguage("EN");
		final List<String> heard = new ArrayList<>();
		final Object owner = new Object();
		final Subscription subscription = ETranslate.onLanguageChange(owner, (self, language) -> {
			// called after the change: the texts are the new ones
			heard.add(language + ":" + ETranslate.tr("ewol.common.cancel"));
		});
		ETranslate.setLanguage("en");                        // the same language: no change
		ETranslate.setLanguage("FR");
		ETranslate.setLanguage("fr_FR");
		assertEquals(List.of("FR:Annuler"), heard);
		subscription.unsubscribe();
		ETranslate.setLanguage("EN");
		assertEquals(List.of("FR:Annuler"), heard, "removed: no call");
	}

	@Test
	void aThrowingListenerBreaksNeitherTheChangeNorTheNextListeners() {
		ETranslate.setLanguage("EN");
		final List<String> heard = new ArrayList<>();
		final Object owner = new Object();
		final Subscription failing = ETranslate.onLanguageChange(owner, (self, language) -> {
			throw new IllegalStateException("a listener of the application fails");
		});
		final Subscription next = ETranslate.onLanguageChange(owner, (self, language) -> heard.add(language));
		try {
			ETranslate.setLanguage("FR");
			assertEquals("FR", ETranslate.getLanguage(), "the change is done");
			assertEquals(List.of("FR"), heard, "the listener after the one that threw still hears it");
		} finally {
			failing.unsubscribe();
			next.unsubscribe();
		}
	}

	@Test
	void aMarkedLabelReadBeforeTheLayoutTakesTheWidthOfItsNewText() {
		ETranslate.setLanguage("EN");
		final Label label = Label.create("_T{ewol.common.cancel}");
		WidgetInternals.measure(label);
		final float english = label.getMeasuredMinSize().x();
		ETranslate.setLanguage("FR");
		assertEquals("Annuler", label.getDisplayedText(), "read before any layout");
		WidgetInternals.measure(label);
		assertTrue(label.getMeasuredMinSize().x() > english, "the layout after the read measures the new, longer text");
	}

	@Test
	void aPathAddedOrRemovedOnceTextsWereReadTellsTheTextsListeners(@TempDir final Path dir) throws IOException {
		writeBundle(dir, "EN", "{ \"test.hello\": \"Hello\" }");
		ETranslate.setLanguage("EN");
		final List<String> heard = new ArrayList<>();
		final Object owner = new Object();
		final Subscription subscription = ETranslate.onTextsChange(owner, (self, language) -> heard.add(language));
		try {
			ETranslate.tr("ewol.common.cancel");
			ETranslate.addPath("test", new Uri("FILE", dir.toString()));
			assertEquals(List.of("EN"), heard, "a path added once texts were read: the shown texts may change");
			assertEquals("Hello", ETranslate.tr("test.hello"));
			ETranslate.removePath("test");
			ETranslate.removePath("test");
			assertEquals(List.of("EN", "EN"), heard, "removed once: one call, a path already gone changes nothing");
			ETranslate.setLanguage("FR");
			assertEquals(List.of("EN", "EN", "FR"), heard, "a language is a change of the texts too");
		} finally {
			subscription.unsubscribe();
		}
	}

	@Test
	void aMarkedLabelFollowsTheLanguage() {
		ETranslate.setLanguage("EN");
		final Label label = Label.create("_T{ewol.common.cancel} / _T{ewol.common.ok}");
		final Label fixed = Label.create("_T{ewol.common.cancel}").autoTranslate(false);
		assertEquals("Cancel / OK", label.getDisplayedText());
		ETranslate.setLanguage("FR");
		assertEquals("Annuler / OK", label.getDisplayedText());
		assertEquals("_T{ewol.common.cancel}", fixed.getDisplayedText(), "autoTranslate(false): the text as it is");
		ETranslate.setLanguage("EN");
		assertEquals("Cancel / OK", label.getDisplayedText());
	}

	@Test
	void thePropertyChoosesTheLanguage() {
		System.setProperty(ETranslate.LANGUAGE_PROPERTY, "fr");
		ETranslate.setLanguage(null);
		assertEquals("FR", ETranslate.getLanguage());
		assertEquals(Locale.FRENCH, ETranslate.getLocale());
		assertEquals("Annuler", ETranslate.tr("ewol.common.cancel"));
		System.setProperty(ETranslate.LANGUAGE_PROPERTY, "en_GB");
		ETranslate.setLanguage(null);
		assertEquals("EN", ETranslate.getLanguage());
		assertEquals("Cancel", ETranslate.tr("ewol.common.cancel"));
	}

	@Test
	void theMachineLanguageIsUsedWithoutProperty() {
		System.clearProperty(ETranslate.LANGUAGE_PROPERTY);
		Locale.setDefault(Locale.FRANCE);
		ETranslate.setLanguage(null);
		assertEquals("FR", ETranslate.getLanguage());
		Locale.setDefault(Locale.GERMANY);
		ETranslate.setLanguage(null);
		// no German file: the keys come from English
		assertEquals("DE", ETranslate.getLanguage());
		assertEquals("Cancel", ETranslate.tr("ewol.common.cancel"));
	}

	@Test
	void theLanguageOfTheApplicationBeatsThePropertyUntilItIsReleased() {
		System.setProperty(ETranslate.LANGUAGE_PROPERTY, "fr");
		ETranslate.setLanguage("EN");
		ETranslate.autoDetectLanguage();
		assertEquals("EN", ETranslate.getLanguage());
		ETranslate.setLanguage(null);
		assertEquals("FR", ETranslate.getLanguage());
	}

	@Test
	void aMissingKeyFallsBackToEnglishThenToTheKey(@TempDir final Path dir) throws IOException {
		writeBundle(dir, "EN", "{ \"test.hello\": \"Hello {0}, {1}!\", \"test.englishOnly\": \"English only\" }");
		writeBundle(dir, "FR", "{ \"test.hello\": \"Bonjour {0}, {1} !\" }");
		ETranslate.addPath("test", new Uri("FILE", dir.toString()));
		ETranslate.setLanguage("FR");
		assertEquals("Bonjour Marie, ça va !", ETranslate.tr("test.hello", "Marie", "ça va"));
		assertEquals("Bonjour Marie, 3 !", ETranslate.tr("test.hello", "Marie", 3));
		assertEquals("English only", ETranslate.tr("test.englishOnly"));
		assertEquals("test.nowhere", ETranslate.tr("test.nowhere"));
		assertTrue(ETranslate.has("test.englishOnly"));
		assertFalse(ETranslate.has("test.nowhere"));
		ETranslate.setLanguage("EN");
		assertEquals("Hello Marie, 3!", ETranslate.tr("test.hello", "Marie", 3));
		// a value missing stays as it is
		assertEquals("Hello Marie, {1}!", ETranslate.tr("test.hello", "Marie"));
	}

	@Test
	void aPathOfTheApplicationOverloadsEwol(@TempDir final Path dir) throws IOException {
		writeBundle(dir, "EN", "{ \"ewol.common.cancel\": \"Abort\" }");
		ETranslate.setLanguage("EN");
		ETranslate.addPath("test", new Uri("FILE", dir.toString()));
		// ewol is loaded first, the next paths overload it
		assertEquals("Abort", ETranslate.tr("ewol.common.cancel"));
		ETranslate.removePath("test");
		assertEquals("Cancel", ETranslate.tr("ewol.common.cancel"));
	}

	@Test
	void anApplicationTextOfEwolWinsInEveryLanguage(@TempDir final Path dir) throws IOException {
		writeBundle(dir, "EN", "{ \"ewol.common.cancel\": \"Abort\" }");
		ETranslate.addPath("test", new Uri("FILE", dir.toString()));
		ETranslate.setLanguage("FR");
		// the application knows English only: its text wins over the French one of ewol
		assertEquals("Abort", ETranslate.tr("ewol.common.cancel"));
		writeBundle(dir, "FR", "{ \"ewol.common.cancel\": \"Abandonner\" }");
		ETranslate.addPath("test", new Uri("FILE", dir.toString()));
		assertEquals("Abandonner", ETranslate.tr("ewol.common.cancel"));
		assertEquals("Sélectionner", ETranslate.tr("ewol.common.select"));
	}

	@Test
	void theLocaleFollowsTheLanguageReallyLoaded(@TempDir final Path dir) throws IOException {
		ETranslate.setLanguage("DE");
		assertEquals("DE", ETranslate.getLanguage());
		assertEquals("EN", ETranslate.getLanguageLoaded());
		assertEquals(Locale.ENGLISH, ETranslate.getLocale());
		// a file of the application is enough to have the language
		writeBundle(dir, "DE", "{ \"test.hello\": \"Hallo\" }");
		ETranslate.addPath("test", new Uri("FILE", dir.toString()));
		assertEquals("DE", ETranslate.getLanguageLoaded());
		assertEquals(Locale.GERMAN, ETranslate.getLocale());
		assertEquals("Hallo", ETranslate.tr("test.hello"));
		assertEquals("Cancel", ETranslate.tr("ewol.common.cancel"));
	}

	@Test
	void getDetectsTheLanguageOnFirstUse() throws ReflectiveOperationException {
		System.setProperty(ETranslate.LANGUAGE_PROPERTY, "fr");
		ETranslate.setLanguage(null);
		final java.lang.reflect.Field language = ETranslate.class.getDeclaredField("globalLanguage");
		language.setAccessible(true);
		language.set(null, "");
		assertEquals("Annuler", ETranslate.get("_T{ewol.common.cancel}"));
	}

	@Test
	void markersAreReplacedInsideATextAndAKeyWithoutTextStaysReadable() {
		ETranslate.setLanguage("FR");
		assertEquals("Annuler ou Sélectionner", ETranslate.get("_T{ewol.common.cancel} ou _T{ewol.common.select}"));
		assertEquals("plain text", ETranslate.get("plain text"));
		assertEquals("a.b.c", ETranslate.get("_T{a.b.c}"));
		// the special characters of a text are not read as a replacement
		assertEquals("Aujourd'hui 09:41", ETranslate.tr("ewol.format.today", "09:41"));
	}

	@Test
	void pluralsFollowTheLanguage() {
		ETranslate.setLanguage("EN");
		assertEquals("0 items", ETranslate.trn("ewol.filechooser.preview.items", 0));
		assertEquals("1 item", ETranslate.trn("ewol.filechooser.preview.items", 1));
		assertEquals("2 items", ETranslate.trn("ewol.filechooser.preview.items", 2));
		ETranslate.setLanguage("FR");
		assertEquals("0 élément", ETranslate.trn("ewol.filechooser.preview.items", 0));
		assertEquals("1 élément", ETranslate.trn("ewol.filechooser.preview.items", 1));
		assertEquals("2 éléments", ETranslate.trn("ewol.filechooser.preview.items", 2));
	}

	private static Map<String, String> read(final String lang) throws IOException {
		try (InputStream stream = ETranslate.class.getResourceAsStream("/resources/ewol/translate/ewol/" + lang + ".json")) {
			assertTrue(stream != null, lang + ".json is missing");
			return new TreeMap<>(new ObjectMapper().readValue(stream, new TypeReference<Map<String, String>>() {}));
		}
	}

	private static Set<String> placeholders(final String text) {
		final Set<String> out = new TreeSet<>();
		final Matcher matcher = Pattern.compile("\\{\\d+\\}").matcher(text);
		while (matcher.find()) {
			out.add(matcher.group());
		}
		return out;
	}

	@Test
	void theFrenchFileHasTheKeysAndThePlaceholdersOfTheEnglishOne() throws IOException {
		final Map<String, String> english = read("EN");
		final Map<String, String> french = read("FR");
		assertEquals(english.keySet(), french.keySet());
		for (final Map.Entry<String, String> entry : english.entrySet()) {
			assertFalse(entry.getValue().isBlank(), entry.getKey());
			assertFalse(french.get(entry.getKey()).isBlank(), entry.getKey());
			assertEquals(placeholders(entry.getValue()), placeholders(french.get(entry.getKey())), entry.getKey());
		}
	}
}
