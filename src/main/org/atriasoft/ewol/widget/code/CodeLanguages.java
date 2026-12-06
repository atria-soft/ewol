package org.atriasoft.ewol.widget.code;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The languages a {@link CodeBlock} colours, by name. ewol ships {@code java}, {@code json}, {@code xml} (also
 * {@code html}, {@code svg}), {@code python}, {@code shell} ({@code bash}, {@code sh}), {@code c}, {@code cpp} and
 * {@code ewol-theme} (the theme files of ewol: JSON with comments, palette references and style names); an
 * application adds its own with {@link #register(String)}, or replaces one of these by registering a language of the
 * same name. The names are not case sensitive.
 *
 * <p>The registry is shared by the whole process and safe to use from any thread.</p>
 */
public final class CodeLanguages {
	/** The folder of the descriptions that ewol ships, in its resources. */
	private static final String FOLDER = "/resources/ewol/code/";
	private static final String[] BUILTIN = { "java", "json", "ewol-theme", "xml", "python", "shell", "c", "cpp" };

	/** The languages by name and by alias; the primary names keep their order of registration. */
	private static final Map<String, CodeLanguage> BY_NAME = new LinkedHashMap<>();
	private static boolean loaded = false;

	private CodeLanguages() {}

	/**
	 * Add a language, or replace the one of the same name (its old aliases go with it). An alias that is already the
	 * alias of another language moves to this one; an alias that is the name of another language is refused.
	 * @param language the language (not null)
	 * @throws IllegalArgumentException when an alias is the name of another language (nothing is registered then)
	 */
	public static synchronized void register(final CodeLanguage language) {
		load();
		add(language);
	}

	/**
	 * Add the language a JSON text describes ({@link CodeLanguage#fromJson(String)}).
	 * @param json the description
	 * @return the language registered
	 * @throws IllegalArgumentException when the description is wrong
	 */
	public static CodeLanguage register(final String json) {
		final CodeLanguage language = CodeLanguage.fromJson(json);
		register(language);
		return language;
	}

	/**
	 * The language of a name or an alias.
	 * @param name the name ({@code "java"}, {@code "py"}), in any case
	 * @return the language, empty when none is registered under this name
	 */
	public static synchronized Optional<CodeLanguage> find(final String name) {
		load();
		if (name == null) {
			return Optional.empty();
		}
		return Optional.ofNullable(BY_NAME.get(name.trim().toLowerCase(Locale.ROOT)));
	}

	/**
	 * The language of a name or an alias, plain text for a name that is not registered (a code block of a file whose
	 * kind is not known is shown, not coloured).
	 * @param name the name, null for plain text
	 * @return the language
	 */
	public static CodeLanguage get(final String name) {
		return find(name).orElse(CodeLanguage.PLAIN);
	}

	/** @return the names of the languages registered, without their aliases */
	public static synchronized List<String> names() {
		load();
		final List<String> names = new ArrayList<>();
		for (final Map.Entry<String, CodeLanguage> entry : BY_NAME.entrySet()) {
			if (entry.getKey().equals(entry.getValue().name().toLowerCase(Locale.ROOT))) {
				names.add(entry.getValue().name());
			}
		}
		return Collections.unmodifiableList(names);
	}

	private static boolean isPrimary(final String key, final CodeLanguage language) {
		return key.equals(language.name().toLowerCase(Locale.ROOT));
	}

	private static void add(final CodeLanguage language) {
		final String key = language.name().toLowerCase(Locale.ROOT);
		final CodeLanguage current = BY_NAME.get(key);
		// the language of the same name is replaced whole: its old aliases go with it
		final CodeLanguage replaced = current != null && isPrimary(key, current) ? current : null;
		for (final String alias : language.aliases()) {
			final String aliasKey = alias.toLowerCase(Locale.ROOT);
			final CodeLanguage other = BY_NAME.get(aliasKey);
			if (other != null && other != replaced && isPrimary(aliasKey, other) && !aliasKey.equals(key)) {
				throw new IllegalArgumentException("The alias '" + alias + "' of the language '" + language.name()
						+ "' is the name of the language '" + other.name() + "'");
			}
		}
		if (replaced != null) {
			BY_NAME.values().removeIf(value -> value == replaced);
		}
		BY_NAME.put(key, language);
		for (final String alias : language.aliases()) {
			BY_NAME.put(alias.toLowerCase(Locale.ROOT), language);
		}
	}

	private static void load() {
		if (loaded) {
			return;
		}
		loaded = true;
		add(CodeLanguage.PLAIN);
		for (final String name : BUILTIN) {
			try (InputStream stream = CodeLanguages.class.getResourceAsStream(FOLDER + name + ".json")) {
				if (stream == null) {
					throw new IllegalStateException("ewol lacks the description of the language '" + name + "'");
				}
				add(CodeLanguage.fromJson(new String(stream.readAllBytes(), StandardCharsets.UTF_8)));
			} catch (final IOException ex) {
				throw new IllegalStateException("Can not read the description of the language '" + name + "'", ex);
			}
		}
	}
}
