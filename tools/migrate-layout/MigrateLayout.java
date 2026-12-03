/*
 * MigrateLayout: context-aware source migration for the ewol "layout and units" API change.
 *
 * ============================================================================================
 * README
 * ============================================================================================
 *
 * What it does
 * ------------
 * It rewrites Java sources written against the OLD ewol layout API (expand / fill / gravity /
 * Dimension2f sizes / DimensionInsets ...) to the NEW one (grow / stretch / align / float sizes /
 * Insets ...). It does not use regular expressions on the source: the sources are parsed AND
 * ATTRIBUTED with the JDK compiler API (javax.tools + com.sun.source) against the old ewol
 * classes, so every decision uses real types and symbols. A call is migrated only when its
 * method symbol belongs to org.atriasoft.ewol.* and its owner is a subtype of
 * org.atriasoft.ewol.widget.Widget (unrelated gravity() / fill() calls on other types are left
 * alone). The edits are textual replacements computed from the tree positions, so the
 * formatting of the rest of the file is kept.
 *
 * Usage
 * -----
 *   migrate-layout.sh --src DIR [--src DIR...] [--sourcepath DIR...] --classpath FILE
 *                     --report FILE [--exclude SUFFIX...] [--keep-button-expand]
 *                     [--dry-run] [--base DIR] [--batch N]
 *
 *   --src DIR              source root to REWRITE (repeatable). They are also on the source path.
 *   --sourcepath DIR       source root read only (repeatable).
 *   --classpath FILE       file holding a classpath (':' separated) of the OLD API: ewol classes
 *                          (jar or target/classes) and every dependency. When the ewol sources
 *                          themselves are in --src, do not put an ewol jar in it.
 *   --report FILE          markdown report to write.
 *   --exclude SUFFIX       a path suffix (repeatable, e.g. widget/Widget.java): the file is read for
 *                          symbols but never rewritten.
 *   --keep-button-expand   a Button without explicit expand gets its old default (true,true)
 *                          translated (grow + stretch), so its look stays the same.
 *   --dry-run              compute and report, write nothing.
 *   --base DIR             report paths relative to DIR (default: the current directory).
 *   --batch N              number of files attributed per javac task (default 50, keeps memory low).
 *
 * The blocks between "// BEGIN fluent overrides" and "// END fluent overrides" are never touched.
 * Run it with `java -Xmx512m` (the wrapper does) and prefix it with `lourd -c`.
 *
 * Translation (see the task description of the API change for the model)
 * ---------------------------------------------------------------------
 * 1. expand / fill: a "subject" is the widget a call applies to (a variable or field, the
 *    implicit or explicit this, a fluent chain merged with the variable it is assigned to, the
 *    result of a private helper method). Its parent comes from the attach calls of the same file
 *    (add, subWidgetAdd*, setSubWidget, child, content, footer, first/second, Row.of ...), the
 *    axis of a LinearLayout from DisplayMode (constructor, setMode, super(...), factories) or from
 *    its type (Row, MenuBar, NumberField: horizontal; Column: vertical). Per subject and per
 *    straight-line block, the explicit expand/fill values are folded, the old default of the type
 *    completes the unset axes, and the result is translated to grow()/stretch() by the rules in
 *    the constants GROW_* / STRETCH_* below; only what differs from the NEW default of the type
 *    is emitted, at the first old call, and the other old calls are deleted. Only axes the old
 *    code set explicitly produce output. An unknown parent is decidable only if the horizontal
 *    and the vertical reading give the same output (symmetric values). Anything else is UNDECIDED
 *    and the code is left as it is.
 * 2. gravity / setGravity / getGravity and the type Gravity become align / setAlign / getAlign
 *    and Alignment; lockExpand is deleted; minSize / maxSize / setMinSize ... with a literal
 *    Dimension2f become minSize(a, b) (POURCENT: widthPercent + heightPercent); minSizePixel*
 *    become minSize / minWidth / minHeight; setNoMinSize becomes clearMinSize.
 * 3. LinearLayout border / setBorderSize become padding / setPadding; Box-family DimensionInsets
 *    and DimensionBorderRadius accessors become the float forms; Grid calls are swapped to
 *    (widget, row, column); Icon / Image Dimension2f setters become float setters.
 * 4. Reads of removed API (canExpand, getExpand, getMinSize, propertyExpand ...) are only
 *    reported. Imports are fixed (Alignment / Insets added, dead ones removed).
 *
 * Assumptions made where the new API description is silent
 * --------------------------------------------------------
 * - Image.setImageSize(D) becomes imageSize(w, h); Image.setBorder(D) and border(D) become
 *   border(a); Grid.border(Vector2f) / setBorderSize(Vector2f) become padding(a) when both
 *   components are the same text; Grid.subWidgetRemove(col, row) becomes removeAt(row, col).
 * - A maxSize built from Vector2f.MAX_VALUE becomes clearMaxSize(). A 0 in a maxSize (no limit
 *   for the old layouts, a real 0 now) drops that axis: maxSize(0, 50) becomes maxHeight(50).
 * - Statement forms use the fluent method as a statement (w.minSize(a, b);), except for
 *   grow/stretch where the setters are used (w.setGrow(1); w.setStretch(true);).
 *
 * Known limits
 * ------------
 * - Parents are searched in the same compilation unit only (a field attached from another file
 *   has an unknown parent).
 * - Values are folded per straight-line block: calls in different blocks of a method are
 *   translated independently.
 * - A "fluent step" (a call on a widget that returns the same widget) is recognized from types
 *   and names (get*, find*, create* ... are not steps).
 * - Non-constant arguments are never evaluated (a static final Vector2b field is not followed).
 * - Widgets handed to a helper method of the project (a static section(...), row(...) that calls
 *   Row.of(...) inside) are not followed through the helper: their parent is "unknown", so only
 *   symmetric expand/fill values are translated. The same goes for a LinearLayout received as a
 *   parameter (its axis is unknown).
 * - The minimum and the maximum percent set on the same widget collapse to one widthPercent /
 *   heightPercent pair when they are equal, and are reported otherwise.
 * - When a widget has layout calls in several blocks or methods, each group is translated on its
 *   own and the explicit values are always emitted (grow(0) / stretch(false) included); calls in
 *   nested blocks (an "if" and the code around it) are UNDECIDED.
 * ============================================================================================
 */

import com.sun.source.tree.ArrayAccessTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.CaseTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.ReturnTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.TypeCastTree;
import com.sun.source.tree.VariableTree;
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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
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

public final class MigrateLayout {

	// ===========================================================================================
	// Tables (by fully qualified OLD class name, matched through the supertypes of the static type)
	// ===========================================================================================

	private static final String P_WIDGET = "org.atriasoft.ewol.widget.";
	private static final String WIDGET = P_WIDGET + "Widget";
	private static final String LINEAR = P_WIDGET + "LinearLayout";
	private static final String ROW = P_WIDGET + "Row";
	private static final String COLUMN = P_WIDGET + "Column";
	private static final String MENUBAR = P_WIDGET + "menu.MenuBar";
	private static final String NUMBERFIELD = P_WIDGET + "NumberField";
	private static final String RADIOGROUP = P_WIDGET + "RadioGroup";
	private static final String SECTION = P_WIDGET + "Section";
	private static final String DIALOG = P_WIDGET + "Dialog";
	private static final String SCROLLVIEW = P_WIDGET + "ScrollView";
	private static final String SCROLLABLE = P_WIDGET + "ScrollableWidget";
	private static final String BOX = P_WIDGET + "Box";
	private static final String BUTTON = P_WIDGET + "Button";
	private static final String SPACER = P_WIDGET + "Spacer";
	private static final String GRID = P_WIDGET + "Grid";
	private static final String ICON = P_WIDGET + "Icon";
	private static final String IMAGE = P_WIDGET + "Image";
	private static final String GRAVITY = "org.atriasoft.ewol.Gravity";
	private static final String DISPLAYMODE = LINEAR + ".DisplayMode";
	private static final String ETK = "org.atriasoft.etk.";
	private static final String DIM2F = ETK + "Dimension2f";
	private static final String DIMINSETS = ETK + "DimensionInsets";
	private static final String DIMRADIUS = ETK + "DimensionBorderRadius";
	private static final String DISTANCE = ETK + "Distance";
	private static final String INSETS = ETK + "Insets";
	private static final String BORDERRADIUS = ETK + "BorderRadius";
	private static final String VECTOR2B = ETK + "math.Vector2b";
	private static final String VECTOR2F = ETK + "math.Vector2f";
	private static final String ALIGNMENT_FQN = P_WIDGET + "Alignment";

	/** New default of stretch, by old class name: the first class found going up the supertypes decides. */
	private static final Map<String, Boolean> STRETCH_DEFAULT = new LinkedHashMap<>();
	/** New default of grow (1 or 0), same lookup. */
	private static final Map<String, Float> GROW_DEFAULT = new LinkedHashMap<>();
	/** Old containers: always use the whole size they get (so "fill" is implied). */
	private static final Set<String> OLD_CONTAINERS = new LinkedHashSet<>();
	/** Old default expand=(true,true) and fill=(true,true). */
	private static final Set<String> OLD_EXPAND_FILL_TRUE = new LinkedHashSet<>();

	static {
		STRETCH_DEFAULT.put(NUMBERFIELD, Boolean.FALSE);
		STRETCH_DEFAULT.put(RADIOGROUP, Boolean.FALSE);
		for (final String s : new String[] { LINEAR, ROW, COLUMN, MENUBAR, P_WIDGET + "Stack", GRID, P_WIDGET + "SplitPane", P_WIDGET + "Switcher", SECTION, SCROLLVIEW, SCROLLABLE, P_WIDGET + "AbstractCellList", P_WIDGET + "TreeView",
				P_WIDGET + "meta.filechooser.FileList", P_WIDGET + "meta.filechooser.PlacesList", P_WIDGET + "meta.SelectList" }) {
			STRETCH_DEFAULT.put(s, Boolean.TRUE);
		}
		GROW_DEFAULT.put(SCROLLVIEW, 1.0f);
		GROW_DEFAULT.put(SCROLLABLE, 1.0f);
		GROW_DEFAULT.put(P_WIDGET + "AbstractCellList", 1.0f);
		GROW_DEFAULT.put(P_WIDGET + "TreeView", 1.0f);
		GROW_DEFAULT.put(P_WIDGET + "meta.filechooser.FileList", 1.0f);
		GROW_DEFAULT.put(P_WIDGET + "meta.filechooser.PlacesList", 1.0f);
		GROW_DEFAULT.put(P_WIDGET + "meta.SelectList", 1.0f);
		for (final String s : new String[] { LINEAR, P_WIDGET + "Stack", GRID, P_WIDGET + "SplitPane", P_WIDGET + "Switcher", SCROLLVIEW, SCROLLABLE }) {
			OLD_CONTAINERS.add(s);
		}
		OLD_EXPAND_FILL_TRUE.add(BUTTON);
	}

	/** Method names that attach a child widget to the receiver (the children are the Widget arguments). */
	private static final Set<String> ATTACH_NAMES = new HashSet<>(Arrays.asList("subWidgetAdd", "subWidgetAddBack", "subWidgetAddEnd", "subWidgetAddFront", "subWidgetAddStart", "add", "setSubWidget", "child", "content", "setContentWidget",
			"setContent", "footer", "addFooterWidget", "subWidgetReplace", "first", "second", "left", "right", "top", "bottom", "setFirstWidget", "setSecondWidget", "addRadioWidget", "addChildWidget", "setChildWidget"));

	private static final Set<String> EXPAND_FILL_NAMES = new HashSet<>(Arrays.asList("expand", "expandX", "expandY", "setExpand", "expandIfFree", "expandIfFreeX", "expandIfFreeY", "setExpandIfFree", "fill", "fillX", "fillY", "setFill"));

	private static final Set<String> READ_NAMES = new HashSet<>(Arrays.asList("canExpand", "canFill", "canExpandIfFree", "getExpand", "getFill", "getExpandIfFree", "getLockExpand", "getMinSize", "getMaxSize", "getBorderSize", "getColSize",
			"getRowSize", "getIconSize", "getImageSize"));

	private static final Set<String> REMOVED_FIELD_NAMES = new HashSet<>(Arrays.asList("propertyExpand", "propertyExpandIfFree", "propertyFill", "propertyGravity", "propertyMinSize", "propertyMaxSize", "propertyBorderSize", "propertyLockExpand"));
	private static final Set<String> REMOVED_FIELD_TYPES = new HashSet<>(Arrays.asList(DIM2F, DIMINSETS, DIMRADIUS, GRAVITY));

	private static final Set<String> ALIGN_NAMES = new HashSet<>(Arrays.asList("TOP_LEFT", "TOP", "TOP_RIGHT", "LEFT", "CENTER", "RIGHT", "BOTTOM_LEFT", "BOTTOM", "BOTTOM_RIGHT"));

	/** Imports removed when they are no longer referenced (Gravity is always removed). */
	private static final List<String> REMOVABLE_IMPORTS = Arrays.asList("Vector2b", "Gravity", "Dimension2f", "Distance", "DimensionInsets", "DimensionBorderRadius");

	private enum Axis {
		H, V, NONE, SCROLL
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
		boolean keepButtonExpand = false;
		boolean dryRun = false;
		int batch = 50;
	}

	private static final class Site {
		final String path;
		final int line;
		final String old;
		final String reason;
		final String suggestion;
		final boolean note;

		Site(final String path, final int line, final String old, final String reason, final String suggestion, final boolean note) {
			this.path = path;
			this.line = line;
			this.old = old;
			this.reason = reason;
			this.suggestion = suggestion;
			this.note = note;
		}
	}

	/** A textual edit: replace [start, end) by parts (a String, or an int[2] range of the source rendered with its inner edits). */
	private static final class Edit {
		final int start;
		final int end;
		final List<Object> parts = new ArrayList<>();
		final String rule;
		final List<Edit> children = new ArrayList<>();
		MethodInvocationTree delCall = null;
		TreePath delPath = null;

