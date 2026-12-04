/*
 * MigratePieces: context-aware source migration for the ewol "new pieces" API change (lot 6).
 *
 * ============================================================================================
 * README
 * ============================================================================================
 *
 * What it does
 * ------------
 * It rewrites Java sources written against the OLD ewol API (before lot 6, commit e645574) to the new one:
 * Select and RadioGroup are generic (Select<T>, RadioGroup<T>: the value is the item, or the value of the radio
 * checked), EwolContext.show(Window) replaces setWindows, Ewol.run takes the arguments first, and the frame tick of
 * the ObjectManager (periodicCall, timeCall) is gone (widget.every, Ewol.every, Ewol.runLater; see doc/API_CONVENTIONS.md, "New pieces: the precise rules").
 * Like tools/migrate-overlays, it does not use regular expressions on the source: the sources are parsed AND
 * ATTRIBUTED with the JDK compiler API against the old ewol classes, so every decision uses real symbols (an
 * application's own addItem or getSelected is never touched). The edits are textual replacements computed from
 * the tree positions: the formatting of the rest of the file is kept.
 *
 * Usage
 * -----
 *   migrate-pieces.sh --src DIR [--src DIR...] [--sourcepath DIR...] --classpath FILE
 *                     --report FILE [--exclude SUFFIX...] [--dry-run] [--base DIR] [--batch N]
 *
 *   --src DIR              source root to REWRITE (repeatable). They are also on the source path.
 *   --sourcepath DIR       source root read only (repeatable).
 *   --classpath FILE       file holding a classpath (':' separated) of the OLD API: ewol classes before lot 6
 *                          (commit e645574) and every dependency (and, for an application that extends ege
 *                          widgets, the ege classes built against that ewol).
 *   --report FILE          markdown report to write.
 *   --exclude SUFFIX       a path suffix (repeatable): the file is read for symbols, never rewritten.
 *   --dry-run              compute and report, write nothing.
 *   --base DIR             report paths relative to DIR (default: the current directory).
 *   --batch N              number of files attributed per javac task (default 50, keeps memory low).
 *
 * The blocks between "// BEGIN fluent overrides" and "// END fluent overrides" are never touched: a repository that
 * keeps generated blocks runs tools/gen-fluent.py afterwards (a public subclass of Select gets its overrides with
 * String).
 * Run it with `java -Xmx512m` (the wrapper does) and prefix it with `lourd -c`.
 *
 * The report lists every site as REWRITTEN (old and new code), UNDECIDED (the code is left as it is: fix it by
 * hand, the suggestion names the replacement) or NOTE (behaviour change to check by hand).
 *
 * Rewrites
 * --------
 * 1. EwolContext.setWindows(w) -> show(w). UNDECIDED for setWindows(null): show(null) throws (no window is
 *    shown without one).
 * 2. Select and RadioGroup held strings: each use of the type gets <String> (a declaration, a field, a parameter, a
 *    return type, extends, a type argument, a cast, new Select() -> new Select<String>()); instanceof gets <?>. The
 *    factories without argument get the type: Select.create() -> Select.<String>create(), RadioGroup.vertical() /
 *    horizontal() -> RadioGroup.<String>vertical() / horizontal() (a chain after them would otherwise hold Objects).
 *    Select.create("a", "b") infers String from its items and stays.
 * 3. Select: addItem(s) / item(s) -> add(s), removeItem(i) -> removeAt(i), clearItems() -> clear(),
 *    getSelectedValue() -> getValue(), setSelectedValue(s) -> setValue(s), selectedValue(s) -> value(s) (calls and
 *    method references).
 * 4. RadioGroup: addRadio(String) -> add(String) (the value of the radio is its text, as the old CHANGE gave it);
 *    getSelected() -> getSelectedRadio(). UNDECIDED: addRadio(RadioButton) and addRadioWidget(widget) (a radio is
 *    made by the group with a value: add(value, widget)).
 * 5. Ewol.run(application, args) -> Ewol.run(args, application) (one entry point: the arguments first, then the
 *    application, which can be a lambda). UNDECIDED when the application is an anonymous class (braces).
 * 6. NOTE: Select.addItem / item / setItems / items with an argument that is not a string literal: a null (an item,
 *    or the list of setItems) was ignored, it throws now.
 * 7. UNDECIDED: a use of Select.CHANGE or RadioGroup.CHANGE (they carry an Object now: onChange(Consumer<? super T>)
 *    gives it typed); ObjectManager.periodicCall / timeCall / timeCallHave / timeCallResume (gone: widget.every(period,
 *    action) for a widget that refreshes itself, Ewol.every(period, action) + unsubscribe() for the application;
 *    the old tick ran every 100 ms on gale's periodic thread);
 *    an override, in a subclass of Select or RadioGroup, of a method that is gone (addItem, getSelectedValue,
 *    addRadio, getSelected...).
 *
 * Known limits
 * ------------
 * - A Select or RadioGroup that held something else than strings through a raw use (none could: the old API took
 *   strings only) is not a case; a subclass that overrides setItems(List<String>) gets a name clash with
 *   setItems(List<? extends T>): the compiler names it, change the parameter to List<? extends String>.
 * - An override of a method that is gone is left with its calls (UNDECIDED): once its @Override is removed it is
 *   a method of the subclass, and the calls keep calling it.
 * - EwolApplication keeps compiling (the callbacks other than onCreate became empty defaults): its empty overrides
 *   are not removed.
 * ============================================================================================
 */

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.InstanceOfTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.Tree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

