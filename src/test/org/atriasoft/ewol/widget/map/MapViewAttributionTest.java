package org.atriasoft.ewol.widget.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Window;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

/** The attribution is cut to the width of the map, and the scale bar keeps clear of it (debug tiles: no network). */
class MapViewAttributionTest {
	private static final String LONG = "Map data: OpenStreetMap contributors, SRTM | Map style: OpenTopoMap (CC-BY-SA) and a very long list of other credits";

	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	private static MapView show(final String attribution, final int width) {
		final TileSource source = TileSource.xyz("attribution-test", "A", "http://127.0.0.1:9/{z}/{x}/{y}.png", attribution);
		final MapView map = new MapView();
		map.setDiskCache(null);
		map.setOffline(true);
		map.setSource(source);
		map.setView(GeoPoint.of(48.0, 2.0), 5);
		HeadlessUi.show(() -> Window.create("Map").size(width, 400).content(map)).frame();
		return map;
	}

	@Test
	void aLongAttributionIsCutWithAnEllipsisAndTheScaleBarGoesClearOfIt() {
		final MapView map = show(LONG, 400);
		assertEquals(LONG, map.getAttribution(), "the full text stays available");
		final String shown = map.shownAttribution();
		assertTrue(shown.endsWith("…"), shown);
		assertTrue(shown.length() < LONG.length(), shown);
		assertTrue(LONG.startsWith(shown.substring(0, shown.length() - 1)), shown);
		assertTrue(map.isScaleLifted(), "the scale bar would sit on the attribution");
	}

	@Test
	void aShortAttributionIsShownWholeAndTheScaleBarStays() {
		final MapView map = show("short credit", 900);
		assertEquals("short credit", map.shownAttribution());
		assertFalse(map.isScaleLifted());
	}
}
