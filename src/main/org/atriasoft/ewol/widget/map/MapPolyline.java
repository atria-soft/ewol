package org.atriasoft.ewol.widget.map;

import java.util.List;

import org.atriasoft.etk.Color;

/**
 * A line through points of the Earth shown on a {@link MapView}: a track, a route, a border.
 * <pre>{@code
 * map.addPolyline(MapPolyline.of(List.of(GeoPoint.of(48.85, 2.29), GeoPoint.of(48.86, 2.35))).withWidth(4));
 * }</pre>
 * @param points the points, in order (2 or more to draw something)
 * @param color its color (null: the {@code track-color} of the theme)
 * @param width its width, in pixels before the scale of the interface (0 or less: the {@code track-width} of the theme)
 */
public record MapPolyline(List<GeoPoint> points, Color color, float width) {
	/**
	 * @param points the points, in order
	 * @param color its color (null: the theme's)
	 * @param width its width (0 or less: the theme's)
	 */
	public MapPolyline {
		if (points == null) {
			throw new IllegalArgumentException("MapPolyline: give its points");
		}
		points = List.copyOf(points);
	}

	/**
	 * A line in the color and the width of the theme.
	 * @param points the points, in order
	 * @return the line
	 */
	public static MapPolyline of(final List<GeoPoint> points) {
		return new MapPolyline(points, null, 0.0f);
	}

	/**
	 * @param value its color (null: the theme's)
	 * @return this line in another color
	 */
	public MapPolyline withColor(final Color value) {
		return new MapPolyline(this.points, value, this.width);
	}

	/**
	 * @param value its width, in pixels before the scale of the interface (0 or less: the theme's)
	 * @return this line in another width
	 */
	public MapPolyline withWidth(final float value) {
		return new MapPolyline(this.points, this.color, value);
	}
}
