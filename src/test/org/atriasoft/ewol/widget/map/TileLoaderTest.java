package org.atriasoft.ewol.widget.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import javax.imageio.ImageIO;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/** The maths of Web Mercator, the sources, the memory cache, and the loader against a local server (never the internet). */
class TileLoaderTest {
	private HttpServer server;
	private final AtomicInteger hits = new AtomicInteger();
	private final AtomicInteger concurrent = new AtomicInteger();
	private final AtomicInteger maxConcurrent = new AtomicInteger();
	private final List<String> agents = new CopyOnWriteArrayList<>();
	/** One permit for each request that reaches the server, one for each it has answered (or failed to). */
	private final Semaphore arrived = new Semaphore(0);
	private final Semaphore served = new Semaphore(0);
	private volatile CountDownLatch gate;
	private volatile long delayMs = 60;
	/** Not 0: the server answers every request with this status. */
	private volatile int failStatus;
	private byte[] png;

	@TempDir
	Path cache;

	@BeforeEach
	void startServer() throws IOException {
		TileLoader.resetSharedLimiter();
		final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
		ImageIO.write(new BufferedImage(8, 8, BufferedImage.TYPE_INT_ARGB), "png", bytes);
		this.png = bytes.toByteArray();
		this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		this.server.setExecutor(Executors.newFixedThreadPool(8));
		this.server.createContext("/", this::serve);
		this.server.start();
	}

	@AfterEach
	void stopServer() {
		final CountDownLatch open = this.gate;
		if (open != null) {
			open.countDown();
		}
		this.server.stop(0);
	}

	private void serve(final HttpExchange exchange) throws IOException {
		this.hits.incrementAndGet();
		this.agents.add(exchange.getRequestHeaders().getFirst("User-Agent"));
		final int now = this.concurrent.incrementAndGet();
		this.maxConcurrent.accumulateAndGet(now, Math::max);
		this.arrived.release();
		try {
			final CountDownLatch wait = this.gate;
			if (wait != null) {
				wait.await(5, TimeUnit.SECONDS);
			}
			Thread.sleep(this.delayMs);
			if (this.failStatus != 0) {
				exchange.sendResponseHeaders(this.failStatus, -1);
			} else if ("gone".equals(exchange.getRequestURI().getQuery())) {
				exchange.sendResponseHeaders(404, -1);
			} else {
				exchange.getResponseHeaders().add("Cache-Control", "max-age=3600");
				exchange.sendResponseHeaders(200, this.png.length);
				try (OutputStream out = exchange.getResponseBody()) {
					out.write(this.png);
				}
			}
		} catch (final InterruptedException e) {
			Thread.currentThread().interrupt();
		} finally {
			this.concurrent.decrementAndGet();
			exchange.close();
			this.served.release();
		}
	}

	private TileSource local() {
		// the query ?gone asks the 404 of the server
		return TileSource.xyz("local-test", "Local", "http://127.0.0.1:" + this.server.getAddress().getPort() + "/{z}/{x}/{y}.png", "test tiles");
	}

	/** Wait for a state the loader reaches by itself (no time window: the bound only stops a test that hangs). */
	private static void awaitCondition(final BooleanSupplier condition, final String what) throws InterruptedException {
		final long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(10);
		while (!condition.getAsBoolean()) {
			assertTrue(System.nanoTime() < end, what);
			Thread.sleep(2);
		}
	}

	private static TileLoader.Result take(final BlockingQueue<TileLoader.Result> results) throws InterruptedException {
		final TileLoader.Result result = results.poll(10, TimeUnit.SECONDS);
		assertNotNull(result, "a result in time");
		return result;
	}

