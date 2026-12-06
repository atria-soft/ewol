# The bench of the AI pass

Ten small tasks, a hidden acceptance test for each, a script that runs the test on the sources of an agent, and a
correct solution of each task written from the documentation alone. The bench measures how directly an agent that has
never seen ewol, given only `doc/`, writes a correct screen: the number of attempts, the API it invents, the tokens it
reads and writes. It is the instrument of the plan `plans/2026-12-05-ai-efficiency-and-game-themes.md` (phase 1; phase 2
fixes what the bench shows, phase 3 measures again).

```
bench/
  tasks/NN-name.md          the task, in words only (what the agent reads)
  acceptance/NN/            the hidden JUnit 5 test of task NN (never shown to an agent); 10/ holds the broken screens
  provided/10/              the screen given to the agent in task 10
  reference/NN/             a correct solution, written from the documentation only (src/, resources/)
  support/, runner/         the base class of the tests (log watch, finders) and the launcher of JUnit
  run.sh TASK DIR           runs the acceptance of TASK on the work dir DIR
  prompt-template.md        the prompt of a bench agent
  metrics.py                the metrics of an agent, from its transcript
  results/                  the reports (AAAA-MM-JJ-<run>.md)
```

## The tasks

| NN | Task | What it exercises |
|----|------|-------------------|
| 01 | settings form with live validation | Form, TextField, Select, CheckBox, errors under a field, a disabled button |
| 02 | filtered list and detail pane | ListView, a search field, an empty state, a split of two columns |
| 03 | dialogs: confirm delete, prompt for a name, toast | Dialog.confirm / prompt, validators, Toast |
| 04 | game options menu | UI scale, theme switch with a custom theme, Slider, key bindings, a summary line |
| 05 | HUD over a 3D view | percent sizes, Stack, ProgressBar, window shortcuts, a resize |
| 06 | editor shell | MenuBar, toolbar, shortcuts, SplitPane, TreeView and a content |
| 07 | custom widget | a widget drawn with `CompositingGC`, the mouse, a style key of its own |
| 08 | medieval look | the theme API (palette, styles, states, a theme file), no value set widget by widget |
| 09 | English / French at run time | `ETranslate`, `_T{key}`, plurals, ewol's own texts in a dialog |
| 10 | test a given screen | `HeadlessUi` from the other side: the agent writes the test (must catch 3 broken screens) |

## The convention of the entry point

- Task NN is the class `bench.TaskNN`, file `DIR/src/bench/TaskNN.java`, with `public static Window window()`: it builds
  and returns the window, it shows nothing (the test does, with `HeadlessUi`) and it starts no application. Task 07 also
  asks for `bench.Lamp`, task 10 for the test class `bench.Task10Test`.
- Resources (translations, theme files) go in `DIR/resources/`, which is on the classpath of the test
  (`Uri.setApplication(Task09.class, "bench/")` then `resources/bench/translate/bench/EN.json`).
- The widgets the test looks for carry an id (`.id("username")`), the others are found by their text.
- The test also fails on a logged ERROR, on a WARN of the theme (an unknown style key, a wrong value) and on any logged
  exception, and each screen is laid out with `checkLayout()` (nothing cut off).

## `run.sh`

```
bench/run.sh TASK DIR      TASK 1..10, DIR the work dir (src/, resources/); exit code 0 on PASS
BENCH_XMX=1g  BENCH_TIMEOUT=240   the heap of the JVM (always capped) and its time limit in seconds
```

It prints the compile errors (`File.java:line: message`, then the symbol, at most 30 lines), the failed assertions with
the first frame of the agent's code, `tests passed/failed: n passed, m failed, of t`, and `PASS (n s)` or `FAIL (n s)`.
Everything it builds is in `DIR/.bench-build`. It is offline and runs one JVM at a time. The classpath is computed once
by `mvn -o dependency:build-classpath` and cached in `bench/.cp` (not committed; delete it after a change of dependency).
It uses the installed `ewol` jar (`~/.m2/repository/org/atriasoft/ewol/0.1.0/ewol-0.1.0.jar`) and says so when the
sources of ewol are newer: after a change of ewol, `mvn -o -q install -DskipTests` in `ewol/` before a run. Task 10 runs
the agent's test three more times, each with a broken `Signup` first on the classpath, and says only `caught` or
`NOT caught`.

Time per task, reference solutions, on this machine (javac included): 01 to 09 about 3 s each (04 about 4 s), 10 about 9 s.
A stub that builds an empty window fails every task, and a test of task 10 that asserts nothing fails it.

## Running a bench agent

1. A work dir per agent outside the repository (`/tmp/bench/<run>/NN`, tmpfs: small, clean up after), empty.
2. The prompt is `prompt-template.md` with `{TASK_FILE}` (`bench/tasks/NN-name.md`), `{TASK_NUMBER}` and `{WORK_DIR}`
   filled in. An agent per task, `sonnet` + `medium` (the model that will be used on this toolkit; the model and the
   effort of a run are part of its report), no worktree needed, never more than 3 agents at once.
3. The agent may read `doc/` only. If it reads `src/` of ewol, the run is marked "read the sources" in the report (the
   transcript shows it: `metrics.py` counts the reads outside `doc/`).
4. After the run, `run.sh NN WORK_DIR` once more by the orchestrator gives the verdict (the agent's own PASS is not taken
   on trust), and the metrics are taken from the transcript.

## Metrics

`bench/metrics.py TRANSCRIPT.jsonl [WORK_DIR]` reads the transcript of an agent
(`~/.claude/projects/<project>/<session>/subagents/agent-<id>.jsonl`) and prints:

