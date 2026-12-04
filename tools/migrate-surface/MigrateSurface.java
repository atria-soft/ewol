/*
 * Migration of the public surface of ewol (lot 7): the renames of the "Widget (common)", "Containers and children"
 * and "Constants, enums, typos, context" tables of doc/API_CONVENTIONS.md, the fields of the containers that became
 * private, and the internals that stopped being public.
 *
 * Each call, method reference and method declaration is attributed by javac against the OLD API: a call is
 * rewritten when the method it calls is one of the table or overrides one (a subclass that overrides
 * markToRedraw() is renamed with it), a declaration when it overrides one. The fields subWidget of SingleContainer
 * and MultiContainer, read from a subclass, become getContent() / getChildren(). What cannot be decided (a result
 * used where the new method returns something else, a write of a field, an internal called on another widget)
 * is left as it is and listed in the report as UNDECIDED, with the fix to make by hand.
 *
 * A rename that would change what a call does is not made: a method of the code being migrated that already has
 * the new name (a user's add(w), clear(), measure()... in the class the call reaches, found from the receiver's
 * static type, or, without a receiver, from the class around the call that has the method), an inner class around an
 * unqualified call that has a method of the new name (an anonymous Iterator with its own remove(): Java binds the call
 * to the innermost class that has a method of that name), a Dialog's getContent() / setContent(w) (its content, not its
 * frame), a call that would call the method it is in. Those are UNDECIDED. A method of the code being migrated that has the new
 * name of an ewol method without overriding one already is a NOTE (once migrated, it overrides the ewol one).
 * The NOTE sites are listed in their own section of the report.
 *
 * Other rules of the surface:
 * - a public override, in a widget of the code being migrated, of a method that is protected in the new ewol
 *   (PROTECTED_IN_NEW, every system*, getWidgetAtPos) goes back to protected, with a NOTE per site (javac flags a caller
 *   elsewhere: a subclass that stays public compiles all the same, it widens the method);
 * - getWidgetAtPos(pos) and getTooltipOwner() called on another widget are protected / package-private now: UNDECIDED
 *   (a container asks hitChild(child, pos); with --bridge, WidgetInternals). isInside(), ringRadius() and getFrameBounds()
 *   of the boxes are protected or package-private too: javac flags a caller, no rule;
 *   one that implements an interface method stays public (NOTE);
 * - in a widget, child.setOrigin(o); child.setSize(s); child.onChangeSize(); (consecutive, the first two in any
 *   order, a receiver that is a name or a field, arguments without side effect) becomes placeChild(child, o, s);
 *   otherwise a NOTE with the suggestion, the calls staying UNDECIDED; a lone setOrigin / setSize / onChangeSize /
 *   calculateMinMaxSize on another widget is UNDECIDED with the helper (placeChild, measureChild, requestLayout());
 * - a single-child container (SingleContainer, Box, ScrollView, Window, Popup, Dialog and subclasses) no longer accepts
 *   null: setContent(null) / content(null) / child(null) / setSubWidget(null) and subWidgetRemove() / subWidgetUnLink()
 *   become clearContent() (UNDECIDED when the result of the fluent call is used); an argument that may be null is a NOTE;
 * - the fields of the ewol widget classes and of EwolObject are private now, except the layout state of an author
 *   (PROTECTED_FIELDS: minSize, maxSize, size, origin, offset, scrollOrigin), whatever the name: the field is
 *   attributed by its declaring class, a field of the code being migrated called name, parent or size is not touched.
 *   propertyCanFocus / propertyTabStop / propertyStretch = x becomes setFocusable / setTabStop / setStretch(x),
 *   propertyHide = true|false becomes setVisible(false|true), a Box's propertyColor = c becomes setBackground(c); the
 *   reads become isFocusable(), !isVisible() (isVisible() under a !), isDisposed() (destroy), getId() (name),
 *   getParentObject() (parent.get()). Every other use of such a field is UNDECIDED, naming the field;
 * - the compound widgets have no children API: any content or children call on a Select, CheckBox, ColorPicker, Form,
 *   Section, TextField, ColorField, CheckMark, RadioMark, FilePreview, NumberField, RadioGroup (its add(Widget),
 *   insert, replace... only: add(value, text), remove(value), clear() are its own), PromptDialog, ColorPickerDialog or
 *   FileChooser is UNDECIDED with what to use (the table COMPOUNDS); the getChildren() of those widgets gives nothing
 *   now (their part is their own): a NOTE when the result is indexed or iterated;
 * - a class that extends (or subclasses anonymously) a class that is final now (FINAL_CLASSES: NumberField, ListView,
 *   TreeView, ColorPicker, SelectPopup, CheckBox, Section, Form, RadioGroup) is UNDECIDED: compose it;
 * - Box.panel(null) becomes Box.panel(); subWidgetReplace(a, null) on a layout becomes remove(a) (replace throws on null);
 * - addRectangle(position, size, insets, radius) of the compositing outside ewol: the 2nd argument is a size now, it
 *   was the opposite corner: UNDECIDED (suggestion: stop.less(position)), except a 2nd argument X.less(position) with
 *   the source text of the first argument, which is a size already.
 *
 * With --bridge (ewol itself only: its tests and its packages other than org.atriasoft.ewol.widget), an internal
 * called on another widget goes through org.atriasoft.ewol.internal.WidgetInternals. Downstream code does not use
 * the bridge: a container lays out its children with the protected static helpers of Widget (measureChild,
 * placeChild, drawChild, regenerateChild), anything else asks requestLayout().
 *
 * Usage: see migrate-surface.sh. Java conventions of the repository do not apply to this tool (a script).
 */
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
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
import javax.lang.model.element.PackageElement;
import javax.lang.model.element.TypeElement;
import javax.lang.model.type.DeclaredType;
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

import com.sun.source.tree.AnnotationTree;
import com.sun.source.tree.AssignmentTree;
import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.CompilationUnitTree;
import com.sun.source.tree.CompoundAssignmentTree;
import com.sun.source.tree.ConditionalExpressionTree;
import com.sun.source.tree.EnhancedForLoopTree;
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
import com.sun.source.tree.ModifiersTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.ParenthesizedTree;
import com.sun.source.tree.StatementTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.TypeCastTree;
import com.sun.source.tree.UnaryTree;
import com.sun.source.util.JavacTask;
import com.sun.source.util.SourcePositions;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.Trees;

public final class MigrateSurface {
	private static final String EWOL = "org.atriasoft.ewol.";
	private static final String WIDGET = EWOL + "widget.Widget";
	private static final String OBJECT = EWOL + "object.EwolObject";
	private static final String SINGLE = EWOL + "widget.SingleContainer";
	private static final String MULTI = EWOL + "widget.MultiContainer";
	private static final String BOX = EWOL + "widget.Box";
	private static final String SELECT = EWOL + "widget.Select";
	private static final String WINDOW = EWOL + "widget.Window";
	private static final String SPLIT = EWOL + "widget.SplitPane";
	private static final String GRID = EWOL + "widget.Grid";
	private static final String CONTEXT = EWOL + "context.EwolContext";
	private static final String WIDGET_PACKAGE = EWOL + "widget";
	private static final String BRIDGE = EWOL + "internal.WidgetInternals";
	private static final String FOCUS_CAUSE = EWOL + "widget.FocusCause";
	private static final String META = EWOL + "widget.meta.";

	private enum Kind {
		RENAME, TEMPLATE, GONE
	}

	/** A rule on a method of the old API: "owner#name/arity". */
	private static final class Rule {
		final Kind kind;
		final String to;
		/** TEMPLATE: the new arguments, "$0" being the old first argument. */
		final String args;
		final String importNeeded;
		/** The old method returned a value the new one does not give (an int index, ...): a used result is UNDECIDED. */
		final boolean resultChanges;
		final String suggestion;

		Rule(final Kind kind, final String to, final String args, final String importNeeded, final boolean resultChanges, final String suggestion) {
			this.kind = kind;
			this.to = to;
			this.args = args;
			this.importNeeded = importNeeded;
			this.resultChanges = resultChanges;
			this.suggestion = suggestion;
		}
	}

	private static final Map<String, Rule> RULES = new LinkedHashMap<>();
	/**
	 * The methods of ewol that already have the new name with another meaning than the old one: Dialog.getContent() /
	 * setContent(w) are its content, inside the frame that SingleContainer.getSubWidget() / setSubWidget(w) gave. (The
	 * other ewol methods of a new name, like the add(w) of a layout or the content(w) of a window, are what the old
	 * method did.) A method of the new name declared outside ewol (the code being migrated, a library built on it) is
	 * always a capture.
	 */
	private static final Set<String> CAPTURE_IN_EWOL = Set.of("getContent", "setContent");
	/** The internals now protected, called on another widget: old "owner#name/arity" -> the name of the new method. */
	private static final Map<String, String> INTERNALS = new LinkedHashMap<>();
	private static final String CONTAINER_HELPERS = "in a container, the protected static helpers of Widget: measureChild(child), "
			+ "placeChild(child, origin, size) (origin, size, then its layout), drawChild(child, displayProp), regenerateChild(child); "
			+ "elsewhere child.requestLayout() (the next frame measures and lays out the window)";

	/**
	* The methods that are protected in the new ewol, by their new name (every method whose name starts with
	* PROTECTED_PREFIX is too): a public override of one of them in the code being migrated goes back to protected.
	* Extend the list here.
	*/
	private static final Set<String> PROTECTED_IN_NEW = Set.of("measure", "onLayout", "setSize", "setOrigin", "setOffset", "layoutInSlot",
			"consumeRedraw", "onDispose", "onDraw", "onRegenerateDisplay", "regenerateDisplay", "onEventInput", "onEventEntry", "onEventShortCut",
			"onEventClipboard", "onGetFocus", "onLostFocus", "drawWidgetTree", "grabEvents", "unGrabEvents", "setParent", "removeParent",
			"requestDestroyFromChild", "getChildAlign", "getWidgetAtPos");
	private static final String PROTECTED_PREFIX = "system";
	/** The fields of the ewol classes that stay protected (the layout state of an author), "owner#name"; every other field is private now. */
	private static final Set<String> PROTECTED_FIELDS = Set.of(WIDGET + "#minSize", WIDGET + "#maxSize", WIDGET + "#size", WIDGET + "#origin", WIDGET + "#offset",
			EWOL + "widget.ScrollableWidget#scrollOrigin", EWOL + "widget.ScrollableWidget#maxSize");

	/** The calls that set the content of a single-child container (old and new names): null is not accepted any more. */
	private static final Set<String> CONTENT_SETTERS = Set.of("setSubWidget", "child", "content", "setContent");
	/** A call that may return null, as the argument of a content setter. */
	private static final Pattern MAY_RETURN_NULL = Pattern.compile("(get|find|peek|poll|current|lookup)[A-Z0-9_]?.*|(get|find|peek|poll|current|lookup)");
	/** The calls without side effect of the arguments of a placement (accessors; the static calls of Math and Vector2f). */
	private static final Pattern PURE_ACCESSOR = Pattern.compile("(x|y|z|w|width|height|size|length|ordinal)|(get|is|has)[A-Z].*");
	private static final Set<String> PURE_STATIC_OWNERS = Set.of("Math", "Vector2f", "Vector3f");