	@Test
	void mercatorMathsAndTileRanges() {
		assertEquals(128.0, WebMercator.lonToX(0.0, 0, 256), 1e-9);
		assertEquals(128.0, WebMercator.latToY(0.0, 0, 256), 1e-9);
		assertEquals(0.0, WebMercator.latToY(WebMercator.MAX_LATITUDE, 0, 256), 1e-6);
		final GeoPoint paris = GeoPoint.of(48.8566, 2.3522);
		assertEquals(new TileKey(12, 2074, 1409), WebMercator.tileAt(paris, 12));
		final GeoPoint back = WebMercator.toGeo(WebMercator.lonToX(paris.lon(), 7.5, 256), WebMercator.latToY(paris.lat(), 7.5, 256), 7.5, 256);
		assertEquals(paris.lat(), back.lat(), 1e-9);
		assertEquals(paris.lon(), back.lon(), 1e-9);
		assertEquals(156543.03, WebMercator.metersPerPixel(0.0, 0, 256), 0.01);
		assertEquals(156543.03 / 2.0, WebMercator.metersPerPixel(60.0, 0, 256), 0.01);
		// a view of 512x256 at zoom 2 centered on the world: the 4 columns, the 2 middle rows; with a ring, everything
		final WebMercator.TileRange range = WebMercator.tileRange(512, 512, 512, 256, 2, 2, 256, 0);
		assertEquals(new WebMercator.TileRange(2, 1, 2, 1, 2), range);
		assertEquals(4, range.count());
		assertEquals(new WebMercator.TileRange(2, 0, 3, 0, 3), WebMercator.tileRange(512, 512, 512, 256, 2, 2, 256, 1));
		// a view at zoom 2.5 that shows the tiles of zoom 2, scaled
		assertEquals(new WebMercator.TileRange(2, 1, 2, 1, 2), WebMercator.tileRange(724, 724, 100, 100, 2.5, 2, 256, 0));
		assertEquals(new TileKey(1, 1, 0), new TileKey(2, 3, 1).parent());
		assertEquals(new TileKey(3, 7, 2), new TileKey(2, 3, 1).child(1, 0));
		assertEquals(-170.0, GeoPoint.of(0.0, 190.0).lon(), 1e-9);
		assertThrows(IllegalArgumentException.class, () -> GeoPoint.of(91.0, 0.0));
		assertEquals(343_000.0, GeoPoint.of(48.8566, 2.3522).distanceTo(GeoPoint.of(51.5074, -0.1278)), 2_000.0);
		assertEquals("500 m", MapView.formatLength(MapView.niceLength(730.0)));
		assertEquals("2 km", MapView.formatLength(MapView.niceLength(2900.0)));
	}

	@Test
	void aRetinaSourceAsksForItsDoubleTilesFromTheScaleOfOnePointFive() {
		final TileKey key = new TileKey(3, 4, 2);
		final TileSource carto = TileSources.cartoDark();
		assertTrue(carto.isRetina());
		assertEquals("https://c.basemaps.cartocdn.com/dark_all/3/4/2.png", carto.url(key));
		assertEquals("https://c.basemaps.cartocdn.com/dark_all/3/4/2.png", carto.url(key, 1.25f));
		assertEquals("https://c.basemaps.cartocdn.com/dark_all/3/4/2@2x.png", carto.url(key, 1.5f));
		assertEquals("https://c.basemaps.cartocdn.com/dark_all/3/4/2@2x.png", carto.url(key, 2.0f));
		assertEquals("https://tile.openstreetmap.org/3/4/2.png", TileSources.osm().url(key, 2.0f));
		assertTrue(!TileSources.osm().isRetina());
		final TileSource own = TileSource.xyz("own-r", "Own", "https://a.example/{z}/{x}/{y}{r}.png", "credit").subdomains("a").retina(true);
		assertEquals("https://a.example/3/4/2@2x.png", own.url(key, 3.0f));
		assertEquals("https://a.example/3/4/2.png", own.retina(false).url(key, 3.0f));
	}

	@Test
	void theNamesOfTheBuiltInSourcesAreTranslatedAndAGivenNameIsKept() {
		assertEquals("Debug grid", TileSources.debug().getName());
		assertEquals("CARTO light", TileSources.cartoLight().getName());
		assertEquals("CARTO light / CARTO dark", TileSources.followTheme(TileSources.cartoLight(), TileSources.cartoDark()).getName());
		assertEquals("osm", TileSource.xyz("osm", "osm", "https://a.example/{z}/{x}/{y}.png", "credit").getName());
		assertEquals("My name", TileSource.xyz("debug", "My name", "https://a.example/{z}/{x}/{y}.png", "credit").getName());
	}

