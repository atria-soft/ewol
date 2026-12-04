/*
 * MigrateEvents: context-aware source migration for the ewol "events and setters" API change (lot 4).
 *
 * ============================================================================================
 * README
 * ============================================================================================
 *
 * What it does
 * ------------
 * It rewrites Java sources written against the OLD ewol event API (esignal fields signalClick,
 * signalValue ... connected with connect / connectAuto / connectAutoRemoveObject, and the onXxx
 * helpers that were named after the old signals) to the NEW one (a constant per event, an onXxx
 * method on the widget that keeps its listener, setters that never emit, a plain-text Label).
 * It does not use regular expressions on the source: the sources are parsed AND ATTRIBUTED with the
 * JDK compiler API (javax.tools + com.sun.source) against the old ewol classes, so every decision
 * uses real symbols. A site is migrated only when its symbol belongs to org.atriasoft.ewol.*
 * (an application's own signalValidate / signalCancel / signalDone fields are esignal fields of
 * application classes and are never touched). The edits are textual replacements computed from the
 * tree positions, so the formatting of the rest of the file is kept.
 *
 * Usage
 * -----
 *   migrate-events.sh --src DIR [--src DIR...] [--sourcepath DIR...] --classpath FILE
 *                     --report FILE [--exclude SUFFIX...] [--dry-run] [--base DIR] [--batch N]
 *
 *   --src DIR              source root to REWRITE (repeatable). They are also on the source path.
 *   --sourcepath DIR       source root read only (repeatable).
 *   --classpath FILE       file holding a classpath (':' separated) of the OLD API: ewol classes
 *                          (before lot 4: commit 6698092) and every dependency (and, for an
 *                          application that extends ege widgets, ege before its own migration).
 *   --report FILE          markdown report to write.
 *   --exclude SUFFIX       a path suffix (repeatable): the file is read for symbols, never rewritten.
 *   --dry-run              compute and report, write nothing.
 *   --base DIR             report paths relative to DIR (default: the current directory).
 *   --batch N              number of files attributed per javac task (default 50, keeps memory low).
 *
 * The blocks between "// BEGIN fluent overrides" and "// END fluent overrides" are never touched.
 * Run it with `java -Xmx512m` (the wrapper does) and prefix it with `lourd -c`.
 *
 * The report lists every site as REWRITTEN (old and new code), UNDECIDED (the code is left as it is:
 * fix it by hand, the reason names the replacement) or NOTE (behaviour change to check by hand).
 *
 * Rewrites
 * --------
 * 1. Statement-form connections of an ewol signal field:
 *      w.signalX.connectAuto(owner, f)          f takes (self[, value])
 *      w.signalX.connect(owner, f)              (result unused)
 *      w.signalX.connectAutoRemoveObject(owner, f)   f takes ([value])
 *      w.signalX.connect(f)                     f takes ([value])
 *    become w.onY(g) (event table below). f may be
 *      - a method reference Cls::m: a static m(Cls self[, V v]) becomes a lambda calling
 *        Cls.m(owner[, v]); an instance method reference becomes owner::m; a reference with no
 *        owner (connectAutoRemoveObject, connect) is kept as it is;
 *      - a lambda: the self parameter is dropped and its uses are replaced by the owner when the
 *        owner is `this` or a simple name (else UNDECIDED); the owner argument is dropped.
 *    Value type changes (the listener is adapted): Select / RadioGroup signalSelectionChanged
 *    Integer -> onIndexChange(IntConsumer) (an explicit Integer parameter becomes int); Slider
 *    Float -> Double (a method reference to m(float) becomes a lambda calling v.floatValue()); NumberField
 *    Long -> Double (NOTE: the value is the number shown, not the scaled long); FileChooser
 *    signalValidate String -> onValidate(Consumer<Path>) (a String parameter that the body uses is
 *    rebuilt with path.toString()); SelectPopup / SelectList Integer -> IntConsumer;
 *    Section signalActivate / signalDeactivate -> onCheckedChange with a test on the value;
 *    MenuItem onSelect -> onClick; ThemeManager.signalThemeChanged.connectAuto(owner, f) ->
 *    ThemeManager.onChange(owner, f).
 *    UNDECIDED: a Connection kept in a variable, emit / disconnect / clear on an ewol signal,
 *    removed events (CheckBox / CheckMark / RadioMark / RadioButton signalClick, signalDown, signalUp,
 *    ProgressBar.signalValue, TextField.signalClick, Toast.signalDismiss), Widget.signalShortcut,
 *    shortCutAdd / shortCutClean / shortCutRemove, keepConnection, a signal field used as a value, a
 *    listener that is not a lambda or a method reference when its type changes, an owner that is not
 *    `this` or a simple name when the listener uses it.
 * 2. Renamed methods (attributed on the old symbols): Button onDown / onUp -> onPress / onRelease;
 *    Label / Icon / Image / SvgLabel onPressed -> onClick; onModify -> onChange; TextField onEnter ->
 *    onSubmit; onValueChange / onDoubleValueChange -> onChange; onColorChanged -> onChange;
 *    onSelectionChanged(Consumer<Integer>) -> onIndexChange (the BiConsumer overload is UNDECIDED: use
 *    onChange + getSelectedIndex); onSplitChange -> onChange; Section onActivate / onDeactivate ->
 *    onCheckedChange; Dialog.onCancel(action) -> cancelAction(action) (Dialog only, not ColorPickerDialog /
 *    FileChooser); MenuItem.enabled(b) -> disabled(!b) (the flip is written out: enabled(true) ->
 *    disabled(false)); isItemEnabled() -> !isDisabled(); NumberField.getValueAsDouble() -> getValue();
 *    Label.escape(x) -> TextBase.escapeMarkup(x) (NOTE: the text is plain now, drop the escape when it
 *    goes to setText).
 * 3. NumberField double API: when decimals(n) / setDecimals(n) with a literal n > 0 is set on the
 *    same receiver (same fluent chain, same local variable in the same method, same field of the file),
 *    the literal arguments of value / min / max / range / increment / setValue / setMin / setMax /
 *    setRange / setIncrement are divided by 10^n (150 with decimals(2) -> 1.5); non-literal arguments there,
 *    or a non-literal decimals, are UNDECIDED. Without decimals the long literals stay (widening).
 *    A NumberField getter (getValue / getMin / getMax / getIncrement, double now) that feeds a long or int
 *    context becomes Math.round(...) when the decimals are known to be 0, UNDECIDED otherwise.
 * 4. Slider getters (getValue / getMin / getMax / getStep, double now): `float f = s.getValue()` becomes
 *    `(float) s.getValue()`, `s.getValue().floatValue()` becomes `(float) s.getValue()`; markers given as
 *    a List<Float> are UNDECIDED.
 * 5. Label.setText is plain text now: new Label(lit), Label.create(lit), setText(lit), text(lit) with a
 *    text holding markup (<b> <i> <u> <br> <font> <center> <left> <right> <p> <justify>, or an entity) become
 *    new Label("").markup(lit), Label.create("").markup(lit), setMarkup(lit), markup(lit). A text built
 *    by concatenation counts when one of its literal parts holds markup. Button / CheckBox / RadioButton
 *    texts holding markup are UNDECIDED (no markup path there). A non-literal text is left alone.
 * 6. NOTE sites (behaviour change, nothing rewritten): a setter that used to emit and does not any more
 *    (CheckBox / CheckMark / RadioMark / RadioButton setChecked / toggle, Section.setChecked, Select /
 *    RadioGroup setSelectedIndex / setSelectedValue / setItems / addItem, Slider / NumberField setValue,
 *    SplitPane.setSplitPosition, TreeView.setSelectedNode, ColorPicker.setValue and their fluent forms)
 *    called in a class that also listens to that kind of widget (a setter in the construction chain of the
 *    widget, or on a local variable before its first listener, is not reported); a null argument to a
 *    setter that throws on null now; a raw TreeView type (TreeView<T> now).
 *
 * Event table (old field -> new method): see events-table.md of the lot 4 notes; it is the EV / GONE
 * registrations below.
 *
 * Known limits
 * ------------
 * - The expected type of a getter call is read from its direct context only (variable initializer,
 *   assignment, return, argument); a getter inside an arithmetic expression is left to the compiler.
 * - Decimals are tracked per receiver in one file: a NumberField configured by another class is not seen.
 * - Helper methods of the application that build a Label from a String are not followed.
 * ============================================================================================
 */

import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.CatchTree;
import com.sun.source.tree.ExpressionStatementTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.InstanceOfTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.LiteralTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.ParameterizedTypeTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.ReturnTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.UnaryTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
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
import java.util.Objects;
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
import javax.lang.model.type.DeclaredType;
import javax.lang.model.type.ExecutableType;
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

public final class MigrateEvents {

	// ===========================================================================================
	// Tables (by simple name of the declaring OLD class)
	// ===========================================================================================

	private static final String EWOL = "org.atriasoft.ewol.";
	private static final String ESIGNAL = "org.atriasoft.esignal.";
	private static final String TEXTBASE_FQN = "org.atriasoft.ewol.compositing.TextBase";

	/** What the value of an event becomes: the listener has to be adapted when it is INT, DOUBLE or PATH. */
	private enum Kind {
		NONE, SAME, INT, DOUBLE, PATH
	}

	/** An old signal field and what replaces it. */
	private static final class Ev {
		final String on;
		final boolean valued;
		final Kind kind;
		final String removed;
		final int special;
		final String arg;
		final String note;

		Ev(final String on, final boolean valued, final Kind kind, final String removed, final int special, final String arg, final String note) {
			this.on = on;
			this.valued = valued;
			this.kind = kind;
			this.removed = removed;
			this.special = special;
			this.arg = arg;
			this.note = note;
		}
	}

	private static final int SPECIAL_NONE = 0;
	private static final int SPECIAL_ACTIVATE = 1;
	private static final int SPECIAL_DEACTIVATE = 2;
	private static final int SPECIAL_THEME = 3;

	/** "Class.signalField" -> event. */
	private static final Map<String, Ev> EVENTS = new LinkedHashMap<>();

	private static void ev(final String classes, final String field, final String on, final boolean valued, final Kind kind, final String arg, final String note) {
		for (final String c : classes.split(",")) {
			EVENTS.put(c + "." + field, new Ev(on, valued, kind, null, SPECIAL_NONE, arg, note));
		}
	}

	private static void ev(final String classes, final String field, final String on) {
		ev(classes, field, on, false, Kind.NONE, "value", null);
	}

	private static void evValue(final String classes, final String field, final String on, final String arg) {
		ev(classes, field, on, true, Kind.SAME, arg, null);
	}

	private static void gone(final String classes, final String field, final String message) {
		for (final String c : classes.split(",")) {
			EVENTS.put(c + "." + field, new Ev(null, false, Kind.NONE, message, SPECIAL_NONE, "value", null));
		}
	}

