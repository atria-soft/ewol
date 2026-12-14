package org.atriasoft.ewol.widget.map;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.compositing.CompositingGC;
import org.atriasoft.ewol.compositing.CompositingIcons;
import org.atriasoft.ewol.compositing.CompositingImage;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.IconAtlas;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.InputSystem;
import org.atriasoft.ewol.event.Subscription;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.ThemeManager;
import org.atriasoft.ewol.widget.AbstractBox;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.FocusCause;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;

/**
 * A map of tiles, in the way of OpenStreetMap: the user drags it, zooms with the wheel, a double click, the buttons or
 * the keys, and the application puts markers and lines on it.
 * <pre>{@code
 * final MapView map = new MapView().source(TileSources.osm()).view(GeoPoint.of(48.8566, 2.3522), 12)
 *         .onMapClick(point -> System.out.println("clicked " + point));
 * map.addMarker(MapMarker.of(GeoPoint.of(48.8584, 2.2945), "Eiffel Tower"));
 * }</pre>
 *
 * <p><b>The tiles</b> come from a {@link TileSource} ({@link TileSources}: OpenStreetMap, CARTO, OpenTopoMap, Esri,
 * a folder, or {@link TileSources#debug()}, which draws them without any network and is the source of a new map). The
 * map loads only the tiles it shows and a ring around, off the thread of the interface, at most two at once from a
 * server; it forgets those that left the view. A tile that loads is replaced by its parent scaled up (or its children
 * when zooming out): no blank flash. The attribution of the source is always drawn at the bottom right.</p>
 *
 * <p><b>The caches</b>: the last tiles in memory ({@link #setMemoryCacheSize(int)}), and the tiles of the servers on
 * the disk, in {@code $XDG_CACHE_HOME/ewol/tiles/<source>/z/x/y.png} ({@code ~/.cache} without it) for seven days or
 * what the server says ({@link #setDiskCache(Path)}, null: none). {@link #setOffline(boolean)} reads the disk cache
 * only. The requests carry {@link #setUserAgent(String)} ({@code ewol-mapview/<version>} by default) and nothing
 * else: no data of the user.</p>
 *
 * <p><b>The user</b> drags the map (it glides on when the animations are on), zooms around the pointer with the wheel,
 * zooms in with a double click, and with the focus pans with the arrows and zooms with {@code +} and {@code -}. The
 * zoom buttons are at the top left, a scale bar at the bottom left. {@link #VIEW_CHANGE} and {@link #MAP_CLICK},
 * {@link #MARKER_CLICK} come from the user only: the setters change the view without a word.</p>
 *
 * <p>The style keys: {@code tile-tint} (white: none; the medieval theme gives a parchment), {@code placeholder-color}
 * under the tiles, {@code marker-color}, {@code marker-border-color}, {@code marker-size}, {@code label-color},
 * {@code label-background}, {@code track-color}, {@code track-width}, {@code scale-color}, {@code scale-width},
 * {@code attribution-color}, {@code attribution-background}, {@code attribution-font-size}; the buttons have the
 * style {@code MapView.button}.</p>
 */
public final class MapView extends AbstractBox {
	/**
	 * The view the user moved to.
	 * @param center the point at the center
	 * @param zoom the zoom
	 */
	public record Viewport(GeoPoint center, double zoom) {
	}

	/** The user moved the view (a drag step, a key, the end of a zoom): the new view. */
	public static final WidgetEvent<Viewport> VIEW_CHANGE = WidgetEvent.of(MapView.class, "VIEW_CHANGE");
	/** The user clicked the map, not a marker: the point clicked. */
	public static final WidgetEvent<GeoPoint> MAP_CLICK = WidgetEvent.of(MapView.class, "MAP_CLICK");
	/** The user clicked a marker. */
	public static final WidgetEvent<MapMarker> MARKER_CLICK = WidgetEvent.of(MapView.class, "MARKER_CLICK");

	private static final int DEFAULT_MEMORY_TILES = 192;
	private static final int MIN_MEMORY_TILES = 32;
	private static final long ZOOM_ANIMATION_NS = 250_000_000L;
	private static final float KEY_STEP = 96.0f;
	/** The levels of parents looked for to draw in place of a tile that loads. */
	private static final int FALLBACK_LEVELS = 6;
	/** How long a tile that failed (or an expired copy given in its place) waits in view before it is asked again. */
	static final long FAILED_RETRY_MILLIS = 30_000L;
	private static final String ELLIPSIS = "…";

	/** A tile in memory. */
	private static final class Tile {
		final TileLoader.Status status;
		BufferedImage pending;
		CompositingImage image;
		/** When the tile came (milliseconds). */
		final long at = System.currentTimeMillis();
		/** An expired copy of the disk cache, given because the server failed. */
		final boolean stale;

		Tile(final TileLoader.Status status, final BufferedImage pending, final boolean stale) {
			this.status = status;
			this.pending = pending;
			this.stale = stale;
		}

		/** @return whether the map asks this tile again once the delay has passed */
		boolean retryable() {
			return this.status == TileLoader.Status.FAILED || this.stale;
		}

		boolean drawable() {
			return this.status == TileLoader.Status.LOADED && (this.image != null || this.pending != null);
		}

		void release() {
			this.pending = null;
			if (this.image != null) {
				this.image.release();
				this.image = null;
			}
		}
	}

	private final TileLru<TileKey, Tile> tiles = new TileLru<>(DEFAULT_MEMORY_TILES, (key, tile) -> tile.release());
	private final List<CompositingImage> drawn = new ArrayList<>();
	private final CompositingGC background = new CompositingGC();
	private final CompositingGC overlay = new CompositingGC();
	private final CompositingIcons icons = new CompositingIcons();
	private final CompositingText labels = new CompositingText();
	private final CompositingText small = new CompositingText();
	private final List<MapMarker> markers = new ArrayList<>();
	private final List<MapPolyline> polylines = new ArrayList<>();
	private final Button zoomInButton;
	private final Button zoomOutButton;
	private final Subscription themeSubscription;

	private TileSource source = TileSources.debug();
	private TileSource resolved = this.source;
	private GeoPoint center = GeoPoint.of(0.0, 0.0);
	private double zoom = 2.0;
	private boolean offline;
	private Path diskCache = defaultDiskCache();
	private String userAgent = defaultUserAgent();
	private TileLoader loader;
	private String attribution = "";
	private String shownAttribution = "";
	private boolean scaleLifted;
	private List<String> atlasNames = List.of();
	private int atlasSize = -1;

