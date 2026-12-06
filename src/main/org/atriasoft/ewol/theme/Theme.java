/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import com.fasterxml.jackson.databind.JsonNode;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Uri;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.ewol.compositing.BackgroundImage;
import org.atriasoft.ewol.compositing.BorderImage;
import org.atriasoft.ewol.compositing.BoxShape;
import org.atriasoft.ewol.compositing.FontFamily;
import org.atriasoft.ewol.compositing.Gradient;
import org.atriasoft.ewol.compositing.TextEffects;
import org.atriasoft.ewol.internal.JsonHelper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A theme: a semantic palette ({@code background}, {@code surface},
 * {@code primary}, {@code text}...), metrics ({@code spacing},
 * {@code border-width}, {@code radius}...) and named styles. Styles refer to
 * the palette and the metrics ({@code "@primary"}, {@code "@radius"}), so a
 * theme that extends another one may change its palette alone: the built-in
 * {@code dark} theme is the {@code light} one with another palette.
 * <p>
 * File format (JSON, read with jackson; comments and trailing commas allowed):
 * <pre>
 * {
 *   "name": "my-theme",
 *   "extends": "light",                 // a built-in name or a Uri; optional
 *   "palette": { "primary": "#7C3AED", "hover": "alpha(@text, 0.06)" },
 *   "metrics": { "radius": 6 },
 *   "styles": {
 *     "Button": { "border-radius": "@radius",
 *                 "states": { "hover": { "background": "mix(@base, @text, 0.08)" } } },
 *     "Button.primary": { "background": "@primary", "text-color": "@onPrimary" }
 *   }
 * }
 * </pre>
 * Values: {@code "#RGB[A]"}, {@code "#RRGGBB[AA]"}, a color name,
 * {@code "transparent"}, {@code "@token"} (palette first, then metrics),
 * {@code "@base"} (in a state: the value of the same property in the base of
 * the style), {@code "mix(a, b, t)"}, {@code "alpha(c, a)"}, numbers, booleans
 * and lists of numbers or references (insets: CSS order). A style
 * "A.b" extends "A" unless it says {@code "extends"}; its states inherit from
 * its parent's states.
 */
public final class Theme {
	private static final Logger LOGGER = LoggerFactory.getLogger(Theme.class);
	/** The themes shipped with ewol. */
	public static final String LIGHT = "light";
	public static final String DARK = "dark";
	private static final String BUILTIN_FOLDER = "/resources/ewol/theme/";
	private static final Map<String, Theme> BUILTIN_CACHE = new HashMap<>();

	private final String name;
	private final Map<String, Object> rawPalette;
	private final Map<String, Object> rawMetrics;
	private final Map<String, StyleDefinition> styles;
	private final Map<String, Color> palette = new HashMap<>();
	private final Map<String, Float> metrics = new HashMap<>();
	private final Map<String, Style> compiled = new HashMap<>();
	private final Map<String, String> rawIcons;
	private final Map<String, Uri> icons = new HashMap<>();

	/**
	 * A built-in theme ({@link #LIGHT}, {@link #DARK}), read once.
	 * @param themeName its name
	 * @return the theme
	 * @throws IllegalArgumentException if ewol has no such theme or its file is broken
	 */
	public static synchronized Theme builtin(final String themeName) {
		final Theme cached = BUILTIN_CACHE.get(themeName);
		if (cached != null) {
			return cached;
		}
		final String path = BUILTIN_FOLDER + themeName + ".json";
		try (InputStream stream = Theme.class.getResourceAsStream(path)) {
			if (stream == null) {
				throw new IllegalArgumentException("No built-in theme '" + themeName + "' (" + path + ")");
			}
			final Theme out = fromJson(JsonHelper.parse(new String(stream.readAllBytes(), "UTF-8")));
			BUILTIN_CACHE.put(themeName, out);
			return out;
		} catch (final IOException ex) {
			throw new IllegalArgumentException("Can not read the built-in theme '" + themeName + "'", ex);
		}
	}

	/**
	 * Read a theme file of an application.
	 * @param uri the JSON file
	 * @return the theme
	 * @throws IllegalArgumentException if the file can not be read or is broken
	 */
	public static Theme load(final Uri uri) {
		try {
			return fromJson(JsonHelper.parse(uri));
		} catch (final IOException ex) {
			throw new IllegalArgumentException("Can not read the theme " + uri, ex);
		}
	}

	/**
	 * Read a theme from its JSON text.
	 * @param json the text
	 * @return the theme
	 * @throws IllegalArgumentException if the text is broken
	 */
	public static Theme parse(final String json) {
		try {
			return fromJson(JsonHelper.parse(json));
		} catch (final IOException ex) {
			throw new IllegalArgumentException("Can not parse the theme", ex);
		}
	}