	private static final Set<String> CHILDREN_CALLS = Set.of("subWidgetAdd", "subWidgetAddBack", "subWidgetAddEnd", "subWidgetAddFront", "subWidgetAddStart",
			"subWidgetRemove", "subWidgetUnLink", "subWidgetRemoveAll", "subWidgetRemoveAllDelayed", "subWidgetReplace", "setSubWidgets", "getSubWidgets");
	private static final Set<String> CONTENT_CALLS = Set.of("setContent", "content", "getContent", "setSubWidget", "getSubWidget", "child", "subWidgetRemove",
			"subWidgetUnLink", "subWidgetReplace");
	private static final Set<String> BODY_CALLS = Set.of("setContent", "content", "setSubWidget", "child");

	/** A compound widget: calls that its children API had and that it does not have any more (UNDECIDED, with what to use). */
	private static final class Compound {
		final String type;
		final Set<String> names;
		final String reason;
		final String suggestion;
		/** Calls that are the children API only when their first parameter is a Widget (add(T) of a RadioGroup is its own). */
		final Set<String> widgetOnly;

		Compound(final String type, final Set<String> names, final Set<String> widgetOnly, final String reason, final String suggestion) {
			this.type = type;
			this.names = names;
			this.widgetOnly = widgetOnly;
			this.reason = reason;
			this.suggestion = suggestion;
		}
	}

	private static final List<Compound> COMPOUNDS = new ArrayList<>();
	private static final Set<String> COMPOUND_NAMES = new LinkedHashSet<>();

	private static void compound(final String type, final Set<String> names, final String reason, final String suggestion) {
		compound(type, names, Set.of(), reason, suggestion);
	}

	private static void compound(final String type, final Set<String> names, final Set<String> widgetOnly, final String reason, final String suggestion) {
		COMPOUNDS.add(new Compound(type, names, widgetOnly, reason, suggestion));
		COMPOUND_NAMES.addAll(names);
		COMPOUND_NAMES.addAll(widgetOnly);
	}

	/** The classes that are final now: extending one (or an anonymous subclass) does not compile, compose it. */
	private static final Set<String> FINAL_CLASSES = Set.of(EWOL + "widget.NumberField", EWOL + "widget.ListView", EWOL + "widget.TreeView", EWOL + "widget.ColorPicker",
			META + "SelectPopup", EWOL + "widget.CheckBox", EWOL + "widget.Section", EWOL + "widget.Form", EWOL + "widget.RadioGroup");
	/** The compound widgets: their getChildren() gives nothing (their part is their own). */
	private static final Set<String> PART_HOLDERS = Set.of(EWOL + "widget.Select", EWOL + "widget.ColorPicker", EWOL + "widget.Section", EWOL + "widget.TextField",
			META + "colorpicker.ColorField", EWOL + "widget.CheckMark", EWOL + "widget.RadioMark", META + "filechooser.FilePreview", EWOL + "widget.CheckBox", EWOL + "widget.Form",
			EWOL + "widget.NumberField", EWOL + "widget.RadioGroup");

	/** Three statements child.setOrigin(o); child.setSize(s); child.onChangeSize(); in a widget: placeChild(child, o, s). */
	private static final class Placement {
		final int start;
		final int end;
		final String receiver;
		final int originStart;
		final int originEnd;
		final int sizeStart;
		final int sizeEnd;

		Placement(final int start, final int end, final String receiver, final int originStart, final int originEnd, final int sizeStart, final int sizeEnd) {
			this.start = start;
			this.end = end;
			this.receiver = receiver;
			this.originStart = originStart;
			this.originEnd = originEnd;
			this.sizeStart = sizeStart;
			this.sizeEnd = sizeEnd;
		}
	}

	private static void rename(final String owner, final String name, final int arity, final String to) {
		RULES.put(owner + "#" + name + "/" + arity, new Rule(Kind.RENAME, to, null, null, false, null));
	}

	private static void template(final String owner, final String name, final int arity, final String to, final String args, final String importNeeded) {
		RULES.put(owner + "#" + name + "/" + arity, new Rule(Kind.TEMPLATE, to, args, importNeeded, false, null));
	}

	private static void gone(final String owner, final String name, final int arity, final String suggestion) {
		RULES.put(owner + "#" + name + "/" + arity, new Rule(Kind.GONE, null, null, null, false, suggestion));
	}

	static {
		// Widget (common)
		rename(WIDGET, "keepFocus", 0, "requestFocus");
		template(WIDGET, "keepFocusFromKeyboard", 0, "requestFocus", "FocusCause.KEYBOARD", FOCUS_CAUSE);
		rename(WIDGET, "rmFocus", 0, "releaseFocus");
		rename(WIDGET, "markToRedraw", 0, "requestRedraw");
		rename(WIDGET, "markToRedrawTree", 0, "requestRedrawTree");
		rename(WIDGET, "requestUpdateSize", 0, "requestLayout");
		rename(WIDGET, "needRedraw", 0, "consumeRedraw");
		rename(WIDGET, "calculateMinMaxSize", 0, "measure");
		rename(WIDGET, "getCalculateMinSize", 0, "getMeasuredMinSize");
		rename(WIDGET, "getCalculateMaxSize", 0, "getMeasuredMaxSize");
		rename(WIDGET, "onChangeSize", 0, "onLayout");
		rename(WIDGET, "setMouseLimit", 1, "setMaxClickCount");
		rename(WIDGET, "getMouseLimit", 0, "getMaxClickCount");
		rename(WIDGET, "getWindows", 0, "getWindow");
		rename(WIDGET, "getChildWidgets", 0, "getChildren");
		gone(WIDGET, "calculateSize", 0, "remove the call: it did nothing (measure() and onLayout() do the work)");
		// EwolObject, folded into Widget
		rename(OBJECT, "destroy", 0, "dispose");
		rename(OBJECT, "autoDestroy", 0, "onDispose");
		rename(OBJECT, "isDestroyed", 0, "isDisposed");
		rename(OBJECT, "getSubObjectNamed", 1, "findById");
		rename(OBJECT, "setName", 1, "setId");
		rename(OBJECT, "getName", 0, "getId");
		rename(OBJECT, "getId", 0, "getUid");
		gone(OBJECT, "getObjectNamed", 1, "window.findById(id) (the widgets of a window), or keep the widget in a field");
		gone(OBJECT, "getStatusResource", 0, "remove: it was never read");
		gone(OBJECT, "setStatusResource", 1, "remove: it was never read");
		gone(OBJECT, "getStatic", 0, "remove: it was never read");
		// SingleContainer
		rename(SINGLE, "setSubWidget", 1, "setContent");
		rename(SINGLE, "child", 1, "content");
		rename(SINGLE, "getSubWidget", 0, "getContent");
		template(SINGLE, "subWidgetRemove", 0, "clearContent", "", null);
		template(SINGLE, "subWidgetUnLink", 0, "clearContent", "", null);
		gone(SINGLE, "subWidgetReplace", 2, "setContent(newWidget) (one child: the old one leaves)");
		// MultiContainer
		RULES.put(MULTI + "#subWidgetAdd/1", new Rule(Kind.RENAME, "add", null, null, true,
				"add(w) returns the container, not an index: getChildren().indexOf(w) after the add"));
		RULES.put(MULTI + "#subWidgetAddBack/1", new Rule(Kind.RENAME, "add", null, null, true, "add(w) returns the container"));
		RULES.put(MULTI + "#subWidgetAddEnd/1", new Rule(Kind.RENAME, "add", null, null, true, "add(w) returns the container"));
		RULES.put(MULTI + "#subWidgetAddStart/1", new Rule(Kind.TEMPLATE, "insert", "0, $0", null, true, "insert(0, w) returns the container"));
		RULES.put(MULTI + "#subWidgetAddFront/1", new Rule(Kind.TEMPLATE, "insert", "0, $0", null, true, "insert(0, w) returns the container"));
		rename(MULTI, "subWidgetRemove", 1, "remove");
		rename(MULTI, "subWidgetUnLink", 1, "remove");
		rename(MULTI, "subWidgetRemoveAll", 0, "clear");
		rename(MULTI, "subWidgetRemoveAllDelayed", 0, "clear");
		rename(MULTI, "subWidgetReplace", 2, "replace");
		rename(MULTI, "getSubWidgets", 0, "getChildren");
		rename(MULTI, "setSubWidgets", 1, "setChildren");
		// the containers outside SingleContainer / MultiContainer
		rename(WINDOW, "setSubWidget", 1, "setContent");
		rename(SPLIT, "setFirstWidget", 1, "setFirst");
		rename(SPLIT, "setSecondWidget", 1, "setSecond");
		rename(SPLIT, "getFirstWidget", 0, "getFirst");
		rename(SPLIT, "getSecondWidget", 0, "getSecond");
		rename(GRID, "subWidgetRemove", 1, "remove");
		rename(GRID, "subWidgetRemoveAll", 0, "clear");
		// author hooks of the widgets
		rename(BOX, "calculateMinMaxSizeChild", 1, "measure");
		rename(SELECT, "updateDisplayLabel", 0, "updateDisplay");
		// context
		rename(CONTEXT, "getWindows", 0, "getWindow");
		rename(CONTEXT, "requestUpdateSize", 0, "requestLayout");
		gone(CONTEXT, "setInitImage", 1, "remove the call: it did nothing");
		// the internals now protected (author surface)
		INTERNALS.put(WIDGET + "#calculateMinMaxSize/0", "measure");
		INTERNALS.put(WIDGET + "#onChangeSize/0", "onLayout");
		INTERNALS.put(WIDGET + "#setSize/1", "setSize");
		INTERNALS.put(WIDGET + "#setOrigin/1", "setOrigin");
		INTERNALS.put(WIDGET + "#setOffset/1", "setOffset");
		INTERNALS.put(WIDGET + "#layoutInSlot/5", "layoutInSlot");
		INTERNALS.put(WIDGET + "#systemDraw/1", "systemDraw");
		INTERNALS.put(WIDGET + "#systemRegenerateDisplay/0", "systemRegenerateDisplay");
		INTERNALS.put(WIDGET + "#systemEventInput/1", "systemEventInput");
		INTERNALS.put(WIDGET + "#systemEventEntry/1", "systemEventEntry");
		INTERNALS.put(WIDGET + "#needRedraw/0", "consumeRedraw");
		INTERNALS.put(WIDGET + "#setFocus/0", "setFocus");
		INTERNALS.put(WIDGET + "#onEventShortCut/4", "onEventShortCut");
		INTERNALS.put(WIDGET + "#getWidgetAtPos/1", "getWidgetAtPos");
		INTERNALS.put(WIDGET + "#getTooltipOwner/0", "getTooltipOwner");
		// the compound widgets: no children API at compile time
		final String compoundReason = " is a compound widget: its parts are its own, it has no content or children API any more";
		compound(EWOL + "widget.Select", CONTENT_CALLS, "a Select" + compoundReason, "items(...) / itemText(...); an author of a select uses the protected setDisplay(...)");
		compound(EWOL + "widget.CheckBox", CONTENT_CALLS, "a CheckBox" + compoundReason, "text(...)");
		compound(EWOL + "widget.ColorPicker", CONTENT_CALLS, "a ColorPicker" + compoundReason, "value(color)");
		compound(EWOL + "widget.Form", CONTENT_CALLS, "a Form" + compoundReason, "row(...)");
		compound(EWOL + "widget.Section", CONTENT_CALLS, "a Section has no content call any more (it has no content API)", "add(widgets...) fills the body");
		// before TextField: a ColorField is one
		compound(META + "colorpicker.ColorField", CONTENT_CALLS, "a ColorField" + compoundReason, "its own API (text(...), the value)");
		compound(EWOL + "widget.TextField", CONTENT_CALLS, "a TextField" + compoundReason, "text(...)");
		compound(EWOL + "widget.CheckMark", CONTENT_CALLS, "a CheckMark" + compoundReason, "checked(...)");
		compound(EWOL + "widget.RadioMark", CONTENT_CALLS, "a RadioMark" + compoundReason, "checked(...)");
		compound(META + "filechooser.FilePreview", CONTENT_CALLS, "a FilePreview" + compoundReason, "its own API (the file to preview)");
		final Set<String> numberFieldCalls = new LinkedHashSet<>(CHILDREN_CALLS);
		numberFieldCalls.addAll(Set.of("add", "insert", "remove", "replace", "setChildren", "clear"));
		compound(EWOL + "widget.NumberField", numberFieldCalls, "a NumberField" + compoundReason, "the value, the range and the step of the field; its layout is not yours");
		final Set<String> radioCalls = new LinkedHashSet<>(CHILDREN_CALLS);
		radioCalls.addAll(Set.of("insert", "replace", "setChildren"));
		compound(EWOL + "widget.RadioGroup", radioCalls, Set.of("add", "remove"),
				"a RadioGroup builds its buttons itself: no layout children API any more (no add(Widget...), insert, remove(Widget), replace, setChildren)",
				"add(value, text) / add(value, widget), remove(value), clear()");
		final String bodyReason = " throws on setContent / content now: its body is its own";
		compound(EWOL + "widget.PromptDialog", BODY_CALLS, "a PromptDialog" + bodyReason, "its own API (message, buttons, default text)");
		compound(META + "ColorPickerDialog", BODY_CALLS, "a ColorPickerDialog" + bodyReason, "its own API (value, onChange...)");
		compound(META + "FileChooser", BODY_CALLS, "a FileChooser" + bodyReason, "its own API (mode, filters, directory...)");
	}

