# The AI tab of the site: how an AI builds an ewol interface fast, and how to set a project up for it

Asked by the user (2026-12-16): is the information of how an AI came to build an interface faster with ewol written
somewhere, and how to make development with ewol as efficient as possible; a section of the site for AI is now needed.
The pieces existed but were scattered (the "first try" goal of `doc/API_CONVENTIONS.md`, the tested guide and the
generated reference, `HeadlessUi` and the text dump of GUIDE 17, the messages that name the fix, "Pitfalls" and "Not
there yet", the `CLAUDE.md` files); nothing gathered them for a user who works with an agent. Decisions by Claude
(2026-12-16), open to the user's change.

**Done (2026-12-16)**: see `log.txt`.

## Decisions

| Subject | Decision |
|---------|----------|
| Place | A fourth tab, `ai.html` "AI", before Examples (Examples stays last). Its side menu: one link per section |
| Source | Hand-written fragments `samples/src/resources/site/ai/NN-name.html`, the same contract as the Concepts tab (one `<section class="concept" id>` starting with `<h2>`, `concepts.css` for the diagram). `SiteWriter.Page` names the folder of a page made of fragments; `SiteConcepts.load(java, folder)` serves both tabs |
| Links to the docs | `{{REF}}` is rendered inside a fragment: the links to `doc/*.md` and the `CLAUDE.md` point to the version the site shows (the tag at a release) |
| Copy | `data-copy` on a `<pre class="code">` (Java with `data-java`, or plain text) gives it a Copy button (`site.js`): the test template, the capture command, the `CLAUDE.md` snippet |
| Sections | Why an AI gets ewol right (the habits it brings and what ewol does with them, the 20-line window, four real messages that name the fix, the "a pitfall is a defect of the API" rule); the loop (diagram: write, test with no screen, read the layout as text, look once; a `HeadlessUi` test template; the capture command); what to give the agent to read (GUIDE, REFERENCE, THEMES, I18N at the tag, and why it can trust each); a `CLAUDE.md`/`AGENTS.md` snippet for an application and what the project needs; the tools that tell what is wrong (`HeadlessUi`, the dump, `LayoutDump`, `-ea`/`-Dewol.debug`, F12 inspector, `FrameCapture`, the log); working on ewol itself (its tests that keep the docs right, its tools, its rules) |
| No repetition | The testing details stay in the Concepts fragment `10-testing.html`; the AI tab links to it |
| Checked by running | The test template compiles and passes as written ("17 widgets, 0 problems"); the capture command (`xvfb-run`, `xdotool search --sync --onlyvisible --pid`, `import -window`) captures the Showcase window alone; `import -window root` on a screen smaller than the window cut it, hence a larger screen |
| Upkeep | `ewol/CLAUDE.md`: a change of what an AI relies on to write and check a window (`HeadlessUi`, the dump and its flags, a message that names the fix, the debug checks, the inspector, the docs and their tests) updates its fragment of `site/ai/`. GUIDE 17 points to the tab |
