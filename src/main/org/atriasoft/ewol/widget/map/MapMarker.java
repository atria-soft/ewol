package org.atriasoft.ewol.widget.map;

import org.atriasoft.etk.Color;

/**
 * A point shown on a {@link MapView}: a dot (or an icon of the theme), and a label beside it.
 * <pre>{@code
 * map.addMarker(MapMarker.of(GeoPoint.of(48.8584, 2.2945), "Eiffel Tower").withIcon("star"));
 * }</pre>
 * @param position where it is
 * @param label the text beside it (null or empty: none)
 * @param icon the name of an icon of the theme (null: a dot)
 * @param color its color (null: the {@code marker-color} of the theme)
 */
public record MapMarker(GeoPoint position, String label, String icon, Color color) {
	/**
	 * @param position where it is (mandatory)
	 * @param label the text beside it (null or empty: none)
	 * @param icon the name of an icon of the theme (null: a dot)
	 * @param color its color (null: the theme's)
	 */
	public MapMarker {
		if (position == null) {
			throw new IllegalArgumentException("MapMarker: give its position");
		}
	}

	/**
	 * A dot with a label, in the color of the theme.
	 * @param position where it is
	 * @param label the text beside it (null: none)
	 * @return the marker
	 */
	public static MapMarker of(final GeoPoint position, final String label) {
		return new MapMarker(position, label, null, null);
	}

	/**
	 * @param name the name of an icon of the theme (null: a dot)
	 * @return this marker with an icon
	 */
	public MapMarker withIcon(final String name) {
		return new MapMarker(this.position, this.label, name, this.color);
	}

	/**
	 * @param value its color (null: the theme's)
	 * @return this marker in another color
	 */
	public MapMarker withColor(final Color value) {
		return new MapMarker(this.position, this.label, this.icon, value);
	}
}
