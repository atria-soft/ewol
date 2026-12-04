/*
 * MigrateOverlays: context-aware source migration for the ewol "overlays and dialogs" API change (lot 5).
 *
 * ============================================================================================
 * README
 * ============================================================================================
 *
 * What it does
 * ------------
 * It rewrites Java sources written against the OLD ewol overlay API (Window.popUpWidgetPush / popUpWidgetPop,
 * Dialog.setContentWidget / addFooterWidget / setDefaultButton / setDialogSizePercent / handleClose, autoDestroy()
 * to close a dialog, MenuPopup, onValidate, getNotification...) to the NEW one (one Overlay contract: show(),
 * show(window), close(), close(CloseResult), onClose(Consumer<CloseResult>); see doc/API_CONVENTIONS.md,
 * "Overlays: the precise rules"). Like tools/migrate-events, it does not use regular expressions on the source:
 * the sources are parsed AND ATTRIBUTED with the JDK compiler API against the old ewol classes, so every decision
 * uses real symbols (an application's own handleClose, dismiss or onValidate is never touched). The edits are
 * textual replacements computed from the tree positions: the formatting of the rest of the file is kept.
 *
 * Usage
 * -----
 *   migrate-overlays.sh --src DIR [--src DIR...] [--sourcepath DIR...] --classpath FILE
 *                       --report FILE [--exclude SUFFIX...] [--dry-run] [--base DIR] [--batch N]
 *
 *   --src DIR              source root to REWRITE (repeatable). They are also on the source path.
 *   --sourcepath DIR       source root read only (repeatable).
 *   --classpath FILE       file holding a classpath (':' separated) of the OLD API: ewol classes before lot 5
 *                          (commit 1140499) and every dependency (and, for an application that extends ege
 *                          widgets, the ege classes built against that ewol).
 *   --report FILE          markdown report to write.
 *   --exclude SUFFIX       a path suffix (repeatable): the file is read for symbols, never rewritten.
 *   --dry-run              compute and report, write nothing.
 *   --base DIR             report paths relative to DIR (default: the current directory).
 *   --batch N              number of files attributed per javac task (default 50, keeps memory low).
 *
 * The blocks between "// BEGIN fluent overrides" and "// END fluent overrides" are never touched.
 * Run it with `java -Xmx512m` (the wrapper does) and prefix it with `lourd -c`.
 *
 * The report lists every site as REWRITTEN (old and new code), UNDECIDED (the code is left as it is: fix it by
 * hand, the reason names the replacement) or NOTE (behaviour change to check by hand).
 *
 * Rewrites
 * --------
 * 1. Window: popUpWidgetPush(x) becomes x.show(window) when x is an overlay (a Popup, a Dialog and its
 *    subclasses, a MenuPopup, a SelectPopup, a Popover; the window is the receiver, or `this` in a Window
 *    subclass), showPopup(x) for any other widget (or when the receiver is implicit outside the Window class
 *    itself); popUpWidgetPop() -> closeTopPopup() (an overlay on top closes CANCELLED: its onClose listeners
 *    run); popUpCount() -> getPopupCount(); isPopUp(w) -> isPopup(w); getNotification() /
 *    getNotificationManager() -> notifications(); pushPopup(x) as a statement -> showPopup(x) (UNDECIDED when
 *    its value is used).
 * 2. Dialog: setContentWidget(w) -> setContent(w); addFooterWidget(w) / footer(w) -> addFooter(w);
 *    setDefaultButton(b) / defaultButton(b) -> setPrimaryButton(b) (protected now: in a Dialog subclass on
 *    itself only, else UNDECIDED: build the button with primaryButton(label, action)); getDefaultButton() ->
 *    getPrimaryButton(); activateDefaultButton() -> pressPrimaryButton(); setDialogSize(a, b, c, d) /
 *    dialogSize(a, b, c, d) -> minSize(a, b).maxSize(c, d); setDialogSizePercent(w, h) / dialogSizePercent(w, h)
 *    -> sizePercent(w, h).
 * 3. Closing: autoDestroy() / destroy() on an overlay -> close() (CANCELLED: when the dialog's onConfirm
 *    listeners must run, write close(CloseResult.CONFIRMED) by hand); Popover / SelectPopup closePopup() ->
 *    close(); NotificationManager.dismiss(t) -> t.close(); showToast(type, title, text) -> show(type, title,
 *    text). A subclass of Dialog that overrides `protected void handleClose()` overrides `public void cancel()`
 *    now (Escape, the close button and the cancel button call it); its calls handleClose() / this::handleClose
 *    become cancel() / this::cancel, super.handleClose() becomes close().
 * 4. onClose(Runnable) of Dialog (and subclasses), MenuPopup, SelectPopup, Popover -> onClose(Consumer<CloseResult>):
 *    `() -> body` becomes `result -> body`, a method reference `x::m` becomes `result -> x.m()`, any other
 *    Runnable `r` becomes `result -> r.run()` (the name `result` is changed when it is taken).
 * 5. Values: FileChooser.onValidate(Consumer<Path>) -> onConfirm, onValidateAll -> onConfirmAll,
 *    ColorPickerDialog.onValidate -> onConfirm; the constants FileChooser.VALIDATE / ColorPickerDialog.VALIDATE ->
 *    CONFIRM. FileChooser.CANCEL / ColorPickerDialog.CANCEL are UNDECIDED (use onCancel(listener)).
 * 6. MenuPopup -> Menu: every use of the type (imports, declarations, MenuPopup.create(), new MenuPopup()) and the
 *    theme key "MenuPopup.frame" -> "Menu.frame". UNDECIDED when another type named Menu is visible in the file.
 * 7. NOTE sites (nothing rewritten): a class extending Dialog and a Dialog.create() chain without a size (the
 *    dialog is as large as its content now; a content with grow() gets 80% of the window); a use of a CLOSE
 *    constant of Dialog / MenuPopup / SelectPopup / Popover (it carries a CloseResult now, not Void); a class
 *    extending NotificationManager (show(Toast) / remove(Toast) are the abstract methods now).
 *    UNDECIDED: an override of a removed method (closePopup, activateDefaultButton, popUpWidgetPush...).
 *
 * Known limits
 * ------------
 * - autoDestroy() in a "validate" path closes CANCELLED; the tool cannot tell an OK button from a Cancel one.
 * - A class that overrides handleClose and sets a cancelAction: the cancelAction is not run any more unless the
 *   new cancel() calls super.cancel().
 * ============================================================================================
 */

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.CatchTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.StatementTree;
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
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import javax.lang.model.element.Element;
import javax.lang.model.element.ElementKind;
import javax.lang.model.element.ExecutableElement;
import javax.lang.model.element.Modifier;
import javax.lang.model.element.TypeElement;
import javax.lang.model.element.VariableElement;
import javax.lang.model.type.TypeKind;
import javax.lang.model.type.TypeMirror;
import javax.lang.model.util.Elements;
import javax.lang.model.util.Types;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;

