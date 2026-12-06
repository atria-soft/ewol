package org.atriasoft.ewol.compositing;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.atriasoft.etk.Color;

/**
 * The colors of a monochrome SVG icon: the black of the drawing takes the color of the theme, the white (the background of a
 * two-color icon) another one. Shared by {@code Icon}, {@code MenuItem} and any widget that draws a stock icon.
 * <p>
 * What counts as black: {@code #000}, {@code #000000} and {@code black} in a {@code fill}, {@code stroke}, {@code stop-color},
 * {@code flood-color} or {@code lighting-color}, as an attribute or in a {@code style}; and what has no fill at all, which SVG
 * draws black: when the root {@code <svg>} has no {@code fill}, it is given one, which the elements without a fill inherit.
 */
public final class SvgTint {
	/**
	 * Regex matching color attribute values that are black or white.
	 * Captures: attribute name (group 1), color value (group 2).
	 * Handles: fill="black", stroke="#000000", fill="#FFF", style="fill:#000", etc.
	 */
	private static final Pattern COLOR_ATTR_PATTERN = Pattern.compile(
			"((?:fill|stroke|stop-color|flood-color|lighting-color)\\s*[=:]\\s*[\"']?)"
			+ "(#000(?:000)?|#fff(?:fff)?|black|white)",
			Pattern.CASE_INSENSITIVE);
	/** The opening tag of the root element, its attributes in group 1. */
	private static final Pattern ROOT_TAG = Pattern.compile("<svg\\b([^>]*)>", Pattern.CASE_INSENSITIVE);
	private static final Pattern FILL_ON_ROOT = Pattern.compile("\\bfill\\s*[=:]", Pattern.CASE_INSENSITIVE);

	/**
	 * The SVG with its black and its white replaced.
	 * @param svg the SVG text, null gives null
	 * @param black the color that takes the place of the black, and of the missing fill
	 * @param white the color that takes the place of the white, null to leave the white as it is
	 * @return the SVG with the colors applied
	 */
	public static String apply(final String svg, final Color black, final Color white) {
		if (svg == null) {
			return null;
		}
		final String blackHex = SvgTint.hex(black);
		final String whiteHex = white == null ? null : SvgTint.hex(white);
		final Matcher matcher = COLOR_ATTR_PATTERN.matcher(svg);
		final StringBuilder result = new StringBuilder();
		while (matcher.find()) {
			final String value = matcher.group(2).toLowerCase();
			final String replacement;
			if ("#000".equals(value) || "#000000".equals(value) || "black".equals(value)) {
				replacement = matcher.group(1) + blackHex;
			} else if (whiteHex == null) {
				replacement = matcher.group();
			} else {
				replacement = matcher.group(1) + whiteHex;
			}
			matcher.appendReplacement(result, Matcher.quoteReplacement(replacement));
		}
		matcher.appendTail(result);
		return SvgTint.fillRoot(result.toString(), blackHex);
	}

	/** A root without a fill gets one: the elements that have none are black, and inherit this one instead. */
	private static String fillRoot(final String svg, final String blackHex) {
		final Matcher root = ROOT_TAG.matcher(svg);
		if (!root.find() || FILL_ON_ROOT.matcher(root.group(1)).find()) {
			return svg;
		}
		return svg.substring(0, root.start(1)) + " fill=\"" + blackHex + "\"" + svg.substring(root.start(1));
	}

	/**
	 * A color as SVG writes it.
	 * @param color the color, alpha ignored
	 * @return {@code #RRGGBB}
	 */
	public static String hex(final Color color) {
		return String.format("#%02X%02X%02X", (int) (color.r() * 255), (int) (color.g() * 255), (int) (color.b() * 255));
	}

	private SvgTint() {}
}
