package org.atriasoft.etranslate;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.fasterxml.jackson.databind.JsonNode;

import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.internal.JsonHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The texts the user reads, in the language of the user.
 *
 * <p>A text is found by a key ({@code "ewol.filechooser.open"}) in a JSON file per language, a flat object
 * of keys and texts, in a folder of translations:</p>
 *
 * <pre>{@code
 * translate/ewol/EN.json   { "ewol.filechooser.open": "Open", ... }
 * translate/ewol/FR.json   { "ewol.filechooser.open": "Ouvrir", ... }
 * }</pre>
 *
 * <ul>
 * <li>{@link #tr(String, Object...)} gives the text of a key, {@code {0}}, {@code {1}}... are replaced by the
 * arguments: {@code ETranslate.tr("ewol.filechooser.replace.title", name)}.</li>
 * <li>{@link #trn(String, long, Object...)} chooses between {@code key.one} and {@code key.other} by the
 * count (also {@code {0}}).</li>
 * <li>{@link #get(String)} replaces the markers {@code _T{key}} inside a text: a {@code Label} does it for its
 * value, a tooltip when it is shown.</li>
 * </ul>
 *
 * <p>The language is, in this order: the one the application set with {@link #setLanguage(String)}, the system
 * property {@code ewol.lang} ({@code -Dewol.lang=fr}), the language of the machine
 * ({@code Locale.getDefault()}), English. A key missing in the language comes from the default language
 * (English, {@link #setLanguageDefault(String)}); a key found nowhere is returned as it is, so the gap is
 * seen. The translations of ewol are the library {@code "ewol"}; an application adds its own folder with
 * {@link #addPath(String, Uri)}, see {@code doc/I18N.md}.</p>
 *
 * <p>The files are named by the upper-case language code: {@code EN.json}, {@code FR.json}, {@code DE.json},
 * {@code ES.json}, {@code IT.json}, {@code JA.json}...</p>
 */
public class ETranslate {
	private static final Logger LOGGER = LoggerFactory.getLogger(ETranslate.class);
	/** The system property that gives the language ({@code -Dewol.lang=fr}). */
	public static final String LANGUAGE_PROPERTY = "ewol.lang";
	/** The name of the translations of ewol. */
	public static final String EWOL_LIBRARY = "ewol";
	private static final Pattern MARKER = Pattern.compile("_T\\{([^}]*)\\}");
	private static String globalLanguage = "";
	private static boolean globalLanguageForced = false;
	private static String globalLanguageDefault = "EN";
	private static final Map<String, Uri> globalListPath = new LinkedHashMap<>();
	private static String globalMajor = "etranslate";
	private static final Map<String, String> globalTranslate = new HashMap<>();
	private static boolean globalTranslateLoadad = false;
	/** The language the loaded texts are in: the language asked for, or the default one when no file has it. */
	private static String globalLanguageLoaded = "EN";
	private static int globalRevision = 0;

	static {
		// the translations of ewol: available without any context (a test, a tool)
		Uri.addLibrary(EWOL_LIBRARY, ETranslate.class, "/resources/ewol/");
		globalListPath.put(EWOL_LIBRARY, new Uri("TRANSLATE", "ewol", EWOL_LIBRARY));
	}

	/**
	 * Set the folder of the translation files of a library or of the application.
	 * @param lib Name of the set of translations (the library or the application)
	 * @param uri ETK generic uri of the folder (DATA:... , TRANSLATE:... or FILE:...), the files are named
	 *            {@code <LANG>.json} in it
	 */
	public static synchronized void addPath(final String lib, final Uri uri) {
		ETranslate.addPath(lib, uri, false);
	}

	/**
	 * Set the folder of the translation files of a library or of the application.
	 * @param lib Name of the set of translations (the library or the application)
	 * @param uri ETK generic uri of the folder, the files are named {@code <LANG>.json} in it
	 * @param major This path is the major path (the last loaded, the one which overloads all)
	 */
	public static synchronized void addPath(final String lib, final Uri uri, final boolean major) {
		ETranslate.globalListPath.put(lib, uri);
		if (major) {
			ETranslate.globalMajor = lib;
			LOGGER.info("Change major translation : '{}'", ETranslate.globalMajor);
		}
		ETranslate.globalTranslateLoadad = false;
		ETranslate.globalTranslate.clear();
	}

	/**
	 * Forget the translations of a library or of the application.
	 * @param lib Name given to {@link #addPath(String, Uri)}
	 */
	public static synchronized void removePath(final String lib) {
		if (ETranslate.globalListPath.remove(lib) != null) {
			ETranslate.globalTranslateLoadad = false;
			ETranslate.globalTranslate.clear();
		}
	}

	/**
	 * Detect the language: the system property {@code ewol.lang}, else the language of the machine
	 * ({@code Locale.getDefault()}), else English. Does nothing when the application chose a language with
	 * {@link #setLanguage(String)}.
	 */
	public static synchronized void autoDetectLanguage() {
		if (ETranslate.globalLanguageForced) {
			return;
		}
		final String property = System.getProperty(LANGUAGE_PROPERTY);
		String lang = normalizeLanguage(property);
		if (lang.isEmpty()) {
			lang = normalizeLanguage(Locale.getDefault().getLanguage());
		}
		if (lang.isEmpty()) {
			lang = "EN";
		}
		LOGGER.debug("Select Language : '{}'", lang);
		ETranslate.applyLanguage(lang);
	}

	/**
	 * Translate a text that holds markers {@code _T{key}} (the text without a marker is returned as it is, a
	 * marker without translation is replaced by its key).
	 * @param instance Text to translate.
	 * @return The translated text.
	 */
	public static synchronized String get(final String instance) {
		if (instance == null || !instance.contains("_T{")) {
			return instance;
		}
		ETranslate.detectIfNeeded();
		ETranslate.loadTranslation();
		final Matcher matcher = MARKER.matcher(instance);
		return matcher.replaceAll(mr -> {
			final String data = mr.group(1);
			final String found = ETranslate.globalTranslate.get(data);
			if (found == null) {
				LOGGER.debug("Can not find translation : '{}'", data);
				return Matcher.quoteReplacement(data);
			}
			return Matcher.quoteReplacement(found);
		});
	}

	/**
	 * Get the current language loaded
	 * @return The 2/3 char defining the language, upper-case ("EN", "FR")
	 */
	public static synchronized String getLanguage() {
		ETranslate.detectIfNeeded();
		return ETranslate.globalLanguage;
	}

	/**
	 * The language the texts are really in: the language asked for when one of the translation files has it,
	 * the default language else (a German machine with no {@code DE.json} reads English).
	 * @return The 2/3 char defining the language, upper-case
	 */
	public static synchronized String getLanguageLoaded() {
		ETranslate.detectIfNeeded();
		ETranslate.loadTranslation();
		return ETranslate.globalLanguageLoaded;
	}

	/**
	 * A number that changes each time the texts change (a language, a path, a default language): a cache of
	 * something built from the texts (formats, measured widths) is valid while it is the same.
	 * @return The revision
	 */
	public static synchronized int getRevision() {
		ETranslate.detectIfNeeded();
		ETranslate.loadTranslation();
		return ETranslate.globalRevision;
	}

	/**
	 * Get the language used for the keys that the current language does not have
	 * @return The 2/3 char defining the language
	 */
	public static synchronized String getLanguageDefault() {
		return ETranslate.globalLanguageDefault;
	}

	/**
	 * The locale of the language the texts are in ({@link #getLanguageLoaded()}), to write dates and numbers the
	 * way the texts do: never a mix of English words and German months.
	 * @return The locale ({@code Locale.FRENCH} for "FR")
	 */
	public static synchronized Locale getLocale() {
		return Locale.forLanguageTag(getLanguageLoaded().toLowerCase(Locale.ROOT));
	}

	/**
	 * Get the current paths of the library
	 * @param lib Library name that the path depend
	 * @return Uri value.
	 */
	public static synchronized Uri getPaths(final String lib) {
		return ETranslate.globalListPath.get(lib);
	}

	/**
	 * Tell whether a key has a text (in the language or in the default one).
	 * @param key The key
	 * @return true when the key is translated
	 */
	public static synchronized boolean has(final String key) {
		ETranslate.detectIfNeeded();
		ETranslate.loadTranslation();
		return ETranslate.globalTranslate.containsKey(key);
	}

	/**
	 * The text of a key, in the language of the user.
	 * @param key The key ("ewol.filechooser.open")
	 * @param args The values of {@code {0}}, {@code {1}}... of the text
	 * @return The text; the key itself when no language has it
	 */
	public static synchronized String tr(final String key, final Object... args) {
		ETranslate.detectIfNeeded();
		ETranslate.loadTranslation();
		final String found = ETranslate.globalTranslate.get(key);
		if (found == null) {
			LOGGER.warn("No translation of the key '{}' in '{}'", key, ETranslate.globalLanguage);
			return key;
		}
		return format(found, args);
	}

	/**
	 * The text of a key that depends on a count: the key {@code base.one} for one, {@code base.other}
	 * else ({@code base.one} also tells "0 item" in French and Portuguese). {@code {0}} is the count.
	 * @param base The key without its ".one" or ".other"
	 * @param count The count
	 * @param args The values of {@code {1}}, {@code {2}}... of the text
	 * @return The text
	 */
	public static synchronized String trn(final String base, final long count, final Object... args) {
		final Object[] all = new Object[args.length + 1];
		all[0] = count;
		System.arraycopy(args, 0, all, 1, args.length);
		final String lang = getLanguageLoaded();
		final boolean singular = "FR".equals(lang) || "PT".equals(lang) ? count == 0L || count == 1L : count == 1L;
		if (singular && has(base + ".one")) {
			return tr(base + ".one", all);
		}
		return tr(base + ".other", all);
	}

	/**
	 * Replace {@code {0}}, {@code {1}}... of a text by values (what has no value stays as it is).
	 * @param pattern The text
	 * @param args The values
	 * @return The text with the values
	 */
	static String format(final String pattern, final Object[] args) {
		if (args == null || args.length == 0 || pattern.indexOf('{') < 0) {
			return pattern;
		}
		final StringBuilder out = new StringBuilder(pattern.length() + 16);
		int iii = 0;
		while (iii < pattern.length()) {
			final char cc = pattern.charAt(iii);
			if (cc == '{') {
				final int end = pattern.indexOf('}', iii);
				if (end > iii + 1 && isNumber(pattern, iii + 1, end)) {
					final int index = Integer.parseInt(pattern.substring(iii + 1, end));
					if (index < args.length) {
						out.append(args[index]);
						iii = end + 1;
						continue;
					}
				}
			}
			out.append(cc);
			iii++;
		}
		return out.toString();
	}

	private static boolean isNumber(final String text, final int from, final int to) {
		for (int iii = from; iii < to; iii++) {
			if (text.charAt(iii) < '0' || text.charAt(iii) > '9') {
				return false;
			}
		}
		return to - from < 6;
	}

	/**
	 * "fr", "fr_FR", "fr-CA", "FRA", "C" or "" to the upper-case code of the language ("FR"), "" for none.
	 */
	private static String normalizeLanguage(final String value) {
		if (value == null) {
			return "";
		}
		String lang = value.strip();
		for (int iii = 0; iii < lang.length(); iii++) {
			final char cc = lang.charAt(iii);
			if (!Character.isLetter(cc)) {
				lang = lang.substring(0, iii);
				break;
			}
		}
		if (lang.length() < 2 || "POSIX".equalsIgnoreCase(lang)) {
			return "";
		}
		return lang.toUpperCase(Locale.ROOT);
	}

	private static void detectIfNeeded() {
		if (ETranslate.globalLanguage.isEmpty()) {
			autoDetectLanguage();
		}
	}

	private static void applyLanguage(final String lang) {
		if (ETranslate.globalLanguage.equals(lang)) {
			return;
		}
		ETranslate.globalLanguage = lang;
		ETranslate.globalTranslateLoadad = false;
		ETranslate.globalTranslate.clear();
		LOGGER.info("Change language translation: '{}'", lang);
	}

	/** @return true when the file exists (even if it can not be read) */
	private static boolean loadTranslationFile(final Uri uri) {
		if (!uri.exist()) {
			LOGGER.debug("No translation file '{}'", uri);
			return false;
		}
		try {
			final JsonNode root = JsonHelper.parse(uri);
			root.fields().forEachRemaining(element -> ETranslate.globalTranslate.put(element.getKey(), element.getValue().asText()));
		} catch (final Exception e) {
			LOGGER.error("Can not read the translation file '{}'", uri, e);
		}
		return true;
	}

	/**
	 * Load the files of a set of translations: the default language, then the language.
	 * @return true when the file of the language (not the default one) exists
	 */
	private static boolean loadLibrary(final Uri base) {
		boolean found = false;
		final boolean same = ETranslate.globalLanguage.equals(ETranslate.globalLanguageDefault);
		loadTranslationFile(base.withPath(base.getPath() + "/" + ETranslate.globalLanguageDefault + ".json"));
		if (!same) {
			found = loadTranslationFile(base.withPath(base.getPath() + "/" + ETranslate.globalLanguage + ".json"));
		}
		return found;
	}

	/**
	 * Load the files, a set of translations after the other in the order they were added, the major one last:
	 * in each, the default language, then the language. So the texts of an application win over the ones of ewol
	 * in every language (an application that defines a key of ewol in English only shows its English text to a
	 * French user: define it in each language supported).
	 */
	private static void loadTranslation() {
		if (ETranslate.globalTranslateLoadad) {
			return;
		}
		ETranslate.globalTranslate.clear();
		LOGGER.debug("Load Translation MAJOR='{}' LANG='{}' default={}", ETranslate.globalMajor, ETranslate.globalLanguage, ETranslate.globalLanguageDefault);
		boolean found = ETranslate.globalLanguage.equals(ETranslate.globalLanguageDefault);
		for (final Map.Entry<String, Uri> it : ETranslate.globalListPath.entrySet()) {
			if (!it.getKey().equals(ETranslate.globalMajor)) {
				found |= loadLibrary(it.getValue());
			}
		}
		final Uri major = ETranslate.globalListPath.get(ETranslate.globalMajor);
		if (major != null) {
			found |= loadLibrary(major);
		}
		ETranslate.globalLanguageLoaded = found ? ETranslate.globalLanguage : ETranslate.globalLanguageDefault;
		ETranslate.globalRevision++;
		ETranslate.globalTranslateLoadad = true;
	}

	/**
	 * Set the language of the application, whatever the property and the machine say. {@code null} or an
	 * empty text gives it back to the detection ({@link #autoDetectLanguage()}).
	 * @param lang Language to load : ("EN" for english, "FR" for french, "DE" for German, "ES" for spanish
	 *            ...), in upper or lower case
	 */
	public static synchronized void setLanguage(final String lang) {
		final String normalized = normalizeLanguage(lang);
		if (normalized.isEmpty()) {
			ETranslate.globalLanguageForced = false;
			autoDetectLanguage();
			return;
		}
		ETranslate.globalLanguageForced = true;
		applyLanguage(normalized);
	}

	/**
	 * Set the default language to load data (the default language might
	 *        contain all internal data for the basic application)
	 * @param lang Language to load : ("EN" for english, "FR" for french, "DE"
	 *            for German, "ES" for spanish ...)
	 */
	public static synchronized void setLanguageDefault(final String lang) {
		final String normalized = normalizeLanguage(lang);
		if (normalized.isEmpty() || ETranslate.globalLanguageDefault.equals(normalized)) {
			return;
		}
		LOGGER.info("Change default language translation : '{}'", normalized);
		ETranslate.globalLanguageDefault = normalized;
		ETranslate.globalTranslateLoadad = false;
		ETranslate.globalTranslate.clear();
	}

	private ETranslate() {}
}