	@Test
	void sourcesCheckTheirValuesAndBuildTheirAddresses() {
		assertThrows(IllegalArgumentException.class, () -> TileSource.xyz("x", "X", "https://a/{z}/{x}/{y}.png", " "));
		assertThrows(IllegalArgumentException.class, () -> TileSource.xyz("../up", "X", "https://a/{z}/{x}/{y}.png", "a"));
		assertThrows(IllegalArgumentException.class, () -> TileSource.xyz("x", "X", "file:///{z}/{x}/{y}", "a"));
		assertThrows(IllegalArgumentException.class, () -> TileSource.xyz("x", "X", "https://{s}.a/{z}/{x}/{y}.png", "a").subdomains());
		assertEquals("https://tile.openstreetmap.org/3/4/2.png", TileSources.osm().url(new TileKey(3, 4, 2)));
		assertEquals("https://c.basemaps.cartocdn.com/dark_all/3/4/2.png", TileSources.cartoDark().url(new TileKey(3, 4, 2)));
		assertEquals("https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/3/2/4",
				TileSources.esriWorldImagery().url(new TileKey(3, 4, 2)));
		assertEquals(17, TileSources.openTopoMap().getMaxZoom());
		for (final TileSource source : TileSources.all()) {
			assertTrue(!source.getAttribution().isBlank(), source.getId());
		}
		assertNull(TileSources.debug().url(new TileKey(0, 0, 0)));
		final TileSource themed = TileSources.followTheme(TileSources.cartoLight(), TileSources.cartoDark());
		assertEquals(TileSources.cartoLight().getId() + "_" + TileSources.cartoDark().getId(), themed.getId());
		final String longId = "a".repeat(60);
		final TileSource longPair = TileSources.followTheme(TileSource.xyz(longId, "A", "https://a/{z}/{x}/{y}.png", "a"),
				TileSource.xyz(longId, "B", "https://b/{z}/{x}/{y}.png", "b"));
		assertEquals(64, longPair.getId().length(), "cut to the length the id check takes");
	}

	@Test
	void theMemoryCacheDropsTheLeastUsedTile() {
		final List<String> dropped = new ArrayList<>();
		final TileLru<String, String> lru = new TileLru<>(2, (key, value) -> dropped.add(key));
		lru.put("a", "A");
		lru.put("b", "B");
		lru.get("a");
		lru.put("c", "C");
		assertEquals(List.of("b"), dropped);
		assertEquals(List.of("a", "c"), lru.keys());
		lru.setCapacity(1);
		assertEquals(List.of("b", "a"), dropped);
		lru.clear();
		assertEquals(List.of("b", "a", "c"), dropped);
	}

	@Test
	void aTemplateThatGivesNoAddressIsRefusedAndABadTileFailsAlone() throws Exception {
		assertThrows(IllegalArgumentException.class,
				() -> TileSource.xyz("keyed", "K", "https://tiles.example/{z}/{x}/{y}.png?key={apikey}", "K"));
		assertThrows(IllegalArgumentException.class, () -> TileSource.xyz("spaced", "S", "https://tiles.example/my tiles/{z}/{x}/{y}.png", "S"));
		final BlockingQueue<TileLoader.Result> results = new LinkedBlockingQueue<>();
		final TileLoader loader = new TileLoader(Runnable::run, results::add);
		try {
			final TileSource bad = TileSource.xyz("bad", "B", "https://{s}.tiles.example/{z}/{x}/{y}.png", "B").subdomains("a b");
			loader.request(bad, new TileKey(1, 0, 0));
			final TileLoader.Result result = results.poll(10, TimeUnit.SECONDS);
			assertNotNull(result, "the tile is delivered");
			assertEquals(TileLoader.Status.FAILED, result.status());
		} finally {
			loader.shutdown();
		}
	}

	@Test
	void aTileStaysAskedUntilItsDeliveryRuns() throws Exception {
		final BlockingQueue<Runnable> interfaceThread = new LinkedBlockingQueue<>();
		final List<TileLoader.Result> results = new ArrayList<>();
		final TileLoader loader = new TileLoader(interfaceThread::add, results::add);
		try {
			final TileSource source = TileSources.debug();
			final TileKey key = new TileKey(2, 1, 1);
			loader.request(source, key);
			final Runnable delivery = interfaceThread.poll(10, TimeUnit.SECONDS);
			assertNotNull(delivery, "the tile is drawn and its delivery waits for the interface");
			assertTrue(loader.isPending(source, key), "still asked: the map must not ask it again before it has it");
			loader.request(source, key);
			assertNull(interfaceThread.poll(200, TimeUnit.MILLISECONDS), "not drawn twice");
			delivery.run();
			assertEquals(1, results.size());
			assertEquals(0, loader.pendingCount());
		} finally {
			loader.shutdown();
		}
	}

