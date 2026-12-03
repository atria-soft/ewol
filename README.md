Atria-soft EWOL
==============

[MPL-2] Mozilla public licence (V 2.0)


Ewol basic GUI


Try it
------

The Showcase is a window to try the widgets of ewol: buttons and themes, a form, dialogs, the file chooser, the
color picker, lists and trees, popovers, tooltips and toasts, with a switch of theme (light, dark) and of language
(English, French) in the top bar. Each page tells what to try and which keys.

    ewol/tools/showcase.sh                                  # from any folder of the project
    ewol/tools/showcase.sh --theme=dark --lang=fr --page=form

It compiles ewol and the sample (offline, no test, nothing installed in `~/.m2`) and starts it with a 512 MB
heap. Options: `--theme=light|dark`, `--lang=en|fr`, `--page=NAME|N`, `--start-dir=PATH` (where the file chooser
opens, the home folder by default), `--no-build`, `--help`. The code is `samples/src/main/sample/atriasoft/ewol/Showcase*.java`.
