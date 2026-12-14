# More components (2026-12-14)

After `2026-12-06-new-components.md` (C1-C7, U1-U18, G, T1, T2, blur: all done) and the showcase site
(`2026-12-09-showcase-site.md`: done, not yet published). The user asked (2026-12-14) to go on with components until
told to stop, and asked first for a map of tiles in the way of OpenStreetMap, "for fun", with the choice of the
backend the tiles come from.

## Rules for each lot

The rules of `2026-12-06-new-components.md` ("Rules for each component") hold: built on what is there, styled by the
theme only (keys in `ThemeKeys`, light/dark stock themes, the medieval pack when it shows), fluent API, `onX` on the
user's action only, a tab stop when it takes input, `HeadlessUi` tests, a guide example, REFERENCE and THEMES
regenerated, a Showcase page or section and a gallery entry (with a scenario when movement is the point).

How the lots run (2026-12-14):
- One lot at a time: one Java build or test suite at a time on the machine (global rule), so no two lots in parallel.
- Each lot on its own branch `mN` in the worktree `jatria_soft/.worktrees/ewol-mN`, made from `develop`.
- A fresh agent builds it; a second agent reviews the diff (fresh eyes); the first one fixes; then the branch is
  rebased on `develop`, merged fast-forward, pushed.
- Heavy or specialised widgets go in a package of their own that nothing else in ewol imports (as `widget.chart`,
  `widget.media`, `widget.code`), waiting for the module split to be discussed.

## Lots, in order

| Lot | Widgets | Why |
|-----|---------|-----|
| M1 | `MapView` (slippy map of tiles, package `widget.map`), the backends of tiles | Asked by the user (2026-12-14) |
| M2 | `CommandPalette` (Ctrl+K, fuzzy search of commands), `Console` (game console: log, input, history, completion) | Tools and games |
| M3 | `PropertyGrid` (an inspector: typed rows by section) | The editors (eMapFactory, ege labs) |
| M4 | `TabView` left placement, icon tabs, closable tabs (left by C1); `Table` cell editing (left by C6) | Leftovers |
| M5 | `TagsInput` (free tags as chips), `Timeline` (events on a line), `Tour` (onboarding steps pointing at widgets) | Common in applications |

Not planned: the gamepad of `RadialMenu` (C7) needs gale to read gamepads first; the QR code waits for the module
decision (zxing).

## M1 — MapView

Decisions (2026-12-14, by Claude, open to the user's change):

| Question | Decision |
|---|---|
| Package | `org.atriasoft.ewol.widget.map`; nothing else in ewol imports it |
| Projection | Web Mercator (EPSG:3857), the XYZ scheme of OSM (`z/x/y`, y down), tiles of 256 px (a source may say 512), zoom 0 to the source's max; fractional zoom while animating, tiles scaled. Changed at the build (2026-12-14): no horizontal wrap of the world, the center is clamped to it (simpler; a wrap can come later); the zoom accessors are `getMapZoom`/`setMapZoom`, because `Widget` already owns `getZoom`/`setZoom` (the widget zoom); the default source is `debug()`, so a map nobody configured never reaches the network |
| Backends | A `TileSource` value: id, name, URL template (`{z}` `{x}` `{y}` `{s}` subdomain, `{r}` retina suffix), subdomains, min/max zoom, tile size, attribution text (mandatory, shown on the map). Built in (`TileSources`): OpenStreetMap standard, OSM Humanitarian, OpenTopoMap, CARTO light (Positron) and dark (Dark Matter), Esri World Imagery (satellite); offline: `debug()` (procedural: grid, the `z/x/y` written, colours from the theme: tests, gallery, site) and `folder(Path)` (`z/x/y.png` on disk). Custom: `TileSource.xyz(...)` |
| Theme | Optionally `TileSources.followTheme(light, dark)`: the dark source when the theme is dark; a theme key `tile-tint` (colour multiplied over the tiles, none by default; parchment in the medieval pack) |
| Network | `java.net.http.HttpClient` off the UI thread, at most 2 requests at once per host (OSM tile policy), a `User-Agent` configurable, default `ewol-mapview/<ewol version>`, no personal data; only the tiles in view plus one ring; a tile that leaves the view is cancelled; 404 = empty tile; an error = tile drawn as failed, retried with backoff; `offline(true)` reads the caches only |
| Cache | Memory LRU of decoded tiles (count bounded), disk cache under `$XDG_CACHE_HOME/ewol/tiles/<source id>/z/x/y.png` (`~/.cache` by default, settable, off with `diskCache(null)`), kept 7 days (or the server's `max-age` when it gives one) |
| Drawing | Tiles as textures through ewol's image path; while a tile loads, its parent scaled (or its children when zooming out); no blank flash |
| Interaction | Drag pans (inertia when animations are on), wheel zooms around the pointer, double-click zooms in, arrows pan, `+`/`-` zoom, keys only when focused (one tab stop); zoom buttons and a metric scale bar on the map; the attribution always shown, bottom right |
| Layers | Markers (a point, an icon or a dot, a label, a click event) and polylines (a list of points, a colour, a width), drawn over the tiles |
| Events | `onViewChange(center, zoom)` and `onMapClick(GeoPoint)` on the user's action only; `onMarkerClick(marker)` |
| Showcase | Page `map`: a select of every backend, a few places, markers and a track; gallery entry on the `debug()` source (no network for the site and the tests) with a scenario (drag, zoom) |
| Tests | Mercator maths and tile ranges; the loader against a local `HttpServer` (the User-Agent sent, 2 at once at most, 404, a cache hit asks nothing, offline); LRU; drag and wheel through `HeadlessUi`; the attribution is drawn. No test reaches the internet |