	@Test
	void theLifeOfATileOnDiskFollowsTheServerWithinBounds() {
		assertEquals(TileLoader.DEFAULT_TTL, TileLoader.ttl(""));
		assertEquals(Duration.ofSeconds(3600), TileLoader.ttl("public, max-age=3600"));
		assertEquals(Duration.ofSeconds(60), TileLoader.ttl("max-age=0"), "a minute at least");
		assertEquals(TileLoader.MAX_TTL, TileLoader.ttl("max-age=99999999999"), "a year at most");
		assertEquals(TileLoader.MAX_TTL, TileLoader.ttl("max-age=999999999999999999999999"), "no overflow");
		assertNull(TileLoader.ttl("No-Store, max-age=600"), "never written");
	}

	@Test
	void thePinnedTilesStayBeyondTheCapacity() {
		final List<String> dropped = new ArrayList<>();
		final TileLru<String, String> lru = new TileLru<>(2, (key, value) -> dropped.add(key));
		lru.pin(Set.of("a", "b", "c"));
		lru.put("a", "A");
		lru.put("b", "B");
		lru.put("c", "C");
		lru.put("d", "D");
		assertEquals(List.of("d"), dropped, "the one not pinned goes, the oldest pinned stay");
		assertEquals(List.of("a", "b", "c"), lru.keys());
		lru.pin(Set.of("c"));
		assertEquals(List.of("d", "a"), dropped, "unpinned, the oldest go back to the size");
		assertEquals(List.of("b", "c"), lru.keys());
	}

	@Test
	void theLoaderSendsItsAgentAndNeverMoreThanTwoRequestsAtOnce() throws Exception {
		final BlockingQueue<TileLoader.Result> results = new LinkedBlockingQueue<>();
		final TileLoader loader = new TileLoader(Runnable::run, results::add);
		try {
			loader.setUserAgent("ewol-mapview/test");
			loader.setDiskCache(this.cache);
			final TileSource source = local();
			for (int x = 0; x < 6; x++) {
				loader.request(source, new TileKey(3, x, 1));
			}
			loader.request(source, new TileKey(3, 0, 4));
			int loaded = 0;
			for (int i = 0; i < 7; i++) {
				final TileLoader.Result result = take(results);
				if (result.status() == TileLoader.Status.LOADED) {
					assertNotNull(result.image());
					loaded++;
				}
			}
			assertEquals(7, loaded, "every tile came");
			assertTrue(this.maxConcurrent.get() <= TileLoader.MAX_PER_HOST, "at most two at once: " + this.maxConcurrent.get());
			assertTrue(loader.maxInFlightSeen() == TileLoader.MAX_PER_HOST, "the host was used up to its limit");
			for (final String agent : this.agents) {
				assertEquals("ewol-mapview/test", agent);
			}
			assertTrue(Files.isRegularFile(loader.cacheFile(source, new TileKey(3, 2, 1))), "written to the disk cache");
		} finally {
			loader.shutdown();
		}
	}

	@Test
	void twoLoadersShareTheLimitOfTwoRequestsToAServer() throws Exception {
		this.delayMs = 150;
		final BlockingQueue<TileLoader.Result> results = new LinkedBlockingQueue<>();
		final TileLoader first = new TileLoader(Runnable::run, results::add);
		final TileLoader second = new TileLoader(Runnable::run, results::add);
		try {
			final TileSource source = local();
			for (int x = 0; x < 4; x++) {
				first.request(source, new TileKey(3, x, 1));
				second.request(source, new TileKey(3, x, 2));
			}
			for (int i = 0; i < 8; i++) {
				assertEquals(TileLoader.Status.LOADED, take(results).status());
			}
			assertEquals(8, this.hits.get());
			assertTrue(this.maxConcurrent.get() <= TileLoader.MAX_PER_HOST, "two loaders, at most two at once: " + this.maxConcurrent.get());
			assertEquals(TileLoader.MAX_PER_HOST, this.maxConcurrent.get(), "the limit was reached");
			awaitCondition(() -> TileLoader.sharedInFlight("127.0.0.1:" + this.server.getAddress().getPort()) == 0, "the places are given back");
		} finally {
			first.shutdown();
			second.shutdown();
		}
	}