public final class MigratePieces {

	// ===========================================================================================
	// The old classes
	// ===========================================================================================

	private static final String EWOL = "org.atriasoft.ewol.";
	private static final String SELECT = EWOL + "widget.Select";
	private static final String RADIO_GROUP = EWOL + "widget.RadioGroup";
	private static final String CONTEXT = EWOL + "context.EwolContext";
	private static final String OBJECT_MANAGER = EWOL + "object.ObjectManager";
	private static final String EWOL_CLASS = EWOL + "Ewol";
	private static final String APPLICATION = EWOL + "context.EwolApplication";
	private static final String RADIO_BUTTON = EWOL + "widget.RadioButton";

	/** Plain renames: "Class.method/arity" of the OLD declaring class -> new name. */
	private static final Map<String, String> RENAMES = new LinkedHashMap<>();
	/** Methods that are gone, overridden in a subclass: "Class.method" -> what to do. */
	private static final Map<String, String> GONE_OVERRIDES = new LinkedHashMap<>();
	/** The factories without argument that get the type: "Class.method". */
	private static final List<String> FACTORIES = List.of("Select.create", "RadioGroup.vertical", "RadioGroup.horizontal");
	private static final String PERIODIC = "the frame tick of the ObjectManager is gone: widget.every(Duration.ofMillis(100), "
			+ "action) if the action refreshes this widget (the widget holds the timer, it runs only while the widget is in "
			+ "the displayed window and stops with destroy(): nothing to unsubscribe), Ewol.every(Duration.ofMillis(100), "
			+ "action) + unsubscribe() for a timer of the application (the Subscription it returns, kept where the "
			+ "Connection was, unsubscribed where it was closed: the timer holds its action, so what the action captures, "
			+ "until then). Both run on the UI thread, with the old period (Duration.ZERO: every frame)";
	/** Select.addItem / item / setItems / items: a null was ignored, it throws now. */
	private static final List<String> NULL_IGNORED = List.of("addItem", "item", "setItems", "items");
	private static final String NULL_NOW_THROWS = "a null item (or, for setItems, a null list) was ignored here and the "
			+ "item skipped; it throws an IllegalArgumentException now (an item is never null: null is the value of no "
			+ "selection), so check that this argument cannot be null";

	static {
		RENAMES.put("EwolContext.setWindows/1", "show");
		RENAMES.put("Select.addItem/1", "add");
		RENAMES.put("Select.item/1", "add");
		RENAMES.put("Select.removeItem/1", "removeAt");
		RENAMES.put("Select.clearItems/0", "clear");
		RENAMES.put("Select.getSelectedValue/0", "getValue");
		RENAMES.put("Select.setSelectedValue/1", "setValue");
		RENAMES.put("Select.selectedValue/1", "value");
		RENAMES.put("RadioGroup.getSelected/0", "getSelectedRadio");
		GONE_OVERRIDES.put("Select.addItem", "add(T) (fluent)");
		GONE_OVERRIDES.put("Select.item", "add(T)");
		GONE_OVERRIDES.put("Select.removeItem", "removeAt(int)");
		GONE_OVERRIDES.put("Select.clearItems", "clear()");
		GONE_OVERRIDES.put("Select.getSelectedValue", "getValue()");
		GONE_OVERRIDES.put("Select.setSelectedValue", "setValue(T)");
		GONE_OVERRIDES.put("Select.selectedValue", "value(T)");
		GONE_OVERRIDES.put("RadioGroup.addRadio", "add(value), add(value, text), add(value, widget)");
		GONE_OVERRIDES.put("RadioGroup.addRadioWidget", "add(value, widget)");
		GONE_OVERRIDES.put("RadioGroup.getSelected", "getSelectedRadio()");
		GONE_OVERRIDES.put("EwolContext.setWindows", "show(Window)");
	}

