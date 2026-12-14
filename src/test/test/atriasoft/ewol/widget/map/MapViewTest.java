package test.atriasoft.ewol.widget.map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.map.GeoPoint;
import org.atriasoft.ewol.widget.map.MapMarker;
import org.atriasoft.ewol.widget.map.MapPolyline;
import org.atriasoft.ewol.widget.map.MapView;
import org.atriasoft.ewol.widget.map.TileSources;
import org.atriasoft.gale.key.KeyStatus;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import test.atriasoft.ewol.UserInput;

/** The map: drag, wheel, keys, double click, events from the user only, the attribution; the debug tiles only. */
class MapViewTest {
	@BeforeAll
	static void setUpClass() {
		HeadlessUi.start();
	}

	@AfterEach
	void tearDown() {
		HeadlessUi.reset();
	}

	private static final class Shown {
		final MapView map;
		final HeadlessUi ui;
		final List<String> events = new ArrayList<>();

		Shown() {
			this.map = new MapView().source(TileSources.debug()).view(GeoPoint.of(48.8566, 2.3522), 5);
			this.map.setDiskCache(null);
			this.map.onViewChange(view -> this.events.add("view " + view.zoom()))
					.onMapClick(point -> this.events.add("click"))
					.onMarkerClick(marker -> this.events.add("marker " + marker.label()));
			this.ui = HeadlessUi.show(() -> Window.create("Map").size(600, 400).content(this.map)).frame();
		}

		Vector2f center() {
			return new Vector2f(this.map.getOrigin().x() + this.map.getSize().x() * 0.5f,
					this.map.getOrigin().y() + this.map.getSize().y() * 0.5f);
		}

		Vector2f at(final float dx, final float dy) {
			final Vector2f c = center();
			return new Vector2f(c.x() + dx, c.y() + dy);
		}
	}

	@Test
	void theTilesLoadAndTheAttributionIsShown() {
		final Shown shown = new Shown();
		shown.ui.waitUntil(() -> shown.map.getMemoryTileCount() > 0 && shown.map.getLoadingTileCount() == 0, Duration.ofSeconds(10),
				"the debug tiles");
		assertEquals("ewol debug tiles", shown.map.getAttribution());
		shown.ui.checkLayout();
		assertTrue(shown.events.isEmpty(), "no event without the user");
	}

	@Test
	void aViewLargerThanTheMemoryKeepsItsTilesAndSettles() {
		final MapView map = new MapView().source(TileSources.debug()).view(GeoPoint.of(48.8566, 2.3522), 5);
		map.setDiskCache(null);
		map.setMemoryCacheSize(32);
		map.minSize(1500, 900);
		final HeadlessUi ui = HeadlessUi.show(() -> Window.create("Map").size(1600, 1000).content(map)).frame();
		// about 10 x 7 tiles in view and around it: far more than 32; an evicted wanted tile was asked again forever
		ui.waitUntil(() -> map.getMemoryTileCount() > 0 && map.getLoadingTileCount() == 0, Duration.ofSeconds(10),
				"nothing loading any more");
		final int kept = map.getMemoryTileCount();
		assertTrue(kept > 32, "every wanted tile kept: " + kept + " tiles, a map of " + map.getSize());
		for (int i = 0; i < 5; i++) {
			ui.frame();
		}
		assertEquals(0, map.getLoadingTileCount(), "nothing asked again");
		assertEquals(kept, map.getMemoryTileCount());
		assertEquals(32, map.getMemoryCacheSize(), "the capacity given stays the one given");
	}

	@Test
	void theZoomButtonsAreInsideTheMapAndZoom() {
		final Shown shown = new Shown();
		final List<Button> buttons = shown.ui.findAll(Button.class);
		assertEquals(2, buttons.size(), shown.ui.dump());
		final Button zoomIn = buttons.get(0);
		assertTrue(zoomIn.getSize().x() > 4.0f && zoomIn.getSize().y() > 4.0f, "the button has a size: " + zoomIn.getSize());
		assertTrue(zoomIn.getOrigin().x() >= shown.map.getOrigin().x() && zoomIn.getOrigin().y() >= shown.map.getOrigin().y(),
				"inside the map: " + zoomIn.getOrigin());
		assertTrue(zoomIn.isVisible() && !zoomIn.isDisabled(), "usable");
		assertTrue(buttons.get(0).getSize().x() < shown.map.getSize().x() * 0.5f, "the part is only the buttons, not the whole map");
	}

	@Test
	void theZoomButtonsZoomAndAreNoMapClick() {
		final Shown shown = new Shown();
		final List<Button> buttons = shown.ui.findAll(Button.class);
		assertEquals(2, buttons.size(), shown.ui.dump());
		final Button zoomIn = buttons.get(0);
		final Button zoomOut = buttons.get(1);
		assertTrue(zoomIn.getOrigin().y() > zoomOut.getOrigin().y(), "+ above - (y goes up)");
		shown.ui.click(zoomIn).frame();
		shown.ui.waitUntil(() -> shown.map.getMapZoom() == 6.0, Duration.ofSeconds(5), "+ zooms in");
		shown.ui.click(zoomOut).frame();
		shown.ui.waitUntil(() -> shown.map.getMapZoom() == 5.0, Duration.ofSeconds(5), "- zooms out");
		assertTrue(shown.events.stream().noneMatch(e -> e.equals("click")), "a button is no map click: " + shown.events);
		shown.events.clear();
		// beside the buttons: the map itself
		final Vector2f beside = new Vector2f(zoomIn.getOrigin().x() + zoomIn.getSize().x() + 20.0f,
				zoomIn.getOrigin().y() + zoomIn.getSize().y() * 0.5f);
		shown.ui.click(beside).frame();
		assertEquals(List.of("click"), shown.events);
		assertEquals(5.0, shown.map.getMapZoom(), 1e-9);
	}

