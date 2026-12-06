/*
 * MigrateText: context-aware source migration for "one name for a widget's text" (phase 2 of the AI pass, lot 1).
 *
 * ============================================================================================
 * README
 * ============================================================================================
 *
 * What it does
 * ------------
 * The text of a widget is named `text` on every widget (Label, TextField, CheckBox... and now Button):
 * `getText()`, `setText(String)`, fluent `text(String)`. Button was the one left out; this tool rewrites the sources
 * written against the OLD Button:
 *
 * 1. button.label(s)              -> button.text(s)     (the fluent setter, calls and method references)
 * 2. Button.createLabelButton(s)  -> Button.create(s)   (the duplicate of create(String), gone), its static import
 *    (import static ...Button.createLabelButton;) and its calls through that import included
 *
 * Like the other migration tools of ewol, it does not use regular expressions on the source: the sources are parsed
 * AND ATTRIBUTED with the JDK compiler API against the old ewol classes, so only the methods of
 * org.atriasoft.ewol.widget.Button are renamed (an application's own label(...) is never touched). The edits are
 * textual replacements of the method name: the formatting of the rest of the file is kept.
 *
 * Behaviour change (no rewrite): the old label(s) always put a NEW label in the button (font 12, centered); text(s)
 * changes the text of the label the button holds, which keeps its look, and puts a new label only when the button
 * holds none (an icon). Code that styled the label of a button and relied on label(s) to reset it is to check by
 * hand; the report lists every rewritten site.
 *
 * Usage
 * -----
 *   migrate-text.sh --src DIR [--src DIR...] [--sourcepath DIR...] --classpath FILE
 *                   --report FILE [--exclude SUFFIX...] [--dry-run] [--base DIR] [--batch N]
 *
 *   --src DIR              source root to REWRITE (repeatable). They are also on the source path.
 *   --sourcepath DIR       source root read only (repeatable).
 *   --classpath FILE       file holding a classpath (':' separated) of the OLD API: an ewol whose Button still has
 *                          label(String) and createLabelButton(String), and every dependency.
 *   --report FILE          markdown report to write.
 *   --exclude SUFFIX       a path suffix (repeatable): the file is read for symbols, never rewritten.
 *   --dry-run              compute and report, write nothing.
 *   --base DIR             report paths relative to DIR (default: the current directory).
 *   --batch N              number of files attributed per javac task (default 50, keeps memory low).
 *
 * Run it with `java -Xmx512m` (the wrapper does).
 * ============================================================================================
 */

import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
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
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.TypeElement;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

public final class MigrateText {
	private static final String BUTTON = "org.atriasoft.ewol.widget.Button";
	/** "method/arity" of the OLD Button -> new name. */
	private static final Map<String, String> RENAMES = new LinkedHashMap<>();

	static {
		RENAMES.put("label/1", "text");
		RENAMES.put("createLabelButton/1", "create");
	}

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

	private static final class Site {
		final String path;
		final int line;
		final String old;
		final String rule;

		Site(final String path, final int line, final String old, final String rule) {
			this.path = path;
			this.line = line;
			this.old = old;
			this.rule = rule;
		}
	}

	/** A textual edit: replace [start, end) by a text. */
	private static final class Edit {
		final int start;
		final int end;
		final String text;

		Edit(final int start, final int end, final String text) {
			this.start = start;
			this.end = end;
			this.text = text;
		}
	}

	private final Options options;
	private final List<Site> sites = new ArrayList<>();
	private final Map<String, Integer> counts = new TreeMap<>();
	private final Map<Path, String> newTexts = new LinkedHashMap<>();
	private final List<String> diagnostics = new ArrayList<>();
	private int errorCount = 0;
	private int filesExcluded = 0;

