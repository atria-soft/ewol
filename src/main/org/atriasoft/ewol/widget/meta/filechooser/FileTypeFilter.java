/** @file
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta.filechooser;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

import org.atriasoft.etranslate.ETranslate;

/**
 * A type filter of the file chooser: a name and glob patterns ({@code *.png}, {@code map-??.emap}),
 * matched without case. Folders are never filtered.
 *
 * <pre>{@code
 * FileTypeFilter.of("Images", "*.png", "*.jpg").label();   // "Images (*.png, *.jpg)"
 * }</pre>
 */
public final class FileTypeFilter {
	/** Every file. */
	public static final FileTypeFilter ALL = new FileTypeFilter("_T{ewol.filechooser.filter.all}", null, List.of("*"));

	/** The name as given: a text, or one with a marker {@code _T{key}} translated when it is read. */
	private final String name;
	/** The word of the name of an extension filter ("PNG"), null for the other filters. */
	private final String word;
	private final List<String> patterns;
	private final List<Pattern> compiled;

	private FileTypeFilter(final String name, final String word, final List<String> patterns) {
		this.name = name;
		this.word = word;
		this.patterns = List.copyOf(patterns);
		final List<Pattern> out = new ArrayList<>();
		for (final String pattern : this.patterns) {
			out.add(Pattern.compile(globToRegex(pattern), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
		}
		this.compiled = List.copyOf(out);
	}

	/**
	 * A filter.
	 * @param name     what the user reads ("Images"); {@code "_T{myapp.images}"} to translate it
	 * @param patterns its glob patterns ("*.png", "*.jpg"); none matches every file
	 * @return the filter
	 */
	public static FileTypeFilter of(final String name, final String... patterns) {
		if (patterns.length == 0) {
			return new FileTypeFilter(name, null, List.of("*"));
		}
		return new FileTypeFilter(name, null, List.of(patterns));
	}

	/**
	 * The filter of one extension ({@code ".png"} or {@code "png"}): "PNG files (*.png)"; an
	 * extension written in mixed case keeps it ("mapFactory files (*.mapFactory)").
	 * @param extension the extension
	 * @return the filter, {@link #ALL} for a null or empty extension
	 */
	public static FileTypeFilter forExtension(final String extension) {
		if (extension == null || extension.isEmpty() || ".".equals(extension)) {
			return ALL;
		}
		final String bare = extension.startsWith(".") ? extension.substring(1) : extension;
		final String word = bare.equals(bare.toLowerCase(Locale.ROOT)) ? bare.toUpperCase(Locale.ROOT) : bare;
		return new FileTypeFilter("_T{ewol.filechooser.filter.extension}", word, List.of("*." + bare));
	}

	private static String globToRegex(final String glob) {
		final StringBuilder out = new StringBuilder();
		for (int iii = 0; iii < glob.length(); iii++) {
			final char cc = glob.charAt(iii);
			if (cc == '*') {
				out.append(".*");
			} else if (cc == '?') {
				out.append('.');
			} else {
				out.append(Pattern.quote(String.valueOf(cc)));
			}
		}
		return out.toString();
	}

	/**
	 * @return what the user reads ("Images"), in the language of the user for the filters of ewol and for a name
	 *         with a marker {@code _T{key}}
	 */
	public String name() {
		if (this.word != null) {
			return ETranslate.tr("ewol.filechooser.filter.extension", this.word);
		}
		return ETranslate.get(this.name);
	}

	/**
	 * @return the glob patterns
	 */
	public List<String> patterns() {
		return this.patterns;
	}

	/**
	 * @return whether every file passes
	 */
	public boolean acceptsAll() {
		return this.patterns.contains("*");
	}

	/**
	 * @param fileName the name of a file
	 * @return whether it passes
	 */
	public boolean matches(final String fileName) {
		for (final Pattern pattern : this.compiled) {
			if (pattern.matcher(fileName).matches()) {
				return true;
			}
		}
		return false;
	}

	/**
	 * @return the name and the patterns, as the filter list shows them: "Images (*.png, *.jpg)"
	 */
	public String label() {
		if (acceptsAll()) {
			return name();
		}
		return name() + " (" + String.join(", ", this.patterns) + ")";
	}

	/**
	 * The extension a saved name takes when it has none: the one of the first pattern
	 * written "*.ext".
	 * @return ".ext", null when no pattern gives one
	 */
	public String defaultExtension() {
		for (final String pattern : this.patterns) {
			if (pattern.startsWith("*.") && pattern.length() > 2 && pattern.indexOf('*', 1) < 0
					&& pattern.indexOf('?') < 0) {
				return pattern.substring(1);
			}
		}
		return null;
	}

	@Override
	public boolean equals(final Object other) {
		return other instanceof final FileTypeFilter filter && filter.name.equals(this.name)
				&& filter.patterns.equals(this.patterns);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.name, this.patterns);
	}

	@Override
	public String toString() {
		return label();
	}
}