		Edit(final int start, final int end, final String rule, final Object... parts) {
			this.start = start;
			this.end = end;
			this.rule = rule;
			this.parts.addAll(Arrays.asList(parts));
		}
	}

	private static final class Out {
		Boolean grow = null;
		Boolean stretch = null;

		boolean isEmpty() {
			return this.grow == null && this.stretch == null;
		}

		boolean sameAs(final Out o) {
			return java.util.Objects.equals(this.grow, o.grow) && java.util.Objects.equals(this.stretch, o.stretch);
		}
	}

	/** Result of the parsing of an inline Dimension2f: the two components as parts. */
	private static final class Dim2 {
		List<Object> a = null;
		List<Object> b = null;
		String aText = null;
		String bText = null;
		String unit = null;
		boolean maxValue = false;
		String failure = null;
	}

	/** Result of the parsing of an inline DimensionInsets / DimensionBorderRadius. */
	private static final class Quad {
		final List<List<Object>> values = new ArrayList<>();
		final List<String> texts = new ArrayList<>();
		String failure = null;
	}

	private static final class Subject {
		Subject up = null;
		Object key = null;
		TypeMirror declType = null;
		final List<TypeMirror> creationTypes = new ArrayList<>();
		final Set<Axis> modes = new LinkedHashSet<>();
		boolean knownOrigin = false;
		boolean flexSpacer = false;
		boolean hasGravityTop = false;
		boolean isThis = false;
		int anchorPos = Integer.MAX_VALUE;
		int anchorEnd = -1;
		Tree anchorTree = null;
		int creationPos = Integer.MAX_VALUE;
		Tree creationTree = null;
		boolean gridSeen = false;

		Subject find() {
			Subject s = this;
			while (s.up != null) {
				s = s.up;
			}
			return s;
		}
	}

	private static final class LayoutEvent {
		Subject subject;
		MethodInvocationTree call;
		TreePath path;
		String name;
		int nameStart;
		Boolean ex = null;
		Boolean ey = null;
		Boolean fx = null;
		Boolean fy = null;
		boolean nonConstant = false;
		Tree body;
		Tree block;
	}

	private static final class Attach {
		Subject child;
		Subject parent;
		TypeMirror parentType;
		String method;
	}

	private record GroupKey(Subject subject, Tree body, Tree block) {
	}

	// ===========================================================================================
	// Global state
	// ===========================================================================================

	private final Options options;
	private final Map<String, Set<Axis>> classModes = new HashMap<>();
	private final List<Site> sites = new ArrayList<>();
	private final Map<String, Integer> counts = new TreeMap<>();
	private final Map<Path, String> newTexts = new LinkedHashMap<>();
	private final List<String> diagnostics = new ArrayList<>();
	private int errorCount = 0;
	private int filesScanned = 0;
	private int filesExcluded = 0;
	private int buttonsTotal = 0;
	private int buttonsNoExpand = 0;
	private int buttonsKept = 0;
	private int gridsTotal = 0;
	private int gridsNoTop = 0;
	private int percentRewrites = 0;
	private int conflicts = 0;

	private MigrateLayout(final Options options) {
		this.options = options;
	}