	/**
	 * Read a theme from its JSON tree.
	 * @param root the JSON object
	 * @return the theme
	 */
	public static Theme fromJson(final JsonNode root) {
		if (root == null || !root.isObject()) {
			throw new IllegalArgumentException("A theme must be a JSON object");
		}
		final String themeName = root.has("name") ? root.get("name").asText() : "unnamed";
		final Map<String, Object> palette = readMap(root.get("palette"), "palette");
		final Map<String, Object> metrics = readMap(root.get("metrics"), "metrics");
		final Map<String, StyleDefinition> styles = new LinkedHashMap<>();
		final JsonNode stylesNode = root.get("styles");
		if (stylesNode != null) {
			if (!stylesNode.isObject()) {
				throw new IllegalArgumentException("'styles' must be an object");
			}
			final Iterator<Map.Entry<String, JsonNode>> it = stylesNode.fields();
			while (it.hasNext()) {
				final Map.Entry<String, JsonNode> entry = it.next();
				try {
					styles.put(entry.getKey(), StyleDefinition.fromJson(entry.getValue()));
				} catch (final IllegalArgumentException ex) {
					throw new IllegalArgumentException("Style '" + entry.getKey() + "': " + ex.getMessage(), ex);
				}
			}
		}
		final Map<String, String> icons = new LinkedHashMap<>();
		final JsonNode iconsNode = root.get("icons");
		if (iconsNode != null && !iconsNode.isNull()) {
			if (!iconsNode.isObject()) {
				throw new IllegalArgumentException("'icons' must be an object: icon name to url(path)");
			}
			final Iterator<Map.Entry<String, JsonNode>> it = iconsNode.fields();
			while (it.hasNext()) {
				final Map.Entry<String, JsonNode> entry = it.next();
				if (!entry.getValue().isTextual()) {
					throw new IllegalArgumentException("Icon '" + entry.getKey() + "': a url(path), got " + entry.getValue());
				}
				icons.put(entry.getKey(), entry.getValue().asText());
			}
		}
		final JsonNode parentNode = root.get("extends");
		if (parentNode == null || parentNode.isNull()) {
			return new Theme(themeName, palette, metrics, styles, icons);
		}
		final String parentName = parentNode.asText();
		final Theme parent = parentName.contains(":") || parentName.contains("/") ? load(Uri.valueOf(parentName))
				: builtin(parentName);
		return parent.derive(themeName, palette, metrics, styles, icons);
	}

	private static Map<String, Object> readMap(final JsonNode node, final String what) {
		final Map<String, Object> out = new LinkedHashMap<>();
		if (node == null || node.isNull()) {
			return out;
		}
		if (!node.isObject()) {
			throw new IllegalArgumentException("'" + what + "' must be an object");
		}
		final Iterator<Map.Entry<String, JsonNode>> it = node.fields();
		while (it.hasNext()) {
			final Map.Entry<String, JsonNode> entry = it.next();
			out.put(entry.getKey(), StyleDefinition.fromJsonValue(entry.getValue()));
		}
		return out;
	}

	/**
	 * A theme from its parts; palette and metrics are resolved at once (an
	 * unknown reference is logged and dropped).
	 * @param name its name
	 * @param rawPalette palette name to raw value
	 * @param rawMetrics metric name to raw value
	 * @param styles style name to definition
	 */
	public Theme(final String name, final Map<String, Object> rawPalette, final Map<String, Object> rawMetrics,
			final Map<String, StyleDefinition> styles) {
		this(name, rawPalette, rawMetrics, styles, Map.of());
	}

	/**
	 * A theme from its parts, with icons of its own.
	 * @param name its name
	 * @param rawPalette palette name to raw value
	 * @param rawMetrics metric name to raw value
	 * @param styles style name to definition
	 * @param rawIcons icon name ({@code "check"}, {@code "arrow-down"}...) to its image, {@code url(path)} or a path
	 *     ({@link #iconUri(String)}); a bad one is logged and dropped
	 */
	public Theme(final String name, final Map<String, Object> rawPalette, final Map<String, Object> rawMetrics,
			final Map<String, StyleDefinition> styles, final Map<String, String> rawIcons) {
		this.name = name;
		this.rawIcons = Collections.unmodifiableMap(new LinkedHashMap<>(rawIcons));
		for (final Map.Entry<String, String> entry : this.rawIcons.entrySet()) {
			final Uri uri = resolveImage(entry.getValue(), "icons", entry.getKey());
			if (uri != null) {
				this.icons.put(entry.getKey(), uri);
			}
		}
		this.rawPalette = Collections.unmodifiableMap(new LinkedHashMap<>(rawPalette));
		this.rawMetrics = Collections.unmodifiableMap(new LinkedHashMap<>(rawMetrics));
		this.styles = Collections.unmodifiableMap(new LinkedHashMap<>(styles));
		for (final Map.Entry<String, Object> entry : this.rawMetrics.entrySet()) {
			// a text metric ("motion": "all 120ms ease-out") is a value for the keys that read a text (the motion, the
			// sounds): read where it is used
			if (entry.getValue() instanceof final String text && !text.trim().startsWith("@")) {
				continue;
			}
			resolveMetric(entry.getKey(), new HashSet<>());
		}
		for (final String key : this.rawPalette.keySet()) {
			resolvePalette(key, new HashSet<>());
		}
	}

	/**
	 * A theme made of this one with other values on top, key by key (a style
	 * is merged property by property).
	 * @param newName the name of the new theme
	 * @param overPalette palette entries that win
	 * @param overMetrics metrics that win
	 * @param overStyles styles merged on top of this theme's ones
	 * @return the new theme
	 */
	public Theme derive(final String newName, final Map<String, Object> overPalette,
			final Map<String, Object> overMetrics, final Map<String, StyleDefinition> overStyles) {
		return derive(newName, overPalette, overMetrics, overStyles, Map.of());
	}

	/**
	 * A theme made of this one with other values on top, its icons included.
	 * @param newName the name of the new theme
	 * @param overPalette palette entries that win
	 * @param overMetrics metrics that win
	 * @param overStyles styles merged on top of this theme's ones
	 * @param overIcons icons that win
	 * @return the new theme
	 */
	public Theme derive(final String newName, final Map<String, Object> overPalette,
			final Map<String, Object> overMetrics, final Map<String, StyleDefinition> overStyles,
			final Map<String, String> overIcons) {
		final Map<String, String> outIcons = new LinkedHashMap<>(this.rawIcons);
		outIcons.putAll(overIcons);
		final Map<String, Object> outPalette = new LinkedHashMap<>(this.rawPalette);
		outPalette.putAll(overPalette);
		final Map<String, Object> outMetrics = new LinkedHashMap<>(this.rawMetrics);
		outMetrics.putAll(overMetrics);
		final Map<String, StyleDefinition> outStyles = new LinkedHashMap<>(this.styles);
		for (final Map.Entry<String, StyleDefinition> entry : overStyles.entrySet()) {
			final StyleDefinition previous = outStyles.get(entry.getKey());
			outStyles.put(entry.getKey(),
					previous == null ? entry.getValue().copy() : previous.mergedWith(entry.getValue()));
		}
		return new Theme(newName, outPalette, outMetrics, outStyles, outIcons);
	}