	// ===========================================================================================

	private static final class Options {
		final List<Path> src = new ArrayList<>();
		final List<Path> sourcepath = new ArrayList<>();
		Path classpathFile = null;
		Path report = null;
		Path base = Paths.get("").toAbsolutePath();
		final List<String> exclude = new ArrayList<>();
		boolean dryRun = false;
		boolean bridge = false;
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
	private int conflicts = 0;

	private MigrateSurface(final Options options) {
		this.options = options;
	}

	public static void main(final String[] args) throws Exception {
		final Options o = new Options();
		for (int i = 0; i < args.length; i++) {
			switch (args[i]) {
			case "--src" -> o.src.add(Paths.get(args[++i]).toAbsolutePath().normalize());
			case "--sourcepath" -> o.sourcepath.add(Paths.get(args[++i]).toAbsolutePath().normalize());
			case "--classpath" -> o.classpathFile = Paths.get(args[++i]);
			case "--report" -> o.report = Paths.get(args[++i]);
			case "--exclude" -> o.exclude.add(args[++i]);
			case "--base" -> o.base = Paths.get(args[++i]).toAbsolutePath().normalize();
			case "--batch" -> o.batch = Integer.parseInt(args[++i]);
			case "--dry-run" -> o.dryRun = true;
			case "--bridge" -> o.bridge = true;
			default -> {
				System.err.println("unknown option: " + args[i]);
				System.exit(2);
			}
			}
		}
		if (o.src.isEmpty() || o.classpathFile == null || o.report == null) {
			System.err.println("usage: --src DIR... [--sourcepath DIR...] --classpath FILE --report FILE [--exclude SUFFIX...] [--dry-run] [--bridge] [--base DIR] [--batch N]");
			System.exit(2);
		}
		new MigrateSurface(o).run();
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
		this.options.src.forEach(p -> sp.add(p.toString()));
		this.options.sourcepath.forEach(p -> sp.add(p.toString()));
		final JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
		for (int from = 0; from < files.size(); from += this.options.batch) {
			final List<Path> batch = files.subList(from, Math.min(files.size(), from + this.options.batch));
			analyzeBatch(compiler, batch, classpath, String.join(":", sp));
			System.err.println("batch " + (from / this.options.batch + 1) + "/" + ((files.size() + this.options.batch - 1) / this.options.batch) + " done");
		}
		if (!this.options.dryRun) {
			for (final Map.Entry<Path, String> e : this.newTexts.entrySet()) {
				Files.writeString(e.getKey(), e.getValue(), StandardCharsets.UTF_8);
			}
		}
		writeReport(files.size());
		System.err.println("done: " + this.newTexts.size() + " files changed, " + count(SiteKind.REWRITTEN) + " rewritten, " + count(SiteKind.UNDECIDED)
				+ " undecided, " + count(SiteKind.NOTE) + " notes, report " + this.options.report);
	}

	private long count(final SiteKind k) {
		return this.sites.stream().filter(s -> s.kind == k).count();
	}