	// ===========================================================================================
	// Small data classes
	// ===========================================================================================

	private static final class Options {
		final List<Path> src = new ArrayList<>();
		final List<Path> sourcepath = new ArrayList<>();
		Path classpathFile = null;
		Path report = null;
		Path base = Paths.get("").toAbsolutePath();
		final List<String> exclude = new ArrayList<>();
		boolean dryRun = false;
		int batch = 50;
	}

	private enum SiteKind {
		REWRITTEN, UNDECIDED, NOTE
	}

	private static final class Site {
		final SiteKind kind;
		final String path;
		final int line;
		final String old;
		final String reason;
		final String suggestion;

		Site(final SiteKind kind, final String path, final int line, final String old, final String reason, final String suggestion) {
			this.kind = kind;
			this.path = path;
			this.line = line;
			this.old = old;
			this.reason = reason;
			this.suggestion = suggestion;
		}
	}

	/** A textual edit: replace [start, end) by a text. */
	private static final class Edit {
		final int start;
		final int end;
		final String text;
		final String rule;

		Edit(final int start, final int end, final String text, final String rule) {
			this.start = start;
			this.end = end;
			this.text = text;
			this.rule = rule;
		}
	}

	// ===========================================================================================
	// Global state
	// ===========================================================================================

	private final Options options;
	private final List<Site> sites = new ArrayList<>();
	private final Map<String, Integer> counts = new TreeMap<>();
	private final Map<Path, String> newTexts = new LinkedHashMap<>();
	private final List<String> diagnostics = new ArrayList<>();
	private int errorCount = 0;
	private int filesExcluded = 0;
	private int conflicts = 0;

	private MigratePieces(final Options options) {
		this.options = options;
	}

	public static void main(final String[] args) throws Exception {
		final Options o = new Options();
		for (int i = 0; i < args.length; i++) {
			final String a = args[i];
			switch (a) {
			case "--src":
				o.src.add(Paths.get(args[++i]).toAbsolutePath().normalize());
				break;
			case "--sourcepath":
				o.sourcepath.add(Paths.get(args[++i]).toAbsolutePath().normalize());
				break;
			case "--classpath":
				o.classpathFile = Paths.get(args[++i]);
				break;
			case "--report":
				o.report = Paths.get(args[++i]);
				break;
			case "--exclude":
				o.exclude.add(args[++i]);
				break;
			case "--base":
				o.base = Paths.get(args[++i]).toAbsolutePath().normalize();
				break;
			case "--batch":
				o.batch = Integer.parseInt(args[++i]);
				break;
			case "--dry-run":
				o.dryRun = true;
				break;
			default:
				System.err.println("unknown option: " + a);
				System.exit(2);
			}
		}
		if (o.src.isEmpty() || o.classpathFile == null || o.report == null) {
			System.err.println("usage: --src DIR... [--sourcepath DIR...] --classpath FILE --report FILE [--exclude SUFFIX...] [--dry-run] [--base DIR] [--batch N]");
			System.exit(2);
		}
		new MigratePieces(o).run();
	}

	private void run() throws IOException {
		final List<Path> files = new ArrayList<>();
		for (final Path root : this.options.src) {
			try (Stream<Path> s = Files.walk(root)) {
				s.filter(p -> p.toString().endsWith(".java") && !p.getFileName().toString().equals("module-info.java")).sorted().forEach(files::add);
			}
		}
		final String classpath = Files.readString(this.options.classpathFile).trim();
		final List<String> sp = new ArrayList<>();
		for (final Path p : this.options.src) {
			sp.add(p.toString());
		}
		for (final Path p : this.options.sourcepath) {
			sp.add(p.toString());
		}
		final String sourcepath = String.join(":", sp);
		final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
		for (int from = 0; from < files.size(); from += this.options.batch) {
			final List<Path> batch = files.subList(from, Math.min(files.size(), from + this.options.batch));
			analyzeBatch(compiler, batch, classpath, sourcepath);
			System.err.println("batch " + (from / this.options.batch + 1) + "/" + ((files.size() + this.options.batch - 1) / this.options.batch) + " done (" + this.newTexts.size() + " files changed so far)");
		}
		if (!this.options.dryRun) {
			for (final Map.Entry<Path, String> e : this.newTexts.entrySet()) {
				Files.writeString(e.getKey(), e.getValue(), StandardCharsets.UTF_8);
			}
		}
		writeReport(files.size());
		System.err.println("done: " + this.newTexts.size() + " files changed, " + count(SiteKind.REWRITTEN) + " rewritten, " + count(SiteKind.UNDECIDED) + " undecided, " + count(SiteKind.NOTE) + " notes, report " + this.options.report);
	}

