package org.atriasoft.ewol.widget.map;

import java.nio.file.Path;
import java.util.List;

/**
 * The usual tile sources of a {@link MapView}. Each server has its terms: the attribution is drawn on the map, the
 * map sends a {@code User-Agent} of its own ({@link MapView#setUserAgent(String)}), loads only what it shows, at most
 * two tiles at once from a server, and keeps them on the disk; an application that shows many maps to many users
 * reads the terms of its server (the tile servers of OpenStreetMap forbid heavy use) or takes its own.
 * <pre>{@code
 * map.setSource(TileSources.followTheme(TileSources.cartoLight(), TileSources.cartoDark()));
 * map.setSource(TileSources.debug());                       // no network: a grid and the number of each tile
 * }</pre>
 */
public final class TileSources {
	/** The attribution of the data of OpenStreetMap. */
	public static final String OSM_ATTRIBUTION = "© OpenStreetMap contributors";

	private TileSources() {
	}

	/** @return the standard map of OpenStreetMap, zooms 0 to 19 */
	public static TileSource osm() {
		return TileSource.xyz("osm", "OpenStreetMap", "https://tile.openstreetmap.org/{z}/{x}/{y}.png", OSM_ATTRIBUTION).translated();
	}

	/** @return the Humanitarian style of OpenStreetMap France, zooms 0 to 19 */
	public static TileSource osmHumanitarian() {
		return TileSource.xyz("osm-hot", "OpenStreetMap Humanitarian", "https://{s}.tile.openstreetmap.fr/hot/{z}/{x}/{y}.png",
				OSM_ATTRIBUTION + ", tiles: Humanitarian OpenStreetMap Team").subdomains("a", "b", "c").translated();
	}

	/** @return the topographic map of OpenTopoMap, zooms 0 to 17 */
	public static TileSource openTopoMap() {
		return TileSource.xyz("opentopomap", "OpenTopoMap", "https://{s}.tile.opentopomap.org/{z}/{x}/{y}.png",
				OSM_ATTRIBUTION + ", SRTM | © OpenTopoMap (CC-BY-SA)").subdomains("a", "b", "c").zoomRange(0, 17).translated();
	}

	/** @return the light map of CARTO (Positron), zooms 0 to 20 */
	public static TileSource cartoLight() {
		return TileSource.xyz("carto-light", "CARTO light", "https://{s}.basemaps.cartocdn.com/light_all/{z}/{x}/{y}{r}.png",
				OSM_ATTRIBUTION + " © CARTO").subdomains("a", "b", "c", "d").zoomRange(0, 20).retina(true).translated();
	}

	/** @return the dark map of CARTO (Dark Matter), zooms 0 to 20 */
	public static TileSource cartoDark() {
		return TileSource.xyz("carto-dark", "CARTO dark", "https://{s}.basemaps.cartocdn.com/dark_all/{z}/{x}/{y}{r}.png",
				OSM_ATTRIBUTION + " © CARTO").subdomains("a", "b", "c", "d").zoomRange(0, 20).retina(true).translated();
	}

	/** @return the aerial pictures of Esri (World Imagery), zooms 0 to 19 */
	public static TileSource esriWorldImagery() {
		return TileSource.xyz("esri-imagery", "Esri World Imagery",
				"https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}",
				"Tiles © Esri — Source: Esri, Maxar, Earthstar Geographics, and the GIS User Community").translated();
	}

	/**
	 * Tiles drawn by ewol, without any network: the colors of the theme, a grid and the number {@code z/x/y} of each
	 * tile. For the tests, the demos, and to see the map work offline.
	 * @return the source, zooms 0 to 19
	 */
	public static TileSource debug() {
		return new TileSource(TileSource.Kind.DEBUG, "debug", "Debug grid", null, List.of(), 0, 19, 256, "ewol debug tiles", null, null,
				null, false, null).translated();
	}

	/**
	 * Tiles of a folder on the disk, {@code folder/z/x/y.png} (or {@code .jpg}): a map without network, prepared by
	 * a tool. A missing file is an empty tile.
	 * @param folder the folder
	 * @param attribution the text of the terms of the tiles (mandatory)
	 * @return the source, zooms 0 to 19
	 */
	public static TileSource folder(final Path folder, final String attribution) {
		if (folder == null) {
			throw new IllegalArgumentException("TileSources.folder(null): give the folder of the tiles");
		}
		return new TileSource(TileSource.Kind.FOLDER, "folder", folder.getFileName() == null ? "folder" : folder.getFileName().toString(),
				null, List.of(), 0, 19, 256, attribution, folder, null, null, false, null);
	}

	/**
	 * Tiles of a folder on the disk, made from OpenStreetMap data (its attribution).
	 * @param folder the folder
	 * @return the source
	 * @see #folder(Path, String)
	 */
	public static TileSource folder(final Path folder) {
		return folder(folder, OSM_ATTRIBUTION);
	}

	/**
	 * One source for a light theme and another for a dark one: the map takes the one of the theme in use (a theme is
	 * dark when its text is lighter than its surface), and changes with the theme.
	 * @param light the source of a light theme
	 * @param dark the source of a dark theme
	 * @return the source
	 */
	public static TileSource followTheme(final TileSource light, final TileSource dark) {
		if (light == null || dark == null) {
			throw new IllegalArgumentException("TileSources.followTheme: give a light and a dark source");
		}
		// the id check takes [A-Za-z0-9._-]{1,64}: "_" joins the two, the end of a long pair is cut
		final String joined = light.getId() + "_" + dark.getId();
		final String id = joined.length() <= 64 ? joined : joined.substring(0, 64);
		return new TileSource(TileSource.Kind.THEMED, id, light.getName() + " / " + dark.getName(), null,
				List.of(), Math.max(light.getMinZoom(), dark.getMinZoom()), Math.min(light.getMaxZoom(), dark.getMaxZoom()),
				light.getTileSize(), light.getAttribution(), null, light, dark, false, null);
	}

	/** @return the sources of servers above, then {@link #debug()} */
	public static List<TileSource> all() {
		return List.of(osm(), osmHumanitarian(), openTopoMap(), cartoLight(), cartoDark(), esriWorldImagery(), debug());
	}
}
