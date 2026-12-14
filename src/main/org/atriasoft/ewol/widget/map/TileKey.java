package org.atriasoft.ewol.widget.map;

/**
 * A tile of the XYZ scheme of OpenStreetMap: at zoom {@code z} the world is a square of {@code 2^z} by {@code 2^z} tiles,
 * {@code x} from the west (longitude -180) to the east, {@code y} from the north (latitude 85.05) to the south.
 * @param z the zoom, 0 (one tile for the world) to 30
 * @param x the column, 0 to {@code 2^z - 1}
 * @param y the row, 0 to {@code 2^z - 1}
 */
public record TileKey(int z, int x, int y) {
	/** The greatest zoom of a tile: its columns and rows still fit an {@code int}. */
	public static final int MAX_ZOOM = 30;

	/**
	 * @param z the zoom, 0 to {@link #MAX_ZOOM}
	 * @param x the column, 0 to {@code 2^z - 1}
	 * @param y the row, 0 to {@code 2^z - 1}
	 * @throws IllegalArgumentException for a zoom, a column or a row out of range
	 */
	public TileKey {
		if (z < 0 || z > MAX_ZOOM) {
			throw new IllegalArgumentException("TileKey: the zoom " + z + " is not between 0 and " + MAX_ZOOM);
		}
		final long count = 1L << z;
		if (x < 0 || x >= count || y < 0 || y >= count) {
			throw new IllegalArgumentException("TileKey " + z + "/" + x + "/" + y + ": a column and a row are from 0 to " + (count - 1));
		}
	}

	/** @return the tile one zoom out that holds this one, null at zoom 0 */
	public TileKey parent() {
		return this.z == 0 ? null : new TileKey(this.z - 1, this.x >> 1, this.y >> 1);
	}

	/**
	 * One of the four tiles one zoom in that this one holds.
	 * @param dx 0 for the west half, 1 for the east one
	 * @param dy 0 for the north half, 1 for the south one
	 * @return the tile
	 */
	public TileKey child(final int dx, final int dy) {
		return new TileKey(this.z + 1, this.x * 2 + (dx & 1), this.y * 2 + (dy & 1));
	}

	/** @return {@code z/x/y}, as in the paths of the tile servers */
	@Override
	public String toString() {
		return this.z + "/" + this.x + "/" + this.y;
	}
}