	private long count(final SiteKind k) {
		return this.sites.stream().filter(s -> s.kind == k).count();
	}

	private void analyzeBatch(final JavaCompiler compiler, final List<Path> batch, final String classpath, final String sourcepath) throws IOException {
		final DiagnosticCollector<JavaFileObject> diag = new DiagnosticCollector<>();
		try (StandardJavaFileManager fm = compiler.getStandardFileManager(diag, null, StandardCharsets.UTF_8)) {
			final List<String> opts = new ArrayList<>(Arrays.asList("-proc:none", "-encoding", "UTF-8", "-Xlint:none", "-implicit:none", "-Xmaxerrs", "100000", "-classpath", classpath, "-sourcepath", sourcepath));
			final JavacTask task = (JavacTask) compiler.getTask(null, fm, diag, opts, null, fm.getJavaFileObjectsFromPaths(batch));
			final List<CompilationUnitTree> cus = new ArrayList<>();
			for (final CompilationUnitTree cu : task.parse()) {
				cus.add(cu);
			}
			task.analyze();
			final Env env = new Env(Trees.instance(task), task.getElements(), task.getTypes());
			for (final CompilationUnitTree cu : cus) {
				processUnit(env, cu);
			}
			for (final Diagnostic<? extends JavaFileObject> d : diag.getDiagnostics()) {
				if (d.getKind() == Diagnostic.Kind.ERROR) {
					this.errorCount++;
					if (this.diagnostics.size() < 40) {
						this.diagnostics.add(String.valueOf(d.getSource() == null ? "?" : relPath(Paths.get(d.getSource().toUri()))) + ":" + d.getLineNumber() + ": " + d.getMessage(null));
					}
				}
			}
		}
	}

	private String relPath(final Path p) {
		final Path abs = p.toAbsolutePath().normalize();
		return abs.startsWith(this.options.base) ? this.options.base.relativize(abs).toString() : abs.toString();
	}

	private boolean isExcluded(final Path file) {
		final String s = file.toString().replace('\\', '/');
		for (final String x : this.options.exclude) {
			if (s.equals(x) || s.endsWith("/" + x)) {
				return true;
			}
		}
		return false;
	}

	private void processUnit(final Env env, final CompilationUnitTree cu) throws IOException {
		final Path file = Paths.get(cu.getSourceFile().toUri());
		if (isExcluded(file)) {
			this.filesExcluded++;
			return;
		}
		final String text = cu.getSourceFile().getCharContent(true).toString();
		new UnitProcessor(env, cu, file, text).process();
	}

	// ===========================================================================================
	// Environment (one per javac task)
	// ===========================================================================================

	private static final class Env {
		final Trees trees;
		final Elements elements;
		final Types types;

		Env(final Trees trees, final Elements elements, final Types types) {
			this.trees = trees;
			this.elements = elements;
			this.types = types;
		}

		/** @return "Select", "RadioGroup", "EwolContext", "ObjectManager", "Ewol" for those classes, else null */
		static String known(final Element e) {
			if (!(e instanceof TypeElement)) {
				return null;
			}
			final String q = ((TypeElement) e).getQualifiedName().toString();
			switch (q) {
			case SELECT:
				return "Select";
			case RADIO_GROUP:
				return "RadioGroup";
			case CONTEXT:
				return "EwolContext";
			case OBJECT_MANAGER:
				return "ObjectManager";
			case EWOL_CLASS:
				return "Ewol";
			default:
				return null;
			}
		}

		/** The old class of ewol a class extends (itself included), null when none. */
		String knownAbove(final TypeElement type) {
			TypeElement it = type;
			while (it != null) {
				final String k = known(it);
				if (k != null) {
					return k;
				}
				final TypeMirror sup = it.getSuperclass();
				it = sup == null ? null : (TypeElement) this.types.asElement(sup);
			}
			return null;
		}
	}

