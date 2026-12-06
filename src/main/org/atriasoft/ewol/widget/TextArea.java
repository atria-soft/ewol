package org.atriasoft.ewol.widget;

import java.util.function.Consumer;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A field of several lines of text: notes, a description, a message.
 * <pre>{@code
 * TextArea.create().placeholder("Your message").rows(6)
 *         .onChange(text -> save(text));         // each edit of the user
 * }</pre>
 * <p>The lines wrap at the words (a word longer than the line is cut); {@link #wrap(boolean) wrap(false)} keeps each
 * line whole and scrolls sideways. The text scrolls with the wheel and its scrollbar, and follows the cursor.</p>
 * <p>The keys: Enter breaks the line, Tab moves the focus (it types nothing; with {@link #insertsTabs(boolean)} it
 * types a tab, and Shift+Tab, or Escape then Tab, leave), Ctrl+Enter emits {@link #SUBMIT} when a
 * listener waits for it; the arrows, Home and End (of the line on the screen; with Ctrl, of the text), Page Up and Page
 * Down, Shift to select, Ctrl+arrow by word, Ctrl+Backspace and Ctrl+Delete delete a word; Ctrl+A, Ctrl+C, Ctrl+X,
 * Ctrl+V. A double click selects a word, a triple click the paragraph. There is no undo (no input of ewol has one yet:
 * Ctrl+Z is caught and does nothing). Escape does not clear the text.</p>
 * <p>{@link #readOnly(boolean)} keeps the cursor, the selection and the copy, and refuses any edit;
 * {@link #maxLength(int)} limits the length. The setters never emit.</p>
 */
public final class TextArea extends AbstractBox {
	/** The style of the text area and of its scrolled inside (its scrollbar). */
	static final String STYLE = "TextArea";
	/** The lines of the natural height when {@link #rows(int)} gives none. */
	public static final int DEFAULT_ROWS = 4;
	/** The natural width of the text, in logical pixels: about forty characters. */
	public static final float NATURAL_TEXT_WIDTH = 300.0f;
	/** The spaces a tab pasted becomes (the font draws no tab). */
	private static final String TAB_SPACES = "    ";

	/** The user changed the text (typed, cut, pasted, deleted; never a setter): the new text. */
	public static final WidgetEvent<String> CHANGE = WidgetEvent.of(TextArea.class, "CHANGE");
	/** The user pressed Ctrl+Enter (Enter alone breaks the line): the text. */
	public static final WidgetEvent<String> SUBMIT = WidgetEvent.of(TextArea.class, "SUBMIT");

	/** The editing shortcuts, the text area's while it has the focus (see editsTextWith). */
	private static final String[] EDITING_KEYS = { "ctrl+a", "ctrl+c", "ctrl+x", "ctrl+v", "ctrl+z", "ctrl+y",
			"ctrl+shift+z" };
	private static final EventShortCut[] EDITING = new EventShortCut[EDITING_KEYS.length];
	static {
		for (int iii = 0; iii < EDITING_KEYS.length; iii++) {
			EDITING[iii] = EventShortCut.parseOrThrow("TextArea", EDITING_KEYS[iii]);
		}
	}

	private final TextAreaView view;
	private final TextAreaText model;
	/** Where the typing goes. */
	private int caret = 0;
	/** The other end of the selection: the cursor when nothing is selected. */
	private int anchor = 0;
	/** The cursor at the end of a wrapped line rather than at the start of the line below (the same position). */
	private boolean upstream = false;
	/** The distance from the start of the line Up and Down keep, negative for none. */
	private float goalX = -1.0f;
	/** The left button is down in the text: a drag selects. */
	private boolean dragging = false;
	private String placeholder = "";
	private boolean readOnly = false;
	private boolean invalid = false;
	private int maxLength = Integer.MAX_VALUE;
	private int rows = DEFAULT_ROWS;
	private boolean wrap = true;
	/** Tab inserts a tab in the text (see setInsertsTabs). */
	private boolean insertsTabs = false;
	/**
	 * The key pressed before the one handled now was Escape: a Tab now leaves the area, as it would without
	 * insertsTabs. Set as each key arrives (keyArrives), before the window uses it: Escape may close a popover and be
	 * taken there.
	 */
	private boolean tabLeaves = false;
	/** The last key pressed was Escape (keyArrives). */
	private boolean escapeLast = false;
	private int translationRevision = -1;

	/** A text area, empty, of {@link #DEFAULT_ROWS} lines, that wraps. */
	public TextArea() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		this.view = new TextAreaView(this);
		this.model = new TextAreaText(this.view::charWidth);
		setPart(this.view);
		// The editing shortcuts are the area's while it has the focus: they never reach the menus of the window (the
		// Undo of an editor would undo its document while the user types here). No undo: Ctrl+Z and Ctrl+Y are caught
		// and do nothing, as in a TextField.
		shortcut("ctrl+a", this::selectAll);
		shortcut("ctrl+c", this::copy);
		shortcut("ctrl+x", this::cut);
		shortcut("ctrl+v", this::paste);
		for (final String keys : new String[] { "ctrl+z", "ctrl+y", "ctrl+shift+z" }) {
			shortcut(keys, TextArea::noUndoYet);
		}
	}

	/** What Ctrl+Z and Ctrl+Y do until the inputs have an undo: nothing (the key is caught). */
	private static void noUndoYet() {
		// nothing yet
	}

	/** @return the lines of the text (the view and the tests) */
	TextAreaText model() {
		return this.model;
	}

	/** @return the scrolled inside (the tests) */
	TextAreaView view() {
		return this.view;
	}

	/** @return true when the cursor shows at the end of a wrapped line rather than at the start of the next one */
	boolean caretUpstream() {
		return this.upstream;
	}

	/** @return the line on the screen the cursor is on (the tests) */
	int caretLine() {
		return this.model.lineOf(this.caret, this.upstream);
	}

	// ========================================================================
	// Properties
	// ========================================================================

	/** @return the text, its lines ended by {@code \n} */
	public String getText() {
		return this.model.getText();
	}

	/**
	 * Replace the text (no {@link #CHANGE}): the cursor goes to its start, the view to its top. The line ends
	 * {@code \r\n} and {@code \r} become {@code \n}; {@link #maxLength(int)} does not cut it.
	 * @param text the text, null for none
	 */
	public void setText(final String text) {
		final String value = TextEditing.unixLines(text);
		if (value.equals(this.model.getText())) {
			return;
		}
		this.model.setText(value);
		this.caret = 0;
		this.anchor = 0;
		this.upstream = false;
		this.goalX = -1.0f;
		this.view.resetScrollOrigin();
		this.view.requestRedraw();
		requestRedraw();
	}

	/** @return the text shown, in the placeholder color, while the area is empty */
	public String getPlaceholder() {
		return this.placeholder;
	}

	/**
	 * The text shown while the area is empty (it wraps too): a hint of what to write. A {@code _T{key}} is
	 * translated.
	 * @param placeholder the text, null for none
	 */
	public void setPlaceholder(final String placeholder) {
		final String value = placeholder == null ? "" : placeholder;
		if (value.equals(this.placeholder)) {
			return;
		}
		this.placeholder = value;
		this.view.requestRedraw();
	}

	/** @return true when the user cannot change the text */
	public boolean isReadOnly() {
		return this.readOnly;
	}

	/**
	 * Whether the user can change the text: read only, the cursor moves, the text is selected and copied, nothing is
	 * typed, cut, pasted or deleted. The area stays a tab stop (unlike a disabled one).
	 * @param readOnly true to refuse the edits
	 */
	public void setReadOnly(final boolean readOnly) {
		this.readOnly = readOnly;
	}

	/** @return true while the area shows that its text is no valid value */
	public boolean isInvalid() {
		return this.invalid;
	}

	/**
	 * Show that the text is no valid value (or that it is again): the frame takes the danger color of the theme (the
	 * {@code invalid} state), as a {@link TextField}.
	 * @param invalid true for the invalid state
	 */
	public void setInvalid(final boolean invalid) {
		if (this.invalid == invalid) {
			return;
		}
		this.invalid = invalid;
		followSound();
		requestRedraw();
		this.view.requestRedraw();
	}

	/** @return the most characters the user can type ({@link Integer#MAX_VALUE} for no limit) */
	public int getMaxLength() {
		return this.maxLength;
	}

	/**
	 * The most characters the user can type, the line ends counted: a key past it types nothing, a paste is cut. A
	 * longer text given by {@link #setText(String)} is kept.
	 * @param maxLength the limit, {@link Integer#MAX_VALUE} for none
	 */
	public void setMaxLength(final int maxLength) {
		this.maxLength = Math.max(0, maxLength);
	}

	/** @return the lines of the natural height */
	public int getRows() {
		return this.rows;
	}

	/**
	 * The natural height, in lines of the font of the theme ({@value #DEFAULT_ROWS} by default). A layout that gives
	 * more room makes it taller ({@code grow()}, {@code stretch()}).
	 * @param rows the lines, 1 at least
	 */
	public void setRows(final int rows) {
		final int value = Math.max(1, rows);
		if (value == this.rows) {
			return;
		}
		this.rows = value;
		requestLayout();
	}

	/** @return true when the lines wrap at the width of the area */
	public boolean isWrap() {
		return this.wrap;
	}

	/**
	 * Whether the lines wrap at the width of the area (the default), at the words; without, each line is whole and
	 * the text scrolls sideways (a horizontal scrollbar, Shift and the wheel).
	 * @param wrap false to keep the lines whole
	 */
	public void setWrap(final boolean wrap) {
		if (wrap == this.wrap) {
			return;
		}
		this.wrap = wrap;
		this.view.resetScrollOrigin();
		followGeometry();
		requestLayout();
		this.view.requestRedraw();
	}

	/** @return true when Tab inserts a tab in the text */
	public boolean isInsertsTabs() {
		return this.insertsTabs;
	}

	/**
	 * Whether Tab inserts a tab ({@code \t}) in the text, in place of the selection, for an area that holds code or
	 * columns; a tab pasted is then kept too. Off by default: Tab goes to the next widget and a tab pasted becomes four
	 * spaces. A tab is drawn up to the next tab stop, every four spaces. With the option on, the keyboard still leaves
	 * the area: Shift+Tab goes to the widget before, and Escape then Tab to the widget after (Escape alone changes
	 * nothing in the area, and a dialog still closes on it).
	 * @param insertsTabs true for Tab to insert a tab
	 */
	public void setInsertsTabs(final boolean insertsTabs) {
		this.insertsTabs = insertsTabs;
		forgetEscape();
	}

	// ========================================================================
	// Cursor and selection
	// ========================================================================

	/** @return the position of the cursor in the text, 0 to its length */
	public int getCaretPosition() {
		return this.caret;
	}

	/** @return the first character selected (the cursor when nothing is) */
	public int getSelectionStart() {
		return Math.min(this.caret, this.anchor);
	}

	/** @return the position after the last character selected (the cursor when nothing is) */
	public int getSelectionEnd() {
		return Math.max(this.caret, this.anchor);
	}

	/** @return the text selected, empty when nothing is */
	public String getSelectedText() {
		return this.model.substring(getSelectionStart(), getSelectionEnd());
	}

	/**
	 * Select a part of the text (or place the cursor, {@code start == end}), and scroll it into view.
	 * @param start the end of the selection that stays
	 * @param end the end where the cursor goes
	 */
	public void select(final int start, final int end) {
		final int length = this.model.length();
		this.anchor = Math.max(0, Math.min(start, length));
		// Up and Down go from the new cursor, not from a column kept before
		this.goalX = -1.0f;
		moveCaret(end, true, false);
	}

	/** Select the whole text. */
	public void selectAll() {
		select(0, this.model.length());
	}

	/**
	 * Move the cursor.
	 * @param pos where
	 * @param extend keep the other end of the selection where it is (Shift), else the selection goes
	 * @param atLineEnd at the end of a wrapped line rather than at the start of the next one
	 */
	private void moveCaret(final int pos, final boolean extend, final boolean atLineEnd) {
		this.caret = Math.max(0, Math.min(pos, this.model.length()));
		if (!extend) {
			this.anchor = this.caret;
		}
		this.upstream = atLineEnd;
		this.view.revealCaret = true;
		this.view.requestRedraw();
	}

	// ========================================================================
	// Editing
	// ========================================================================

	/**
	 * A text to insert as the area holds it: {@code \n} line ends, a tab kept when Tab inserts tabs, else made spaces,
	 * the other control characters dropped.
	 */
	private String clean(final String text) {
		final String lines = TextEditing.unixLines(text);
		final StringBuilder out = new StringBuilder(lines.length());
		for (int iii = 0; iii < lines.length(); iii++) {
			final char value = lines.charAt(iii);
			if (value == '\t') {
				out.append(this.insertsTabs ? "\t" : TAB_SPACES);
			} else if (value == '\n' || !Character.isISOControl(value)) {
				out.append(value);
			}
		}
		return out.toString();
	}

	/**
	 * The user replaces a part of the text: the max length cuts what is inserted, the cursor goes after it, the
	 * change is emitted when the text changed.
	 * @return true when the text changed
	 */
	private boolean replace(final int start, final int end, final String insert) {
		if (this.readOnly) {
			return false;
		}
		String value = clean(insert);
		final long room = (long) this.maxLength - (this.model.length() - (end - start));
		if (room < value.length()) {
			int cut = (int) Math.max(0L, room);
			if (cut > 0 && Character.isHighSurrogate(value.charAt(cut - 1))) {
				cut--;
			}
			value = value.substring(0, cut);
		}
		if (start == end && value.isEmpty()) {
			return false;
		}
		// the same text over itself (a paste of "abc" over "abc"): the cursor moves, nothing changed, nothing emitted
		final boolean same = value.contentEquals(this.model.subSequence(start, end));
		if (!same) {
			this.model.replace(start, end, value);
		}
		this.goalX = -1.0f;
		moveCaret(start + value.length(), false, false);
		if (same) {
			return false;
		}
		if (hasListener(CHANGE)) {
			emit(CHANGE, this.model.getText());
		}
		return true;
	}

	private void insert(final String value) {
		replace(getSelectionStart(), getSelectionEnd(), value);
	}

	private void deleteBackward(final boolean word) {
		if (getSelectionStart() != getSelectionEnd()) {
			replace(getSelectionStart(), getSelectionEnd(), "");
			return;
		}
		final int from = word ? TextEditing.previousWord(this.model, this.caret)
				: TextEditing.previousChar(this.model, this.caret);
		replace(from, this.caret, "");
	}

	private void deleteForward(final boolean word) {
		if (getSelectionStart() != getSelectionEnd()) {
			replace(getSelectionStart(), getSelectionEnd(), "");
			return;
		}
		final int to = word ? TextEditing.nextWord(this.model, this.caret) : TextEditing.nextChar(this.model, this.caret);
		replace(this.caret, to, "");
	}

	/** Ctrl+C: the selection on the clipboard. */
	private void copy() {
		if (getSelectionStart() != getSelectionEnd()) {
			TextEditing.copy(getSelectedText());
		}
	}

	/** Ctrl+X: the selection on the clipboard, then deleted (read only: copied only). */
	private void cut() {
		copy();
		if (getSelectionStart() != getSelectionEnd()) {
			replace(getSelectionStart(), getSelectionEnd(), "");
		}
	}

	/** Ctrl+V: the text of the clipboard in place of the selection, its lines kept. */
	private void paste() {
		final String value = TextEditing.paste();
		if (!value.isEmpty()) {
			insert(value);
		}
	}

	// ========================================================================
	// Keys
	// ========================================================================

	private static boolean isNavigation(final KeyKeyboard key) {
		return switch (key) {
			case LEFT, RIGHT, UP, DOWN, START, END, PAGE_UP, PAGE_DOWN -> true;
			default -> false;
		};
	}

	/**
	 * The keys of the text: the characters, Enter, Backspace and Delete (not while read only), the arrows, Home, End,
	 * Page Up and Page Down (with Shift, with Ctrl), the editing shortcuts (Ctrl+A, C, X, V, Z, Y), and Ctrl+Enter
	 * when a listener of {@link #SUBMIT} waits for it: the shortcuts of the window with these keys do not run while
	 * the area has the focus. Tab is the area's only with {@link #insertsTabs(boolean)} (not Shift+Tab, not the Tab
	 * after Escape); Escape is never the area's.
	 */
	@Override
	protected boolean editsTextWith(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove) {
		if (special != null && !special.getAltGr() && (special.getAlt() || special.getMeta())) {
			return false;
		}
		if (kbMove != KeyKeyboard.CHARACTER) {
			return isNavigation(kbMove);
		}
		if (unicodeValue == null) {
			return false;
		}
		final char typed = unicodeValue;
		if (TextEditing.withControl(special)) {
			if (typed == '\n' || typed == '\r') {
				return hasListener(SUBMIT);
			}
			if (typed == 0x08 || typed == 0x7F) {
				return !this.readOnly;
			}
			for (final EventShortCut shortcut : EDITING) {
				if (shortcut.matches(special, unicodeValue, kbMove)) {
					return true;
				}
			}
			return false;
		}
		if (typed == '\n' || typed == '\r' || typed == 0x08 || typed == 0x7F) {
			return !this.readOnly;
		}
		if (typed == '\t') {
			return insertsTabHere(special);
		}
		return !this.readOnly && TextEditing.isText(typed, special);
	}

	/** Whether Tab, with these keys held, inserts a tab now: the option on, no Shift, not just after Escape. */
	private boolean insertsTabHere(final KeySpecial special) {
		return this.insertsTabs && !this.readOnly && !this.tabLeaves && (special == null || !special.getShift());
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		final boolean control = TextEditing.withControl(special);
		final boolean shift = special != null && special.getShift();
		// a Tab just after Escape leaves the area (keyArrives)
		final boolean tabInserts = !control && insertsTabHere(special);
		if (event.type() == KeyKeyboard.CHARACTER) {
			final char typed = event.getChar();
			if (typed == '\t' && tabInserts) {
				insert("\t");
				return true;
			}
			if (typed == '\n' || typed == '\r') {
				if (control) {
					// Ctrl+Enter sends the text; without a listener the key goes on (a dialog)
					if (!hasListener(SUBMIT)) {
						return false;
					}
					if (event.repeat()) {
						// a held Ctrl+Enter sends once
						return true;
					}
					emit(SUBMIT, this.model.getText());
					return true;
				}
				if (this.readOnly) {
					return false;
				}
				insert("\n");
				return true;
			}
			if (typed == 0x08 || typed == 0x7F) {
				if (this.readOnly) {
					return false;
				}
				if (typed == 0x08) {
					deleteBackward(control);
				} else {
					deleteForward(control);
				}
				return true;
			}
			if (this.readOnly || !TextEditing.isText(typed, special)) {
				// a shortcut nobody took, Tab, Escape: no change
				return false;
			}
			insert(String.valueOf(typed));
			return true;
		}
		return navigate(event.type(), control, shift);
	}

	private boolean navigate(final KeyKeyboard key, final boolean control, final boolean shift) {
		final boolean selected = getSelectionStart() != getSelectionEnd();
		switch (key) {
			case LEFT -> {
				this.goalX = -1.0f;
				if (!shift && selected && !control) {
					moveCaret(getSelectionStart(), false, false);
				} else {
					moveCaret(control ? TextEditing.previousWord(this.model, this.caret)
							: TextEditing.previousChar(this.model, this.caret), shift, false);
				}
			}
			case RIGHT -> {
				this.goalX = -1.0f;
				if (!shift && selected && !control) {
					moveCaret(getSelectionEnd(), false, false);
				} else {
					moveCaret(control ? TextEditing.nextWord(this.model, this.caret)
							: TextEditing.nextChar(this.model, this.caret), shift, false);
				}
			}
			case UP -> moveLines(-1, shift);
			case DOWN -> moveLines(1, shift);
			case PAGE_UP -> {
				final int lines = this.view.visibleLines();
				this.view.scrollLines(-lines);
				moveLines(-lines, shift);
			}
			case PAGE_DOWN -> {
				final int lines = this.view.visibleLines();
				this.view.scrollLines(lines);
				moveLines(lines, shift);
			}
			case START -> {
				this.goalX = -1.0f;
				moveCaret(control ? 0 : this.model.lineStart(caretLine()), shift, false);
			}
			case END -> {
				this.goalX = -1.0f;
				if (control) {
					moveCaret(this.model.length(), shift, false);
				} else {
					final int line = caretLine();
					final int end = this.model.lineEnd(line);
					if (!this.model.isWrapped(line)) {
						moveCaret(end, shift, false);
					} else if (end > this.model.lineStart(line) && Character.isWhitespace(this.model.charAt(end - 1))) {
						// before the space the line wrapped at: the cursor stays on the line
						moveCaret(end - 1, shift, false);
					} else {
						// a word cut by the wrap: the end of the line is the start of the next one
						moveCaret(end, shift, true);
					}
				}
			}
			default -> {
				return false;
			}
		}
		return true;
	}

	/**
	 * Up, Down, Page Up, Page Down: the cursor goes to the line on the screen above or below, at the distance from the
	 * start of the line it had before the first of these keys (the goal column, kept through the short lines).
	 */
	private void moveLines(final int lines, final boolean shift) {
		final int line = caretLine();
		if (this.goalX < 0.0f) {
			this.goalX = this.model.xOf(line, this.caret);
		}
		final int target = line + lines;
		final float goal = this.goalX;
		if (target < 0) {
			moveCaret(0, shift, false);
		} else if (target >= this.model.lineCount()) {
			moveCaret(this.model.length(), shift, false);
		} else {
			final int pos = this.model.offsetAt(target, goal);
			moveCaret(pos, shift, pos == this.model.lineEnd(target) && this.model.isWrapped(target));
		}
		this.goalX = goal;
	}

	// ========================================================================
	// Pointer
	// ========================================================================

	/**
	 * A click or a drag in the view (the scrollbar and the wheel took theirs): the cursor goes under the pointer; a
	 * drag selects, and past the top or the bottom it scrolls; a double click selects a word, a triple click the
	 * paragraph.
	 * @param event the event
	 * @param relative its position in the view (y up)
	 * @return true when used
	 */
	boolean onViewInput(final EventInput event, final Vector2f relative) {
		if (event.inputId() != 1) {
			return false;
		}
		final KeyStatus status = event.status();
		if (status == KeyStatus.down) {
			requestFocus(FocusCause.POINTER);
			final boolean shift = event.specialKey() != null && event.specialKey().getShift();
			this.goalX = -1.0f;
			placeCaretAt(relative, shift);
			this.dragging = true;
			return true;
		}
		if (status == KeyStatus.move) {
			if (!this.dragging) {
				return false;
			}
			placeCaretAt(relative, true);
			return true;
		}
		if (status == KeyStatus.up || status == KeyStatus.upAfter) {
			this.dragging = false;
			return true;
		}
		if (status == KeyStatus.pressDouble) {
			final int start = TextEditing.wordStart(this.model, this.caret);
			final int end = TextEditing.wordEnd(this.model, this.caret);
			if (start < end) {
				select(start, end);
			}
			return true;
		}
		if (status == KeyStatus.pressTriple) {
			select(this.model.paragraphStart(this.caret), this.model.paragraphEnd(this.caret));
			return true;
		}
		return status == KeyStatus.pressSingle;
	}

	private void placeCaretAt(final Vector2f relative, final boolean extend) {
		final int line = this.view.lineAtY(relative.y());
		if (line < 0) {
			moveCaret(0, extend, false);
		} else if (line >= this.model.lineCount()) {
			moveCaret(this.model.length(), extend, false);
		} else {
			final int pos = this.model.offsetAt(line, relative.x() - this.view.textLeft() + this.view.scrollX());
			moveCaret(pos, extend, pos == this.model.lineEnd(line) && this.model.isWrapped(line));
		}
	}

	/** The frame of the area (its border, around the view) takes the clicks too: they go to the view. */
	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		final Widget inside = super.getWidgetAtPos(pos);
		if (inside != null || this.propertyHide) {
			return inside;
		}
		return isInside(relativePosition(pos)) ? this.view : null;
	}

	// ========================================================================
	// Focus, state, layout
	// ========================================================================

	/**
	 * Escape arms the way out: the key after it, if it is Tab, leaves the area; any other key disarms it. Followed for
	 * every key as it arrives, whoever takes it (the window takes Escape to close a popover).
	 */
	@Override
	void keyArrives(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return;
		}
		this.tabLeaves = this.escapeLast;
		this.escapeLast = this.insertsTabs && event.type() == KeyKeyboard.CHARACTER && event.getChar() == (char) 0x1B;
	}

	/** Forget an Escape pressed before: a focus change, a click, the option changed. */
	void forgetEscape() {
		this.tabLeaves = false;
		this.escapeLast = false;
	}

	@Override
	protected void onGetFocus() {
		forgetEscape();
		showKeyboard();
		requestRedraw();
		this.view.requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		forgetEscape();
		this.dragging = false;
		hideKeyboard();
		requestRedraw();
		this.view.requestRedraw();
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.invalid) {
			state |= StyleState.INVALID;
		}
		return state;
	}

	/** The font and the width of the view: a new font measures again, a new width wraps again. */
	void followGeometry() {
		if (this.view.followFont()) {
			this.model.invalidateWrap();
		}
		if (!this.wrap) {
			this.model.setWrapWidth(0.0f);
		} else if (this.view.size.x() > 0.0f) {
			this.model.setWrapWidth(this.view.wrapWidth());
		}
	}

	@Override
	protected void measure() {
		// the language changed: the placeholder follows it
		if (this.translationRevision != ETranslate.getRevision()) {
			this.translationRevision = ETranslate.getRevision();
			this.view.requestRedraw();
		}
		if (this.view.followFont()) {
			this.model.invalidateWrap();
		}
		measure(new Vector2f(px(NATURAL_TEXT_WIDTH), this.rows * this.view.lineHeight() + this.view.bottomExtra()));
	}

	/**
	 * The view lies inside the border, over the padding (the box puts its part inside the padding): its scrollbar
	 * touches the border, and the text is clipped at the frame, the padding kept as its margin.
	 */
	@Override
	protected void onLayout() {
		requestRedraw();
		if (this.propertyHide) {
			return;
		}
		final Insets padding = getPaddingPx();
		final Insets around = getMarginPx().add(getBorderWidthPx());
		final Vector2f frameSize = Vector2f.max(Vector2f.ZERO, this.size.less(around.toVector2f()));
		final Vector2f frameStart = this.origin.add(around.getOrigin()).clipInteger();
		this.insidePositionStart = frameStart.add(padding.getOrigin());
		this.insidePositionStop = this.insidePositionStart
				.add(Vector2f.max(Vector2f.ZERO, frameSize.less(padding.toVector2f())));
		this.view.layoutInSlot(frameStart.add(this.offset), frameSize, true, true, getChildAlign());
	}

	// ========================================================================
	// Factories and fluent API
	// ========================================================================

	/**
	 * Create an empty text area.
	 * @return a new text area
	 */
	public static TextArea create() {
		return new TextArea();
	}

	/**
	 * Fluent {@link #setText(String)}.
	 * @param text the text
	 * @return this text area
	 */
	public TextArea text(final String text) {
		setText(text);
		return this;
	}

	/**
	 * Fluent {@link #setPlaceholder(String)}.
	 * @param placeholder the hint shown while the area is empty
	 * @return this text area
	 */
	public TextArea placeholder(final String placeholder) {
		setPlaceholder(placeholder);
		return this;
	}

	/**
	 * Fluent {@link #setReadOnly(boolean)}.
	 * @param readOnly true to refuse the edits
	 * @return this text area
	 */
	public TextArea readOnly(final boolean readOnly) {
		setReadOnly(readOnly);
		return this;
	}

	/**
	 * Fluent {@link #setInvalid(boolean)}.
	 * @param invalid true for the invalid state
	 * @return this text area
	 */
	public TextArea invalid(final boolean invalid) {
		setInvalid(invalid);
		return this;
	}

	/**
	 * Fluent {@link #setMaxLength(int)}.
	 * @param maxLength the most characters the user can type
	 * @return this text area
	 */
	public TextArea maxLength(final int maxLength) {
		setMaxLength(maxLength);
		return this;
	}

	/**
	 * Fluent {@link #setRows(int)}.
	 * @param rows the lines of the natural height
	 * @return this text area
	 */
	public TextArea rows(final int rows) {
		setRows(rows);
		return this;
	}

	/**
	 * Fluent {@link #setWrap(boolean)}.
	 * @param wrap false to keep the lines whole (scrolled sideways)
	 * @return this text area
	 */
	public TextArea wrap(final boolean wrap) {
		setWrap(wrap);
		return this;
	}

	/**
	 * Fluent {@link #setInsertsTabs(boolean)}.
	 * @param insertsTabs true for Tab to insert a tab
	 * @return this text area
	 */
	public TextArea insertsTabs(final boolean insertsTabs) {
		setInsertsTabs(insertsTabs);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each change the user makes, with the new text (never for a
	 * setter). It lives as long as the widget; {@code subscribe(CHANGE, listener)} returns a subscription that
	 * removes it.
	 * @param listener the listener (not null)
	 * @return this text area
	 */
	public TextArea onChange(final Consumer<String> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #SUBMIT}, called for each Ctrl+Enter with the text (Enter alone breaks the line). With
	 * no listener, Ctrl+Enter goes on to the widgets around (the default button of a dialog).
	 * @param listener the listener (not null)
	 * @return this text area
	 */
	public TextArea onSubmit(final Consumer<String> listener) {
		subscribe(SUBMIT, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public TextArea borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public TextArea borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public TextArea background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public TextArea transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public TextArea border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public TextArea cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public TextArea padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public TextArea padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public TextArea padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public TextArea margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public TextArea margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public TextArea margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public TextArea onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public TextArea onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public TextArea id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public TextArea tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public TextArea tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public TextArea shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public TextArea visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public TextArea grow() {
		super.grow();
		return this;
	}

	@Override
	public TextArea grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public TextArea stretch() {
		super.stretch();
		return this;
	}

	@Override
	public TextArea stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public TextArea align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public TextArea minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public TextArea minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public TextArea minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public TextArea maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public TextArea maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public TextArea maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public TextArea width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public TextArea height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public TextArea widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public TextArea heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public TextArea clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public TextArea clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public TextArea focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public TextArea tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public TextArea style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public TextArea disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public TextArea cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
