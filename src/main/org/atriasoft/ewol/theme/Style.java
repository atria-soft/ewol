/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Insets;
import org.atriasoft.ewol.compositing.Gradient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A style compiled against a theme: its values resolved (colors, numbers,
 * lists of numbers), its parents merged in. A value is looked for in the
 * active states of the widget by priority (see {@link StyleState}), then in
 * the base. Read only, shared by all the widgets that use it.
 */
public final class Style {
	/** The style of a name that no theme defines: everything falls back. */
	public static final Style EMPTY = new Style("", Map.of(), emptyStates());
	private static final Logger LOGGER = LoggerFactory.getLogger(Style.class);
	/** The styles and keys of the application already told missing ({@link #fellBack(String)}). */
	private static final Set<String> FELL_BACK_TOLD = ConcurrentHashMap.newKeySet();

	private final String name;
	private final Map<String, Object> base;
	/** Indexed like {@link StyleState#PRIORITY}. */
	private final Map<String, Object>[] states;

	@SuppressWarnings("unchecked")
	private static Map<String, Object>[] emptyStates() {
		final Map<String, Object>[] out = new Map[StyleState.PRIORITY.length];
		for (int iii = 0; iii < out.length; iii++) {
			out[iii] = Map.of();
		}
		return out;
	}

	Style(final String name, final Map<String, Object> base, final Map<String, Object>[] states) {
		this.name = name;
		this.base = base;
		this.states = states;
	}

	/** The values of the base, resolved (for the checks of the theme). */
	Map<String, Object> getBase() {
		return this.base;
	}

	/** The values of a state, by its index in {@link StyleState#PRIORITY} (for the checks of the theme). */
	Map<String, Object> getStateLayer(final int index) {
		return this.states[index];
	}

	/**
	 * A key of the application ({@code ThemeKeys.declare}) is read and the style has no value of it: the widget
	 * draws its default. Said once per style and key, at debug level (a widget may be drawn before the application
	 * defines its style); the keys of ewol fall back by design (a style sets only what it changes).
	 * @param key the key read
	 */
	private void fellBack(final String key) {
		if (ThemeKeys.isApplicationKey(key) && FELL_BACK_TOLD.add(this.name + '/' + key)) {
			// debug, not warn: a widget may draw before the application defines its style (it is taken at once then)
			LOGGER.debug("The style '{}' has no '{}': the widget draws its default value (set it in the style, or give "
					+ "the widget a style that has it: a class takes the style named after it)", this.name, key);
		}
	}

	/** The name of the style. */
	public String getName() {
		return this.name;
	}

	/**
	 * The resolved value of a property in a state.
	 * @param key the property
	 * @param state a mask of {@link StyleState} bits
	 * @return the value, null if the style does not set it
	 */
	public Object get(final String key, final int state) {
		if (state != StyleState.NORMAL) {
			for (int iii = 0; iii < StyleState.PRIORITY.length; iii++) {
				if ((state & StyleState.PRIORITY[iii]) != 0) {
					final Object value = this.states[iii].get(key);
					if (value != null) {
						return value;
					}
				}
			}
		}
		return this.base.get(key);
	}

	/**
	 * The layers of values that apply in a state, from the weakest to the strongest: the base, then each active
	 * state from the lowest priority up. A group of keys with a shorthand (as {@code border-image}) is resolved by
	 * walking them in this order, so that a shorthand of a stronger layer resets the longhands of the weaker ones (the
	 * CSS cascade); {@link #get(String, int)} looks at one key alone.
	 * @param state a mask of {@link StyleState} bits
	 * @return the layers (read only)
	 */
	public List<Map<String, Object>> layers(final int state) {
		final List<Map<String, Object>> out = new ArrayList<>();
		out.add(this.base);
		for (int iii = StyleState.PRIORITY.length - 1; iii >= 0; iii--) {
			if ((state & StyleState.PRIORITY[iii]) != 0 && !this.states[iii].isEmpty()) {
				out.add(this.states[iii]);
			}
		}
		return Collections.unmodifiableList(out);
	}

	/**
	 * Whether the style sets a property in a state (or in its base).
	 * @param key the property
	 * @param state a mask of {@link StyleState} bits
	 * @return true if a value is found
	 */
	public boolean has(final String key, final int state) {
		return get(key, state) != null;
	}

	/**
	 * A color property.
	 * @param key the property
	 * @param state a mask of {@link StyleState} bits
	 * @return the color, null if the style does not set it (or sets something else)
	 */
	public Color color(final String key, final int state) {
		return toColor(get(key, state));
	}

