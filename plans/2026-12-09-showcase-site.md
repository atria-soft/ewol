# The showcase site of ewol (GitHub Pages)

A static web page that shows what ewol can do: every component of the gallery as a picture (a GIF when it moves),
with its description and the code that builds it. A tool regenerates the pictures and the page at each release.

The Showcase gallery page (lot G, `ShowcaseGalleryPage`) stays: it is the source of the site. One list of entries
(`Gallery.entries()`), one text per entry (`showcase.gallery.<id>.title/.desc`), one code snippet (`GallerySource`).

## Decisions (2026-12-09)

| Question | Decision |
|---|---|
| Scope | ewol only (the site of `atria-soft/ewol`); the other modules may reuse the tool later |
| Publication | branch `gh-pages` of the ewol repository, never the pictures in `main`/`develop` |
| Variants | the 3 themes (light, dark, medieval), English only; a theme switch on the page |
| GIF | only the entries that declare a scenario; the others have a still picture |

## Lots

### S1 — Still pictures and the page

- `SiteCapture` (samples, `sample.atriasoft.ewol.site`): one JVM, a real OpenGL window, for each entry x theme
  builds the widget alone on the theme background in a canvas of fixed size (default 560x320 logical pixels, an entry
  may ask another), waits a few frames, takes the frame with gale's `FrameCapture`, trims it to the content (what
  differs from the background color, plus a margin: popups and menus are kept) and writes
  `img/<id>-<theme>.png`. The theme is switched in the same JVM (`ThemeManager.set`, `ThemeManager.load` for the
  medieval pack). The date of the date widgets is fixed (their "today" hook), so two runs give the same pictures.
- `SiteWriter`: writes `index.html`, `style.css`, `site.js` and `site.json` (the entries, families, texts, code,
  pictures) from the captures. Self-contained: no CDN, no framework. The page: a short presentation of ewol, a
  sidebar of the families, a search field, a theme switch (light/dark/medieval: the page and the pictures change
  together, the choice is kept in `localStorage`), one card per entry (title, description, picture, the code folded
  under the picture, colored with ewol's own highlighter when it gives its tokens), the version (`version.txt`) and
  the date of generation in the footer.
- `tools/site-capture.sh [--no-build] [--only=ID[,ID]] [--theme=T[,T]] [--out=DIR]`: compiles like
  `showcase.sh`, runs `SiteCapture` in its own Xvfb with Mesa llvmpipe like `author-render.sh` (the same picture on
  every machine), JVM capped at 1 GB, killed after a timeout; default output `target/site/`.
- `tools/site-publish.sh [--push]`: runs `site-capture.sh`, copies `target/site/` into a worktree of the branch
  `gh-pages` (`target/gh-pages`, the branch created orphan the first time, with `.nojekyll`), commits
  `[DOC] Showcase site for ewol <version>`; pushes only with `--push`.

### S2 — GIF of the dynamic entries

- `GalleryEntry` gets an optional scenario: a few steps written against a `GalleryDriver` interface (hover, click,
  type, press, wait, find a widget by type or id). Two drivers: one on `HeadlessUi` (the tests), one on the real
  window of `SiteCapture` (events sent through the context as `HeadlessUi` does, frames captured at 15 per second
  while the scenario runs). The scenario runs on its own thread; events and captures go through the UI thread.
- The frames of a scenario are trimmed to one box (the union of their contents), then turned into
  `img/<id>-<theme>.gif` by `ffmpeg` (palettegen/paletteuse, looped); the still PNG stays as the poster and the
  fallback. Without `ffmpeg` the tool says so and keeps the stills.
- Scenarios for the entries where movement is the point: menus and the context menu, select/combo drop-down,
  tooltip, dialog, toast, radial menu, typing in a text field, progress/spinner, tabs or accordion, drag of a
  slider. About ten; more later.
- `GalleryTest` runs every scenario through the headless driver: a scenario that cannot find its widget fails.

## Docs

`README.md` (link to the site, how to regenerate it), `ewol/CLAUDE.md` (the two tools), `doc/GUIDE.md` next to the
gallery paragraph (how to give an entry a scenario).
