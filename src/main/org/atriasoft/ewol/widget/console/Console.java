/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.console;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Consumer;
import java.util.function.Function;

import org.atriasoft.etk.Color;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.Ewol;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.internal.AppClipboard;
import org.atriasoft.ewol.widget.Alignment;
import org.atriasoft.ewol.widget.Box;
import org.atriasoft.ewol.widget.Column;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Row;
import org.atriasoft.ewol.widget.TextField;
import org.atriasoft.ewol.widget.Widget;
import org.atriasoft.ewol.widget.Window;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A console: a log of lines in levels ({@link ConsoleLevel}), and under it a line to type commands.
 * <p>
 * The log is bounded (1000 lines by default), sticks to its bottom unless the user scrolled up, and takes lines from any
 * thread ({@link #log}, {@link #info}...): they are queued (the queue is bounded too: a flood drops the oldest lines and
 * one line says how many) and taken on the UI thread. Those are the only methods a thread other than the UI thread may
 * call; every other method is for the UI thread, as for every widget. The user types a line and presses
 * Enter: it is echoed, then run as a command registered with {@link #command}, or given to {@link #onInput}. Up and Down
 * browse the history, Tab completes, Ctrl+L clears, Ctrl+C copies the selected lines.
 * <p>
 * {@link #dropDown(Window)} makes it a drop-down console that slides from the top of the window on a key.
 * Everything that shows (colours, font, prompt, height of the drop-down) comes from the theme (style {@code Console}).
 */
public final class Console extends Box {
	private static final String STYLE_NAME = "Console";
	private static final String DEFAULT_TOGGLE_KEYS = "`";
	private static final String SECOND_TOGGLE_KEYS = "²";
	private static final int HISTORY_MAX = 100;

	static final int DEFAULT_MAX_LINES = 1000;

	/** The user typed a line and pressed Enter: the line. */
	public static final WidgetEvent<String> INPUT = WidgetEvent.of(Console.class, "INPUT");

	private final ConsoleLog log = new ConsoleLog(this);
	private final Label prompt = Label.create("> ");
	private final TextField input = TextField.create();
	private final Map<String, ConsoleCommand> commands = new TreeMap<>();
	private final List<String> history = new ArrayList<>();
	private final ConcurrentLinkedQueue<ConsoleLine> queue = new ConcurrentLinkedQueue<>();
	private final AtomicBoolean drainScheduled = new AtomicBoolean(false);
	private final AtomicInteger queued = new AtomicInteger(0);
	private final AtomicLong dropped = new AtomicLong(0L);
	private final List<EventShortCut> toggleKeys = new ArrayList<>();
	private int historyIndex = 0;
	private String draft = "";
	private Consumer<ConsoleCall> fallback = null;
	private ConsoleDropDown dropDown = null;
	private Window dropDownWindow = null;
	private final List<String> dropDownKeys = new ArrayList<>();

	/** Create an empty console, with the commands {@code help} and {@code clear}. */
	public Console() {
		setStyleName(STYLE_NAME);
		this.prompt.setStyleName("ConsolePrompt");
		this.input.setStyleName("ConsoleInput");
		this.input.onSubmit(text -> {
			submit(text);
			this.input.requestFocus();
		});
		this.input.onFocus(() -> this.log.clearSelection());
		// the shortcut of the field (Ctrl+C is its own and caught first) is replaced: the selection of the field wins,
		// the selected lines of the log are copied otherwise
		this.input.shortcut("ctrl+c", () -> {
			final String own = this.input.selectedText();
			if (!own.isEmpty()) {
				AppClipboard.copy(own);
			} else if (this.log.hasSelection()) {
				AppClipboard.copy(this.log.selectedText());
			}
		});
		this.log.grow();
		this.input.grow();
		setContent(Column.of(this.log, Row.of(this.prompt, this.input).align(Alignment.CENTER)).stretch());
		command("help", "ewol.console.help.help", call -> help(call));
		command("clear", "ewol.console.help.clear", call -> clear());
	}

	/**
	 * Create an empty console, with the commands {@code help} and {@code clear}.
	 * @return a new Console
	 */
	public static Console create() {
		return new Console();
	}

	// ========================================================================
	// The log
	// ========================================================================

	/**
	 * Add a line to the log. It may be called from any thread: the line is queued and taken on the UI thread, once a
	 * frame. A text of several lines makes several lines.
	 * @param level the level, which gives the colour
	 * @param text the text
	 * @return this console for chaining
	 */
	public Console log(final ConsoleLevel level, final String text) {
		final String safe = text == null ? "" : text;
		for (final String part : safe.split("\\R", -1)) {
			this.queue.add(new ConsoleLine(level, part));
			if (this.queued.incrementAndGet() > queueCap() && this.queue.poll() != null) {
				// the queue is bounded like the log: the oldest line goes, and is counted
				this.queued.decrementAndGet();
				this.dropped.incrementAndGet();
			}
		}
		scheduleDrain();
		return this;
	}

	/** The most lines the queue holds: one less than the log, so that the line saying how many were dropped fits. */
	private int queueCap() {
		return Math.max(1, this.log.maxLines() - 1);
	}

	private void scheduleDrain() {
		if (this.drainScheduled.compareAndSet(false, true)) {
			Ewol.runLater(() -> {
				this.drainScheduled.set(false);
				drain();
				if (this.queued.get() > 0) {
					scheduleDrain();
				}
			});
		}
	}

	/** @return the lines queued and not taken yet (the tests) */
	int pending() {
		return this.queued.get();
	}

	/**
	 * Add a {@link ConsoleLevel#DEBUG} line (any thread).
	 * @param text the text
	 * @return this console for chaining
	 */
	public Console debug(final String text) {
		return log(ConsoleLevel.DEBUG, text);
	}

	/**
	 * Add a {@link ConsoleLevel#INFO} line (any thread).
	 * @param text the text
	 * @return this console for chaining
	 */
	public Console info(final String text) {
		return log(ConsoleLevel.INFO, text);
	}

	/**
	 * Add a {@link ConsoleLevel#WARN} line (any thread).
	 * @param text the text
	 * @return this console for chaining
	 */
	public Console warn(final String text) {
		return log(ConsoleLevel.WARN, text);
	}

	/**
	 * Add a {@link ConsoleLevel#ERROR} line (any thread).
	 * @param text the text
	 * @return this console for chaining
	 */
	public Console error(final String text) {
		return log(ConsoleLevel.ERROR, text);
	}

	/**
	 * Take the queued lines into the log, on the UI thread only: at most what was queued when it started (a thread that
	 * logs in a loop never holds the frame), then one line says how many were dropped, and the log is trimmed once.
	 */
	private void drain() {
		final long lost = this.dropped.getAndSet(0L);
		int budget = Math.min(this.queued.get(), this.log.maxLines());
		if (lost > 0L) {
			this.log.append(ConsoleLevel.WARN, ETranslate.trn("ewol.console.dropped", (int) Math.min(Integer.MAX_VALUE, lost)));
		}
		while (budget > 0) {
			final ConsoleLine line = this.queue.poll();
			if (line == null) {
				break;
			}
			this.queued.decrementAndGet();
			this.log.append(line.level(), line.text());
			budget--;
		}
		this.log.endBatch();
	}

	/**
	 * The lines of the log, the oldest first (the lines queued by other threads are taken first). Like every method but
	 * the {@code log} family, it is for the UI thread.
	 * @return a copy
	 */
	public List<ConsoleLine> lines() {
		drain();
		return new ArrayList<>(this.log.lines());
	}

	/** Empty the log. */
	public void clear() {
		drain();
		this.log.clear();
	}

	/**
	 * Bound the log: the oldest lines go when there are more.
	 * @param max the most lines kept (at least 1; 1000 by default)
	 * @return this console for chaining
	 */
	public Console maxLines(final int max) {
		this.log.setMaxLines(max);
		return this;
	}

	/** @return the most lines the log keeps */
	public int getMaxLines() {
		return this.log.maxLines();
	}

	/** @return true while the log follows its bottom (the user did not scroll up) */
	public boolean isSticking() {
		drain();
		return this.log.isSticking();
	}

	/** Scroll to the bottom and follow it again. */
	public void scrollToBottom() {
		this.log.scrollToBottom();
	}

	/** @return the lines that came since the user scrolled up */
	public int unreadLines() {
		drain();
		return this.log.unread();
	}

	/**
	 * Whether a line longer than the width wraps (the default: the continuation rows are indented) or is clipped.
	 * @param wrap true to wrap, false to clip
	 * @return this console
	 */
	public Console wrap(final boolean wrap) {
		this.log.setWrap(wrap);
		return this;
	}

	/** @return the log widget (the tests) */
	ConsoleLog log() {
		return this.log;
	}

	/** Select every line of the log. */
	public void selectAll() {
		drain();
		this.log.selectAll();
	}

	/** @return the text of the selected lines (empty for none) */
	public String selectedText() {
		return this.log.selectedText();
	}

	/** The prompt of the theme, as the echo of an input line shows it. */
	String promptText() {
		final String text = getStyle().text("prompt", getStyleState(), "> ");
		// the theme parser trims a value: the prompt is always followed by one space
		return text.endsWith(" ") ? text : text + " ";
	}

	@Override
	protected void onRegenerateDisplay() {
		drain();
		final String text = promptText();
		if (!text.equals(this.prompt.getText())) {
			this.prompt.text(text);
		}
		super.onRegenerateDisplay();
	}

	// ========================================================================
	// Commands
	// ========================================================================

	/**
	 * Register a command. A handler gets the call: the words, and the console to answer in.
	 * @param name the name, one word
	 * @param help what it does: a text, or the key of a translated text
	 * @param handler what it does
	 * @return this console for chaining
	 */
	public Console command(final String name, final String help, final Consumer<ConsoleCall> handler) {
		return command(name, help, handler, null);
	}

	/**
	 * Register a command that completes its arguments.
	 * @param name the name, one word
	 * @param help what it does: a text, or the key of a translated text
	 * @param handler what it does
	 * @param completer the words typed so far (the name first, the word being typed last, maybe empty) to the candidates
	 *            for that last word; null for none
	 * @return this console for chaining
	 */
	public Console command(final String name, final String help, final Consumer<ConsoleCall> handler,
			final Function<List<String>, List<String>> completer) {
		this.commands.put(name, new ConsoleCommand(name, help, handler, completer));
		return this;
	}

	/** @return the commands, by name */
	public List<ConsoleCommand> commands() {
		return new ArrayList<>(this.commands.values());
	}

	private void help(final ConsoleCall call) {
		if (call.args().isEmpty()) {
			call.print(ETranslate.tr("ewol.console.commands"));
			for (final ConsoleCommand command : this.commands.values()) {
				call.print("  " + command.name() + " - " + command.help());
			}
			return;
		}
		final String name = call.arg(0);
		final ConsoleCommand command = this.commands.get(name);
		if (command == null) {
			call.error(ETranslate.tr("ewol.console.unknown", name));
			return;
		}
		call.print(command.name() + " - " + command.help());
	}

	// ========================================================================
	// Input
	// ========================================================================

	/**
	 * Add a listener of {@link #INPUT}, called with every line the user enters (after the echo, and after the command ran
	 * when it is one). A listener only observes: it never changes what the console does with the line (use
	 * {@link #fallback} to take the lines that are no command).
	 * @param listener the listener
	 * @return this console for chaining
	 */
	public Console onInput(final Consumer<String> listener) {
		subscribe(INPUT, listener);
		return this;
	}

	/**
	 * Set what runs for a line whose first word is no command. Without it, such a line prints an error ("Unknown command").
	 * The call has the words and answers in the console like a command ({@link ConsoleCall#name()} is the first word).
	 * @param handler what takes the line, null to print the error again
	 * @return this console for chaining
	 */
	public Console fallback(final Consumer<ConsoleCall> handler) {
		this.fallback = handler;
		return this;
	}

	/**
	 * Run a line as if the user had typed it: echo, history, command. It does not move the keyboard focus (the user's Enter
	 * gives the focus back to the input line).
	 * @param line the line
	 */
	public void submit(final String line) {
		final String text = line == null ? "" : line.trim();
		if (text.isEmpty()) {
			this.input.setText("");
			return;
		}
		drain();
		this.log.add(ConsoleLevel.INPUT, text);
		this.log.scrollToBottom();
		if (this.history.isEmpty() || !this.history.get(this.history.size() - 1).equals(text)) {
			this.history.add(text);
			while (this.history.size() > HISTORY_MAX) {
				this.history.remove(0);
			}
		}
		this.historyIndex = this.history.size();
		this.draft = "";
		this.input.setText("");
		final ConsoleCall.Parsed parsed = ConsoleCall.parse(text);
		final List<String> words = new ArrayList<>(parsed.words());
		if (parsed.trailingSpace() && !words.isEmpty()) {
			// the empty word being typed, not an explicit ""
			words.remove(words.size() - 1);
		}
		if (!words.isEmpty()) {
			final ConsoleCommand command = this.commands.get(words.get(0));
			final Consumer<ConsoleCall> handler = command != null ? command.handler() : this.fallback;
			if (handler != null) {
				try {
					handler.accept(new ConsoleCall(this, text, words));
				} catch (final Throwable ex) {
					final String reason = ex.getMessage() == null ? ex.getClass().getSimpleName() : ex.getMessage();
					error(ETranslate.tr("ewol.console.failed", words.get(0), reason));
				}
			} else {
				error(ETranslate.tr("ewol.console.unknown", words.get(0)));
			}
		}
		emit(INPUT, text);
	}

	/**
	 * The lines entered, the oldest first (at most 100, never twice in a row).
	 * @return a copy
	 */
	public List<String> history() {
		return new ArrayList<>(this.history);
	}

	/**
	 * Set the history (to restore it from a file).
	 * @param lines the lines, the oldest first
	 * @return this console for chaining
	 */
	public Console setHistory(final List<String> lines) {
		this.history.clear();
		for (final String line : lines) {
			if (!line.isBlank() && (this.history.isEmpty() || !this.history.get(this.history.size() - 1).equals(line))) {
				this.history.add(line);
			}
		}
		while (this.history.size() > HISTORY_MAX) {
			this.history.remove(0);
		}
		this.historyIndex = this.history.size();
		this.draft = "";
		return this;
	}

	/** @return the text of the input line */
	public String getInput() {
		return this.input.getText();
	}

	/**
	 * Set the text of the input line.
	 * @param text the text
	 * @return this console for chaining
	 */
	public Console input(final String text) {
		this.input.setText(text);
		return this;
	}

	/** Give the keyboard focus to the input line. */
	public void focusInput() {
		this.input.requestFocus();
	}

	private void browse(final int step) {
		if (this.history.isEmpty()) {
			return;
		}
		if (this.historyIndex >= this.history.size()) {
			if (step > 0) {
				return;
			}
			this.draft = this.input.getText();
			this.historyIndex = this.history.size();
		}
		final int next = Math.max(0, Math.min(this.history.size(), this.historyIndex + step));
		this.historyIndex = next;
		this.input.setText(next >= this.history.size() ? this.draft : this.history.get(next));
	}

	// ========================================================================
	// Completion
	// ========================================================================

	/** @return true when there was something to complete (a non-empty line with a candidate): the key is used */
	private boolean complete() {
		final String text = this.input.getText();
		if (text.isEmpty()) {
			return false;
		}
		final ConsoleCall.Parsed parsed = ConsoleCall.parse(text, true);
		final List<String> words = parsed.words();
		final String word = words.isEmpty() ? "" : words.get(words.size() - 1);
		List<String> candidates = new ArrayList<>();
		if (words.size() <= 1) {
			candidates.addAll(this.commands.keySet());
		} else {
			final ConsoleCommand command = this.commands.get(words.get(0));
			if (command != null) {
				candidates = new ArrayList<>(command.complete(words));
			}
		}
		final String lower = word.toLowerCase(Locale.ROOT);
		final List<String> matches = new ArrayList<>();
		for (final String candidate : candidates) {
			if (candidate.toLowerCase(Locale.ROOT).startsWith(lower)) {
				matches.add(candidate);
			}
		}
		if (matches.isEmpty()) {
			return false;
		}
		Collections.sort(matches);
		final String head = text.substring(0, parsed.lastStart());
		if (matches.size() == 1) {
			this.input.setText(head + quoted(matches.get(0)) + " ");
			return true;
		}
		String prefix = matches.get(0);
		for (final String match : matches) {
			int length = 0;
			while (length < prefix.length() && length < match.length()
					&& Character.toLowerCase(prefix.charAt(length)) == Character.toLowerCase(match.charAt(length))) {
				length++;
			}
			prefix = prefix.substring(0, length);
		}
		if (prefix.length() > word.length()) {
			this.input.setText(head + quoted(prefix));
			return true;
		}
		info(String.join("  ", matches));
		return true;
	}

	private static String quoted(final String word) {
		for (int iii = 0; iii < word.length(); iii++) {
			if (Character.isWhitespace(word.charAt(iii))) {
				return "\"" + word + "\"";
			}
		}
		return word;
	}

	// ========================================================================
	// Keys
	// ========================================================================

	@Override
	protected boolean editsTextWith(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove) {
		return kbMove == KeyKeyboard.UP || kbMove == KeyKeyboard.DOWN || (unicodeValue != null && unicodeValue == '\t');
	}

	/**
	 * The keys of the console. A key reaches the focused input line through its parents, the outermost first: the console
	 * sees Tab, Up, Down, Page up, Page down, Ctrl+L, Ctrl+C and the key of the drop-down before the line does.
	 */
	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		if (this.dropDown != null && this.dropDown.isShowing()) {
			for (final EventShortCut key : this.toggleKeys) {
				if (key.matches(event.specialKey(), event.getChar(), event.type())) {
					this.dropDown.toggle();
					return true;
				}
			}
		}
		switch (event.type()) {
			case UP:
				browse(-1);
				return true;
			case DOWN:
				browse(1);
				return true;
			case PAGE_UP:
				this.log.scrollPages(-1);
				return true;
			case PAGE_DOWN:
				this.log.scrollPages(1);
				return true;
			case CHARACTER:
				break;
			default:
				return false;
		}
		final Character typed = event.getChar();
		if (typed == null) {
			return false;
		}
		if (typed == '\t') {
			// Shift+Tab, and Tab with nothing to complete, are the focus's
			return !event.specialKey().getShift() && complete();
		}
		if (event.specialKey().getCtrl()) {
			final char key = Character.toLowerCase(typed);
			if (key == 'l' || typed == 0x0C) {
				clear();
				return true;
			}
			return false;
		}
		// typing in the input line: the selection of the log is no more what the user works with
		if (this.log.hasSelection()) {
			this.log.clearSelection();
		}
		return false;
	}

	// ========================================================================
	// The drop-down
	// ========================================================================

	/**
	 * Make the console a drop-down: it slides from the top of the window on the key under Escape, a third of the
	 * height (theme). The key never types into the line. The console must not be in a tree already; called again, it
	 * replaces the binding.
	 * <p>
	 * The key under Escape is found by the character it types: {@code `} (US, UK) and {@code ²} (French). The key events
	 * of gale carry no scancode (the physical key), so another layout (German {@code ^}, Spanish {@code º}...) gives the
	 * keys it wants with {@link #dropDown(Window, String...)}.
	 * @param window the window
	 * @return this console for chaining
	 * @throws IllegalStateException when the console is a child of a widget already
	 */
	public Console dropDown(final Window window) {
		return dropDown(window, DEFAULT_TOGGLE_KEYS, SECOND_TOGGLE_KEYS);
	}

	/**
	 * Make the console a drop-down opened by given keys.
	 * @param window the window
	 * @param keys the keys that toggle it, such as {@code "f1"}
	 * @return this console for chaining
	 */
	public Console dropDown(final Window window, final String... keys) {
		final List<EventShortCut> parsed = new ArrayList<>();
		for (final String key : keys) {
			parsed.add(EventShortCut.parseOrThrow("Console.dropDown(\"" + key + "\")", key));
		}
		if (this.dropDown == null) {
			if (getParentWidget() != null) {
				throw new IllegalStateException("Console.dropDown: the console is in a tree already; "
						+ "a drop-down console is not a child of anything else");
			}
			this.dropDown = new ConsoleDropDown(this);
		} else {
			// called again: the new binding replaces the old one
			removeDropDown();
		}
		this.toggleKeys.addAll(parsed);
		final ConsoleDropDown target = this.dropDown;
		this.dropDownWindow = window;
		for (final String key : keys) {
			this.dropDownKeys.add(key);
			window.shortcut(key, () -> target.toggle(window));
		}
		return this;
	}

	/**
	 * Take the keys of the drop-down back from the window (and close it at once when it shows). Call
	 * {@link #dropDown(Window)} again to bind the console to a window.
	 */
	public void removeDropDown() {
		if (this.dropDown == null) {
			return;
		}
		this.dropDown.closeNow();
		if (this.dropDownWindow != null) {
			for (final String key : this.dropDownKeys) {
				this.dropDownWindow.removeShortcut(key);
			}
		}
		this.dropDownKeys.clear();
		this.toggleKeys.clear();
		this.dropDownWindow = null;
	}

	/** @return how much of the drop-down shows, 0 to 1 (the tests) */
	float dropDownShown() {
		return this.dropDown == null ? 0.0f : this.dropDown.shown();
	}

	/** @return true while the drop-down slides out (the tests) */
	boolean isDropDownClosing() {
		return this.dropDown != null && this.dropDown.isClosing();
	}

	/** @return true while the drop-down shows */
	public boolean isDropDownOpen() {
		return this.dropDown != null && this.dropDown.isShowing();
	}

	/**
	 * Open the drop-down when closed, close it when open.
	 * @param window the window
	 */
	public void toggleDropDown(final Window window) {
		if (this.dropDown != null) {
			this.dropDown.toggle(window);
		}
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Box
	@Override
	public Console content(final Widget widget) {
		super.content(widget);
		return this;
	}

	// from AbstractBox
	@Override
	public Console borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public Console borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public Console background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public Console transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public Console border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public Console cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public Console padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public Console padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public Console padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public Console margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public Console margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public Console margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public Console onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public Console onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public Console id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public Console tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public Console tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public Console shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public Console visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public Console grow() {
		super.grow();
		return this;
	}

	@Override
	public Console grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public Console stretch() {
		super.stretch();
		return this;
	}

	@Override
	public Console stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public Console align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public Console minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public Console minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public Console minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public Console maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public Console maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public Console maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public Console width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public Console height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public Console widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public Console heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public Console clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public Console clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public Console focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public Console tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public Console style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public Console disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public Console cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
