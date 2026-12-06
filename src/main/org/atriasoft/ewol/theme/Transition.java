/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The animated transitions of a style, as the {@code transition} of CSS: {@code "background 150ms ease-out,
 * border-color 150ms"}, {@code "all 120ms"}, or its longhands {@code transition-property}, {@code transition-duration},
 * {@code transition-timing-function} and {@code transition-delay}. When the state of a widget changes (hover, press,
 * focus...), each animated key moves from the value shown to the value of the new state, along the transition of the
 * new state (as CSS: the transition of the state reached). Immutable.
 *
 * <p>A time is {@code 150ms}, {@code 0.15s} or a bare number of milliseconds. A property is a key of the style
 * ({@code background}, {@code glow-color}...), {@code all}, or a group: {@code color} (the {@code text-color}),
 * {@code border} ({@code border-color}), {@code box-shadow} or {@code shadow} (the {@code shadow-*} keys),
 * {@code glow} ({@code glow-*}), {@code outline} ({@code outline-*}). When several items name a key, the last one
 * wins.</p>
 */
public final class Transition {
	/** The shorthand: {@code property duration [easing] [delay], ...}. */
	public static final String KEY = "transition";
	/** The longhand of the properties: {@code background, glow-color}. */
	public static final String PROPERTY_KEY = "transition-property";
	/** The longhand of the durations: {@code 150ms, 0.3s}. */
	public static final String DURATION_KEY = "transition-duration";
	/** The longhand of the easings: {@code ease-out, linear}. */
	public static final String TIMING_KEY = "transition-timing-function";
	/** The longhand of the delays: {@code 0ms, 50ms}. */
	public static final String DELAY_KEY = "transition-delay";
	/** No transition: every change is instant. */
	public static final Transition NONE = new Transition(List.of());

	/**
	 * One animated property.
	 * @param property the key, {@code all} or a group
	 * @param duration how long, in milliseconds
	 * @param easing how it moves
	 * @param delay the wait before it moves, in milliseconds
	 */
	public record Item(String property, float duration, Easing easing, float delay) {}

	private final List<Item> items;

	private Transition(final List<Item> items) {
		this.items = Collections.unmodifiableList(items);
	}

	/**
	 * A transition of its items.
	 * @param items the animated properties
	 * @return the transition
	 */
	public static Transition of(final List<Item> items) {
		return items.isEmpty() ? NONE : new Transition(new ArrayList<>(items));
	}

	/** @return the animated properties */
	public List<Item> getItems() {
		return this.items;
	}

	/** @return whether nothing is animated */
	public boolean isEmpty() {
		return this.items.isEmpty();
	}

	/**
	 * Whether a key is one of the transition ({@code transition} or a longhand).
	 * @param key the key of the style
	 * @return true for one of the five keys
	 */
	public static boolean isKey(final String key) {
		return KEY.equals(key) || PROPERTY_KEY.equals(key) || DURATION_KEY.equals(key) || TIMING_KEY.equals(key)
				|| DELAY_KEY.equals(key);
	}

	/**
	 * Read the shorthand of CSS: items separated by commas, each a property, a duration, an easing and a delay in any
	 * order (the first time is the duration, the second the delay; a missing property is {@code all}, a missing
	 * easing {@code ease}). {@code none} is no transition.
	 * @param text the value
	 * @return the transition
	 * @throws IllegalArgumentException for a bad value, the message says why
	 */
	public static Transition parse(final String text) {
		final String value = text.trim();
		if (value.isEmpty() || value.equalsIgnoreCase("none")) {
			return NONE;
		}
		final List<Item> out = new ArrayList<>();
		for (final String part : split(value)) {
			out.add(parseItem(part));
		}
		return of(out);
	}

	private static Item parseItem(final String text) {
		String property = null;
		Float duration = null;
		Float delay = null;
		Easing easing = null;
		for (final String word : words(text)) {
			if (Easing.isEasing(word)) {
				if (easing != null) {
					throw new IllegalArgumentException("two easings in '" + text + "'");
				}
				easing = Easing.parse(word);
			} else if (isTime(word)) {
				if (duration == null) {
					duration = parseTime(word);
				} else if (delay == null) {
					delay = parseTime(word);
				} else {
					throw new IllegalArgumentException("three times in '" + text + "': a duration, then a delay");
				}
			} else if (property == null) {
				property = parseProperty(word);
			} else {
				throw new IllegalArgumentException("unknown word '" + word + "' in '" + text
						+ "': a transition is 'property duration [easing] [delay]', as 'background 150ms ease-out'");
			}
		}
		if (duration == null) {
			throw new IllegalArgumentException("no duration in '" + text + "': 'background 150ms', 'all 0.2s'");
		}
		return new Item(property == null ? "all" : property, duration, easing == null ? Easing.EASE : easing,
				delay == null ? 0.0f : delay);
	}

	/** The words of an item, a {@code cubic-bezier(...)} kept whole. */
	private static List<String> words(final String text) {
		final List<String> out = new ArrayList<>();
		final StringBuilder word = new StringBuilder();
		int depth = 0;
		for (int iii = 0; iii < text.length(); iii++) {
			final char cc = text.charAt(iii);
			if (cc == '(') {
				depth++;
			} else if (cc == ')') {
				depth--;
			}
			if (Character.isWhitespace(cc) && depth == 0) {
				if (!word.isEmpty()) {
					out.add(word.toString());
					word.setLength(0);
				}
			} else {
				word.append(cc);
			}
		}
		if (!word.isEmpty()) {
			out.add(word.toString());
		}
		return out;
	}

	/** The parts of a list separated by commas, a comma inside parentheses kept. */
	private static List<String> split(final String text) {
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
				out.add(checkPart(text.substring(start, iii), text));
				start = iii + 1;
			}
		}
		out.add(checkPart(text.substring(start), text));
		return out;
	}

	private static String checkPart(final String part, final String text) {
		final String out = part.trim();
		if (out.isEmpty()) {
			throw new IllegalArgumentException("an empty item in '" + text + "'");
		}
		return out;
	}

	private static boolean isTime(final String word) {
		final char first = word.charAt(0);
		return Character.isDigit(first) || first == '.' || first == '-' || first == '+';
	}

	/**
	 * Read a time: {@code 150ms}, {@code 0.15s} or a bare number of milliseconds.
	 * @param word the time
	 * @return the milliseconds
	 * @throws IllegalArgumentException for a bad or negative time
	 */
	public static float parseTime(final String word) {
		final String text = word.trim().toLowerCase(Locale.ROOT);
		float scale = 1.0f;
		String number = text;
		if (text.endsWith("ms")) {
			number = text.substring(0, text.length() - 2);
		} else if (text.endsWith("s")) {
			number = text.substring(0, text.length() - 1);
			scale = 1000.0f;
		}
		final float value;
		try {
			value = Float.parseFloat(number.trim()) * scale;
		} catch (final NumberFormatException ex) {
			// a number with another unit ("120sec", "120 ms"): name the fix
			final String digits = text.replaceAll("^([0-9]*\\.?[0-9]+).*$", "$1");
			if (!digits.equals(text) && !digits.isEmpty() && Character.isDigit(text.charAt(0))) {
				throw new IllegalArgumentException("'" + word.trim() + "' is not a duration, write "
						+ durationFix(digits, text.substring(digits.length()).trim()), ex);
			}
			throw new IllegalArgumentException("a time is '150ms' or '0.15s', got '" + word + "'", ex);
		}
		if (!(value >= 0.0f) || !Float.isFinite(value)) {
			throw new IllegalArgumentException("a time is 0 or more, got '" + word + "'");
		}
		return value;
	}

	/** The duration as CSS writes it, the same length: "120sec" is '120s', "2min" '120s', an unknown unit both forms. */
	private static String durationFix(final String digits, final String unit) {
		if (unit.startsWith("ms") || unit.startsWith("milli")) {
			return "'" + digits + "ms'";
		}
		if (unit.startsWith("s")) {
			return "'" + digits + "s'";
		}
		if (unit.startsWith("min")) {
			final float seconds = Float.parseFloat(digits) * 60.0f;
			return "'" + (seconds == Math.rint(seconds) ? String.valueOf((long) seconds) : String.valueOf(seconds)) + "s'";
		}
		return "'" + digits + "ms' or '" + digits + "s'";
	}

	private static String parseProperty(final String word) {
		final String text = word.trim().toLowerCase(Locale.ROOT);
		if (!text.matches("-?[a-z][a-z0-9-]*")) {
			throw new IllegalArgumentException("a property is a key of the style or 'all', got '" + word + "'");
		}
		return text;
	}

	/**
	 * The typed value of one of the five keys, as a theme stores it: a {@link Transition} for {@code transition}, a
	 * list of {@link String} for the properties, of {@link Float} milliseconds for the durations and the delays, of
	 * {@link Easing} for the easings. A number is a time in milliseconds.
	 * @param key the key ({@link #isKey(String)})
	 * @param raw the value of the theme file (a text, a number)
	 * @return the typed value
	 * @throws IllegalArgumentException for a bad value
	 */
	public static Object parseValue(final String key, final Object raw) {
		if (raw instanceof Transition) {
			return raw;
		}
		final String text;
		if (raw instanceof final Number number) {
			text = number.floatValue() + "ms";
		} else if (raw instanceof final String value) {
			text = value;
		} else if (raw instanceof final List<?> list && !list.isEmpty()) {
			// a list of the file: ["background 150ms", "glow-color 300ms"], [150, 300]
			final StringBuilder joined = new StringBuilder();
			for (final Object element : list) {
				if (!joined.isEmpty()) {
					joined.append(", ");
				}
				joined.append(element instanceof final Number number ? number.floatValue() + "ms" : element);
			}
			text = joined.toString();
		} else {
			throw new IllegalArgumentException("a transition is a text, as 'background 150ms ease-out', got " + raw);
		}
		if (KEY.equals(key)) {
			return parse(text);
		}
		final List<Object> out = new ArrayList<>();
		for (final String part : split(text)) {
			out.add(switch (key) {
				case PROPERTY_KEY -> parseProperty(part);
				case TIMING_KEY -> Easing.parse(part);
				default -> parseTime(part);
			});
		}
		return Collections.unmodifiableList(out);
	}

	/**
	 * The transition of a style in a state: its {@code transition} and longhands, cascaded as CSS over the layers of
	 * the state (the base, then each active state): in a layer a longhand wins over the shorthand, and the shorthand
	 * of a stronger layer resets the longhands of the weaker ones. The lists of the longhands repeat to the number of
	 * properties.
	 * @param style the style
	 * @param state a mask of {@link StyleState} bits
	 * @return the transition, {@link #NONE} when the style animates nothing
	 */
	@SuppressWarnings("unchecked")
	public static Transition of(final Style style, final int state) {
		List<String> properties = null;
		List<Float> durations = null;
		List<Easing> easings = null;
		List<Float> delays = null;
		for (final Map<String, Object> layer : style.layers(state)) {
			if (layer.get(KEY) instanceof final Transition shorthand) {
				properties = new ArrayList<>();
				durations = new ArrayList<>();
				easings = new ArrayList<>();
				delays = new ArrayList<>();
				for (final Item item : shorthand.items) {
					properties.add(item.property());
					durations.add(item.duration());
					easings.add(item.easing());
					delays.add(item.delay());
				}
			}
			if (layer.get(PROPERTY_KEY) instanceof final List<?> list) {
				properties = (List<String>) list;
			}
			if (layer.get(DURATION_KEY) instanceof final List<?> list) {
				durations = (List<Float>) list;
			}
			if (layer.get(TIMING_KEY) instanceof final List<?> list) {
				easings = (List<Easing>) list;
			}
			if (layer.get(DELAY_KEY) instanceof final List<?> list) {
				delays = (List<Float>) list;
			}
		}
		if (durations == null || durations.isEmpty()) {
			return NONE;
		}
		if (properties == null || properties.isEmpty()) {
			properties = List.of("all");
		}
		final List<Item> out = new ArrayList<>(properties.size());
		for (int iii = 0; iii < properties.size(); iii++) {
			out.add(new Item(properties.get(iii), durations.get(iii % durations.size()),
					easings == null || easings.isEmpty() ? Easing.EASE : easings.get(iii % easings.size()),
					delays == null || delays.isEmpty() ? 0.0f : delays.get(iii % delays.size())));
		}
		return of(out);
	}

	/**
	 * The item that animates a key: the last one that names it, null when none does (the key changes at once).
	 * @param key the key of the style ({@code background}, {@code glow-color}...)
	 * @return the item, null for none
	 */
	public Item find(final String key) {
		for (int iii = this.items.size() - 1; iii >= 0; iii--) {
			if (matches(this.items.get(iii).property(), key)) {
				return this.items.get(iii);
			}
		}
		return null;
	}

	/**
	 * Whether a property of a transition names a key of the style.
	 * @param property the property: a key, {@code all} or a group
	 * @param key the key of the style
	 * @return true when it names it
	 */
	public static boolean matches(final String property, final String key) {
		if (property.equals(key) || property.equals("all")) {
			return true;
		}
		return switch (property) {
			case "background-color" -> key.equals("background");
			case "color" -> key.equals("text-color");
			case "border" -> key.equals("border-color");
			case "box-shadow", "shadow" -> key.startsWith("shadow-");
			case "glow" -> key.startsWith("glow-");
			case "outline" -> key.startsWith("outline-");
			default -> false;
		};
	}

	@Override
	public String toString() {
		if (this.items.isEmpty()) {
			return "none";
		}
		final StringBuilder out = new StringBuilder();
		for (final Item item : this.items) {
			if (!out.isEmpty()) {
				out.append(", ");
			}
			out.append(item.property()).append(' ').append(item.duration()).append("ms ").append(item.easing());
			if (item.delay() > 0.0f) {
				out.append(' ').append(item.delay()).append("ms");
			}
		}
		return out.toString();
	}
}
