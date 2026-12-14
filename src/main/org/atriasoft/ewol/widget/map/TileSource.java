package org.atriasoft.ewol.widget.map;

import java.net.URI;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

import org.atriasoft.etk.Color;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.theme.ThemeManager;

/**
 * Where the tiles of a {@link MapView} come from: a server of the XYZ scheme (OpenStreetMap and the others), a folder
 * of tiles on the disk, tiles drawn by ewol itself ({@link TileSources#debug()}), or one of two sources by the theme
 * ({@link TileSources#followTheme}). {@link TileSources} holds the usual ones; {@link #xyz} makes another.
 * <pre>{@code
 * final TileSource mine = TileSource.xyz("mytiles", "My tiles", "https://tiles.example.org/{z}/{x}/{y}.png",
 *         "© My tiles").zoomRange(0, 16);
 * }</pre>
 *
 * <p>The template of a server holds {@code {z}}, {@code {x}} and {@code {y}}; {@code {s}} takes one of the
 * {@link #subdomains(String...)} (the same tile always the same one, so that the caches of the server work);
 * {@code {r}} is the suffix of the tiles of a high density (empty: the map takes the plain tiles). The attribution is
 * the text the terms of the server ask for: the map always draws it, at its bottom right. The id names the folder of
 * the disk cache: letters, digits, {@code .}, {@code _} and {@code -} only.</p>
 *
 * <p>A source is a value: {@link #zoomRange}, {@link #tileSize} and {@link #subdomains} give a new source.</p>
 */
public final class TileSource {
	/** What gives the tiles. */
	enum Kind {
		/** A server of the XYZ scheme. */
		REMOTE,
		/** A folder of {@code z/x/y.png} files. */
		FOLDER,
		/** Tiles drawn by ewol: a grid and the number of each tile. */
		DEBUG,
		/** One of two sources, by the theme. */
		THEMED
	}

	private static final Pattern ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");

	private final Kind kind;
	private final String id;
	private final String name;
	private final String template;
	private final List<String> subdomains;
	private final int minZoom;
	private final int maxZoom;
	private final int tileSize;
	private final String attribution;
	private final Path folder;
	private final TileSource light;
	private final TileSource dark;
	private final boolean retina;
	private final String nameKey;

	TileSource(final Kind kind, final String id, final String name, final String template, final List<String> subdomains,
			final int minZoom, final int maxZoom, final int tileSize, final String attribution, final Path folder,
			final TileSource light, final TileSource dark, final boolean retina, final String nameKey) {
		if (id == null || !ID.matcher(id).matches() || id.equals(".") || id.equals("..")) {
			throw new IllegalArgumentException("TileSource: the id \"" + id + "\" names a folder of the cache: 1 to 64 letters, digits, '.', '_' or '-'");
		}
		if (attribution == null || attribution.isBlank()) {
			throw new IllegalArgumentException("TileSource \"" + id + "\": the attribution is mandatory (the terms of the tiles ask for it)");
		}
		if (minZoom < 0 || maxZoom > TileKey.MAX_ZOOM || minZoom > maxZoom) {
			throw new IllegalArgumentException("TileSource \"" + id + "\": the zooms " + minZoom + ".." + maxZoom + " are not within 0.." + TileKey.MAX_ZOOM);
		}
		if (tileSize < 64 || tileSize > 1024) {
			throw new IllegalArgumentException("TileSource \"" + id + "\": a tile of " + tileSize + " pixels (64 to 1024)");
		}
		if (kind == Kind.REMOTE) {
			checkTemplate(id, template);
			if (template.contains("{s}") && (subdomains == null || subdomains.isEmpty())) {
				throw new IllegalArgumentException("TileSource \"" + id + "\": the template has {s}: give the subdomains");
			}
		}
		this.kind = kind;
		this.id = id;
		this.name = name == null || name.isBlank() ? id : name;
		this.template = template;
		this.subdomains = subdomains == null ? List.of() : List.copyOf(subdomains);
		this.minZoom = minZoom;
		this.maxZoom = maxZoom;
		this.tileSize = tileSize;
		this.attribution = attribution;
		this.folder = folder;
		this.light = light;
		this.dark = dark;
		this.retina = retina;
		this.nameKey = nameKey;
	}