	// ===========================================================================================
	// Per-file processing
	// ===========================================================================================

	private final class UnitProcessor extends TreePathScanner<Void, Void> {
		final Env env;
		final Trees trees;
		final CompilationUnitTree cu;
		final SourcePositions sp;
		final Path file;
		final String rel;
		final String text;
		final List<int[]> skip = new ArrayList<>();
		final List<Edit> edits = new ArrayList<>();
		final List<Site> localSites = new ArrayList<>();
		final Map<String, Integer> localCounts = new TreeMap<>();

		UnitProcessor(final Env env, final CompilationUnitTree cu, final Path file, final String text) {
			this.env = env;
			this.trees = env.trees;
			this.cu = cu;
			this.sp = this.trees.getSourcePositions();
			this.file = file;
			this.rel = relPath(file);
			this.text = text;
			computeSkipRanges();
		}

		void process() {
			scan(new TreePath(this.cu), null);
			final String out = apply();
			MigratePieces.this.sites.addAll(this.localSites);
			for (final Map.Entry<String, Integer> e : this.localCounts.entrySet()) {
				MigratePieces.this.counts.merge(e.getKey(), e.getValue(), Integer::sum);
			}
			if (!out.equals(this.text)) {
				MigratePieces.this.newTexts.put(this.file, out);
			}
		}

		// ------------------------------------------------------------------ utilities

		private void computeSkipRanges() {
			int from = 0;
			while (true) {
				final int b = this.text.indexOf("// BEGIN fluent overrides", from);
				if (b < 0) {
					break;
				}
				final int bs = this.text.lastIndexOf('\n', b) + 1;
				final int e = this.text.indexOf("// END fluent overrides", b);
				int end = this.text.length();
				if (e >= 0) {
					final int nl = this.text.indexOf('\n', e);
					end = nl < 0 ? this.text.length() : nl + 1;
				}
				this.skip.add(new int[] { bs, end });
				from = end;
			}
		}

		private boolean inSkipped(final int pos) {
			for (final int[] r : this.skip) {
				if (pos >= r[0] && pos < r[1]) {
					return true;
				}
			}
			return false;
		}

		private long start(final Tree t) {
			return this.sp.getStartPosition(this.cu, t);
		}

		private long end(final Tree t) {
			return this.sp.getEndPosition(this.cu, t);
		}

		private int lineOf(final long pos) {
			return (int) this.cu.getLineMap().getLineNumber(pos);
		}

		private String lineText(final long pos) {
			final int s = this.text.lastIndexOf('\n', (int) pos - 1) + 1;
			int e = this.text.indexOf('\n', (int) pos);
			if (e < 0) {
				e = this.text.length();
			}
			return this.text.substring(s, e).strip();
		}

		private void count(final String rule) {
			this.localCounts.merge(rule, 1, Integer::sum);
		}

		private void edit(final long s, final long e, final String replacement, final String rule, final String newCode) {
			if (inSkipped((int) s)) {
				return;
			}
			this.edits.add(new Edit((int) s, (int) e, replacement, rule));
			this.localSites.add(new Site(SiteKind.REWRITTEN, this.rel, lineOf(s), lineText(s), rule, newCode));
			count(rule);
		}

		private void note(final long pos, final String rule, final String reason, final String suggestion) {
			if (inSkipped((int) pos)) {
				return;
			}
			this.localSites.add(new Site(SiteKind.NOTE, this.rel, lineOf(pos), lineText(pos), reason, suggestion));
			count(rule);
		}

		private void undecided(final long pos, final String rule, final String reason, final String suggestion) {
			if (inSkipped((int) pos)) {
				return;
			}
			this.localSites.add(new Site(SiteKind.UNDECIDED, this.rel, lineOf(pos), lineText(pos), reason, suggestion));
			count(rule);
		}

		private String apply() {
			if (this.edits.isEmpty()) {
				return this.text;
			}
			this.edits.sort(Comparator.comparingInt((Edit x) -> x.start).thenComparingInt(x -> x.end));
			final StringBuilder out = new StringBuilder();
			int at = 0;
			for (final Edit e : this.edits) {
				if (e.start < at) {
					MigratePieces.this.conflicts++;
					continue;
				}
				out.append(this.text, at, e.start).append(e.text);
				at = e.end;
			}
			out.append(this.text.substring(at));
			return out.toString();
		}

