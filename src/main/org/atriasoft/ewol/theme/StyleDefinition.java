/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.fasterxml.jackson.databind.JsonNode;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.DimensionBorderRadius;
import org.atriasoft.etk.DimensionInsets;
import org.atriasoft.etk.Insets;

/**
 * A named style as written: its properties, the properties of its states and
 * the style it extends, with the values not resolved yet (a palette
 * reference {@code "@primary"} stays a text until the style is compiled
 * against a theme, so a style follows the theme it is used in).
 * <p>
 * An application defines its own styles ("modèles") with it:
 * <pre>
 * ThemeManager.defineStyle("call-to-action", StyleDefinition.create()
 *         .extend("Button.primary")
 *         .set("border-radius", 12)
 *         .set("padding", 10, 24)
 *         .set(StyleState.HOVER, "background", "mix(@base, @text, 0.15)"));
 * button.setPropertyStyle("call-to-action");
 * </pre>
 * A value is a {@link Color}, a number, a text (a color {@code "#2563EB"},
 * a palette or metric reference {@code "@border-width"}, an expression
 * {@code "alpha(@primary, 0.3)"}), or a list of numbers or references (the
 * sides of an inset, CSS order).
 */
public final class StyleDefinition {
	private String parent = null;
	private final Map<String, Object> properties = new LinkedHashMap<>();
	private final Map<Integer, Map<String, Object>> states = new LinkedHashMap<>();

	/** An empty style definition. */
	public static StyleDefinition create() {
		return new StyleDefinition();
	}

	/**
	 * Read a style definition from its JSON object: its properties, a
	 * {@code "extends"} name and a {@code "states"} object of state name to
	 * properties.
	 * @param node the JSON object of the style
	 * @return the definition
	 * @throws IllegalArgumentException on a node that is not an object or an unknown state
	 */
	public static StyleDefinition fromJson(final JsonNode node) {
		if (node == null || !node.isObject()) {
			throw new IllegalArgumentException("A style must be a JSON object: " + node);
		}
		final StyleDefinition out = new StyleDefinition();
		final Iterator<Map.Entry<String, JsonNode>> it = node.fields();
		while (it.hasNext()) {
			final Map.Entry<String, JsonNode> entry = it.next();
			final String key = entry.getKey();
			final JsonNode value = entry.getValue();
			if ("extends".equals(key)) {
				out.extend(value.isNull() ? null : value.asText());
			} else if ("states".equals(key)) {
				if (!value.isObject()) {
					throw new IllegalArgumentException("'states' must be an object: " + value);
				}
				final Iterator<Map.Entry<String, JsonNode>> stateIt = value.fields();
				while (stateIt.hasNext()) {
					final Map.Entry<String, JsonNode> stateEntry = stateIt.next();
					final int state = StyleState.fromName(stateEntry.getKey());
					if (state < 0) {
						throw new IllegalArgumentException("Unknown style state '" + stateEntry.getKey() + "'");
					}
					final Iterator<Map.Entry<String, JsonNode>> propIt = stateEntry.getValue().fields();
					while (propIt.hasNext()) {
						final Map.Entry<String, JsonNode> prop = propIt.next();
						out.set(state, prop.getKey(), fromJsonValue(prop.getValue()));
					}
				}
			} else {
				out.set(key, fromJsonValue(value));
			}
		}
		return out;
	}

	/** A raw value of a JSON node: a text, a number, a boolean or a list of them. */
	static Object fromJsonValue(final JsonNode value) {
		if (value == null || value.isNull()) {
			return null;
		}
		if (value.isNumber()) {
			return value.floatValue();
		}
		if (value.isBoolean()) {
			return value.booleanValue();
		}
		if (value.isArray()) {
			final List<Object> out = new ArrayList<>(value.size());
			for (final JsonNode element : value) {
				out.add(fromJsonValue(element));
			}
			return Collections.unmodifiableList(out);
		}
		return value.asText();
	}