public final class MigrateOverlays {

	// ===========================================================================================
	// The old classes
	// ===========================================================================================

	private static final String EWOL = "org.atriasoft.ewol.";
	private static final String WINDOW = EWOL + "widget.Window";
	private static final String POPUP = EWOL + "widget.Popup";
	private static final String DIALOG = EWOL + "widget.Dialog";
	private static final String MENU_POPUP = EWOL + "widget.menu.MenuPopup";
	private static final String SELECT_POPUP = EWOL + "widget.meta.SelectPopup";
	private static final String POPOVER = EWOL + "widget.meta.Popover";
	private static final String FILE_CHOOSER = EWOL + "widget.meta.FileChooser";
	private static final String COLOR_DIALOG = EWOL + "widget.meta.ColorPickerDialog";
	private static final String NOTIFICATIONS = EWOL + "widget.notification.NotificationManager";
	private static final String NEW_MENU = EWOL + "widget.menu.Menu";

	/** The overlay classes of the old API (an instance of a subclass is an Overlay now). */
	private static final List<String> OVERLAYS = List.of(POPUP, MENU_POPUP, SELECT_POPUP, POPOVER);

	/** Plain renames: "Class.method/arity" of the OLD declaring class -> new name. */
	private static final Map<String, String> RENAMES = new LinkedHashMap<>();

	/** The keys handled by a rule of their own (not a plain rename). */
	private static final Set<String> KNOWN_KEYS = Set.of("Window.popUpWidgetPush/1", "Window.pushPopup/1", "NotificationManager.dismiss/1");

	/** Methods that are gone, overridden in a subclass: "Class.method" -> what to do. */
	private static final Map<String, String> GONE_OVERRIDES = new LinkedHashMap<>();

	static {
		RENAMES.put("Window.popUpWidgetPop/0", "closeTopPopup");
		RENAMES.put("Window.popUpCount/0", "getPopupCount");
		RENAMES.put("Window.isPopUp/1", "isPopup");
		RENAMES.put("Window.getNotification/0", "notifications");
		RENAMES.put("Window.getNotificationManager/0", "notifications");
		RENAMES.put("Dialog.setContentWidget/1", "setContent");
		RENAMES.put("Dialog.addFooterWidget/1", "addFooter");
		RENAMES.put("Dialog.footer/1", "addFooter");
		RENAMES.put("FileChooser.footer/1", "addFooter");
		RENAMES.put("ColorPickerDialog.footer/1", "addFooter");
		RENAMES.put("Dialog.getDefaultButton/0", "getPrimaryButton");
		RENAMES.put("Dialog.activateDefaultButton/0", "pressPrimaryButton");
		RENAMES.put("Dialog.setDialogSizePercent/2", "sizePercent");
		RENAMES.put("Dialog.dialogSizePercent/2", "sizePercent");
		RENAMES.put("FileChooser.dialogSizePercent/2", "sizePercent");
		RENAMES.put("ColorPickerDialog.dialogSizePercent/2", "sizePercent");
		RENAMES.put("Popover.closePopup/0", "close");
		RENAMES.put("SelectPopup.closePopup/0", "close");
		RENAMES.put("FileChooser.onValidate/1", "onConfirm");
		RENAMES.put("FileChooser.onValidateAll/1", "onConfirmAll");
		RENAMES.put("ColorPickerDialog.onValidate/1", "onConfirm");
		RENAMES.put("NotificationManager.showToast/3", "show");
		RENAMES.put("NotificationManager.dismissAll/0", "closeAll");
		GONE_OVERRIDES.put("Dialog.activateDefaultButton", "Enter presses the primary button: override onEnter() (protected)");
		GONE_OVERRIDES.put("Dialog.setDefaultButton", "setPrimaryButton(Button) is protected: override it");
		GONE_OVERRIDES.put("Dialog.getDefaultButton", "getPrimaryButton()");
		GONE_OVERRIDES.put("Dialog.setContentWidget", "setContent(Widget)");
		GONE_OVERRIDES.put("Dialog.addFooterWidget", "addFooter(Widget) (fluent)");
		GONE_OVERRIDES.put("Dialog.setDialogSize", "minSize / maxSize");
		GONE_OVERRIDES.put("Dialog.setDialogSizePercent", "sizePercent(w, h)");
		GONE_OVERRIDES.put("Popover.closePopup", "override close(CloseResult)");
		GONE_OVERRIDES.put("SelectPopup.closePopup", "override close(CloseResult)");
		GONE_OVERRIDES.put("Window.popUpWidgetPush", "showPopup(Widget) shows a widget, an overlay shows itself (show(window))");
		GONE_OVERRIDES.put("Window.popUpWidgetPop", "closeTopPopup()");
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
		String suggestion;

		Site(final SiteKind kind, final String path, final int line, final String old, final String reason, final String suggestion) {
			this.kind = kind;
			this.path = path;
			this.line = line;
			this.old = old;
			this.reason = reason;
			this.suggestion = suggestion;
		}
	}

