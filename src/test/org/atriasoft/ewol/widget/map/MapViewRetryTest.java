package org.atriasoft.ewol.widget.map;

import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

/** The tiles that failed are asked again by the map, after a delay (a local server only, never the internet). */
class MapViewRetryTest {
	private HttpServer server;

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
		if (this.server != null) {
			this.server.stop(0);
		}
	}

	@Test
	void aFailedTileInViewIsAskedAgainAfterTheDelay() throws IOException {
		final AtomicInteger hits = new AtomicInteger();
		this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		this.server.createContext("/", exchange -> {
			hits.incrementAndGet();
			exchange.sendResponseHeaders(500, -1);
			exchange.close();
		});
		this.server.start();
		final TileSource source = TileSource.xyz("retry-test", "Retry", "http://127.0.0.1:" + this.server.getAddress().getPort() + "/{z}/{x}/{y}.png",
				"test tiles");
		final MapView map = new MapView();
		map.setDiskCache(null);
		map.setRetryDelays(1);
		map.setFailedRetryMillis(300);
		map.setSource(source);
		map.setView(GeoPoint.of(0.0, 0.0), 1);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Map").size(400, 400).content(map)).frame();
		ui.waitUntil(() -> map.getMemoryTileCount() > 0 && map.getLoadingTileCount() == 0 && hits.get() > 0, Duration.ofSeconds(10),
				"every tile failed once");
		final int first = hits.get();
		ui.waitUntil(() -> hits.get() >= 2 * first, Duration.ofSeconds(10), "the failed tiles asked again");
		assertTrue(hits.get() >= 2 * first);
	}
}
