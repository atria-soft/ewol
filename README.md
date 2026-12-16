Atria-soft EWOL
==============

[MPL-2] Mozilla public licence (V 2.0)

A widget toolkit for Java desktop applications, drawn with OpenGL: layouts, forms, lists and trees, dialogs, menus,
themes (light, dark), translations, and a driver to test an interface without a screen.

```java
public static void main(final String[] args) {
	Ewol.run(args, app -> app.show(Window.create("Hello").size(400, 200).content(
			Column.of(Label.create("Hello, world!"), Button.primary("Quit", () -> Ewol.getContext().exit(0)))
					.gap(8).padding(12))));
}
```

- **[doc/GUIDE.md](doc/GUIDE.md)**: from an empty project to a tested application (JDK 25+, the Maven dependency, every
  widget). Each example is compiled and run by the tests.
- [doc/REFERENCE.md](doc/REFERENCE.md): the API of each widget, generated from the code.
- [doc/THEMES.md](doc/THEMES.md), [doc/I18N.md](doc/I18N.md): the theme and the translations, in detail.
- For who modifies ewol: [CLAUDE.md](CLAUDE.md), [doc/ARCHITECTURE.md](doc/ARCHITECTURE.md),
  [doc/PITFALLS.md](doc/PITFALLS.md), [doc/API_CONVENTIONS.md](doc/API_CONVENTIONS.md).

Try it
------

The Showcase is a window to try the widgets: buttons and themes, a form, dialogs, the file chooser, the color picker,
lists and trees, popovers, tooltips and toasts, with a switch of theme and of language in the top bar.

    ewol/tools/showcase.sh                                  # from any folder of the project
    ewol/tools/showcase.sh --theme=dark --lang=fr --page=form

It compiles ewol and the sample (offline, no test, nothing installed in `~/.m2`) and starts it with a 512 MB heap.
Options: `--theme=light|dark`, `--lang=en|fr`, `--page=NAME|N`, `--start-dir=PATH`, `--no-build`, `--help`. The code
is `samples/src/main/sample/atriasoft/ewol/Showcase*.java`.

The site
--------

The showcase site, <https://atria-soft.github.io/ewol/>, has four tabs: Components (every component of the gallery, as a picture, a GIF
when it moves, in the light and dark themes, with the code that builds it), Concepts (how ewol works, with diagrams), AI
(building an interface with an AI: why it gets ewol right, the loop that checks a window with no screen, what to put in
a project for its agent) and Examples (the examples of the guide). It is made by the code, published at each release,
and lives on the branch `gh-pages`:

    ewol/tools/site-capture.sh        # the pictures and the pages, in ewol/target/site (a virtual X server, no window on your screen)
    ewol/tools/site-serve.sh          # serves them on http://127.0.0.1:8000/
    ewol/tools/site-publish.sh        # the same, committed on gh-pages; --push sends it

Needs `Xvfb`, `xdotool`, libSDL3 and `ffmpeg` (without it, no GIF). Options: `--only=ID[,ID]`, `--theme=light|dark`,
`--no-gif`, `--page-only` (the text alone, from the pictures already made), `--out=DIR`.