	private boolean dragging;
	private boolean dragMoved;
	private boolean lastPressMoved;
	private Vector2f dragStart;
	private Vector2f dragLast;
	private long dragLastTime;
	private double velocityX;
	private double velocityY;

	private Subscription animation;
	private Subscription retryTimer;
	private long[] retryDelays;
	private long failedRetryMillis = FAILED_RETRY_MILLIS;
	private boolean zoomAnimating;
	private double zoomFrom;
	private double zoomTo;
	private long zoomStart;
	private Vector2f zoomAnchor;
	private GeoPoint zoomAnchorGeo;
	private boolean gliding;
	private long glideLast;

	/** A map of the world at zoom 2, with the tiles of {@link TileSources#debug()}. */
	public MapView() {
		setFocusable(true);
		setTabStop(true);
		setMaxClickCount(2);
		this.zoomInButton = Button.icon("plus", () -> userZoom(1.0, null));
		this.zoomOutButton = Button.icon("minus", () -> userZoom(-1.0, null));
		for (final Button button : List.of(this.zoomInButton, this.zoomOutButton)) {
			button.setStyleName("MapView.button");
			button.setTabStop(false);
			button.setFocusable(false);
		}
		this.zoomInButton.setTooltip("_T{ewol.mapview.zoomIn}");
		this.zoomOutButton.setTooltip("_T{ewol.mapview.zoomOut}");
		final Column buttons = Column.of(this.zoomInButton, this.zoomOutButton);
		buttons.align(Alignment.TOP_LEFT);
		// only the buttons take the pointer: a part over the whole map would swallow the drag
		buttons.setStretch(false);
		setPart(buttons);
		this.themeSubscription = ThemeManager.onChange(this, (final MapView self, final Object theme) -> self.themeChanged());
		updateButtons();
	}

	// ========================================================================
	// Defaults
	// ========================================================================

	/** @return {@code ewol-mapview/<version of ewol>}, or {@code ewol-mapview} when the version is unknown */
	public static String defaultUserAgent() {
		String version = MapView.class.getPackage() == null ? null : MapView.class.getPackage().getImplementationVersion();
		if (version == null) {
			try (InputStream in = MapView.class.getResourceAsStream("/META-INF/maven/org.atriasoft/ewol/pom.properties")) {
				if (in != null) {
					final Properties properties = new Properties();
					properties.load(in);
					version = properties.getProperty("version");
				}
			} catch (final IOException ignored) {
				version = null;
			}
		}
		return version == null || version.isBlank() ? "ewol-mapview" : "ewol-mapview/" + version.trim();
	}

	/** @return {@code $XDG_CACHE_HOME/ewol/tiles}, or {@code ~/.cache/ewol/tiles} */
	public static Path defaultDiskCache() {
		final String xdg = System.getenv("XDG_CACHE_HOME");
		final Path base = xdg != null && !xdg.isBlank() ? Path.of(xdg) : Path.of(System.getProperty("user.home"), ".cache");
		return base.resolve("ewol").resolve("tiles");
	}

	// ========================================================================
	// Properties (no event)
	// ========================================================================

	/** @return the point at the center of the view */
	public GeoPoint getCenter() {
		return this.center;
	}

	/**
	 * Move the view, without {@link #VIEW_CHANGE}.
	 * @param point the point at the center (its latitude kept within {@link WebMercator#MAX_LATITUDE})
	 */
	public void setCenter(final GeoPoint point) {
		if (point == null) {
			return;
		}
		stopAnimation();
		this.center = clampGeo(point);
		requestRedraw();
	}

	/** @return the zoom: 0 shows the world in one tile, each step doubles the scale */
	public double getMapZoom() {
		return this.zoom;
	}

	/**
	 * Zoom the map, without {@link #VIEW_CHANGE} (not the zoom of the widget, {@link #setZoom(float)}).
	 * @param value the zoom, kept within the zooms of the source
	 */
	public void setMapZoom(final double value) {
		if (!Double.isFinite(value)) {
			return;
		}
		stopAnimation();
		this.zoom = clampZoom(value);
		updateButtons();
		requestRedraw();
	}

	/**
	 * Move and zoom, without {@link #VIEW_CHANGE}.
	 * @param point the point at the center
	 * @param value the zoom
	 */
	public void setView(final GeoPoint point, final double value) {
		setCenter(point);
		setMapZoom(value);
	}

	/**
	 * Move and zoom, without {@link #VIEW_CHANGE}.
	 * @param point the point at the center
	 * @param value the zoom
	 * @return this map
	 */
	public MapView view(final GeoPoint point, final double value) {
		setView(point, value);
		return this;
	}

	/** Zoom in by one step, around the center, without {@link #VIEW_CHANGE}. */
	public void zoomIn() {
		setMapZoom(Math.floor(this.zoom + 1e-6) + 1.0);
	}

	/** Zoom out by one step, around the center, without {@link #VIEW_CHANGE}. */
	public void zoomOut() {
		setMapZoom(Math.ceil(this.zoom - 1e-6) - 1.0);
	}

	/** @return where the tiles come from */
	public TileSource getSource() {
		return this.source;
	}

	/**
	 * Change where the tiles come from; the tiles of the old source are forgotten.
	 * @param value the source (null: {@link TileSources#debug()})
	 */
	public void setSource(final TileSource value) {
		final TileSource next = value == null ? TileSources.debug() : value;
		if (next.equals(this.source)) {
			return;
		}
		this.source = next;
		dropTiles();
		this.zoom = clampZoom(this.zoom);
		updateButtons();
		requestRedraw();
	}

	/**
	 * @param value where the tiles come from
	 * @return this map
	 */
	public MapView source(final TileSource value) {
		setSource(value);
		return this;
	}

	/** @return whether the map reads the disk cache only */
	public boolean isOffline() {
		return this.offline;
	}

	/**
	 * Read the disk cache only (an old tile included), never the network; a tile that is not there stays blank.
	 * @param value true for offline
	 */
	public void setOffline(final boolean value) {
		if (this.offline == value) {
			return;
		}
		this.offline = value;
		if (this.loader != null) {
			this.loader.setOffline(value);
		}
		// the tiles that were missing or failed (or an old copy in their place) are asked again
		this.tiles.removeIf(key -> {
			final Tile tile = this.tiles.peek(key);
			return tile != null && (tile.stale || tile.status != TileLoader.Status.LOADED && tile.status != TileLoader.Status.EMPTY);
		});
		requestRedraw();
	}

	/** @return the folder of the disk cache, null when there is none */
	public Path getDiskCache() {
		return this.diskCache;
	}