	private static void checkTemplate(final String id, final String template) {
		if (template == null || !(template.startsWith("https://") || template.startsWith("http://"))) {
			throw new IllegalArgumentException("TileSource \"" + id + "\": the template is an http or https address");
		}
		if (!template.contains("{z}") || !template.contains("{x}") || !template.contains("{y}")) {
			throw new IllegalArgumentException("TileSource \"" + id + "\": the template holds {z}, {x} and {y}");
		}
		// an address once its fields are filled (a space, or a field left like {apikey}, is none)
		final String sample = template.replace("{z}", "1").replace("{x}", "1").replace("{y}", "1").replace("{s}", "a").replace("{r}", "");
		try {
			URI.create(sample);
		} catch (final IllegalArgumentException error) {
			throw new IllegalArgumentException("TileSource \"" + id + "\": the template gives no address (" + error.getMessage() + ")", error);
		}
	}

	/**
	 * A server of the XYZ scheme, zooms 0 to 19, tiles of 256 pixels, subdomains a, b and c when the template has {@code {s}} (see {@link #subdomains}).
	 * @param id the id: the folder of its disk cache (letters, digits, {@code .}, {@code _}, {@code -})
	 * @param name the name shown to the user (null: the id)
	 * @param template the address of a tile, with {@code {z}}, {@code {x}}, {@code {y}}, and maybe {@code {s}}, {@code {r}}
	 * @param attribution the text the terms of the server ask for, drawn on the map (mandatory)
	 * @return the source
	 * @throws IllegalArgumentException for a bad id, template or attribution
	 */
	public static TileSource xyz(final String id, final String name, final String template, final String attribution) {
		return new TileSource(Kind.REMOTE, id, name, template, template != null && template.contains("{s}") ? List.of("a", "b", "c") : List.of(), 0, 19, 256, attribution, null, null, null, false, null);
	}

	/**
	 * This source with (or without) tiles for high-density screens: {@code {r}} of the template becomes {@code @2x} when
	 * the UI scale is 1.5 or more (see {@link #url(TileKey, float)}), and nothing otherwise.
	 * @param value whether the server has {@code @2x} tiles
	 * @return a new source
	 */
	public TileSource retina(final boolean value) {
		return new TileSource(this.kind, this.id, this.name, this.template, this.subdomains, this.minZoom, this.maxZoom, this.tileSize,
				this.attribution, this.folder, this.light, this.dark, value, this.nameKey);
	}

	/** @return whether the server has {@code @2x} tiles for the high-density screens */
	public boolean isRetina() {
		return this.retina;
	}

	/**
	 * This source with other zooms.
	 * @param min the least zoom, 0 or more
	 * @param max the greatest zoom, {@link TileKey#MAX_ZOOM} at most
	 * @return a new source
	 */
	public TileSource zoomRange(final int min, final int max) {
		return new TileSource(this.kind, this.id, this.name, this.template, this.subdomains, min, max, this.tileSize, this.attribution,
				this.folder, this.light, this.dark, this.retina, this.nameKey);
	}

	/**
	 * This source with tiles of another size.
	 * @param pixels the size of a tile, in pixels (256 or 512 most of the time)
	 * @return a new source
	 */
	public TileSource tileSize(final int pixels) {
		return new TileSource(this.kind, this.id, this.name, this.template, this.subdomains, this.minZoom, this.maxZoom, pixels,
				this.attribution, this.folder, this.light, this.dark, this.retina, this.nameKey);
	}

	/**
	 * This source with the subdomains {@code {s}} takes.
	 * @param names the subdomains ("a", "b", "c")
	 * @return a new source
	 */
	public TileSource subdomains(final String... names) {
		return new TileSource(this.kind, this.id, this.name, this.template, List.of(names), this.minZoom, this.maxZoom, this.tileSize,
				this.attribution, this.folder, this.light, this.dark, this.retina, this.nameKey);
	}

	/** @return the id, the folder of its disk cache */
	public String getId() {
		return this.id;
	}

	/**
	 * @return the name shown to the user: translated for the sources of {@link TileSources} (the key
	 * {@code ewol.mapview.source.<id>}), the given one for a source made with {@link #xyz}
	 */
	public String getName() {
		if (this.kind == Kind.THEMED) {
			return this.light.getName() + " / " + this.dark.getName();
		}
		return this.nameKey == null ? this.name : ETranslate.tr(this.nameKey);
	}