	/**
	 * This theme with more styles merged on top (the styles an application
	 * defined with {@link ThemeManager#defineStyle}).
	 * @param overStyles the styles that win
	 * @return the new theme, this one if there is none
	 */
	public Theme withStyles(final Map<String, StyleDefinition> overStyles) {
		if (overStyles.isEmpty()) {
			return this;
		}
		return derive(this.name, Map.of(), Map.of(), overStyles, Map.of());
	}

	/** The name of the theme. */
	public String getName() {
		return this.name;
	}

	/**
	 * A color of the palette.
	 * @param token its name ("primary", "text"...)
	 * @return the color, null if the palette has no such entry
	 */
	public Color color(final String token) {
		return this.palette.get(token);
	}

	/**
	 * A color of the palette, or a fallback.
	 * @param token its name
	 * @param fallback the color if the palette has no such entry
	 * @return the color
	 */
	public Color color(final String token, final Color fallback) {
		final Color out = this.palette.get(token);
		return out != null ? out : fallback;
	}

	/**
	 * A metric.
	 * @param metricName its name ("spacing", "radius"...)
	 * @param fallback the value if the theme has no such metric
	 * @return the value
	 */
	public float metric(final String metricName, final float fallback) {
		final Float out = this.metrics.get(metricName);
		return out != null ? out : fallback;
	}

	/** The names of the palette entries. */
	public Set<String> paletteNames() {
		return this.rawPalette.keySet();
	}

	/** The names of the styles the theme defines. */
	public Set<String> styleNames() {
		return this.styles.keySet();
	}

	/**
	 * Whether the theme defines a style of this name itself (a variant
	 * "A.b" it does not define is still served by {@link #style}).
	 * @param styleName the name
	 * @return true if it is defined
	 */
	public boolean hasStyle(final String styleName) {
		return this.styles.containsKey(styleName);
	}

	/** The definition of a style as written, null if the theme has none. */
	public StyleDefinition definition(final String styleName) {
		return this.styles.get(styleName);
	}

	/**
	 * A style compiled against this theme (cached).
	 * @param styleName its name
	 * @return the style; one the theme does not know takes what its parents
	 *         ("A" for "A.b") define, else nothing ({@link Style#EMPTY} values)
	 */
	public synchronized Style style(final String styleName) {
		final Style cached = this.compiled.get(styleName);
		if (cached != null) {
			return cached;
		}
		final StyleDefinition merged = mergedDefinition(styleName, new HashSet<>());
		final Style out = merged == null ? new Style(styleName, Map.of(), emptyStateArray())
				: compile(styleName, merged);
		this.compiled.put(styleName, out);
		return out;
	}

	@SuppressWarnings("unchecked")
	private static Map<String, Object>[] emptyStateArray() {
		final Map<String, Object>[] out = new Map[StyleState.PRIORITY.length];
		for (int iii = 0; iii < out.length; iii++) {
			out[iii] = Map.of();
		}
		return out;
	}

	/** The parent of a style: the one it names, else the name before its last dot. */
	private String parentOf(final String styleName, final StyleDefinition definition) {
		if (definition != null && definition.getParent() != null) {
			return definition.getParent();
		}
		final int dot = styleName.lastIndexOf('.');
		return dot > 0 ? styleName.substring(0, dot) : null;
	}

	/** The raw definition of a style with all its parents merged under it, null if none of them is defined. */
	private StyleDefinition mergedDefinition(final String styleName, final Set<String> visiting) {
		if (!visiting.add(styleName)) {
			LOGGER.error("Theme '{}': the style '{}' extends itself", this.name, styleName);
			return null;
		}
		final StyleDefinition own = this.styles.get(styleName);
		final String parentName = parentOf(styleName, own);
		final StyleDefinition parent = parentName == null ? null : mergedDefinition(parentName, visiting);
		if (parent == null) {
			return own == null ? null : own.copy();
		}
		return parent.mergedWith(own);
	}

	private Style compile(final String styleName, final StyleDefinition merged) {
		final Map<String, Object> base = new HashMap<>();
		for (final Map.Entry<String, Object> entry : merged.getProperties().entrySet()) {
			final Object value = resolve(entry.getValue(), null, styleName, entry.getKey());
			if (value != null) {
				base.put(entry.getKey(), value);
			}
		}
		final Map<String, Object>[] states = emptyStateArray();
		for (int iii = 0; iii < StyleState.PRIORITY.length; iii++) {
			final Map<String, Object> raw = merged.getStateProperties(StyleState.PRIORITY[iii]);
			if (raw.isEmpty()) {
				continue;
			}
			final Map<String, Object> resolved = new HashMap<>();
			for (final Map.Entry<String, Object> entry : raw.entrySet()) {
				final Object value = resolve(entry.getValue(), base.get(entry.getKey()), styleName, entry.getKey());
				if (value != null) {
					resolved.put(entry.getKey(), value);
				}
			}
			states[iii] = resolved;
		}
		return new Style(styleName, base, states);
	}

	// ------------------------------------------------------------------
	// Values
	// ------------------------------------------------------------------

	private Float resolveMetric(final String key, final Set<String> visiting) {
		final Float cached = this.metrics.get(key);
		if (cached != null) {
			return cached;
		}
		final Object raw = this.rawMetrics.get(key);
		Float out = null;
		if (raw instanceof final Float number) {
			out = number;
		} else if (raw instanceof final String text && text.startsWith("@") && visiting.add(key)) {
			out = resolveMetric(text.substring(1).trim(), visiting);
		}
		if (out == null) {
			LOGGER.error("Theme '{}': the metric '{}' is not a number: {}", this.name, key, raw);
			return null;
		}
		this.metrics.put(key, out);
		return out;
	}