	/**
	 * Change the folder of the disk cache of the tiles of the servers. A tile stays there as long as its server says
	 * (max-age, a year at most; 7 days when it says nothing; never with no-store), and the cache has no size cap: an
	 * application that browses wide areas empties it itself. The folder of a source is its id, shared by every
	 * application that uses the same folder: the id must name the server (two servers under one id mix their tiles).
	 * @param folder the folder (a folder per source inside), null for no disk cache
	 */
	public void setDiskCache(final Path folder) {
		this.diskCache = folder;
		if (this.loader != null) {
			this.loader.setDiskCache(folder);
		}
	}

	/** @return the {@code User-Agent} of the requests */
	public String getUserAgent() {
		return this.userAgent;
	}

	/**
	 * Change the {@code User-Agent} of the requests: the name of the application, so that the server knows who asks
	 * (some servers ask for one). Never put data of the user in it.
	 * @param value the text (null or blank: {@link #defaultUserAgent()})
	 */
	public void setUserAgent(final String value) {
		this.userAgent = value == null || value.isBlank() ? defaultUserAgent() : value.strip();
		if (this.loader != null) {
			this.loader.setUserAgent(this.userAgent);
		}
	}

	/** @return the most tiles kept in memory */
	public int getMemoryCacheSize() {
		return this.tiles.capacity();
	}

	/**
	 * Change the most tiles kept in memory (their textures included); the least used ones go first. The tiles the view
	 * needs (in view, the ring of one tile around it, the fallbacks drawn) are kept beyond it.
	 * @param count the number of tiles (32 at least; 192 by default)
	 */
	public void setMemoryCacheSize(final int count) {
		this.tiles.setCapacity(Math.max(MIN_MEMORY_TILES, count));
		requestRedraw();
	}

	/** @return the attribution drawn now (that of the source in use) */
	public String getAttribution() {
		return this.resolved.getAttribution();
	}

	/** @return the tiles asked and not there yet */
	public int getLoadingTileCount() {
		return this.loader == null ? 0 : this.loader.pendingCount();
	}

	/** @return the number of tiles in memory */
	public int getMemoryTileCount() {
		return this.tiles.size();
	}

	// ========================================================================
	// Overlays
	// ========================================================================

	/** @return the markers, in the order they are drawn */
	public List<MapMarker> getMarkers() {
		return Collections.unmodifiableList(this.markers);
	}

	/**
	 * Add a marker, drawn above the others.
	 * @param marker the marker
	 */
	public void addMarker(final MapMarker marker) {
		if (marker != null) {
			this.markers.add(marker);
			requestRedraw();
		}
	}

	/**
	 * Remove a marker.
	 * @param marker the marker
	 */
	public void removeMarker(final MapMarker marker) {
		if (this.markers.remove(marker)) {
			requestRedraw();
		}
	}

	/** Remove every marker. */
	public void clearMarkers() {
		this.markers.clear();
		requestRedraw();
	}

	/** @return the lines, in the order they are drawn */
	public List<MapPolyline> getPolylines() {
		return Collections.unmodifiableList(this.polylines);
	}

	/**
	 * Add a line, drawn under the markers.
	 * @param line the line
	 */
	public void addPolyline(final MapPolyline line) {
		if (line != null) {
			this.polylines.add(line);
			requestRedraw();
		}
	}

	/**
	 * Remove a line.
	 * @param line the line
	 */
	public void removePolyline(final MapPolyline line) {
		if (this.polylines.remove(line)) {
			requestRedraw();
		}
	}

	/** Remove every line. */
	public void clearPolylines() {
		this.polylines.clear();
		requestRedraw();
	}

	// ========================================================================
	// Events
	// ========================================================================

