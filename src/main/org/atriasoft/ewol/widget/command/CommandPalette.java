/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.command;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.CloseResult;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Popup;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.ewol.widget.meta.FuzzyMatch;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyStatus;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The command palette: Ctrl+K opens a search field over the list of the commands of the application, typing filters it
 * (fuzzy: "fo" finds "File: Open"), Up and Down move, Enter runs the command, Escape closes. A command with choices
 * ({@link Command#choices}) opens a second step with them (a breadcrumb shows the way, Backspace on an empty field goes
 * back). With no text, the commands run last come first.
 * <pre>{@code
 * CommandPalette.create()
 *         .commands(Command.of("file.open", "Open").category("File").shortcut("ctrl+o").action(this::open),
 *                 Command.of("theme", "Change theme").choices(() -> themes()))
 *         .install(window);                       // Ctrl+K on the window
 * }</pre>
 *
 * <p>It is a pop-up: the window's shortcuts are silent while it is open. The command runs after the palette closed and
 * the focus came back to where it was; {@link #onRun} fires then, for the user's choice only.</p>
 *
 * <p>Theme style {@code CommandPalette}: the frame of a pop-up, plus {@code width-percent} and {@code max-width};
 * the rows are the style {@code CommandList}.</p>
 */
public final class CommandPalette extends Popup {
	private static final Logger LOGGER = LoggerFactory.getLogger(CommandPalette.class);
	private static final String STYLE_NAME = "CommandPalette";
	private static final String DEFAULT_KEYS = "ctrl+k";
	private static final int RECENT_MAX = 5;

	/** The user ran a command: the command. */
	public static final WidgetEvent<Command> RUN = WidgetEvent.of(CommandPalette.class, "RUN");

	/** A command found by the search: what is shown and how it ranks. */
	private record Hit(Command command, int score, int[] matched, int recency) {
	}

	private final Label breadcrumb = Label.muted("");
	private final TextField field = TextField.create();
	private final CommandList list = new CommandList();
	private final List<Command> commands = new ArrayList<>();
	private final List<Command> path = new ArrayList<>();
	private final List<String> recent = new ArrayList<>();
	private final List<Command> shown = new ArrayList<>();
	/** The choices read when each step of the path opened. */
	private final List<List<Command>> steps = new ArrayList<>();
	private final List<String> boundKeys = new ArrayList<>();
	private Window installedOn = null;
	private String installedKeys = null;
	private Window boundOn = null;
	private float themeWidthPercent = Float.NaN;
	private float themeMaxWidth = Float.NaN;
	private String keys = DEFAULT_KEYS;
	private String placeholder = null;
	private Widget focusBefore = null;

	/** Create a palette with no command. */
	public CommandPalette() {
		setStyleName(STYLE_NAME);
		this.breadcrumb.visible(false);
		this.field.onChange(text -> refresh());
		this.list.onChoose(index -> choose(index));
		final Column content = Column.of(this.breadcrumb, this.field, this.list).gap(6);
		this.list.grow();
		this.field.stretch();
		this.breadcrumb.stretch();
		setContent(content);
	}

	/**
	 * Create a palette with no command.
	 * @return a new CommandPalette
	 */
	public static CommandPalette create() {
		return new CommandPalette();
	}

	// ========================================================================
	// Commands
	// ========================================================================

	/**
	 * Set the commands (replacing the ones there were).
	 * @param newCommands the commands of the first step
	 */
	public void setCommands(final List<Command> newCommands) {
		this.commands.clear();
		this.commands.addAll(newCommands);
		rebind();
		if (isShowing()) {
			refresh();
		}
	}

	/**
	 * Add commands to the first step.
	 * @param newCommands the commands
	 * @return this palette for chaining
	 */
	public CommandPalette commands(final Command... newCommands) {
		this.commands.addAll(Arrays.asList(newCommands));
		rebind();
		if (isShowing()) {
			refresh();
		}
		return this;
	}

	/** @return the commands of the first step */
	public List<Command> getCommands() {
		return Collections.unmodifiableList(this.commands);
	}

	/**
	 * Set the text shown in the empty search field.
	 * @param text the text, null for the translated default
	 * @return this palette for chaining
	 */
	public CommandPalette placeholder(final String text) {
		this.placeholder = text;
		return this;
	}

	/**
	 * The ids of the commands run last, the last one first (at most five).
	 * @return a copy of the list
	 */
	public List<String> recent() {
		return new ArrayList<>(this.recent);
	}

	/**
	 * Set the commands run last (to restore them from a file).
	 * @param ids the ids, the last one run first
	 * @return this palette for chaining
	 */
	public CommandPalette setRecent(final List<String> ids) {
		this.recent.clear();
		for (final String id : ids) {
			if (this.recent.size() < RECENT_MAX && !this.recent.contains(id)) {
				this.recent.add(id);
			}
		}
		return this;
	}

	// ========================================================================
	// Opening
	// ========================================================================

	/**
	 * Set the keys that open the palette on a window, for {@link #install(Window)}.
	 * @param newKeys the keys, such as {@code "ctrl+k"}
	 * @return this palette for chaining
	 */
	public CommandPalette keys(final String newKeys) {
		this.keys = newKeys;
		if (this.installedOn != null) {
			install(this.installedOn);
		}
		return this;
	}

	/**
	 * Open the palette on a window with Ctrl+K (or the keys of {@link #keys(String)}). A second call replaces the first
	 * (the palette is installed on one window at a time).
	 * @param window the window
	 * @return this palette for chaining
	 */
	public CommandPalette install(final Window window) {
		uninstall();
		window.shortcut(this.keys, () -> open(window));
		this.installedOn = window;
		this.installedKeys = this.keys;
		return this;
	}

	/**
	 * Remove the shortcut {@link #install(Window)} added to its window; nothing when it was not installed.
	 * @return this palette for chaining
	 */
	public CommandPalette uninstall() {
		if (this.installedOn != null) {
			this.installedOn.removeShortcut(this.installedKeys);
			this.installedOn = null;
			this.installedKeys = null;
		}
		return this;
	}

	/**
	 * Open the palette on a window with the given keys.
	 * @param window the window
	 * @param openKeys the keys, such as {@code "ctrl+shift+p"}
	 * @return this palette for chaining
	 */
	public CommandPalette install(final Window window, final String openKeys) {
		this.keys = openKeys;
		return install(window);
	}

	/**
	 * Register the shortcut of each command (the first step only) on the window, so that the keys shown in the list work
	 * when the palette is closed too. The action runs with no palette: no recent, no RUN. A second call replaces the
	 * bindings of the first, and the bindings follow {@link #setCommands} and {@link #commands} afterwards.
	 * @param window the window
	 * @return this palette for chaining
	 */
	public CommandPalette bindShortcuts(final Window window) {
		unbindShortcuts();
		this.boundOn = window;
		rebind();
		return this;
	}

	/**
	 * Remove the shortcuts {@link #bindShortcuts(Window)} added to its window, and stop following the commands.
	 * @return this palette for chaining
	 */
	public CommandPalette unbindShortcuts() {
		if (this.boundOn != null) {
			for (final String bound : this.boundKeys) {
				this.boundOn.removeShortcut(bound);
			}
			this.boundKeys.clear();
			this.boundOn = null;
		}
		return this;
	}

	private void rebind() {
		if (this.boundOn == null) {
			return;
		}
		for (final String bound : this.boundKeys) {
			this.boundOn.removeShortcut(bound);
		}
		this.boundKeys.clear();
		for (final Command command : this.commands) {
			if (!command.getShortcut().isEmpty() && command.getAction() != null) {
				this.boundOn.shortcut(command.getShortcut(), () -> {
					if (command.isEnabled()) {
						runAction(command);
					}
				});
				this.boundKeys.add(command.getShortcut());
			}
		}
	}

	private static void runAction(final Command command) {
		try {
			command.getAction().run();
		} catch (final Throwable ex) {
			LOGGER.error("CommandPalette: the action of the command {} failed", command.getId(), ex);
		}
	}

	/** Open the palette on the current window, at the first step. */
	public void open() {
		show();
	}

	/**
	 * Open the palette on a window, at the first step.
	 * @param window the window
	 */
	public void open(final Window window) {
		show(window);
	}

	/** @return true while the palette is open */
	public boolean isOpen() {
		return isShowing();
	}

	@Override
	protected void onShowing() {
		final Style style = getStyle();
		final int state = getStyleState();
		// the theme's size, unless the application set its own (a value other than none or the one the theme gave)
		if (getWidthPercent() == 0.0f || getWidthPercent() == this.themeWidthPercent) {
			this.themeWidthPercent = style.number("width-percent", state, 50.0f);
			setWidthPercent(this.themeWidthPercent);
		}
		if (getMaxWidth() == Float.MAX_VALUE || getMaxWidth() == this.themeMaxWidth) {
			this.themeMaxWidth = style.number("max-width", state, 640.0f);
			maxWidth(this.themeMaxWidth);
		}
		final Widget focused = getWidgetManager() == null ? null : getWidgetManager().focusGet();
		this.focusBefore = focused == this.field ? null : focused;
		resetPath();
		this.field.setText("");
		this.field.setPlaceholder(this.placeholder != null ? this.placeholder : ETranslate.tr("ewol.command.placeholder"));
		refresh();
	}

	@Override
	protected void onShown() {
		this.field.requestFocus();
	}

	// ========================================================================
	// Search
	// ========================================================================

	private List<Command> currentStep() {
		if (this.path.isEmpty()) {
			return this.commands;
		}
		return this.steps.get(this.steps.size() - 1);
	}

	private int recency(final Command command) {
		final int index = this.recent.indexOf(command.getId());
		return index < 0 ? Integer.MAX_VALUE : index;
	}

	/** The commands that match the query, best first. */
	private List<Hit> search(final String query) {
		final List<Hit> hits = new ArrayList<>();
		final boolean top = this.path.isEmpty();
		for (final Command command : currentStep()) {
			if (!command.isEnabled()) {
				continue;
			}
			final int recency = top ? recency(command) : Integer.MAX_VALUE;
			if (query.isBlank()) {
				hits.add(new Hit(command, 0, new int[0], recency));
				continue;
			}
			final Hit hit = match(command, query, recency);
			if (hit != null) {
				hits.add(hit);
			}
		}
		final Comparator<Hit> order;
		if (query.isBlank()) {
			order = Comparator.comparingInt(Hit::recency)
					.thenComparing(hit -> hit.command().getCategory(), String.CASE_INSENSITIVE_ORDER)
					.thenComparing(hit -> hit.command().getTitle(), String.CASE_INSENSITIVE_ORDER);
		} else {
			order = Comparator.comparingInt(Hit::score).reversed().thenComparingInt(Hit::recency)
					.thenComparing(hit -> hit.command().getTitle(), String.CASE_INSENSITIVE_ORDER);
		}
		hits.sort(order);
		return hits;
	}

	private static Hit match(final Command command, final String query, final int recency) {
		final String prefix = labelPrefix(command);
		final FuzzyMatch.Result inTitle = FuzzyMatch.match(command.getTitle(), query);
		if (inTitle != null) {
			final int[] indices = new int[inTitle.indices().length];
			for (int iii = 0; iii < indices.length; iii++) {
				indices[iii] = inTitle.indices()[iii] + prefix.length();
			}
			return new Hit(command, inTitle.score() * 3, indices, recency);
		}
		final FuzzyMatch.Result inLabel = FuzzyMatch.match(command.getLabel(), query);
		if (inLabel != null) {
			return new Hit(command, inLabel.score() * 2, inLabel.indices(), recency);
		}
		int best = -1;
		for (final String word : command.getKeywords()) {
			best = Math.max(best, FuzzyMatch.score(word, query));
		}
		if (best >= 0) {
			return new Hit(command, best, new int[0], recency);
		}
		return null;
	}

	private static String labelPrefix(final Command command) {
		return command.getCategory().isEmpty() ? "" : command.getCategory() + ": ";
	}

	/** The icons of all the commands of the first step and of the steps open, sorted: the list makes one atlas of them. */
	private List<String> iconNames() {
		final TreeSet<String> names = new TreeSet<>();
		for (final Command command : this.commands) {
			addIcon(names, command);
		}
		for (final List<Command> step : this.steps) {
			for (final Command command : step) {
				addIcon(names, command);
			}
		}
		return new ArrayList<>(names);
	}

	private static void addIcon(final Set<String> names, final Command command) {
		if (!command.getIcon().isEmpty()) {
			names.add(command.getIcon());
		}
	}

	private void refresh() {
		final String query = this.field.getText();
		final List<Hit> hits = search(query);
		this.shown.clear();
		final List<CommandList.Row> rows = new ArrayList<>();
		for (final Hit hit : hits) {
			final Command command = hit.command();
			this.shown.add(command);
			rows.add(new CommandList.Row(command.getLabel(), labelPrefix(command).length(), hit.matched(),
					command.getShortcut(), command.getIcon()));
		}
		this.list.setIconNames(iconNames());
		this.list.setRows(rows, ETranslate.tr("ewol.command.empty"));
		if (this.path.isEmpty()) {
			this.breadcrumb.visible(false);
		} else {
			final String separator = ETranslate.tr("ewol.command.separator");
			final StringBuilder way = new StringBuilder();
			for (int iii = 0; iii < this.path.size(); iii++) {
				way.append(iii > 0 ? separator : "").append(this.path.get(iii).getTitle());
			}
			this.breadcrumb.text(ETranslate.tr("ewol.command.breadcrumb", ETranslate.tr("ewol.command.back"), way.toString()));
			this.breadcrumb.visible(true);
		}
		requestLayout();
		requestRedraw();
	}

	// ========================================================================
	// Choosing
	// ========================================================================

	private void choose(final int index) {
		if (index < 0 || index >= this.shown.size()) {
			return;
		}
		final Command command = this.shown.get(index);
		if (command.hasChoices()) {
			// the choices are read once, when the step opens (not at every keystroke)
			final List<Command> choices;
			try {
				choices = command.getChoices();
			} catch (final Throwable ex) {
				LOGGER.error("CommandPalette: the choices of the command {} failed", command.getId(), ex);
				return;
			}
			this.path.add(command);
			this.steps.add(choices);
			this.field.setText("");
			refresh();
			return;
		}
		// a choice records the command that opened its step: "Change theme", not "Dark"
		final String recorded = this.path.isEmpty() ? command.getId() : this.path.get(0).getId();
		this.recent.remove(recorded);
		this.recent.add(0, recorded);
		while (this.recent.size() > RECENT_MAX) {
			this.recent.remove(this.recent.size() - 1);
		}
		final Widget back = this.focusBefore;
		this.focusBefore = null;
		resetPath();
		close(CloseResult.CONFIRMED);
		if (back != null && !back.isDisposed()) {
			back.requestFocus();
		}
		if (command.getAction() != null) {
			runAction(command);
		}
		emit(RUN, command);
	}

	private void resetPath() {
		this.path.clear();
		this.steps.clear();
	}

	private void goBack() {
		this.path.remove(this.path.size() - 1);
		this.steps.remove(this.steps.size() - 1);
		this.field.setText("");
		refresh();
	}

	@Override
	protected void onClosing(final CloseResult result) {
		resetPath();
		if (result != CloseResult.CONFIRMED && this.focusBefore != null && !this.focusBefore.isDisposed()) {
			this.focusBefore.requestFocus();
		}
		this.focusBefore = null;
	}

	/**
	 * The navigation keys. A key reaches the focused field through its parents, the outermost first: the palette sees
	 * Up, Down, Page up, Page down, Enter and Backspace before the field does, and leaves the typing to it.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		switch (event.type()) {
			case UP:
				this.list.moveHighlight(-1, true);
				return true;
			case DOWN:
				this.list.moveHighlight(1, true);
				return true;
			case PAGE_UP:
				this.list.moveHighlight(-this.list.pageRows(), false);
				return true;
			case PAGE_DOWN:
				this.list.moveHighlight(this.list.pageRows(), false);
				return true;
			case CHARACTER:
				break;
			default:
				return false;
		}
		if (event.isEnter()) {
			// a held Enter must not pick the first choice of the step it just opened
			if (event.repeat()) {
				return true;
			}
			choose(this.list.getHighlighted());
			return true;
		}
		if (event.getChar() != null && event.getChar() == 0x08 && this.field.getText().isEmpty() && !this.path.isEmpty()) {
			goBack();
			return true;
		}
		return false;
	}

	/**
	 * Add a listener of {@link #RUN}, called for each command the user runs, with it, after the palette closed and the
	 * command ran. It lives as long as the palette.
	 * @param listener the listener
	 * @return this palette for chaining
	 */
	public CommandPalette onRun(final Consumer<Command> listener) {
		subscribe(RUN, listener);
		return this;
	}

	/**
	 * Anchor the palette (the top by the theme).
	 * @param placement the anchor
	 * @return this palette for chaining
	 */
	@Override
	public CommandPalette placement(final Alignment placement) {
		super.placement(placement);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Popup
	@Override
	public CommandPalette windowMargin(final float margin) {
		super.windowMargin(margin);
		return this;
	}

	@Override
	public CommandPalette windowMargin(final float vertical, final float horizontal) {
		super.windowMargin(vertical, horizontal);
		return this;
	}

	@Override
	public CommandPalette windowMargin(final float top, final float right, final float bottom, final float left) {
		super.windowMargin(top, right, bottom, left);
		return this;
	}

	@Override
	public CommandPalette size(final float width, final float height) {
		super.size(width, height);
		return this;
	}

	@Override
	public CommandPalette sizePercent(final float widthPercent, final float heightPercent) {
		super.sizePercent(widthPercent, heightPercent);
		return this;
	}

	@Override
	public CommandPalette show() {
		super.show();
		return this;
	}

	@Override
	public CommandPalette show(final Window window) {
		super.show(window);
		return this;
	}

	@Override
	public CommandPalette onClose(final Consumer<CloseResult> listener) {
		super.onClose(listener);
		return this;
	}

	@Override
	public CommandPalette cancelAction(final Runnable action) {
		super.cancelAction(action);
		return this;
	}

	@Override
	public CommandPalette closeOnOutsideClick(final boolean closeOnOutside) {
		super.closeOnOutsideClick(closeOnOutside);
		return this;
	}

	@Override
	public CommandPalette content(final Widget widget) {
		super.content(widget);
		return this;
	}

	// from AbstractBox
	@Override
	public CommandPalette borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public CommandPalette borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public CommandPalette background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public CommandPalette transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public CommandPalette border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public CommandPalette cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public CommandPalette padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public CommandPalette padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public CommandPalette padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public CommandPalette margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public CommandPalette margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public CommandPalette margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public CommandPalette onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public CommandPalette onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public CommandPalette id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public CommandPalette tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public CommandPalette tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public CommandPalette shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public CommandPalette visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public CommandPalette grow() {
		super.grow();
		return this;
	}

	@Override
	public CommandPalette grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public CommandPalette stretch() {
		super.stretch();
		return this;
	}

	@Override
	public CommandPalette stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public CommandPalette align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public CommandPalette minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public CommandPalette minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public CommandPalette minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public CommandPalette maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public CommandPalette maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public CommandPalette maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public CommandPalette width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public CommandPalette height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public CommandPalette widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public CommandPalette heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public CommandPalette clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public CommandPalette clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public CommandPalette focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public CommandPalette tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public CommandPalette style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public CommandPalette disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public CommandPalette cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