	private Color resolvePalette(final String key, final Set<String> visiting) {
		final Color cached = this.palette.get(key);
		if (cached != null) {
			return cached;
		}
		if (!visiting.add(key)) {
			LOGGER.error("Theme '{}': the palette entry '{}' refers to itself", this.name, key);
			return null;
		}
		final Object raw = this.rawPalette.get(key);
		final Object value = raw instanceof final String text ? resolveText(text, null, visiting, "palette", key) : raw;
		if (!(value instanceof final Color color)) {
			LOGGER.error("Theme '{}': the palette entry '{}' is not a color: {}", this.name, key, raw);
			return null;
		}
		this.palette.put(key, color);
		return color;
	}

	/** The typed value of a raw one (Color, Float, Boolean, String or a list of them). */
	private Object resolve(final Object raw, final Object baseValue, final String styleName, final String key) {
		if (SHAPE_KEY.equals(key) || CORNER_SHAPE_KEY.equals(key)) {
			return resolveShape(raw, styleName, key);
		}
		if (BorderImage.isKey(key) || BackgroundImage.isKey(key)) {
			return resolveImageValue(raw, styleName, key);
		}
		if (IMAGE_RENDERING_KEY.equals(key)) {
			return resolveImageRendering(raw, styleName, key);
		}
		if (isTextKey(key)) {
			return resolveTextKey(raw, styleName, key);
		}
		if (Transition.isKey(key) || OpenAnimation.isKey(key)) {
			return resolveMotion(raw, styleName, key);
		}
		if (SoundPlayer.isKey(key)) {
			return resolveSound(raw, styleName, key);
		}
		if (raw instanceof final String text) {
			return resolveText(text, baseValue, new HashSet<>(), styleName, key);
		}
		if (raw instanceof final List<?> list) {
			final List<Object> out = new ArrayList<>(list.size());
			for (final Object element : list) {
				out.add(resolve(element, null, styleName, key));
			}
			return Collections.unmodifiableList(out);
		}
		return raw;
	}

	/** The key of the shape of a box ({@link BoxShape#parse(String)}). */
	public static final String SHAPE_KEY = "shape";
	/** The key of the kind of the corners of a box ({@link BoxShape#parseCorners(String)}). */
	public static final String CORNER_SHAPE_KEY = "corner-shape";

	/**
	 * The value of {@code shape} or {@code corner-shape}: a {@link BoxShape} (a shape already built is kept); a bad
	 * one is logged with the reason and dropped.
	 */
	private Object resolveShape(final Object raw, final String styleName, final String key) {
		if (raw == null || raw instanceof BoxShape) {
			return raw;
		}
		String text = null;
		if (raw instanceof final String value) {
			text = value;
		} else if (raw instanceof final List<?> list && CORNER_SHAPE_KEY.equals(key)) {
			// corner-shape as a list of words: ["bevel", "round", "bevel", "round"]
			final StringBuilder words = new StringBuilder();
			for (final Object element : list) {
				words.append(element).append(' ');
			}
			text = words.toString();
		}
		if (text == null || text.isBlank()) {
			LOGGER.error("Theme '{}', {} '{}': a shape is a text, got '{}'", this.name, styleName, key, raw);
			return null;
		}
		try {
			return CORNER_SHAPE_KEY.equals(key) ? BoxShape.parseCorners(text) : BoxShape.parse(text);
		} catch (final IllegalArgumentException ex) {
			LOGGER.error("Theme '{}', {} '{}': {}", this.name, styleName, key, ex.getMessage());
			return null;
		}
	}

	/** The key of the fonts of a text ({@link FontFamily}): {@code "Name", url(font.svg), serif}. */
	public static final String FONT_FAMILY_KEY = "font-family";
	/** The key of the weight of a text: {@code bold} (or 600 and more), {@code normal}; a {@link Boolean}. */
	public static final String FONT_WEIGHT_KEY = "font-weight";
	/** The key of the slant of a text: {@code italic} or {@code oblique}, {@code normal}; a {@link Boolean}. */
	public static final String FONT_STYLE_KEY = "font-style";
	/** The key of the room added after each letter, in px ({@code normal} = 0); a {@link Float}. */
	public static final String LETTER_SPACING_KEY = "letter-spacing";
	/** The key of the case of a text: {@code uppercase}, {@code lowercase}, {@code none}; the {@link String} kept. */
	public static final String TEXT_TRANSFORM_KEY = "text-transform";
	/** The key of the shadows of a text ({@link TextEffects#parseShadows}); a list of {@link TextEffects.Shadow}. */
	public static final String TEXT_SHADOW_KEY = "text-shadow";
	/** The key of the outline of a text ({@link TextEffects#parseStroke}); a {@link TextEffects.Stroke}. */
	public static final String TEXT_STROKE_KEY = "-webkit-text-stroke";
	/** The same as {@link #TEXT_STROKE_KEY}, without the prefix of the browsers. */
	public static final String TEXT_STROKE_SHORT_KEY = "text-stroke";

	private static boolean isTextKey(final String key) {
		return FONT_FAMILY_KEY.equals(key) || FONT_WEIGHT_KEY.equals(key) || FONT_STYLE_KEY.equals(key)
				|| LETTER_SPACING_KEY.equals(key) || TEXT_TRANSFORM_KEY.equals(key) || TEXT_SHADOW_KEY.equals(key)
				|| TEXT_STROKE_KEY.equals(key) || TEXT_STROKE_SHORT_KEY.equals(key);
	}

