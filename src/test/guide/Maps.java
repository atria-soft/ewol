import java.util.List;

import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.map.GeoPoint;
import org.atriasoft.ewol.widget.map.MapMarker;
import org.atriasoft.ewol.widget.map.MapPolyline;
import org.atriasoft.ewol.widget.map.MapView;
import org.atriasoft.ewol.widget.map.TileSources;

public final class Maps {
	public static void main(final String[] args) {
		Ewol.run(args, app -> app.show(window()));
	}

	static Window window() {
		final Label status = Label.muted("Click the map").id("status");
		final GeoPoint paris = GeoPoint.of(48.8566, 2.3522);
		final GeoPoint lyon = GeoPoint.of(45.7640, 4.8357);
		// the default source is TileSources.debug(): tiles drawn locally, no network. A real backend
		// (TileSources.osm(), cartoLight()...) reaches a tile server: keep its attribution visible
		final MapView map = new MapView().source(TileSources.debug()).view(paris, 5).id("map")
				.onViewChange(view -> status.setText("Center " + view.center() + ", zoom " + view.zoom()))
				.onMapClick(point -> status.setText("Clicked " + point))
				.onMarkerClick(marker -> status.setText("Marker " + marker.label()));
		map.addMarker(MapMarker.of(paris, "Paris"));
		map.addMarker(MapMarker.of(lyon, "Lyon"));
		// a track: the points are joined by a line that follows the map
		map.addPolyline(MapPolyline.of(List.of(paris, GeoPoint.of(47.32, 5.04), lyon)));
		return Window.create("Maps").size(640, 480).content(Column.of(
				map.grow().stretch(),
				status
		).gap(8).padding(10));
	}
}