	/** A textual edit: replace [start, end) by parts (a String, or an int[2] range of the source rendered with its inner edits). */
	private static final class Edit {
		final int start;
		final int end;
		final List<Object> parts = new ArrayList<>();
		final String rule;
		final List<Edit> children = new ArrayList<>();
		Site site = null;

		Edit(final int start, final int end, final String rule, final List<Object> parts) {
			this.start = start;
			this.end = end;
			this.rule = rule;
			this.parts.addAll(parts);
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

	private MigrateOverlays(final Options options) {
		this.options = options;
	}

	// ===========================================================================================
	// Main
	// ===========================================================================================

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
		new MigrateOverlays(o).run();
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
		final Map<String, TypeElement> cache = new HashMap<>();

		Env(final Trees trees, final Elements elements, final Types types) {
			this.trees = trees;
			this.elements = elements;
			this.types = types;
		}

		TypeElement te(final String fqn) {
			if (!this.cache.containsKey(fqn)) {
				this.cache.put(fqn, this.elements.getTypeElement(fqn));
			}
			return this.cache.get(fqn);
		}

		boolean isSub(final TypeMirror t, final String fqn) {
			if (t == null) {
				return false;
			}
			final TypeKind k = t.getKind();
			if (k != TypeKind.DECLARED && k != TypeKind.TYPEVAR && k != TypeKind.INTERSECTION) {
				return false;
			}
			final TypeElement e = te(fqn);
			if (e == null) {
				return false;
			}
			return this.types.isSubtype(this.types.erasure(t), this.types.erasure(e.asType()));
		}

		boolean isOverlay(final TypeMirror t) {
			for (final String o : OVERLAYS) {
				if (isSub(t, o)) {
					return true;
				}
			}
			return false;
		}
	}