	/** The value of a key of the font or of the effects of a text; a bad one is logged with the reason and dropped. */
	private Object resolveTextKey(final Object raw, final String styleName, final String key) {
		if (raw == null || raw instanceof FontFamily || raw instanceof TextEffects.Stroke || raw instanceof Boolean
				&& (FONT_WEIGHT_KEY.equals(key) || FONT_STYLE_KEY.equals(key))) {
			return raw;
		}
		if (raw instanceof final List<?> list && TEXT_SHADOW_KEY.equals(key)
				&& list.stream().allMatch(TextEffects.Shadow.class::isInstance)) {
			return raw;
		}
		final String text;
		if (raw instanceof final String value) {
			text = value.trim();
		} else if (raw instanceof Float || raw instanceof Integer || raw instanceof Double) {
			text = raw.toString();
		} else {
			LOGGER.error("Theme '{}', {} '{}': a text is expected, got '{}'", this.name, styleName, key, raw);
			return null;
		}
		try {
			if (text.startsWith("@") && text.chars().noneMatch(Character::isWhitespace)) {
				// a metric of the theme (a letter-spacing, a stroke width)
				final Object metric = resolveText(text, null, new HashSet<>(), styleName, key);
				if (metric == null) {
					return null;
				}
				return resolveTextKey(metric, styleName, key);
			}
			final String lower = text.toLowerCase(Locale.ROOT);
			final Function<String, Color> colors = word -> {
				final Object color = resolveText(word, null, new HashSet<>(), styleName, key);
				if (color instanceof final Color out) {
					return out;
				}
				throw new IllegalArgumentException("'" + word + "' is not a color nor a length");
			};
			return switch (key) {
				case FONT_FAMILY_KEY -> {
					final FontFamily family = FontFamily.parse(text, this::imageUri);
					for (final Uri missing : family.getMissingFiles()) {
						LOGGER.error("Theme '{}', {} '{}': the font file '{}' is not found, the next font is used",
								this.name, styleName, key, missing);
					}
					yield family;
				}
				case FONT_WEIGHT_KEY -> switch (lower) {
					case "bold", "bolder" -> Boolean.TRUE;
					case "normal", "lighter" -> Boolean.FALSE;
					default -> {
						final Float weight = TextEffects.length(lower);
						if (weight == null || weight < 100 || weight > 1000) {
							throw new IllegalArgumentException("normal, bold, or a weight from 100 to 1000, got '" + text
									+ "'");
						}
						yield weight >= 600;
					}
				};
				case FONT_STYLE_KEY -> switch (lower) {
					case "italic", "oblique" -> Boolean.TRUE;
					case "normal" -> Boolean.FALSE;
					default -> throw new IllegalArgumentException("normal, italic or oblique, got '" + text + "'");
				};
				case LETTER_SPACING_KEY -> {
					if ("normal".equals(lower)) {
						yield 0.0f;
					}
					final Float spacing = TextEffects.length(lower);
					if (spacing == null) {
						throw new IllegalArgumentException("a length in px or normal, got '" + text + "'");
					}
					yield spacing;
				}
				case TEXT_TRANSFORM_KEY -> switch (lower) {
					case "uppercase", "lowercase", "none" -> lower;
					default -> throw new IllegalArgumentException("uppercase, lowercase or none, got '" + text + "'");
				};
				case TEXT_SHADOW_KEY -> {
					final List<TextEffects.Shadow> shadows = TextEffects.parseShadows(text, colors);
					warnPastReach(new TextEffects(shadows, TextEffects.Stroke.NONE), styleName, key);
					yield shadows;
				}
				default -> {
					final TextEffects.Stroke stroke = TextEffects.parseStroke(text, colors);
					warnPastReach(new TextEffects(List.of(), stroke), styleName, key);
					yield stroke;
				}
			};
		} catch (final IllegalArgumentException ex) {
			LOGGER.error("Theme '{}', {} '{}': {}", this.name, styleName, key, ex.getMessage());
			return null;
		}
	}

	/** Log an effect that reads farther than the room of the atlas: it is drawn cut down to that room. */
	private void warnPastReach(final TextEffects effects, final String styleName, final String key) {
		if (effects.getReach() > TextEffects.getMaxReach()) {
			LOGGER.warn("Theme '{}', {} '{}': the outline and 1.5 x the blur reach {}px, more than the {}px drawn (cut down)",
					this.name, styleName, key, effects.getReach(), TextEffects.getMaxReach());
		}
	}

	/** The key of the sampling of the images of a style: {@code auto} (smooth) or {@code pixelated} (the nearest texel). */
	public static final String IMAGE_RENDERING_KEY = "image-rendering";

	/**
	 * The value of a key of {@link BorderImage} or {@link BackgroundImage} (a value already built is kept; a number or
	 * a list of them is read as its text); a bad one is logged with the reason and dropped.
	 */
	private Object resolveImageValue(final Object raw, final String styleName, final String key) {
		if (raw == null || raw instanceof BorderImage || raw instanceof BackgroundImage) {
			return raw;
		}
		final String text;
		if (raw instanceof final String value) {
			text = value;
		} else if (raw instanceof final Float number) {
			text = number.toString();
		} else if (raw instanceof final List<?> list) {
			final StringBuilder words = new StringBuilder();
			for (final Object element : list) {
				words.append(element).append(' ');
			}
			text = words.toString();
		} else {
			LOGGER.error("Theme '{}', {} '{}': a text is expected, got '{}'", this.name, styleName, key, raw);
			return null;
		}
		try {
			return BorderImage.isKey(key) ? BorderImage.parse(key, text, this::imageUri)
					: BackgroundImage.parse(key, text, this::imageUri);
		} catch (final IllegalArgumentException ex) {
			LOGGER.error("Theme '{}', {} '{}': {}", this.name, styleName, key, ex.getMessage());
			return null;
		}
	}