	private MigrateText(final Options options) {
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
		new MigrateText(o).run();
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
		}
		if (!this.options.dryRun) {
			for (final Map.Entry<Path, String> e : this.newTexts.entrySet()) {
				Files.writeString(e.getKey(), e.getValue(), StandardCharsets.UTF_8);
			}
		}
		writeReport(files.size());
		System.err.println("done: " + this.newTexts.size() + " files changed, " + this.sites.size() + " sites rewritten, report "
				+ this.options.report);
	}

	private void analyzeBatch(final JavaCompiler compiler, final List<Path> batch, final String classpath, final String sourcepath) throws IOException {
		final DiagnosticCollector<JavaFileObject> diag = new DiagnosticCollector<>();
		try (StandardJavaFileManager fm = compiler.getStandardFileManager(diag, null, StandardCharsets.UTF_8)) {
			final List<String> opts = new ArrayList<>(Arrays.asList("-proc:none", "-encoding", "UTF-8", "-Xlint:none", "-implicit:none",
					"-Xmaxerrs", "100000", "-classpath", classpath, "-sourcepath", sourcepath));
			final JavacTask task = (JavacTask) compiler.getTask(null, fm, diag, opts, null, fm.getJavaFileObjectsFromPaths(batch));
			final List<CompilationUnitTree> cus = new ArrayList<>();
			for (final CompilationUnitTree cu : task.parse()) {
				cus.add(cu);
			}
			task.analyze();
			final Trees trees = Trees.instance(task);
			for (final CompilationUnitTree cu : cus) {
				final Path file = Paths.get(cu.getSourceFile().toUri());
				if (isExcluded(file)) {
					this.filesExcluded++;
					continue;
				}
				new UnitProcessor(trees, cu, file, cu.getSourceFile().getCharContent(true).toString()).process();
			}
			for (final Diagnostic<? extends JavaFileObject> d : diag.getDiagnostics()) {
				if (d.getKind() == Diagnostic.Kind.ERROR) {
					this.errorCount++;
					if (this.diagnostics.size() < 40) {
						this.diagnostics.add(String.valueOf(d.getSource() == null ? "?" : relPath(Paths.get(d.getSource().toUri()))) + ":"
								+ d.getLineNumber() + ": " + d.getMessage(null));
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

	private final class UnitProcessor extends TreePathScanner<Void, Void> {
		final Trees trees;
		final CompilationUnitTree cu;
		final SourcePositions sp;
		final Path file;
		final String rel;
		final String text;
		final List<Edit> edits = new ArrayList<>();

		UnitProcessor(final Trees trees, final CompilationUnitTree cu, final Path file, final String text) {
			this.trees = trees;
			this.cu = cu;
			this.sp = trees.getSourcePositions();
			this.file = file;
			this.rel = relPath(file);
			this.text = text;
		}

		void process() {
			scan(new TreePath(this.cu), null);
			if (this.edits.isEmpty()) {
				return;
			}
			this.edits.sort(Comparator.comparingInt((final Edit e) -> e.start).reversed());
			final StringBuilder out = new StringBuilder(this.text);
			for (final Edit e : this.edits) {
				out.replace(e.start, e.end, e.text);
			}
			MigrateText.this.newTexts.put(this.file, out.toString());
		}

		/** The new name of a method of the old Button, null when it is not one to rename. */
		private String renamed(final Element element) {
			if (!(element instanceof ExecutableElement)) {
				return null;
			}
			final ExecutableElement method = (ExecutableElement) element;
			final Element owner = method.getEnclosingElement();
			if (!(owner instanceof TypeElement) || !((TypeElement) owner).getQualifiedName().contentEquals(BUTTON)) {
				return null;
			}
			return RENAMES.get(method.getSimpleName() + "/" + method.getParameters().size());
		}

		@Override
		public Void visitMethodInvocation(final MethodInvocationTree node, final Void unused) {
			final ExpressionTree select = node.getMethodSelect();
			final String to = renamed(this.trees.getElement(new TreePath(getCurrentPath(), select)));
			if (to != null) {
				if (select instanceof MemberSelectTree) {
					final MemberSelectTree member = (MemberSelectTree) select;
					final int end = (int) this.sp.getEndPosition(this.cu, select);
					final String name = member.getIdentifier().toString();
					final int start = end - name.length();
					rename(start, end, name, to, (int) this.sp.getStartPosition(this.cu, node));
				} else if (select instanceof IdentifierTree) {
					final int start = (int) this.sp.getStartPosition(this.cu, select);
					final String name = ((IdentifierTree) select).getName().toString();
					rename(start, start + name.length(), name, to, start);
				}
			}
			return super.visitMethodInvocation(node, unused);
		}

		/**
		 * import static org.atriasoft.ewol.widget.Button.createLabelButton; -> ...Button.create; (its calls, written
		 * createLabelButton(s), are renamed by visitMethodInvocation). A static import of a name with no rename
		 * (create, the wildcard) is left as is.
		 */
		@Override
		public Void visitImport(final ImportTree node, final Void unused) {
			if (node.isStatic() && node.getQualifiedIdentifier() instanceof MemberSelectTree) {
				final MemberSelectTree member = (MemberSelectTree) node.getQualifiedIdentifier();
				final TreePath memberPath = new TreePath(getCurrentPath(), member);
				final Element owner = this.trees.getElement(new TreePath(memberPath, member.getExpression()));
				final String name = member.getIdentifier().toString();
				if (owner instanceof TypeElement && ((TypeElement) owner).getQualifiedName().contentEquals(BUTTON)) {
					String to = null;
					for (final Map.Entry<String, String> e : RENAMES.entrySet()) {
						if (e.getKey().startsWith(name + "/")) {
							to = e.getValue();
						}
					}
					if (to != null) {
						final int end = (int) this.sp.getEndPosition(this.cu, member);
						rename(end - name.length(), end, name, to + " (static import)", (int) this.sp.getStartPosition(this.cu, node));
					}
				}
			}
			return super.visitImport(node, unused);
		}

		@Override
		public Void visitMemberReference(final MemberReferenceTree node, final Void unused) {
			final String to = renamed(this.trees.getElement(getCurrentPath()));
			if (to != null) {
				final int end = (int) this.sp.getEndPosition(this.cu, node);
				final String name = node.getName().toString();
				rename(end - name.length(), end, name, to + " (reference)", (int) this.sp.getStartPosition(this.cu, node));
			}
			return super.visitMemberReference(node, unused);
		}

		private void rename(final int start, final int end, final String name, final String to, final int at) {
			if (start < 0 || !this.text.substring(start, end).equals(name)) {
				return;
			}
			final int note = to.indexOf(" (");
			final String newName = note < 0 ? to : to.substring(0, note);
			this.edits.add(new Edit(start, end, newName));
			final String rule = "rename." + name + "->" + to;
			MigrateText.this.counts.merge(rule, 1, Integer::sum);
			final int line = (int) this.cu.getLineMap().getLineNumber(at);
			MigrateText.this.sites.add(new Site(this.rel, line, lineText(at), rule));
		}

		private String lineText(final int pos) {
			final int from = this.text.lastIndexOf('\n', pos - 1) + 1;
			int to = this.text.indexOf('\n', pos);
			if (to < 0) {
				to = this.text.length();
			}
			return this.text.substring(from, to).trim();
		}
	}

	private void writeReport(final int scanned) throws IOException {
		try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(this.options.report, StandardCharsets.UTF_8))) {
			out.println("# Widget text migration report");
			out.println();
			final List<String> roots = new ArrayList<>();
			for (final Path p : this.options.src) {
				roots.add(relPath(p));
			}
			out.println("- roots: " + String.join(", ", roots));
			out.println("- options: dry-run=" + this.options.dryRun);
			out.println("- files scanned: " + scanned + " (excluded: " + this.filesExcluded + "), files changed: " + this.newTexts.size());
			out.println("- javac errors while attributing (type resolution may be degraded around them): " + this.errorCount);
			out.println("- REWRITTEN sites: " + this.sites.size());
			out.println();
			out.println("## Counts per rule");
			out.println();
			out.println("| rule | count |");
			out.println("|---|---|");
			for (final Map.Entry<String, Integer> e : this.counts.entrySet()) {
				out.println("| " + e.getKey() + " | " + e.getValue() + " |");
			}
			out.println();
			out.println("## REWRITTEN");
			out.println();
			out.println("A rewritten label(s) is now text(s): it keeps the label the button holds (its font, its alignment) "
					+ "instead of putting a new one; check the sites that styled that label.");
			out.println();
			for (final Site s : this.sites) {
				out.println("- `" + s.path + ":" + s.line + "` " + s.rule + ": `" + s.old.replace("`", "'") + "`");
			}
			if (!this.diagnostics.isEmpty()) {
				out.println();
				out.println("## javac errors (first " + this.diagnostics.size() + ")");
				out.println();
				for (final String d : this.diagnostics) {
					out.println("- " + d);
				}
			}
		}
	}
}