	@Test
	void theSettersFireNoEvent() {
		final Shown shown = new Shown();
		shown.map.setCenter(GeoPoint.of(10.0, 10.0));
		shown.map.setMapZoom(7);
		shown.map.zoomIn();
		shown.map.zoomOut();
		shown.map.addMarker(MapMarker.of(GeoPoint.of(10.0, 10.0), "here"));
		shown.map.addPolyline(MapPolyline.of(List.of(GeoPoint.of(10.0, 10.0), GeoPoint.of(11.0, 11.0))));
		shown.ui.frame();
		assertEquals(7.0, shown.map.getMapZoom(), 1e-9);
		assertTrue(shown.events.isEmpty(), "the setters are silent: " + shown.events);
		assertEquals(19.0, shown.map.view(GeoPoint.of(0.0, 0.0), 40).getMapZoom(), 1e-9, "kept within the zooms of the source");
	}

	@Test
	void aDragPansAndAClickGivesThePoint() {
		final Shown shown = new Shown();
		final GeoPoint before = shown.map.getCenter();
		shown.ui.drag(shown.center(), shown.at(-100, 0)).frame();
		assertTrue(shown.map.getCenter().lon() > before.lon(), "the map followed the pointer to the west: east is shown");
		assertEquals(before.lat(), shown.map.getCenter().lat(), 1e-6);
		assertTrue(shown.events.stream().anyMatch(e -> e.startsWith("view")), "a drag moves the view");
		assertTrue(shown.map.isFocused(), "the drag focuses the map");
		shown.events.clear();
		shown.ui.click(shown.at(40, 40)).frame();
		assertEquals(List.of("click"), shown.events);
	}

	@Test
	void aClickOnAMarkerGivesTheMarker() {
		final Shown shown = new Shown();
		shown.map.addMarker(MapMarker.of(GeoPoint.of(48.8566, 2.3522), "Paris"));
		shown.ui.frame().click(shown.center()).frame();
		assertEquals(List.of("marker Paris"), shown.events);
	}

	@Test
	void theWheelZoomsAroundThePointer() {
		final Shown shown = new Shown();
		final Vector2f point = shown.at(120, 50);
		final GeoPoint under = shown.map.geoAt(new Vector2f(point.x() - shown.map.getOrigin().x(), point.y() - shown.map.getOrigin().y()));
		UserInput.mouse(shown.map, KeyStatus.down, 5, point);
		UserInput.mouse(shown.map, KeyStatus.up, 5, point);
		shown.ui.waitUntil(() -> shown.map.getMapZoom() == 6.0, Duration.ofSeconds(5), "zoom 6");
		final GeoPoint after = shown.map.geoAt(new Vector2f(point.x() - shown.map.getOrigin().x(), point.y() - shown.map.getOrigin().y()));
		assertEquals(under.lat(), after.lat(), 1e-3, "the point under the pointer stays there");
		assertEquals(under.lon(), after.lon(), 1e-3);
		shown.ui.waitUntil(() -> shown.events.contains("view 6.0"), Duration.ofSeconds(5), "the event at the end");
		UserInput.mouse(shown.map, KeyStatus.down, 4, point);
		shown.ui.waitUntil(() -> shown.map.getMapZoom() == 5.0, Duration.ofSeconds(5), "zoom 5");
	}

	@Test
	void theKeysPanAndZoomAndADoubleClickZoomsIn() {
		final Shown shown = new Shown();
		shown.ui.click(shown.at(0, 0)).frame();
		assertTrue(shown.map.isFocused());
		shown.events.clear();
		final GeoPoint before = shown.map.getCenter();
		shown.ui.press("Right").frame();
		assertTrue(shown.map.getCenter().lon() > before.lon(), "the right arrow shows the east");
		shown.ui.press("Up").frame();
		assertTrue(shown.map.getCenter().lat() > before.lat(), "the up arrow shows the north");
		shown.ui.press("=");
		shown.ui.waitUntil(() -> shown.map.getMapZoom() == 6.0, Duration.ofSeconds(5), "= (the + key) zooms in");
		shown.ui.press("-");
		shown.ui.waitUntil(() -> shown.map.getMapZoom() == 5.0, Duration.ofSeconds(5), "- zooms out");
		shown.ui.doubleClick(shown.at(30, -20));
		shown.ui.waitUntil(() -> shown.map.getMapZoom() == 6.0, Duration.ofSeconds(5), "a double click zooms in");
		assertTrue(shown.events.size() >= 4, "each key is an event: " + shown.events);
		shown.ui.checkLayout();
	}
}