	/** {@code image-rendering}: true for the nearest texel ({@code pixelated}, {@code crisp-edges}), false for smooth. */
	private Object resolveImageRendering(final Object raw, final String styleName, final String key) {
		if (raw instanceof Boolean) {
			return raw;
		}
		final String text = raw instanceof final String value ? value.trim().toLowerCase(Locale.ROOT) : String.valueOf(raw);
		return switch (text) {
			case "pixelated", "crisp-edges" -> Boolean.TRUE;
			case "auto", "smooth" -> Boolean.FALSE;
			default -> {
				LOGGER.error("Theme '{}', {} '{}': auto, smooth, pixelated or crisp-edges, got '{}'", this.name, styleName,
						key, raw);
				yield null;
			}
		};
	}

	/**
	 * The image a path of this theme names: the one place where a {@code url(...)} of a theme (an image, an icon)
	 * becomes a URI. A path with a group ({@code DATA:/frame.png}, {@code THEME:icon/x.svg?lib=ewol}) is read as is,
	 * a bare path ({@code frame.png}) is in {@code DATA}.
	 * @param path the text between the parentheses of {@code url(...)}, quotes removed
	 * @return the URI
	 */
	public Uri imageUri(final String path) {
		return fileUri(path);
	}

	/**
	 * The file a path of this theme names (an image, a font, a sound): the one place where a path of a theme becomes a
	 * URI. A path with a group ({@code DATA:/click.wav}) is read as is, a bare path ({@code click.wav}) is in
	 * {@code DATA}.
	 * @param path the path, or the text between the parentheses of {@code url(...)}, quotes removed
	 * @return the URI
	 */
	public Uri fileUri(final String path) {
		return Uri.valueOf(path.trim());
	}

	/**
	 * The value of a key of the animations ({@link Transition}, {@link OpenAnimation}); a bad one is logged with the
	 * reason and dropped.
	 */
	private Object resolveMotion(final Object rawValue, final String styleName, final String key) {
		final Object raw = followReference(rawValue, styleName, key);
		if (raw == null) {
			return null;
		}
		try {
			if (OpenAnimation.isKey(key)) {
				if (raw instanceof OpenAnimation) {
					return raw;
				}
				if (!(raw instanceof final String text)) {
					throw new IllegalArgumentException("an animation is a text, as 'fade scale(0.95) 150ms ease-out', got "
							+ raw);
				}
				return OpenAnimation.parse(text);
			}
			return Transition.parseValue(key, raw);
		} catch (final IllegalArgumentException ex) {
			LOGGER.error("Theme '{}', {} '{}': {}", this.name, styleName, key, ex.getMessage());
			return null;
		}
	}

	/**
	 * The value a {@code "@name"} gives to a key that reads a text (the motion, the sounds): the metric of that name,
	 * followed through its own references ({@code "transition": "@motion"} with {@code "metrics": {"motion": "all
	 * 120ms ease-out"}}). Another value is kept; an unknown name or a loop is logged and gives null.
	 */
	private Object followReference(final Object raw, final String styleName, final String key) {
		Object value = raw;
		final Set<String> visiting = new HashSet<>();
		while (value instanceof final String text && text.trim().startsWith("@")) {
			final String ref = text.trim().substring(1).trim();
			if (!this.rawMetrics.containsKey(ref) || !visiting.add(ref)) {
				LOGGER.error("Theme '{}', {} '{}': unknown reference '{}' (a text of the metrics)", this.name, styleName,
						key, text);
				return null;
			}
			value = this.rawMetrics.get(ref);
		}
		return value;
	}

	/**
	 * The value of a sound key ({@link SoundPlayer}): the file of {@code url(path)} or a bare path, the text
	 * {@code none} kept (a state that silences the sound of the base); a bad one is logged and dropped.
	 */
	private Object resolveSound(final Object rawValue, final String styleName, final String key) {
		final Object raw = followReference(rawValue, styleName, key);
		if (raw == null) {
			return null;
		}
		if (raw instanceof Uri) {
			return raw;
		}
		if (!(raw instanceof final String text)) {
			LOGGER.error("Theme '{}', {} '{}': a sound is url(file.wav) or none, got '{}'", this.name, styleName, key, raw);
			return null;
		}
		if (text.trim().equalsIgnoreCase("none")) {
			return "none";
		}
		final String value = text.trim();
		final String lower = value.toLowerCase(Locale.ROOT);
		if (lower.startsWith("url(") && value.endsWith(")")) {
			String path = value.substring(4, value.length() - 1).trim();
			if (path.length() >= 2 && (path.charAt(0) == '"' || path.charAt(0) == '\'')
					&& path.charAt(path.length() - 1) == path.charAt(0)) {
				path = path.substring(1, path.length() - 1).trim();
			}
			if (!path.isEmpty()) {
				return fileUri(path);
			}
		} else if (!value.isEmpty() && value.chars().noneMatch(Character::isWhitespace) && !value.contains("(")) {
			return fileUri(value);
		}
		LOGGER.error("Theme '{}', {} '{}': a sound is url(file.wav), a path or none, got '{}'", this.name, styleName,
				key, raw);
		return null;
	}

	/** An image of the theme from {@code url(path)} or a bare path, null (logged) when it is not one. */
	private Uri resolveImage(final String text, final String styleName, final String key) {
		final String value = text.trim();
		try {
			if (value.toLowerCase(Locale.ROOT).startsWith("url(")) {
				return BackgroundImage.parse(BackgroundImage.KEY, value, this::imageUri).source();
			}
			if (value.isEmpty() || value.chars().anyMatch(Character::isWhitespace)) {
				throw new IllegalArgumentException("a url(path) or a path, got '" + text + "'");
			}
			return imageUri(value);
		} catch (final IllegalArgumentException ex) {
			LOGGER.error("Theme '{}', {} '{}': {}", this.name, styleName, key, ex.getMessage());
			return null;
		}
	}

