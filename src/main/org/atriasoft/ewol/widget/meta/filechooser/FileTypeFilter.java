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
	public static final FileTypeFilter ALL = new FileTypeFilter("All files", List.of("*"));

	private final String name;
	private final List<String> patterns;
	private final List<Pattern> compiled;

	private FileTypeFilter(final String name, final List<String> patterns) {
		this.name = name;
		this.patterns = List.copyOf(patterns);
		final List<Pattern> out = new ArrayList<>();
		for (final String pattern : this.patterns) {
			out.add(Pattern.compile(globToRegex(pattern), Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
		}
		this.compiled = List.copyOf(out);
	}

	/**
	 * A filter.
	 * @param name     what the user reads ("Images")
	 * @param patterns its glob patterns ("*.png", "*.jpg"); none matches every file
	 * @return the filter
	 */
	public static FileTypeFilter of(final String name, final String... patterns) {
		if (patterns.length == 0) {
			return new FileTypeFilter(name, List.of("*"));
		}
		return new FileTypeFilter(name, List.of(patterns));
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
		return new FileTypeFilter(word + " files", List.of("*." + bare));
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
	 * @return what the user reads ("Images")
	 */
	public String name() {
		return this.name;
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
			return this.name;
		}
		return this.name + " (" + String.join(", ", this.patterns) + ")";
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
