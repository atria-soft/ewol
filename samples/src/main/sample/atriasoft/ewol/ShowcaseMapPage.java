package sample.atriasoft.ewol;

import java.util.ArrayList;
import java.util.List;

import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.map.GeoPoint;
import org.atriasoft.ewol.widget.map.MapMarker;
import org.atriasoft.ewol.widget.map.MapPolyline;
import org.atriasoft.ewol.widget.map.MapView;
import org.atriasoft.ewol.widget.map.TileSource;
import org.atriasoft.ewol.widget.map.TileSources;

/** Map: a slippy map of tiles, with markers and a track. It opens on the debug source, which draws its tiles locally. */
final class ShowcaseMapPage extends ShowcasePage {
	private static final float MAP_HEIGHT = 380.0f;
	private static final GeoPoint PARIS = GeoPoint.of(48.8566, 2.3522);
	private static final GeoPoint LYON = GeoPoint.of(45.7640, 4.8357);
	private static final GeoPoint MARSEILLE = GeoPoint.of(43.2965, 5.3698);
	private static final GeoPoint LONDON = GeoPoint.of(51.5074, -0.1278);
	private static final GeoPoint NEW_YORK = GeoPoint.of(40.7128, -74.0060);

	@Override
	void fill(final List<Widget> sections) {
		sections.add(mapSection());
	}

	/** The debug source first: the page never reaches a tile server until the user picks a real backend. */
	private static List<TileSource> sources() {
		final List<TileSource> list = new ArrayList<>();
		final TileSource debug = TileSources.debug();
		list.add(debug);
		for (final TileSource source : TileSources.all()) {
			if (!source.getId().equals(debug.getId())) {
				list.add(source);
			}
		}
		return list;
	}

	private static Widget mapSection() {
		final Label view = Label.muted("").id("view");
		final Label clicked = Label.muted(tr("showcase.map.clicked.none")).id("clicked");
		final MapView map = new MapView().source(TileSources.debug()).id("map");
		map.stretch().height(MAP_HEIGHT);
		final Runnable showView = () -> view.setText(
				tr("showcase.map.view", String.format("%.4f", map.getCenter().lat()), String.format("%.4f", map.getCenter().lon()),
						String.format("%.2f", map.getMapZoom())));
		map.onViewChange(viewport -> showView.run());
		map.onMapClick(point -> clicked.setText(tr("showcase.map.clicked", String.format("%.4f", point.lat()), String.format("%.4f", point.lon()))));
		map.onMarkerClick(marker -> clicked.setText(tr("showcase.map.marker", marker.label())));
		map.addMarker(MapMarker.of(PARIS, "Paris"));
		map.addMarker(MapMarker.of(LYON, "Lyon"));
		map.addMarker(MapMarker.of(MARSEILLE, "Marseille"));
		map.addPolyline(MapPolyline.of(List.of(PARIS, GeoPoint.of(47.32, 5.04), LYON, GeoPoint.of(44.93, 4.89), MARSEILLE)));
		map.view(PARIS, 5);
		showView.run();
		final Select<TileSource> backend = Select.create(sources()).itemText(TileSource::getName).selectedIndex(0).id("backend")
				.onChange(source -> map.setSource(source));
		final Row jumps = Row.of(jump(map, showView, "Paris", PARIS, 11), jump(map, showView, "Lyon", LYON, 11),
				jump(map, showView, "Marseille", MARSEILLE, 11), jump(map, showView, "London", LONDON, 10),
				jump(map, showView, "New York", NEW_YORK, 10), jump(map, showView, tr("showcase.map.france"), GeoPoint.of(46.6, 2.5), 5))
				.gap(8);
		return section(tr("showcase.map.title"),
				row(Label.muted(tr("showcase.map.backend")), backend),
				Label.muted(tr("showcase.map.network")),
				jumps,
				map,
				view,
				clicked);
	}

	private static Button jump(final MapView map, final Runnable showView, final String name, final GeoPoint point, final double zoom) {
		return Button.create(name).onClick(() -> {
			map.setView(point, zoom);
			showView.run();
		});
	}
}