	static {
		ev("Button", "signalClick", "onClick");
		ev("Button", "signalDown", "onPress");
		ev("Button", "signalUp", "onRelease");
		ev("Button", "signalEnter", "onHoverEnter");
		ev("Button", "signalLeave", "onHoverLeave");
		final String checks = "CheckBox,CheckMark,RadioMark,RadioButton";
		evValue(checks, "signalValue", "onChange", "checked");
		for (final String s : new String[] { "signalClick", "signalDown", "signalUp" }) {
			gone(checks, s, "removed: CheckBox / CheckMark / RadioMark / RadioButton emit only CHANGE (onChange(Consumer<Boolean>), the user toggles only)");
		}
		ev("Label,Icon,Image,SvgLabel", "signalPressed", "onClick");
		evValue("TextField", "signalModify", "onChange", "text");
		evValue("TextField", "signalEnter", "onSubmit", "text");
		gone("TextField", "signalClick", "removed: TextField has no click event any more (onFocus / onChange / onSubmit)");
		ev("NumberField", "signalValue", "onChange", true, Kind.DOUBLE, "value", "NumberField.CHANGE carries a Double: the number shown (decimals applied), not the scaled long of the old signalValue");
		evValue("NumberField", "signalValueDouble", "onChange", "value");
		ev("Slider", "signalValue", "onChange", true, Kind.DOUBLE, "value", null);
		ev("Select,RadioGroup", "signalSelectionChanged", "onIndexChange", true, Kind.INT, "index", null);
		evValue("SplitPane", "signalSplitChanged", "onChange", "position");
		gone("ProgressBar", "signalValue", "removed: ProgressBar emits nothing (it only shows a value)");
		EVENTS.put("Section.signalActivate", new Ev("onCheckedChange", false, Kind.NONE, null, SPECIAL_ACTIVATE, "checked", null));
		EVENTS.put("Section.signalDeactivate", new Ev("onCheckedChange", false, Kind.NONE, null, SPECIAL_DEACTIVATE, "checked", null));
		evValue("ColorPicker", "signalColorChanged", "onChange", "color");
		evValue("ColorPickerDialog", "signalColorChanged", "onChange", "color");
		evValue("ColorPickerDialog", "signalValidate", "onValidate", "color");
		ev("ColorPickerDialog", "signalCancel", "onCancel");
		ev("FileChooser", "signalValidate", "onValidate", true, Kind.PATH, "path", null);
		evValue("FileChooser", "signalValidatePaths", "onValidateAll", "paths");
		ev("FileChooser", "signalCancel", "onCancel");
		ev("Dialog", "signalClose", "onClose");
		ev("Popover", "signalDismissed", "onClose");
		ev("MenuPopup,SelectPopup", "signalClosed", "onClose");
		ev("SelectPopup", "signalSelectionChanged", "onChoose", true, Kind.INT, "index", null);
		ev("SelectList", "signalChoose", "onChoose", true, Kind.INT, "index", null);
		ev("SelectList", "signalCancel", "onCancel");
		ev("MenuItem", "signalClick", "onClick");
		evValue("TreeView", "signalSelect", "onSelect", "node");
		evValue("TreeView", "signalActivate", "onActivate", "node");
		evValue("TreeView", "signalExpand", "onExpand", "node");
		evValue("TreeView", "signalCollapse", "onCollapse", "node");
		evValue("TreeView", "signalColumnAction", "onColumnAction", "action");
		evValue("ColorControl", "signalChanged", "onChange", "color");
		ev("ColorPreview", "signalOldClicked", "onOldClick");
		evValue("ColorSwatches", "signalPick", "onPick", "color");
		ev("ColorField", "signalCommit", "onCommit");
		evValue("ColorField", "signalStep", "onStep", "step");
		evValue("PlacesList", "signalSelect", "onSelect", "place");
		evValue("FileList", "signalSelect", "onSelect", "entry");
		evValue("FileList", "signalSettle", "onSettle", "entry");
		evValue("FileList", "signalActivate", "onActivate", "entry");
		ev("FileList", "signalParent", "onParent");
		evValue("PathBar", "signalNavigate", "onNavigate", "path");
		ev("PathBar", "signalEdit", "onEdit");
		gone("Toast", "signalDismiss", "removed: the notification manager dismisses a Toast by itself");
		gone("Widget", "signalShortcut", "removed: use the public Widget.shortcut(String keys, Runnable action)");
		EVENTS.put("ThemeManager.signalThemeChanged", new Ev("onChange", true, Kind.SAME, null, SPECIAL_THEME, "theme", null));
	}

	/** A renamed listener method of the old API. */
	private static final class Ren {
		final String newName;
		final Ev ev;
		final String rule;

		Ren(final String newName, final Ev ev, final String rule) {
			this.newName = newName;
			this.ev = ev;
			this.rule = rule;
		}
	}

	/** "Class.method" -> rename. */
	private static final Map<String, Ren> RENAMES = new LinkedHashMap<>();

	private static void ren(final String classes, final String oldName, final String newName, final boolean valued, final Kind kind, final String arg, final String note) {
		for (final String c : classes.split(",")) {
			RENAMES.put(c + "." + oldName, new Ren(newName, new Ev(newName, valued, kind, null, SPECIAL_NONE, arg, note), "rename." + oldName + "->" + newName));
		}
	}

	static {
		ren("Button", "onDown", "onPress", false, Kind.NONE, "value", null);
		ren("Button", "onUp", "onRelease", false, Kind.NONE, "value", null);
		ren("Label,Icon,Image,SvgLabel", "onPressed", "onClick", false, Kind.NONE, "value", null);
		ren("TextField", "onModify", "onChange", true, Kind.SAME, "text", null);
		ren("TextField", "onEnter", "onSubmit", true, Kind.SAME, "text", null);
		ren("CheckBox,CheckMark,RadioMark,RadioButton", "onValueChange", "onChange", true, Kind.SAME, "checked", null);
		ren("Slider", "onValueChange", "onChange", true, Kind.DOUBLE, "value", null);
		ren("NumberField", "onValueChange", "onChange", true, Kind.DOUBLE, "value", "NumberField.CHANGE carries a Double: the number shown (decimals applied), not the scaled long of onValueChange");
		ren("NumberField", "onDoubleValueChange", "onChange", true, Kind.SAME, "value", null);
		ren("ColorPicker,ColorPickerDialog", "onColorChanged", "onChange", true, Kind.SAME, "color", null);
		ren("Select,RadioGroup", "onSelectionChanged", "onIndexChange", true, Kind.INT, "index", null);
		ren("SplitPane", "onSplitChange", "onChange", true, Kind.SAME, "position", null);
		ren("MenuItem", "onSelect", "onClick", false, Kind.NONE, "value", null);
		ren("Dialog", "onCancel", "cancelAction", false, Kind.NONE, "value", null);
		RENAMES.put("Section.onActivate", new Ren("onCheckedChange", new Ev("onCheckedChange", false, Kind.NONE, null, SPECIAL_ACTIVATE, "checked", null), "rename.onActivate->onCheckedChange"));
		RENAMES.put("Section.onDeactivate", new Ren("onCheckedChange", new Ev("onCheckedChange", false, Kind.NONE, null, SPECIAL_DEACTIVATE, "checked", null), "rename.onDeactivate->onCheckedChange"));
	}

	/** Esignal methods that connect a listener. */
	private static final Set<String> CONNECT_NAMES = new HashSet<>(Arrays.asList("connect", "connectAuto", "connectAutoRemoveObject"));

	/** Setters that used to emit and do not any more: class -> method names. */
	private static final Map<String, Set<String>> SETTERS = new HashMap<>();

	static {
		final Set<String> check = new HashSet<>(Arrays.asList("setChecked", "toggle", "checked"));
		for (final String c : new String[] { "CheckBox", "CheckMark", "RadioMark", "RadioButton", "Section" }) {
			SETTERS.put(c, check);
		}
		SETTERS.put("Select", new HashSet<>(Arrays.asList("setItems", "addItem", "setSelectedIndex", "setSelectedValue", "items", "item", "selectedIndex", "selectedValue")));
		SETTERS.put("RadioGroup", new HashSet<>(Arrays.asList("setSelectedIndex", "selectedIndex")));
		SETTERS.put("Slider", new HashSet<>(Arrays.asList("setValue", "value")));
		SETTERS.put("NumberField", new HashSet<>(Arrays.asList("setValue", "value")));
		SETTERS.put("SplitPane", new HashSet<>(Arrays.asList("setSplitPosition", "splitPosition")));
		SETTERS.put("TreeView", new HashSet<>(Arrays.asList("setSelectedNode")));
		SETTERS.put("ColorPicker", new HashSet<>(Arrays.asList("setValue", "value")));
	}

	/** Methods that throw on a null argument now: "Class.method". */
	private static final Set<String> NULL_THROWS = new HashSet<>(Arrays.asList("Icon.setSecondaryTint", "ColorPicker.setValue", "Label.setText", "Label.text"));

	private static final Set<String> NUMBERFIELD_SCALED = new HashSet<>(Arrays.asList("value", "setValue", "min", "setMin", "max", "setMax", "range", "setRange", "increment", "setIncrement"));
	private static final Set<String> NUMBERFIELD_GETTERS = new HashSet<>(Arrays.asList("getValue", "getMin", "getMax", "getIncrement"));
	private static final Set<String> SLIDER_GETTERS = new HashSet<>(Arrays.asList("getValue", "getMin", "getMax", "getStep"));
	private static final Set<String> BOX_METHODS = new HashSet<>(Arrays.asList("setText", "text", "label", "create"));

	private static final Pattern MARKUP = Pattern.compile("</?\\s*(br|font|b|bold|i|italic|u|underline|p|paragraph|center|left|right|justify)\\b[^<>]*/?>|&(lt|gt|amp|quot|apos|nbsp);", Pattern.CASE_INSENSITIVE);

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

	/** A listener registered on an ewol widget (to decide the setter notes). */
	private static final class Listen {
		final String top;
		final String group;
		final Element widget;
		final int pos;
		final int line;

		Listen(final String top, final String group, final Element widget, final int pos, final int line) {
			this.top = top;
			this.group = group;
			this.widget = widget;
			this.pos = pos;
			this.line = line;
		}
	}

	/** A call of a setter that does not emit any more. */
	private static final class SetterCall {
		final String top;
		final String group;
		final String name;
		final Element widget;
		final boolean local;
		final boolean creationChain;
		final int pos;
		final int end;

		SetterCall(final String top, final String group, final String name, final Element widget, final boolean local, final boolean creationChain, final int pos, final int end) {
			this.end = end;
			this.top = top;
			this.group = group;
			this.name = name;
			this.widget = widget;
			this.local = local;
			this.creationChain = creationChain;
			this.pos = pos;
		}
	}

	/** The decimals(...) calls of one NumberField receiver. */
	private static final class Decimals {
		final List<Integer> literals = new ArrayList<>();
		boolean nonLiteral = false;
		int firstPos = -1;
	}

	private record DecKey(Object scope, Object subject) {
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
	private int filesScanned = 0;
	private int filesExcluded = 0;
	private int conflicts = 0;