| Metric | How to read it |
|--------|----------------|
| runs of `run.sh` until the first PASS | the main score: 1 or 2 is good; more means the documentation led the agent wrong |
| distinct compile errors | each one is an invented or misused API: `cannot find symbol` + the symbol is the name the agent expected |
| invented API | the names of the guessed calls, from the agent's answer (point 2 of the prompt) and from the compile errors; gather them over all tasks: a name guessed by several agents is a name the API should have |
| runtime failures | failed assertions of runs that compile: read them in the transcript (a wrong behaviour the documentation did not warn about is a pitfall to document or to remove) |
| doc tokens read | the size of the doc pages read (estimate, 4 characters a token); with the run count, tells if the documentation is both big and unhelpful |
| tokens of the final code | the code the agent had to write (smaller is better for the same behaviour) |
| tool calls, context read | the cost of the run: the tokens the model re-read over all its calls (`context read`, what a run is billed), and its largest context |
| source reads | reads outside `doc/` (a run that reads the sources is not a measure of the documentation) |

`~/.claude/tools/subagent-usage.py` prints the statistics of **all** the subagents of all the sessions (median, p90,
max of calls and context); use it to compare a run with the usual agent, not to measure one agent.

### The report

`bench/results/AAAA-MM-JJ-<run>.md`: the model and effort, the date, the commit of ewol, then **one table per task**
(row = metric above, one column per run if repeated), then **the invented names gathered** (name, tasks, number of
agents, what it should be), then the doc gaps seen, then the totals. The same report is made again after each phase of
the plan, and the tables are compared.

## Doc gaps found while writing the references

The solutions of `reference/NN` were written from `doc/` only (GUIDE, REFERENCE, THEMES, THEME_KEYS, I18N). Where the
documentation was not enough and the sources (or a first failure) taught more, it is listed here: these are findings for
phase 2.

1. **Hover in a custom widget (task 07).** GUIDE section 16 shows a click only. Nothing says that the cursor over a widget
   arrives as `inputId() == 0` with `KeyStatus.move` and `enter`, that `KeyStatus.leave` comes when it goes, and that
   `getStyleState(boolean)` must add `StyleState.HOVER` itself. Read in `Button.java` and `InputManager`.
2. **A custom widget does not take the style of its own name (task 07).** `Lamp` with a style `Lamp` defined by
   `ThemeManager.defineStyle` gave the fallback color: an application class takes the style of its ewol superclass only
   (THEMES.md "Which style a widget takes" says it, but "A custom widget" does not point to it, and the symptom is a
   silent gray). The widget must call `setStyleName("Lamp")`. Either the section should show the line, or the API should
   take the style of the class name when the theme has it.
3. **The effective font size of a label has no getter (task 08).** `Label.getFontSize()` is the size set on the widget
   (0 under a theme), while `getTextColor()` and the `Box` getters give the effective value. `getStyle().number("font-size",
   StyleState.NORMAL, 0)` works but the `Style` read API is documented only in "A custom widget".
4. **A button has no text getter (task 09).** `Button.label(String)` sets, nothing reads (REFERENCE lists no `getText`),
   so a test finds a button by `ui.button(text)` only; a screen that wants to restate its texts keeps the button.
5. **Changing the language of a live screen has no recipe (task 09).** I18N.md says a `_T{key}` is translated "when the
   label gets its value" and that text built earlier is "not redone", but not how to refresh a screen after
   `ETranslate.setLanguage`: the reference sets every text again from `ETranslate.tr`. There is no language-change event
   (`ThemeManager.onChange` exists for themes; `ETranslate.getRevision()` exists and is not documented).
6. **`HeadlessUi` resets the pointer after a click (task 07).** After `click`, the context is reset
   (`resetIOEvent`): the widget under the pointer never gets the `leave` when the test then hovers elsewhere. The GUIDE
   does not say it; a widget that tracks the hover must also reset it on `abort`, or the test must hover another widget
   before the click.
7. **The text of a toast cannot be read by a test (task 03).** GUIDE says `hasActiveToasts()`; the text is in
   `DefaultNotificationManager.activeToasts` (no accessor, no widget `Label` in the tree): the acceptance reads it by
   reflection. `HeadlessUi` should give `toasts()`.
8. **A toast covers what is under it (task 03).** Clicking a dialog's Cancel while a toast is up was refused by
   `click` ("under another widget"): the test presses escape. Worth a line in the guide on dialogs and toasts.
9. **Guessed names that do not exist, found by the compiler** (the same kind of guess an agent will make): the one-argument
   `Button.danger("x")` (REFERENCE has `danger(String, Runnable)` only; the variants are `variant(ButtonVariant.DANGER)`),
   `margin(int)` on `Label` and `Column` (`padding` on a container, a `Box` around a label), `Theme.LIGHT.color(..)` (`Theme.LIGHT`
   is the name `"light"`, the theme is `ThemeManager.get()`), `Button.setText`, `ui.findAll(Class, predicate)` (`find(Class,
   predicate)` or `findAll(Class)` then a filter).
10. **A layout at a large UI scale (task 04).** At 150% the window of 560 x 520 cut the column (`checkLayout` fails with the
    widget named): the doc says sizes scale, not that the window must be given room too. Not a defect, but the message of
    `checkLayout` does not say "the window is too small at this scale".

Entries 3, 4 and 9 are API shape; 1, 2, 5, 6, 7 are missing documentation or missing test support; 8 and 10 are pitfalls.