	/** @return this source with a name translated by the key {@code ewol.mapview.source.<id>} (for {@link TileSources}) */
	TileSource translated() {
		return new TileSource(this.kind, this.id, this.name, this.template, this.subdomains, this.minZoom, this.maxZoom, this.tileSize,
				this.attribution, this.folder, this.light, this.dark, this.retina, "ewol.mapview.source." + this.id);
	}

	/** @return the address template of a server, null for a source that is not one */
	public String getTemplate() {
		return this.template;
	}

	/** @return the subdomains {@code {s}} takes */
	public List<String> getSubdomains() {
		return this.subdomains;
	}

	/** @return the least zoom */
	public int getMinZoom() {
		return this.minZoom;
	}

	/** @return the greatest zoom */
	public int getMaxZoom() {
		return this.maxZoom;
	}

	/** @return the size of a tile, in pixels */
	public int getTileSize() {
		return this.tileSize;
	}

	/** @return the text drawn at the bottom right of the map */
	public String getAttribution() {
		return this.attribution;
	}

	/** @return the folder of the tiles of a folder source, null for another */
	public Path getFolder() {
		return this.folder;
	}

	/** @return whether its tiles come from a server (they go through the disk cache) */
	public boolean isRemote() {
		return resolve().kind == Kind.REMOTE;
	}

	Kind kind() {
		return this.kind;
	}

	/**
	 * The source that gives the tiles now: the light or the dark one of {@link TileSources#followTheme} by the theme in
	 * use, this one for any other.
	 * @return the source
	 */
	public TileSource resolve() {
		if (this.kind != Kind.THEMED) {
			return this;
		}
		return isDarkTheme() ? this.dark.resolve() : this.light.resolve();
	}

	/** @return whether the theme in use is a dark one: its text is lighter than its surface */
	static boolean isDarkTheme() {
		final Color surface = ThemeManager.color("surface", Color.WHITE);
		final Color text = ThemeManager.color("text", Color.BLACK);
		return luminance(text) > luminance(surface);
	}

	private static float luminance(final Color color) {
		return 0.2126f * color.r() + 0.7152f * color.g() + 0.0722f * color.b();
	}

	/**
	 * The address of a tile of a server.
	 * @param key the tile
	 * @return its address, null for a source that is no server
	 */
	public String url(final TileKey key) {
		return url(key, 1.0f);
	}

	/** @return the text {@code {r}} takes for this UI scale: "@2x" for a retina source from 1.5, else "" */
	String density(final float scale) {
		return this.retina && scale >= 1.5f ? "@2x" : "";
	}

	/**
	 * The address of a tile of a server, for a screen of this UI scale.
	 * @param key the tile
	 * @param scale the UI scale ({@code px(1)}): {@code {r}} is {@code @2x} for a retina source at 1.5 or more
	 * @return its address, null for a source that is no server
	 */
	public String url(final TileKey key, final float scale) {
		final TileSource source = resolve();
		if (source.kind != Kind.REMOTE) {
			return null;
		}
		final String density = source.density(scale);
		String out = source.template.replace("{z}", Integer.toString(key.z())).replace("{x}", Integer.toString(key.x()))
				.replace("{y}", Integer.toString(key.y())).replace("{r}", density);
		if (!source.subdomains.isEmpty()) {
			out = out.replace("{s}", source.subdomains.get(Math.floorMod(key.x() + key.y(), source.subdomains.size())));
		}
		return out;
	}

	@Override
	public boolean equals(final Object other) {
		if (this == other) {
			return true;
		}
		if (!(other instanceof final TileSource that)) {
			return false;
		}
		return this.kind == that.kind && this.id.equals(that.id) && Objects.equals(this.template, that.template)
				&& this.subdomains.equals(that.subdomains) && this.minZoom == that.minZoom && this.maxZoom == that.maxZoom
				&& this.tileSize == that.tileSize && this.attribution.equals(that.attribution) && Objects.equals(this.folder, that.folder)
				&& this.retina == that.retina && Objects.equals(this.light, that.light) && Objects.equals(this.dark, that.dark);
	}

	@Override
	public int hashCode() {
		return Objects.hash(this.kind, this.id, this.template, this.minZoom, this.maxZoom, this.tileSize, this.folder);
	}

	@Override
	public String toString() {
		return "TileSource[" + this.id + "]";
	}
}
