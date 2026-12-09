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

Every component of the gallery, as a picture (a GIF when it moves) in the three themes, with the code that builds it:
<https://atria-soft.github.io/ewol/>. It is made by the code, at each release, and lives on the branch `gh-pages`:

    ewol/tools/site-capture.sh        # the pictures and the page, in ewol/target/site (a virtual X server, no window on your screen)
    ewol/tools/site-publish.sh        # the same, committed on gh-pages; --push sends it

Needs `Xvfb` and `ffmpeg` (without it, no GIF). Options: `--only=ID[,ID]`, `--theme=light|dark|medieval`, `--no-gif`, `--out=DIR`.
