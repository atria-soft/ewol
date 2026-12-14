package org.atriasoft.ewol.widget.map;

/**
 * The Web Mercator projection (EPSG:3857) of the tile servers, in "world pixels": at a zoom {@code z} the world is a
 * square of {@code tileSize * 2^z} pixels, x from the west (longitude -180) eastward, y from the north (latitude
 * {@link #MAX_LATITUDE}) southward. The zoom may be fractional (a zoom that animates).
 * <pre>{@code
 * final double x = WebMercator.lonToX(2.3522, 12, 256);
 * final double y = WebMercator.latToY(48.8566, 12, 256);
 * final GeoPoint back = WebMercator.toGeo(x, y, 12, 256);
 * }</pre>
 */
public final class WebMercator {
	/** The greatest latitude the projection shows (north and south): the world is a square. */
	public static final double MAX_LATITUDE = 85.0511287798066;
	/** The radius of the sphere of the projection, in meters. */
	public static final double EARTH_RADIUS = 6378137.0;

	/**
	 * The tiles that cover a part of the world at a whole zoom: the columns and the rows, inclusive. The columns and the
	 * rows are those of the world (clamped to {@code 0 .. 2^z - 1}).
	 * @param z the zoom of the tiles
	 * @param minX the first column
	 * @param maxX the last column
	 * @param minY the first row
	 * @param maxY the last row
	 */
	public record TileRange(int z, int minX, int maxX, int minY, int maxY) {
		/** @return the number of tiles of the range (0 when it is empty) */
		public int count() {
			if (this.maxX < this.minX || this.maxY < this.minY) {
				return 0;
			}
			return (this.maxX - this.minX + 1) * (this.maxY - this.minY + 1);
		}

		/**
		 * @param key a tile
		 * @return whether the tile is in the range
		 */
		public boolean contains(final TileKey key) {
			return key.z() == this.z && key.x() >= this.minX && key.x() <= this.maxX && key.y() >= this.minY && key.y() <= this.maxY;
		}
	}

	private WebMercator() {
	}

	/**
	 * @param zoom the zoom (fractional or not)
	 * @param tileSize the size of a tile, in pixels (256, or 512 for some sources)
	 * @return the size of the world, in pixels
	 */
	public static double worldSize(final double zoom, final int tileSize) {
		return tileSize * Math.pow(2.0, zoom);
	}

	/**
	 * @param lon a longitude, in degrees
	 * @param zoom the zoom
	 * @param tileSize the size of a tile, in pixels
	 * @return the x of the longitude, in world pixels
	 */
	public static double lonToX(final double lon, final double zoom, final int tileSize) {
		return (lon + 180.0) / 360.0 * worldSize(zoom, tileSize);
	}

	/**
	 * @param lat a latitude, in degrees (clamped to {@link #MAX_LATITUDE})
	 * @param zoom the zoom
	 * @param tileSize the size of a tile, in pixels
	 * @return the y of the latitude, in world pixels (0 at the north)
	 */
	public static double latToY(final double lat, final double zoom, final int tileSize) {
		final double clamped = Math.max(-MAX_LATITUDE, Math.min(MAX_LATITUDE, lat));
		final double sin = Math.sin(Math.toRadians(clamped));
		final double y = 0.5 - Math.log((1.0 + sin) / (1.0 - sin)) / (4.0 * Math.PI);
		return y * worldSize(zoom, tileSize);
	}

	/**
	 * @param x a x, in world pixels
	 * @param zoom the zoom
	 * @param tileSize the size of a tile, in pixels
	 * @return its longitude, in degrees (not brought back between -180 and 180)
	 */
	public static double xToLon(final double x, final double zoom, final int tileSize) {
		return x / worldSize(zoom, tileSize) * 360.0 - 180.0;
	}