		/** The position of the name of a method in its call: `x.name` or `name`. */
		private long namePos(final ExpressionTree select, final String name) {
			if (select instanceof MemberSelectTree) {
				return end(select) - name.length();
			}
			return start(select);
		}

		// ------------------------------------------------------------------ the types

		@Override
		public Void visitIdentifier(final IdentifierTree node, final Void unused) {
			typeUse(node, getCurrentPath());
			return super.visitIdentifier(node, unused);
		}

		@Override
		public Void visitMemberSelect(final MemberSelectTree node, final Void unused) {
			final Element e = this.trees.getElement(getCurrentPath());
			if (e != null && e.getKind() == ElementKind.FIELD && e.getEnclosingElement() != null) {
				final String owner = Env.known(e.getEnclosingElement());
				final String name = e.getSimpleName().toString();
				if ("ObjectManager".equals(owner) && name.equals("periodicCall")) {
					undecided(start(node), "undecided.periodicCall", PERIODIC, "this.every(Duration.ofMillis(100), this::markToRedraw) (a widget), or Ewol.every(Duration.ofMillis(100), action)");
				}
			}
			if (getCurrentPath().getParentPath().getLeaf() instanceof ImportTree) {
				return null;
			}
			typeUse(node, getCurrentPath());
			return super.visitMemberSelect(node, unused);
		}

		/** A use of the type Select or RadioGroup (by its simple or its full name). */
		private void typeUse(final ExpressionTree node, final TreePath cur) {
			final Element e = this.trees.getElement(cur);
			final String known = Env.known(e);
			if (!"Select".equals(known) && !"RadioGroup".equals(known)) {
				return;
			}
			final Tree parent = cur.getParentPath().getLeaf();
			if (parent instanceof ImportTree) {
				return;
			}
			if (parent instanceof MemberSelectTree && ((MemberSelectTree) parent).getExpression() == node) {
				staticAccess(node, (MemberSelectTree) parent, cur.getParentPath(), known);
				return;
			}
			final String source = this.text.substring((int) start(node), (int) end(node));
			if (parent instanceof InstanceOfTree) {
				edit(start(node), end(node), source + "<?>", "type." + known + "->" + known + "<?>", source + "<?>");
				return;
			}
			final String rule = parent instanceof NewClassTree ? "new." + known + "->" + known + "<String>" : "type." + known + "->" + known + "<String>";
			edit(start(node), end(node), source + "<String>", rule, source + "<String>");
		}

		/** Select.create(), RadioGroup.vertical() get the type; Select.CHANGE / RadioGroup.CHANGE are UNDECIDED. */
		private void staticAccess(final ExpressionTree type, final MemberSelectTree select, final TreePath selectPath, final String known) {
			final String member = select.getIdentifier().toString();
			final Tree above = selectPath.getParentPath().getLeaf();
			if (FACTORIES.contains(known + "." + member) && above instanceof MethodInvocationTree
					&& ((MethodInvocationTree) above).getMethodSelect() == select && ((MethodInvocationTree) above).getArguments().isEmpty()
					&& ((MethodInvocationTree) above).getTypeArguments().isEmpty()) {
				final long dot = end(type);
				edit(dot, dot + 1, ".<String>", "factory." + known + "." + member + "()->" + known + ".<String>" + member + "()", known + ".<String>" + member + "()");
				return;
			}
			if (member.equals("CHANGE")) {
				undecided(start(select), "undecided." + known + ".CHANGE", known + ".CHANGE carries an Object now (a static constant has no T)",
						"onChange(Consumer<? super T>) gives the value typed; subscribe(" + known + ".CHANGE, (Object value) -> ...) keeps a Subscription");
			}
		}

		// ------------------------------------------------------------------ the methods

		@Override
		public Void visitMethodInvocation(final MethodInvocationTree node, final Void unused) {
			final Element e = this.trees.getElement(getCurrentPath());
			if (e instanceof ExecutableElement) {
				final ExecutableElement m = (ExecutableElement) e;
				final String owner = Env.known(m.getEnclosingElement());
				if (owner != null) {
					invocation(node, m, owner);
				}
			}
			return super.visitMethodInvocation(node, unused);
		}