	private static String simpleName(final String fqn) {
		return fqn.substring(fqn.lastIndexOf('.') + 1);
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
		final String pkg;
		final List<int[]> skip = new ArrayList<>();
		final List<Edit> edits = new ArrayList<>();
		final Map<String, Integer> localCounts = new TreeMap<>();
		final List<Site> localSites = new ArrayList<>();
		final Set<Integer> renamedTypeAt = new HashSet<>();
		/** Why MenuPopup cannot become Menu in this file (another Menu is visible), null when it can. */
		final String menuClash;

		UnitProcessor(final Env env, final CompilationUnitTree cu, final Path file, final String text) {
			this.env = env;
			this.trees = env.trees;
			this.cu = cu;
			this.sp = this.trees.getSourcePositions();
			this.file = file;
			this.rel = relPath(file);
			this.text = text;
			this.pkg = cu.getPackageName() == null ? "" : cu.getPackageName().toString();
			computeSkipRanges();
			this.menuClash = findMenuClash();
		}

		void process() {
			scan(new TreePath(this.cu), null);
			String out = this.text;
			if (!this.edits.isEmpty()) {
				out = apply();
				if (this.text.contains("import " + MENU_POPUP + ";")) {
					out = placeImport(out, "import " + NEW_MENU + ";");
				}
			}
			MigrateOverlays.this.sites.addAll(this.localSites);
			for (final Map.Entry<String, Integer> e : this.localCounts.entrySet()) {
				MigrateOverlays.this.counts.merge(e.getKey(), e.getValue(), Integer::sum);
			}
			if (!out.equals(this.text)) {
				MigrateOverlays.this.newTexts.put(this.file, out);
			}
		}

		/**
		 * The renamed import keeps its block sorted: moved up before the first import of its run (the lines of imports
		 * around it, up to a blank line) that comes after it. The other imports do not move.
		 */
		private static String placeImport(final String source, final String line) {
			final List<String> lines = new ArrayList<>(List.of(source.split("\n", -1)));
			final int at = lines.indexOf(line);
			if (at < 0) {
				return source;
			}
			int first = at;
			while (first > 0 && lines.get(first - 1).startsWith("import ") && !lines.get(first - 1).startsWith("import static ")) {
				first--;
			}
			for (int i = first; i < at; i++) {
				if (lines.get(i).compareTo(line) > 0) {
					lines.remove(at);
					lines.add(i, line);
					return String.join("\n", lines);
				}
			}
			return source;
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

		/** Another type named Menu visible in the file: declared in it, in its package, or imported. */
		private String findMenuClash() {
			if (!this.pkg.equals(EWOL + "widget.menu") && this.env.te(this.pkg.isEmpty() ? "Menu" : this.pkg + ".Menu") != null) {
				return "the package " + this.pkg + " has a class Menu";
			}
			for (final ImportTree it : this.cu.getImports()) {
				final String q = it.getQualifiedIdentifier().toString();
				if (!it.isStatic() && q.endsWith(".Menu") && !q.equals(NEW_MENU)) {
					return "the file imports " + q;
				}
			}
			if (Pattern.compile("\\b(class|interface|enum|record)\\s+Menu\\b").matcher(this.text).find()) {
				return "the file declares a type Menu";
			}
			return null;
		}

		private boolean inSkipped(final int pos) {
			for (final int[] r : this.skip) {
				if (pos >= r[0] && pos < r[1]) {
					return true;
				}
			}
			return false;
		}

		@SuppressWarnings("removal")
		int start(final Tree t) {
			return (int) this.sp.getStartPosition(this.cu, t);
		}

		@SuppressWarnings("removal")
		int end(final Tree t) {
			return (int) this.sp.getEndPosition(this.cu, t);
		}

		int line(final int pos) {
			return (int) this.cu.getLineMap().getLineNumber(Math.max(0, pos));
		}

		String src(final Tree t) {
			return this.text.substring(start(t), end(t));
		}

		String snippet(final int s, final int e) {
			if (s < 0 || e < s) {
				return "?";
			}
			final String x = this.text.substring(s, Math.min(this.text.length(), e)).replaceAll("\\s+", " ").trim();
			return x.length() > 140 ? x.substring(0, 137) + "..." : x;
		}

		String snippet(final Tree t) {
			return snippet(start(t), end(t));
		}

		TreePath sub(final TreePath parent, final Tree child) {
			return new TreePath(parent, child);
		}

		TypeMirror typeOf(final TreePath p) {
			try {
				return this.trees.getTypeMirror(p);
			} catch (final RuntimeException e) {
				return null;
			}
		}

		Element elementOf(final TreePath p) {
			try {
				return this.trees.getElement(p);
			} catch (final RuntimeException e) {
				return null;
			}
		}

		void localCount(final String rule) {
			this.localCounts.merge(rule, 1, Integer::sum);
		}

		void undecided(final int pos, final String old, final String reason, final String suggestion) {
			if (inSkipped(pos)) {
				return;
			}
			this.localSites.add(new Site(SiteKind.UNDECIDED, this.rel, line(pos), old, reason, suggestion));
		}

		void note(final int pos, final String old, final String reason, final String suggestion) {
			if (inSkipped(pos)) {
				return;
			}
			this.localSites.add(new Site(SiteKind.NOTE, this.rel, line(pos), old, reason, suggestion));
		}

		/** A rewrite that goes to the report as a site. */
		void addEdit(final Edit e) {
			if (inSkipped(e.start)) {
				return;
			}
			e.site = new Site(SiteKind.REWRITTEN, this.rel, line(e.start), snippet(e.start, e.end), e.rule, "");
			this.localSites.add(e.site);
			this.edits.add(e);
			localCount(e.rule);
		}

		ExpressionTree strip(final ExpressionTree e) {
			ExpressionTree x = e;
			while (x instanceof ParenthesizedTree pt) {
				x = pt.getExpression();
			}
			return x;
		}

		int nameStart(final MethodInvocationTree mi) {
			final ExpressionTree sel = mi.getMethodSelect();
			if (sel instanceof MemberSelectTree ms) {
				return end(ms) - ms.getIdentifier().length();
			}
			return start(sel);
		}

		List<Object> range(final Tree t) {
			final List<Object> l = new ArrayList<>();
			l.add(new int[] { start(t), end(t) });
			return l;
		}

		List<Object> parts(final Object... xs) {
			final List<Object> l = new ArrayList<>();
			for (final Object x : xs) {
				if (x instanceof List<?> sub) {
					l.addAll(sub);
				} else {
					l.add(x);
				}
			}
			return l;
		}

		String declFqn(final Element e) {
			final Element enc = e.getEnclosingElement();
			return enc instanceof TypeElement te ? te.getQualifiedName().toString() : "";
		}

		/** An expression that can take a `.method()` without parentheses. */
		boolean isAtom(final ExpressionTree e) {
			return e instanceof IdentifierTree || e instanceof MemberSelectTree || e instanceof MethodInvocationTree || e instanceof ParenthesizedTree || e instanceof NewClassTree && ((NewClassTree) e).getClassBody() == null;
		}

		List<Object> atom(final ExpressionTree e) {
			return isAtom(e) ? range(e) : parts("(", range(e), ")");
		}

		/** The innermost class around a path. */
		TypeElement enclosingClass(final TreePath p) {
			TreePath x = p;
			while (x != null) {
				if (x.getLeaf() instanceof ClassTree) {
					final Element e = elementOf(x);
					return e instanceof TypeElement te ? te : null;
				}
				x = x.getParentPath();
			}
			return null;
		}

		/** The static type of the receiver of a call: the explicit one, or the innermost class for an implicit one. */
		TypeMirror receiverType(final MethodInvocationTree node, final TreePath cur) {
			if (node.getMethodSelect() instanceof MemberSelectTree ms) {
				return typeOf(sub(sub(cur, ms), ms.getExpression()));
			}
			final TypeElement c = enclosingClass(cur);
			return c == null ? null : c.asType();
		}

		boolean explicitSuper(final MethodInvocationTree node) {
			return node.getMethodSelect() instanceof MemberSelectTree ms && strip(ms.getExpression()) instanceof IdentifierTree id && id.getName().contentEquals("super");
		}

		boolean isThisOrImplicit(final MethodInvocationTree node) {
			if (!(node.getMethodSelect() instanceof MemberSelectTree ms)) {
				return true;
			}
			return strip(ms.getExpression()) instanceof IdentifierTree id && id.getName().contentEquals("this");
		}

		boolean isStatement(final TreePath cur) {
			final TreePath parent = cur.getParentPath();
			return parent != null && parent.getLeaf() instanceof ExpressionStatementTree;
		}

		/** The names of the variables visible at p (parameters and locals of the enclosing scopes, not fields). */
		private Set<String> visibleNames(final TreePath p) {
			final Set<String> out = new HashSet<>();
			Tree child = p.getLeaf();
			TreePath x = p.getParentPath();
			while (x != null) {
				final Tree t = x.getLeaf();
				if (t instanceof BlockTree b) {
					for (final Tree st : b.getStatements()) {
						if (st == child) {
							break;
						}
						if (st instanceof VariableTree vt) {
							out.add(vt.getName().toString());
						}
					}
				} else if (t instanceof LambdaExpressionTree l) {
					for (final VariableTree vt : l.getParameters()) {
						out.add(vt.getName().toString());
					}
				} else if (t instanceof MethodTree m) {
					for (final VariableTree vt : m.getParameters()) {
						out.add(vt.getName().toString());
					}
				} else if (t instanceof EnhancedForLoopTree f) {
					out.add(f.getVariable().getName().toString());
				} else if (t instanceof ForLoopTree f) {
					for (final StatementTree st : f.getInitializer()) {
						if (st instanceof VariableTree vt) {
							out.add(vt.getName().toString());
						}
					}
				} else if (t instanceof CatchTree c) {
					out.add(c.getParameter().getName().toString());
				}
				child = t;
				x = x.getParentPath();
			}
			return out;
		}

		/** A parameter name that hides no visible variable and no identifier of the extra text (the code the lambda holds). */
		String freeName(final String base, final TreePath p, final String extra) {
			final Set<String> visible = visibleNames(p);
			String name = base;
			int i = 2;
			while (visible.contains(name) || Pattern.compile("\\b" + Pattern.quote(name) + "\\b").matcher(extra).find()) {
				name = base + i++;
			}
			return name;
		}

		/** handleClose() of the old Dialog, or an override of it in a subclass. */
		boolean isHandleClose(final ExecutableElement ee) {
			if (!ee.getSimpleName().contentEquals("handleClose") || !ee.getParameters().isEmpty()) {
				return false;
			}
			final Element enc = ee.getEnclosingElement();
			return enc instanceof TypeElement te && this.env.isSub(te.asType(), DIALOG);
		}

		// ------------------------------------------------------------------ declarations

		@Override
		public Void visitClass(final ClassTree node, final Void p) {
			try {
				handleClass(node, getCurrentPath());
			} catch (final RuntimeException e) {
				undecided(start(node), "class " + node.getSimpleName(), "tool error: " + e, "port by hand");
			}
			return super.visitClass(node, p);
		}

		private void handleClass(final ClassTree node, final TreePath cur) {
			final Element e = elementOf(cur);
			if (!(e instanceof TypeElement te) || node.getExtendsClause() == null) {
				return;
			}
			final TypeMirror superType = typeOf(sub(cur, node.getExtendsClause()));
			final String superFqn = superType == null ? "" : String.valueOf(this.env.types.erasure(superType));
			final int pos = start(node.getExtendsClause());
			if (superFqn.equals(DIALOG)) {
				note(pos, "class " + node.getSimpleName() + " extends Dialog", "a dialog is as large as its content now (a content with grow() gets 80% of the window, an explicit size is kept)", "check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if the content alone is too small");
			}
			if (superFqn.equals(NOTIFICATIONS)) {
				note(pos, "class " + node.getSimpleName() + " extends NotificationManager", "show(Toast), remove(Toast) and closeAll() are the abstract methods now; show(type, title, text) builds the toast", "port the class by hand (DefaultNotificationManager is the model)");
			}
		}

		@Override
		public Void visitMethod(final MethodTree node, final Void p) {
			try {
				handleMethodDecl(node, getCurrentPath());
			} catch (final RuntimeException e) {
				undecided(start(node), snippet(start(node), start(node) + 60), "tool error: " + e, "port by hand");
			}
			return super.visitMethod(node, p);
		}

		private void handleMethodDecl(final MethodTree node, final TreePath cur) {
			final Element me = elementOf(cur);
			if (!(me instanceof ExecutableElement ee) || ee.getKind() != ElementKind.METHOD || ee.getModifiers().contains(Modifier.STATIC)) {
				return;
			}
			final TypeElement owner = (TypeElement) ee.getEnclosingElement();
			if (owner.getQualifiedName().toString().startsWith(EWOL)) {
				return;
			}
			final String name = node.getName().toString();
			if (name.equals("handleClose") && node.getParameters().isEmpty() && this.env.isSub(owner.asType(), DIALOG)) {
				final int nameAt = this.text.indexOf("handleClose", node.getReturnType() == null ? start(node) : end(node.getReturnType()));
				final int from = start(node.getModifiers()) < 0 ? nameAt : start(node.getModifiers());
				final String header = this.text.substring(from, nameAt);
				final int prot = indexOfWord(header, "protected");
				if (prot >= 0) {
					addEdit(new Edit(from + prot, nameAt + "handleClose".length(), "handleClose-override->cancel", parts("public", rangeOf(from + prot + "protected".length(), nameAt), "cancel")));
				} else {
					addEdit(new Edit(nameAt, nameAt + "handleClose".length(), "handleClose-override->cancel", parts("cancel")));
				}
				return;
			}
			for (final Map.Entry<String, String> g : GONE_OVERRIDES.entrySet()) {
				final String cls = g.getKey().substring(0, g.getKey().indexOf('.'));
				final String m = g.getKey().substring(g.getKey().indexOf('.') + 1);
				if (m.equals(name) && this.env.isSub(owner.asType(), EWOL + (cls.equals("Dialog") || cls.equals("Window") ? "widget." : "widget.meta.") + cls)) {
					undecided(start(node), snippet(start(node), node.getBody() == null ? end(node) : start(node.getBody())), "overrides " + g.getKey() + ", which is gone", g.getValue());
					return;
				}
			}
		}

		private int indexOfWord(final String s, final String word) {
			final java.util.regex.Matcher m = Pattern.compile("\\b" + word + "\\b").matcher(s);
			return m.find() ? m.start() : -1;
		}

		private List<Object> rangeOf(final int s, final int e) {
			final List<Object> l = new ArrayList<>();
			l.add(new int[] { s, e });
			return l;
		}

		// ------------------------------------------------------------------ calls

		@Override
		public Void visitMethodInvocation(final MethodInvocationTree node, final Void p) {
			try {
				handleInvocation(node, getCurrentPath());
			} catch (final RuntimeException e) {
				undecided(start(node), snippet(node), "tool error: " + e, "port by hand");
			}
			return super.visitMethodInvocation(node, p);
		}

		private void rename(final MethodInvocationTree node, final String oldName, final String newName, final String rule) {
			final int ns = nameStart(node);
			addEdit(new Edit(ns, ns + oldName.length(), rule, parts(newName)));
		}

		private void handleInvocation(final MethodInvocationTree node, final TreePath cur) {
			final ExpressionTree sel = node.getMethodSelect();
			final Element me = elementOf(sub(cur, sel));
			if (!(me instanceof ExecutableElement ee)) {
				return;
			}
			final String name = ee.getSimpleName().toString();
			final int arity = node.getArguments().size();
			if (isHandleClose(ee)) {
				if (explicitSuper(node)) {
					addEdit(new Edit(start(node), end(node), "super.handleClose->close", parts("close()")));
				} else {
					rename(node, name, "cancel", "handleClose->cancel");
				}
				return;
			}
			final String dfq = declFqn(ee);
			if (!dfq.startsWith(EWOL)) {
				return;
			}
			final String key = classKey((TypeElement) ee.getEnclosingElement(), name, arity);
			if (key.equals("Window.popUpWidgetPush/1")) {
				popUpWidgetPush(node, cur);
				return;
			}
			if (key.equals("Window.pushPopup/1")) {
				if (isStatement(cur)) {
					rename(node, name, "showPopup", "rename.pushPopup->showPopup");
				} else {
					undecided(start(node), snippet(node), "Window.pushPopup is gone", "call showPopup(widget) (or overlay.show(window)) as a statement");
				}
				return;
			}
			if ((name.equals("setDefaultButton") || name.equals("defaultButton")) && arity == 1 && this.env.isSub(dfqType(dfq), DIALOG)) {
				defaultButton(node, cur, name);
				return;
			}
			if ((name.equals("setDialogSize") || name.equals("dialogSize")) && arity == 4 && this.env.isSub(dfqType(dfq), DIALOG)) {
				final List<? extends ExpressionTree> a = node.getArguments();
				addEdit(new Edit(nameStart(node), end(node), "dialogSize->minSize.maxSize", parts("minSize(", range(a.get(0)), ", ", range(a.get(1)), ").maxSize(", range(a.get(2)), ", ", range(a.get(3)), ")")));
				return;
			}
			if (name.equals("onClose") && arity == 1 && isRunnableParam(ee) && (this.env.isSub(dfqType(dfq), DIALOG) || dfq.equals(MENU_POPUP) || dfq.equals(SELECT_POPUP) || dfq.equals(POPOVER))) {
				onClose(node, cur);
				return;
			}
			if ((name.equals("autoDestroy") || name.equals("destroy")) && arity == 0) {
				final TypeMirror rt = receiverType(node, cur);
				if (this.env.isOverlay(rt)) {
					if (explicitSuper(node)) {
						undecided(start(node), snippet(node), "super." + name + "() on an overlay", "an overlay closes with close(); port the override by hand");
					} else {
						rename(node, name, "close", "autoDestroy->close");
					}
				}
				return;
			}
			if (key.equals("NotificationManager.dismiss/1")) {
				addEdit(new Edit(start(node), end(node), "dismiss(toast)->toast.close()", parts(atom(node.getArguments().get(0)), ".close()")));
				return;
			}
			if (dfq.equals(DIALOG) && name.equals("create") && arity == 0 && ee.getModifiers().contains(Modifier.STATIC) && !chainHasSize(cur)) {
				note(start(node), snippet(node), "a dialog is as large as its content now (a content with grow() gets 80% of the window)", "check its size; give one with size(w, h), sizePercent(w, h) or minWidth(w) if needed");
				return;
			}
			final String to = RENAMES.get(key);
			if (to != null) {
				rename(node, name, to, "rename." + name + "->" + to);
			}
		}

		/**
		 * "Class.method/arity" for the tables: the declaring class, or the first ewol superclass of it that the tables
		 * know (DefaultNotificationManager.showToast is NotificationManager.showToast).
		 */
		String classKey(final TypeElement decl, final String name, final int arity) {
			TypeElement t = decl;
			while (t != null && t.getQualifiedName().toString().startsWith(EWOL)) {
				final String key = t.getSimpleName() + "." + name + "/" + arity;
				if (RENAMES.containsKey(key) || KNOWN_KEYS.contains(key)) {
					return key;
				}
				final TypeMirror sup = t.getSuperclass();
				t = sup.getKind() == TypeKind.DECLARED ? (TypeElement) this.env.types.asElement(sup) : null;
			}
			return decl.getSimpleName() + "." + name + "/" + arity;
		}

		TypeMirror dfqType(final String dfq) {
			final TypeElement te = this.env.te(dfq);
			return te == null ? null : te.asType();
		}

		boolean isRunnableParam(final ExecutableElement ee) {
			return String.valueOf(this.env.types.erasure(ee.getParameters().get(0).asType())).equals("java.lang.Runnable");
		}

		/** A size call (dialogSize, dialogSizePercent, minSize...) on the chain a Dialog.create() starts. */
		boolean chainHasSize(final TreePath createPath) {
			TreePath x = createPath.getParentPath();
			while (x != null && (x.getLeaf() instanceof MemberSelectTree || x.getLeaf() instanceof MethodInvocationTree)) {
				if (x.getLeaf() instanceof MemberSelectTree ms) {
					final String n = ms.getIdentifier().toString();
					if (n.startsWith("dialogSize") || n.startsWith("minSize") || n.startsWith("minWidth") || n.startsWith("minHeight") || n.startsWith("size") || n.equals("width") || n.equals("height") || n.endsWith("Percent")) {
						return true;
					}
				}
				x = x.getParentPath();
			}
			return false;
		}

		private void popUpWidgetPush(final MethodInvocationTree node, final TreePath cur) {
			final ExpressionTree arg = node.getArguments().get(0);
			final TypeMirror at = typeOf(sub(cur, arg));
			final boolean overlay = this.env.isOverlay(at);
			if (node.getMethodSelect() instanceof MemberSelectTree ms) {
				if (overlay) {
					addEdit(new Edit(start(node), end(node), "popUpWidgetPush->show(window)", parts(atom(arg), ".show(", range(ms.getExpression()), ")")));
				} else {
					rename(node, "popUpWidgetPush", "showPopup", "popUpWidgetPush->showPopup");
				}
				return;
			}
			final TypeElement here = enclosingClass(cur);
			if (overlay && here != null && this.env.isSub(here.asType(), WINDOW)) {
				addEdit(new Edit(start(node), end(node), "popUpWidgetPush->show(window)", parts(atom(arg), ".show(this)")));
			} else {
				rename(node, "popUpWidgetPush", "showPopup", "popUpWidgetPush->showPopup");
			}
		}

		private void defaultButton(final MethodInvocationTree node, final TreePath cur, final String name) {
			final TypeElement here = enclosingClass(cur);
			final TypeMirror rt = receiverType(node, cur);
			final boolean own = here != null && this.env.isSub(here.asType(), DIALOG) && rt != null && this.env.types.isSubtype(this.env.types.erasure(rt), this.env.types.erasure(here.asType()));
			if (!own) {
				undecided(start(node), snippet(node), "Dialog." + name + " is gone and setPrimaryButton(Button) is protected", "build the button with dialog.primaryButton(label, action) (Enter presses it), or confirmButton(label) to rename the one of Dialog.confirm");
				return;
			}
			if (name.equals("defaultButton") && !isStatement(cur)) {
				undecided(start(node), snippet(node), "Dialog.defaultButton(b) in a chain: setPrimaryButton(b) returns nothing", "call setPrimaryButton(b) as a statement, or use primaryButton(label, action)");
				return;
			}
			rename(node, name, "setPrimaryButton", "defaultButton->setPrimaryButton");
		}

		private void onClose(final MethodInvocationTree node, final TreePath cur) {
			final ExpressionTree arg0 = node.getArguments().get(0);
			final ExpressionTree arg = strip(arg0);
			final TreePath argPath = sub(cur, arg0);
			if (arg instanceof LambdaExpressionTree lam) {
				if (!lam.getParameters().isEmpty()) {
					return;
				}
				final String n = freeName("result", argPath, src(lam.getBody()));
				addEdit(new Edit(start(lam), start(lam.getBody()), "onClose(Runnable)->onClose(result)", parts(n + " -> ")));
				return;
			}
			if (arg instanceof MemberReferenceTree mr) {
				if (mr.getMode() != MemberReferenceTree.ReferenceMode.INVOKE) {
					undecided(start(node), snippet(node), "onClose takes a Consumer<CloseResult> now", "write result -> ... by hand");
					return;
				}
				final String n = freeName("result", argPath, src(mr));
				addEdit(new Edit(start(mr), end(mr), "onClose(Runnable)->onClose(result)", parts(n + " -> ", range(mr.getQualifierExpression()), "." + mr.getName() + "()")));
				return;
			}
			final String n = freeName("result", argPath, src(arg0));
			addEdit(new Edit(start(arg0), end(arg0), "onClose(Runnable)->onClose(result)", parts(n + " -> ", atom(arg0), ".run()")));
		}

		// ------------------------------------------------------------------ member references

		@Override
		public Void visitMemberReference(final MemberReferenceTree node, final Void p) {
			try {
				handleMemberReference(node, getCurrentPath());
			} catch (final RuntimeException e) {
				undecided(start(node), snippet(node), "tool error: " + e, "port by hand");
			}
			return super.visitMemberReference(node, p);
		}

		/** A method reference to a renamed method: `this::popUpWidgetPop`, `dialog::destroy`, `this::handleClose`. */
		private void handleMemberReference(final MemberReferenceTree node, final TreePath cur) {
			final Element e = elementOf(cur);
			if (!(e instanceof ExecutableElement ee) || node.getMode() != MemberReferenceTree.ReferenceMode.INVOKE) {
				return;
			}
			final String name = ee.getSimpleName().toString();
			final int nameAt = end(node) - node.getName().length();
			if (isHandleClose(ee)) {
				addEdit(new Edit(nameAt, end(node), "handleClose->cancel", parts("cancel")));
				return;
			}
			if (!declFqn(ee).startsWith(EWOL)) {
				return;
			}
			final String key = classKey((TypeElement) ee.getEnclosingElement(), name, ee.getParameters().size());
			if (key.equals("Window.popUpWidgetPush/1")) {
				addEdit(new Edit(nameAt, end(node), "popUpWidgetPush->showPopup", parts("showPopup")));
				return;
			}
			if ((name.equals("autoDestroy") || name.equals("destroy")) && ee.getParameters().isEmpty()) {
				final TypeMirror qt = typeOf(sub(cur, node.getQualifierExpression()));
				if (this.env.isOverlay(qt)) {
					addEdit(new Edit(nameAt, end(node), "autoDestroy->close", parts("close")));
				}
				return;
			}
			final String to = RENAMES.get(key);
			if (to != null) {
				addEdit(new Edit(nameAt, end(node), "rename." + name + "->" + to, parts(to)));
				return;
			}
			if (KNOWN_KEYS.contains(key) || name.equals("setDefaultButton") || name.equals("defaultButton") || name.equals("setDialogSize") || name.equals("dialogSize")) {
				undecided(start(node), snippet(node), "a method reference to " + simpleName(declFqn(ee)) + "." + name + ", which is gone", "write the lambda by hand with the new call");
			}
		}

		// ------------------------------------------------------------------ type uses and constants

		@Override
		public Void visitIdentifier(final IdentifierTree node, final Void p) {
			try {
				checkName(node, getCurrentPath(), start(node));
			} catch (final RuntimeException e) {
				// a reference that cannot be resolved
			}
			return super.visitIdentifier(node, p);
		}

		@Override
		public Void visitMemberSelect(final MemberSelectTree node, final Void p) {
			try {
				checkName(node, getCurrentPath(), end(node) - node.getIdentifier().length());
			} catch (final RuntimeException e) {
				// a reference that cannot be resolved
			}
			return super.visitMemberSelect(node, p);
		}

		/** A use of the MenuPopup type, or of a constant of the old overlays; nameAt: where its last name starts. */
		private void checkName(final ExpressionTree node, final TreePath cur, final int nameAt) {
			final Element el = elementOf(cur);
			if (el == null || nameAt < 0) {
				return;
			}
			if (el instanceof TypeElement te && te.getQualifiedName().contentEquals(MENU_POPUP)) {
				if (!this.renamedTypeAt.add(nameAt)) {
					return;
				}
				if (this.menuClash != null) {
					undecided(nameAt, snippet(node), "MenuPopup is Menu now, but " + this.menuClash, "use org.atriasoft.ewol.widget.menu.Menu (fully qualified)");
					return;
				}
				addEdit(new Edit(nameAt, nameAt + "MenuPopup".length(), "type.MenuPopup->Menu", parts("Menu")));
				return;
			}
			if (el instanceof VariableElement ve && ve.getKind() == ElementKind.FIELD && ve.getModifiers().contains(Modifier.STATIC)) {
				final String owner = declFqn(ve);
				final String field = ve.getSimpleName().toString();
				if ((owner.equals(FILE_CHOOSER) || owner.equals(COLOR_DIALOG)) && field.equals("VALIDATE")) {
					addEdit(new Edit(nameAt, nameAt + field.length(), "constant.VALIDATE->CONFIRM", parts("CONFIRM")));
				} else if ((owner.equals(FILE_CHOOSER) || owner.equals(COLOR_DIALOG)) && field.equals("CANCEL")) {
					undecided(nameAt, snippet(node), simpleName(owner) + ".CANCEL is gone", "dialog.onCancel(listener), or subscribe(Popup.CLOSE, result -> ...) and test CloseResult.CANCELLED");
				} else if ((owner.equals(DIALOG) || owner.equals(MENU_POPUP) || owner.equals(SELECT_POPUP) || owner.equals(POPOVER)) && field.equals("CLOSE")) {
					note(nameAt, snippet(node), simpleName(owner) + ".CLOSE carries a CloseResult now (it was Void)", "a listener typed Void breaks: prefer onClose(result -> ...)");
				}
			}
		}

		@Override
		public Void visitLiteral(final LiteralTree node, final Void p) {
			if (node.getValue() instanceof String s && s.equals("MenuPopup.frame")) {
				addEdit(new Edit(start(node), end(node), "theme-key.MenuPopup.frame->Menu.frame", parts("\"Menu.frame\"")));
			}
			return super.visitLiteral(node, p);
		}

		// ------------------------------------------------------------------ edit application

		private String apply() {
			final List<Edit> sorted = new ArrayList<>(this.edits);
			sorted.sort(Comparator.<Edit>comparingInt(e -> e.start).thenComparing(Comparator.<Edit>comparingInt(e -> e.end).reversed()));
			final List<Edit> top = new ArrayList<>();
			final List<Edit> stack = new ArrayList<>();
			for (final Edit e : sorted) {
				while (!stack.isEmpty() && stack.get(stack.size() - 1).end <= e.start) {
					stack.remove(stack.size() - 1);
				}
				if (stack.isEmpty()) {
					top.add(e);
					stack.add(e);
				} else {
					final Edit t = stack.get(stack.size() - 1);
					if (e.end <= t.end) {
						t.children.add(e);
						stack.add(e);
					} else {
						MigrateOverlays.this.conflicts++;
						undecided(e.start, snippet(e.start, e.end), "overlapping edits (" + e.rule + " vs " + t.rule + ")", "port by hand");
					}
				}
			}
			for (final Edit e : sorted) {
				if (e.site != null) {
					final List<Edit> one = new ArrayList<>();
					one.add(e);
					final String r = renderRange(e.start, e.end, one).replaceAll("\\s+", " ").trim();
					e.site.suggestion = r.length() > 160 ? r.substring(0, 157) + "..." : r;
				}
			}
			return renderRange(0, this.text.length(), top);
		}

		private String renderRange(final int s, final int e, final List<Edit> inRange) {
			final StringBuilder out = new StringBuilder();
			int pos = s;
			for (final Edit ed : inRange) {
				if (ed.start < pos) {
					continue;
				}
				out.append(this.text, pos, ed.start);
				for (final Object part : ed.parts) {
					if (part instanceof String str) {
						out.append(str);
					} else {
						final int[] r = (int[]) part;
						final List<Edit> inner = new ArrayList<>();
						for (final Edit c : ed.children) {
							if (c.start >= r[0] && c.end <= r[1]) {
								inner.add(c);
							}
						}
						out.append(renderRange(r[0], r[1], directChildren(inner)));
					}
				}
				pos = ed.end;
			}
			out.append(this.text, pos, e);
			return out.toString();
		}

		/** Keep only the outermost edits of a list sorted by position. */
		private List<Edit> directChildren(final List<Edit> l) {
			final List<Edit> sorted = new ArrayList<>(l);
			sorted.sort(Comparator.<Edit>comparingInt(c -> c.start).thenComparing(Comparator.<Edit>comparingInt(c -> c.end).reversed()));
			final List<Edit> out = new ArrayList<>();
			int lastEnd = -1;
			for (final Edit c : sorted) {
				if (c.start >= lastEnd) {
					out.add(c);
					lastEnd = c.end;
				}
			}
			return out;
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
			w.println("# Overlays migration report");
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
				w.println("| " + e.getKey() + " | " + e.getValue() + " |");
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