	/**
	 * The image of an icon ewol draws ({@code check}, {@code arrow-down}, {@code close}...): the one of the theme's
	 * {@code "icons"} section, else ewol's own ({@code THEME:icon/NAME.svg?lib=ewol}). An icon is an SVG drawn in the
	 * color of its widget (its black is tinted).
	 * @param iconName the name
	 * @return its image
	 */
	public Uri iconUri(final String iconName) {
		final Uri own = this.icons.get(iconName);
		return own != null ? own : defaultIconUri(iconName);
	}

	/**
	 * The image ewol ships for an icon.
	 * @param iconName the name
	 * @return {@code THEME:icon/NAME.svg?lib=ewol}
	 */
	public static Uri defaultIconUri(final String iconName) {
		return new Uri("THEME", "icon/" + iconName + ".svg", "ewol");
	}

	/** The names of the icons the theme replaces. */
	public Set<String> iconNames() {
		return this.rawIcons.keySet();
	}

	private Object resolveText(final String raw, final Object baseValue, final Set<String> visiting,
			final String styleName, final String key) {
		final String text = raw.trim();
		if (text.startsWith("@")) {
			final String ref = text.substring(1).trim();
			if ("base".equals(ref)) {
				return baseValue;
			}
			if (this.rawPalette.containsKey(ref)) {
				return resolvePalette(ref, visiting);
			}
			if (this.rawMetrics.containsKey(ref)) {
				return resolveMetric(ref, new HashSet<>());
			}
			LOGGER.error("Theme '{}', {} '{}': unknown reference '{}'", this.name, styleName, key, text);
			return null;
		}
		final int open = text.indexOf('(');
		if (open > 0 && text.endsWith(")")) {
			final String function = text.substring(0, open).trim();
			if ("mix".equals(function) || "alpha".equals(function)) {
				final List<String> args = splitArguments(text.substring(open + 1, text.length() - 1));
				return function(function, args, baseValue, visiting, styleName, key);
			}
			if ("linear-gradient".equals(function) || "radial-gradient".equals(function)) {
				final List<String> args = splitArguments(text.substring(open + 1, text.length() - 1));
				return gradient("linear-gradient".equals(function), args, baseValue, visiting, styleName, key);
			}
		}
		if ("transparent".equalsIgnoreCase(text) || "none".equalsIgnoreCase(text)) {
			return Color.NONE;
		}
		if (text.startsWith("#") || Color.get(text) != null) {
			try {
				return Color.valueOf(text);
			} catch (final Exception ex) {
				LOGGER.error("Theme '{}', {} '{}': bad color '{}'", this.name, styleName, key, text);
				return null;
			}
		}
		return text;
	}

	private Object function(final String function, final List<String> args, final Object baseValue,
			final Set<String> visiting, final String styleName, final String key) {
		final List<Object> values = new ArrayList<>(args.size());
		for (final String arg : args) {
			final Float number = parseNumber(arg);
			values.add(number != null ? number : resolveText(arg, baseValue, new HashSet<>(visiting), styleName, key));
		}
		if ("mix".equals(function) && values.size() == 3 && values.get(2) instanceof final Float ratio) {
			if (values.get(0) instanceof final Color first && values.get(1) instanceof final Color second) {
				return mix(first, second, ratio);
			}
			// a gradient mixed with a color: each stop is mixed (the states of a theme work on a gradient)
			if (values.get(0) instanceof final Gradient first && values.get(1) instanceof final Color second) {
				return first.map(color -> mix(color, second, ratio));
			}
			if (values.get(0) instanceof final Color first && values.get(1) instanceof final Gradient second) {
				return second.map(color -> mix(first, color, ratio));
			}
		}
		if ("alpha".equals(function) && values.size() == 2 && values.get(1) instanceof final Float alpha) {
			final float factor = FMath.avg(0.0f, alpha, 1.0f);
			if (values.get(0) instanceof final Color color) {
				return color.withA(color.a() * factor);
			}
			if (values.get(0) instanceof final Gradient gradient) {
				return gradient.map(color -> color.withA(color.a() * factor));
			}
		}
		LOGGER.error("Theme '{}', {} '{}': bad {}({})", this.name, styleName, key, function, args);
		return null;
	}

	/** The sides of {@code linear-gradient(to ...)}, as CSS angles; two of them make a corner. */
	private static final Map<String, Float> GRADIENT_SIDES = Map.of("top", 0.0f, "right", 90.0f, "bottom", 180.0f,
			"left", 270.0f);
	/** An angle: a number, then its unit. */
	private static final String GRADIENT_ANGLE = "-?([0-9]+\\.?[0-9]*|\\.[0-9]+)(deg|turn|rad)";

