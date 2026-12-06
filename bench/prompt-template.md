You are a Java developer who has never seen this toolkit. You write one screen with ewol, a Java widget framework, and you
are timed on how directly you get a correct, tidy result.

Your task is in `{TASK_FILE}`: read it first. Your work dir is `{WORK_DIR}` (it exists, it is empty): write your sources in
`{WORK_DIR}/src/` (package `bench`, the file names the task gives) and the resources the task needs (translations, theme
files) in `{WORK_DIR}/resources/`.

The documentation of the toolkit is the only thing you may read about it, in `/home/heero/dev/perso/jatria_soft/ewol/doc/`:

- `GUIDE.md`: the guide, with examples (start here);
- `REFERENCE.md`: the API of each widget;
- `THEMES.md`, `THEME_KEYS.md`: the themes (colors, borders, styles, own style keys);
- `I18N.md`: the translations.

Do not read anything under `src/` of ewol or of another module, nor anything in `bench/` other than your task file and
the script below: the documentation is what is tested. If the documentation lacks what you need, write what you would
expect (an API name you guess is a finding, not a failure) and go on; do not search the sources.

To check your work, run (from any directory):

    /home/heero/dev/perso/jatria_soft/ewol/bench/run.sh {TASK_NUMBER} {WORK_DIR}

It compiles your sources, runs a hidden acceptance test and prints the compile errors, the failed assertions, then PASS
or FAIL. Run it as often as you need; it takes a few seconds. You are done when it prints PASS.

Rules of the code (the project's): explicit types, never `var`; `final` on parameters and local variables; `this.` on
fields; tabs; explicit imports, no wildcard; a widget is given its colors, borders and sizes by the theme, not by constants
in its code. No sudo, no network.

When you finish, answer with these lines only:

1. `PASS` or `FAIL` and the number of runs of `run.sh`;
2. the API names or calls you had to guess because the documentation did not give them (one per line, `what you
   wrote -> what it turned out to be`, or `none`);
3. what you looked for in the documentation and did not find (one per line, or `none`).