	/** Bring a value given by code to the raw forms kept (text, Float, Boolean, Color, list). */
	static Object normalize(final Object value) {
		if (value == null || value instanceof String || value instanceof Boolean || value instanceof Color) {
			return value;
		}
		if (value instanceof final Number number) {
			return number.floatValue();
		}
		if (value instanceof final DimensionInsets insets) {
			final Insets pixel = insets.getPixel();
			return List.of(pixel.top(), pixel.right(), pixel.bottom(), pixel.left());
		}
		if (value instanceof final DimensionBorderRadius radius) {
			final BorderRadius pixel = radius.getPixel();
			return List.of(pixel.topLeft(), pixel.topRight(), pixel.bottomRight(), pixel.bottomLeft());
		}
		if (value instanceof final float[] array) {
			final List<Object> out = new ArrayList<>(array.length);
			for (final float element : array) {
				out.add(element);
			}
			return Collections.unmodifiableList(out);
		}
		if (value instanceof final int[] array) {
			final List<Object> out = new ArrayList<>(array.length);
			for (final int element : array) {
				out.add((float) element);
			}
			return Collections.unmodifiableList(out);
		}
		if (value instanceof final List<?> list) {
			final List<Object> out = new ArrayList<>(list.size());
			for (final Object element : list) {
				out.add(normalize(element));
			}
			return Collections.unmodifiableList(out);
		}
		throw new IllegalArgumentException("A style value can not be a " + value.getClass().getSimpleName());
	}

	private StyleDefinition() {}

	/**
	 * Take the properties of another style first (null: the default parent,
	 * the name before the last dot: "Button.primary" extends "Button").
	 * @param parentName the style extended
	 * @return this
	 */
	public StyleDefinition extend(final String parentName) {
		this.parent = parentName;
		return this;
	}

	/**
	 * Set a property of the base of the style.
	 * @param key the property ("background", "border-width"...)
	 * @param value its value (null removes it)
	 * @return this
	 */
	public StyleDefinition set(final String key, final Object value) {
		if (value == null) {
			this.properties.remove(key);
		} else {
			this.properties.put(key, normalize(value));
		}
		return this;
	}

	/**
	 * Set an inset property from its vertical and horizontal sides (CSS order).
	 * @param key the property ("padding", "margin")
	 * @param vertical top and bottom, pixels
	 * @param horizontal left and right, pixels
	 * @return this
	 */
	public StyleDefinition set(final String key, final float vertical, final float horizontal) {
		return set(key, List.of(vertical, horizontal));
	}

	/**
	 * Set a property of one state of the style.
	 * @param state one bit of {@link StyleState}
	 * @param key the property
	 * @param value its value (null removes it)
	 * @return this
	 */
	public StyleDefinition set(final int state, final String key, final Object value) {
		if (StyleState.index(state) < 0) {
			throw new IllegalArgumentException("A style state is one bit of StyleState: " + state);
		}
		final Map<String, Object> map = this.states.computeIfAbsent(state, k -> new LinkedHashMap<>());
		if (value == null) {
			map.remove(key);
		} else {
			map.put(key, normalize(value));
		}
		return this;
	}

	/** The style extended, null for the default one. */
	public String getParent() {
		return this.parent;
	}

	/** The properties of the base (raw values, read only). */
	public Map<String, Object> getProperties() {
		return Collections.unmodifiableMap(this.properties);
	}

	/**
	 * The properties of one state (raw values, read only).
	 * @param state one bit of {@link StyleState}
	 * @return the properties, empty if none
	 */
	public Map<String, Object> getStateProperties(final int state) {
		final Map<String, Object> map = this.states.get(state);
		return map == null ? Map.of() : Collections.unmodifiableMap(map);
	}

	/**
	 * This definition with the properties of {@code over} on top of it, key by
	 * key (a theme that extends another one, an application file that changes
	 * one property of a built-in style).
	 * @param over the definition that wins
	 * @return a new definition
	 */
	public StyleDefinition mergedWith(final StyleDefinition over) {
		final StyleDefinition out = copy();
		if (over == null) {
			return out;
		}
		if (over.parent != null) {
			out.parent = over.parent;
		}
		out.properties.putAll(over.properties);
		for (final Map.Entry<Integer, Map<String, Object>> entry : over.states.entrySet()) {
			out.states.computeIfAbsent(entry.getKey(), k -> new LinkedHashMap<>()).putAll(entry.getValue());
		}
		return out;
	}

	/** A copy of this definition, to change without touching this one. */
	public StyleDefinition copy() {
		final StyleDefinition out = new StyleDefinition();
		out.parent = this.parent;
		out.properties.putAll(this.properties);
		for (final Map.Entry<Integer, Map<String, Object>> entry : this.states.entrySet()) {
			out.states.put(entry.getKey(), new LinkedHashMap<>(entry.getValue()));
		}
		return out;
	}
}