	private MigrateEvents(final Options options) {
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
		new MigrateEvents(o).run();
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
		this.filesScanned++;
		if (isExcluded(file)) {
			this.filesExcluded++;
			return;
		}
		final String text = cu.getSourceFile().getCharContent(true).toString();
		final UnitProcessor up = new UnitProcessor(env, cu, file, text);
		up.process();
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

		String fqnOf(final TypeMirror t) {
			if (!isRef(t)) {
				return null;
			}
			final Element e = this.types.asElement(this.types.erasure(t));
			return e instanceof TypeElement te ? te.getQualifiedName().toString() : null;
		}

		TypeMirror boxed(final String fqn) {
			final TypeElement e = te(fqn);
			return e == null ? null : e.asType();
		}

		/** "double", "float", "int", "long", "short", "byte" for a primitive or its box, else null. */
		String numKind(final TypeMirror t) {
			if (t == null) {
				return null;
			}
			switch (t.getKind()) {
			case DOUBLE:
				return "double";
			case FLOAT:
				return "float";
			case INT:
				return "int";
			case LONG:
				return "long";
			case SHORT:
				return "short";
			case BYTE:
				return "byte";
			default:
				break;
			}
			final String f = fqnOf(t);
			if (f == null) {
				return null;
			}
			switch (f) {
			case "java.lang.Double":
				return "double";
			case "java.lang.Float":
				return "float";
			case "java.lang.Integer":
				return "int";
			case "java.lang.Long":
				return "long";
			case "java.lang.Short":
				return "short";
			case "java.lang.Byte":
				return "byte";
			default:
				return null;
			}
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
		final Types types;
		final CompilationUnitTree cu;
		final SourcePositions sp;
		final Path file;
		final String rel;
		final String text;
		final String pkg;
		final String eol;
		final List<int[]> skip = new ArrayList<>();
		final List<Edit> edits = new ArrayList<>();
		final Map<String, Integer> localCounts = new TreeMap<>();
		final List<Site> localSites = new ArrayList<>();
		final Map<Tree, TreePath> pathCache = new HashMap<>();
		final Set<Tree> handledSignals = new HashSet<>();
		final Set<String> neededImports = new LinkedHashSet<>();
		final List<Listen> listens = new ArrayList<>();
		final List<SetterCall> setters = new ArrayList<>();
		final Map<DecKey, Decimals> decimals = new HashMap<>();
		final Set<Tree> rawNoted = new HashSet<>();
		final Set<Integer> rawLines = new HashSet<>();
		String topClass = null;
		int classDepth = 0;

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

		void process() {
			collectDecimals();
			scan(new TreePath(this.cu), null);
			resolveSetterNotes();
			String out = this.text;
			if (!this.edits.isEmpty()) {
				out = apply();
				out = fixImports(out);
			}
			MigrateEvents.this.sites.addAll(this.localSites);
			for (final Map.Entry<String, Integer> e : this.localCounts.entrySet()) {
				MigrateEvents.this.counts.merge(e.getKey(), e.getValue(), Integer::sum);
			}
			if (!out.equals(this.text)) {
				MigrateEvents.this.newTexts.put(this.file, out);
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

		/** The path of any tree of the unit (cached). */
		TreePath path(final Tree t) {
			TreePath p = this.pathCache.get(t);
			if (p == null) {
				p = this.trees.getPath(this.cu, t);
				this.pathCache.put(t, p);
			}
			return p;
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

		/** A rewrite that goes to the report as a site (a top-level edit). */
		void addEdit(final Edit e) {
			if (inSkipped(e.start)) {
				return;
			}
			e.site = new Site(SiteKind.REWRITTEN, this.rel, line(e.start), snippet(e.start, e.end), e.rule, "");
			this.localSites.add(e.site);
			this.edits.add(e);
			localCount(e.rule);
		}

		/** A sub-edit (inside the range of a rewrite): not a site of its own. */
		void addSubEdit(final Edit e) {
			this.edits.add(e);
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

		List<Object> range(final int s, final int e) {
			final List<Object> l = new ArrayList<>();
			l.add(new int[] { s, e });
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

		String lineIndent(final int pos) {
			final int ls = this.text.lastIndexOf('\n', pos - 1) + 1;
			int e = ls;
			while (e < this.text.length() && (this.text.charAt(e) == ' ' || this.text.charAt(e) == '\t')) {
				e++;
			}
			return this.text.substring(ls, e);
		}

		boolean declaredInEwol(final Element e) {
			if (e == null) {
				return false;
			}
			final Element enc = e.getEnclosingElement();
			return enc instanceof TypeElement te && te.getQualifiedName().toString().startsWith(EWOL);
		}

		String declFqn(final Element e) {
			final Element enc = e.getEnclosingElement();
			return enc instanceof TypeElement te ? te.getQualifiedName().toString() : "";
		}

		Tree enclosingScope(final TreePath p) {
			TreePath x = p;
			while (x != null) {
				final Tree t = x.getLeaf();
				if (t instanceof MethodTree || t instanceof ClassTree) {
					return t;
				}
				x = x.getParentPath();
			}
			return this.cu;
		}

		String scopeText(final TreePath p) {
			final Tree t = enclosingScope(p);
			if (t == this.cu) {
				return this.text;
			}
			return this.text.substring(Math.max(0, start(t)), Math.min(this.text.length(), end(t)));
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

		boolean isThis(final ExpressionTree e) {
			return strip(e) instanceof IdentifierTree id && id.getName().contentEquals("this");
		}

		// ------------------------------------------------------------------ class tracking

		@Override
		public Void visitClass(final ClassTree node, final Void p) {
			if (this.classDepth == 0) {
				this.topClass = String.valueOf(node.getSimpleName());
			}
			this.classDepth++;
			try {
				return super.visitClass(node, p);
			} finally {
				this.classDepth--;
			}
		}

		// ------------------------------------------------------------------ decimals pre-pass

		/** The subject of the receiver expression of a call, as a key: the variable or the creation of the chain. */
		private Object receiverSubject(final TreePath callPath) {
			final MethodInvocationTree mi = (MethodInvocationTree) callPath.getLeaf();
			if (!(mi.getMethodSelect() instanceof MemberSelectTree ms)) {
				return null;
			}
			final TreePath selPath = sub(callPath, ms);
			return subjectOfExpr(sub(selPath, ms.getExpression()));
		}

		private Object subjectOfExpr(final TreePath ep) {
			final ExpressionTree e = strip((ExpressionTree) ep.getLeaf());
			final TreePath p = e == ep.getLeaf() ? ep : path(e);
			if (e instanceof MethodInvocationTree mi && mi.getMethodSelect() instanceof MemberSelectTree ms) {
				final TreePath mp = sub(p, ms);
				final TreePath rp = sub(mp, ms.getExpression());
				final Element re = elementOf(rp);
				if (!(re instanceof TypeElement) && this.env.isSub(typeOf(rp), EWOL + "widget.NumberField") && this.env.isSub(typeOf(p), EWOL + "widget.NumberField")) {
					return subjectOfExpr(rp);
				}
				return creationSubject(p, mi);
			}
			if (e instanceof MethodInvocationTree || e instanceof NewClassTree) {
				return creationSubject(p, e);
			}
			if (e instanceof IdentifierTree || e instanceof MemberSelectTree) {
				final Element el = elementOf(p);
				if (el instanceof VariableElement) {
					return el;
				}
			}
			return e;
		}

		/** The root of a fluent chain: the variable it is assigned to when there is one, else the creation itself. */
		private Object creationSubject(final TreePath rootPath, final Tree root) {
			TreePath x = rootPath;
			while (true) {
				final TreePath parent = x.getParentPath();
				final TreePath grand = parent == null ? null : parent.getParentPath();
				if (parent != null && grand != null && parent.getLeaf() instanceof MemberSelectTree pms && pms.getExpression() == x.getLeaf() && grand.getLeaf() instanceof MethodInvocationTree gmi && gmi.getMethodSelect() == pms
						&& this.env.isSub(typeOf(grand), EWOL + "widget.NumberField")) {
					x = grand;
					continue;
				}
				break;
			}
			final TreePath up = x.getParentPath();
			if (up != null) {
				if (up.getLeaf() instanceof VariableTree vt && vt.getInitializer() == x.getLeaf()) {
					final Element el = elementOf(up);
					if (el instanceof VariableElement) {
						return el;
					}
				}
				if (up.getLeaf() instanceof AssignmentTree at && at.getExpression() == x.getLeaf()) {
					final Element el = elementOf(sub(up, at.getVariable()));
					if (el instanceof VariableElement) {
						return el;
					}
				}
			}
			return root;
		}

		private DecKey decKey(final TreePath callPath, final Object subject) {
			final boolean field = subject instanceof VariableElement ve && ve.getKind() == ElementKind.FIELD;
			return new DecKey(field ? null : enclosingScope(callPath), subject);
		}

		private void collectDecimals() {
			new TreePathScanner<Void, Void>() {
				@Override
				public Void visitMethodInvocation(final MethodInvocationTree node, final Void p) {
					final TreePath cur = getCurrentPath();
					final Element me = elementOf(sub(cur, node.getMethodSelect()));
					if (me instanceof ExecutableElement ee && declaredInEwol(ee) && simpleName(declFqn(ee)).equals("NumberField") && (ee.getSimpleName().contentEquals("decimals") || ee.getSimpleName().contentEquals("setDecimals"))) {
						final Object subject = receiverSubject(cur);
						if (subject != null) {
							final Decimals d = UnitProcessor.this.decimals.computeIfAbsent(decKey(cur, subject), k -> new Decimals());
							if (d.firstPos < 0) {
								d.firstPos = start(node);
							}
							final Integer lit = node.getArguments().size() == 1 ? intLiteral(node.getArguments().get(0)) : null;
							if (lit == null) {
								d.nonLiteral = true;
							} else {
								d.literals.add(lit);
							}
						}
					}
					return super.visitMethodInvocation(node, p);
				}
			}.scan(new TreePath(this.cu), null);
		}

		/** The value of an int literal (with an optional minus), or null. */
		Integer intLiteral(final ExpressionTree e0) {
			final ExpressionTree e = strip(e0);
			if (e instanceof LiteralTree lt && lt.getValue() instanceof Number n && !(lt.getValue() instanceof Double) && !(lt.getValue() instanceof Float)) {
				return n.intValue();
			}
			if (e instanceof UnaryTree ut && ut.getKind() == Tree.Kind.UNARY_MINUS) {
				final Integer v = intLiteral(ut.getExpression());
				return v == null ? null : -v;
			}
			return null;
		}

		// ------------------------------------------------------------------ method invocations

		@Override
		public Void visitMethodInvocation(final MethodInvocationTree node, final Void p) {
			try {
				handleInvocation(node, getCurrentPath());
			} catch (final RuntimeException e) {
				undecided(start(node), snippet(node), "tool error: " + e, "port by hand");
			}
			return super.visitMethodInvocation(node, p);
		}

		private void handleInvocation(final MethodInvocationTree node, final TreePath cur) {
			final ExpressionTree sel = node.getMethodSelect();
			final TreePath selPath = sub(cur, sel);
			final Element me = elementOf(selPath);
			if (!(me instanceof ExecutableElement ee)) {
				return;
			}
			final String dfq = declFqn(ee);
			final String name = ee.getSimpleName().toString();
			markupArgumentNote(node, dfq, name);
			if (dfq.startsWith(EWOL + "widget.") && simpleName(dfq).equals("Label") && name.equals("<init>")) {
				labelSubclassNote(node, cur, true);
				return;
			}
			if (dfq.startsWith(ESIGNAL) && sel instanceof MemberSelectTree ms) {
				final TreePath rp = sub(selPath, ms.getExpression());
				final Element re = elementOf(rp);
				if (re instanceof VariableElement ve && ve.getKind() == ElementKind.FIELD && declaredInEwol(ve)) {
					handleSignalCall(node, cur, ms, ve, name);
				}
				return;
			}
			if (!dfq.startsWith(EWOL)) {
				return;
			}
			final String cls = simpleName(dfq);
			final String key = cls + "." + name;
			if (cls.equals("Widget") && (name.equals("shortCutAdd") || name.equals("shortCutClean") || name.equals("shortCutRemove"))) {
				undecided(start(node), snippet(node), "Widget." + name + " is removed", "use the public Widget.shortcut(String keys, Runnable action) (fluent, throws for bad keys or a null action)");
				return;
			}
			if (cls.equals("Widget") && name.equals("keepConnection")) {
				undecided(start(node), snippet(node), "Widget.keepConnection is removed (the listeners of onXxx live as long as the widget)", "drop it; widget.subscribe(Cls.EVENT, listener) returns a Subscription (unsubscribe()) when the listener must go away");
				return;
			}
			final Ren ren = RENAMES.get(key);
			if (ren != null) {
				handleRename(node, cur, ee, ren, cls, name);
				return;
			}
			if (cls.equals("MenuItem") && name.equals("enabled") && node.getArguments().size() == 1) {
				menuEnabled(node, cur, (MemberSelectTree) (sel instanceof MemberSelectTree ? sel : null));
				return;
			}
			if (cls.equals("MenuItem") && name.equals("isItemEnabled") && node.getArguments().isEmpty()) {
				menuIsEnabled(node, cur);
				return;
			}
			if (cls.equals("NumberField") && name.equals("getValueAsDouble")) {
				addEdit(new Edit(nameStart(node), nameStart(node) + name.length(), "numberfield.getValueAsDouble", parts("getValue")));
				return;
			}
			if (cls.equals("Label") && name.equals("escape") && ee.getModifiers().contains(Modifier.STATIC)) {
				addEdit(new Edit(start(sel), end(sel), "label.escape", parts("TextBase.escapeMarkup")));
				this.neededImports.add(TEXTBASE_FQN);
				note(start(node), snippet(node), "Label.escape is TextBase.escapeMarkup now, and Label.setText is plain text: an escaped text given to setText / create would show its entities", "drop the escape when the text goes to setText / create, keep it for setMarkup or a markup built by hand");
				return;
			}
			final Set<String> setterNames = SETTERS.get(cls);
			if (setterNames != null && setterNames.contains(name)) {
				registerSetter(node, cur, cls, name);
			}
			if (NUMBERFIELD_SCALED.contains(name) && cls.equals("NumberField")) {
				numberFieldScaled(node, cur, ee);
				return;
			}
			if (NUMBERFIELD_GETTERS.contains(name) && cls.equals("NumberField") && node.getArguments().isEmpty()) {
				numberFieldGetter(node, cur);
				return;
			}
			if (SLIDER_GETTERS.contains(name) && cls.equals("Slider") && node.getArguments().isEmpty()) {
				sliderGetter(node, cur);
				return;
			}
			if (cls.equals("Slider") && (name.equals("markers") || name.equals("setMarkers") || name.equals("getMarkers"))) {
				boolean list = name.equals("getMarkers");
				if (!list && node.getArguments().size() == 1) {
					final TypeMirror at = typeOf(sub(cur, node.getArguments().get(0)));
					list = at != null && this.env.isSub(at, "java.util.List");
				}
				if (list) {
					undecided(start(node), snippet(node), "Slider markers are List<Double> now", "convert the List<Float> to List<Double> (or use markers(double...))");
				}
				return;
			}
			if (cls.equals("Label") && (name.equals("setText") || name.equals("text")) && node.getArguments().size() == 1 && isMarkupText(node.getArguments().get(0))) {
				addEdit(new Edit(nameStart(node), nameStart(node) + name.length(), "label.markup", parts(name.equals("setText") ? "setMarkup" : "markup")));
				return;
			}
			if (cls.equals("Label") && (name.equals("setText") || name.equals("text")) && node.getArguments().size() == 1) {
				labelSubclassNote(node, cur, false);
			}
			if (cls.equals("Label") && name.equals("create") && ee.getModifiers().contains(Modifier.STATIC) && node.getArguments().size() == 1 && isMarkupText(node.getArguments().get(0))) {
				addEdit(new Edit(start(node), end(node), "label.markup", parts(range(sel), "(\"\").markup(", range(node.getArguments().get(0)), ")")));
				return;
			}
			if ((cls.equals("Button") || cls.equals("CheckBox") || cls.equals("RadioButton")) && BOX_METHODS.contains(name) && !node.getArguments().isEmpty() && isMarkupText(node.getArguments().get(0))) {
				undecided(start(node), snippet(node), cls + " text holds markup, which has no markup path (plain text now)", "use a plain text, or build the widget with a Label as content");
				return;
			}
			if (NULL_THROWS.contains(key) && node.getArguments().size() >= 1 && strip(node.getArguments().get(0)) instanceof LiteralTree lt && lt.getValue() == null) {
				note(start(node), snippet(node), cls + "." + name + "(null) throws now", cls.equals("Icon") ? "use Color.NONE for no tint" : "give a value (setText: an empty text)");
			}
		}

		// ------------------------------------------------------------------ signals

		private void registerListener(final String group, final Element widget, final int pos) {
			this.listens.add(new Listen(this.topClass, group, widget, pos, line(pos)));
		}

		private Element widgetElement(final ExpressionTree recvOfSignal, final TreePath p) {
			if (recvOfSignal == null) {
				return null;
			}
			ExpressionTree e = strip(recvOfSignal);
			if (e instanceof MemberSelectTree || e instanceof IdentifierTree) {
				final Element el = elementOf(e == recvOfSignal ? p : path(e));
				return el instanceof VariableElement ? el : null;
			}
			return null;
		}

		private void handleSignalCall(final MethodInvocationTree node, final TreePath cur, final MemberSelectTree ms, final VariableElement field, final String method) {
			final ExpressionTree sigSel = ms.getExpression();
			this.handledSignals.add(sigSel);
			final String group = simpleName(declFqn(field));
			final String evKey = group + "." + field.getSimpleName();
			final int sigNameStart = sigSel instanceof MemberSelectTree sms ? end(sms) - sms.getIdentifier().length() : start(sigSel);
			final String old = snippet(node);
			final ExpressionTree widgetExpr = sigSel instanceof MemberSelectTree sms2 ? sms2.getExpression() : null;
			final Element widget = widgetExpr == null ? null : widgetElement(widgetExpr, sub(sub(sub(cur, ms), sigSel), widgetExpr));
			registerListener(group, widget, start(node));
			final Ev ev = EVENTS.get(evKey);
			if (ev == null) {
				if (field.getSimpleName().toString().startsWith("signal")) {
					undecided(start(node), old, "unknown ewol signal " + evKey + " (no migration known)", "read the lot 4 table of events");
				}
				return;
			}
			if (ev.removed != null) {
				undecided(start(node), old, evKey + " " + ev.removed, "port by hand");
				return;
			}
			if (!CONNECT_NAMES.contains(method)) {
				final String cst = group + "." + constName(ev.on);
				final String why;
				final String fix;
				if (method.equals("emit") && (sigSel instanceof IdentifierTree || (sigSel instanceof MemberSelectTree sm0 && isThis(sm0.getExpression()))) && ev.special == SPECIAL_NONE && !ev.on.equals("onValidateAll") && args0(node, ev.valued ? 1 : 0)) {
					final List<Object> p = ev.valued ? parts("emit(" + constName(ev.on) + ", ", range(node.getArguments().get(0)), ")") : parts("emit(" + constName(ev.on) + ")");
					addEdit(new Edit(start(node), end(node), "signal.emit->emit(CONSTANT)", p));
					return;
				}
				switch (method) {
				case "emit":
					why = "emit on the ewol signal " + evKey + ": the esignal fields are gone and emit is protected (only the user's input emits, setters never do)";
					final boolean inSubclass = sigSel instanceof IdentifierTree || (sigSel instanceof MemberSelectTree sm && isThis(sm.getExpression()));
					fix = inSubclass ? "in this widget class: emit(" + cst + (ev.valued ? ", value" : "") + ") (protected, final); the user's input is what emits for the others"
							: "in a test, TestEvents.emit(widget, " + cst + (ev.valued ? ", value" : "") + ") or UserInput.click(widget); in the application, call the listener's work directly";
					break;
				case "disconnect":
					why = "disconnect on the ewol signal " + evKey + ": there is no Connection any more";
					fix = "keep the Subscription returned by widget.subscribe(" + cst + ", listener) and call unsubscribe()";
					break;
				default:
					why = method + " on the ewol signal " + evKey + " has no equivalent (the listeners of onXxx are strong and live as long as the widget)";
					fix = "widget." + ev.on + "(listener), or widget.subscribe(" + cst + ", listener) for a Subscription";
					break;
				}
				undecided(start(node), old, why, fix);
				return;
			}
			final List<? extends ExpressionTree> args = node.getArguments();
			final boolean selfForm;
			final ExpressionTree owner;
			final ExpressionTree f;
			if (method.equals("connect") && args.size() == 1) {
				selfForm = false;
				owner = null;
				f = args.get(0);
			} else if (args.size() == 2) {
				selfForm = !method.equals("connectAutoRemoveObject");
				owner = args.get(0);
				f = args.get(1);
			} else {
				undecided(start(node), old, "unexpected arguments of " + method, "port by hand");
				return;
			}
			final TreePath parent = cur.getParentPath();
			final Tree pl = parent == null ? null : parent.getLeaf();
			final boolean discarded = pl instanceof ExpressionStatementTree || (pl instanceof LambdaExpressionTree lt && lt.getBody() == node);
			if (!discarded) {
				undecided(start(node), old, "the Connection of " + method + " is kept (variable, field, return value)", "use widget.subscribe(" + group + "." + constName(ev.on) + ", listener): it returns a Subscription with unsubscribe()");
				return;
			}
			if (ev.special == SPECIAL_THEME) {
				if (!selfForm || args.size() != 2) {
					undecided(start(node), old, "ThemeManager.signalThemeChanged." + method + " with a listener that does not take the owner", "ThemeManager.onChange(owner, (owner, theme) -> ...)");
					return;
				}
				final Edit e = new Edit(sigNameStart, end(ms), "signal.theme->onChange", parts("onChange"));
				addEdit(e);
				return;
			}
			final List<Edit> pending = new ArrayList<>();
			final List<Object> g = listenerParts(f, ev, selfForm, owner, sub(cur, f), pending, start(node), old);
			if (g == null) {
				return;
			}
			if (ev.note != null) {
				note(start(node), old, ev.note, "check what the listener does with the value");
			}
			final Edit e = new Edit(sigNameStart, end(node), "signal." + group + "." + field.getSimpleName() + "->" + ev.on, parts(ev.on, "(", g, ")"));
			for (final Edit pe : pending) {
				addSubEdit(pe);
			}
			addEdit(e);
		}

		private boolean args0(final MethodInvocationTree node, final int n) {
			return node.getArguments().size() == n;
		}

		private String constName(final String on) {
			final StringBuilder b = new StringBuilder();
			final String s = on.startsWith("on") ? on.substring(2) : on;
			for (int i = 0; i < s.length(); i++) {
				final char c = s.charAt(i);
				if (Character.isUpperCase(c) && i > 0) {
					b.append('_');
				}
				b.append(Character.toUpperCase(c));
			}
			return b.toString();
		}

		// ------------------------------------------------------------------ renamed listener methods

		private void handleRename(final MethodInvocationTree node, final TreePath cur, final ExecutableElement ee, final Ren ren, final String cls, final String name) {
			final String old = snippet(node);
			final ExpressionTree recv = node.getMethodSelect() instanceof MemberSelectTree ms ? ms.getExpression() : null;
			final Element widget = recv == null ? null : widgetElement(recv, sub(sub(cur, node.getMethodSelect()), recv));
			registerListener(cls, widget, start(node));
			if (cls.equals("Dialog") && name.equals("onCancel") && !declFqn(ee).endsWith(".Dialog")) {
				return;
			}
			if (node.getArguments().size() != 1) {
				undecided(start(node), old, "unexpected arguments of " + name, "port by hand");
				return;
			}
			final ExpressionTree f = node.getArguments().get(0);
			if (name.equals("onSelectionChanged")) {
				final TypeMirror pt = ee.getParameters().get(0).asType();
				if ("java.util.function.BiConsumer".equals(this.env.fqnOf(pt))) {
					selectionBiConsumer(node, cur, old);
					return;
				}
			}
			final Ev ev = ren.ev;
			final boolean simple = ev.special == SPECIAL_NONE && (!ev.valued || ev.kind == Kind.SAME || ev.kind == Kind.NONE);
			if (simple) {
				final int ns = nameStart(node);
				addEdit(new Edit(ns, ns + name.length(), ren.rule, parts(ren.newName)));
				return;
			}
			final List<Edit> pending = new ArrayList<>();
			final List<Object> g = listenerParts(f, ev, false, null, sub(cur, f), pending, start(node), old);
			if (g == null) {
				return;
			}
			if (ev.note != null) {
				note(start(node), old, ev.note, "check what the listener does with the value");
			}
			for (final Edit pe : pending) {
				addSubEdit(pe);
			}
			addEdit(new Edit(nameStart(node), end(node), ren.rule, parts(ren.newName, "(", g, ")")));
		}

		// ------------------------------------------------------------------ listener rewriting

		/** The new listener text for f (parts), or null when an UNDECIDED site has been reported. */
		private List<Object> listenerParts(final ExpressionTree f, final Ev ev, final boolean self, final ExpressionTree owner, final TreePath fp, final List<Edit> pending, final int pos, final String old) {
			final ExpressionTree fs = strip(f);
			if (fs instanceof LambdaExpressionTree lam) {
				return lambdaParts(lam, ev, self, owner, pending, pos, old);
			}
			if (fs instanceof MemberReferenceTree mr) {
				return mrefParts(mr, ev, self, owner, fp, pos, old);
			}
			if (!self && ev.special == SPECIAL_NONE && (ev.kind == Kind.NONE || ev.kind == Kind.SAME)) {
				return range(f);
			}
			undecided(pos, old, "the listener is neither a lambda nor a method reference (" + snippet(f) + ")", "adapt it by hand: " + (self ? "the owner and the self parameter go away" : "its value type changes"));
			return null;
		}

		/** How the value of the event is handed to a parameter of type P: an expression, or null. */
		private String convert(final Kind kind, final TypeMirror param, final String name) {
			if (kind == Kind.NONE || kind == Kind.SAME) {
				return name;
			}
			if (kind == Kind.INT) {
				return this.types.isAssignable(this.types.getPrimitiveType(TypeKind.INT), param) ? name : null;
			}
			if (kind == Kind.DOUBLE) {
				final TypeMirror d = this.env.boxed("java.lang.Double");
				if (d != null && this.types.isAssignable(d, param)) {
					return name;
				}
				final String nk = this.env.numKind(param);
				if (nk == null) {
					return null;
				}
				switch (nk) {
				case "float":
					return name + ".floatValue()";
				case "int":
					return name + ".intValue()";
				case "long":
					return "Math.round(" + name + ")";
				case "short":
					return name + ".shortValue()";
				default:
					return null;
				}
			}
			final TypeMirror pt = this.env.boxed("java.nio.file.Path");
			if (pt != null && this.types.isAssignable(pt, param)) {
				return name;
			}
			if ("java.lang.String".equals(this.env.fqnOf(param)) || "java.lang.CharSequence".equals(this.env.fqnOf(param))) {
				return name + ".toString()";
			}
			return null;
		}

		private boolean explicitType(final VariableTree v) {
			if (v.getType() == null) {
				return false;
			}
			final int ts = start(v.getType());
			final int te = end(v.getType());
			return ts >= 0 && te > ts && te <= end(v);
		}

		private List<IdentifierTree> usesOf(final Tree body, final Element param) {
			final List<IdentifierTree> out = new ArrayList<>();
			if (param == null) {
				return out;
			}
			new TreePathScanner<Void, Void>() {
				@Override
				public Void visitIdentifier(final IdentifierTree node, final Void p) {
					if (param.equals(elementOf(getCurrentPath()))) {
						out.add(node);
					}
					return super.visitIdentifier(node, p);
				}
			}.scan(path(body), null);
			return out;
		}

		private String newTypeText(final Kind kind, final String oldType) {
			switch (kind) {
			case INT:
				return "int";
			case DOUBLE:
				return "Double";
			case PATH:
				return "Path";
			default:
				return oldType;
			}
		}

		private List<Object> lambdaParts(final LambdaExpressionTree lam, final Ev ev, final boolean self, final ExpressionTree owner, final List<Edit> pending, final int pos, final String old) {
			final List<? extends VariableTree> params = lam.getParameters();
			final int expected = (self ? 1 : 0) + (ev.valued ? 1 : 0);
			if (params.size() != expected) {
				undecided(pos, old, "the listener lambda has " + params.size() + " parameters, " + expected + " expected", "port by hand");
				return null;
			}
			final TreePath lamPath = path(lam);
			final VariableTree selfP = self ? params.get(0) : null;
			final VariableTree valP = ev.valued ? params.get(params.size() - 1) : null;
			final List<Edit> mine = new ArrayList<>();
			if (selfP != null) {
				final List<IdentifierTree> uses = usesOf(lam.getBody(), elementOf(path(selfP)));
				if (!uses.isEmpty()) {
					final ExpressionTree o = strip(owner);
					final String repl;
					if (o instanceof IdentifierTree id) {
						repl = id.getName().toString();
					} else {
						undecided(pos, old, "the listener uses its self parameter and the owner is not 'this' or a simple name (" + snippet(owner) + ")", "replace the uses of '" + selfP.getName() + "' by hand");
						return null;
					}
					if (!repl.equals(selfP.getName().toString())) {
						for (final IdentifierTree u : uses) {
							mine.add(new Edit(start(u), end(u), "listener.self->" + repl, parts(repl)));
						}
					}
				}
			}
			String paramText = "()";
			final List<String> prefix = new ArrayList<>();
			String valueName = null;
			if (valP != null) {
				final String name = valP.getName().toString();
				valueName = name;
				final boolean explicit = explicitType(valP);
				final List<IdentifierTree> valUses = usesOf(lam.getBody(), elementOf(path(valP)));
				String newName = name;
				String oldType = null;
				if (explicit) {
					oldType = src(valP.getType());
				}
				if (ev.kind == Kind.PATH && !valUses.isEmpty()) {
					newName = freeName("chosenPath", lamPath, src(lam.getBody()));
					prefix.add("final " + (oldType != null ? oldType : "String") + " " + name + " = " + newName + ".toString();");
					valueName = newName;
				}
				if (explicit) {
					final String mods = this.text.substring(start(valP), start(valP.getType()));
					final String nt = newTypeText(ev.kind, oldType);
					if (ev.kind == Kind.PATH) {
						this.neededImports.add("java.nio.file.Path");
					}
					paramText = "(" + mods + nt + " " + newName + ")";
				} else {
					paramText = newName;
				}
			}
			if (valP != null && ev.kind == Kind.INT) {
				intNullChecks(lam.getBody(), elementOf(path(valP)), mine);
			}
			if (valP != null && ev.kind == Kind.DOUBLE) {
				numericUses(lam.getBody(), elementOf(path(valP)), mine);
			}
			final boolean block = lam.getBody() instanceof BlockTree;
			final String ind = lineIndent(start(lam));
			final String ind1 = ind + "\t";
			final List<Object> out = new ArrayList<>();
			if (ev.special == SPECIAL_ACTIVATE || ev.special == SPECIAL_DEACTIVATE) {
				final String checked = freeName("checked", lamPath, src(lam.getBody()));
				final String cond = ev.special == SPECIAL_ACTIVATE ? checked : "!" + checked;
				final String neg = ev.special == SPECIAL_ACTIVATE ? "!" + checked : checked;
				out.add(checked + " -> {");
				if (block) {
					out.add(this.eol + ind1 + "if (" + neg + ") {" + this.eol + ind1 + "\treturn;" + this.eol + ind1 + "}");
					out.addAll(range(start(lam.getBody()) + 1, end(lam.getBody())));
				} else {
					out.add(" if (" + cond + ") { ");
					out.addAll(range(lam.getBody()));
					out.add("; } }");
				}
				finishSub(mine, pending);
				return out;
			}
			finishSub(mine, pending);
			return bodyParts(lam, paramText, prefix);
		}

		/** A lambda with the given parameter text, the statements of prefix first, then the original body. */
		private List<Object> bodyParts(final LambdaExpressionTree lam, final String paramText, final List<String> prefix) {
			final boolean block = lam.getBody() instanceof BlockTree;
			final String ind1 = lineIndent(start(lam)) + "\t";
			final List<Object> out = new ArrayList<>();
			out.add(paramText + " -> ");
			if (prefix.isEmpty()) {
				out.addAll(range(lam.getBody()));
			} else if (block) {
				out.add("{" + this.eol + ind1 + String.join(this.eol + ind1, prefix));
				out.addAll(range(start(lam.getBody()) + 1, end(lam.getBody())));
			} else {
				out.add("{ " + String.join(" ", prefix) + " ");
				out.addAll(range(lam.getBody()));
				out.add("; }");
			}
			return out;
		}

		/** The uses of an Integer parameter that is an int now: "x != null && rest" becomes "rest", a lone null test a constant. */
		private void intNullChecks(final Tree body, final Element param, final List<Edit> mine) {
			for (final IdentifierTree id : usesOf(body, param)) {
				final TreePath ip = path(id);
				final TreePath bp = ip.getParentPath();
				if (bp == null || !(bp.getLeaf() instanceof BinaryTree b) || (b.getKind() != Tree.Kind.NOT_EQUAL_TO && b.getKind() != Tree.Kind.EQUAL_TO)) {
					continue;
				}
				final ExpressionTree other = b.getLeftOperand() == id ? b.getRightOperand() : b.getLeftOperand();
				if (!(strip(other) instanceof LiteralTree lt) || lt.getValue() != null) {
					continue;
				}
				final TreePath ap = bp.getParentPath();
				if (b.getKind() == Tree.Kind.NOT_EQUAL_TO && ap != null && ap.getLeaf() instanceof BinaryTree and && and.getKind() == Tree.Kind.CONDITIONAL_AND) {
					final ExpressionTree keep = and.getLeftOperand() == b ? and.getRightOperand() : and.getLeftOperand();
					mine.add(new Edit(start(and), end(and), "listener.int-nullcheck", range(keep)));
				} else {
					mine.add(new Edit(start(b), end(b), "listener.int-nullcheck", parts(b.getKind() == Tree.Kind.NOT_EQUAL_TO ? "true" : "false")));
				}
			}
		}

		/** The uses of a Float / Long / Integer parameter that is a Double now, where a float / int / long is expected. */
		private void numericUses(final Tree body, final Element param, final List<Edit> mine) {
			final String oldNum = param == null ? null : this.env.numKind(param.asType());
			if (oldNum == null || oldNum.equals("double")) {
				return;
			}
			for (final IdentifierTree id : usesOf(body, param)) {
				final TreePath ip = path(id);
				final TreePath parent = ip.getParentPath();
				if (parent != null && parent.getLeaf() instanceof MemberSelectTree) {
					continue;
				}
				final String en = this.env.numKind(expectedType(ip));
				if (en == null || en.equals("double")) {
					continue;
				}
				final String name = id.getName().toString();
				final String conv;
				switch (en) {
				case "float":
					conv = name + ".floatValue()";
					break;
				case "int":
					conv = name + ".intValue()";
					break;
				case "long":
					conv = "Math.round(" + name + ")";
					break;
				case "short":
					conv = name + ".shortValue()";
					break;
				default:
					continue;
				}
				mine.add(new Edit(start(id), end(id), "listener.value-conv", parts(conv)));
			}
		}

		/** onSelectionChanged((index, value) -> ...) of a Select: the index listener, the item listener, or the index one reading the item. */
		private void selectionBiConsumer(final MethodInvocationTree node, final TreePath cur, final String old) {
			final ExpressionTree f = strip(node.getArguments().get(0));
			final String msg = "onSelectionChanged(BiConsumer<Integer, String>) has no equivalent";
			final String fix = "onChange(Consumer<String>) gives the item, onIndexChange(IntConsumer) the index; read the other with getSelectedIndex() / getSelectedValue()";
			if (!(f instanceof LambdaExpressionTree lam) || lam.getParameters().size() != 2) {
				undecided(start(node), old, msg + " (the listener is not a two-parameter lambda)", fix);
				return;
			}
			final VariableTree pi = lam.getParameters().get(0);
			final VariableTree pv = lam.getParameters().get(1);
			final Element ei = elementOf(path(pi));
			final boolean usesV = !usesOf(lam.getBody(), elementOf(path(pv))).isEmpty();
			final boolean usesI = !usesOf(lam.getBody(), ei).isEmpty();
			final ExpressionTree recv = node.getMethodSelect() instanceof MemberSelectTree ms ? ms.getExpression() : null;
			final String recvText = recv == null ? "this" : src(recv);
			final List<Edit> mine = new ArrayList<>();
			final List<String> prefix = new ArrayList<>();
			final String method;
			final String paramText;
			final boolean explicitI = explicitType(pi);
			final boolean explicitV = explicitType(pv);
			if (usesV && !usesI) {
				method = "onChange";
				paramText = explicitV ? "(" + this.text.substring(start(pv), end(pv)) + ")" : pv.getName().toString();
			} else {
				if (usesV && !recvText.matches("(this\\.)?[A-Za-z_][\\w.]*")) {
					undecided(start(node), old, msg + " (the listener uses both and the receiver is not a simple name)", fix);
					return;
				}
				method = "onIndexChange";
				paramText = explicitI ? "(" + this.text.substring(start(pi), start(pi.getType())) + "int " + pi.getName() + ")" : pi.getName().toString();
				if (usesV) {
					prefix.add("final " + (explicitV ? src(pv.getType()) : "String") + " " + pv.getName() + " = " + recvText + ".getSelectedValue();");
				}
				intNullChecks(lam.getBody(), ei, mine);
			}
			for (final Edit e : mine) {
				addSubEdit(e);
			}
			addEdit(new Edit(nameStart(node), end(node), "rename.onSelectionChanged(bi)->" + method, parts(method, "(", bodyParts(lam, paramText, prefix), ")")));
		}

		private void finishSub(final List<Edit> mine, final List<Edit> pending) {
			pending.addAll(mine);
		}

		private List<Object> mrefParts(final MemberReferenceTree mr, final Ev ev, final boolean self, final ExpressionTree owner, final TreePath fp, final int pos, final String old) {
			if (mr.getMode() != MemberReferenceTree.ReferenceMode.INVOKE) {
				undecided(pos, old, "constructor reference as a listener", "port by hand");
				return null;
			}
			final TreePath mp = fp.getLeaf() == mr ? fp : path(mr);
			final Element me = elementOf(mp);
			if (!(me instanceof ExecutableElement ee)) {
				undecided(pos, old, "method reference not resolved (" + snippet(mr) + ")", "port by hand");
				return null;
			}
			final ExpressionTree q = mr.getQualifierExpression();
			final String qText = src(q);
			final boolean isStatic = ee.getModifiers().contains(Modifier.STATIC);
			final boolean qIsType = elementOf(path(q)) instanceof TypeElement;
			final String mname = mr.getName().toString();
			final List<? extends VariableElement> mparams = ee.getParameters();
			final String ownerText = owner == null ? null : src(owner);
			final boolean ownerSimple = owner != null && strip(owner) instanceof IdentifierTree;
			if (self && !ownerSimple && (isStatic || ev.special != SPECIAL_NONE)) {
				undecided(pos, old, "the owner is not 'this' or a simple name (" + snippet(owner) + ") and the listener has to call " + qText + "." + mname + " with it", "port by hand");
				return null;
			}
			final int valueIdx = self && isStatic ? 1 : 0;
			final int wanted = valueIdx + (ev.valued ? 1 : 0);
			if (mparams.size() != wanted && !ee.isVarArgs()) {
				undecided(pos, old, "the method " + mname + " takes " + mparams.size() + " parameters, " + wanted + " expected", "port by hand");
				return null;
			}
			if (self && !isStatic && !qIsType) {
				undecided(pos, old, "bound method reference given with an owner (" + snippet(mr) + ")", "port by hand");
				return null;
			}
			final TypeMirror ptype = ev.valued && mparams.size() > valueIdx ? mparams.get(valueIdx).asType() : null;
			final String vname = freeName(ev.arg, fp, (ownerText == null ? "" : ownerText) + " " + qText);
			String valueExpr = null;
			if (ev.valued) {
				valueExpr = convert(ev.kind, ptype, vname);
				if (valueExpr == null) {
					undecided(pos, old, "cannot hand the " + ev.kind + " value of the event to " + mname + "(" + ptype + ")", "port by hand");
					return null;
				}
			}
			final boolean direct = valueExpr == null || valueExpr.equals(vname);
			if (ev.special == SPECIAL_ACTIVATE || ev.special == SPECIAL_DEACTIVATE) {
				final String checked = freeName("checked", fp, (ownerText == null ? "" : ownerText) + " " + qText);
				final String cond = ev.special == SPECIAL_ACTIVATE ? checked : "!" + checked;
				final String call = callText(self, isStatic, qText, ownerText, mname, "");
				return parts(checked + " -> { if (" + cond + ") { " + call + "; } }");
			}
			if (direct && !(self && isStatic)) {
				if (self) {
					return parts(ownerText + "::" + mname);
				}
				return range(mr);
			}
			final String call = callText(self, isStatic, qText, ownerText, mname, valueExpr == null ? "" : valueExpr);
			if (!ev.valued) {
				return parts("() -> " + call);
			}
			return parts(vname + " -> " + call);
		}

		private String callText(final boolean self, final boolean isStatic, final String qText, final String ownerText, final String mname, final String valueExpr) {
			final String args;
			if (self && isStatic) {
				args = ownerText + (valueExpr.isEmpty() ? "" : ", " + valueExpr);
				return qText + "." + mname + "(" + args + ")";
			}
			if (self) {
				return ownerText + "." + mname + "(" + valueExpr + ")";
			}
			return qText + "." + mname + "(" + valueExpr + ")";
		}

		// ------------------------------------------------------------------ MenuItem

		private void menuEnabled(final MethodInvocationTree node, final TreePath cur, final MemberSelectTree ms) {
			final ExpressionTree arg = node.getArguments().get(0);
			final ExpressionTree a = strip(arg);
			final List<Object> g;
			if (a instanceof LiteralTree lt && lt.getValue() instanceof Boolean b) {
				g = parts(b ? "false" : "true");
			} else if (a instanceof UnaryTree ut && ut.getKind() == Tree.Kind.LOGICAL_COMPLEMENT) {
				g = isAtom(strip(ut.getExpression())) ? range(ut.getExpression()) : parts("(", range(ut.getExpression()), ")");
			} else if (isAtom(a)) {
				g = parts("!", range(arg));
			} else {
				g = parts("!(", range(arg), ")");
			}
			addEdit(new Edit(nameStart(node), end(node), "menuitem.enabled->disabled", parts("disabled(", g, ")")));
		}

		private boolean isAtom(final ExpressionTree e) {
			return e instanceof IdentifierTree || e instanceof MemberSelectTree || e instanceof MethodInvocationTree || e instanceof LiteralTree || e instanceof ParenthesizedTree;
		}

		private void menuIsEnabled(final MethodInvocationTree node, final TreePath cur) {
			final TreePath parent = cur.getParentPath();
			final ExpressionTree sel = node.getMethodSelect();
			final List<Object> recv = sel instanceof MemberSelectTree ms ? parts(range(ms.getExpression()), ".") : new ArrayList<>();
			TreePath up = parent;
			Tree child = node;
			while (up != null && up.getLeaf() instanceof ParenthesizedTree) {
				child = up.getLeaf();
				up = up.getParentPath();
			}
			if (up != null && up.getLeaf() instanceof UnaryTree ut && ut.getKind() == Tree.Kind.LOGICAL_COMPLEMENT && child == ut.getExpression()) {
				addEdit(new Edit(start(ut), end(ut), "menuitem.isItemEnabled->isDisabled", parts(recv, "isDisabled()")));
				return;
			}
			addEdit(new Edit(start(node), end(node), "menuitem.isItemEnabled->isDisabled", parts("!", recv, "isDisabled()")));
		}

		// ------------------------------------------------------------------ setters

		private void registerSetter(final MethodInvocationTree node, final TreePath cur, final String cls, final String name) {
			if (!(node.getMethodSelect() instanceof MemberSelectTree ms)) {
				this.setters.add(new SetterCall(this.topClass, cls, name, null, false, false, start(node), end(node)));
				return;
			}
			final TreePath selPath = sub(cur, ms);
			final ExpressionTree r = strip(ms.getExpression());
			boolean creation = false;
			Element widget = null;
			boolean local = false;
			ExpressionTree x = r;
			TreePath xp = sub(selPath, ms.getExpression());
			while (true) {
				if (x instanceof MethodInvocationTree mi && mi.getMethodSelect() instanceof MemberSelectTree ms2) {
					final TreePath mp = sub(xp.getLeaf() == x ? xp : path(x), ms2);
					final TreePath rp = sub(mp, ms2.getExpression());
					final Element re = elementOf(rp);
					if (!(re instanceof TypeElement) && this.env.isSub(typeOf(rp), EWOL + "widget.Widget")) {
						x = strip(ms2.getExpression());
						xp = rp;
						continue;
					}
					creation = true;
					break;
				}
				if (x instanceof MethodInvocationTree || x instanceof NewClassTree) {
					creation = true;
					break;
				}
				if (x instanceof IdentifierTree || x instanceof MemberSelectTree) {
					final Element el = elementOf(xp.getLeaf() == x ? xp : path(x));
					if (el instanceof VariableElement ve) {
						widget = ve;
						local = ve.getKind() == ElementKind.LOCAL_VARIABLE;
					}
				}
				break;
			}
			this.setters.add(new SetterCall(this.topClass, cls, name, widget, local, creation, start(node), end(node)));
		}

		private void resolveSetterNotes() {
			for (final SetterCall s : this.setters) {
				if (s.creationChain) {
					continue;
				}
				Listen found = null;
				for (final Listen l : this.listens) {
					if (!Objects.equals(l.top, s.top) || !l.group.equals(s.group)) {
						continue;
					}
					if (s.local) {
						if (l.widget == s.widget && l.pos < s.pos) {
							found = l;
							break;
						}
					} else if (s.widget == null || l.widget == null || l.widget.equals(s.widget)) {
						found = l;
						break;
					} else if (found == null) {
						found = l;
					}
				}
				if (found == null) {
					continue;
				}
				note(s.pos, snippet(s.pos, s.end), s.group + "." + s.name + " does not emit any more (setters never emit), and this class listens to " + s.group + " (line " + found.line + ")", "if the app relied on the echo, do the listener's work after the setter");
			}
		}

		// ------------------------------------------------------------------ NumberField

		private void numberFieldScaled(final MethodInvocationTree node, final TreePath cur, final ExecutableElement ee) {
			final Object subject = receiverSubject(cur);
			if (subject == null) {
				return;
			}
			final Decimals d = this.decimals.get(decKey(cur, subject));
			if (d == null) {
				return;
			}
			if (d.nonLiteral) {
				boolean allZero = true;
				for (final ExpressionTree a : node.getArguments()) {
					final Integer v = intLiteral(a);
					if (v == null || v != 0) {
						allZero = false;
					}
				}
				if (!allZero) {
					undecided(start(node), snippet(node), "NumberField decimals is not a literal: the long arguments were scaled by 10^decimals, the double API takes the number shown", "divide the arguments by Math.pow(10, decimals) by hand");
				}
				return;
			}
			final Set<Integer> set = new HashSet<>(d.literals);
			if (set.size() != 1) {
				undecided(start(node), snippet(node), "several decimals(...) values on the same NumberField", "divide the arguments by 10^decimals by hand");
				return;
			}
			final int n = set.iterator().next();
			if (n <= 0) {
				return;
			}
			final List<Edit> pend = new ArrayList<>();
			for (final ExpressionTree a : node.getArguments()) {
				final Integer v = intLiteral(a);
				final ExpressionTree s = strip(a);
				if (v == null) {
					undecided(start(a), snippet(node), "NumberField with decimals(" + n + "): the argument '" + snippet(a) + "' was scaled by " + pow10(n) + " (old long API), the double API takes the number shown", "divide it by " + pow10(n) + " by hand");
					return;
				}
				BigDecimal bd = new BigDecimal(v).movePointLeft(n).stripTrailingZeros();
				String t = bd.signum() == 0 ? "0.0" : bd.toPlainString();
				if (!t.contains(".")) {
					t = t + ".0";
				}
				pend.add(new Edit(start(s), end(s), "numberfield.scale", parts(t)));
			}
			for (final Edit e : pend) {
				addEdit(e);
			}
		}

		private String pow10(final int n) {
			return "10^" + n;
		}

		/** The expected type of the expression at p from its direct context, or null. */
		private TypeMirror expectedType(final TreePath p) {
			TreePath child = p;
			TreePath parent = p.getParentPath();
			while (parent != null && parent.getLeaf() instanceof ParenthesizedTree) {
				child = parent;
				parent = parent.getParentPath();
			}
			if (parent == null) {
				return null;
			}
			final Tree pl = parent.getLeaf();
			final Tree cl = child.getLeaf();
			if (pl instanceof VariableTree vt && vt.getInitializer() == cl) {
				final Element e = elementOf(parent);
				return e == null ? null : e.asType();
			}
			if (pl instanceof AssignmentTree at && at.getExpression() == cl) {
				return typeOf(sub(parent, at.getVariable()));
			}
			if (pl instanceof ReturnTree) {
				TreePath x = parent.getParentPath();
				while (x != null && !(x.getLeaf() instanceof MethodTree) && !(x.getLeaf() instanceof LambdaExpressionTree)) {
					x = x.getParentPath();
				}
				if (x != null && x.getLeaf() instanceof MethodTree) {
					final Element e = elementOf(x);
					return e instanceof ExecutableElement ee ? ee.getReturnType() : null;
				}
				return null;
			}
			if (pl instanceof MethodInvocationTree mi) {
				final int idx = mi.getArguments().indexOf(cl);
				if (idx < 0) {
					return null;
				}
				final Element e = elementOf(sub(parent, mi.getMethodSelect()));
				if (e instanceof ExecutableElement ee && idx < ee.getParameters().size() && !(ee.isVarArgs() && idx >= ee.getParameters().size() - 1)) {
					if (mi.getMethodSelect() instanceof MemberSelectTree mms) {
						final TypeMirror rt = typeOf(sub(sub(parent, mi.getMethodSelect()), mms.getExpression()));
						if (rt instanceof DeclaredType dt) {
							try {
								return ((ExecutableType) this.types.asMemberOf(dt, ee)).getParameterTypes().get(idx);
							} catch (final IllegalArgumentException x) {
								// not a member of that type: the declared parameter
							}
						}
					}
					return ee.getParameters().get(idx).asType();
				}
				return null;
			}
			if (pl instanceof NewClassTree nc) {
				final int idx = nc.getArguments().indexOf(cl);
				if (idx < 0) {
					return null;
				}
				final Element e = elementOf(parent);
				if (e instanceof ExecutableElement ee && idx < ee.getParameters().size() && !(ee.isVarArgs() && idx >= ee.getParameters().size() - 1)) {
					return ee.getParameters().get(idx).asType();
				}
			}
			return null;
		}

		private void numberFieldGetter(final MethodInvocationTree node, final TreePath cur) {
			final TypeMirror exp = expectedType(cur);
			final String nk = this.env.numKind(exp);
			final Object subject = receiverSubject(cur);
			if (nk == null || nk.equals("double")) {
				final Decimals dd = subject == null ? null : this.decimals.get(decKey(cur, subject));
				if (dd != null && (dd.nonLiteral || dd.literals.stream().anyMatch(n -> n > 0))) {
					note(start(node), snippet(node), "NumberField." + ((MemberSelectTree) node.getMethodSelect()).getIdentifier() + "() was the long scaled by 10^decimals, it is the number shown now (this field has decimals)", "check the arithmetic around it (a division or a multiplication by 10^decimals goes away)");
				}
				return;
			}
			Integer decimalsValue = null;
			if (subject != null) {
				final Decimals d = this.decimals.get(decKey(cur, subject));
				if (d == null) {
					if (subject instanceof VariableElement || subject instanceof NewClassTree) {
						decimalsValue = 0;
					} else if (subject instanceof MethodInvocationTree smi && elementOf(path(smi.getMethodSelect())) instanceof ExecutableElement fe && fe.getModifiers().contains(Modifier.STATIC) && declaredInEwol(fe)) {
						decimalsValue = 0;
					}
				} else if (!d.nonLiteral && new HashSet<>(d.literals).size() == 1) {
					decimalsValue = d.literals.get(0);
				}
			}
			if (decimalsValue == null || decimalsValue != 0) {
				undecided(start(node), snippet(node), "NumberField." + ((MemberSelectTree) node.getMethodSelect()).getIdentifier() + "() is a double now (the number shown) and feeds a " + nk + (decimalsValue == null ? " (decimals unknown)" : " with decimals(" + decimalsValue + ")"), "use the double, or round it by hand knowing the old value was scaled by 10^decimals");
				return;
			}
			final String call = src(node);
			final String text;
			switch (nk) {
			case "long":
				text = "Math.round(" + call + ")";
				break;
			case "int":
				text = "(int) Math.round(" + call + ")";
				break;
			case "float":
				text = "(float) " + call;
				break;
			default:
				text = "(" + nk + ") Math.round(" + call + ")";
				break;
			}
			addEdit(new Edit(start(node), end(node), "numberfield.getter-round", splitAround(text, call, node)));
		}

		/** text with the call (given) replaced by the range of the node, so inner edits still apply. */
		private List<Object> splitAround(final String text, final String call, final MethodInvocationTree node) {
			final int i = text.indexOf(call);
			return parts(text.substring(0, i), range(node), text.substring(i + call.length()));
		}

		// ------------------------------------------------------------------ Slider

		private void sliderGetter(final MethodInvocationTree node, final TreePath cur) {
			// s.getValue().floatValue() and friends: the old getter returned a Float
			final TreePath parent = cur.getParentPath();
			if (parent != null && parent.getLeaf() instanceof MemberSelectTree pms && pms.getExpression() == node) {
				final TreePath gp = parent.getParentPath();
				if (gp != null && gp.getLeaf() instanceof MethodInvocationTree outer && outer.getMethodSelect() == pms) {
					final String id = pms.getIdentifier().toString();
					final String cast;
					switch (id) {
					case "floatValue":
						cast = "(float) ";
						break;
					case "intValue":
						cast = "(int) ";
						break;
					case "longValue":
						cast = "(long) ";
						break;
					case "doubleValue":
						cast = "";
						break;
					default:
						cast = null;
						break;
					}
					if (cast != null) {
						addEdit(new Edit(start(outer), end(outer), "slider.getter-cast", parts(cast, range(node))));
					}
					return;
				}
			}
			final TypeMirror exp = expectedType(cur);
			final String nk = this.env.numKind(exp);
			if ("float".equals(nk)) {
				addEdit(new Edit(start(node), end(node), "slider.getter-cast", parts("(float) ", range(node))));
			}
		}

		// ------------------------------------------------------------------ Label and texts

		private boolean isMarkupText(final ExpressionTree e0) {
			final ExpressionTree e = strip(e0);
			if (e instanceof LiteralTree lt && lt.getValue() instanceof String s) {
				return MARKUP.matcher(s).find();
			}
			if (e instanceof BinaryTree bt && bt.getKind() == Tree.Kind.PLUS) {
				return isMarkupText(bt.getLeftOperand()) || isMarkupText(bt.getRightOperand());
			}
			return false;
		}

		/** A markup text handed to something that is not a sink the tool rewrites: it may reach a Label as plain text. */
		private void markupArgumentNote(final MethodInvocationTree node, final String dfq, final String name) {
			if (dfq.startsWith("org.slf4j.") || dfq.startsWith("java.") || dfq.startsWith("javax.") || dfq.startsWith("org.junit.")) {
				return;
			}
			final String cls = simpleName(dfq);
			final boolean ewol = dfq.startsWith(EWOL + "widget.");
			final boolean sink = ewol && ((cls.equals("Label") && (name.equals("setText") || name.equals("text") || (name.equals("create") && node.getArguments().size() == 1)))
					|| ((cls.equals("Button") || cls.equals("CheckBox") || cls.equals("RadioButton")) && BOX_METHODS.contains(name)));
			if (sink) {
				return;
			}
			for (final ExpressionTree a : node.getArguments()) {
				if (isMarkupText(a)) {
					note(start(node), snippet(node), "markup text passed to " + (name.equals("<init>") ? "super" : name) + "(...): Label.setText shows it as plain text now", "use markup(...) / setMarkup(...) where it reaches a Label");
					return;
				}
			}
		}

		/** A class extending Label gives a text it computes (super(expr), setText(expr), text(expr)): plain now. */
		private void labelSubclassNote(final MethodInvocationTree node, final TreePath cur, final boolean isSuper) {
			if (node.getArguments().size() != 1) {
				return;
			}
			final ExpressionTree arg = strip(node.getArguments().get(0));
			if (arg instanceof LiteralTree || isMarkupText(arg)) {
				return;
			}
			if (!isSuper) {
				final ExpressionTree sel = node.getMethodSelect();
				if (!(sel instanceof IdentifierTree || (sel instanceof MemberSelectTree ms && isThis(ms.getExpression())))) {
					return;
				}
			}
			TreePath x = cur;
			while (x != null && !(x.getLeaf() instanceof ClassTree)) {
				x = x.getParentPath();
			}
			if (x == null || (isSuper && ((ClassTree) x.getLeaf()).getSimpleName().length() == 0)) {
				return;
			}
			final Element ce = elementOf(x);
			if (ce instanceof TypeElement te && this.env.isSub(te.asType(), EWOL + "widget.Label") && !te.getQualifiedName().contentEquals(EWOL + "widget.Label")) {
				note(start(node), snippet(node), "a Label subclass gives a computed text: it is plain text now", "setMarkup(...) if it is markup");
			}
		}

		@Override
		public Void visitNewClass(final NewClassTree node, final Void p) {
			try {
				handleNew(node, getCurrentPath());
			} catch (final RuntimeException e) {
				undecided(start(node), snippet(node), "tool error: " + e, "port by hand");
			}
			return super.visitNewClass(node, p);
		}

		private void handleNew(final NewClassTree node, final TreePath cur) {
			final Element ce = elementOf(sub(cur, node.getIdentifier()));
			if (!(ce instanceof TypeElement te) || !te.getQualifiedName().toString().startsWith(EWOL)) {
				return;
			}
			final String cls = te.getSimpleName().toString();
			final boolean sinkClass = te.getQualifiedName().toString().startsWith(EWOL + "widget.") && (cls.equals("Label") || cls.equals("Button") || cls.equals("CheckBox") || cls.equals("RadioButton"));
			if (!sinkClass) {
				for (final ExpressionTree a : node.getArguments()) {
					if (isMarkupText(a)) {
						note(start(node), snippet(node), "markup text passed to new " + cls + "(...): Label.setText shows it as plain text now", "use markup(...) / setMarkup(...) where it reaches a Label");
						break;
					}
				}
			}
			if (node.getArguments().size() != 1 || !isMarkupText(node.getArguments().get(0))) {
				return;
			}
			if (cls.equals("Label")) {
				if (node.getClassBody() != null) {
					undecided(start(node), snippet(node), "new Label(markup) with a class body", "call setMarkup in the constructor by hand");
					return;
				}
				final ExpressionTree arg = node.getArguments().get(0);
				addEdit(new Edit(start(node), end(node), "label.markup", parts("new " + src(node.getIdentifier()) + "(\"\").markup(", range(arg), ")")));
				return;
			}
			if (cls.equals("CheckBox") || cls.equals("RadioButton") || cls.equals("Button")) {
				undecided(start(node), snippet(node), cls + " text holds markup, which has no markup path (plain text now)", "use a plain text, or build the widget with a Label as content");
			}
		}

		// ------------------------------------------------------------------ type uses and signal values

		@Override
		public Void visitIdentifier(final IdentifierTree node, final Void p) {
			try {
				checkTypeAndSignal(node, getCurrentPath());
			} catch (final RuntimeException e) {
				// ignore: a reference that cannot be resolved
			}
			return super.visitIdentifier(node, p);
		}

		@Override
		public Void visitMemberSelect(final MemberSelectTree node, final Void p) {
			try {
				checkTypeAndSignal(node, getCurrentPath());
			} catch (final RuntimeException e) {
				// ignore
			}
			return super.visitMemberSelect(node, p);
		}

		private void checkTypeAndSignal(final ExpressionTree node, final TreePath cur) {
			final Element el = elementOf(cur);
			if (el == null) {
				return;
			}
			if (el instanceof VariableElement ve && ve.getKind() == ElementKind.FIELD && declaredInEwol(ve) && ve.getSimpleName().toString().startsWith("signal") && !this.handledSignals.contains(node)) {
				final String evKey = simpleName(declFqn(ve)) + "." + ve.getSimpleName();
				final Ev ev = EVENTS.get(evKey);
				final String repl = ev == null ? "no replacement known" : ev.removed != null ? ev.removed : "the esignal fields are gone: " + ev.on + "(listener)";
				undecided(start(node), snippet(node), "ewol signal field " + evKey + " used as a value (" + repl + ")", "port by hand");
				return;
			}
			if (el instanceof TypeElement te && te.getQualifiedName().contentEquals(EWOL + "widget.TreeView") && !this.rawNoted.contains(node)) {
				if (isRawTreeViewUse(cur) && this.rawLines.add(line(start(node)))) {
					this.rawNoted.add(node);
					note(start(node), snippet(node), "raw TreeView: it is TreeView<T> now (a raw type breaks the typed lambda listeners)", "declare TreeView<T> (T = the payload of the nodes), TreeView.<T>create() or new TreeView<>()");
				}
			}
		}

		private boolean isRawTreeViewUse(final TreePath cur) {
			final Tree leaf = cur.getLeaf();
			final TreePath parent = cur.getParentPath();
			if (parent == null) {
				return false;
			}
			final Tree pl = parent.getLeaf();
			if (pl instanceof ParameterizedTypeTree pt && pt.getType() == leaf) {
				return false;
			}
			if (pl instanceof MemberSelectTree ms && ms.getExpression() == leaf) {
				return false;
			}
			if (pl instanceof InstanceOfTree) {
				return false;
			}
			TreePath x = parent;
			while (x != null) {
				if (x.getLeaf() instanceof ImportTree) {
					return false;
				}
				x = x.getParentPath();
			}
			return true;
		}

		// ------------------------------------------------------------------ edit application and imports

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
						MigrateEvents.this.conflicts++;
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

		private String fixImports(final String in) {
			String result = in;
			for (final String fq : this.neededImports) {
				final String simple = simpleName(fq);
				final String pk = fq.substring(0, fq.lastIndexOf('.'));
				if (pk.equals(this.pkg) || Pattern.compile("^import\\s+" + Pattern.quote(fq) + "\\s*;", Pattern.MULTILINE).matcher(result).find()) {
					continue;
				}
				if (Pattern.compile("^import\\s+[\\w.]+\\." + simple + "\\s*;", Pattern.MULTILINE).matcher(result).find()) {
					continue;
				}
				result = addImport(result, fq);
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
		final List<Site> rewritten = this.sites.stream().filter(s -> s.kind == SiteKind.REWRITTEN).sorted(bySite).collect(Collectors.toList());
		final List<Site> undecided = this.sites.stream().filter(s -> s.kind == SiteKind.UNDECIDED).sorted(bySite).collect(Collectors.toList());
		final List<Site> notes = this.sites.stream().filter(s -> s.kind == SiteKind.NOTE).sorted(bySite).collect(Collectors.toList());
		try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(this.options.report, StandardCharsets.UTF_8))) {
			w.println("# Events migration report");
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
			w.println("## UNDECIDED: most common reasons");
			w.println();
			summary(w, undecided);
			w.println();
			w.println("## NOTE: most common");
			w.println();
			summary(w, notes);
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

	private static void summary(final PrintWriter w, final List<Site> l) {
		final Map<String, Integer> by = new TreeMap<>();
		for (final Site s : l) {
			by.merge(normalizeReason(s.reason), 1, Integer::sum);
		}
		w.println("| count | reason |");
		w.println("|---|---|");
		by.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).forEach(e -> w.println("| " + e.getValue() + " | " + esc(e.getKey()) + " |"));
	}

	private static void table(final PrintWriter w, final List<Site> l, final String reasonTitle, final String suggestionTitle) {
		w.println("| site | old code | " + reasonTitle + " | " + suggestionTitle + " |");
		w.println("|---|---|---|---|");
		for (final Site s : l) {
			w.println("| " + s.path + ":" + s.line + " | `" + esc(s.old.replace("`", "'")) + "` | " + esc(s.reason) + " | " + esc(s.suggestion) + " |");
		}
	}

	private static String normalizeReason(final String r) {
		return r.replaceAll("\\(.*?\\)", "(...)").replaceAll("line \\d+", "line N");
	}
}