	/**
	 * A value of a style as a color: a color as is, the middle color of a gradient.
	 * @param value the value
	 * @return the color, null for another value
	 */
	public static Color toColor(final Object value) {
		if (value instanceof final Gradient gradient) {
			// what a widget that draws no gradient shows, and what the contrast of a text is judged on
			return gradient.colorAt(0.5f);
		}
		return value instanceof final Color color ? color : null;
	}

	/**
	 * A gradient property ({@code linear-gradient(...)}, {@code radial-gradient(...)}); {@link #color(String, int)}
	 * gives its middle color.
	 * @param key the property
	 * @param state a mask of {@link StyleState} bits
	 * @return the gradient, null if the style sets a plain color or nothing
	 */
	public Gradient gradient(final String key, final int state) {
		return get(key, state) instanceof final Gradient gradient ? gradient : null;
	}

	/**
	 * A color property, or a fallback.
	 * @param key the property
	 * @param state a mask of {@link StyleState} bits
	 * @param fallback the color if the style does not set it
	 * @return the color
	 */
	public Color color(final String key, final int state, final Color fallback) {
		final Color out = color(key, state);
		if (out == null) {
			fellBack(key);
			return fallback;
		}
		return out;
	}

	/**
	 * A number property.
	 * @param key the property
	 * @param state a mask of {@link StyleState} bits
	 * @param fallback the number if the style does not set it
	 * @return the number
	 */
	public float number(final String key, final int state, final float fallback) {
		final Object value = get(key, state);
		if (value instanceof final Float number) {
			return number;
		}
		if (value instanceof final List<?> list && list.size() == 1 && list.get(0) instanceof final Float number) {
			return number;
		}
		fellBack(key);
		return fallback;
	}

	/**
	 * A text property (a font name, a symbol...).
	 * @param key the property
	 * @param state a mask of {@link StyleState} bits
	 * @param fallback the text if the style does not set it
	 * @return the text
	 */
	public String text(final String key, final int state, final String fallback) {
		final Object value = get(key, state);
		if (value instanceof final String text) {
			return text;
		}
		fellBack(key);
		return fallback;
	}

	/**
	 * A boolean property.
	 * @param key the property
	 * @param state a mask of {@link StyleState} bits
	 * @param fallback the value if the style does not set it
	 * @return the value
	 */
	public boolean bool(final String key, final int state, final boolean fallback) {
		final Object value = get(key, state);
		if (value instanceof final Boolean bool) {
			return bool;
		}
		fellBack(key);
		return fallback;
	}

	/**
	 * An inset property (padding, margin, border width), in logical pixels (a widget multiplies them by the UI scale
	 * where it uses them): one number
	 * for the four sides, [vertical, horizontal], or [top, right, bottom, left].
	 * Insets change the layout: read them in the base ({@link StyleState#NORMAL}).
	 * @param key the property
	 * @param state a mask of {@link StyleState} bits
	 * @param fallback the insets if the style does not set them
	 * @return the insets
	 */
	public Insets insets(final String key, final int state, final Insets fallback) {
		final float[] sides = sides(get(key, state));
		if (sides == null) {
			return fallback;
		}
		return new Insets(sides[0], sides[1], sides[2], sides[3]);
	}

	/**
	 * A corner radius property, in logical pixels: one number for the four corners, or
	 * [top-left, top-right, bottom-right, bottom-left].
	 * @param key the property
	 * @param state a mask of {@link StyleState} bits
	 * @param fallback the radius if the style does not set it
	 * @return the radius
	 */
	public BorderRadius radius(final String key, final int state, final BorderRadius fallback) {
		final Object value = get(key, state);
		if (value instanceof final Float number) {
			return new BorderRadius(number, number, number, number);
		}
		if (value instanceof final List<?> list && list.size() == 4) {
			final float[] corners = new float[4];
			for (int iii = 0; iii < 4; iii++) {
				if (!(list.get(iii) instanceof final Float number)) {
					return fallback;
				}
				corners[iii] = number;
			}
			return new BorderRadius(corners[0], corners[1], corners[2], corners[3]);
		}
		return fallback;
	}

	/** Four sides (top, right, bottom, left) of an inset value, null if it is not one. */
	private static float[] sides(final Object value) {
		if (value instanceof final Float number) {
			return new float[] { number, number, number, number };
		}
		if (!(value instanceof final List<?> list)) {
			return null;
		}
		final float[] values = new float[list.size()];
		for (int iii = 0; iii < values.length; iii++) {
			if (!(list.get(iii) instanceof final Float number)) {
				return null;
			}
			values[iii] = number;
		}
		return switch (values.length) {
			case 1 -> new float[] { values[0], values[0], values[0], values[0] };
			case 2 -> new float[] { values[0], values[1], values[0], values[1] };
			case 4 -> values;
			default -> null;
		};
	}

	@Override
	public String toString() {
		return "Style[" + this.name + "]";
	}
}