	/**
	 * @param y a y, in world pixels (clamped to the world)
	 * @param zoom the zoom
	 * @param tileSize the size of a tile, in pixels
	 * @return its latitude, in degrees
	 */
	public static double yToLat(final double y, final double zoom, final int tileSize) {
		final double size = worldSize(zoom, tileSize);
		final double clamped = Math.max(0.0, Math.min(size, y));
		final double n = Math.PI - 2.0 * Math.PI * clamped / size;
		return Math.toDegrees(Math.atan(Math.sinh(n)));
	}

	/**
	 * A point of the world in pixels, as a point of the Earth.
	 * @param x a x, in world pixels (clamped to the world)
	 * @param y a y, in world pixels (clamped to the world)
	 * @param zoom the zoom
	 * @param tileSize the size of a tile, in pixels
	 * @return the point
	 */
	public static GeoPoint toGeo(final double x, final double y, final double zoom, final int tileSize) {
		final double size = worldSize(zoom, tileSize);
		final double clampedX = Math.max(0.0, Math.min(size, x));
		return new GeoPoint(yToLat(y, zoom, tileSize), xToLon(clampedX, zoom, tileSize));
	}

	/**
	 * The meters of the ground one pixel of the map covers, at a latitude (the scale bar).
	 * @param lat the latitude, in degrees
	 * @param zoom the zoom
	 * @param tileSize the size of a tile, in pixels
	 * @return the meters per pixel
	 */
	public static double metersPerPixel(final double lat, final double zoom, final int tileSize) {
		final double clamped = Math.max(-MAX_LATITUDE, Math.min(MAX_LATITUDE, lat));
		return Math.cos(Math.toRadians(clamped)) * 2.0 * Math.PI * EARTH_RADIUS / worldSize(zoom, tileSize);
	}

	/**
	 * The tile under a point of the Earth.
	 * @param point the point
	 * @param z the zoom of the tile
	 * @return the tile (the edges of the world give the last column or row)
	 */
	public static TileKey tileAt(final GeoPoint point, final int z) {
		final int count = 1 << z;
		final int x = (int) Math.floor(lonToX(point.lon(), z, 1));
		final int y = (int) Math.floor(latToY(point.lat(), z, 1));
		return new TileKey(z, Math.max(0, Math.min(count - 1, x)), Math.max(0, Math.min(count - 1, y)));
	}

	/**
	 * The tiles of a whole zoom {@code z} that a view covers, with a ring of tiles around (to load before the user pans
	 * to them). The view is given in world pixels at the zoom {@code zoom}, which may differ from {@code z} (a view that
	 * zooms shows the tiles of the nearest whole zoom, scaled).
	 * @param centerX the x of the center of the view, in world pixels at {@code zoom}
	 * @param centerY the y of the center of the view, in world pixels at {@code zoom}
	 * @param width the width of the view, in pixels
	 * @param height the height of the view, in pixels
	 * @param zoom the zoom of the view
	 * @param z the whole zoom of the tiles
	 * @param tileSize the size of a tile, in pixels
	 * @param ring the tiles added on each side (0: the visible tiles only)
	 * @return the range, clamped to the world (empty when the view is out of it)
	 */
	public static TileRange tileRange(final double centerX, final double centerY, final double width, final double height,
			final double zoom, final int z, final int tileSize, final int ring) {
		final double tile = tileSize * Math.pow(2.0, zoom - z);
		final int count = 1 << z;
		final int minX = (int) Math.floor((centerX - width * 0.5) / tile) - ring;
		final int maxX = (int) Math.floor((centerX + width * 0.5 - 1e-9) / tile) + ring;
		final int minY = (int) Math.floor((centerY - height * 0.5) / tile) - ring;
		final int maxY = (int) Math.floor((centerY + height * 0.5 - 1e-9) / tile) + ring;
		return new TileRange(z, Math.max(0, minX), Math.min(count - 1, maxX), Math.max(0, minY), Math.min(count - 1, maxY));
	}
}