	/**
	 * Add a listener of {@link #VIEW_CHANGE}.
	 * @param listener the listener, with the new view (its center and its zoom)
	 * @return this map
	 */
	public MapView onViewChange(final Consumer<Viewport> listener) {
		subscribe(VIEW_CHANGE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #MAP_CLICK}.
	 * @param listener the listener, with the point clicked
	 * @return this map
	 */
	public MapView onMapClick(final Consumer<GeoPoint> listener) {
		subscribe(MAP_CLICK, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #MARKER_CLICK}.
	 * @param listener the listener, with the marker clicked
	 * @return this map
	 */
	public MapView onMarkerClick(final Consumer<MapMarker> listener) {
		subscribe(MARKER_CLICK, listener);
		return this;
	}

	private void emitView() {
		emit(VIEW_CHANGE, new Viewport(this.center, this.zoom));
	}

	// ========================================================================
	// Geometry
	// ========================================================================

	private float[] area() {
		final Insets margin = getMarginPx();
		final Insets inside = getBorderInsideAggregation();
		final float left = margin.getOrigin().x() + inside.getOrigin().x();
		final float bottom = margin.getOrigin().y() + inside.getOrigin().y();
		final float right = Math.max(left, this.size.x() - margin.getEnd().x() - inside.getEnd().x());
		final float top = Math.max(bottom, this.size.y() - margin.getEnd().y() - inside.getEnd().y());
		return new float[] { left, bottom, right, top };
	}

	private int tileSize() {
		return this.resolved.getTileSize();
	}

	private float unit() {
		return Math.max(0.01f, px(1.0f));
	}

	private double worldX(final double lon, final double z) {
		return WebMercator.lonToX(lon, z, tileSize());
	}

	private double worldY(final double lat, final double z) {
		return WebMercator.latToY(lat, z, tileSize());
	}

	/**
	 * Where a point of the Earth is drawn now.
	 * @param point the point
	 * @return its position in the widget (pixels, from the bottom left)
	 */
	public Vector2f screenPosition(final GeoPoint point) {
		final float[] area = area();
		final double cx = (area[0] + area[2]) * 0.5;
		final double cy = (area[1] + area[3]) * 0.5;
		final double s = unit();
		final double x = cx + (worldX(point.lon(), this.zoom) - worldX(this.center.lon(), this.zoom)) * s;
		final double y = cy - (worldY(point.lat(), this.zoom) - worldY(this.center.lat(), this.zoom)) * s;
		return new Vector2f((float) x, (float) y);
	}

	/**
	 * The point of the Earth drawn at a position.
	 * @param local a position in the widget (pixels, from the bottom left)
	 * @return the point (kept within the world)
	 */
	public GeoPoint geoAt(final Vector2f local) {
		final float[] area = area();
		final double cx = (area[0] + area[2]) * 0.5;
		final double cy = (area[1] + area[3]) * 0.5;
		final double s = unit();
		final double x = worldX(this.center.lon(), this.zoom) + (local.x() - cx) / s;
		final double y = worldY(this.center.lat(), this.zoom) - (local.y() - cy) / s;
		return WebMercator.toGeo(x, y, this.zoom, tileSize());
	}

	private static GeoPoint clampGeo(final GeoPoint point) {
		final double lat = Math.max(-WebMercator.MAX_LATITUDE, Math.min(WebMercator.MAX_LATITUDE, point.lat()));
		return lat == point.lat() ? point : new GeoPoint(lat, point.lon());
	}

	private double clampZoom(final double value) {
		final TileSource current = this.source.resolve();
		return Math.max(current.getMinZoom(), Math.min(current.getMaxZoom(), value));
	}

	/** Move the center by pixels of the screen (the map follows the pointer). */
	private void panBy(final double dx, final double dy) {
		final double s = unit();
		final double x = worldX(this.center.lon(), this.zoom) - dx / s;
		final double y = worldY(this.center.lat(), this.zoom) + dy / s;
		this.center = WebMercator.toGeo(x, y, this.zoom, tileSize());
		requestRedraw();
	}

	/** Zoom and keep the point under an anchor of the widget where it is. */
	private void zoomAround(final double value, final Vector2f anchor, final GeoPoint anchorGeo) {
		this.zoom = clampZoom(value);
		if (anchor != null && anchorGeo != null) {
			final float[] area = area();
			final double cx = (area[0] + area[2]) * 0.5;
			final double cy = (area[1] + area[3]) * 0.5;
			final double s = unit();
			final double x = worldX(anchorGeo.lon(), this.zoom) - (anchor.x() - cx) / s;
			final double y = worldY(anchorGeo.lat(), this.zoom) + (anchor.y() - cy) / s;
			this.center = WebMercator.toGeo(x, y, this.zoom, tileSize());
		}
		updateButtons();
		requestRedraw();
	}

	// ========================================================================
	// User actions (they fire the events)
	// ========================================================================

	/** Zoom by whole steps around an anchor (null: the center), animated when the animations are on. */
	private void userZoom(final double steps, final Vector2f anchor) {
		final double base = this.zoomAnimating ? this.zoomTo : this.zoom;
		final double target = clampZoom(steps > 0 ? Math.floor(base + 1e-6) + steps : Math.ceil(base - 1e-6) + steps);
		if (target == base) {
			return;
		}
		stopGlide();
		final GeoPoint anchorGeo = anchor == null ? null : geoAt(anchor);
		if (!ThemeManager.isAnimations()) {
			zoomAround(target, anchor, anchorGeo);
			emitView();
			return;
		}
		this.zoomAnimating = true;
		this.zoomFrom = this.zoom;
		this.zoomTo = target;
		this.zoomStart = ThemeManager.animationTime();
		this.zoomAnchor = anchor;
		this.zoomAnchorGeo = anchorGeo;
		startAnimation();
	}

	private void startAnimation() {
		if (this.animation == null && !isDisposed()) {
			this.animation = every(Duration.ZERO, this::tick);
		}
	}

	private void tick() {
		final long now = ThemeManager.animationTime();
		if (this.zoomAnimating) {
			final double t = Math.max(0.0, Math.min(1.0, (now - this.zoomStart) / (double) ZOOM_ANIMATION_NS));
			final double eased = 1.0 - Math.pow(1.0 - t, 3.0);
			zoomAround(this.zoomFrom + (this.zoomTo - this.zoomFrom) * eased, this.zoomAnchor, this.zoomAnchorGeo);
			if (t >= 1.0) {
				this.zoomAnimating = false;
				emitView();
			}
		}
		if (this.gliding) {
			final double dt = Math.max(0.0, (now - this.glideLast) / 1e9);
			this.glideLast = now;
			final double decay = Math.exp(-dt / 0.325);
			panBy(this.velocityX * dt, this.velocityY * dt);
			this.velocityX *= decay;
			this.velocityY *= decay;
			if (Math.hypot(this.velocityX, this.velocityY) < 15.0 * unit()) {
				this.gliding = false;
				emitView();
			}
		}
		if (!this.zoomAnimating && !this.gliding) {
			stopAnimation();
		}
	}

	private void stopGlide() {
		if (this.gliding) {
			this.gliding = false;
			emitView();
		}
	}

	private void stopAnimation() {
		this.zoomAnimating = false;
		this.gliding = false;
		if (this.animation != null) {
			this.animation.unsubscribe();
			this.animation = null;
		}
	}

	private void updateButtons() {
		final TileSource current = this.source.resolve();
		this.zoomInButton.setDisabled(this.zoom >= current.getMaxZoom() - 1e-6);
		this.zoomOutButton.setDisabled(this.zoom <= current.getMinZoom() + 1e-6);
	}

	// ========================================================================
	// Input
	// ========================================================================

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		final Widget hit = super.getWidgetAtPos(pos);
		if (hit != null || !isVisible()) {
			return hit;
		}
		return isInside(relativePosition(pos)) ? this : null;
	}

	/** Whether a position of the window is on the part (the zoom buttons), which handles its own pointer events. */
	private boolean onPart(final Vector2f pos) {
		final Widget hit = super.getWidgetAtPos(pos);
		return hit != null && hit != this;
	}

	@Override
	protected boolean hidesFocusRingOnPointer() {
		return true;
	}

	@Override
	protected Cursor getCursorAt(final Vector2f pos) {
		if (!isDisabled()) {
			return this.dragging ? Cursor.grabbing : Cursor.grab;
		}
		return super.getCursorAt(pos);
	}

	@Override
	public void setDisabled(final boolean disabled) {
		if (disabled) {
			endDrag();
		}
		super.setDisabled(disabled);
	}

	@Override
	protected boolean systemEventInput(final InputSystem event) {
		final EventInput input = event.event();
		if (this.dragging && isDisabled()) {
			endDrag();
		}
		if (input.type() == KeyType.mouse && (input.inputId() == 4 || input.inputId() == 5)
				&& (input.status() == KeyStatus.down || input.status() == KeyStatus.up) && !isDisabled()
				&& isInside(relativePosition(input.pos()))) {
			if (input.status() == KeyStatus.down && !this.dragging) {
				// the notch up (5) zooms in, around the point under the pointer
				userZoom(input.inputId() == 5 ? 1.0 : -1.0, relativePosition(input.pos()));
			}
			return true;
		}
		return super.systemEventInput(event);
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (isDisabled()) {
			endDrag();
			return false;
		}
		final KeyStatus status = event.status();
		if (event.inputId() != 1) {
			return false;
		}
		final Vector2f local = relativePosition(event.pos());
		if (this.dragging) {
			if (status == KeyStatus.move) {
				dragTo(local);
				return true;
			}
			if (status == KeyStatus.up || status == KeyStatus.upAfter || status == KeyStatus.abort) {
				releaseDrag(status != KeyStatus.abort);
				return true;
			}
			return false;
		}
		// a parent sees a pointer event before its children (Widget.systemEventInput): the zoom buttons take theirs
		if (onPart(event.pos())) {
			return false;
		}
		if (status == KeyStatus.down) {
			requestFocus(FocusCause.POINTER);
			stopAnimation();
			this.dragging = true;
			this.dragMoved = false;
			this.dragStart = local;
			this.dragLast = local;
			this.dragLastTime = ThemeManager.animationTime();
			this.velocityX = 0.0;
			this.velocityY = 0.0;
			grabEvents();
			requestRedraw();
			return true;
		}
		if (status == KeyStatus.pressSingle && !this.lastPressMoved && isInside(local)) {
			final MapMarker marker = markerAt(local);
			if (marker != null) {
				emit(MARKER_CLICK, marker);
			} else {
				emit(MAP_CLICK, geoAt(local));
			}
			return true;
		}
		if (status == KeyStatus.pressDouble && !this.lastPressMoved && isInside(local)) {
			userZoom(1.0, local);
			return true;
		}
		return status == KeyStatus.up;
	}

	private void dragTo(final Vector2f local) {
		final double dx = local.x() - this.dragLast.x();
		final double dy = local.y() - this.dragLast.y();
		if (!this.dragMoved && Math.hypot(local.x() - this.dragStart.x(), local.y() - this.dragStart.y()) < px(3.0f)) {
			return;
		}
		this.dragMoved = true;
		final long now = ThemeManager.animationTime();
		final double dt = (now - this.dragLastTime) / 1e9;
		if (dt > 1e-4) {
			this.velocityX = 0.7 * (dx / dt) + 0.3 * this.velocityX;
			this.velocityY = 0.7 * (dy / dt) + 0.3 * this.velocityY;
		}
		this.dragLastTime = now;
		this.dragLast = local;
		panBy(dx, dy);
		emitView();
	}

	private void releaseDrag(final boolean glide) {
		final boolean moved = this.dragMoved;
		this.lastPressMoved = moved;
		endDrag();
		if (!moved) {
			return;
		}
		final long now = ThemeManager.animationTime();
		final boolean recent = now - this.dragLastTime < 80_000_000L;
		if (glide && recent && ThemeManager.isAnimations() && Math.hypot(this.velocityX, this.velocityY) > 60.0 * unit()) {
			this.gliding = true;
			this.glideLast = now;
			startAnimation();
		}
	}

	private void endDrag() {
		if (!this.dragging) {
			return;
		}
		this.dragging = false;
		unGrabEvents();
		requestRedraw();
	}

	private MapMarker markerAt(final Vector2f local) {
		final float radius = px(getStyle().number("marker-size", getStyleState(), 14.0f)) * 0.5f + px(4.0f);
		for (int i = this.markers.size() - 1; i >= 0; i--) {
			final Vector2f at = screenPosition(this.markers.get(i).position());
			if (Math.hypot(at.x() - local.x(), at.y() - local.y()) <= radius) {
				return this.markers.get(i);
			}
		}
		return null;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (isDisabled() || this.dragging) {
			return false;
		}
		if (event.status() != KeyStatus.down && event.status() != KeyStatus.downRepeat) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (special != null && (special.getCtrl() || special.getMeta() || special.getAlt())) {
			return false;
		}
		final KeyKeyboard key = event.type();
		final float step = px(KEY_STEP);
		double dx = 0.0;
		double dy = 0.0;
		if (key == KeyKeyboard.LEFT) {
			dx = step;
		} else if (key == KeyKeyboard.RIGHT) {
			dx = -step;
		} else if (key == KeyKeyboard.UP) {
			dy = -step;
		} else if (key == KeyKeyboard.DOWN) {
			dy = step;
		} else if (key == KeyKeyboard.CHARACTER && event.getChar() != null) {
			final char c = event.getChar();
			if (c == '+' || c == '=') {
				userZoom(1.0, null);
				return true;
			}
			if (c == '-' || c == '_') {
				userZoom(-1.0, null);
				return true;
			}
			return false;
		} else {
			return false;
		}
		stopAnimation();
		panBy(dx, dy);
		emitView();
		return true;
	}

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		endDrag();
		requestRedraw();
	}

	@Override
	protected void onDispose() {
		endDrag();
		stopAnimation();
		this.themeSubscription.unsubscribe();
		stopRetryTimer();
		if (this.loader != null) {
			this.loader.shutdown();
			this.loader = null;
		}
		this.tiles.clear();
		this.drawn.clear();
		super.onDispose();
	}

	// ========================================================================
	// Tiles
	// ========================================================================

	private TileLoader loader() {
		if (this.loader == null) {
			final WeakReference<MapView> self = new WeakReference<>(this);
			this.loader = new TileLoader(Ewol::runLater, result -> {
				final MapView view = self.get();
				if (view != null) {
					view.deliver(result);
				}
			});
			this.loader.setUserAgent(this.userAgent);
			this.loader.setDiskCache(this.diskCache);
			this.loader.setOffline(this.offline);
			this.loader.setPalette(DebugTiles.palette());
			if (this.retryDelays != null) {
				this.loader.setRetryDelays(this.retryDelays);
			}
		}
		return this.loader;
	}

	/** On the thread of the interface: a tile came. */
	void deliver(final TileLoader.Result result) {
		if (isDisposed() || !result.source().equals(this.resolved)) {
			return;
		}
		final Tile tile = new Tile(result.status(), result.image(), result.stale());
		this.tiles.put(result.key(), tile);
		if (tile.retryable()) {
			startRetryTimer();
		}
		requestRedraw();
	}

	/** Package-private for the tests: how long a failed tile waits before it is asked again. */
	void setFailedRetryMillis(final long millis) {
		this.failedRetryMillis = millis;
	}

	/** Package-private for the tests: the waits between the new tries of the loader. */
	void setRetryDelays(final long... delaysMs) {
		this.retryDelays = delaysMs.clone();
		if (this.loader != null) {
			this.loader.setRetryDelays(delaysMs);
		}
	}

	/** A timer that redraws while a tile waits for its new try, so that the map asks it without a touch of the user. */
	private void startRetryTimer() {
		if (this.retryTimer == null && !isDisposed()) {
			this.retryTimer = every(Duration.ofMillis(Math.max(100L, Math.min(5000L, this.failedRetryMillis / 2))), this::retryTick);
		}
	}

	private void retryTick() {
		boolean waiting = false;
		for (final TileKey key : this.tiles.keys()) {
			final Tile tile = this.tiles.peek(key);
			if (tile != null && tile.retryable()) {
				waiting = true;
				break;
			}
		}
		if (waiting) {
			requestRedraw();
		} else {
			stopRetryTimer();
		}
	}

	private void stopRetryTimer() {
		if (this.retryTimer != null) {
			this.retryTimer.unsubscribe();
			this.retryTimer = null;
		}
	}

	/** @return whether a tile is to be asked of the loader: not there, or a failed one that waited long enough */
	private boolean needsAsk(final TileKey key) {
		final Tile tile = this.tiles.get(key);
		return tile == null || tile.retryable() && System.currentTimeMillis() - tile.at >= this.failedRetryMillis;
	}

	private void dropTiles() {
		if (this.loader != null) {
			this.loader.cancelAll();
		}
		this.tiles.clear();
	}

	private void themeChanged() {
		if (this.loader != null) {
			this.loader.setPalette(DebugTiles.palette());
		}
		if (this.resolved.kind() == TileSource.Kind.DEBUG || this.source.kind() == TileSource.Kind.THEMED) {
			dropTiles();
		}
		requestRedraw();
	}

	private Tile drawableTile(final TileKey key) {
		final Tile tile = this.tiles.get(key);
		return tile != null && tile.drawable() ? tile : null;
	}

	// ========================================================================
	// Drawing
	// ========================================================================

	@Override
	protected void measure() {
		final Style style = getStyle();
		final int state = getStyleState();
		measure(new Vector2f(px(style.number("min-width", state, 320.0f)), px(style.number("min-height", state, 240.0f))));
	}

	@Override
	protected void onDraw() {
		super.onDraw();
		this.background.draw(true);
		for (final CompositingImage image : this.drawn) {
			image.draw(true);
		}
		this.overlay.draw(true);
		this.icons.draw(true);
		this.labels.draw(true);
		this.small.draw(true);
	}

	/**
	 * The map, over the box. {@link AbstractBox#onRegenerateDisplay()} regenerates the part (the zoom buttons) first, then
	 * calls this one when the map needs it: an override of {@code onRegenerateDisplay} here would have to do both.
	 */
	@Override
	protected void regenerateDisplay() {
		super.regenerateDisplay();
		final TileSource current = this.source.resolve();
		if (!current.equals(this.resolved)) {
			dropTiles();
			this.resolved = current;
		}
		this.attribution = current.getAttribution();
		final Style style = getStyle();
		final int state = getStyleState();
		this.background.clear();
		this.overlay.clear();
		this.icons.clear();
		this.labels.clear();
		this.small.clear();
		this.drawn.clear();
		final float[] area = area();
		if (area[2] - area[0] < 1.0f || area[3] - area[1] < 1.0f) {
			this.background.flush();
			this.overlay.flush();
			this.icons.flush();
			this.labels.flush();
			this.small.flush();
			return;
		}
		this.background.setColor(style.color("placeholder-color", state, Color.LIGHT_GRAY));
		this.background.setPos(new Vector2f(area[0], area[1]));
		this.background.rectangle(new Vector2f(area[2], area[3]));
		buildTiles(area, style.color("tile-tint", state, Color.WHITE));
		buildPolylines(area, style, state);
		buildMarkers(style, state);
		buildScale(area, style, state, buildAttribution(area, style, state));
		this.background.flush();
		this.overlay.flush();
		this.icons.flush();
		this.labels.flush();
		this.small.flush();
	}

	private void buildTiles(final float[] area, final Color tint) {
		final TileSource current = this.resolved;
		final int z = (int) Math.max(current.getMinZoom(), Math.min(current.getMaxZoom(), Math.round(this.zoom)));
		final double s = unit();
		final double cwx = worldX(this.center.lon(), this.zoom);
		final double cwy = worldY(this.center.lat(), this.zoom);
		final double width = (area[2] - area[0]) / s;
		final double height = (area[3] - area[1]) / s;
		final WebMercator.TileRange visible = WebMercator.tileRange(cwx, cwy, width, height, this.zoom, z, tileSize(), 0);
		final WebMercator.TileRange wanted = WebMercator.tileRange(cwx, cwy, width, height, this.zoom, z, tileSize(), 1);
		// ask the missing tiles, the nearest to the center first; forget the others
		final List<TileKey> ask = new ArrayList<>();
		for (int y = wanted.minY(); y <= wanted.maxY(); y++) {
			for (int x = wanted.minX(); x <= wanted.maxX(); x++) {
				ask.add(new TileKey(z, x, y));
			}
		}
		final double tileUnits = tileSize() * Math.pow(2.0, this.zoom - z);
		final double centerTileX = cwx / tileUnits - 0.5;
		final double centerTileY = cwy / tileUnits - 0.5;
		ask.sort(Comparator.comparingDouble((final TileKey key) -> Math.hypot(key.x() - centerTileX, key.y() - centerTileY)));
		final TileLoader tileLoader = loader();
		tileLoader.setScale(px(1.0f));
		for (final TileKey key : ask) {
			if (needsAsk(key)) {
				tileLoader.request(current, key);
			}
		}
		tileLoader.retainOnly(TileLoader.keysOf(current, ask));
		// what to draw: the parents of the tiles not there yet, their children, then the tiles
		final Set<TileKey> fallback = new LinkedHashSet<>();
		final List<TileKey> level = new ArrayList<>();
		for (int y = visible.minY(); y <= visible.maxY(); y++) {
			for (int x = visible.minX(); x <= visible.maxX(); x++) {
				final TileKey key = new TileKey(z, x, y);
				if (drawableTile(key) != null) {
					level.add(key);
					continue;
				}
				TileKey parent = key.parent();
				for (int i = 0; i < FALLBACK_LEVELS && parent != null && parent.z() >= current.getMinZoom(); i++) {
					if (drawableTile(parent) != null) {
						fallback.add(parent);
						break;
					}
					parent = parent.parent();
				}
				if (z < current.getMaxZoom()) {
					for (int dy = 0; dy < 2; dy++) {
						for (int dx = 0; dx < 2; dx++) {
							final TileKey child = key.child(dx, dy);
							if (drawableTile(child) != null) {
								fallback.add(child);
							}
						}
					}
				}
			}
		}
		// the tiles in view, the ring around it and the fallbacks in use are never dropped for the size: a view larger
		// than the capacity would otherwise evict a wanted tile at each delivery, and ask it again forever
		final Set<TileKey> keep = new HashSet<>(ask);
		keep.addAll(fallback);
		this.tiles.pin(keep);
		final List<TileKey> order = new ArrayList<>(fallback);
		order.sort(Comparator.comparingInt(TileKey::z));
		final List<TileKey> parents = new ArrayList<>();
		final List<TileKey> children = new ArrayList<>();
		for (final TileKey key : order) {
			(key.z() < z ? parents : children).add(key);
		}
		final Set<TileKey> done = new HashSet<>();
		for (final List<TileKey> group : List.of(parents, children, level)) {
			for (final TileKey key : group) {
				if (done.add(key)) {
					drawTile(key, area, cwx, cwy, s, tint);
				}
			}
		}
	}

	private void drawTile(final TileKey key, final float[] area, final double cwx, final double cwy, final double s, final Color tint) {
		final Tile tile = drawableTile(key);
		if (tile == null) {
			return;
		}
		if (tile.image == null) {
			tile.image = new CompositingImage();
			tile.image.setSource(tile.pending);
			tile.pending = null;
		}
		final double cx = (area[0] + area[2]) * 0.5;
		final double cy = (area[1] + area[3]) * 0.5;
		final double units = tileSize() * Math.pow(2.0, this.zoom - key.z());
		final double x0 = Math.round(cx + (key.x() * units - cwx) * s);
		final double x1 = Math.round(cx + ((key.x() + 1) * units - cwx) * s);
		final double yTop = Math.round(cy - (key.y() * units - cwy) * s);
		final double yBottom = Math.round(cy - ((key.y() + 1) * units - cwy) * s);
		final double qx0 = Math.max(x0, area[0]);
		final double qx1 = Math.min(x1, area[2]);
		final double qy0 = Math.max(yBottom, area[1]);
		final double qy1 = Math.min(yTop, area[3]);
		if (qx1 <= qx0 || qy1 <= qy0 || x1 <= x0 || yTop <= yBottom) {
			return;
		}
		final float u0 = (float) ((qx0 - x0) / (x1 - x0));
		final float u1 = (float) ((qx1 - x0) / (x1 - x0));
		final float v0 = (float) ((yTop - qy1) / (yTop - yBottom));
		final float v1 = (float) ((yTop - qy0) / (yTop - yBottom));
		final CompositingImage image = tile.image;
		image.clear();
		image.setColor(tint);
		image.setPos(new Vector2f((float) qx0, (float) qy0));
		image.printPart(new Vector2f((float) (qx1 - qx0), (float) (qy1 - qy0)), new Vector2f(u0, v0), new Vector2f(u1, v1));
		image.flush();
		this.drawn.add(image);
	}

	private void disc(final float x, final float y, final float radius, final Color color) {
		this.overlay.setThickness(0.0f);
		this.overlay.setColorBg(color);
		this.overlay.setColor(color);
		this.overlay.setPos(new Vector2f(x, y));
		this.overlay.circle(radius);
	}

	private void buildPolylines(final float[] area, final Style style, final int state) {
		final Color themeColor = style.color("track-color", state, Color.BLUE);
		final float themeWidth = style.number("track-width", state, 4.0f);
		for (final MapPolyline line : this.polylines) {
			if (line.points().size() < 2) {
				continue;
			}
			final Color color = line.color() == null ? themeColor : line.color();
			final float half = Math.max(0.5f, px(line.width() > 0.0f ? line.width() : themeWidth) * 0.5f);
			Vector2f previous = null;
			for (final GeoPoint point : line.points()) {
				final Vector2f at = screenPosition(point);
				if (previous != null) {
					final float dx = at.x() - previous.x();
					final float dy = at.y() - previous.y();
					final float length = (float) Math.hypot(dx, dy);
					if (length > 0.01f) {
						final float nx = -dy / length * half;
						final float ny = dx / length * half;
						this.overlay.gradientQuad(new Vector2f(previous.x() + nx, previous.y() + ny), color,
								new Vector2f(previous.x() - nx, previous.y() - ny), color, new Vector2f(at.x() - nx, at.y() - ny), color,
								new Vector2f(at.x() + nx, at.y() + ny), color);
					}
				}
				disc(at.x(), at.y(), half, color);
				previous = at;
			}
		}
	}

	private void buildMarkers(final Style style, final int state) {
		final float size = px(style.number("marker-size", state, 14.0f));
		final Color themeColor = style.color("marker-color", state, Color.RED);
		final Color border = style.color("marker-border-color", state, Color.WHITE);
		final Color labelColor = style.color("label-color", state, Color.BLACK);
		final Color labelBackground = style.color("label-background", state, Color.WHITE);
		final int iconSize = Math.max(8, Math.round(size * 1.6f));
		final List<String> names = new ArrayList<>();
		for (final MapMarker marker : this.markers) {
			if (marker.icon() != null && !names.contains(marker.icon())) {
				names.add(marker.icon());
			}
		}
		if (!names.isEmpty() && (!names.equals(this.atlasNames) || iconSize != this.atlasSize)) {
			this.icons.setAtlas(IconAtlas.get(iconSize, names));
			this.atlasNames = List.copyOf(names);
			this.atlasSize = iconSize;
		}
		this.labels.setFontSize(Math.max(1, Math.round(style.number("font-size", state, 13.0f))));
		final float pad = px(style.number("label-padding", state, 3.0f));
		final float borderWidth = px(style.number("marker-border-width", state, 2.0f));
		for (final MapMarker marker : this.markers) {
			final Vector2f at = screenPosition(marker.position());
			final Color color = marker.color() == null ? themeColor : marker.color();
			if (marker.icon() != null && !names.isEmpty()) {
				this.icons.print(marker.icon(), new Vector2f(at.x() - iconSize * 0.5f, at.y() - iconSize * 0.5f), iconSize, color);
			} else {
				disc(at.x(), at.y(), size * 0.5f + borderWidth, border);
				disc(at.x(), at.y(), size * 0.5f, color);
			}
			if (marker.label() != null && !marker.label().isEmpty()) {
				final Vector2f measured = this.labels.calculateSize(marker.label());
				final float x = at.x() + Math.max(size, iconSize) * 0.5f + pad * 2.0f;
				final float y = at.y() - measured.y() * 0.5f;
				this.overlay.setColor(labelBackground);
				this.overlay.setPos(new Vector2f(x - pad, y - pad * 0.5f));
				this.overlay.rectangle(new Vector2f(x + measured.x() + pad, y + measured.y() + pad * 0.5f));
				this.labels.setColor(labelColor);
				this.labels.setPos(new Vector2f(x, y));
				this.labels.print(marker.label());
			}
		}
	}

	/** @return a length of 1, 2 or 5 times a power of ten, at most the value */
	static double niceLength(final double value) {
		if (!(value > 0.0)) {
			return 0.0;
		}
		final double power = Math.pow(10.0, Math.floor(Math.log10(value)));
		final double digit = value / power;
		return (digit >= 5.0 ? 5.0 : digit >= 2.0 ? 2.0 : 1.0) * power;
	}

	/** @return a length as the scale bar writes it: {@code 500 m}, {@code 2 km}, {@code 0.5 m} */
	static String formatLength(final double meters) {
		if (meters >= 1000.0) {
			return trim(meters / 1000.0) + " km";
		}
		return trim(meters) + " m";
	}

	private static String trim(final double value) {
		if (value == Math.rint(value)) {
			return Long.toString((long) value);
		}
		return String.format(Locale.ROOT,"%.3f", value).replaceAll("0+$", "").replaceAll("\\.$", "");
	}

	/**
	 * @param attribution the left edge (as an x) and the height of the attribution line: the bar goes above it when
	 * they would overlap
	 */
	private void buildScale(final float[] area, final Style style, final int state, final float[] attribution) {
		this.scaleLifted = false;
		final double metersPerPixel = WebMercator.metersPerPixel(this.center.lat(), this.zoom, tileSize()) / unit();
		final float maxWidth = px(style.number("scale-width", state, 100.0f));
		final double meters = niceLength(metersPerPixel * maxWidth);
		if (meters <= 0.0) {
			return;
		}
		final float width = (float) (meters / metersPerPixel);
		final Color color = style.color("scale-color", state, Color.BLACK);
		final Color back = style.color("attribution-background", state, Color.NONE);
		final float pad = px(style.number("scale-margin", state, 6.0f));
		final float line = Math.max(1.0f, px(style.number("scale-line-width", state, 2.0f)));
		final float tick = px(style.number("scale-tick", state, 6.0f));
		final float back3 = px(style.number("label-padding", state, 3.0f));
		final float x = area[0] + pad;
		float y = area[1] + pad;
		final String text = formatLength(meters);
		this.small.setFontSize(Math.max(1, Math.round(style.number("attribution-font-size", state, 11.0f))));
		final Vector2f measured = this.small.calculateSize(text);
		if (x + Math.max(width, measured.x()) + back3 > attribution[0]) {
			y += attribution[1];
			this.scaleLifted = true;
		}
		this.overlay.setColor(back);
		this.overlay.setPos(new Vector2f(x - back3, y - back3));
		this.overlay.rectangle(new Vector2f(x + Math.max(width, measured.x()) + back3, y + tick + measured.y() + back3));
		this.overlay.setColor(color);
		this.overlay.setPos(new Vector2f(x, y));
		this.overlay.rectangle(new Vector2f(x + width, y + line));
		this.overlay.setPos(new Vector2f(x, y));
		this.overlay.rectangle(new Vector2f(x + line, y + tick));
		this.overlay.setPos(new Vector2f(x + width - line, y));
		this.overlay.rectangle(new Vector2f(x + width, y + tick));
		this.small.setColor(color);
		this.small.setPos(new Vector2f(x + line * 2.0f, y + line));
		this.small.print(text);
	}

	/**
	 * Draw the attribution at the right of the map, shortened with an ellipsis to the width of the map.
	 * @return the left edge and the height of what was drawn (for the scale bar to keep clear of it)
	 */
	private float[] buildAttribution(final float[] area, final Style style, final int state) {
		this.small.setFontSize(Math.max(1, Math.round(style.number("attribution-font-size", state, 11.0f))));
		final float pad = px(style.number("label-padding", state, 3.0f));
		final String text = fit(this.attribution, area[2] - area[0] - pad * 2.0f);
		this.shownAttribution = text;
		final Vector2f measured = this.small.calculateSize(text);
		final float x = Math.max(area[0] + pad, area[2] - measured.x() - pad);
		final float y = area[1] + pad;
		final float top = y + measured.y() + pad * 0.5f;
		this.overlay.setColor(style.color("attribution-background", state, Color.NONE));
		this.overlay.setPos(new Vector2f(x - pad, area[1]));
		this.overlay.rectangle(new Vector2f(area[2], top));
		this.small.setColor(style.color("attribution-color", state, Color.BLACK));
		this.small.setPos(new Vector2f(x, y));
		this.small.print(text);
		return new float[] { x - pad, top - area[1] };
	}

	/** @return the text, cut and ended by an ellipsis when it is wider than the room, with the font of {@code small} */
	private String fit(final String text, final float room) {
		if (text.isEmpty() || this.small.calculateSize(text).x() <= room) {
			return text;
		}
		int low = 0;
		int high = text.length();
		while (low < high) {
			final int middle = (low + high + 1) >>> 1;
			if (this.small.calculateSize(text.substring(0, middle).stripTrailing() + ELLIPSIS).x() <= room) {
				low = middle;
			} else {
				high = middle - 1;
			}
		}
		return text.substring(0, low).stripTrailing() + ELLIPSIS;
	}

	/** @return the attribution as drawn, shortened to the width of the map (for the tests) */
	String shownAttribution() {
		return this.shownAttribution;
	}

	/** @return whether the scale bar was lifted above the attribution (for the tests) */
	boolean isScaleLifted() {
		return this.scaleLifted;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public MapView borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public MapView borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public MapView background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public MapView transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public MapView border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public MapView cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public MapView padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public MapView padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public MapView padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public MapView margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public MapView margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public MapView margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public MapView onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public MapView onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public MapView id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public MapView tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public MapView tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public MapView shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public MapView visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public MapView grow() {
		super.grow();
		return this;
	}

	@Override
	public MapView grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public MapView stretch() {
		super.stretch();
		return this;
	}

	@Override
	public MapView stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public MapView align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public MapView minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public MapView minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public MapView minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public MapView maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public MapView maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public MapView maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public MapView width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public MapView height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public MapView widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public MapView heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public MapView clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public MapView clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public MapView focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public MapView tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public MapView style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public MapView disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public MapView cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
