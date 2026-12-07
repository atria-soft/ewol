/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import org.atriasoft.etk.ConfigFont;
import org.atriasoft.etk.Configs;
import org.atriasoft.etk.Uri;
import org.atriasoft.ewol.resource.ResourceTexturedFont;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A {@code font-family} of CSS: fonts by order of preference, the first one that exists is used. An item is the name
 * of a font the application registered ({@code Configs.getConfigFonts().add(name, uri)}), a font file
 * ({@code url(fonts/Title.svg)}: an SVG font, registered under its URI), or a generic family: {@code sans-serif},
 * {@code serif}, {@code monospace} (the fonts esvg ships), {@code system-ui} (the font of the configuration).
 */
public final class FontFamily {
	private static final Logger LOGGER = LoggerFactory.getLogger(FontFamily.class);
	/** The names already told as not registered: each one is warned once, however many texts ask for it. */
	private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();
	/** The generic families of CSS and the font of each. */
	private static final Map<String, String> GENERIC = Map.of("sans-serif", "FreeSans", "serif", "FreeSherif", "monospace",
			"FreeMono", "cursive", "FreeSherif", "fantasy", "FreeSherif", "system-ui", "");

	private final List<String> names;
	private final List<Uri> missingFiles;
	/** A font chosen, and the revision of the registered fonts it was chosen from. */
	private record Choice(long revision, String name) {}

	/**
	 * The font chosen, found at the first use (the application may register its fonts after the theme is read), made
	 * again when a font is registered or refused.
	 */
	private volatile Choice picked = null;

	private FontFamily(final List<String> names, final List<Uri> missingFiles) {
		this.names = Collections.unmodifiableList(names);
		this.missingFiles = Collections.unmodifiableList(missingFiles);
	}

	/**
	 * Read a {@code font-family}: names separated by commas, quoted when they hold blanks or not; a file is
	 * {@code url(path)} (an SVG font, its bold and italic faces found next to it as {@code NameBold.svg},
	 * {@code NameOblique.svg}, {@code NameBoldOblique.svg}, else drawn by ewol). A file found is registered as a font.
	 * @param text the value
	 * @param urls gives the URI of the path of a {@code url(...)} (the theme's {@code fileUri})
	 * @return the family
	 * @throws IllegalArgumentException with the reason
	 */
	public static FontFamily parse(final String text, final Function<String, Uri> urls) {
		final List<String> names = new ArrayList<>();
		final List<Uri> missing = new ArrayList<>();
		for (final String raw : text.split(",", -1)) {
			final String item = raw.trim();
			if (item.isEmpty()) {
				throw new IllegalArgumentException("a font-family is 'Name, \"Other Name\", url(font.svg), serif', got '"
						+ text.trim() + "'");
			}
			if (item.toLowerCase(Locale.ROOT).startsWith("url(")) {
				if (!item.endsWith(")")) {
					throw new IllegalArgumentException("a url(path) has no closing parenthesis: '" + item + "'");
				}
				final String path = unquote(item.substring(4, item.length() - 1));
				if (!path.toLowerCase(Locale.ROOT).endsWith(".svg")) {
					throw new IllegalArgumentException("ewol reads SVG fonts (a .svg file), got '" + path + "'");
				}
				final Uri uri = urls.apply(path);
				if (uri.exist()) {
					final String name = "url(" + uri + ")";
					Configs.getConfigFonts().add(name, uri);
					names.add(name);
				} else {
					missing.add(uri);
				}
				continue;
			}
			final String name = unquote(item);
			final String generic = GENERIC.get(name.toLowerCase(Locale.ROOT));
			names.add(generic != null ? generic : name);
		}
		return new FontFamily(names, missing);
	}

	/** A name without its quotes, its inner blanks made single (as CSS reads an unquoted name). */
	private static String unquote(final String text) {
		final String value = text.trim();
		if (value.length() >= 2 && (value.charAt(0) == '"' || value.charAt(0) == '\'')
				&& value.charAt(value.length() - 1) == value.charAt(0)) {
			return value.substring(1, value.length() - 1).trim();
		}
		return value.replaceAll("\\s+", " ");
	}

	/** @return the fonts, by order of preference ({@code url(...)} ones under their registered name) */
	public List<String> getNames() {
		return this.names;
	}

	/** @return the files of {@code url(...)} that were not found (the next font is used) */
	public List<Uri> getMissingFiles() {
		return this.missingFiles;
	}

	/**
	 * The font to draw with: the first of the list that is registered, else "" (the font of the configuration). A name
	 * that is not registered is skipped with a warning (once per name).
	 * @return the name of a registered font, or ""
	 */
	public String pick() {
		final ConfigFont fonts = Configs.getConfigFonts();
		// a font registered later, or a font refused since, makes the choice again
		final long revision = (long) fonts.getRevision() << 32 | ResourceTexturedFont.getUnusableCount();
		final Choice known = this.picked;
		if (known != null && known.revision() == revision) {
			return known.name();
		}
		String out = "";
		for (final String name : this.names) {
			if (name.isEmpty() || fonts.has(name) && !ResourceTexturedFont.isUnusable(fonts.getFontUri(name))) {
				out = name;
				break;
			}
			// a font refused was told when it was loaded; a name nobody registered is told here, once
			if (!fonts.has(name) && WARNED.add(name)) {
				LOGGER.warn("The font '{}' of the font-family {} is not registered (Configs.getConfigFonts().add), the next "
						+ "font is used", name, this.names);
			}
		}
		this.picked = new Choice(revision, out);
		return out;
	}

	@Override
	public String toString() {
		return "FontFamily" + this.names;
	}
}