	@Test
	void theSubdomainsOfASourceAreOneServerForTheLimit() {
		final TileSource carto = TileSources.cartoLight();
		final String a = TileLoader.hostKey(carto, URI.create(carto.url(new TileKey(3, 0, 0))));
		final String b = TileLoader.hostKey(carto, URI.create(carto.url(new TileKey(3, 1, 0))));
		final String c = TileLoader.hostKey(carto, URI.create(carto.url(new TileKey(3, 2, 0))));
		assertEquals(a, b);
		assertEquals(b, c);
		assertEquals("*.basemaps.cartocdn.com", a);
		final TileSource plain = TileSources.osm();
		assertEquals("tile.openstreetmap.org:443", TileLoader.hostKey(plain, URI.create(plain.url(new TileKey(3, 0, 0)))));
		final TileSource ported = TileSource.xyz("ported", "P", "http://{s}.localhost:8080/{z}/{x}/{y}.png", "p");
		assertEquals(TileLoader.hostKey(ported, URI.create(ported.url(new TileKey(1, 0, 0)))),
				TileLoader.hostKey(ported, URI.create(ported.url(new TileKey(1, 1, 0)))));
	}

	@Test
	void aMissingTileIsEmptyAndTheDiskCacheAsksNothing() throws Exception {
		final TileSource source = TileSource.xyz("local-404", "Local", "http://127.0.0.1:" + this.server.getAddress().getPort() + "/{z}/{x}/{y}.png?gone",
				"test tiles");
		final BlockingQueue<TileLoader.Result> results = new LinkedBlockingQueue<>();
		final TileLoader first = new TileLoader(Runnable::run, results::add);
		final TileSource good = local();
		try {
			first.setDiskCache(this.cache);
			first.request(source, new TileKey(1, 0, 0));
			assertEquals(TileLoader.Status.EMPTY, take(results).status());
			first.request(good, new TileKey(1, 1, 1));
			assertEquals(TileLoader.Status.LOADED, take(results).status());
		} finally {
			first.shutdown();
		}
		final int before = this.hits.get();
		final TileLoader second = new TileLoader(Runnable::run, results::add);
		try {
			second.setDiskCache(this.cache);
			second.request(source, new TileKey(1, 0, 0));
			assertEquals(TileLoader.Status.EMPTY, take(results).status(), "a cached 404");
			second.request(good, new TileKey(1, 1, 1));
			assertEquals(TileLoader.Status.LOADED, take(results).status(), "a cached tile");
			assertEquals(before, this.hits.get(), "the cache asked nothing");
			// offline: the cache, or nothing, and never the server
			second.setOffline(true);
			second.request(good, new TileKey(1, 0, 1));
			assertEquals(TileLoader.Status.MISSING, take(results).status());
			assertEquals(before, this.hits.get(), "offline asks nothing");
		} finally {
			second.shutdown();
		}
	}

