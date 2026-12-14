package org.atriasoft.ewol.widget.map;

/**
 * A point of the Earth: a latitude and a longitude in degrees (WGS 84, as GPS and OpenStreetMap give them).
 * <pre>{@code
 * final GeoPoint paris = GeoPoint.of(48.8566, 2.3522);
 * }</pre>
 * The latitude is from -90 (south) to 90 (north); the longitude from -180 (west) to 180 (east), any other value is
 * brought back into that range (190 is -170). A map shows the latitudes of Web Mercator only, up to about 85.05 north and
 * south ({@link WebMercator#MAX_LATITUDE}).
 * @param lat the latitude, in degrees
 * @param lon the longitude, in degrees
 */
public record GeoPoint(double lat, double lon) {
	/**
	 * @param lat the latitude, in degrees, from -90 to 90
	 * @param lon the longitude, in degrees (brought back between -180 and 180)
	 * @throws IllegalArgumentException for a value that is not a number or a latitude out of range
	 */
	public GeoPoint {
		if (!Double.isFinite(lat) || !Double.isFinite(lon)) {
			throw new IllegalArgumentException("GeoPoint(" + lat + ", " + lon + "): a latitude and a longitude are numbers");
		}
		if (lat < -90.0 || lat > 90.0) {
			throw new IllegalArgumentException("GeoPoint(" + lat + ", " + lon + "): the latitude is from -90 to 90 degrees");
		}
		if (lon < -180.0 || lon > 180.0) {
			lon = ((lon + 180.0) % 360.0 + 360.0) % 360.0 - 180.0;
		}
	}

	/**
	 * A point of the Earth.
	 * @param lat the latitude, in degrees, from -90 to 90
	 * @param lon the longitude, in degrees
	 * @return the point
	 */
	public static GeoPoint of(final double lat, final double lon) {
		return new GeoPoint(lat, lon);
	}

	/**
	 * The distance to another point along the surface of the Earth (a sphere of {@link WebMercator#EARTH_RADIUS}).
	 * @param other the other point
	 * @return the distance, in meters
	 */
	public double distanceTo(final GeoPoint other) {
		final double lat1 = Math.toRadians(this.lat);
		final double lat2 = Math.toRadians(other.lat);
		final double dLat = lat2 - lat1;
		final double dLon = Math.toRadians(other.lon - this.lon);
		final double sinLat = Math.sin(dLat * 0.5);
		final double sinLon = Math.sin(dLon * 0.5);
		final double a = sinLat * sinLat + Math.cos(lat1) * Math.cos(lat2) * sinLon * sinLon;
		return 2.0 * WebMercator.EARTH_RADIUS * Math.asin(Math.min(1.0, Math.sqrt(a)));
	}
}