	private void analyzeBatch(final JavaCompiler compiler, final List<Path> batch, final String classpath, final String sourcepath) throws IOException {
		final DiagnosticCollector<JavaFileObject> diag = new DiagnosticCollector<>();
		try (StandardJavaFileManager fm = compiler.getStandardFileManager(diag, null, StandardCharsets.UTF_8)) {
			final List<String> opts = new ArrayList<>(Arrays.asList("-proc:none", "-encoding", "UTF-8", "-Xlint:none", "-implicit:none", "-Xmaxerrs", "100000",
					"-classpath", classpath, "-sourcepath", sourcepath));
			final JavacTask task = (JavacTask) compiler.getTask(null, fm, diag, opts, null, fm.getJavaFileObjectsFromPaths(batch));
			final List<CompilationUnitTree> cus = new ArrayList<>();
			for (final CompilationUnitTree cu : task.parse()) {
				cus.add(cu);
			}
			task.analyze();
			final Env env = new Env(Trees.instance(task), task.getElements(), task.getTypes());
			for (final CompilationUnitTree cu : cus) {
				final Path file = Paths.get(cu.getSourceFile().toUri());
				if (isExcluded(file)) {
					this.filesExcluded++;
					continue;
				}
				new UnitProcessor(env, cu, file, cu.getSourceFile().getCharContent(true).toString()).process();
			}
			for (final Diagnostic<? extends JavaFileObject> d : diag.getDiagnostics()) {
				if (d.getKind() == Diagnostic.Kind.ERROR) {
					this.errorCount++;
					if (this.diagnostics.size() < 40) {
						this.diagnostics.add((d.getSource() == null ? "?" : relPath(Paths.get(d.getSource().toUri()))) + ":" + d.getLineNumber() + ": " + d.getMessage(null));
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
		return this.options.exclude.stream().anyMatch(x -> s.equals(x) || s.endsWith("/" + x));
	}

	/** The javac view of one batch: finds the rule of a method, through what it overrides. */
	private static final class Env {
		final Trees trees;
		final Elements elements;
		final Types types;
		final Map<String, ExecutableElement> roots = new LinkedHashMap<>();

		/** Whether a functional interface type (the target of a method reference) returns nothing. */
		boolean returnsVoid(final javax.lang.model.type.TypeMirror type) {
			if (!(type instanceof final DeclaredType declared) || declared.asElement().getKind() != ElementKind.INTERFACE) {
				return false;
			}
			for (final Element member : this.elements.getAllMembers((TypeElement) declared.asElement())) {
				if (member.getKind() != ElementKind.METHOD || !member.getModifiers().contains(Modifier.ABSTRACT)) {
					continue;
				}
				final ExecutableElement method = (ExecutableElement) member;
				final String name = method.getSimpleName().toString();
				final int arity = method.getParameters().size();
				if (name.equals("equals") && arity == 1 || (name.equals("hashCode") || name.equals("toString")) && arity == 0) {
					continue;
				}
				return method.getReturnType().getKind() == TypeKind.VOID;
			}
			return false;
		}

		Env(final Trees trees, final Elements elements, final Types types) {
			this.trees = trees;
			this.elements = elements;
			this.types = types;
			final Set<String> keys = new LinkedHashSet<>(RULES.keySet());
			keys.addAll(INTERNALS.keySet());
			for (final String key : keys) {
				final String owner = key.substring(0, key.indexOf('#'));
				final String name = key.substring(key.indexOf('#') + 1, key.indexOf('/'));
				final int arity = Integer.parseInt(key.substring(key.indexOf('/') + 1));
				final TypeElement type = elements.getTypeElement(owner);
				if (type == null) {
					continue;
				}
				for (final Element member : type.getEnclosedElements()) {
					if (member instanceof final ExecutableElement m && member.getKind() == ElementKind.METHOD && m.getSimpleName().contentEquals(name)
							&& m.getParameters().size() == arity) {
						this.roots.put(key, m);
					}
				}
			}
		}

		/** @return the key of the method of the tables that m is, or overrides; null when none */
		String keyOf(final ExecutableElement m, final Map<String, ?> table) {
			for (final Map.Entry<String, ExecutableElement> e : this.roots.entrySet()) {
				if (!table.containsKey(e.getKey())) {
					continue;
				}
				final ExecutableElement root = e.getValue();
				if (!root.getSimpleName().contentEquals(m.getSimpleName()) || root.getParameters().size() != m.getParameters().size()) {
					continue;
				}
				if (root.equals(m)) {
					return e.getKey();
				}
				if (m.getEnclosingElement() instanceof final TypeElement in && !m.getModifiers().contains(Modifier.STATIC)
						&& this.elements.overrides(m, root, in)) {
					return e.getKey();
				}
			}
			return null;
		}
	}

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
		final Set<String> imports = new LinkedHashSet<>();
		final List<Site> localSites = new ArrayList<>();
		final Map<String, Integer> localCounts = new TreeMap<>();
			final List<Placement> placements = new ArrayList<>();
			/** The calls of the placements that are rewritten: not reported one by one. */
			final Set<MethodInvocationTree> handled = Collections.newSetFromMap(new IdentityHashMap<>());

		UnitProcessor(final Env env, final CompilationUnitTree cu, final Path file, final String text) {
			this.env = env;
			this.trees = env.trees;
			this.cu = cu;
			this.sp = this.trees.getSourcePositions();
			this.file = file;
			this.rel = relPath(file);
			this.text = text;
			this.pkg = cu.getPackageName() == null ? "" : cu.getPackageName().toString();
			int from = 0;
			while (true) {
				final int b = text.indexOf("// BEGIN fluent overrides", from);
				if (b < 0) {
					break;
				}
				final int e = text.indexOf("// END fluent overrides", b);
				final int end = e < 0 ? text.length() : text.indexOf('\n', e) < 0 ? text.length() : text.indexOf('\n', e) + 1;
				this.skip.add(new int[] { text.lastIndexOf('\n', b) + 1, end });
				from = end;
			}
		}

		void process() {
			scan(new TreePath(this.cu), null);
			resolvePlacements();
			addImports();
			final String out = apply();
			MigrateSurface.this.sites.addAll(this.localSites);
			this.localCounts.forEach((k, v) -> MigrateSurface.this.counts.merge(k, v, Integer::sum));
			if (!out.equals(this.text)) {
				MigrateSurface.this.newTexts.put(this.file, out);
			}
		}

		// ------------------------------------------------------------------ utilities

		private boolean inSkipped(final long pos) {
			return this.skip.stream().anyMatch(r -> pos >= r[0] && pos < r[1]);
		}

		private long start(final Tree t) {
			return this.sp.getStartPosition(this.cu, t);
		}

		private long end(final Tree t) {
			return this.sp.getEndPosition(this.cu, t);
		}

		private String source(final Tree t) {
			return this.text.substring((int) start(t), (int) end(t));
		}

		private String lineText(final long pos) {
			final int s = this.text.lastIndexOf('\n', (int) pos - 1) + 1;
			final int e = this.text.indexOf('\n', (int) pos);
			return this.text.substring(s, e < 0 ? this.text.length() : e).strip();
		}

		private void site(final SiteKind kind, final long pos, final String rule, final String reason, final String suggestion) {
			this.localSites.add(new Site(kind, this.rel, (int) this.cu.getLineMap().getLineNumber(pos), lineText(pos), reason, suggestion));
			this.localCounts.merge(rule, 1, Integer::sum);
		}

		/** Records the edits of one rewrite, and its site (the new code shown is the line with the edits applied). */
		private void rewrite(final String rule, final Edit... list) {
			if (inSkipped(list[0].start)) {
				return;
			}
			for (final Edit e : list) {
				this.edits.add(e);
			}
			final int ls = this.text.lastIndexOf('\n', list[0].start - 1) + 1;
			int le = this.text.indexOf('\n', list[list.length - 1].end);
			le = le < 0 ? this.text.length() : le;
			final StringBuilder line = new StringBuilder();
			int at = ls;
			for (final Edit e : list) {
				if (e.start < at || e.end > le) {
					line.setLength(0);
					line.append("(several lines)");
					at = le;
					break;
				}
				line.append(this.text, at, e.start).append(e.text);
				at = e.end;
			}
			line.append(this.text, Math.min(at, le), le);
			site(SiteKind.REWRITTEN, list[0].start, rule, rule, line.toString().strip());
		}

		private void undecided(final long pos, final String rule, final String reason, final String suggestion) {
			if (!inSkipped(pos)) {
				site(SiteKind.UNDECIDED, pos, rule, reason, suggestion);
			}
		}

		private void note(final long pos, final String rule, final String reason, final String suggestion) {
			if (!inSkipped(pos)) {
				site(SiteKind.NOTE, pos, rule, reason, suggestion);
			}
		}

		private void addImports() {
			for (final String imp : this.imports) {
				final String simple = imp.substring(imp.lastIndexOf('.') + 1);
				final String importPkg = imp.substring(0, imp.lastIndexOf('.'));
				if (importPkg.equals(this.pkg) || this.text.contains("import " + imp + ";")) {
					continue;
				}
				if (this.text.matches("(?s).*import [\\w.]+\\." + simple + ";.*")) {
					continue;
				}
				long at;
				if (!this.cu.getImports().isEmpty()) {
					final ImportTree last = this.cu.getImports().get(this.cu.getImports().size() - 1);
					at = end(last);
				} else if (this.cu.getPackage() != null) {
					at = end(this.cu.getPackage());
				} else {
					at = 0;
				}
				this.edits.add(new Edit((int) at, (int) at, "\nimport " + imp + ";"));
			}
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
					MigrateSurface.this.conflicts++;
					continue;
				}
				out.append(this.text, at, e.start).append(e.text);
				at = e.end;
			}
			return out.append(this.text.substring(at)).toString();
		}

		private boolean inWidgetPackage() {
			return this.pkg.equals(WIDGET_PACKAGE);
		}

		private boolean isThisOrSuper(final ExpressionTree receiver) {
			if (receiver instanceof final IdentifierTree id) {
				return id.getName().contentEquals("this") || id.getName().contentEquals("super");
			}
			return receiver instanceof final MemberSelectTree ms && (ms.getIdentifier().contentEquals("this") || ms.getIdentifier().contentEquals("super"));
		}

		/** Whether the receiver is the instance whose code this is: no receiver, this, Outer.this (not super). */
		private boolean isEnclosingInstance(final ExpressionTree receiver) {
			if (receiver == null) {
				return true;
			}
			if (receiver instanceof final IdentifierTree id) {
				return id.getName().contentEquals("this");
			}
			return receiver instanceof final MemberSelectTree ms && ms.getIdentifier().contentEquals("this");
		}

		private TypeElement typeElementOf(final TypeMirror mirror) {
			if (mirror == null) {
				return null;
			}
			return this.env.types.erasure(mirror) instanceof final DeclaredType declared && declared.asElement() instanceof final TypeElement t ? t : null;
		}

		private boolean isSubtype(final TypeElement type, final TypeElement of) {
			return type != null && of != null && this.env.types.isSubtype(this.env.types.erasure(type.asType()), this.env.types.erasure(of.asType()));
		}

		private boolean isSubtype(final TypeElement type, final String qualifiedName) {
			return isSubtype(type, this.env.elements.getTypeElement(qualifiedName));
		}

		/**
		 * The class that a call reaches: the static type of its receiver (the superclass for super.), and, without a
		 * receiver, the innermost class around the call that has the method (a call in an anonymous class reaches the
		 * method of the class around it).
		 */
		private TypeElement receiverType(final ExpressionTree receiver, final ExecutableElement m) {
			if (receiver != null) {
				return typeElementOf(this.trees.getTypeMirror(new TreePath(getCurrentPath(), receiver)));
			}
			final TypeElement owner = m.getEnclosingElement() instanceof final TypeElement t ? t : null;
			for (TreePath p = getCurrentPath(); p != null; p = p.getParentPath()) {
				if (p.getLeaf() instanceof ClassTree && this.trees.getElement(p) instanceof final TypeElement t && (owner == null || isSubtype(t, owner))) {
					return t;
				}
			}
			return null;
		}

		// ------------------------------------------------------------------ calls

		@Override
		public Void visitMethodInvocation(final MethodInvocationTree node, final Void unused) {
			if (this.trees.getElement(getCurrentPath()) instanceof final ExecutableElement m) {
				invocation(node, m);
			}
			return super.visitMethodInvocation(node, unused);
		}

		private void invocation(final MethodInvocationTree node, final ExecutableElement m) {
			if (this.handled.contains(node)) {
				return;
			}
			final ExpressionTree select = node.getMethodSelect();
			final String name = m.getSimpleName().toString();
			final ExpressionTree receiver = select instanceof final MemberSelectTree ms ? ms.getExpression() : null;
			// EwolContext.getWidgetManager().focusGet() -> getFocusedWidget()
			if (name.equals("focusGet") && receiver instanceof final MethodInvocationTree inner && inner.getArguments().isEmpty()
					&& this.trees.getElement(new TreePath(getCurrentPath(), inner)) instanceof final ExecutableElement im
					&& im.getSimpleName().contentEquals("getWidgetManager") && im.getEnclosingElement() instanceof final TypeElement t
					&& t.getQualifiedName().contentEquals(CONTEXT) && inner.getMethodSelect() instanceof final MemberSelectTree ims) {
				final long from = end(ims.getExpression());
				rewrite("chain.getWidgetManager().focusGet()->getFocusedWidget()", new Edit((int) from, (int) end(node), ".getFocusedWidget()"));
				return;
			}
			if (COMPOUND_NAMES.contains(name) && !inWidgetPackage()) {
				final Compound c = compoundOf(receiver, m, name);
				if (c != null) {
					undecided(start(node), "undecided.compound." + c.type.substring(c.type.lastIndexOf('.') + 1) + "." + name, c.reason + " (" + name + ")", c.suggestion);
					return;
				}
			}
			if (name.equals("addRectangle") && node.getArguments().size() == 4 && !inEwolPackages() && addRectangle(node, m)) {
				return;
			}
			if ((name.equals("getChildren") || name.equals("getChildWidgets")) && node.getArguments().isEmpty() && !inWidgetPackage() && traversed(node)
					&& PART_HOLDERS.stream().anyMatch(q -> isSubtype(receiverType(receiver, m), q))) {
				note(start(node), "note.getChildren(part)", name + "() of a compound widget gives nothing now (its part is its own, and the application cannot reach it)",
						"the result is empty: what was looked for in it is what the application gave the widget (Section.add, Select.items, RadioGroup.add...)");
			}
			if (name.equals("panel") && !inWidgetPackage() && node.getArguments().size() == 1 && isNullLiteral(node.getArguments().get(0)) && m.getModifiers().contains(Modifier.STATIC)
					&& m.getEnclosingElement() instanceof final TypeElement box && box.getQualifiedName().contentEquals(BOX)) {
				final int open = this.text.indexOf('(', (int) (end(node.getMethodSelect()) - name.length()));
				rewrite("panel(null)->panel()", new Edit(open + 1, (int) end(node) - 1, ""));
				return;
			}
			final String internal = this.env.keyOf(m, INTERNALS);
			if (internal != null && receiver != null && !isThisOrSuper(receiver) && !inWidgetPackage()) {
				bridged(node, receiver, internal);
				return;
			}
			final String key = this.env.keyOf(m, RULES);
			final long at = select instanceof MemberSelectTree ? end(select) - name.length() : start(select);
			if (key == null) {
				if ((name.equals("setContent") || name.equals("content")) && node.getArguments().size() == 1 && !inWidgetPackage()
						&& m.getEnclosingElement() instanceof final TypeElement declaring && declaring.getQualifiedName().toString().startsWith(EWOL)) {
					content(node, receiver, m, name, at);
				}
				return;
			}
			final Rule rule = RULES.get(key);
			final boolean resultUsed = isResultUsed();
			if (rule.kind != Kind.GONE) {
				final String self = enclosingMethodName();
				if (isEnclosingInstance(receiver) && rule.to.equals(self)) {
					undecided(start(node), "undecided.self." + name + "->" + rule.to, "inside " + self + "(...), " + name + " renamed would call "
							+ self + " itself", "super." + rule.to + "(...) for the inherited one, or the field of the container");
					return;
				}
				final ExecutableElement innerCaptured = receiver == null ? capturedByInnerClass(m, rule.to) : null;
				if (innerCaptured != null) {
					final String where = ((TypeElement) innerCaptured.getEnclosingElement()).getSimpleName().toString();
					undecided(start(node), "undecided.innerClass." + name + "->" + rule.to, "an inner class around the call has its own " + rule.to
							+ "(...) (" + (where.isEmpty() ? "anonymous" : where) + "): Java binds an unqualified " + rule.to
							+ "(...) to the innermost class that has a method of that name, so the renamed call would reach it, not the container",
							"qualify the call: Outer.this." + rule.to + "(...), with the class of the container for Outer");
					return;
				}
				final ExecutableElement captured = capturedBy(receiver, m, rule.to, newArity(key, rule));
				if (captured != null) {
					final String where = ((TypeElement) captured.getEnclosingElement()).getSimpleName().toString();
					final boolean dialog = CAPTURE_IN_EWOL.contains(rule.to);
					undecided(start(node), "undecided.captured." + name + "->" + rule.to, where + " already has a method " + rule.to + "(...), which is not " + name
							+ ": renamed, the call would reach that one" + (dialog ? " (a Dialog's getContent() is its content, not its frame)" : ""),
							dialog ? "the call meant: getChildren().get(0) for the frame of a dialog or a popup, else " + rule.to
									: "rename your " + rule.to + "(...) first, or call super." + rule.to + "(...) if the ewol method is meant");
					return;
				}
			}
			if (key.equals(MULTI + "#subWidgetReplace/2") && node.getArguments().size() == 2 && isNullLiteral(node.getArguments().get(1)) && !resultUsed) {
				// replace(old, null) throws now: removing the old one is what it meant
				rewrite("replace(a, null)->remove(a)", new Edit((int) at, (int) at + name.length(), "remove"),
						new Edit((int) end(node.getArguments().get(0)), (int) end(node.getArguments().get(1)), ""));
				return;
			}
			if (rule.kind == Kind.RENAME && CONTENT_SETTERS.contains(name) && node.getArguments().size() == 1 && !inWidgetPackage() && content(node, receiver, m, name, at)) {
				return;
			}
			switch (rule.kind) {
			case GONE -> undecided(start(node), "gone." + name, name + " is gone", rule.suggestion);
			case RENAME -> {
				if (rule.resultChanges && resultUsed) {
					undecided(start(node), "undecided." + name + "(result used)", name + " returned a value, " + rule.to + " returns the container", rule.suggestion);
					return;
				}
				rewrite("rename." + name + "->" + rule.to, new Edit((int) at, (int) at + name.length(), rule.to));
			}
			case TEMPLATE -> {
				if (rule.resultChanges && resultUsed) {
					undecided(start(node), "undecided." + name + "(result used)", name + " returned a value, " + rule.to + " returns the container", rule.suggestion);
					return;
				}
				final String args = rule.args.replace("$0", node.getArguments().isEmpty() ? "" : source(node.getArguments().get(0)));
				// the name, then the argument list (the argument keeps its own rewrites: only the text around it changes)
				final int open = this.text.indexOf('(', (int) at + name.length());
				final List<Edit> list = new ArrayList<>();
				list.add(new Edit((int) at, (int) at + name.length(), rule.to));
				if (node.getArguments().isEmpty()) {
					list.add(new Edit(open + 1, open + 1, args));
				} else if (rule.args.startsWith("0, ")) {
					list.add(new Edit((int) start(node.getArguments().get(0)), (int) start(node.getArguments().get(0)), "0, "));
				}
				rewrite("template." + name + "->" + rule.to + "(" + rule.args.replace("$0", "w") + ")", list.toArray(new Edit[0]));
				if (rule.importNeeded != null) {
					this.imports.add(rule.importNeeded);
				}
			}
			}
		}

		/** Whether the code is in the packages of ewol itself (migrated by hand). */
		private boolean inEwolPackages() {
			return this.pkg.equals("org.atriasoft.ewol") || this.pkg.startsWith(EWOL);
		}

		/** Whether the value of the call is indexed, iterated, counted... (a call on it, or the expression of a for each). */
		private boolean traversed(final MethodInvocationTree node) {
			final Tree parent = getCurrentPath().getParentPath().getLeaf();
			return parent instanceof final MemberSelectTree ms && ms.getExpression() == node || parent instanceof final EnhancedForLoopTree loop && loop.getExpression() == node;
		}

		/**
		* addRectangle(position, size, insets, radius) of the compositing: the second argument is the size now, it was
		* the opposite corner. A second argument that is X.less(position), with the position of the first argument, is
		* a size already.
		* @return whether the call is dealt with
		*/
		private boolean addRectangle(final MethodInvocationTree node, final ExecutableElement m) {
			if (m.getParameters().size() != 4 || !(m.getEnclosingElement() instanceof final TypeElement declaring) || !declaring.getQualifiedName().toString().startsWith(EWOL + "compositing.")
					|| !this.env.types.erasure(m.getParameters().get(2).asType()).toString().equals("org.atriasoft.etk.Insets")) {
				return false;
			}
			final ExpressionTree position = node.getArguments().get(0);
			final ExpressionTree second = node.getArguments().get(1);
			if (second instanceof final MethodInvocationTree less && less.getMethodSelect() instanceof final MemberSelectTree ms && ms.getIdentifier().contentEquals("less")
					&& less.getArguments().size() == 1 && source(less.getArguments().get(0)).equals(source(position))) {
				return true;
			}
			undecided(start(node), "undecided.addRectangle(size)", "addRectangle(position, size, insets, radius): the 2nd argument is a size now, it was the opposite corner",
					"pass stop.less(position)");
			return true;
		}

		@Override
		public Void visitClass(final ClassTree node, final Void unused) {
			if (!inWidgetPackage() && this.trees.getElement(getCurrentPath()) instanceof final TypeElement t && typeElementOf(t.getSuperclass()) instanceof final TypeElement sup
					&& FINAL_CLASSES.contains(sup.getQualifiedName().toString())) {
				final Tree around = getCurrentPath().getParentPath().getLeaf();
				final String simple = sup.getSimpleName().toString();
				undecided(around instanceof NewClassTree ? start(around) : start(node), "undecided.final." + simple, simple + " is final: it cannot be extended (or subclassed anonymously)",
						"compose it: hold one in a widget of yours instead of extending it");
			}
			return super.visitClass(node, unused);
		}

		/** The compound widget whose children API this call is, null when none. */
		private Compound compoundOf(final ExpressionTree receiver, final ExecutableElement m, final String name) {
			final TypeElement type = receiverType(receiver, m);
			if (type == null) {
				return null;
			}
			for (final Compound c : COMPOUNDS) {
				if ((c.names.contains(name) || c.widgetOnly.contains(name) && firstParameterIsWidget(m)) && isSubtype(type, c.type)) {
					return c;
				}
			}
			return null;
		}

		private boolean firstParameterIsWidget(final ExecutableElement m) {
			return !m.getParameters().isEmpty() && this.env.types.erasure(m.getParameters().get(0).asType()).toString().startsWith(WIDGET);
		}

		private boolean isNullLiteral(final ExpressionTree e) {
			if (e instanceof final ParenthesizedTree p) {
				return isNullLiteral(p.getExpression());
			}
			return e instanceof final LiteralTree lit && lit.getKind() == Tree.Kind.NULL_LITERAL;
		}

		/** Whether the argument of a content setter may be null (a variable, a field, a getter, a condition with null in it). */
		private boolean mayBeNull(final ExpressionTree e) {
			if (e instanceof final ParenthesizedTree p) {
				return mayBeNull(p.getExpression());
			}
			if (e instanceof final TypeCastTree c) {
				return mayBeNull(c.getExpression());
			}
			if (e instanceof final ConditionalExpressionTree c) {
				return mayBeNull(c.getTrueExpression()) || mayBeNull(c.getFalseExpression());
			}
			if (isNullLiteral(e)) {
				return true;
			}
			if (e instanceof final IdentifierTree id) {
				return !id.getName().contentEquals("this");
			}
			if (e instanceof final MemberSelectTree ms) {
				return !ms.getIdentifier().contentEquals("this") && !ms.getIdentifier().contentEquals("class");
			}
			if (e instanceof final MethodInvocationTree call) {
				final ExpressionTree sel = call.getMethodSelect();
				final String called = sel instanceof final MemberSelectTree ms ? ms.getIdentifier().toString() : sel.toString();
				return MAY_RETURN_NULL.matcher(called).matches();
			}
			return false;
		}

		/**
		* A content setter of a single-child container (SingleContainer, Window and what extends them): null is not
		* accepted any more, clearContent() empties it.
		* @return whether the call is dealt with (rewritten, or left UNDECIDED)
		*/
		private boolean content(final MethodInvocationTree node, final ExpressionTree receiver, final ExecutableElement m, final String name, final long at) {
			final TypeElement type = receiverType(receiver, m);
			if (!isSubtype(type, SINGLE) && !isSubtype(type, WINDOW)) {
				return false;
			}
			final ExpressionTree arg = node.getArguments().get(0);
			if (isNullLiteral(arg)) {
				if ((name.equals("child") || name.equals("content")) && isResultUsed()) {
					undecided(start(node), "undecided." + name + "(null)(result used)", name + "(null) returned the container, clearContent() returns nothing",
							"split the chain: container.clearContent(); then the rest of the chain on the container");
					return true;
				}
				rewrite("clear." + name + "(null)->clearContent()", new Edit((int) at, (int) end(node), "clearContent()"));
				return true;
			}
			if (mayBeNull(arg)) {
				note(start(node), "note.content(maybe null)", name + "(" + source(arg) + "): the content throws on null now", "clearContent() to empty the container");
			}
			return false;
		}

		/**
		* A method of the type of the call that already has the new name, other than the old method: the call renamed
		 * would reach it instead of the ewol one (a user's add(w), clear(), measure()...; a Dialog's getContent() is its
		 * content, while SingleContainer.getSubWidget() gave its frame).
		 * @param arity the number of parameters of the new method
		 * @return that method, null when none
		 */
		private ExecutableElement capturedBy(final ExpressionTree receiver, final ExecutableElement called, final String to, final int arity) {
			final TypeElement type = receiverType(receiver, called);
			if (type == null) {
				return null;
			}
			for (final Element member : this.env.elements.getAllMembers(type)) {
				if (member instanceof final ExecutableElement other && member.getKind() == ElementKind.METHOD && other.getSimpleName().contentEquals(to)
						&& (other.getParameters().size() == arity || other.isVarArgs() && other.getParameters().size() <= arity + 1)
						&& this.env.keyOf(other, RULES) == null && other.getEnclosingElement() instanceof final TypeElement declaring) {
					final String q = declaring.getQualifiedName().toString();
					if (!q.equals("java.lang.Object") && (!q.startsWith(EWOL) || CAPTURE_IN_EWOL.contains(to))) {
						return other;
					}
				}
			}
			return null;
		}

		/**
		 * A method of the new name in a class around an unqualified call that is inside the class the call reaches
		 * (an anonymous Iterator that has its own remove(), a local class): Java binds the call to the innermost class
		 * that has a method of that name, whatever its parameters.
		 * @return that method, null when none
		 */
		private ExecutableElement capturedByInnerClass(final ExecutableElement called, final String to) {
			final TypeElement target = receiverType(null, called);
			if (target == null) {
				return null;
			}
			for (TreePath p = getCurrentPath(); p != null; p = p.getParentPath()) {
				if (!(p.getLeaf() instanceof ClassTree) || !(this.trees.getElement(p) instanceof final TypeElement t)) {
					continue;
				}
				if (t.equals(target)) {
					return null;
				}
				for (final Element member : this.env.elements.getAllMembers(t)) {
					if (member instanceof final ExecutableElement other && member.getKind() == ElementKind.METHOD && other.getSimpleName().contentEquals(to)
							&& this.env.keyOf(other, RULES) == null && other.getEnclosingElement() instanceof final TypeElement declaring
							&& !declaring.getQualifiedName().contentEquals("java.lang.Object")) {
						return other;
					}
				}
			}
			return null;
		}

		/** The number of parameters of the new method of a rule. */
		private int newArity(final String key, final Rule rule) {
			if (rule.kind == Kind.TEMPLATE) {
				return rule.args.isBlank() ? 0 : rule.args.split(",").length;
			}
			return Integer.parseInt(key.substring(key.indexOf('/') + 1));
		}

		/** The name of the method whose code this is, null outside a method. */
		private String enclosingMethodName() {
			for (TreePath p = getCurrentPath(); p != null; p = p.getParentPath()) {
				if (p.getLeaf() instanceof final MethodTree method) {
					final Element e = this.trees.getElement(p);
					final String key = e instanceof final ExecutableElement m ? this.env.keyOf(m, RULES) : null;
					return key == null ? method.getName().toString() : RULES.get(key).to;
				}
			}
			return null;
		}

		/** Whether the value of the current call is used: not a statement, nor the body of a lambda that returns nothing. */
		private boolean isResultUsed() {
			final TreePath parent = getCurrentPath().getParentPath();
			if (parent.getLeaf() instanceof ExpressionStatementTree) {
				return false;
			}
			if (parent.getLeaf() instanceof LambdaExpressionTree
					&& this.trees.getTypeMirror(parent) instanceof final DeclaredType target
					&& target.asElement() instanceof final TypeElement itf) {
				for (final Element member : this.env.elements.getAllMembers(itf)) {
					if (member instanceof final ExecutableElement method && method.getModifiers().contains(Modifier.ABSTRACT)) {
						return method.getReturnType().getKind() != TypeKind.VOID;
					}
				}
			}
			return true;
		}

		/** The helper that replaces a protected internal called on another widget. */
		private String helperFor(final String name) {
			return switch (name) {
			case "calculateMinMaxSize" -> "in a container, measureChild(child) (protected static helper of Widget); elsewhere child.requestLayout() (the next frame measures and lays out the window)";
			case "setOrigin", "setSize", "onChangeSize" -> "in a container, placeChild(child, origin, size) (origin, size, then its layout; protected static helper of Widget); elsewhere child.requestLayout()";
			case "getWidgetAtPos" -> "in a container, hitChild(child, pos) (protected static helper of Widget); the window of the context finds the widget under the pointer for the events";
			case "getTooltipOwner" -> "none: the tooltip manager of the window decides the owner; ask the window for the tooltip, or keep the widget that has the tooltip";
			default -> CONTAINER_HELPERS;
			};
		}

		/** An internal called on another widget, outside the package of Widget. */
		private void bridged(final MethodInvocationTree node, final ExpressionTree receiver, final String key) {
			final String to = INTERNALS.get(key);
			final String name = key.substring(key.indexOf('#') + 1, key.indexOf('/'));
			if (!MigrateSurface.this.options.bridge) {
				undecided(start(node), "undecided.internal." + name, name + "() is protected now (the surface of a widget author)", helperFor(name));
				return;
			}
			final List<Edit> list = new ArrayList<>();
			list.add(new Edit((int) start(receiver), (int) start(receiver), "WidgetInternals." + to + "("));
			if (node.getArguments().isEmpty()) {
				list.add(new Edit((int) end(receiver), (int) end(node), ")"));
			} else {
				list.add(new Edit((int) end(receiver), (int) start(node.getArguments().get(0)), ", "));
			}
			rewrite("bridge." + name + "->WidgetInternals." + to, list.toArray(new Edit[0]));
			this.imports.add(BRIDGE);
		}

		@Override
		public Void visitMemberReference(final MemberReferenceTree node, final Void unused) {
			if (this.trees.getElement(getCurrentPath()) instanceof final ExecutableElement m) {
				final String key = this.env.keyOf(m, RULES);
				final Rule rule = key == null ? null : RULES.get(key);
				final String name = m.getSimpleName().toString();
				if (rule != null && rule.kind == Kind.RENAME && !rule.resultChanges) {
					final long at = end(node) - name.length();
					rewrite("rename." + name + "->" + rule.to + " (reference)", new Edit((int) at, (int) end(node), rule.to));
				} else if (rule != null && rule.kind == Kind.RENAME && this.env.returnsVoid(this.trees.getTypeMirror(getCurrentPath()))) {
					// the result that changed is not used: the reference is a Consumer, a Runnable...
					final long at = end(node) - name.length();
					rewrite("rename." + name + "->" + rule.to + " (reference, result unused)", new Edit((int) at, (int) end(node), rule.to));
				} else if (rule != null) {
					undecided(start(node), "undecided.reference." + name, "a reference to " + name, rule.suggestion == null ? rule.to : rule.suggestion);
				}
			}
			return super.visitMemberReference(node, unused);
		}

		// ------------------------------------------------------------------ child.setOrigin / setSize / onChangeSize

		@Override
		public Void visitBlock(final BlockTree node, final Void unused) {
			if (!MigrateSurface.this.options.bridge && !inWidgetPackage() && insideWidget()) {
				findPlacements(node.getStatements());
			}
			return super.visitBlock(node, unused);
		}

		/** Whether the code is inside a widget subclass (or a class nested in one): the protected static helpers of Widget are reachable. */
		private boolean insideWidget() {
			for (TreePath p = getCurrentPath(); p != null; p = p.getParentPath()) {
				if (p.getLeaf() instanceof ClassTree && isSubtype(typeElementOf(this.trees.getElement(p) instanceof final TypeElement t ? t.asType() : null), WIDGET)) {
					return true;
				}
			}
			return false;
		}

		private String internalKey(final MethodInvocationTree call) {
			return this.trees.getElement(new TreePath(getCurrentPath(), call)) instanceof final ExecutableElement m ? this.env.keyOf(m, INTERNALS) : null;
		}

		/** Consecutive statements child.setOrigin(o); child.setSize(s); child.onChangeSize(); (the first two in any order). */
		private void findPlacements(final List<? extends StatementTree> statements) {
			final String origin = WIDGET + "#setOrigin/1";
			final String size = WIDGET + "#setSize/1";
			final String layout = WIDGET + "#onChangeSize/0";
			for (int i = 0; i + 2 < statements.size(); i++) {
				final MethodInvocationTree[] calls = new MethodInvocationTree[3];
				final String[] keys = new String[3];
				for (int k = 0; k < 3; k++) {
					if (statements.get(i + k) instanceof final ExpressionStatementTree es && es.getExpression() instanceof final MethodInvocationTree call
							&& call.getMethodSelect() instanceof MemberSelectTree) {
						calls[k] = call;
						keys[k] = internalKey(call);
					}
				}
				if (calls[2] == null || !layout.equals(keys[2]) || !(origin.equals(keys[0]) && size.equals(keys[1]) || size.equals(keys[0]) && origin.equals(keys[1]))) {
					continue;
				}
				final ExpressionTree receiver = ((MemberSelectTree) calls[0].getMethodSelect()).getExpression();
				final String receiverText = source(receiver);
				if (!receiverText.equals(source(((MemberSelectTree) calls[1].getMethodSelect()).getExpression()))
						|| !receiverText.equals(source(((MemberSelectTree) calls[2].getMethodSelect()).getExpression())) || isEnclosingInstance(receiver) || isThisOrSuper(receiver)) {
					continue;
				}
				final MethodInvocationTree originCall = origin.equals(keys[0]) ? calls[0] : calls[1];
				final MethodInvocationTree sizeCall = origin.equals(keys[0]) ? calls[1] : calls[0];
				final ExpressionTree originArg = originCall.getArguments().get(0);
				final ExpressionTree sizeArg = sizeCall.getArguments().get(0);
				final long first = start(statements.get(i));
				final boolean tight = blank(end(statements.get(i)), start(statements.get(i + 1))) && blank(end(statements.get(i + 1)), start(statements.get(i + 2)));
				final boolean safe = tight && isSimpleReceiver(receiver) && isPure(originArg) && isPure(sizeArg) && !source(originArg).contains(receiverText)
						&& !source(sizeArg).contains(receiverText);
				if (safe && !inSkipped(first)) {
					this.placements.add(new Placement((int) first, (int) end(statements.get(i + 2)), receiverText, (int) start(originArg), (int) end(originArg), (int) start(sizeArg),
							(int) end(sizeArg)));
					for (final MethodInvocationTree call : calls) {
						this.handled.add(call);
					}
				} else {
					note(first, "note.placement", receiverText + ".setOrigin / setSize / onChangeSize in a row: " + (tight ? "the receiver or an argument is not simple (a call, a side effect, the receiver itself read)"
							: "comments between the statements") + ", so it is not rewritten", "placeChild(" + receiverText + ", origin, size); (protected static helper of Widget: origin, size, then its layout)");
				}
				i += 2;
			}
		}

		private boolean blank(final long from, final long to) {
			return this.text.substring((int) from, (int) to).isBlank();
		}

		/** A simple name or a field: x, this.x, a.b.c. */
		private boolean isSimpleReceiver(final ExpressionTree e) {
			if (e instanceof final IdentifierTree id) {
				return !id.getName().contentEquals("super");
			}
			return e instanceof final MemberSelectTree ms && isSimpleReceiver(ms.getExpression());
		}

		/** An expression without side effect: literals, names, fields, operators, constructors and accessors of such. */
		private boolean isPure(final ExpressionTree e) {
			if (e instanceof LiteralTree || e instanceof IdentifierTree) {
				return true;
			}
			if (e instanceof final MemberSelectTree ms) {
				return isPure(ms.getExpression());
			}
			if (e instanceof final ParenthesizedTree p) {
				return isPure(p.getExpression());
			}
			if (e instanceof final TypeCastTree c) {
				return isPure(c.getExpression());
			}
			if (e instanceof final UnaryTree u) {
				final Tree.Kind kind = u.getKind();
				return kind != Tree.Kind.PREFIX_INCREMENT && kind != Tree.Kind.PREFIX_DECREMENT && kind != Tree.Kind.POSTFIX_INCREMENT && kind != Tree.Kind.POSTFIX_DECREMENT
						&& isPure(u.getExpression());
			}
			if (e instanceof final BinaryTree b) {
				return isPure(b.getLeftOperand()) && isPure(b.getRightOperand());
			}
			if (e instanceof final ConditionalExpressionTree c) {
				return isPure(c.getCondition()) && isPure(c.getTrueExpression()) && isPure(c.getFalseExpression());
			}
			if (e instanceof final NewClassTree n) {
				return n.getEnclosingExpression() == null && n.getClassBody() == null && n.getArguments().stream().allMatch(this::isPure);
			}
			if (e instanceof final MethodInvocationTree call && call.getMethodSelect() instanceof final MemberSelectTree ms) {
				final String called = ms.getIdentifier().toString();
				if (ms.getExpression() instanceof final IdentifierTree owner && PURE_STATIC_OWNERS.contains(owner.getName().toString())) {
					return call.getArguments().stream().allMatch(this::isPure);
				}
				return call.getArguments().isEmpty() && PURE_ACCESSOR.matcher(called).matches() && isPure(ms.getExpression());
			}
			return false;
		}

		/**
		* The placements found: the three statements become placeChild(child, origin, size); in one edit, with the
		* rewrites made inside the two arguments (a subWidget field read...) carried over into the new text.
		*/
		private void resolvePlacements() {
			for (final Placement p : this.placements) {
				final String origin = applied(p.originStart, p.originEnd);
				final String size = applied(p.sizeStart, p.sizeEnd);
				this.edits.removeIf(e -> e.start >= p.start && e.end <= p.end);
				final String code = "placeChild(" + p.receiver + ", " + origin + ", " + size + ");";
				this.edits.add(new Edit(p.start, p.end, code));
				final String rule = "placement.setOrigin+setSize+onChangeSize->placeChild";
				site(SiteKind.REWRITTEN, p.start, rule, rule, code);
			}
		}

		/** The text of a range with the edits inside it applied. */
		private String applied(final int from, final int to) {
			final List<Edit> inside = this.edits.stream().filter(e -> e.start >= from && e.end <= to).sorted(Comparator.comparingInt((Edit x) -> x.start)).collect(Collectors.toList());
			final StringBuilder out = new StringBuilder();
			int at = from;
			for (final Edit e : inside) {
				if (e.start < at) {
					continue;
				}
				out.append(this.text, at, e.start).append(e.text);
				at = e.end;
			}
			return out.append(this.text, at, to).toString();
		}

		// ------------------------------------------------------------------ declarations (overrides)

		@Override
		public Void visitMethod(final MethodTree node, final Void unused) {
			if (this.trees.getElement(getCurrentPath()) instanceof final ExecutableElement m) {
				final String key = this.env.keyOf(m, RULES);
				final Rule rule = key == null ? null : RULES.get(key);
				final String name = node.getName().toString();
				final List<Edit> list = new ArrayList<>();
				String label = null;
				String newName = name;
				if (rule != null && (rule.kind == Kind.RENAME || rule.kind == Kind.TEMPLATE) && !rule.resultChanges && rule.args == null) {
					final int at = declarationNameStart(node, name);
					if (at >= 0) {
						list.add(new Edit(at, at + name.length(), rule.to));
						label = "declaration." + name + "->" + rule.to;
						newName = rule.to;
					} else {
						undecided(namePos(node), "undecided.declaration." + name, "the name of the declaration of " + name + " was not found in the text", "rename it to " + rule.to + " by hand");
					}
				} else if (rule != null) {
					undecided(namePos(node), "undecided.override." + name, name + " overrides a method that is " + (rule.kind == Kind.GONE ? "gone" : "replaced"),
							rule.suggestion == null ? rule.to + "(" + rule.args + ")" : rule.suggestion);
				} else {
					declaredWithNewName(node, m);
				}
				if (rule == null || !list.isEmpty()) {
					final Edit visibility = protectedAgain(node, m, newName);
					if (visibility != null) {
						list.add(0, visibility);
						label = label == null ? "declaration." + name + " public->protected" : label + ", public->protected";
					}
				}
				if (!list.isEmpty()) {
					rewrite(label, list.toArray(new Edit[0]));
				}
			}
			return super.visitMethod(node, unused);
		}

		/**
		* A public override, in the code being migrated, of a method that is protected in the new ewol goes back to
		* protected (PROTECTED_IN_NEW, system*). One that implements an interface method stays public. Either way, a NOTE:
		* a caller elsewhere does not compile any more, javac flags it.
		* @param newName the name of the method once migrated
		* @return the edit of the modifier, null when there is none to make
		*/
		private Edit protectedAgain(final MethodTree node, final ExecutableElement m, final String newName) {
			if (inWidgetPackage() || !m.getModifiers().contains(Modifier.PUBLIC) || m.getModifiers().contains(Modifier.STATIC)
					|| !(PROTECTED_IN_NEW.contains(newName) || newName.startsWith(PROTECTED_PREFIX))
					|| !(m.getEnclosingElement() instanceof final TypeElement in) || !isSubtype(in, WIDGET)) {
				return null;
			}
			final ExecutableElement overridden = nearestOverridden(m, in);
			if (overridden == null || !(overridden.getEnclosingElement() instanceof final TypeElement declaring) || !declaring.getQualifiedName().toString().startsWith(EWOL)) {
				return null;
			}
			if (implementsInterfaceMethod(m, in, in)) {
				note(namePos(node), "note.public(interface)." + newName, newName + "() is protected in ewol now, but this method implements an interface method: it stays public",
						"a caller of the widget through that interface still compiles; a caller on the widget itself is flagged by javac");
				return null;
			}
			final int at = publicKeyword(node);
			if (at < 0) {
				return null;
			}
			note(namePos(node), "note.public->protected." + newName, newName + "() is protected in ewol now: this public override goes back to protected",
					"a caller outside this class and its package does not compile any more (javac flags it): call requestLayout() or the helpers of the container instead");
			return new Edit(at, at + "public".length(), "protected");
		}

		/** The method of the nearest superclass (up to Object) that m overrides, null when none. */
		private ExecutableElement nearestOverridden(final ExecutableElement m, final TypeElement in) {
			TypeMirror sup = in.getSuperclass();
			while (sup instanceof final DeclaredType declared && declared.asElement() instanceof final TypeElement t) {
				for (final Element e : t.getEnclosedElements()) {
					if (e instanceof final ExecutableElement other && e.getKind() == ElementKind.METHOD && other.getSimpleName().contentEquals(m.getSimpleName())
							&& this.env.elements.overrides(m, other, in)) {
						return other;
					}
				}
				sup = t.getSuperclass();
			}
			return null;
		}

		/** Whether m implements a method of an interface among the supertypes of the type (the interfaces of its superclasses too). */
		private boolean implementsInterfaceMethod(final ExecutableElement m, final TypeElement in, final TypeElement of) {
			for (final TypeMirror sup : this.env.types.directSupertypes(of.asType())) {
				if (!(this.env.types.asElement(sup) instanceof final TypeElement t)) {
					continue;
				}
				if (t.getKind() == ElementKind.INTERFACE) {
					for (final Element e : t.getEnclosedElements()) {
						if (e instanceof final ExecutableElement other && e.getKind() == ElementKind.METHOD && other.getSimpleName().contentEquals(m.getSimpleName())
								&& this.env.elements.overrides(m, other, in)) {
							return true;
						}
					}
				}
				if (implementsInterfaceMethod(m, in, t)) {
					return true;
				}
			}
			return false;
		}

		/** The offset of the public keyword of a method declaration (after its annotations, before its return type), -1 when not found. */
		private int publicKeyword(final MethodTree node) {
			final ModifiersTree mods = node.getModifiers();
			long from = start(mods);
			if (from < 0 || node.getReturnType() == null || start(node.getReturnType()) < 0) {
				return -1;
			}
			for (final AnnotationTree a : mods.getAnnotations()) {
				from = Math.max(from, end(a));
			}
			final String head = this.text.substring((int) from, (int) start(node.getReturnType()));
			final Matcher found = Pattern.compile("\\bpublic\\b").matcher(head);
			return found.find() ? (int) from + found.start() : -1;
		}

		/** Where a declaration is reported: its name (not its annotations). */
		private long namePos(final MethodTree node) {
			final int at = declarationNameStart(node, node.getName().toString());
			return at >= 0 ? at : start(node);
		}

		/**
		 * The offset of the name of a method declaration, from the tree: after its return type, past the blanks and the
		 * comments (a space before the parenthesis, a comment with the name in it, a longer name do not matter).
		 * @return -1 when the text there is not the name
		 */
		private int declarationNameStart(final MethodTree node, final String name) {
			int pos = (int) (node.getReturnType() == null ? start(node) : end(node.getReturnType()));
			while (pos < this.text.length()) {
				final char c = this.text.charAt(pos);
				if (Character.isWhitespace(c)) {
					pos++;
				} else if (this.text.startsWith("//", pos)) {
					final int e = this.text.indexOf('\n', pos);
					pos = e < 0 ? this.text.length() : e + 1;
				} else if (this.text.startsWith("/*", pos)) {
					final int e = this.text.indexOf("*/", pos + 2);
					pos = e < 0 ? this.text.length() : e + 2;
				} else {
					break;
				}
			}
			final int after = pos + name.length();
			return this.text.startsWith(name, pos) && (after >= this.text.length() || !Character.isJavaIdentifierPart(this.text.charAt(after))) ? pos : -1;
		}

		/**
		 * A method of the code being migrated that has the name of a new method of ewol, without overriding an ewol
		 * method of that name already: once migrated, it overrides the new method (or hides it).
		 */
		private void declaredWithNewName(final MethodTree node, final ExecutableElement m) {
			if (!(m.getEnclosingElement() instanceof final TypeElement in) || m.getModifiers().contains(Modifier.STATIC) || overridesEwol(m, in)) {
				return;
			}
			final String name = m.getSimpleName().toString();
			for (final Map.Entry<String, Rule> e : RULES.entrySet()) {
				final Rule rule = e.getValue();
				if (rule.kind == Kind.GONE || !name.equals(rule.to) || newArity(e.getKey(), rule) != m.getParameters().size()) {
					continue;
				}
				final String owner = e.getKey().substring(0, e.getKey().indexOf('#'));
				if (isSubtype(in, owner) && !in.getQualifiedName().contentEquals(owner)) {
					note(namePos(node), "note.newname." + name, name + "(...) is also the new name of " + e.getKey().substring(e.getKey().indexOf('#') + 1, e.getKey().indexOf('/'))
							+ "(...) of " + owner.substring(owner.lastIndexOf('.') + 1) + ": once migrated, this method overrides the ewol one",
							"rename this method, or keep it if it is meant as the override");
					return;
				}
			}
		}

		/** Whether a method overrides, in an ewol class, a method of the same name (a method that was already one of the API). */
		private boolean overridesEwol(final ExecutableElement m, final TypeElement in) {
			for (final Element member : this.env.elements.getAllMembers(in)) {
				if (member instanceof final ExecutableElement other && member.getKind() == ElementKind.METHOD && !other.equals(m)
						&& other.getSimpleName().contentEquals(m.getSimpleName()) && other.getEnclosingElement() instanceof final TypeElement declaring
						&& declaring.getQualifiedName().toString().startsWith(EWOL) && this.env.elements.overrides(m, other, in)) {
					return true;
				}
			}
			return false;
		}

		// ------------------------------------------------------------------ the fields of the containers

		@Override
		public Void visitIdentifier(final IdentifierTree node, final Void unused) {
			field(node, null);
			return super.visitIdentifier(node, unused);
		}

		@Override
		public Void visitMemberSelect(final MemberSelectTree node, final Void unused) {
			if (!(getCurrentPath().getParentPath().getLeaf() instanceof ImportTree)) {
				field(node, node);
			}
			return super.visitMemberSelect(node, unused);
		}

		/** A field of an ewol widget class (or of EwolObject) used from a subclass, outside the package of Widget. */
		private void field(final ExpressionTree node, final MemberSelectTree select) {
			if (!(this.trees.getElement(getCurrentPath()) instanceof final Element e) || e.getKind() != ElementKind.FIELD || inWidgetPackage()
					|| !(e.getEnclosingElement() instanceof final TypeElement owner)) {
				return;
			}
			final String q = owner.getQualifiedName().toString();
			if (!e.getSimpleName().contentEquals("subWidget") || (!q.equals(SINGLE) && !q.equals(MULTI))) {
				ewolField(node, select, e, owner);
				return;
			}
			final String getter = q.equals(SINGLE) ? "getContent()" : "getChildren()";
			final Tree parent = getCurrentPath().getParentPath().getLeaf();
			if ((parent instanceof final AssignmentTree a && a.getVariable() == node) || (parent instanceof final CompoundAssignmentTree c && c.getVariable() == node)) {
				undecided(start(node), "undecided.field.subWidget(write)", "the field subWidget is private now",
						q.equals(SINGLE) ? "setContent(w)" : "add(w) / remove(w) / clear()");
				return;
			}
			if (q.equals(MULTI) && parent instanceof final MemberSelectTree use && getCurrentPath().getParentPath().getParentPath().getLeaf() instanceof MethodInvocationTree
					&& Set.of("add", "remove", "clear", "set", "addAll", "removeAll", "removeIf", "sort", "retainAll", "replaceAll").contains(use.getIdentifier().toString())) {
				undecided(start(node), "undecided.field.subWidget(change)", "the list of the children is read-only from outside: getChildren()",
						"add(w) / insert(i, w) / remove(w) / clear() / setChildren(list) of the container");
				return;
			}
			final long at = select == null ? start(node) : end(node) - "subWidget".length();
			rewrite("field.subWidget->" + getter, new Edit((int) at, (int) end(node), getter));
		}

		/**
		* A field of the ewol classes that became private: the declaring class decides (a field of the code being
		* migrated, with the same name, is none of this). The ones of the layout state stay protected (PROTECTED_FIELDS).
		*/
		private void ewolField(final ExpressionTree node, final MemberSelectTree select, final Element field, final TypeElement owner) {
			final String q = owner.getQualifiedName().toString();
			final String name = field.getSimpleName().toString();
			if (!q.startsWith(EWOL) || !isSubtype(owner, OBJECT) || field.getModifiers().contains(Modifier.STATIC) && field.getModifiers().contains(Modifier.FINAL)
					|| PROTECTED_FIELDS.contains(q + "#" + name)) {
				return;
			}
			final Tree parent = getCurrentPath().getParentPath().getLeaf();
			final long at = select == null ? start(node) : end(node) - name.length();
			final String simple = q.substring(q.lastIndexOf('.') + 1);
			final String generic = name + " of " + simple + " is private now: use its getter / setter";
			if (parent instanceof final AssignmentTree a && a.getVariable() == node) {
				final String setter = q.equals(BOX) && name.equals("propertyColor") ? "setBackground" : q.equals(WIDGET) ? switch (name) {
				case "propertyCanFocus" -> "setFocusable";
				case "propertyTabStop" -> "setTabStop";
				case "propertyStretch" -> "setStretch";
				default -> null;
				} : null;
				final boolean statement = getCurrentPath().getParentPath().getParentPath().getLeaf() instanceof ExpressionStatementTree;
				final ExpressionTree value = a.getExpression();
				if (q.equals(WIDGET) && name.equals("propertyHide") && statement && value instanceof final LiteralTree lit && lit.getValue() instanceof final Boolean b) {
					rewrite("field.propertyHide=literal->setVisible", new Edit((int) at, (int) end(a), "setVisible(" + !b + ")"));
				} else if (setter != null && statement) {
					rewrite("field." + name + "=->" + setter, new Edit((int) at, (int) start(value), setter + "("), new Edit((int) end(value), (int) end(value), ")"));
				} else {
					undecided(start(node), "undecided.field." + name + "(write)", generic, name.equals("propertyHide") ? "setVisible(!value)" : setter != null ? setter + "(value) (its value is used here)"
							: "its setter");
				}
				return;
			}
			if (parent instanceof CompoundAssignmentTree c && c.getVariable() == node || parent instanceof final UnaryTree u && isIncrement(u)) {
				undecided(start(node), "undecided.field." + name + "(write)", generic, "its setter");
				return;
			}
			// a read
			if (q.equals(WIDGET) && name.equals("propertyHide") && parent instanceof final UnaryTree not && not.getKind() == Tree.Kind.LOGICAL_COMPLEMENT) {
				rewrite("field.!propertyHide->isVisible()", new Edit((int) start(not), (int) start(node), ""), new Edit((int) at, (int) end(node), "isVisible()"));
			} else if (q.equals(WIDGET) && name.equals("propertyHide")) {
				rewrite("field.propertyHide->!isVisible()", new Edit((int) start(node), (int) start(node), "!"), new Edit((int) at, (int) end(node), "isVisible()"));
			} else if (q.equals(WIDGET) && name.equals("propertyCanFocus")) {
				rewrite("field.propertyCanFocus->isFocusable()", new Edit((int) at, (int) end(node), "isFocusable()"));
			} else if (q.equals(OBJECT) && name.equals("destroy")) {
				rewrite("field.destroy->isDisposed()", new Edit((int) at, (int) end(node), "isDisposed()"));
			} else if (q.equals(OBJECT) && name.equals("name")) {
				rewrite("field.name->getId()", new Edit((int) at, (int) end(node), "getId()"));
			} else if (q.equals(OBJECT) && name.equals("parent") && parent instanceof final MemberSelectTree use && use.getIdentifier().contentEquals("get")
					&& getCurrentPath().getParentPath().getParentPath().getLeaf() instanceof final MethodInvocationTree call && call.getArguments().isEmpty()
					&& call.getMethodSelect() == use) {
				rewrite("field.parent.get()->getParentObject()", new Edit((int) at, (int) end(call), "getParentObject()"));
			} else if (q.equals(BOX) && name.equals("propertyColor")) {
				undecided(start(node), "undecided.field.propertyColor(read)", generic, "getBackground() resolves the theme, it is not the same value: keep the color in a field of yours");
			} else if (q.equals(OBJECT) && name.equals("parent")) {
				undecided(start(node), "undecided.field.parent(read)", generic, "getParentObject() returns the EwolObject itself, not a WeakReference (no get() after it)");
			} else {
				undecided(start(node), "undecided.field." + name + "(read)", generic, "its getter");
			}
		}

		private boolean isIncrement(final UnaryTree u) {
			final Tree.Kind kind = u.getKind();
			return kind == Tree.Kind.PREFIX_INCREMENT || kind == Tree.Kind.PREFIX_DECREMENT || kind == Tree.Kind.POSTFIX_INCREMENT || kind == Tree.Kind.POSTFIX_DECREMENT;
		}
	}

	// ===========================================================================================

	private void writeReport(final int fileCount) throws IOException {
		final Comparator<Site> bySite = Comparator.comparing((Site x) -> x.path).thenComparingInt(x -> x.line);
		final List<Site> rewritten = this.sites.stream().filter(s -> s.kind == SiteKind.REWRITTEN).sorted(bySite).collect(Collectors.toList());
		final List<Site> undecided = this.sites.stream().filter(s -> s.kind == SiteKind.UNDECIDED).sorted(bySite).collect(Collectors.toList());
		final List<Site> notes = this.sites.stream().filter(s -> s.kind == SiteKind.NOTE).sorted(bySite).collect(Collectors.toList());
		try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(this.options.report, StandardCharsets.UTF_8))) {
			w.println("# Public surface migration report (lot 7)");
			w.println();
			w.println("- roots: " + this.options.src.stream().map(this::relPath).collect(Collectors.joining(", ")));
			w.println("- options: dry-run=" + this.options.dryRun + ", bridge=" + this.options.bridge);
			w.println("- files scanned: " + fileCount + " (excluded: " + this.filesExcluded + "), files changed: " + this.newTexts.size());
			w.println("- javac errors while attributing (type resolution may be degraded around them): " + this.errorCount);
			w.println("- edit conflicts dropped: " + this.conflicts);
			w.println("- REWRITTEN sites: " + rewritten.size() + "; UNDECIDED sites (code left as it is): " + undecided.size() + "; NOTE sites: " + notes.size());
			w.println();
			w.println("## Counts per rule");
			w.println();
			w.println("| rule | count |");
			w.println("|---|---|");
			this.counts.forEach((k, v) -> w.println("| " + esc(k) + " | " + v + " |"));
			w.println();
			if (!this.diagnostics.isEmpty()) {
				w.println("## First javac errors");
				w.println();
				this.diagnostics.forEach(d -> w.println("- " + d.replace('\n', ' ')));
				w.println();
			}
			w.println("## UNDECIDED sites");
			w.println();
			w.println("| site | old code | reason | suggestion |");
			w.println("|---|---|---|---|");
			for (final Site s : undecided) {
				w.println("| " + s.path + ":" + s.line + " | `" + esc(s.old.replace("`", "'")) + "` | " + esc(s.reason) + " | " + esc(s.suggestion) + " |");
			}
			w.println();
			w.println("## NOTE sites");
			w.println();
			w.println("| site | code | note | suggestion |");
			w.println("|---|---|---|---|");
			for (final Site s : notes) {
				w.println("| " + s.path + ":" + s.line + " | `" + esc(s.old.replace("`", "'")) + "` | " + esc(s.reason) + " | " + esc(s.suggestion) + " |");
			}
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

	@SuppressWarnings("unused")
	private static boolean isPackage(final Element e) {
		return e instanceof PackageElement;
	}
}