	@Test
	void aFailedFetchGivesTheExpiredCopyOnDiskAndMarksItStale() throws Exception {
		final TileSource source = local();
		final TileKey key = new TileKey(2, 1, 1);
		final BlockingQueue<TileLoader.Result> results = new LinkedBlockingQueue<>();
		final TileLoader loader = new TileLoader(Runnable::run, results::add);
		try {
			loader.setDiskCache(this.cache);
			loader.setRetryDelays(1, 1);
			final Path file = loader.cacheFile(source, key);
			Files.createDirectories(file.getParent());
			Files.write(file, this.png);
			Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis() - 3_600_000L));
			this.failStatus = 500;
			loader.request(source, key);
			final TileLoader.Result stale = take(results);
			assertEquals(TileLoader.Status.LOADED, stale.status(), "the old copy, not a failure");
			assertTrue(stale.stale());
			assertNotNull(stale.image());
			assertEquals(3, this.hits.get(), "one try and the two new tries");
			// without a copy the tile fails, and is not stale
			loader.request(source, new TileKey(2, 0, 0));
			final TileLoader.Result failed = take(results);
			assertEquals(TileLoader.Status.FAILED, failed.status());
			assertTrue(!failed.stale());
			// the server is back: the stale copy is replaced by a fresh one
			this.failStatus = 0;
			loader.request(source, key);
			final TileLoader.Result fresh = take(results);
			assertEquals(TileLoader.Status.LOADED, fresh.status());
			assertTrue(!fresh.stale());
		} finally {
			loader.shutdown();
		}
	}

	@Test
	void cancelledTilesAreNeverDelivered() throws Exception {
		this.gate = new CountDownLatch(1);
		final BlockingQueue<TileLoader.Result> results = new LinkedBlockingQueue<>();
		final TileLoader loader = new TileLoader(Runnable::run, results::add);
		try {
			final TileSource source = local();
			for (int x = 0; x < 4; x++) {
				loader.request(source, new TileKey(2, x, 0));
			}
			// the server holds the first two behind the gate: the two others wait in the queue of the host
			assertTrue(this.arrived.tryAcquire(2, 10, TimeUnit.SECONDS), "two requests reach the server");
			assertEquals(2, loader.sentCount(), "two at once, the others queued");
			final List<TileKey> inFlight = loader.inFlightKeys();
			assertEquals(2, inFlight.size(), "the two requests the server holds");
			// keep one in flight: the other is aborted, ends at once and frees its place, which no dropped queued tile may take
			final TileKey kept = inFlight.get(0);
			loader.retainOnly(TileLoader.keysOf(source, List.of(kept)));
			assertEquals(1, loader.pendingCount(), "only the kept tile is still asked");
			assertTrue(loader.isPending(source, kept));
			awaitCondition(() -> loader.inFlightCount() == 1, "the dropped request ended, the kept one goes on");
			assertEquals(2, loader.sentCount(), "the queued tiles were never sent");
			loader.cancelAll();
			assertEquals(0, loader.pendingCount());
			assertEquals(2, loader.sentCount(), "the queued tiles were never sent");
			this.gate.countDown();
			// the server answers what it held, the loader ends its two requests: then nothing may come
			assertTrue(this.served.tryAcquire(2, 10, TimeUnit.SECONDS), "the server answered the two requests");
			awaitCondition(() -> loader.inFlightCount() == 0, "the loader ended its requests");
			assertTrue(results.isEmpty(), "nothing cancelled is delivered: " + results);
			assertEquals(0, loader.pendingCount());
			assertEquals(2, loader.sentCount(), "no new try either");
			assertEquals(2, this.hits.get(), "the server saw the two requests only");
		} finally {
			loader.shutdown();
		}
		assertTrue(Set.of(TileLoader.Status.values()).size() == 4);
	}

	@Test
	void theDebugAndFolderSourcesNeedNoNetwork(@TempDir final Path folder) throws Exception {
		Files.createDirectories(folder.resolve("1").resolve("0"));
		ImageIO.write(new BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB), "png", folder.resolve("1").resolve("0").resolve("1.png").toFile());
		final BlockingQueue<TileLoader.Result> results = new LinkedBlockingQueue<>();
		final TileLoader loader = new TileLoader(Runnable::run, results::add);
		try {
			loader.setPalette(new DebugTiles.Palette(Color.WHITE, Color.LIGHT_GRAY, Color.GRAY, Color.BLACK));
			loader.request(TileSources.debug(), new TileKey(4, 3, 2));
			final TileLoader.Result debug = take(results);
			assertEquals(TileLoader.Status.LOADED, debug.status());
			assertEquals(256, debug.image().getWidth());
			loader.request(TileSources.folder(folder), new TileKey(1, 0, 1));
			assertEquals(TileLoader.Status.LOADED, take(results).status());
			loader.request(TileSources.folder(folder), new TileKey(1, 1, 1));
			assertEquals(TileLoader.Status.EMPTY, take(results).status());
			assertEquals(0, this.hits.get());
		} finally {
			loader.shutdown();
		}
	}
}