		private void invocation(final MethodInvocationTree node, final ExecutableElement m, final String owner) {
			final String name = m.getSimpleName().toString();
			final int arity = node.getArguments().size();
			final ExpressionTree select = node.getMethodSelect();
			final String key = owner + "." + name + "/" + arity;
			if (key.equals("EwolContext.setWindows/1") && node.getArguments().get(0) instanceof LiteralTree
					&& ((LiteralTree) node.getArguments().get(0)).getValue() == null) {
				undecided(start(node), "undecided.setWindows(null)", "show(null) throws: an application shows a window",
						"show the next window (show(window)) instead of none");
				return;
			}
			if (owner.equals("Select") && NULL_IGNORED.contains(name) && hasNonLiteralArgument(node)) {
				note(start(node), "note.Select." + name + "(non-literal)", NULL_NOW_THROWS,
						"a non-null argument: filter the nulls out first (list.stream().filter(Objects::nonNull).toList())");
			}
			if (key.equals("Ewol.run/2") && m.getParameters().get(0).asType().toString().equals(APPLICATION)) {
				swapRunArguments(node);
				return;
			}
			if (key.equals("RadioGroup.addRadio/1")) {
				final TypeMirror arg = m.getParameters().get(0).asType();
				if (arg.toString().equals("java.lang.String")) {
					rename(select, name, "add", "rename.addRadio(String)->add(String)");
				} else {
					undecided(start(node), "undecided.addRadio(RadioButton)", "a radio is made by the group, with a value",
							"add(value, content): the content of the RadioButton, and the value the group gives back (getValue, onChange)");
				}
				return;
			}
			if (key.equals("RadioGroup.addRadioWidget/1")) {
				undecided(start(node), "undecided.addRadioWidget", "a radio is made by the group, with a value",
						"add(value, widget): the value the group gives back (getValue, onChange; the old CHANGE gave null for it)");
				return;
			}
			if (owner.equals("ObjectManager") && name.startsWith("timeCall")) {
				undecided(start(node), "undecided." + name, PERIODIC, "widget.every(Duration, Runnable) / Ewol.every(Duration, Runnable) / Ewol.runLater(Runnable)");
				return;
			}
			final String to = RENAMES.get(key);
			if (to != null) {
				rename(select, name, to, "rename." + name + "->" + to);
			}
		}

		/** Whether a call has an argument that is not a string literal (it may be null). */
		private boolean hasNonLiteralArgument(final MethodInvocationTree node) {
			for (final ExpressionTree argument : node.getArguments()) {
				if (!(argument instanceof LiteralTree) || ((LiteralTree) argument).getValue() == null) {
					return true;
				}
			}
			return false;
		}

		/** Ewol.run(application, args) -> Ewol.run(args, application): the one entry point takes the arguments first. */
		private void swapRunArguments(final MethodInvocationTree node) {
			final ExpressionTree application = node.getArguments().get(0);
			final ExpressionTree arguments = node.getArguments().get(1);
			final String applicationText = this.text.substring((int) start(application), (int) end(application));
			final String argumentsText = this.text.substring((int) start(arguments), (int) end(arguments));
			if (applicationText.contains("{")) {
				// an anonymous class or a lambda body: other rules edit inside it, the two edits would overlap
				undecided(start(node), "undecided.Ewol.run(application, args)", "Ewol.run takes the arguments first now",
						"Ewol.run(args, application): swap the two arguments by hand");
				return;
			}
			final String newCode = "Ewol.run(" + argumentsText + ", " + applicationText + ")";
			edit(start(application), end(application), argumentsText, "swap.Ewol.run(application, args)->run(args, application)", newCode);
			// the second half of the same site: an edit, no site of its own
			this.edits.add(new Edit((int) start(arguments), (int) end(arguments), applicationText, "swap.Ewol.run(application, args)->run(args, application)"));
		}

		private void rename(final ExpressionTree select, final String oldName, final String newName, final String rule) {
			final long at = namePos(select, oldName);
			edit(at, at + oldName.length(), newName, rule, lineText(at).replace(oldName + "(", newName + "("));
		}

		@Override
		public Void visitMemberReference(final MemberReferenceTree node, final Void unused) {
			final Element e = this.trees.getElement(getCurrentPath());
			if (e instanceof ExecutableElement) {
				final ExecutableElement m = (ExecutableElement) e;
				final String owner = Env.known(m.getEnclosingElement());
				final String name = m.getSimpleName().toString();
				final String to = owner == null ? null : RENAMES.get(owner + "." + name + "/" + m.getParameters().size());
				if (to != null) {
					final long at = end(node) - name.length();
					edit(at, end(node), to, "rename." + name + "->" + to + " (reference)", lineText(at).replace("::" + name, "::" + to));
				} else if (owner != null && GONE_OVERRIDES.containsKey(owner + "." + name)) {
					undecided(start(node), "undecided.reference." + name, owner + "." + name + " is gone", GONE_OVERRIDES.get(owner + "." + name));
				}
			}
			return super.visitMemberReference(node, unused);
		}