	/**
	 * A gradient of the CSS syntax: {@code linear-gradient([angle | to side,] stop, stop, ...)} or
	 * {@code radial-gradient([circle | ellipse,] stop, stop, ...)}, a stop being a color (any value of the theme) and
	 * an optional position in percent; stops without position are spread evenly between their neighbours, as in CSS.
	 */
	private Object gradient(final boolean linear, final List<String> args, final Object baseValue,
			final Set<String> visiting, final String styleName, final String key) {
		final String name = linear ? "linear-gradient" : "radial-gradient";
		float angle = 180.0f;
		boolean circle = false;
		// toward a corner: its sides (0: an angle)
		int cornerX = 0;
		int cornerY = 0;
		int first = 0;
		if (!args.isEmpty()) {
			final String head = args.get(0).trim().toLowerCase(Locale.ROOT);
			if (linear && head.startsWith("to ")) {
				final String[] sides = head.substring(3).trim().split("\\s+");
				for (final String side : sides) {
					switch (side) {
						case "left" -> cornerX = cornerX == 0 ? -1 : 2;
						case "right" -> cornerX = cornerX == 0 ? 1 : 2;
						case "bottom" -> cornerY = cornerY == 0 ? -1 : 2;
						case "top" -> cornerY = cornerY == 0 ? 1 : 2;
						default -> cornerX = 2;
					}
				}
				if (sides.length > 2 || Math.abs(cornerX) > 1 || Math.abs(cornerY) > 1) {
					LOGGER.error("Theme '{}', {} '{}': bad {} direction '{}' (to top, to right, to bottom right...)",
							this.name, styleName, key, name, args.get(0));
					return null;
				}
				if (sides.length == 1) {
					angle = GRADIENT_SIDES.get(sides[0]);
					cornerX = 0;
					cornerY = 0;
				}
				first = 1;
			} else if (linear && head.matches(GRADIENT_ANGLE)) {
				angle = parseAngle(head);
				first = 1;
			} else if (!linear && (head.equals("circle") || head.equals("ellipse"))) {
				circle = head.equals("circle");
				first = 1;
			}
		}
		final int count = args.size() - first;
		if (count < 2) {
			LOGGER.error("Theme '{}', {} '{}': {} needs two colors at least: {}", this.name, styleName, key, name, args);
			return null;
		}
		final Color[] colors = new Color[count];
		final float[] positions = new float[count];
		for (int iii = 0; iii < count; iii++) {
			String stop = args.get(first + iii).trim();
			positions[iii] = Float.NaN;
			final int space = lastSpaceOutsideParentheses(stop);
			if (stop.endsWith("%") && space > 0) {
				final Float percent = parseNumber(stop.substring(space + 1, stop.length() - 1));
				if (percent == null) {
					LOGGER.error("Theme '{}', {} '{}': bad stop position in '{}'", this.name, styleName, key, stop);
					return null;
				}
				positions[iii] = percent / 100.0f;
				stop = stop.substring(0, space).trim();
			}
			final Object color = resolveText(stop, baseValue, new HashSet<>(visiting), styleName, key);
			if (!(color instanceof final Color resolved)) {
				LOGGER.error("Theme '{}', {} '{}': the stop '{}' of {} is not a color", this.name, styleName, key, stop,
						name);
				return null;
			}
			colors[iii] = resolved;
		}
		// CSS: the first and last default to 0% and 100%, the others are spread between their neighbours; a position
		// lower than one before it is raised to it
		if (Float.isNaN(positions[0])) {
			positions[0] = 0.0f;
		}
		if (Float.isNaN(positions[count - 1])) {
			positions[count - 1] = 1.0f;
		}
		for (int iii = 1; iii < count; iii++) {
			if (!Float.isNaN(positions[iii])) {
				positions[iii] = Math.max(positions[iii], positions[iii - 1]);
				continue;
			}
			int next = iii + 1;
			while (Float.isNaN(positions[next])) {
				next++;
			}
			final float from = positions[iii - 1];
			final float to = Math.max(from, positions[next]);
			for (int jjj = iii; jjj < next; jjj++) {
				positions[jjj] = from + (to - from) * (jjj - iii + 1) / (next - iii + 1);
			}
		}
		final List<Gradient.Stop> stops = new ArrayList<>(count);
		for (int iii = 0; iii < count; iii++) {
			stops.add(new Gradient.Stop(colors[iii], positions[iii]));
		}
		if (cornerX != 0) {
			return Gradient.linearToCorner(cornerX > 0, cornerY > 0, stops);
		}
		return linear ? Gradient.linear(angle, stops) : Gradient.radial(circle, stops);
	}

	private static float parseAngle(final String text) {
		if (text.endsWith("deg")) {
			return Float.parseFloat(text.substring(0, text.length() - 3));
		}
		if (text.endsWith("turn")) {
			return Float.parseFloat(text.substring(0, text.length() - 4)) * 360.0f;
		}
		return (float) Math.toDegrees(Float.parseFloat(text.substring(0, text.length() - 3)));
	}

	private static int lastSpaceOutsideParentheses(final String text) {
		int depth = 0;
		for (int iii = text.length() - 1; iii >= 0; iii--) {
			final char cc = text.charAt(iii);
			if (cc == ')') {
				depth++;
			} else if (cc == '(') {
				depth--;
			} else if (cc == ' ' && depth == 0) {
				return iii;
			}
		}
		return -1;
	}

	private static Float parseNumber(final String text) {
		try {
			return Float.parseFloat(text.trim());
		} catch (final NumberFormatException ex) {
			return null;
		}
	}

	private static List<String> splitArguments(final String text) {
		final List<String> out = new ArrayList<>();
		int depth = 0;
		int start = 0;
		for (int iii = 0; iii < text.length(); iii++) {
			final char cc = text.charAt(iii);
			if (cc == '(') {
				depth++;
			} else if (cc == ')') {
				depth--;
			} else if (cc == ',' && depth == 0) {
				out.add(text.substring(start, iii).trim());
				start = iii + 1;
			}
		}
		out.add(text.substring(start).trim());
		return out;
	}

	/**
	 * Mix two colors with their alpha taken into account (a transparent color
	 * mixed with a color gives that color, faint), {@code ratio} of the second.
	 * @param first the first color
	 * @param second the second color
	 * @param ratio 0 gives {@code first}, 1 gives {@code second}
	 * @return the mix
	 */
	public static Color mix(final Color first, final Color second, final float ratio) {
		final float tt = FMath.avg(0.0f, ratio, 1.0f);
		final float alpha = first.a() + (second.a() - first.a()) * tt;
		if (alpha <= 0.0f) {
			return Color.NONE;
		}
		final float red = (first.r() * first.a() * (1 - tt) + second.r() * second.a() * tt) / alpha;
		final float green = (first.g() * first.a() * (1 - tt) + second.g() * second.a() * tt) / alpha;
		final float blue = (first.b() * first.a() * (1 - tt) + second.b() * second.a() * tt) / alpha;
		return new Color(red, green, blue, alpha);
	}

	@Override
	public String toString() {
		return "Theme[" + this.name + "]";
	}
}