	private void count(final String rule) {
		this.counts.merge(rule, 1, Integer::sum);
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
			case "--keep-button-expand":
				o.keepButtonExpand = true;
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
			System.err.println("usage: --src DIR... [--sourcepath DIR...] --classpath FILE --report FILE [--exclude SUFFIX...] [--keep-button-expand] [--dry-run] [--base DIR] [--batch N]");
			System.exit(2);
		}
		new MigrateLayout(o).run();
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
		prescanClassModes(compiler, files);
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
		System.err.println("done: " + this.newTexts.size() + " files changed, " + this.sites.stream().filter(s -> !s.note).count() + " undecided, report " + this.options.report);
	}

	// ===========================================================================================
	// Pre-scan: LinearLayout modes declared by the classes themselves (syntactic, parse only)
	// ===========================================================================================

	private void prescanClassModes(final JavaCompiler compiler, final List<Path> files) throws IOException {
		for (int from = 0; from < files.size(); from += 200) {
			final List<Path> chunk = files.subList(from, Math.min(files.size(), from + 200));
			final DiagnosticCollector<JavaFileObject> diag = new DiagnosticCollector<>();
			try (StandardJavaFileManager fm = compiler.getStandardFileManager(diag, null, StandardCharsets.UTF_8)) {
				final JavacTask task = (JavacTask) compiler.getTask(null, fm, diag, Arrays.asList("-proc:none", "-encoding", "UTF-8"), null, fm.getJavaFileObjectsFromPaths(chunk));
				for (final CompilationUnitTree cu : task.parse()) {
					final String pkg = cu.getPackageName() == null ? "" : cu.getPackageName().toString();
					new TreePathScanner<Void, String>() {
						@Override
						public Void visitClass(final ClassTree node, final String outer) {
							final String name = outer == null ? (pkg.isEmpty() ? "" : pkg + ".") + node.getSimpleName() : outer + "." + node.getSimpleName();
							return super.visitClass(node, name);
						}

						@Override
						public Void visitMethodInvocation(final MethodInvocationTree node, final String cls) {
							final ExpressionTree sel = node.getMethodSelect();
							String called = null;
							boolean onThis = false;
							if (sel instanceof IdentifierTree id) {
								called = id.getName().toString();
								onThis = true;
							} else if (sel instanceof MemberSelectTree ms) {
								called = ms.getIdentifier().toString();
								onThis = ms.getExpression().toString().equals("this");
							}
							if (cls != null && onThis && ("super".equals(called) || "setMode".equals(called)) && node.getArguments().size() == 1) {
								final String arg = node.getArguments().get(0).toString();
								final Axis ax = arg.endsWith("HORIZONTAL") ? Axis.H : arg.endsWith("VERTICAL") ? Axis.V : null;
								if (ax != null) {
									MigrateLayout.this.classModes.computeIfAbsent(cls, k -> new LinkedHashSet<>()).add(ax);
								}
							}
							return super.visitMethodInvocation(node, cls);
						}
					}.scan(cu, null);
				}
			}
		}
	}

	// ===========================================================================================
	// Batch analysis
	// ===========================================================================================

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
		this.filesScanned++;
		if (isExcluded(file)) {
			this.filesExcluded++;
			return;
		}
		final String text = cu.getSourceFile().getCharContent(true).toString();
		final UnitProcessor up = new UnitProcessor(env, cu, file, text);
		up.scan(new TreePath(cu), null);
		up.finish();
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

		boolean isRef(final TypeMirror t) {
			if (t == null) {
				return false;
			}
			final TypeKind k = t.getKind();
			return k == TypeKind.DECLARED || k == TypeKind.TYPEVAR || k == TypeKind.INTERSECTION;
		}

		boolean isSub(final TypeMirror t, final String fqn) {
			if (!isRef(t)) {
				return false;
			}
			final TypeElement e = te(fqn);
			if (e == null) {
				return false;
			}
			return this.types.isSubtype(this.types.erasure(t), this.types.erasure(e.asType()));
		}

		boolean isWidget(final TypeMirror t) {
			return isSub(t, WIDGET);
		}

		/** The class chain of a type, the type first. */
		List<TypeElement> chain(final TypeMirror t) {
			final List<TypeElement> out = new ArrayList<>();
			if (!isRef(t)) {
				return out;
			}
			Element e = this.types.asElement(this.types.erasure(t));
			int guard = 0;
			while (e instanceof TypeElement te && guard++ < 50) {
				out.add(te);
				final TypeMirror sup = te.getSuperclass();
				if (sup == null || sup.getKind() != TypeKind.DECLARED) {
					break;
				}
				e = this.types.asElement(sup);
			}
			return out;
		}

		String fqnOf(final TypeMirror t) {
			if (!isRef(t)) {
				return null;
			}
			final Element e = this.types.asElement(this.types.erasure(t));
			return e instanceof TypeElement te ? te.getQualifiedName().toString() : null;
		}

		boolean newStretchDefault(final TypeMirror t) {
			for (final TypeElement c : chain(t)) {
				final Boolean b = STRETCH_DEFAULT.get(c.getQualifiedName().toString());
				if (b != null) {
					return b;
				}
			}
			return false;
		}

		boolean newGrowDefault(final TypeMirror t) {
			for (final TypeElement c : chain(t)) {
				final Float f = GROW_DEFAULT.get(c.getQualifiedName().toString());
				if (f != null) {
					return f > 0;
				}
			}
			return false;
		}

		boolean isOldContainer(final TypeMirror t) {
			for (final TypeElement c : chain(t)) {
				if (OLD_CONTAINERS.contains(c.getQualifiedName().toString())) {
					return true;
				}
			}
			return false;
		}

		boolean oldDefaultTrue(final TypeMirror t) {
			for (final TypeElement c : chain(t)) {
				if (OLD_EXPAND_FILL_TRUE.contains(c.getQualifiedName().toString())) {
					return true;
				}
			}
			return false;
		}
	}

	// ===========================================================================================
	// Per-file processing
	// ===========================================================================================

	private final class UnitProcessor extends TreePathScanner<Void, Void> {
		final Env env;
		final Trees trees;
		final Types types;
		final CompilationUnitTree cu;
		final SourcePositions sp;
		final Path file;
		final String rel;
		final String text;
		final String pkg;
		final String eol;
		final List<int[]> skip = new ArrayList<>();
		final Map<Object, Subject> subjects = new HashMap<>();
		final List<Subject> allSubjects = new ArrayList<>();
		final List<LayoutEvent> events = new ArrayList<>();
		final List<Attach> attaches = new ArrayList<>();
		final List<Edit> edits = new ArrayList<>();
		final Map<String, Integer> localCounts = new TreeMap<>();
		final List<Site> localSites = new ArrayList<>();
		boolean usesInsets = false;

		UnitProcessor(final Env env, final CompilationUnitTree cu, final Path file, final String text) {
			this.env = env;
			this.trees = env.trees;
			this.types = env.types;
			this.cu = cu;
			this.sp = this.trees.getSourcePositions();
			this.file = file;
			this.rel = relPath(file);
			this.text = text;
			this.pkg = cu.getPackageName() == null ? "" : cu.getPackageName().toString();
			this.eol = text.contains("\r\n") ? "\r\n" : "\n";
			computeSkipRanges();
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

		String snippet(final int s, final int e) {
			if (s < 0 || e < s) {
				return "?";
			}
			final String x = this.text.substring(s, Math.min(this.text.length(), e)).replaceAll("\\s+", " ").trim();
			return x.length() > 140 ? x.substring(0, 137) + "..." : x;
		}

		TreePath child(final TreePath parent, final Tree t) {
			return new TreePath(parent, t);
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
			this.localSites.add(new Site(this.rel, line(pos), old, reason, suggestion, false));
		}

		void note(final int pos, final String old, final String reason, final String suggestion) {
			if (inSkipped(pos)) {
				return;
			}
			this.localSites.add(new Site(this.rel, line(pos), old, reason, suggestion, true));
		}

		void addEdit(final Edit e) {
			if (inSkipped(e.start)) {
				return;
			}
			this.edits.add(e);
			localCount(e.rule);
		}

		ExpressionTree strip(final ExpressionTree e) {
			ExpressionTree x = e;
			while (true) {
				if (x instanceof ParenthesizedTree pt) {
					x = pt.getExpression();
				} else if (x instanceof TypeCastTree tc) {
					x = tc.getExpression();
				} else {
					return x;
				}
			}
		}

		TreePath stripPath(final TreePath p) {
			TreePath x = p;
			while (true) {
				final Tree t = x.getLeaf();
				if (t instanceof ParenthesizedTree pt) {
					x = child(x, pt.getExpression());
				} else if (t instanceof TypeCastTree tc) {
					x = child(x, tc.getExpression());
				} else {
					return x;
				}
			}
		}

		int nameStart(final MethodInvocationTree mi) {
			final ExpressionTree sel = mi.getMethodSelect();
			if (sel instanceof MemberSelectTree ms) {
				return end(ms) - ms.getIdentifier().length();
			}
			return start(sel);
		}

		/** Position of the '.' that follows the receiver of a member select. */
		int dotPos(final MemberSelectTree ms) {
			int i = end(ms.getExpression());
			while (i < this.text.length()) {
				final char c = this.text.charAt(i);
				if (c == '.') {
					return i;
				}
				if (Character.isWhitespace(c)) {
					i++;
				} else if (this.text.startsWith("//", i)) {
					final int nl = this.text.indexOf('\n', i);
					i = nl < 0 ? this.text.length() : nl + 1;
				} else if (this.text.startsWith("/*", i)) {
					final int e = this.text.indexOf("*/", i + 2);
					i = e < 0 ? this.text.length() : e + 2;
				} else {
					break;
				}
			}
			return end(ms.getExpression());
		}

		boolean isSimple(final ExpressionTree e) {
			final ExpressionTree x = strip(e);
			if (x instanceof IdentifierTree) {
				return true;
			}
			if (x instanceof MemberSelectTree ms) {
				return isSimple(ms.getExpression());
			}
			if (x instanceof ArrayAccessTree aa) {
				return isSimple(aa.getExpression()) && (strip(aa.getIndex()) instanceof IdentifierTree || strip(aa.getIndex()) instanceof LiteralTree);
			}
			return false;
		}

		TreePath enclosingClass(final TreePath p, final TypeElement owner) {
			for (TreePath q = p; q != null; q = q.getParentPath()) {
				if (q.getLeaf() instanceof ClassTree) {
					final Element ce = elementOf(q);
					if (ce instanceof TypeElement te) {
						if (owner == null || this.types.isSubtype(this.types.erasure(te.asType()), this.types.erasure(owner.asType()))) {
							return q;
						}
					}
				}
			}
			return null;
		}

		/** The body (method, lambda, initializer, class) that holds a path, and the block of its statement. */
		Tree bodyOf(final TreePath p) {
			for (TreePath q = p; q != null; q = q.getParentPath()) {
				final Tree t = q.getLeaf();
				if (t instanceof MethodTree || t instanceof LambdaExpressionTree || t instanceof ClassTree) {
					return t;
				}
				if (t instanceof BlockTree && q.getParentPath() != null && q.getParentPath().getLeaf() instanceof ClassTree) {
					return t;
				}
			}
			return null;
		}

		Tree blockOf(final TreePath p) {
			TreePath stmt = null;
			for (TreePath q = p; q != null; q = q.getParentPath()) {
				final Tree t = q.getLeaf();
				if (t instanceof MethodTree || t instanceof LambdaExpressionTree || t instanceof ClassTree) {
					break;
				}
				if (t instanceof StatementTree && !(t instanceof ClassTree)) {
					stmt = q;
					break;
				}
			}
			if (stmt == null || stmt.getParentPath() == null) {
				return null;
			}
			return stmt.getParentPath().getLeaf();
		}

		// ------------------------------------------------------------------ scanner

		@Override
		public Void scan(final Tree tree, final Void p) {
			if (tree != null && !(tree instanceof CompilationUnitTree)) {
				final int s = start(tree);
				if (s >= 0 && inSkipped(s)) {
					return null;
				}
			}
			return super.scan(tree, p);
		}

		@Override
		public Void visitImport(final ImportTree node, final Void p) {
			return null;
		}

		@Override
		public Void visitMethodInvocation(final MethodInvocationTree node, final Void p) {
			final TreePath path = getCurrentPath();
			try {
				handleCall(node, path);
			} catch (final RuntimeException e) {
				undecided(start(node), snippet(start(node), end(node)), "internal error (" + e + ")", "check by hand");
			}
			return super.visitMethodInvocation(node, p);
		}

		@Override
		public Void visitNewClass(final NewClassTree node, final Void p) {
			final TreePath path = getCurrentPath();
			final TypeMirror t = typeOf(path);
			if (this.env.isWidget(t)) {
				final Subject h = headSubject(path);
				attachArgs(path, node.getArguments(), h, t, "<init>");
				if (node.getClassBody() != null) {
					// an anonymous subclass: its own "this" is the created widget
					union(h, classSubject(child(path, node.getClassBody())));
				}
			}
			return super.visitNewClass(node, p);
		}

		@Override
		public Void visitVariable(final VariableTree node, final Void p) {
			final TreePath path = getCurrentPath();
			if (node.getInitializer() != null) {
				final Element e = elementOf(path);
				if (e instanceof VariableElement ve && this.env.isWidget(ve.asType())) {
					final Subject v = varSubject(ve, ve.asType(), node);
					final Subject i = subjectOf(child(path, node.getInitializer()));
					union(v, i);
				}
			}
			return super.visitVariable(node, p);
		}

		@Override
		public Void visitAssignment(final AssignmentTree node, final Void p) {
			final TreePath path = getCurrentPath();
			final TreePath lp = child(path, node.getVariable());
			final TypeMirror lt = typeOf(lp);
			if (this.env.isWidget(lt)) {
				union(subjectOf(lp), subjectOf(child(path, node.getExpression())));
			}
			return super.visitAssignment(node, p);
		}

		@Override
		public Void visitReturn(final ReturnTree node, final Void p) {
			final TreePath path = getCurrentPath();
			if (node.getExpression() != null) {
				for (TreePath q = path; q != null; q = q.getParentPath()) {
					if (q.getLeaf() instanceof LambdaExpressionTree || q.getLeaf() instanceof ClassTree) {
						break;
					}
					if (q.getLeaf() instanceof MethodTree mt) {
						final Element me = elementOf(q);
						if (me instanceof ExecutableElement ee && ee.getModifiers().contains(Modifier.PRIVATE) && this.env.isWidget(ee.getReturnType())) {
							union(methodSubject(ee), subjectOf(child(path, node.getExpression())));
						}
						break;
					}
				}
			}
			return super.visitReturn(node, p);
		}

		@Override
		public Void visitMethod(final MethodTree node, final Void p) {
			final TreePath path = getCurrentPath();
			final String n = node.getName().toString();
			if (n.equals("canExpand") || n.equals("canFill") || n.equals("canExpandIfFree")) {
				final Element me = elementOf(path);
				if (me instanceof ExecutableElement ee && ee.getEnclosingElement() instanceof TypeElement te && this.env.isWidget(te.asType()) && node.getParameters().isEmpty()) {
					undecided(start(node), "override of " + n + "()", "override of a removed method (canExpand / canFill / canExpandIfFree)", "express the behavior with grow / stretch of the widget, or in the layout of its parent");
				}
			}
			return super.visitMethod(node, p);
		}

		@Override
		public Void visitIdentifier(final IdentifierTree node, final Void p) {
			final TreePath path = getCurrentPath();
			handleNameUse(node, path, null);
			return null;
		}

		@Override
		public Void visitMemberSelect(final MemberSelectTree node, final Void p) {
			final TreePath path = getCurrentPath();
			if (handleNameUse(node, path, node.getIdentifier().toString())) {
				return null;
			}
			return super.visitMemberSelect(node, p);
		}

		/** Gravity type references and reads of removed fields. Returns true when the node is fully handled. */
		private boolean handleNameUse(final ExpressionTree node, final TreePath path, final String member) {
			final Element e = elementOf(path);
			if (e == null) {
				return false;
			}
			if (e instanceof TypeElement te) {
				final String q = te.getQualifiedName().toString();
				if (q.equals(GRAVITY)) {
					handleGravityType(node, path);
					return true;
				}
				if (q.equals(GRAVITY + "Horizontal") || q.equals(GRAVITY + "Vertical") || q.equals(GRAVITY + "Depth")) {
					undecided(start(node), snippet(start(node), end(node)), "use of a deleted class (" + te.getSimpleName() + ")", "use Alignment, or compute from the Alignment constant");
					return true;
				}
				return false;
			}
			if (e instanceof VariableElement ve && ve.getKind() == ElementKind.FIELD && ve.getEnclosingElement() instanceof TypeElement owner && this.env.isWidget(owner.asType())) {
				final String n = ve.getSimpleName().toString();
				if (n.startsWith("property") && (REMOVED_FIELD_NAMES.contains(n) || REMOVED_FIELD_TYPES.contains(this.env.fqnOf(ve.asType())))) {
					undecided(start(node), snippet(start(node), end(node)), "use of the removed field " + n, "use the new accessors (getGrow / isStretch / getAlign / min-max getters) or rewrite by hand");
					return node instanceof MemberSelectTree;
				}
			}
			return false;
		}

		private void handleGravityType(final ExpressionTree node, final TreePath path) {
			final TreePath parent = path.getParentPath();
			final Tree pl = parent == null ? null : parent.getLeaf();
			// Gravity.X / Gravity.valueOf / Gravity.class
			if (pl instanceof MemberSelectTree pms && pms.getExpression() == node) {
				final String m = pms.getIdentifier().toString();
				if (!ALIGN_NAMES.contains(m)) {
					undecided(start(pms), snippet(start(pms), end(pms)), "Gravity." + m + " has no Alignment equivalent", "rewrite with the Alignment constants");
					return;
				}
			}
			if (pl instanceof NewClassTree nc && nc.getIdentifier() == node) {
				undecided(start(nc), snippet(start(nc), Math.min(end(nc), start(nc) + 140)), "new Gravity(...) cannot be mapped", "pick the matching Alignment constant");
				return;
			}
			if (node instanceof MemberSelectTree) {
				addEdit(new Edit(start(node), end(node), "gravity.type", "org.atriasoft.ewol.widget.Alignment"));
			} else {
				addEdit(new Edit(start(node), end(node), "gravity.type", "Alignment"));
			}
		}

		// ------------------------------------------------------------------ subjects

		Subject newSubject(final Object key, final TypeMirror declType) {
			final Subject s = new Subject();
			s.key = key;
			s.declType = declType;
			this.subjects.put(key, s);
			this.allSubjects.add(s);
			return s;
		}

		void union(final Subject a, final Subject b) {
			if (a == null || b == null) {
				return;
			}
			final Subject ra = a.find();
			final Subject rb = b.find();
			if (ra == rb) {
				return;
			}
			rb.up = ra;
			ra.creationTypes.addAll(rb.creationTypes);
			ra.modes.addAll(rb.modes);
			ra.knownOrigin |= rb.knownOrigin;
			ra.flexSpacer |= rb.flexSpacer;
			ra.hasGravityTop |= rb.hasGravityTop;
			ra.isThis |= rb.isThis;
			ra.gridSeen |= rb.gridSeen;
			if (ra.declType == null) {
				ra.declType = rb.declType;
			}
			if (rb.anchorPos < ra.anchorPos) {
				ra.anchorPos = rb.anchorPos;
				ra.anchorEnd = rb.anchorEnd;
				ra.anchorTree = rb.anchorTree;
			}
			if (rb.creationPos < ra.creationPos) {
				ra.creationPos = rb.creationPos;
				ra.creationTree = rb.creationTree;
			}
		}

		void touch(final Subject s, final Tree t) {
			final int st = start(t);
			if (st >= 0 && st < s.anchorPos) {
				s.anchorPos = st;
				s.anchorEnd = end(t);
				s.anchorTree = t;
			}
		}

		Subject varSubject(final VariableElement ve, final TypeMirror t, final Tree declTree) {
			Subject s = this.subjects.get(ve);
			if (s == null) {
				s = newSubject(ve, t);
			}
			if (declTree != null) {
				touch(s, declTree);
			}
			return s;
		}

		Subject methodSubject(final ExecutableElement m) {
			Subject s = this.subjects.get(m);
			if (s == null) {
				s = newSubject(m, m.getReturnType());
			}
			return s;
		}

		Subject classSubject(final TreePath classPath) {
			final Element ce = elementOf(classPath);
			if (ce == null) {
				return null;
			}
			Subject s = this.subjects.get(ce);
			if (s == null) {
				s = newSubject(ce, ce.asType());
				s.isThis = true;
				s.knownOrigin = true;
				touch(s, classPath.getLeaf());
			}
			return s;
		}

		/** A subject keyed by the expression node itself: a creation, a factory call or an opaque expression. */
		Subject headSubject(final TreePath p) {
			final Tree t = p.getLeaf();
			Subject s = this.subjects.get(t);
			if (s != null) {
				return s;
			}
			final TypeMirror type = typeOf(p);
			if (t instanceof MethodInvocationTree mi) {
				final Element me = elementOf(p);
				if (me instanceof ExecutableElement ee && !ee.getModifiers().contains(Modifier.STATIC) && ee.getModifiers().contains(Modifier.PRIVATE) && declaredHere(ee)) {
					// call of a private helper of this class: the subject is the one of the method
					final Subject ms = methodSubject(ee);
					this.subjects.put(t, ms);
					return ms;
				}
				s = newSubject(t, type);
				final String owner0 = me instanceof ExecutableElement ee0 && ee0.getEnclosingElement() instanceof TypeElement te0 ? te0.getQualifiedName().toString() : "";
				if (me instanceof ExecutableElement ee && ee.getModifiers().contains(Modifier.STATIC) && this.env.isWidget(type) && owner0.startsWith("org.atriasoft.ewol.")) {
					registerCreation(s, t, type);
					final String owner = owner0;
					if (owner.equals(SPACER) && ee.getSimpleName().contentEquals("flex")) {
						s.flexSpacer = true;
					}
					final String n = ee.getSimpleName().toString();
					if (this.env.isSub(type, LINEAR) && (n.equals("vertical") || n.equals("horizontal"))) {
						s.modes.add(n.equals("vertical") ? Axis.V : Axis.H);
					}
					captureModeArgs(s, p, mi.getArguments());
				}
				return s;
			}
			s = newSubject(t, type);
			if (t instanceof NewClassTree nc) {
				registerCreation(s, t, type);
				captureModeArgs(s, p, nc.getArguments());
			} else if (t instanceof ConditionalExpressionTree ce) {
				union(s, subjectOf(child(p, ce.getTrueExpression())));
				union(s, subjectOf(child(p, ce.getFalseExpression())));
			}
			return s;
		}

		boolean declaredHere(final ExecutableElement ee) {
			final TreePath tp = this.trees.getPath(ee);
			return tp != null && tp.getCompilationUnit() == this.cu;
		}

		void registerCreation(final Subject s, final Tree t, final TypeMirror type) {
			s.creationTypes.add(type);
			s.knownOrigin = true;
			touch(s, t);
			final int st = start(t);
			if (st < s.creationPos) {
				s.creationPos = st;
				s.creationTree = t;
			}
		}

		void captureModeArgs(final Subject s, final TreePath p, final List<? extends ExpressionTree> args) {
			for (final ExpressionTree a : args) {
				final TreePath ap = child(p, a);
				if (this.env.isSub(typeOf(ap), DISPLAYMODE)) {
					final Element ae = elementOf(stripPath(ap));
					if (ae != null && ae.getKind() == ElementKind.ENUM_CONSTANT) {
						s.modes.add(ae.getSimpleName().contentEquals("VERTICAL") ? Axis.V : Axis.H);
					} else {
						s.modes.add(Axis.H);
						s.modes.add(Axis.V);
					}
				}
			}
		}

		/** The subject an expression denotes, or null when it is not a widget expression. */
		Subject subjectOf(final TreePath p) {
			final Tree t = p.getLeaf();
			if (t instanceof ParenthesizedTree pt) {
				return subjectOf(child(p, pt.getExpression()));
			}
			if (t instanceof TypeCastTree tc) {
				return subjectOf(child(p, tc.getExpression()));
			}
			if (t instanceof ArrayAccessTree aa) {
				final TreePath ap = child(p, aa.getExpression());
				final Element ae = elementOf(stripPath(ap));
				final TypeMirror at = typeOf(ap);
				if (ae instanceof VariableElement ve && at != null && at.getKind() == TypeKind.ARRAY) {
					final TypeMirror ct = ((javax.lang.model.type.ArrayType) at).getComponentType();
					if (this.env.isWidget(ct)) {
						return varSubject(ve, ct, null);
					}
				}
				return null;
			}
			final TypeMirror type = typeOf(p);
			if (!this.env.isWidget(type)) {
				return null;
			}
			if (t instanceof IdentifierTree id) {
				final String n = id.getName().toString();
				if (n.equals("this") || n.equals("super")) {
					final TreePath cp = enclosingClass(p, null);
					return cp == null ? null : classSubject(cp);
				}
				final Element e = elementOf(p);
				if (e instanceof VariableElement ve) {
					return varSubject(ve, ve.asType(), null);
				}
				return null;
			}
			if (t instanceof MemberSelectTree ms) {
				if (ms.getIdentifier().contentEquals("this")) {
					final Element qe = elementOf(child(p, ms.getExpression()));
					if (qe instanceof TypeElement) {
						final TreePath cp = enclosingClassOf(p, (TypeElement) qe);
						return cp == null ? null : classSubject(cp);
					}
					return null;
				}
				final Element e = elementOf(p);
				if (e instanceof VariableElement ve) {
					return varSubject(ve, ve.asType(), null);
				}
				return null;
			}
			if (t instanceof MethodInvocationTree mi) {
				if (isFluentStep(mi, p)) {
					final MemberSelectTree ms = (MemberSelectTree) mi.getMethodSelect();
					final TreePath sel = child(p, ms);
					return subjectOf(child(sel, ms.getExpression()));
				}
				return headSubject(p);
			}
			if (t instanceof NewClassTree || t instanceof ConditionalExpressionTree) {
				return headSubject(p);
			}
			return null;
		}

		TreePath enclosingClassOf(final TreePath p, final TypeElement te) {
			for (TreePath q = p; q != null; q = q.getParentPath()) {
				if (q.getLeaf() instanceof ClassTree && te.equals(elementOf(q))) {
					return q;
				}
			}
			return null;
		}

		/** True when the call returns the receiver (a fluent step of a chain on the same widget). */
		boolean isFluentStep(final MethodInvocationTree mi, final TreePath p) {
			if (!(mi.getMethodSelect() instanceof MemberSelectTree ms)) {
				return false;
			}
			final Element me = elementOf(p);
			if (!(me instanceof ExecutableElement ee) || ee.getModifiers().contains(Modifier.STATIC)) {
				return false;
			}
			final String n = ee.getSimpleName().toString();
			if (n.startsWith("get") || n.startsWith("find") || n.startsWith("create") || n.startsWith("make") || n.startsWith("build") || n.startsWith("new") || n.startsWith("parent") || n.startsWith("lookup") || n.startsWith("clone")
					|| n.startsWith("copy")) {
				return false;
			}
			final TreePath recv = child(child(p, ms), ms.getExpression());
			final TypeMirror rt = typeOf(recv);
			final TypeMirror at = typeOf(p);
			if (!this.env.isWidget(rt) || !this.env.isWidget(at)) {
				return false;
			}
			if (!this.types.isSubtype(this.types.erasure(rt), this.types.erasure(at))) {
				return false;
			}
			final String owner = ee.getEnclosingElement() instanceof TypeElement te ? te.getQualifiedName().toString() : "";
			if (owner.startsWith("org.atriasoft.ewol.")) {
				return true;
			}
			// user-defined widget method: only when it returns exactly its own class
			return this.types.isSameType(this.types.erasure(rt), this.types.erasure(at));
		}

		// ------------------------------------------------------------------ calls

		private void handleCall(final MethodInvocationTree mi, final TreePath path) {
			final Element me = elementOf(path);
			if (!(me instanceof ExecutableElement m)) {
				return;
			}
			if (!(m.getEnclosingElement() instanceof TypeElement owner)) {
				return;
			}
			final String name = m.getSimpleName().toString();
			final String ownerName = owner.getQualifiedName().toString();
			final ExpressionTree sel = mi.getMethodSelect();
			final boolean explicit = sel instanceof MemberSelectTree;
			TreePath recvPath = null;
			TypeMirror recvType;
			if (explicit) {
				final MemberSelectTree ms = (MemberSelectTree) sel;
				recvPath = child(child(path, ms), ms.getExpression());
				recvType = typeOf(recvPath);
			} else {
				final TreePath cp = enclosingClass(path, owner);
				final Element cel = cp == null ? null : elementOf(cp);
				recvType = cel == null ? owner.asType() : cel.asType();
			}
			final boolean isStatic = m.getModifiers().contains(Modifier.STATIC);
			final TypeMirror callType = typeOf(path);

			// static factories returning a widget: creation + attach of the widget arguments
			if (isStatic && this.env.isWidget(callType)) {
				final Subject h = headSubject(path);
				if (ownerName.startsWith("org.atriasoft.ewol.")) {
					attachArgs(path, mi.getArguments(), h, callType, name);
				}
			}
			// Gravity values: any method call on them
			if (explicit && !isStatic && this.env.isSub(recvType, GRAVITY)) {
				if (!name.equals("equals") && !name.equals("hashCode")) {
					undecided(start(mi), snippet(start(mi), end(mi)), "method " + name + "() called on a Gravity value (Alignment has no such method)", "port the computation; Alignment is a plain enum");
				}
				return;
			}
			if (isStatic && ownerName.equals(GRAVITY)) {
				return; // reported by the name use (Gravity.valueOf)
			}
			if (!ownerName.startsWith("org.atriasoft.ewol.") || !this.env.isWidget(owner.asType())) {
				// Box getters are members of ewol widgets, so they pass; everything else is not ours
				return;
			}
			final boolean widgetCall = !isStatic;

			// attach calls
			if (widgetCall && ATTACH_NAMES.contains(name) && this.env.isWidget(recvType)) {
				final Subject parent = explicit ? subjectOf(recvPath) : classSubjectOf(path, owner);
				attachArgs(path, mi.getArguments(), parent, recvType, name);
			}
			if (!widgetCall) {
				if (isStatic && ownerName.equals(GRID) && name.equals("create") && mi.getArguments().size() == 1) {
					final int s0 = start(mi.getArguments().get(0));
					final int e0 = end(mi.getArguments().get(0));
					addEdit(new Edit(s0, e0, "grid.create-count"));
				}
				return;
			}

			final Subject recvSubject = explicit ? subjectOf(recvPath) : classSubjectOf(path, owner);

			if (EXPAND_FILL_NAMES.contains(name) && layoutSignature(m)) {
				layoutEvent(mi, path, name, recvSubject, explicit);
				return;
			}
			switch (name) {
			case "gravity":
			case "setGravity":
				renameCall(mi, name.equals("gravity") ? "align" : "setAlign", "gravity.call");
				return;
			case "getGravity":
				renameCall(mi, "getAlign", "gravity.get");
				note(start(mi), snippet(start(mi), end(mi)), "getGravity() renamed getAlign(): may now return null", "check the callers handle null");
				return;
			case "lockExpand":
			case "setLockExpand":
				deleteCall(mi, path, "lockExpand.delete", explicit);
				return;
			case "getLockExpand":
				break;
			case "minSize":
			case "setMinSize":
			case "maxSize":
			case "setMaxSize":
				if (m.getParameters().size() == 1 && this.env.fqnOf(m.getParameters().get(0).asType()) != null && this.env.fqnOf(m.getParameters().get(0).asType()).equals(DIM2F)) {
					minMaxSize(mi, path, name, explicit, recvSubject);
					return;
				}
				break;
			case "minSizePixel":
				renameCall(mi, "minSize", "minmax.pixel");
				return;
			case "maxSizePixel":
				renameCall(mi, "maxSize", "minmax.pixel");
				return;
			case "minSizePixelX":
				renameCall(mi, "minWidth", "minmax.pixel");
				return;
			case "minSizePixelY":
				renameCall(mi, "minHeight", "minmax.pixel");
				return;
			case "maxSizePixelX":
				renameCall(mi, "maxWidth", "minmax.pixel");
				return;
			case "maxSizePixelY":
				renameCall(mi, "maxHeight", "minmax.pixel");
				return;
			case "setNoMinSize":
				renameCall(mi, "clearMinSize", "minmax.clear");
				return;
			case "setNoMaxSize":
				renameCall(mi, "clearMaxSize", "minmax.clear");
				return;
			case "setMode":
				if (this.env.isSub(owner.asType(), LINEAR) && recvSubject != null && mi.getArguments().size() == 1) {
					final TreePath ap = child(path, mi.getArguments().get(0));
					final Element ae = elementOf(stripPath(ap));
					if (ae != null && ae.getKind() == ElementKind.ENUM_CONSTANT) {
						recvSubject.find().modes.add(ae.getSimpleName().contentEquals("VERTICAL") ? Axis.V : Axis.H);
					} else {
						recvSubject.find().modes.add(Axis.H);
						recvSubject.find().modes.add(Axis.V);
					}
				}
				return;
			default:
				break;
			}

			if (this.env.isSub(owner.asType(), LINEAR) && (name.equals("border") || name.equals("setBorderSize")) && paramIs(m, 0, DIM2F)) {
				linearBorder(mi, path, name, explicit);
				return;
			}
			if (this.env.isSub(owner.asType(), BOX) && boxFamily(mi, path, m, name)) {
				return;
			}
			if (this.env.isSub(owner.asType(), GRID) && gridCall(mi, path, m, name, explicit, recvSubject)) {
				return;
			}
			if (this.env.isSub(owner.asType(), ICON) && (name.equals("iconSize") || name.equals("setIconSize")) && paramIs(m, 0, DIM2F)) {
				iconImageSize(mi, path, name, "icon.size");
				return;
			}
			if (this.env.isSub(owner.asType(), IMAGE) && (name.equals("imageSize") || name.equals("setImageSize") || name.equals("border") || name.equals("setBorder") || name.equals("set")) && paramIs(m, m.getParameters().size() - 1, DIM2F)) {
				iconImageSize(mi, path, name, "image.size");
				return;
			}
			if (READ_NAMES.contains(name)) {
				undecided(start(mi), snippet(start(mi), end(mi)), "read of removed API " + name + "()", readSuggestion(name));
				return;
			}
		}

		/** The old layout methods take booleans, or one Vector2b (so Widget.expand(TreeNode) and the like are not ours). */
		boolean layoutSignature(final ExecutableElement m) {
			final List<? extends VariableElement> ps = m.getParameters();
			if (ps.size() == 1 && VECTOR2B.equals(this.env.fqnOf(ps.get(0).asType()))) {
				return true;
			}
			if (ps.isEmpty()) {
				return false;
			}
			for (final VariableElement v : ps) {
				if (v.asType().getKind() != TypeKind.BOOLEAN) {
					return false;
				}
			}
			return true;
		}

		Subject classSubjectOf(final TreePath path, final TypeElement owner) {
			final TreePath cp = enclosingClass(path, owner);
			return cp == null ? null : classSubject(cp);
		}

		boolean paramIs(final ExecutableElement m, final int idx, final String fqn) {
			if (idx < 0 || idx >= m.getParameters().size()) {
				return false;
			}
			return fqn.equals(this.env.fqnOf(m.getParameters().get(idx).asType()));
		}

		String readSuggestion(final String name) {
			switch (name) {
			case "canExpand":
			case "canExpandIfFree":
			case "getExpand":
			case "getExpandIfFree":
			case "getLockExpand":
				return "use getGrow() / isStretch() of the new API, or drop the test";
			case "canFill":
			case "getFill":
				return "use isStretch() of the new API, or drop the test";
			case "getMinSize":
			case "getMaxSize":
				return "use getMinWidth() / getMinHeight() / getMaxWidth() / getMaxHeight() (float pixels)";
			case "getBorderSize":
				return "use getPadding() (float)";
			case "getColSize":
			case "getRowSize":
				return "columns are now sized from the children: use columnWidth / rowHeight accessors of the new Grid";
			default:
				return "the getter now returns floats: adapt the caller";
			}
		}

		// ------------------------------------------------------------------ attach

		private void attachArgs(final TreePath path, final List<? extends ExpressionTree> args, final Subject parent, final TypeMirror parentType, final String method) {
			if (args.isEmpty()) {
				return;
			}
			final boolean isInit = method.equals("<init>");
			final boolean isStaticFactory = !isInit && !ATTACH_NAMES.contains(method) && path.getLeaf() instanceof MethodInvocationTree;
			if (!isInit && !isStaticFactory && !ATTACH_NAMES.contains(method)) {
				return;
			}
			for (int i = 0; i < args.size(); i++) {
				if (method.equals("subWidgetReplace") && i == 0) {
					continue;
				}
				final TreePath ap = child(path, args.get(i));
				final TypeMirror at = typeOf(ap);
				if (!this.env.isWidget(at)) {
					continue;
				}
				final Subject c = subjectOf(ap);
				if (c == null) {
					continue;
				}
				final Attach a = new Attach();
				a.child = c;
				a.parent = parent;
				a.parentType = parentType;
				a.method = isStaticFactory || isInit ? "add" : method;
				this.attaches.add(a);
			}
		}

		// ------------------------------------------------------------------ expand / fill

		private Boolean boolConst(final TreePath p) {
			final TreePath sp0 = stripPath(p);
			final Tree t = sp0.getLeaf();
			if (t instanceof LiteralTree lt && lt.getValue() instanceof Boolean b) {
				return b;
			}
			if (t instanceof IdentifierTree || t instanceof MemberSelectTree) {
				final Element e = elementOf(sp0);
				if (e instanceof VariableElement ve && ve.getConstantValue() instanceof Boolean b) {
					return b;
				}
			}
			return null;
		}

		private boolean[] vec2b(final TreePath p) {
			final TreePath sp0 = stripPath(p);
			final Tree t = sp0.getLeaf();
			if (t instanceof NewClassTree nc && this.env.isSub(typeOf(sp0), VECTOR2B)) {
				if (nc.getArguments().isEmpty()) {
					return new boolean[] { false, false };
				}
				if (nc.getArguments().size() == 2) {
					final Boolean x = boolConst(child(sp0, nc.getArguments().get(0)));
					final Boolean y = boolConst(child(sp0, nc.getArguments().get(1)));
					if (x != null && y != null) {
						return new boolean[] { x, y };
					}
				}
				return null;
			}
			if (t instanceof IdentifierTree || t instanceof MemberSelectTree) {
				final Element e = elementOf(sp0);
				if (e instanceof VariableElement ve && ve.getEnclosingElement() instanceof TypeElement te && te.getQualifiedName().contentEquals(VECTOR2B)) {
					switch (ve.getSimpleName().toString()) {
					case "TRUE":
					case "TRUE_TRUE":
						return new boolean[] { true, true };
					case "FALSE":
					case "FALSE_FALSE":
						return new boolean[] { false, false };
					case "TRUE_FALSE":
						return new boolean[] { true, false };
					case "FALSE_TRUE":
						return new boolean[] { false, true };
					default:
						return null;
					}
				}
			}
			return null;
		}

		private void layoutEvent(final MethodInvocationTree mi, final TreePath path, final String name, final Subject subj, final boolean explicit) {
			if (subj == null) {
				undecided(start(mi), snippet(nameStart(mi), end(mi)), "receiver of " + name + "() is not a resolvable widget expression", "migrate by hand");
				return;
			}
			final LayoutEvent ev = new LayoutEvent();
			ev.subject = subj;
			ev.call = mi;
			ev.path = path;
			ev.name = name;
			ev.nameStart = nameStart(mi);
			ev.body = bodyOf(path);
			ev.block = blockOf(path);
			final List<? extends ExpressionTree> args = mi.getArguments();
			final boolean ifFree = name.startsWith("expandIfFree") || name.equals("setExpandIfFree");
			switch (name) {
			case "expand":
			case "expandIfFree":
			case "fill": {
				final Boolean x = args.size() == 2 ? boolConst(child(path, args.get(0))) : null;
				final Boolean y = args.size() == 2 ? boolConst(child(path, args.get(1))) : null;
				if (x == null || y == null) {
					ev.nonConstant = true;
				}
				if (name.equals("fill")) {
					ev.fx = x;
					ev.fy = y;
				} else {
					ev.ex = ifFree && Boolean.FALSE.equals(x) ? null : x;
					ev.ey = ifFree && Boolean.FALSE.equals(y) ? null : y;
				}
				break;
			}
			case "expandX":
			case "expandIfFreeX":
			case "expandY":
			case "expandIfFreeY":
			case "fillX":
			case "fillY": {
				final Boolean b = args.size() == 1 ? boolConst(child(path, args.get(0))) : null;
				if (b == null) {
					ev.nonConstant = true;
				}
				final boolean isX = name.endsWith("X");
				if (name.startsWith("fill")) {
					if (isX) {
						ev.fx = b;
					} else {
						ev.fy = b;
					}
				} else {
					final Boolean eff = ifFree && Boolean.FALSE.equals(b) ? null : b;
					if (isX) {
						ev.ex = eff;
					} else {
						ev.ey = eff;
					}
				}
				break;
			}
			default: { // setExpand, setExpandIfFree, setFill
				final boolean[] v = args.size() == 1 ? vec2b(child(path, args.get(0))) : null;
				if (v == null) {
					ev.nonConstant = true;
				} else if (name.equals("setFill")) {
					ev.fx = v[0];
					ev.fy = v[1];
				} else {
					ev.ex = ifFree && !v[0] ? null : Boolean.valueOf(v[0]);
					ev.ey = ifFree && !v[1] ? null : Boolean.valueOf(v[1]);
				}
				break;
			}
			}
			touch(subj, mi);
			this.events.add(ev);
		}

		// ------------------------------------------------------------------ deletion / replacement helpers

		/** Rename the method of a call. */
		private void renameCall(final MethodInvocationTree mi, final String newName, final String rule) {
			final int ns = nameStart(mi);
			final Element me = elementOf(getCurrentPath());
			final String old = me == null ? null : me.getSimpleName().toString();
			if (old == null || !this.text.startsWith(old, ns)) {
				return;
			}
			addEdit(new Edit(ns, ns + old.length(), rule, newName));
		}

		/** Delete a call: the statement, or the ".call(...)" part of a chain. Returns false when it cannot be done. */
		private boolean deleteCall(final MethodInvocationTree mi, final TreePath path, final String rule, final boolean explicit) {
			final Edit e = deletionEdit(mi, path, rule);
			if (e == null) {
				undecided(start(mi), snippet(nameStart(mi), end(mi)), "call to delete is in a form the tool cannot remove (implicit receiver inside an expression)", "remove it by hand");
				return false;
			}
			addEdit(e);
			return true;
		}

		private Edit deletionEdit(final MethodInvocationTree mi, final TreePath path, final String rule) {
			final TreePath parent = path.getParentPath();
			final boolean stmt = parent != null && parent.getLeaf() instanceof ExpressionStatementTree;
			if (!(mi.getMethodSelect() instanceof MemberSelectTree ms)) {
				return stmt ? statementRemoval(parent, rule) : null;
			}
			if (stmt && isSimple(ms.getExpression())) {
				return statementRemoval(parent, rule);
			}
			int from = end(ms.getExpression());
			final int dot = dotPos(ms);
			final String gap = dot >= from ? this.text.substring(from, dot) : "";
			if (gap.contains("//") || gap.contains("/*")) {
				from = dot; // keep the comment that sits between the receiver and the call
			}
			final Edit chainDeletion = new Edit(from, end(mi), rule);
			chainDeletion.delCall = mi;
			chainDeletion.delPath = path;
			return chainDeletion;
		}

		/** A statement made only of deleted calls on a simple receiver is removed as a whole ("button;" would not compile). */
		private void consolidateDeletions() {
			final Map<MethodInvocationTree, Edit> byCall = new HashMap<>();
			for (final Edit e : this.edits) {
				if (e.delCall != null) {
					byCall.put(e.delCall, e);
				}
			}
			final Set<Edit> removed = new HashSet<>();
			final Set<Tree> doneStatements = new HashSet<>();
			final List<Edit> added = new ArrayList<>();
			for (final Edit d : new ArrayList<>(byCall.values())) {
				TreePath cur = d.delPath;
				while (true) {
					final TreePath p1 = cur.getParentPath();
					if (p1 != null && p1.getLeaf() instanceof MemberSelectTree pms && pms.getExpression() == cur.getLeaf() && p1.getParentPath() != null && p1.getParentPath().getLeaf() instanceof MethodInvocationTree) {
						cur = p1.getParentPath();
					} else {
						break;
					}
				}
				final TreePath stmt = cur.getParentPath();
				if (stmt == null || !(stmt.getLeaf() instanceof ExpressionStatementTree) || !doneStatements.add(stmt.getLeaf())) {
					continue;
				}
				boolean all = true;
				final List<Edit> covered = new ArrayList<>();
				Tree t = cur.getLeaf();
				while (t instanceof MethodInvocationTree mi) {
					final Edit e = byCall.get(mi);
					if (e == null) {
						all = false;
						break;
					}
					covered.add(e);
					if (mi.getMethodSelect() instanceof MemberSelectTree ms) {
						t = strip(ms.getExpression());
					} else {
						all = false;
						break;
					}
				}
				if (all && t instanceof ExpressionTree et && isSimple(et)) {
					removed.addAll(covered);
					added.add(statementRemoval(stmt, "layout.delete"));
				}
			}
			this.edits.removeAll(removed);
			this.edits.addAll(added);
		}

		private Edit statementRemoval(final TreePath stmtPath, final String rule) {
			final Tree st = stmtPath.getLeaf();
			final int s = start(st);
			final int e = end(st);
			final TreePath pp = stmtPath.getParentPath();
			final Tree parent = pp == null ? null : pp.getLeaf();
			if (!(parent instanceof BlockTree) && !(parent instanceof CaseTree)) {
				return new Edit(s, e, rule, ";");
			}
			final int ls = this.text.lastIndexOf('\n', s - 1) + 1;
			int le = this.text.indexOf('\n', e);
			if (le < 0) {
				le = this.text.length();
			}
			if (this.text.substring(ls, s).isBlank() && this.text.substring(e, le).isBlank()) {
				return new Edit(ls, Math.min(this.text.length(), le + 1), rule);
			}
			return new Edit(s, e, rule);
		}

		/** Replace the whole call by parts (the receiver is kept untouched in front of it). */
		private void replaceCall(final MethodInvocationTree mi, final String rule, final Object... parts) {
			addEdit(new Edit(nameStart(mi), end(mi), rule, parts));
		}

		// ------------------------------------------------------------------ min / max size

		private final List<Object[]> percentEvents = new ArrayList<>();

		private void minMaxSize(final MethodInvocationTree mi, final TreePath path, final String name, final boolean explicit, final Subject recv) {
			final boolean isMin = name.endsWith("inSize");
			final String base = isMin ? "minSize" : "maxSize";
			final Dim2 d = parseDim2(child(path, mi.getArguments().get(0)));
			final String old = snippet(nameStart(mi), end(mi));
			if (d.failure != null) {
				undecided(start(mi), old, d.failure, "port by hand to " + base + "(float w, float h)");
				return;
			}
			if (d.maxValue) {
				if (isMin) {
					undecided(start(mi), old, "minimum size set to Vector2f.MAX_VALUE", "port by hand");
				} else {
					replaceCall(mi, "minmax.clear", "clearMaxSize()");
				}
				return;
			}
			if ("POURCENT".equals(d.unit)) {
				final List<Object> parts = new ArrayList<>();
				parts.add(isMin ? "widthPercent(" : "widthPercent(");
				parts.addAll(d.a);
				parts.add(").heightPercent(");
				parts.addAll(d.b);
				parts.add(")");
				final Edit pe = new Edit(nameStart(mi), end(mi), "minmax.percent", parts.toArray());
				this.percentEvents.add(new Object[] { recv, bodyOf(path), blockOf(path), d.aText + "," + d.bText, pe, mi, path });
				note(start(mi), old, "was a " + (isMin ? "minimum" : "maximum") + " percent of the window, now a percent of the slot the parent hands out", "check the visual result; use " + base + "(w, h) if a fixed size is wanted");
				return;
			}
			if (!isMin && (isZeroLiteral(d.aText) || isZeroLiteral(d.bText))) {
				// the old layouts did not cap a child to a maximum of 0: it meant "no limit" on that axis, where the new
				// API takes a real 0 (a toolbar with setMaxSize(0, 50) vanished); the axis is dropped
				if (isZeroLiteral(d.aText) && isZeroLiteral(d.bText)) {
					replaceCall(mi, "minmax.clear", "clearMaxSize()");
				} else {
					final boolean keepHeight = isZeroLiteral(d.aText);
					final List<Object> parts = new ArrayList<>();
					parts.add(keepHeight ? "maxHeight(" : "maxWidth(");
					parts.addAll(keepHeight ? d.b : d.a);
					parts.add(")");
					replaceCall(mi, "minmax.size", parts.toArray());
				}
				note(start(mi), old, "a 0 in a maximum size meant no limit on that axis, it is now a real 0", "the axis is dropped; check the visual result (an old Box or leaf widget took its least size there)");
				return;
			}
			final List<Object> parts = new ArrayList<>();
			parts.add(base + "(");
			parts.addAll(d.a);
			parts.add(", ");
			parts.addAll(d.b);
			parts.add(")");
			replaceCall(mi, "minmax.size", parts.toArray());
			if (d.unit != null && !d.unit.equals("PIXEL")) {
				note(start(mi), old, "unit " + d.unit + " was read as pixels by the old code, the number is kept", "convert the value if a physical size was meant");
			}
		}

		/** True when the source text of a size is the literal 0 (0, 0f, 0.0f...). */
		private static boolean isZeroLiteral(final String text) {
			if (text == null || !text.trim().matches("[0-9.]+[fFdD]?")) {
				return false;
			}
			try {
				return Double.parseDouble(text.trim()) == 0.0;
			} catch (final NumberFormatException e) {
				return false;
			}
		}

		private String distanceName(final TreePath p) {
			final Element e = elementOf(stripPath(p));
			if (e != null && e.getKind() == ElementKind.ENUM_CONSTANT && e.getEnclosingElement() instanceof TypeElement te && te.getQualifiedName().contentEquals(DISTANCE)) {
				return e.getSimpleName().toString();
			}
			return null;
		}

		private List<Object> range(final Tree t) {
			final List<Object> l = new ArrayList<>();
			l.add(new int[] { start(t), end(t) });
			return l;
		}

		private Dim2 parseDim2(final TreePath p0) {
			final Dim2 d = new Dim2();
			final TreePath p = stripPath(p0);
			final Tree t = p.getLeaf();
			if (t instanceof IdentifierTree || t instanceof MemberSelectTree) {
				final Element e = elementOf(p);
				if (e instanceof VariableElement ve && ve.getSimpleName().contentEquals("ZERO") && ve.getEnclosingElement() instanceof TypeElement te && te.getQualifiedName().contentEquals(DIM2F)) {
					d.a = new ArrayList<>(List.of("0"));
					d.b = new ArrayList<>(List.of("0"));
					d.aText = "0";
					d.bText = "0";
					return d;
				}
				d.failure = "Dimension2f is not built inline (" + t + ")";
				return d;
			}
			if (!(t instanceof NewClassTree nc) || !this.env.isSub(typeOf(p), DIM2F)) {
				d.failure = "Dimension2f is not built inline";
				return d;
			}
			final List<? extends ExpressionTree> args = nc.getArguments();
			if (args.isEmpty() || args.size() > 2) {
				d.failure = "unexpected Dimension2f constructor";
				return d;
			}
			if (args.size() == 2) {
				d.unit = distanceName(child(p, args.get(1)));
				if (d.unit == null) {
					d.failure = "the unit of the Dimension2f is not a constant";
					return d;
				}
			}
			final TreePath vp = stripPath(child(p, args.get(0)));
			final Tree vt = vp.getLeaf();
			if (vt instanceof NewClassTree vn && this.env.isSub(typeOf(vp), VECTOR2F) && vn.getArguments().size() == 2) {
				d.a = range(vn.getArguments().get(0));
				d.b = range(vn.getArguments().get(1));
				d.aText = vn.getArguments().get(0).toString();
				d.bText = vn.getArguments().get(1).toString();
				return d;
			}
			if (vt instanceof IdentifierTree || vt instanceof MemberSelectTree) {
				final Element e = elementOf(vp);
				if (e instanceof VariableElement ve && ve.getEnclosingElement() instanceof TypeElement te && te.getQualifiedName().contentEquals(VECTOR2F)) {
					if (ve.getSimpleName().contentEquals("ZERO")) {
						d.a = new ArrayList<>(List.of("0"));
						d.b = new ArrayList<>(List.of("0"));
						d.aText = "0";
						d.bText = "0";
						return d;
					}
					if (ve.getSimpleName().contentEquals("MAX_VALUE")) {
						d.maxValue = true;
						d.a = new ArrayList<>();
						d.b = new ArrayList<>();
						return d;
					}
					final Matcher cm = Pattern.compile("^(?:VALUE_(\\d+)|(ONE))$").matcher(ve.getSimpleName());
					if (cm.matches()) {
						final String v = cm.group(1) != null ? cm.group(1) : "1";
						d.a = new ArrayList<>(List.of(v));
						d.b = new ArrayList<>(List.of(v));
						d.aText = v;
						d.bText = v;
						return d;
					}
					d.failure = "Vector2f constant " + ve.getSimpleName() + " cannot be split";
					return d;
				}
				if (isSimple((ExpressionTree) vt) && this.env.isSub(typeOf(vp), VECTOR2F)) {
					d.a = new ArrayList<>();
					d.a.addAll(range(vt));
					d.a.add(".x()");
					d.b = new ArrayList<>();
					d.b.addAll(range(vt));
					d.b.add(".y()");
					d.aText = vt + ".x()";
					d.bText = vt + ".y()";
					return d;
				}
			}
			d.failure = "the Vector2f of the Dimension2f is not built inline";
			return d;
		}

		// ------------------------------------------------------------------ LinearLayout border

		private void linearBorder(final MethodInvocationTree mi, final TreePath path, final String name, final boolean explicit) {
			final Dim2 d = parseDim2(child(path, mi.getArguments().get(0)));
			final String old = snippet(nameStart(mi), end(mi));
			if (d.failure != null || d.maxValue) {
				undecided(start(mi), old, d.failure != null ? d.failure : "border built from MAX_VALUE", "port by hand to padding(float)");
				return;
			}
			if (!d.aText.equals(d.bText)) {
				undecided(start(mi), old, "border with different horizontal and vertical sizes (" + d.aText + ", " + d.bText + ")", "padding(float) is uniform: use two nested layouts or margins");
				return;
			}
			final List<Object> parts = new ArrayList<>();
			parts.add((name.equals("border") ? "padding(" : "setPadding("));
			parts.addAll(d.a);
			parts.add(")");
			replaceCall(mi, "linear.border", parts.toArray());
		}

		// ------------------------------------------------------------------ Box family

		private boolean boxFamily(final MethodInvocationTree mi, final TreePath path, final ExecutableElement m, final String name) {
			final String old = snippet(nameStart(mi), end(mi));
			switch (name) {
			case "getPadding":
			case "getMargin":
			case "getBorderWidth":
			case "getCornerRadius": {
				final TreePath parent = path.getParentPath();
				final Tree pl = parent == null ? null : parent.getLeaf();
				if (pl instanceof MemberSelectTree pms && pms.getIdentifier().contentEquals("getPixel")) {
					undecided(start(mi), snippet(start(mi), end(pms) + 2), ".getPixel() on the Box getter " + name + "()", "drop .getPixel(): the getter now returns Insets / BorderRadius in logical pixels (null = theme)");
				} else {
					undecided(start(mi), old, "Box getter " + name + "() now returns Insets / BorderRadius (logical px, null = theme)", "adapt the caller");
				}
				return true;
			}
			case "padding":
			case "setPadding":
			case "margin":
			case "setMargin":
			case "setBorderWidth":
			case "borderWidth": {
				if (!paramIs(m, 0, DIMINSETS)) {
					return false;
				}
				final String base = name.endsWith("adding") ? "padding" : name.endsWith("argin") ? "margin" : "borderWidth";
				final Quad q = parseQuad(child(path, mi.getArguments().get(0)), true);
				if (q.failure != null) {
					undecided(start(mi), old, q.failure, "port by hand to " + base + "(float...) or setX(Insets)");
					return true;
				}
				final List<Object> parts = new ArrayList<>();
				final int n = q.values.size();
				if (base.equals("borderWidth") && n != 1) {
					if (n == 2 && (!q.texts.get(0).matches("[\\w.]+") || !q.texts.get(1).matches("[\\w.]+"))) {
						undecided(start(mi), old, "2-value border width with a complex expression", "port by hand to setBorderWidth(new Insets(t, r, b, l))");
						return true;
					}
					parts.add("setBorderWidth(new Insets(");
					if (n == 2) {
						parts.addAll(q.values.get(0));
						parts.add(", ");
						parts.addAll(q.values.get(1));
						parts.add(", ");
						parts.addAll(q.values.get(0));
						parts.add(", ");
						parts.addAll(q.values.get(1));
					} else {
						join(parts, q.values);
					}
					parts.add("))");
					this.usesInsets = true;
				} else {
					parts.add(base + "(");
					join(parts, q.values);
					parts.add(")");
				}
				replaceCall(mi, "box.insets", parts.toArray());
				return true;
			}
			case "cornerRadius":
			case "setCornerRadius": {
				if (!paramIs(m, 0, DIMRADIUS)) {
					return false;
				}
				final Quad q = parseQuad(child(path, mi.getArguments().get(0)), false);
				if (q.failure != null) {
					undecided(start(mi), old, q.failure, "port by hand to cornerRadius(float...)");
					return true;
				}
				if (q.values.size() != 1 && q.values.size() != 4) {
					undecided(start(mi), old, "corner radius with " + q.values.size() + " values", "cornerRadius takes 1 or 4 values");
					return true;
				}
				final List<Object> parts = new ArrayList<>();
				parts.add("cornerRadius(");
				join(parts, q.values);
				parts.add(")");
				replaceCall(mi, "box.radius", parts.toArray());
				return true;
			}
			default:
				return false;
			}
		}

		private void join(final List<Object> parts, final List<List<Object>> values) {
			for (int i = 0; i < values.size(); i++) {
				if (i > 0) {
					parts.add(", ");
				}
				parts.addAll(values.get(i));
			}
		}

		/** Parse new DimensionInsets(...) / DimensionBorderRadius(...) / ZERO into 1, 2 or 4 values. */
		private Quad parseQuad(final TreePath p0, final boolean insets) {
			final Quad q = new Quad();
			final TreePath p = stripPath(p0);
			final Tree t = p.getLeaf();
			final String dimFqn = insets ? DIMINSETS : DIMRADIUS;
			final String plainFqn = insets ? INSETS : BORDERRADIUS;
			if (t instanceof IdentifierTree || t instanceof MemberSelectTree) {
				final Element e = elementOf(p);
				if (e instanceof VariableElement ve && ve.getSimpleName().contentEquals("ZERO") && ve.getEnclosingElement() instanceof TypeElement te && te.getQualifiedName().contentEquals(dimFqn)) {
					q.values.add(new ArrayList<>(List.of("0")));
					q.texts.add("0");
					return q;
				}
				q.failure = "value is not built inline (" + t + ")";
				return q;
			}
			if (!(t instanceof NewClassTree nc) || !this.env.isSub(typeOf(p), dimFqn)) {
				q.failure = "value is not built inline";
				return q;
			}
			final List<? extends ExpressionTree> args = nc.getArguments();
			if (args.isEmpty()) {
				q.values.add(new ArrayList<>(List.of("0")));
				q.texts.add("0");
				return q;
			}
			if (args.size() == 2 && this.env.isSub(typeOf(child(p, args.get(0))), plainFqn)) {
				final String unit = distanceName(child(p, args.get(1)));
				if (!"PIXEL".equals(unit)) {
					q.failure = "unit " + unit + " of the " + (insets ? "DimensionInsets" : "DimensionBorderRadius") + " is not pixels";
					return q;
				}
				return parseQuadArgs(q, p, args.get(0), plainFqn);
			}
			if (args.size() == 1 && this.env.isSub(typeOf(child(p, args.get(0))), plainFqn)) {
				return parseQuadArgs(q, p, args.get(0), plainFqn);
			}
			// plain floats: (a), (v, h), (t, r, b, l)
			if (args.size() == 1 || args.size() == 2 || args.size() == 4) {
				for (final ExpressionTree a : args) {
					final TypeMirror at = typeOf(child(p, a));
					if (at == null || !at.getKind().isPrimitive()) {
						q.failure = "argument " + a + " is not a number";
						return q;
					}
					q.values.add(range(a));
					q.texts.add(a.toString());
				}
				return q;
			}
			q.failure = "unexpected constructor";
			return q;
		}

		private Quad parseQuadArgs(final Quad q, final TreePath p, final ExpressionTree arg, final String plainFqn) {
			final TreePath ip = stripPath(child(p, arg));
			if (!(ip.getLeaf() instanceof NewClassTree in) || !this.env.isSub(typeOf(ip), plainFqn)) {
				q.failure = "the Insets / BorderRadius is not built inline";
				return q;
			}
			if (in.getArguments().size() != 1 && in.getArguments().size() != 4) {
				q.failure = "unexpected Insets / BorderRadius constructor";
				return q;
			}
			for (final ExpressionTree a : in.getArguments()) {
				q.values.add(range(a));
				q.texts.add(a.toString());
			}
			return q;
		}

		// ------------------------------------------------------------------ Grid

		private boolean gridCall(final MethodInvocationTree mi, final TreePath path, final ExecutableElement m, final String name, final boolean explicit, final Subject recv) {
			final String old = snippet(nameStart(mi), end(mi));
			final List<? extends ExpressionTree> args = mi.getArguments();
			if (recv != null) {
				recv.find().gridSeen = true;
				touch(recv.find(), mi);
			}
			switch (name) {
			case "columns":
			case "setColNumber":
				deleteCall(mi, path, "grid.colcount", explicit);
				return true;
			case "setColSize":
				renameCall(mi, "columnWidth", "grid.colsize");
				return true;
			case "setRowSize":
			case "rowSize":
				renameCall(mi, "rowHeight", "grid.rowsize");
				return true;
			case "gravityTop":
			case "setGravityTop":
				if (recv != null) {
					recv.find().hasGravityTop = true;
				}
				deleteCall(mi, path, "grid.gravity", explicit);
				return true;
			case "gravityBottom":
			case "setGravityBottom":
				if (deleteCall(mi, path, "grid.gravity", explicit)) {
					note(start(mi), old, "gravityBottom removed: rows now go top-down", "revert the row order by hand (row index = rowCount - 1 - old row) if the bottom-up order mattered");
				}
				return true;
			case "border":
			case "setBorderSize": {
				if (!paramIs(m, 0, VECTOR2F)) {
					return false;
				}
				final TreePath ap = stripPath(child(path, args.get(0)));
				if (ap.getLeaf() instanceof NewClassTree vn && vn.getArguments().size() == 2 && vn.getArguments().get(0).toString().equals(vn.getArguments().get(1).toString())) {
					final List<Object> parts = new ArrayList<>();
					parts.add("padding(");
					parts.addAll(range(vn.getArguments().get(0)));
					parts.add(")");
					replaceCall(mi, "grid.border", parts.toArray());
				} else {
					undecided(start(mi), old, "Grid border with different or non-literal horizontal and vertical sizes", "padding(float) is uniform");
				}
				return true;
			}
			case "subWidgetAdd":
			case "add": {
				if (args.size() != 3 || m.getParameters().get(0).asType().getKind() != TypeKind.INT) {
					return false;
				}
				final List<Object> parts = new ArrayList<>();
				parts.add("add(");
				parts.addAll(range(args.get(2)));
				parts.add(", ");
				parts.addAll(range(args.get(1)));
				parts.add(", ");
				parts.addAll(range(args.get(0)));
				parts.add(")");
				replaceCall(mi, "grid.add", parts.toArray());
				return true;
			}
			case "subWidgetRemove":
			case "subWidgetUnLink": {
				if (args.size() != 2) {
					return false;
				}
				if (name.equals("subWidgetUnLink")) {
					undecided(start(mi), old, "Grid.subWidgetUnLink(col, row) has no equivalent", "use removeAt(row, column) or reparent by hand");
					return true;
				}
				final List<Object> parts = new ArrayList<>();
				parts.add("removeAt(");
				parts.addAll(range(args.get(1)));
				parts.add(", ");
				parts.addAll(range(args.get(0)));
				parts.add(")");
				replaceCall(mi, "grid.remove", parts.toArray());
				return true;
			}
			default:
				return false;
			}
		}

		// ------------------------------------------------------------------ Icon / Image

		private void iconImageSize(final MethodInvocationTree mi, final TreePath path, final String name, final String rule) {
			final List<? extends ExpressionTree> args = mi.getArguments();
			final ExpressionTree dimArg = args.get(args.size() - 1);
			final Dim2 d = parseDim2(child(path, dimArg));
			final String old = snippet(nameStart(mi), end(mi));
			if (d.failure != null || d.maxValue) {
				undecided(start(mi), old, d.failure != null ? d.failure : "size from MAX_VALUE", "port by hand to the float version");
				return;
			}
			final boolean isIcon = rule.startsWith("icon");
			final boolean wantsTwo = name.equals("imageSize") || name.equals("setImageSize");
			if (!wantsTwo && !d.aText.equals(d.bText)) {
				undecided(start(mi), old, "width and height differ (" + d.aText + ", " + d.bText + ") but the new setter takes one float", isIcon ? "iconSize is square now: pick one value" : "pick one value or wrap the image");
				return;
			}
			if ("POURCENT".equals(d.unit)) {
				undecided(start(mi), old, "size in percent of the window", "compute the pixel size by hand");
				return;
			}
			final List<Object> parts = new ArrayList<>();
			String newName = name;
			if (name.equals("setImageSize")) {
				newName = "imageSize";
			} else if (name.equals("setBorder")) {
				newName = "border";
			}
			parts.add(newName + "(");
			for (int i = 0; i < args.size() - 1; i++) {
				parts.addAll(range(args.get(i)));
				parts.add(", ");
			}
			parts.addAll(d.a);
			if (wantsTwo) {
				parts.add(", ");
				parts.addAll(d.b);
			}
			parts.add(")");
			replaceCall(mi, rule, parts.toArray());
			if (d.unit != null && !d.unit.equals("PIXEL")) {
				note(start(mi), old, "unit " + d.unit + " was read as pixels, the number is kept", "convert the value if a physical size was meant");
			}
		}

		// ===========================================================================================
		// Resolution (after the whole file was scanned)
		// ===========================================================================================

		private TypeMirror parentTypeOf(final Attach a) {
			final Subject ps = a.parent == null ? null : a.parent.find();
			if (ps != null && !ps.creationTypes.isEmpty()) {
				final TypeMirror c = bestType(ps);
				if (this.env.isSub(c, WIDGET) && (a.parentType == null || this.types.isSubtype(this.types.erasure(c), this.types.erasure(a.parentType)))) {
					return c;
				}
			}
			return a.parentType;
		}

		private Axis[] axesFor(final Attach a) {
			final TypeMirror t = parentTypeOf(a);
			final String n = a.method;
			if (this.env.isSub(t, DIALOG) && (n.equals("footer") || n.equals("addFooterWidget"))) {
				return new Axis[] { Axis.H };
			}
			if (this.env.isSub(t, SECTION)) {
				return n.equals("add") || n.startsWith("subWidgetAdd") ? new Axis[] { Axis.V } : new Axis[] { Axis.NONE };
			}
			if (this.env.isSub(t, LINEAR)) {
				return linearAxes(a);
			}
			if (this.env.isSub(t, SCROLLVIEW)) {
				return new Axis[] { Axis.SCROLL };
			}
			return new Axis[] { Axis.NONE };
		}

		private Axis[] linearAxes(final Attach a) {
			final TypeMirror t = parentTypeOf(a);
			if (this.env.isSub(t, ROW) || this.env.isSub(t, MENUBAR) || this.env.isSub(t, NUMBERFIELD)) {
				return new Axis[] { Axis.H };
			}
			if (this.env.isSub(t, COLUMN)) {
				return new Axis[] { Axis.V };
			}
			final Subject ps = a.parent == null ? null : a.parent.find();
			if (ps != null && !ps.modes.isEmpty()) {
				return ps.modes.toArray(new Axis[0]);
			}
			final boolean known = ps != null && ps.knownOrigin;
			for (final TypeElement c : this.env.chain(t)) {
				final Set<Axis> cm = MigrateLayout.this.classModes.get(c.getQualifiedName().toString());
				if (cm != null && !cm.isEmpty()) {
					return cm.toArray(new Axis[0]);
				}
				final String q = c.getQualifiedName().toString();
				if (q.equals(LINEAR)) {
					return known ? new Axis[] { Axis.H } : new Axis[] { Axis.H, Axis.V };
				}
				if (q.equals(RADIOGROUP)) {
					return known ? new Axis[] { Axis.V } : new Axis[] { Axis.H, Axis.V };
				}
			}
			return new Axis[] { Axis.H, Axis.V };
		}

		private TypeMirror bestType(final Subject s) {
			TypeMirror best = null;
			for (final TypeMirror t : s.creationTypes) {
				if (best == null || this.types.isSubtype(this.types.erasure(t), this.types.erasure(best))) {
					best = t;
				}
			}
			return best != null ? best : s.declType;
		}

		/** Evaluate one parent context. */
		private Out evaluate(final Axis ctx, final boolean ex, final boolean ey, final boolean fx, final boolean fy, final boolean exE, final boolean eyE, final boolean fxE, final boolean fyE, final boolean container,
				final boolean newStretch, final boolean newGrow, final boolean force) {
			boolean growWant = false;
			boolean growExp = false;
			boolean stretchWant = false;
			boolean stretchExp = false;
			boolean extraGrowZero = false;
			switch (ctx) {
			case H:
				growWant = ex;
				growExp = exE;
				stretchWant = ey && (fy || container);
				stretchExp = eyE || fyE;
				break;
			case V:
				growWant = ey;
				growExp = eyE;
				stretchWant = ex && (fx || container);
				stretchExp = exE || fxE;
				break;
			case SCROLL:
				stretchWant = ex || ey;
				stretchExp = exE || eyE;
				break;
			default:
				stretchWant = ex || ey || fx || fy;
				stretchExp = exE || eyE || fxE || fyE;
				extraGrowZero = stretchExp && !stretchWant && newGrow;
				break;
			}
			final Out o = new Out();
			if (growExp && (force || growWant != newGrow)) {
				o.grow = growWant;
			}
			if (extraGrowZero) {
				o.grow = Boolean.FALSE;
			}
			if (stretchExp && (force || stretchWant != newStretch)) {
				o.stretch = stretchWant;
			}
			return o;
		}

		private void resolvePercents() {
			final Map<GroupKey, String> seen = new HashMap<>();
			for (final Object[] pe : this.percentEvents) {
				final Subject sub = pe[0] == null ? null : ((Subject) pe[0]).find();
				final Edit edit = (Edit) pe[4];
				if (sub == null) {
					addEdit(edit);
					continue;
				}
				final GroupKey k = new GroupKey(sub, (Tree) pe[1], (Tree) pe[2]);
				final String texts = (String) pe[3];
				if (!seen.containsKey(k)) {
					seen.put(k, texts);
					addEdit(edit);
				} else if (seen.get(k).equals(texts)) {
					final Edit del = deletionEdit((MethodInvocationTree) pe[5], (TreePath) pe[6], "minmax.percent-dup");
					if (del != null) {
						addEdit(del);
					}
				} else {
					undecided(edit.start, snippet(edit.start, edit.end), "minimum and maximum percent differ on the same widget", "widthPercent / heightPercent set one value: pick one");
				}
			}
		}

		void finish() {
			resolvePercents();
			resolveLayout();
			resolveSubjectNotes();
			String out = this.text;
			consolidateDeletions();
			if (!this.edits.isEmpty()) {
				out = apply();
				out = fixImports(out);
			}
			// merge into the global state
			MigrateLayout.this.sites.addAll(this.localSites);
			for (final Map.Entry<String, Integer> e : this.localCounts.entrySet()) {
				MigrateLayout.this.counts.merge(e.getKey(), e.getValue(), Integer::sum);
			}
			if (!out.equals(this.text)) {
				MigrateLayout.this.newTexts.put(this.file, out);
			}
		}

		private void resolveSubjectNotes() {
			final Set<Subject> seen = new HashSet<>();
			for (final Subject s0 : this.allSubjects) {
				final Subject s = s0.find();
				if (!seen.add(s)) {
					continue;
				}
				final TypeMirror bt = bestType(s);
				// Buttons
				if (!s.creationTypes.isEmpty() && this.env.isSub(bt, BUTTON)) {
					MigrateLayout.this.buttonsTotal++;
					boolean explicit = false;
					for (final LayoutEvent ev : this.events) {
						if (ev.subject.find() == s && (ev.ex != null || ev.ey != null)) {
							explicit = true;
						}
					}
					if (!explicit) {
						MigrateLayout.this.buttonsNoExpand++;
						if (MigrateLayout.this.options.keepButtonExpand) {
							keepButton(s, bt);
						}
					}
				}
				// Grids
				if (this.env.isSub(bt, GRID) && (s.gridSeen || !s.creationTypes.isEmpty()) && !s.isThis) {
					MigrateLayout.this.gridsTotal++;
					if (!s.hasGravityTop) {
						MigrateLayout.this.gridsNoTop++;
						final Tree at = s.anchorTree;
						if (at != null) {
							note(start(at), snippet(start(at), Math.min(end(at), start(at) + 100)), "Grid never called gravityTop: rows now go top-down (row 0 was at the bottom)", "check the row order, add rows in the reverse order or index from the other end");
						}
					}
				}
			}
		}

		private void keepButton(final Subject s, final TypeMirror bt) {
			final Tree ct = s.creationTree;
			if (ct == null) {
				return;
			}
			final Axis[] ctxs = contextsOf(s);
			Out first = null;
			for (final Axis c : ctxs) {
				final Out o = evaluate(c, true, true, true, true, true, true, true, true, this.env.isOldContainer(bt), this.env.newStretchDefault(bt), this.env.newGrowDefault(bt), false);
				if (first == null) {
					first = o;
				} else if (!first.sameAs(o)) {
					undecided(start(ct), snippet(start(ct), Math.min(end(ct), start(ct) + 100)), "Button without explicit expand attached to parents of different kinds", "add .grow() / .stretch() by hand where the old button expanded");
					return;
				}
			}
			if (first == null || first.isEmpty()) {
				return;
			}
			addEdit(new Edit(start(ct), end(ct), "button.keep", range(ct).get(0), chainText(first)));
			MigrateLayout.this.buttonsKept++;
		}

		private Axis[] contextsOf(final Subject s) {
			final LinkedHashSet<Axis> out = new LinkedHashSet<>();
			boolean any = false;
			for (final Attach a : this.attaches) {
				if (a.child.find() == s) {
					any = true;
					out.addAll(Arrays.asList(axesFor(a)));
				}
			}
			if (!any) {
				out.add(Axis.H);
				out.add(Axis.V);
			}
			return out.toArray(new Axis[0]);
		}

		private String chainText(final Out o) {
			final StringBuilder b = new StringBuilder();
			if (o.grow != null) {
				b.append(o.grow ? ".grow()" : ".grow(0)");
			}
			if (o.stretch != null) {
				b.append(o.stretch ? ".stretch()" : ".stretch(false)");
			}
			return b.toString();
		}

		private void resolveLayout() {
			final Map<GroupKey, List<LayoutEvent>> groups = new LinkedHashMap<>();
			for (final LayoutEvent ev : this.events) {
				groups.computeIfAbsent(new GroupKey(ev.subject.find(), ev.body, ev.block), k -> new ArrayList<>()).add(ev);
			}
			final Map<Subject, Integer> groupCount = new HashMap<>();
			for (final GroupKey k : groups.keySet()) {
				groupCount.merge(k.subject(), 1, Integer::sum);
			}
			// groups of the same widget and body whose blocks are nested are not independent (an "if" and the code around it)
			final Set<GroupKey> nested = new HashSet<>();
			final List<GroupKey> keys = new ArrayList<>(groups.keySet());
			for (int i = 0; i < keys.size(); i++) {
				for (int j = i + 1; j < keys.size(); j++) {
					final GroupKey a = keys.get(i);
					final GroupKey b = keys.get(j);
					if (a.subject() == b.subject() && a.body() == b.body() && a.block() != null && b.block() != null && a.block() != b.block() && (contains(a.block(), b.block()) || contains(b.block(), a.block()))) {
						nested.add(a);
						nested.add(b);
					}
				}
			}
			for (final Map.Entry<GroupKey, List<LayoutEvent>> g : groups.entrySet()) {
				final List<LayoutEvent> evs = g.getValue();
				evs.sort(Comparator.comparingInt(e -> e.nameStart));
				if (nested.contains(g.getKey())) {
					final LayoutEvent f = evs.get(0);
					undecided(f.nameStart, snippet(f.nameStart, end(f.call)) + (evs.size() > 1 ? "  (+" + (evs.size() - 1) + " more call(s))" : ""), "layout calls of the same widget in nested blocks (conditional code mixed with the code around it)",
							"merge by hand: the values of the inner block override the outer ones only when it runs");
					continue;
				}
				resolveGroup(g.getKey().subject(), evs, groupCount.get(g.getKey().subject()) > 1);
			}
		}

		private boolean contains(final Tree outer, final Tree inner) {
			return start(outer) <= start(inner) && end(inner) <= end(outer);
		}

		private void resolveGroup(final Subject s, final List<LayoutEvent> evs, final boolean force) {
			final LayoutEvent first = evs.get(0);
			final String oldText = snippet(first.nameStart, end(first.call)) + (evs.size() > 1 ? "  (+" + (evs.size() - 1) + " more call(s) on the same widget)" : "");
			for (final LayoutEvent ev : evs) {
				if (ev.nonConstant) {
					undecided(ev.nameStart, snippet(ev.nameStart, end(ev.call)), "non-constant argument in " + ev.name + "()", "port by hand: if (flag) w.grow() ... or .grow(flag ? 1 : 0)");
					return;
				}
				if (!(ev.call.getMethodSelect() instanceof MemberSelectTree)) {
					final TreePath pp = ev.path.getParentPath();
					if (!(pp != null && pp.getLeaf() instanceof ExpressionStatementTree)) {
						undecided(ev.nameStart, snippet(ev.nameStart, end(ev.call)), "implicit-receiver " + ev.name + "() used inside an expression", "port by hand");
						return;
					}
				}
			}
			Boolean ex = null;
			Boolean ey = null;
			Boolean fx = null;
			Boolean fy = null;
			for (final LayoutEvent ev : evs) {
				ex = ev.ex != null ? ev.ex : ex;
				ey = ev.ey != null ? ev.ey : ey;
				fx = ev.fx != null ? ev.fx : fx;
				fy = ev.fy != null ? ev.fy : fy;
			}
			final TypeMirror bt = bestType(s);
			final boolean defTrue = this.env.oldDefaultTrue(bt) || s.flexSpacer;
			final boolean defFill = this.env.oldDefaultTrue(bt);
			boolean exE = ex != null;
			boolean eyE = ey != null;
			final boolean fxE = fx != null;
			final boolean fyE = fy != null;
			if (MigrateLayout.this.options.keepButtonExpand && this.env.isSub(bt, BUTTON) && !exE && !eyE) {
				exE = true;
				eyE = true;
			}
			final boolean vex = ex != null ? ex : defTrue;
			final boolean vey = ey != null ? ey : defTrue;
			final boolean vfx = fx != null ? fx : defFill;
			final boolean vfy = fy != null ? fy : defFill;
			final boolean container = this.env.isOldContainer(bt);
			final boolean newStretch = this.env.newStretchDefault(bt);
			final boolean newGrow = this.env.newGrowDefault(bt);
			final Axis[] ctxs = contextsOf(s);
			Out result = null;
			for (final Axis c : ctxs) {
				final Out o = evaluate(c, vex, vey, vfx, vfy, exE, eyE, fxE, fyE, container, newStretch, newGrow, force);
				if (result == null) {
					result = o;
				} else if (!result.sameAs(o)) {
					final boolean unknown = ctxs.length > 0 && !hasAttach(s);
					undecided(first.nameStart, oldText, unknown ? "parent unknown and the values are not symmetric (expand " + vex + "/" + vey + ", fill " + vfx + "/" + vfy + ")" : "attached to parents that need different results (" + Arrays.toString(ctxs) + ")",
							"decide by hand: grow = share of the free space along the parent's axis, stretch = whole slot across it");
					return;
				}
			}
			if (hasAttach(s) == false) {
				localCount("layout.parent-unknown");
			}
			emitGroup(evs, result);
			localCount("layout.group");
			if (result.grow != null) {
				localCount("layout.grow-emitted");
			}
			if (result.stretch != null) {
				localCount("layout.stretch-emitted");
			}
		}

		private boolean hasAttach(final Subject s) {
			for (final Attach a : this.attaches) {
				if (a.child.find() == s) {
					return true;
				}
			}
			return false;
		}

		private void emitGroup(final List<LayoutEvent> evs, final Out out) {
			final LayoutEvent first = evs.get(0);
			final List<Edit> pending = new ArrayList<>();
			// first call: replacement or deletion
			final MethodInvocationTree mi = first.call;
			final TreePath parent = first.path.getParentPath();
			final boolean stmt = parent != null && parent.getLeaf() instanceof ExpressionStatementTree;
			final boolean explicit = mi.getMethodSelect() instanceof MemberSelectTree;
			final MemberSelectTree ms = explicit ? (MemberSelectTree) mi.getMethodSelect() : null;
			final boolean stmtForm = stmt && (!explicit || isSimple(ms.getExpression()));
			if (out.isEmpty()) {
				final Edit e = deletionEdit(mi, first.path, "layout.delete");
				if (e == null) {
					undecided(first.nameStart, snippet(first.nameStart, end(mi)), "cannot delete the call", "port by hand");
					return;
				}
				pending.add(e);
			} else if (stmtForm) {
				final List<String> stmts = new ArrayList<>();
				if (out.grow != null) {
					stmts.add("setGrow(" + (out.grow ? "1" : "0") + ");");
				}
				if (out.stretch != null) {
					stmts.add("setStretch(" + (out.stretch ? "true" : "false") + ");");
				}
				final int s = start(parent.getLeaf());
				final int e = end(parent.getLeaf());
				final int ls = this.text.lastIndexOf('\n', s - 1) + 1;
				final String indent = this.text.substring(ls, s).isBlank() ? this.text.substring(ls, s) : " ";
				final boolean inBlock = parent.getParentPath() != null && (parent.getParentPath().getLeaf() instanceof BlockTree || parent.getParentPath().getLeaf() instanceof CaseTree);
				final List<Object> parts = new ArrayList<>();
				if (!inBlock && stmts.size() > 1) {
					parts.add("{ ");
				}
				for (int i = 0; i < stmts.size(); i++) {
					if (i > 0) {
						parts.add(inBlock ? this.eol + indent : " ");
					}
					if (explicit) {
						parts.addAll(range(ms.getExpression()));
						parts.add("." + stmts.get(i));
					} else {
						parts.add(stmts.get(i));
					}
				}
				if (!inBlock && stmts.size() > 1) {
					parts.add(" }");
				}
				pending.add(new Edit(s, e, "layout.replace", parts.toArray()));
			} else {
				if (!explicit) {
					undecided(first.nameStart, snippet(first.nameStart, end(mi)), "implicit-receiver call in a chain", "port by hand");
					return;
				}
				pending.add(new Edit(dotPos(ms), end(mi), "layout.replace", chainText(out)));
			}
			for (int i = 1; i < evs.size(); i++) {
				final LayoutEvent ev = evs.get(i);
				final Edit e = deletionEdit(ev.call, ev.path, "layout.delete");
				if (e == null) {
					undecided(ev.nameStart, snippet(ev.nameStart, end(ev.call)), "cannot delete the call", "port by hand");
					return;
				}
				pending.add(e);
			}
			for (final Edit e : pending) {
				addEdit(e);
			}
		}

		// ===========================================================================================
		// Edit application and imports
		// ===========================================================================================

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
						MigrateLayout.this.conflicts++;
						undecided(e.start, snippet(e.start, e.end), "overlapping edits (" + e.rule + " vs " + t.rule + ")", "port by hand");
					}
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
			final List<Edit> out = new ArrayList<>();
			int lastEnd = -1;
			for (final Edit c : l) {
				if (c.start >= lastEnd) {
					out.add(c);
					lastEnd = c.end;
				}
			}
			return out;
		}

		private String stripComments(final String s) {
			final StringBuilder b = new StringBuilder(s.length());
			int i = 0;
			final int n = s.length();
			while (i < n) {
				final char c = s.charAt(i);
				if (c == '"' || c == '\'') {
					final char q = c;
					b.append(c);
					i++;
					while (i < n && s.charAt(i) != q) {
						if (s.charAt(i) == '\\') {
							b.append(s.charAt(i++));
						}
						if (i < n) {
							b.append(s.charAt(i++));
						}
					}
					if (i < n) {
						b.append(s.charAt(i++));
					}
				} else if (c == '/' && i + 1 < n && s.charAt(i + 1) == '/') {
					while (i < n && s.charAt(i) != '\n') {
						i++;
					}
				} else if (c == '/' && i + 1 < n && s.charAt(i + 1) == '*') {
					final int e = s.indexOf("*/", i + 2);
					i = e < 0 ? n : e + 2;
				} else {
					b.append(c);
					i++;
				}
			}
			return b.toString();
		}

		private String fixImports(final String in) {
			final Pattern imp = Pattern.compile("^import\\s+(static\\s+)?([\\w.]+(?:\\.\\*)?)\\s*;[ \\t]*\\r?\\n?", Pattern.MULTILINE);
			final String body = stripComments(imp.matcher(in).replaceAll(""));
			final Matcher m = imp.matcher(in);
			final StringBuilder out = new StringBuilder();
			int pos = 0;
			final List<String> existing = new ArrayList<>();
			while (m.find()) {
				out.append(in, pos, m.start());
				pos = m.end();
				final boolean isStatic = m.group(1) != null;
				final String fq = m.group(2);
				final String simple = fq.substring(fq.lastIndexOf('.') + 1);
				existing.add((isStatic ? "static " : "") + fq);
				if (!isStatic && REMOVABLE_IMPORTS.contains(simple) && (fq.startsWith("org.atriasoft.ewol.") || fq.startsWith("org.atriasoft.etk."))) {
					final boolean used = Pattern.compile("\\b" + simple + "\\b").matcher(body).find();
					if (!used || simple.equals("Gravity")) {
						localCount("import.removed");
						continue;
					}
				}
				out.append(m.group());
			}
			out.append(in.substring(pos));
			String result = out.toString();
			if (Pattern.compile("\\bAlignment\\b").matcher(body).find() && !this.pkg.equals("org.atriasoft.ewol.widget") && existing.stream().noneMatch(x -> x.endsWith(".Alignment"))) {
				result = addImport(result, ALIGNMENT_FQN);
				localCount("import.added");
			}
			if (this.usesInsets && !this.pkg.equals("org.atriasoft.etk") && existing.stream().noneMatch(x -> x.endsWith(".Insets") && !x.endsWith("DimensionInsets"))) {
				result = addImport(result, INSETS);
				localCount("import.added");
			}
			return result;
		}

		private String addImport(final String in, final String fq) {
			final Pattern imp = Pattern.compile("^import\\s+([\\w.]+(?:\\.\\*)?)\\s*;[ \\t]*\\r?\\n", Pattern.MULTILINE);
			final Matcher m = imp.matcher(in);
			int insertAt = -1;
			int lastEnd = -1;
			while (m.find()) {
				lastEnd = m.end();
				if (insertAt < 0 && m.group(1).compareTo(fq) > 0) {
					insertAt = m.start();
				}
			}
			final String line = "import " + fq + ";" + this.eol;
			if (insertAt >= 0) {
				return in.substring(0, insertAt) + line + in.substring(insertAt);
			}
			if (lastEnd >= 0) {
				return in.substring(0, lastEnd) + line + in.substring(lastEnd);
			}
			final Matcher pm = Pattern.compile("^package\\s+[\\w.]+\\s*;[ \\t]*\\r?\\n", Pattern.MULTILINE).matcher(in);
			if (pm.find()) {
				return in.substring(0, pm.end()) + this.eol + line + in.substring(pm.end());
			}
			return line + in;
		}
	}

	// ===========================================================================================
	// Report
	// ===========================================================================================

	private void writeReport(final int fileCount) throws IOException {
		final Comparator<Site> bySite = Comparator.comparing((Site x) -> x.path).thenComparingInt(x -> x.line);
		final List<Site> undecided = this.sites.stream().filter(s -> !s.note).sorted(bySite).collect(Collectors.toList());
		final List<Site> notes = this.sites.stream().filter(s -> s.note).sorted(bySite).collect(Collectors.toList());
		try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(this.options.report, StandardCharsets.UTF_8))) {
			w.println("# Layout migration report");
			w.println();
			w.println("- roots: " + this.options.src.stream().map(this::relPath).collect(Collectors.joining(", ")));
			w.println("- options: keep-button-expand=" + this.options.keepButtonExpand + ", dry-run=" + this.options.dryRun);
			w.println("- files scanned: " + this.filesScanned + " (excluded: " + this.filesExcluded + "), files changed: " + this.newTexts.size());
			w.println("- javac errors while attributing (type resolution may be degraded around them): " + this.errorCount);
			w.println("- edit conflicts dropped: " + this.conflicts);
			w.println("- UNDECIDED sites (code left as it is): " + undecided.size() + "; notes (rewritten, to review): " + notes.size());
			w.println();
			w.println("## Counts per rule");
			w.println();
			w.println("| rule | count |");
			w.println("|---|---|");
			for (final Map.Entry<String, Integer> e : this.counts.entrySet()) {
				w.println("| " + e.getKey() + " | " + e.getValue() + " |");
			}
			w.println();
			w.println("## Buttons");
			w.println();
			w.println("- Button creations (merged by variable): " + this.buttonsTotal);
			w.println("- without any explicit expand (they change from expanding to natural size" + (this.options.keepButtonExpand ? ", grow/stretch added by --keep-button-expand to " + this.buttonsKept : " unless --keep-button-expand") + "): " + this.buttonsNoExpand);
			w.println("- Grids: " + this.gridsTotal + ", without gravityTop (rows now go top-down): " + this.gridsNoTop);
			w.println();
			w.println("## UNDECIDED: most common reasons");
			w.println();
			final Map<String, Integer> byReason = new TreeMap<>();
			for (final Site s : undecided) {
				byReason.merge(normalizeReason(s.reason), 1, Integer::sum);
			}
			w.println("| count | reason |");
			w.println("|---|---|");
			byReason.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(e -> w.println("| " + e.getValue() + " | " + e.getKey() + " |"));
			w.println();
			w.println("## Notes: most common");
			w.println();
			final Map<String, Integer> byNote = new TreeMap<>();
			for (final Site s : notes) {
				byNote.merge(normalizeReason(s.reason), 1, Integer::sum);
			}
			w.println("| count | note |");
			w.println("|---|---|");
			byNote.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(e -> w.println("| " + e.getValue() + " | " + e.getKey() + " |"));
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
			w.println("| site | old code | reason | suggestion |");
			w.println("|---|---|---|---|");
			for (final Site s : undecided) {
				w.println("| " + s.path + ":" + s.line + " | `" + s.old.replace("|", "\\|").replace("`", "'") + "` | " + s.reason.replace("|", "\\|") + " | " + s.suggestion.replace("|", "\\|") + " |");
			}
			w.println();
			w.println("## Notes (rewritten, to review)");
			w.println();
			w.println("| site | old code | note | suggestion |");
			w.println("|---|---|---|---|");
			for (final Site s : notes) {
				w.println("| " + s.path + ":" + s.line + " | `" + s.old.replace("|", "\\|").replace("`", "'") + "` | " + s.reason.replace("|", "\\|") + " | " + s.suggestion.replace("|", "\\|") + " |");
			}
		}
	}

	private static String normalizeReason(final String r) {
		return r.replaceAll("\\(.*?\\)", "(...)").replaceAll("\\b(expand|fill|set\\w+|\\w+Size)\\(\\)", "X()").replaceAll("\\bGravity\\.\\w+", "Gravity.X").replaceAll("\\bproperty\\w+", "propertyX").replaceAll("\\bmethod \\w+\\(\\)", "method m()")
				.replaceAll("\\bBox getter \\w+\\(\\)", "Box getter g()").replaceAll("\\bread of removed API \\w+\\(\\)", "read of removed API r()").replaceAll("\\bnon-constant argument in \\w+\\(\\)", "non-constant argument in x()")
				.replaceAll("\\bBox getter \\w+\\(\\) now", "Box getter now");
	}
}