		// ------------------------------------------------------------------ the overrides

		@Override
		public Void visitMethod(final MethodTree node, final Void unused) {
			final TreePath classPath = getCurrentPath().getParentPath();
			if (classPath != null && classPath.getLeaf() instanceof ClassTree) {
				final Element type = this.trees.getElement(classPath);
				if (type instanceof TypeElement) {
					final TypeMirror sup = ((TypeElement) type).getSuperclass();
					final Element supElement = sup == null ? null : this.env.types.asElement(sup);
					final String above = supElement instanceof TypeElement ? this.env.knownAbove((TypeElement) supElement) : null;
					final String what = above == null ? null : GONE_OVERRIDES.get(above + "." + node.getName());
					if (what != null) {
						undecided(start(node), "undecided.override." + node.getName(), above + "." + node.getName() + " is gone: this method overrides nothing now", what);
					}
				}
			}
			return super.visitMethod(node, unused);
		}
	}

	// ===========================================================================================
	// Report
	// ===========================================================================================

	private void writeReport(final int fileCount) throws IOException {
		final Comparator<Site> bySite = Comparator.comparing((Site x) -> x.path).thenComparingInt(x -> x.line);
		final List<Site> rewritten = this.sites.stream().filter(s -> s.kind == SiteKind.REWRITTEN).sorted(bySite).collect(Collectors.toList());
		final List<Site> undecided = this.sites.stream().filter(s -> s.kind == SiteKind.UNDECIDED).sorted(bySite).collect(Collectors.toList());
		final List<Site> notes = this.sites.stream().filter(s -> s.kind == SiteKind.NOTE).sorted(bySite).collect(Collectors.toList());
		try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(this.options.report, StandardCharsets.UTF_8))) {
			w.println("# New pieces migration report (lot 6)");
			w.println();
			w.println("- roots: " + this.options.src.stream().map(this::relPath).collect(Collectors.joining(", ")));
			w.println("- options: dry-run=" + this.options.dryRun);
			w.println("- files scanned: " + fileCount + " (excluded: " + this.filesExcluded + "), files changed: " + this.newTexts.size());
			w.println("- javac errors while attributing (type resolution may be degraded around them): " + this.errorCount);
			w.println("- edit conflicts dropped: " + this.conflicts);
			w.println("- REWRITTEN sites: " + rewritten.size() + "; UNDECIDED sites (code left as it is): " + undecided.size() + "; NOTE sites (to check by hand): " + notes.size());
			w.println();
			w.println("## Counts per rule");
			w.println();
			w.println("| rule | count |");
			w.println("|---|---|");
			for (final Map.Entry<String, Integer> e : this.counts.entrySet()) {
				w.println("| " + esc(e.getKey()) + " | " + e.getValue() + " |");
			}
			w.println();
			if (!this.diagnostics.isEmpty()) {
				w.println("## First javac errors");
				w.println();
				for (final String d : this.diagnostics) {
					w.println("- " + d.replace('\n', ' '));
				}
				w.println();
			}
			w.println("## UNDECIDED sites");
			w.println();
			table(w, undecided, "reason", "suggestion");
			w.println();
			w.println("## NOTE sites");
			w.println();
			table(w, notes, "note", "suggestion");
			w.println();
			w.println("## REWRITTEN sites");
			w.println();
			w.println("| site | rule | old code | new code |");
			w.println("|---|---|---|---|");
			for (final Site s : rewritten) {
				w.println("| " + s.path + ":" + s.line + " | " + esc(s.reason) + " | `" + esc(s.old.replace("`", "'")) + "` | `" + esc(s.suggestion.replace("`", "'")) + "` |");
			}
		}
	}

	private static String esc(final String s) {
		return s.replace("|", "\\|");
	}

	private static void table(final PrintWriter w, final List<Site> l, final String reasonTitle, final String suggestionTitle) {
		w.println("| site | old code | " + reasonTitle + " | " + suggestionTitle + " |");
		w.println("|---|---|---|---|");
		for (final Site s : l) {
			w.println("| " + s.path + ":" + s.line + " | `" + esc(s.old.replace("`", "'")) + "` | " + esc(s.reason) + " | " + esc(s.suggestion) + " |");
		}
	}
}
