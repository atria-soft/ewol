package org.atriasoft.ewol.widget;

import java.util.Arrays;
import java.util.function.Consumer;
import java.util.regex.Pattern;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.FMath;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.compositing.CompositingText;
import org.atriasoft.ewol.compositing.GuiShapeMode;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.EventShortCut;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.Style;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.gale.context.ClipBoard;
import org.atriasoft.gale.context.ClipboardList;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;
import org.atriasoft.gale.key.KeyType;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A field of one line of text.
 * <pre>{@code
 * TextField.create().placeholder("Your name")
 *         .onChange(text -> filter(text))        // each edit of the user
 *         .onSubmit(text -> save());             // Enter
 * name.setInvalid(true);                          // the danger frame of the theme: the text is no valid value
 * }</pre>
 * <p>{@link #password(boolean)} hides the text, {@link #maxLength(int)} limits it, {@link #regex(String)} filters what
 * is typed. The setters never emit.</p>
 *
 * <p>A password shows one dot per character (the {@code password-char} of the theme, "•" by default), never the text:
 * the caret, the selection and a click work on the dots, a double click selects the whole text (no word of a password
 * is told apart), and copy and cut do nothing (paste works). {@link #revealable(boolean)} adds an eye at the right of
 * the field: a click shows the text in clear, a second hides it again ({@link #setRevealed(boolean)} from the code);
 * its tooltip says what the click does. Copy and cut stay refused while the text shows.</p>
 * <pre>{@code
 * TextField.create().password(true).revealable(true).placeholder("Password");
 * }</pre>
 */
public class TextField extends AbstractBox {
	private static final Logger LOGGER = LoggerFactory.getLogger(TextField.class);
	/** The shortcut that selects the whole text: the field's even when the window has one (see editsTextWith). */
	private static final String SELECT_ALL_KEYS = "ctrl+a";
	/**
	 * The editing shortcuts the field keeps while it has the focus, even when the window has them (see
	 * editsTextWith): select all, the clipboard, and the undo it has not (caught, so a menu's Undo never runs).
	 */
	private static final String[] EDITING_KEYS = { SELECT_ALL_KEYS, "ctrl+c", "ctrl+x", "ctrl+v", "ctrl+z", "ctrl+y",
			"ctrl+shift+z" };
	private static final EventShortCut[] EDITING = new EventShortCut[EDITING_KEYS.length];
	static {
		for (int iii = 0; iii < EDITING_KEYS.length; iii++) {
			EDITING[iii] = EventShortCut.parseOrThrow("TextField", EDITING_KEYS[iii]);
		}
	}
	
	/// color property of the text foreground
	private int colorIdTextFg;
	/// Cursor must be display only when the widget has the focus
	private boolean displayCursor = false;
	/// Cursor position in number of Char
	private int displayCursorPos = 0;
	/// Selection position end (can be before or after cursor and == this.displayCursorPos chan no selection available
	private int displayCursorPosSelection = 0;
	/**
	 * Where the text starts, in pixels from the left of the inside (0, or less once a text longer than the field
	 * scrolled to keep the caret in sight).
	 */
	private float displayStartPosition = 0.0f;
	/** The caret keeps this far from the sides of the field while the text scrolls, in logical pixels. */
	private static final float SCROLL_MARGIN = 10.0f;
	/// text display this.text
	private final CompositingText text = new CompositingText();
	private int propertyMaxCharacter = Integer.MAX_VALUE; //!< number max of Character in the list
	private boolean propertyPassword = false; //!< Disable display of the content of the entry
	/** The style of the eye of a revealable password. */
	private static final String REVEAL_STYLE = "TextField.reveal";
	/** The dot of a password when the theme gives none ({@code password-char}). */
	private static final String DEFAULT_PASSWORD_CHAR = "•";
	/** The side of the eye when the theme gives none ({@code reveal-size}), in logical pixels. */
	private static final float DEFAULT_REVEAL_SIZE = 16.0f;
	/** Between the text and the eye when the theme gives none ({@code gap}), in logical pixels. */
	private static final float DEFAULT_REVEAL_GAP = 4.0f;
	/** A password field shows an eye that shows or hides the text. */
	private boolean revealable = false;
	/** The text of a password shows in clear (the user clicked the eye). */
	private boolean revealed = false;
	/** The eye: the part of the field while it is revealable, created the first time. */
	private Icon reveal = null;
	/** The text is no valid value: the frame takes the danger color of the theme (the {@code invalid} state). */
	private boolean invalid = false;

	/// regular expression value
	private String propertyRegex = ".*";

	/// Text to display when nothing in in the entry (decorated text...)
	private String propertyTextWhenNothing = null;
	/** The revision of the translations the placeholder was last drawn with: a language change draws it again. */
	private int placeholderRevision = -1;

	private String propertyValue = ""; //!< string that must be displayed
	/** Enter goes on to the widgets around (the default button of a dialog) once the entry has validated. */
	private boolean enterPassesOn = true;
	/** A listener of {@link #SUBMIT} kept the Enter for itself. */
	private boolean enterConsumed = false;
	private Pattern regex = null; //!< regular expression to check content
	
	//.create()
	/** The user pressed Enter in the field: its text. */
	public static final WidgetEvent<String> SUBMIT = WidgetEvent.of(TextField.class, "SUBMIT");

	/** The user changed the text (typed, cut, pasted; never a setter): the new text. */
	public static final WidgetEvent<String> CHANGE = WidgetEvent.of(TextField.class, "CHANGE");

	/**
	 * Constructor
	 * @param _newData The USting that might be set in the TextField box (no event generation!!)
	 */
	public TextField() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		//onChangePropertyShaper();

		this.regex = Pattern.compile(this.propertyRegex);
		if (this.regex == null) {
			LOGGER.error("can not parse regex for: {}", this.propertyRegex);
		}
		requestRedraw();
		// The editing shortcuts are the field's while it has the focus, even with no undo of its own: they never reach
		// the menus of the window (the Undo of an editor would undo its document while the user types in a field).
		// Ctrl+A selects the whole text; Ctrl+C, Ctrl+X and Ctrl+V go through the clipboard of the inputs
		// (TextEditing: gale's ClipBoard, the one of the system under the SDL window). The others are caught
		// (they insert no letter) but do nothing yet: there is no undo.
		shortcut(SELECT_ALL_KEYS, this::selectAll);
		shortcut("ctrl+c", this::copySelection);
		shortcut("ctrl+x", this::cutSelection);
		shortcut("ctrl+v", this::pasteClipboard);
		for (final String keys : new String[] { "ctrl+w", "ctrl+shift+a", "ctrl+z", "ctrl+y", "ctrl+shift+z" }) {
			shortcut(keys, TextField::editingShortcutNotYet);
		}
		// Colors, border and padding come from the theme ("TextField" style).
	}

	/** What an editing shortcut without its feature (an undo) does: nothing (the key is caught). */
	private static void editingShortcutNotYet() {
		// nothing yet
	}

	/** Ctrl+C: the selection (the dots of a password are no text to copy: nothing) on the clipboard. */
	private void copySelection() {
		if (this.propertyPassword || this.displayCursorPosSelection == this.displayCursorPos) {
			return;
		}
		final int start = Math.min(this.displayCursorPos, this.displayCursorPosSelection);
		final int end = Math.max(this.displayCursorPos, this.displayCursorPosSelection);
		TextEditing.copy(this.propertyValue.substring(start, end));
	}

	/** Ctrl+X: the selection on the clipboard, then deleted (a password: nothing). */
	private void cutSelection() {
		if (this.propertyPassword || this.displayCursorPosSelection == this.displayCursorPos) {
			return;
		}
		copySelection();
		replaceSelection("");
	}

	/**
	 * Ctrl+V: the text of the clipboard in place of the selection, on one line (a line end becomes a space, the other
	 * control characters are dropped). It is refused whole when the max length or the regex refuses the result.
	 */
	private void pasteClipboard() {
		final String value = TextEditing.paste();
		if (value.isEmpty()) {
			return;
		}
		replaceSelection(oneLine(value));
	}

	/** A text pasted on one line: a line end becomes a space, the other control characters are dropped. */
	private static String oneLine(final String text) {
		final String lines = TextEditing.unixLines(text);
		final StringBuilder line = new StringBuilder(lines.length());
		for (int iii = 0; iii < lines.length(); iii++) {
			final char typed = lines.charAt(iii);
			if (typed == '\n' || typed == '\t') {
				line.append(' ');
			} else if (!Character.isISOControl(typed)) {
				line.append(typed);
			}
		}
		return line.toString();
	}

	/** The user replaces the selection: an insert refused whole by the max length or the regex, CHANGE when it changed. */
	private void replaceSelection(final String insert) {
		replaceRange(Math.min(this.displayCursorPos, this.displayCursorPosSelection),
				Math.max(this.displayCursorPos, this.displayCursorPosSelection), insert);
	}

	/** The characters from start to end replaced by insert, the cursor after it (the bounds are kept inside the text). */
	private void replaceRange(final int rangeStart, final int rangeEnd, final String insert) {
		final int start = Math.max(0, Math.min(rangeStart, this.propertyValue.length()));
		final int end = Math.max(start, Math.min(rangeEnd, this.propertyValue.length()));
		final String result = this.propertyValue.substring(0, start) + insert + this.propertyValue.substring(end);
		// a deletion is never refused (as Backspace)
		if (!insert.isEmpty() && (result.length() > this.propertyMaxCharacter
				|| this.regex != null && !this.regex.matcher(result).matches())) {
			return;
		}
		final String before = this.propertyValue;
		this.propertyValue = result;
		this.displayCursorPos = start + insert.length();
		this.displayCursorPosSelection = this.displayCursorPos;
		markToUpdateTextPosition();
		requestRedraw();
		if (!result.equals(before)) {
			emit(CHANGE, this.propertyValue);
		}
	}

	@Override
	protected void measure() {
		if (this.placeholderRevision != ETranslate.getRevision()) {
			// the language changed: a placeholder with a _T{key} follows it
			this.placeholderRevision = ETranslate.getRevision();
			onChangePropertyTextWhenNothing();
		}
		final Icon eye = shownEye();
		if (eye == null) {
			measure(new Vector2f(getNaturalTextWidth(), this.text.getHeight()));
			return;
		}
		applyRevealMetrics();
		// the eye at the right of the text: its side and the gap are part of the inside
		measure(new Vector2f(getNaturalTextWidth() + px(revealGap()) + px(eye.getIconSize()), this.text.getHeight()));
	}

	/** @return the eye when it shows (a revealable password), else null */
	private Icon shownEye() {
		return this.revealable && this.propertyPassword && this.reveal != null && this.subWidget == this.reveal
				? this.reveal
				: null;
	}

	/** The gap between the text and the eye, in logical pixels (the {@code gap} of the theme). */
	private float revealGap() {
		return getStyle().number("gap", StyleState.NORMAL, DEFAULT_REVEAL_GAP);
	}

	/** The side of the eye: the {@code reveal-size} of the theme, read again after a theme switch. */
	private void applyRevealMetrics() {
		final float size = getStyle().number("reveal-size", StyleState.NORMAL, DEFAULT_REVEAL_SIZE);
		this.reveal.setIconSize(size);
	}

	/** The eye shows while the field is a revealable password: it is the part of the field then, and only then. */
	private void updateReveal() {
		final boolean shown = this.revealable && this.propertyPassword;
		if (shown) {
			if (this.reveal == null) {
				this.reveal = Icon.create("eye").secondaryTint(Color.NONE);
				this.reveal.setStyleName(REVEAL_STYLE);
			}
			updateRevealIcon();
			setPart(this.reveal);
		} else {
			clearPart();
		}
		markToUpdateTextPosition();
		requestRedraw();
		requestLayout();
	}

	/** The eye says what a click does: it shows the text (eye) or hides it again (crossed eye). */
	private void updateRevealIcon() {
		if (this.reveal == null) {
			return;
		}
		this.reveal.setIcon(this.revealed ? "eye-off" : "eye");
		this.reveal.setTooltip(this.revealed ? "_T{ewol.textfield.hide}" : "_T{ewol.textfield.show}");
	}

	/** @return whether a point of the window is on the eye, shown */
	private boolean overReveal(final Vector2f pos) {
		final Icon eye = shownEye();
		if (eye == null) {
			return false;
		}
		final Vector2f origin = eye.getOrigin();
		final Vector2f size = eye.getSize();
		return pos.x() >= origin.x() && pos.x() <= origin.x() + size.x() && pos.y() >= origin.y()
				&& pos.y() <= origin.y() + size.y();
	}

	/** The eye is the widget under the pointer over it (its tooltip shows), the field everywhere else. */
	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		if (this.propertyHide) {
			return null;
		}
		if (overReveal(pos)) {
			return this.reveal;
		}
		return this;
	}

	/** The eye sits at the right of the inside of the field, centered in its height. */
	@Override
	protected void onLayout() {
		super.onLayout();
		final Icon eye = shownEye();
		if (eye == null || this.propertyHide) {
			return;
		}
		final float side = Math.round(px(eye.getIconSize()));
		final float insideHeight = this.insidePositionStop.y() - this.insidePositionStart.y();
		final Vector2f origin = new Vector2f(this.insidePositionStop.x() - side,
				this.insidePositionStart.y() + Math.round((insideHeight - side) * 0.5f));
		placeChild(eye, origin.add(this.offset), new Vector2f(side, side));
	}

	/**
	 * The text as the field shows it: the text, or for a password one dot per character (the {@code password-char} of
	 * the theme), unless its eye shows it; a position in it is the one in the text.
	 * @return the text shown
	 */
	public String getDisplayedText() {
		if (!this.propertyPassword || this.revealed) {
			return this.propertyValue;
		}
		final String mark = getStyle().text("password-char", getStyleState(), DEFAULT_PASSWORD_CHAR);
		final char dot = mark == null || mark.isEmpty() || Character.isSurrogate(mark.charAt(0))
				? DEFAULT_PASSWORD_CHAR.charAt(0)
				: mark.charAt(0);
		final char[] dots = new char[this.propertyValue.length()];
		Arrays.fill(dots, dot);
		return new String(dots);
	}

	/** The natural width of the text of an entry, in logical pixels: about twenty characters. */
	public static final float NATURAL_TEXT_WIDTH = 150.0f;

	/**
	 * The width of the text area at the natural size of the entry, in pixels of the screen: about twenty characters,
	 * or the placeholder when it is longer. An entry that stretches or grows is wider.
	 * @return the width
	 */
	protected float getNaturalTextWidth() {
		float width = px(NATURAL_TEXT_WIDTH);
		if (this.propertyTextWhenNothing != null && !this.propertyTextWhenNothing.isEmpty()) {
			width = Math.max(width, measureText(ETranslate.get(this.propertyTextWhenNothing)));
		}
		return width;
	}

	/**
	 * The width of a text in the font of the entry.
	 * @param value the text
	 * @return its width in pixels of the screen
	 */
	protected float measureText(final String value) {
		return this.text.calculateSize(value).x();
	}

	protected void changeStatusIn(final GuiShapeMode newStatusId) {
		//		if (this.shape.changeStatusIn(newStatusId)) {
		//			if (!this.periodicConnectionHanble.isConnected()) {
		//				//LOGGER.trace("REQUEST: connection on operiodic call");
		//				this.periodicConnectionHanble = EwolObject.getObjectManager().periodicCall.connect(this,
		//						TextField::periodicCall);
		//			}
		//			requestRedraw();
		//		}
	}

	/**
	 * Copy the selected data on the specify clipboard
	 * @param clipboardID Selected clipboard
	 */
	public void copySelectionToClipBoard(final ClipboardList clipboardID) {
		// a password is never copied, not even to the selection of the middle button
		if (this.propertyPassword || this.displayCursorPosSelection == this.displayCursorPos) {
			// nothing to cut ...
			return;
		}
		int pos1 = this.displayCursorPosSelection;
		int pos2 = this.displayCursorPos;
		if (this.displayCursorPosSelection > this.displayCursorPos) {
			pos2 = this.displayCursorPosSelection;
			pos1 = this.displayCursorPos;
		}
		// Copy
		final String tmpData = this.propertyValue.substring(pos1, pos2);
		ClipBoard.set(clipboardID, tmpData);
	}
	
	public int getMaxLength() {
		return this.propertyMaxCharacter;
	}

	public String getRegex() {
		return this.propertyRegex;
	}

	public String getPlaceholder() {
		return this.propertyTextWhenNothing;
	}

	public String getText() {
		return this.propertyValue;
	}

	public boolean isPassword() {
		return this.propertyPassword;
	}

	/**
	 * @return true while the field shows that its text is no valid value ({@link #setInvalid(boolean)})
	 */
	public boolean isInvalid() {
		return this.invalid;
	}

	/**
	 * Show that the text is no valid value (or that it is again): the frame takes the danger color of the theme (the
	 * {@code invalid} state of the {@code TextField} style). The application decides when: a form checks its fields
	 * when the user submits it, and says why beside the field ({@code Label.error(...)}).
	 * @param invalid true for the invalid state
	 */
	public void setInvalid(final boolean invalid) {
		if (this.invalid == invalid) {
			return;
		}
		this.invalid = invalid;
		followSound();
		requestRedraw();
	}

	/**
	 * Fluent {@link #setInvalid(boolean)}.
	 * @param invalid true for the invalid state
	 * @return this field
	 */
	public TextField invalid(final boolean invalid) {
		setInvalid(invalid);
		return this;
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.invalid) {
			state |= StyleState.INVALID;
		}
		return state;
	}

	/**
	 * informe the system thet the text change and the start position change
	 */
	protected void markToUpdateTextPosition() {
		// the scroll follows the caret at each drawing (updateTextPosition)
		requestRedraw();
	}

	protected void onChangePropertyMaxCharacter() {
		// TODO : check number of char in the data
	}

	protected void onChangePropertyPassword() {
		requestRedraw();
	}

	protected void onChangePropertyRegex() {
		try {
			this.regex = Pattern.compile(this.propertyRegex);
		} catch (final Exception e) {
			LOGGER.error("Cannot parse regex for: {} - {}", this.propertyRegex, e.getMessage());
			this.regex = null;
		}
		requestRedraw();
	}

	protected void onChangePropertyTextWhenNothing() {
		requestRedraw();
	}

	protected void onChangePropertyValue() {
		String newData = this.propertyValue;
		if (newData.length() > this.propertyMaxCharacter) {
			newData = newData.substring(0, this.propertyMaxCharacter);
			LOGGER.debug("Limit entry set of data... {}", newData);
		}
		// set the value with the check of the RegExp ...
		setInternalValue(newData);
		if (newData.equals(this.propertyValue)) {
			this.displayCursorPos = this.propertyValue.length();
			this.displayCursorPosSelection = this.displayCursorPos;
			LOGGER.trace("Set: '{}'", newData);
		}
		requestRedraw();
	}

	@Override
	protected void onDraw() {
		super.onDraw();
		this.text.draw();
	}

	/**
	 * The text of a clipboard arrived (the middle button asked for the primary selection): inserted at the cursor, as a paste does
	 * (one line, refused whole by the max length or the regex), and the selection is not deleted (X11's middle click inserts where
	 * the pointer is). Nothing when the clipboard holds no text.
	 */
	@Override
	protected void onEventClipboard(final ClipboardList clipboardID) {
		final String tmpData = ClipBoard.get(clipboardID);
		if (tmpData == null || tmpData.isEmpty()) {
			return;
		}
		final int at = Math.max(0, Math.min(this.displayCursorPos, this.propertyValue.length()));
		replaceRange(at, at, oneLine(tmpData));
	}

	/** Whether a character typed is text to insert (shared with {@link TextArea}: {@link TextEditing#isText}). */
	private static boolean isText(final char typed, final KeySpecial special) {
		return TextEditing.isText(typed, special);
	}

	/**
	 * The keys of the text: a character that is text, Delete, Backspace, Left, Right, Home, End, Enter when a
	 * listener of {@link #SUBMIT} waits for it, and the editing shortcuts Ctrl+A, Ctrl+C, Ctrl+X, Ctrl+V, Ctrl+Z,
	 * Ctrl+Y and Ctrl+Shift+Z (see {@link Widget#editsTextWith}): the same shortcut of the window does not run while a
	 * field has the focus. The other keys held with Control, Alt or Meta stay shortcuts of the window.
	 */
	@Override
	protected boolean editsTextWith(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove) {
		if (special != null && !special.getAltGr() && (special.getCtrl() || special.getAlt() || special.getMeta())) {
			for (final EventShortCut shortcut : EDITING) {
				if (shortcut.matches(special, unicodeValue, kbMove)) {
					return true;
				}
			}
			return false;
		}
		if (kbMove != KeyKeyboard.CHARACTER) {
			return kbMove == KeyKeyboard.LEFT || kbMove == KeyKeyboard.RIGHT || kbMove == KeyKeyboard.START
					|| kbMove == KeyKeyboard.END;
		}
		if (unicodeValue == null) {
			return false;
		}
		final char typed = unicodeValue;
		if (typed == '\n' || typed == '\r') {
			return hasListener(SUBMIT);
		}
		return typed == 0x7F || typed == 0x08 || isText(typed, special);
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		LOGGER.trace("Event on TextField: {}", event);
		if (event.type() == KeyKeyboard.CHARACTER) {
			if (event.status() == KeyStatus.down) {
				final char typed = event.getChar();
				final boolean editing = typed == '\n' || typed == '\r' || typed == 0x7F || typed == 0x08;
				if (!editing && !isText(typed, event.specialKey())) {
					// A shortcut nobody took (Ctrl+Z, Ctrl+S...) or a key that types nothing here (Escape, Tab):
					// no change, the selection stays.
					return false;
				}
				if (event.getChar() == '\n' || event.getChar() == '\r') {
					if (event.repeat()) {
						// a held Enter validates once: its repeats are taken (no default button pressed either)
						return true;
					}
					// Enter validates the value as it is: a selected text is not replaced by it
					this.enterConsumed = false;
					emit(SUBMIT, this.propertyValue);
					// the dialog presses its default button after the validation, unless a listener said it
					// did the job of the Enter itself (a value corrected, a field that moved the focus...)
					return this.enterConsumed || !this.enterPassesOn;
				}
				final String before = this.propertyValue;
				// a selection is replaced by the letter typed; Delete and Backspace delete it alone
				final int cursorBefore = this.displayCursorPos;
				final int selectionBefore = this.displayCursorPosSelection;
				final boolean hadSelection = selectionBefore != cursorBefore;
				removeSelected();
				if (event.getChar() == 0x7F) {
					// SUPPR (a selection was what it deletes):
					if (!hadSelection && this.propertyValue.length() > 0
							&& this.displayCursorPos < (long) this.propertyValue.length()) {
						final StringBuilder newData = new StringBuilder(this.propertyValue);
						newData.deleteCharAt(this.displayCursorPos);
						this.propertyValue = newData.toString();
						this.displayCursorPos = Math.max(this.displayCursorPos, 0);
						this.displayCursorPosSelection = this.displayCursorPos;
					}
				} else if (event.getChar() == 0x08) {
					// DEL (a selection was what it deletes):
					if (!hadSelection && this.propertyValue.length() > 0 && this.displayCursorPos != 0) {
						final StringBuilder newData = new StringBuilder(this.propertyValue);
						newData.deleteCharAt(this.displayCursorPos - 1);
						this.propertyValue = newData.toString();
						this.displayCursorPos--;
						this.displayCursorPos = Math.max(this.displayCursorPos, 0);
						this.displayCursorPosSelection = this.displayCursorPos;
					}
				} else {
					LOGGER.debug("get data: '{}' = '{}'", event.getChar(), event.getChar());
					final StringBuilder newData = new StringBuilder(this.propertyValue);
					newData.insert(this.displayCursorPos, event.getChar());
					final String newDataGenerated = newData.toString();
					if (newDataGenerated.length() > this.propertyMaxCharacter
							|| this.regex != null && !this.regex.matcher(newDataGenerated).matches()) {
						// over the maximum length, or refused by the regex: the letter is not typed, the selection stays
						LOGGER.debug("Reject data for entry: '{}'", event.getChar());
						this.propertyValue = before;
						this.displayCursorPos = cursorBefore;
						this.displayCursorPosSelection = selectionBefore;
					} else {
						setInternalValue(newDataGenerated);
						this.displayCursorPos += 1;
						this.displayCursorPosSelection = this.displayCursorPos;
					}
				}
				// only an edit that changed the text is a change (Backspace in an empty field is none)
				if (!this.propertyValue.equals(before)) {
					emit(CHANGE, this.propertyValue);
				}
				requestRedraw();
				return true;
			}
			return false;
		}
		if (event.status() == KeyStatus.down) {
			switch (event.type()) {
				case LEFT:
					this.displayCursorPos--;
					break;
				case RIGHT:
					this.displayCursorPos++;
					break;
				case START:
					this.displayCursorPos = 0;
					break;
				case END:
					this.displayCursorPos = this.propertyValue.length();
					break;
				default:
					return false;
			}
			this.displayCursorPos = FMath.avg(0, this.displayCursorPos, this.propertyValue.length());
			this.displayCursorPosSelection = this.displayCursorPos;
			requestRedraw();
			return true;
		}
		return false;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final Vector2f absolutePosition = event.pos();
		final Vector2f relPos = relativePosition(absolutePosition);
		LOGGER.trace("Event on Input: {} relPos = {}", event, relPos);
		if (event.inputId() == 0) {
			if (!isFocused()) {
				if (KeyStatus.leave == event.status()) {
					changeStatusIn(GuiShapeMode.NORMAL);
				} else {
					LOGGER.trace("Detect Over: {} -> {}", this.overPositionStart, this.overPositionStop);
					if (isInside(relPos)) {
						changeStatusIn(GuiShapeMode.OVER);
					} else {
						changeStatusIn(GuiShapeMode.NORMAL);
					}
				}
			}
		}
		if (!isInside(relPos)) {
			LOGGER.trace("Reject {}", relPos);
			return false;
		}
		if (event.inputId() == 1 && overReveal(absolutePosition)) {
			// the eye: a click shows or hides the text; the caret and the selection stay where they are
			if (KeyStatus.pressSingle == event.status()) {
				setRevealed(!this.revealed);
			}
			return true;
		}
		if (event.inputId() == 1) {
			if (KeyStatus.pressSingle == event.status()) {
				requestFocus(FocusCause.POINTER);
				//nothing to do ...
				return true;
			}
			if (KeyStatus.pressDouble == event.status()) {
				requestFocus(FocusCause.POINTER);
				if (this.propertyPassword) {
					// a password has no words to tell apart (that would show where its spaces are): the whole text
					this.displayCursorPosSelection = 0;
					this.displayCursorPos = this.propertyValue.length();
				} else {
					// select the word (the letters of any language, the digits, '_'), as a text area does
					final int at = Math.max(0, Math.min(this.displayCursorPos, this.propertyValue.length()));
					this.displayCursorPosSelection = TextEditing.wordStart(this.propertyValue, at);
					this.displayCursorPos = TextEditing.wordEnd(this.propertyValue, at);
				}
				// Copy to clipboard Middle ...
				copySelectionToClipBoard(ClipboardList.CLIPBOARD_SELECTION);
				requestRedraw();
			} else if (KeyStatus.pressTriple == event.status()) {
				requestFocus(FocusCause.POINTER);
				this.displayCursorPosSelection = 0;
				this.displayCursorPos = this.propertyValue.length();
			} else if (KeyStatus.down == event.status()) {
				requestFocus(FocusCause.POINTER);
				updateCursorPosition(absolutePosition);
				requestRedraw();
			} else if (KeyStatus.move == event.status()) {
				requestFocus(FocusCause.POINTER);
				updateCursorPosition(absolutePosition, true);
				requestRedraw();
			} else if (KeyStatus.up == event.status()) {
				requestFocus(FocusCause.POINTER);
				updateCursorPosition(absolutePosition, true);
				// Copy to clipboard Middle ...
				copySelectionToClipBoard(ClipboardList.CLIPBOARD_SELECTION);
				requestRedraw();
			}
		} else if (KeyType.mouse == event.type() && event.inputId() == 2) {
			if (event.status() == KeyStatus.down || event.status() == KeyStatus.move
					|| event.status() == KeyStatus.up) {
				requestFocus(FocusCause.POINTER);
				// updatethe cursor position :
				updateCursorPosition(absolutePosition);
			}
			// Paste current selection only when up button
			if (event.status() == KeyStatus.up) {
				requestFocus(FocusCause.POINTER);
				// middle button => past data...
				ClipBoard.request(ClipboardList.CLIPBOARD_SELECTION);
			}
		}
		return false;
	}

	@Override
	protected void onGetFocus() {
		this.displayCursor = true;
		changeStatusIn(GuiShapeMode.SELECT);
		showKeyboard();
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		this.displayCursor = false;
		changeStatusIn(GuiShapeMode.NORMAL);
		hideKeyboard();
		requestRedraw();
	}
	
	@Override
	protected void onRegenerateDisplay() {
		// the eye of a revealable password (the part) first: it may need a redraw when the field does not
		if (this.subWidget != null) {
			this.subWidget.systemRegenerateDisplay();
		}
		if (!consumeRedraw()) {
			return;
		}
		regenerateDisplay();
	}
	
	@Override
	protected void regenerateDisplay() {
		super.regenerateDisplay();
		// calculate the vertical offset to center the text:
		final float offsetCenter = FMath.max(0.0f,
				(FMath.abs(this.insidePositionStop.y() - this.insidePositionStart.y()) - this.text.getHeight()) * 0.5f);
		
		this.text.clear();
		final Style style = getStyle();
		final int state = getStyleState();
		final Color textColor = getInheritedTextColor();
		this.text.setDefaultColorFg(textColor);
		this.text.setColor(textColor);
		this.text.setCursorColor(style.color("cursor-color", state, textColor));
		this.text.setSelectionColor(style.color("selection-color", state, Color.OLIVE));
		this.text.setSelectionTextColor(style.color("selection-text-color", state, textColor));
		// the text runs in the inside of the frame, the eye of a revealable password apart: a longer text scrolls to keep
		// the caret in sight and is cut at the sides
		updateTextPosition();
		final float textLeft = this.insidePositionStart.x();
		this.text.setClipping(new Vector2f(textLeft, this.overPositionStart.y()),
				new Vector2f(textLeft + textAreaWidth(), this.overPositionStop.y()));
		this.text.setPos(this.insidePositionStart.add(this.displayStartPosition, offsetCenter));
		if (this.displayCursorPosSelection != this.displayCursorPos) {
			this.text.setCursorSelection(this.displayCursorPos, this.displayCursorPosSelection);
		} else if (this.displayCursor) {
			// the cursor shows where the typing goes: only in the entry that has the focus
			this.text.setCursorPos(this.displayCursorPos);
		}
		// a password: one dot per character (never its text), so the caret and the selection fall on the dots
		final String valueToDisplay = getDisplayedText();
		if (!valueToDisplay.isEmpty()) {
			this.text.print(valueToDisplay);
		} else if (this.propertyTextWhenNothing != null) {
			this.text.setDefaultColorFg(style.color("placeholder-color", state, textColor));
			this.text.printDecorated(ETranslate.get(this.propertyTextWhenNothing));
		}
		this.text.setClippingMode(false);
		this.text.flush();
	}

	/**
	 * Select a part of the text: what is typed next replaces it (a save dialog selects the name
	 * without its extension).
	 * @param start the first character selected
	 * @param end   the character after the last one selected, where the cursor goes
	 */
	public void select(final int start, final int end) {
		final int length = this.propertyValue.length();
		this.displayCursorPosSelection = Math.max(0, Math.min(start, length));
		this.displayCursorPos = Math.max(0, Math.min(end, length));
		requestRedraw();
	}

	/** @return the selected text, empty for none (and for a password: its dots are no text) */
	public String selectedText() {
		if (this.propertyPassword || this.displayCursorPosSelection == this.displayCursorPos) {
			return "";
		}
		final int start = Math.min(this.displayCursorPos, this.displayCursorPosSelection);
		final int end = Math.max(this.displayCursorPos, this.displayCursorPosSelection);
		return this.propertyValue.substring(start, end);
	}

	/** @return true while part of the text is selected (a field with a cursor only has no selection) */
	public boolean hasSelection() {
		return this.displayCursorPosSelection != this.displayCursorPos;
	}

	/**
	 * Select the whole text.
	 */
	public void selectAll() {
		select(0, this.propertyValue.length());
	}

	/**
	 * remove the selected area
	 * @note This request a regeneration of the display
	 */
	public void removeSelected() {
		if (this.displayCursorPosSelection == this.displayCursorPos) {
			// nothing to cut ...
			return;
		}
		int pos1 = this.displayCursorPosSelection;
		int pos2 = this.displayCursorPos;
		if (this.displayCursorPosSelection > this.displayCursorPos) {
			pos2 = this.displayCursorPosSelection;
			pos1 = this.displayCursorPos;
		}
		// remove data ...
		this.displayCursorPos = pos1;
		this.displayCursorPosSelection = pos1;
		final StringBuilder tmp = new StringBuilder(this.propertyValue);
		if (pos1 < pos2) {
			tmp.delete(pos1, pos2);
		} else if (pos1 > pos2) {
			tmp.delete(pos2, pos2);
		}
		this.propertyValue = tmp.toString();
		requestRedraw();
	}

	/**
	 * internal check the value with RegExp checking
	 * @param newData The new string to display
	 */
	protected void setInternalValue(final String newData) {
		final String previous = this.propertyValue;
		// check the RegExp :
		if (newData.length() > 0) {
			/*
			if (this.regex.parse(_newData, 0, _newData.size()) == false) {
				LOGGER.info("The input data does not match with the regExp '" + _newData + "' Regex='" + propertyRegex + "'" );
				return;
			}
			if (this.regex.start() != 0) {
				LOGGER.info("The input data does not match with the regExp '" + _newData + "' Regex='" + propertyRegex + "' (start position error)" );
				return;
			}
			if (this.regex.stop() != _newData.size()) {
				LOGGER.info("The input data does not match with the regExp '" + _newData + "' Regex='" + propertyRegex + "' (stop position error)" );
				return;
			}
			*/
		}
		this.propertyValue = newData;
		requestRedraw();
	}

	public void setMaxLength(final int propertyMaxCharacter) {
		if (this.propertyMaxCharacter == propertyMaxCharacter) {
			return;
		}
		this.propertyMaxCharacter = propertyMaxCharacter;
		onChangePropertyMaxCharacter();
	}

	/**
	 * Hide the text: one dot per character (the {@code password-char} of the theme), copy and cut refused, a double
	 * click selects the whole text. The eye of {@link #setRevealable(boolean)} shows only on a password. A field that
	 * stops being a password is no longer revealed: made a password again, it starts hidden.
	 * @param propertyPassword true for a password
	 */
	public void setPassword(final boolean propertyPassword) {
		if (this.propertyPassword == propertyPassword) {
			return;
		}
		this.propertyPassword = propertyPassword;
		if (!propertyPassword) {
			this.revealed = false;
		}
		onChangePropertyPassword();
		updateReveal();
	}

	/**
	 * @return whether a password shows an eye that shows or hides its text
	 */
	public boolean isRevealable() {
		return this.revealable;
	}

	/**
	 * Show an eye at the right of a password: a click on it shows the text in clear, a second hides it again; its
	 * tooltip says what a click does (translated: {@code ewol.textfield.show}, {@code ewol.textfield.hide}). The eye
	 * shows only while the field is a password ({@link #setPassword(boolean)}); it is no tab stop. Its side is the
	 * {@code reveal-size} of the {@code TextField} style, its color the {@code text-color} of {@code TextField.reveal}.
	 * @param revealable true for the eye
	 */
	public void setRevealable(final boolean revealable) {
		if (this.revealable == revealable) {
			return;
		}
		this.revealable = revealable;
		if (!revealable) {
			this.revealed = false;
		}
		updateReveal();
	}

	/**
	 * @return whether a password shows its text in clear (the user clicked the eye, or {@link #setRevealed(boolean)})
	 */
	public boolean isRevealed() {
		return this.revealed;
	}

	/**
	 * Show the text of a password in clear, or hide it again: what a click on the eye does. Copy and cut stay refused
	 * while it shows. No event.
	 * @param revealed true to show the text
	 */
	public void setRevealed(final boolean revealed) {
		if (this.revealed == revealed) {
			return;
		}
		this.revealed = revealed;
		updateRevealIcon();
		markToUpdateTextPosition();
		requestRedraw();
	}

	public void setRegex(final String propertyRegex) {
		if (this.propertyRegex.equals(propertyRegex)) {
			return;
		}
		this.propertyRegex = propertyRegex;
		onChangePropertyRegex();
	}

	public void setPlaceholder(final String propertyTextWhenNothing) {
		if (propertyTextWhenNothing == null) {
			if (this.propertyTextWhenNothing == null) {
				return;
			}
		} else if (propertyTextWhenNothing.equals(this.propertyTextWhenNothing)) {
			return;
		}
		this.propertyTextWhenNothing = propertyTextWhenNothing;
		onChangePropertyTextWhenNothing();
		// a longer placeholder widens the natural size
		requestLayout();
	}

	public void setText(final String propertyValue) {
		final String newValue = propertyValue != null ? propertyValue : "";
		if (this.propertyValue.equals(newValue)) {
			return;
		}
		this.propertyValue = newValue;
		this.displayCursorPos = this.propertyValue.length();
		this.displayCursorPosSelection = this.displayCursorPos;
		requestRedraw();
	}

	/**
	 * change the cursor position with the current position requested on the display
	 * @param pos Absolute position of the event
	 * @note The display is automatically requested when change appear.
	 */
	protected void updateCursorPosition(final Vector2f pos) {
		updateCursorPosition(pos, false);
	}

	protected void updateCursorPosition(final Vector2f pos, final boolean selection/*=false*/) {
		// the point in the text as drawn: from the left of the inside (the frame as last drawn), then the scroll
		final float insideLeft = this.overPositionStart.x() + getBorderInsideAggregation().left();
		final float textX = relativePosition(pos).x() - insideLeft - this.displayStartPosition;
		// try to find the new cursor position (in the text as shown: the dots of a password):
		final String shown = getDisplayedText();
		int newCursorPosition = -1;
		for (int iii = 0; iii < shown.length(); iii++) {
			final float tmpWidth = this.text.calculateSize(shown.substring(0, iii)).x();
			if (tmpWidth >= textX) {
				newCursorPosition = iii;
				break;
			}
		}
		if (newCursorPosition == -1) {
			newCursorPosition = shown.length();
		}
		if (!selection) {
			this.displayCursorPos = newCursorPosition;
			this.displayCursorPosSelection = this.displayCursorPos;
			requestRedraw();
		} else {
			if (this.displayCursorPos == this.displayCursorPosSelection) {
				this.displayCursorPosSelection = this.displayCursorPos;
			}
			this.displayCursorPos = newCursorPosition;
			requestRedraw();
		}
		markToUpdateTextPosition();
	}

	/**
	 * The width the text has in the field: the inside of the frame, without the eye of a revealable password and the
	 * gap before it.
	 * @return the width, in pixels
	 */
	private float textAreaWidth() {
		final Icon eye = shownEye();
		final float eyeWidth = eye == null ? 0.0f : px(revealGap()) + Math.round(px(eye.getIconSize()));
		return Math.max(0.0f, this.insidePositionStop.x() - this.insidePositionStart.x() - eyeWidth);
	}

	/**
	 * Scroll the text so that the caret stays in sight: a text that fits starts at the left of the field; a longer one
	 * moves only when the caret comes near a side ({@link #SCROLL_MARGIN}), and never leaves room after its end.
	 * {@code displayStartPosition} is in pixels.
	 */
	protected void updateTextPosition() {
		final float width = textAreaWidth();
		final String shown = getDisplayedText();
		final float totalWidth = this.text.calculateSize(shown).x();
		if (totalWidth <= width) {
			this.displayStartPosition = 0.0f;
			return;
		}
		final int cursor = Math.max(0, Math.min(this.displayCursorPos, shown.length()));
		final float cursorPixel = this.text.calculateSize(shown.substring(0, cursor)).x();
		final float margin = Math.min(px(SCROLL_MARGIN), width / 3.0f);
		final float onScreen = cursorPixel + this.displayStartPosition;
		float start = this.displayStartPosition;
		if (onScreen < margin) {
			start = margin - cursorPixel;
		} else if (onScreen > width - margin) {
			start = width - margin - cursorPixel;
		}
		// never right of the start, never further than the end of the text (and the room of the caret)
		this.displayStartPosition = Math.max(width - margin - totalWidth, Math.min(0.0f, start));
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a new TextField.
	 * @return a new TextField
	 */
	public static TextField create() {
		return new TextField();
	}

	/**
	 * Fluent method to set text value.
	 * @param value the text value
	 * @return this entry for chaining
	 */
	public TextField text(final String value) {
		setText(value);
		return this;
	}

	/**
	 * Fluent method to set placeholder text.
	 * @param text the placeholder text ({@code _T{key}} is translated, and follows the language)
	 * @return this entry for chaining
	 */
	public TextField placeholder(final String text) {
		setPlaceholder(text);
		return this;
	}

	/**
	 * Fluent method to enable password mode.
	 * @param password true for password mode
	 * @return this entry for chaining
	 */
	public TextField password(final boolean password) {
		setPassword(password);
		return this;
	}

	/**
	 * Fluent {@link #setRevealable(boolean)}: an eye that shows or hides the text of a password.
	 * @param revealable true for the eye
	 * @return this entry for chaining
	 */
	public TextField revealable(final boolean revealable) {
		setRevealable(revealable);
		return this;
	}

	/**
	 * Fluent {@link #setRevealed(boolean)}.
	 * @param revealed true to show the text of a password in clear
	 * @return this entry for chaining
	 */
	public TextField revealed(final boolean revealed) {
		setRevealed(revealed);
		return this;
	}

	/**
	 * Fluent method to set max characters.
	 * @param max the maximum number of characters
	 * @return this entry for chaining
	 */
	public TextField maxLength(final int max) {
		setMaxLength(max);
		return this;
	}

	/**
	 * Fluent method to set regex validation.
	 * @param regex the regex pattern
	 * @return this entry for chaining
	 */
	public TextField regex(final String regex) {
		setRegex(regex);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each change the user makes, with the new text. It lives as long as
	 * the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public TextField onChange(final Consumer<String> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	/**
	 * Called by a {@link #SUBMIT} listener: it used the Enter (it has done what the Enter is for, or
	 * the value had to be corrected and the user must see it first), so it does not go on to the dialog's
	 * default button. Only meaningful while the signal is emitted.
	 */
	public void consumeEnter() {
		this.enterConsumed = true;
	}

	/**
	 * @return true when Enter goes on to the widgets around the entry (default) after it validated
	 */
	public boolean isSubmitPassesToDialog() {
		return this.enterPassesOn;
	}

	/**
	 * Whether Enter goes on to the widgets around (the default button of a dialog) after the entry
	 * validated its value. On by default; off keeps Enter for the entry alone.
	 * @param passesOn true to let Enter go on
	 */
	public void setSubmitPassesToDialog(final boolean passesOn) {
		this.enterPassesOn = passesOn;
	}

	/**
	 * Fluent form of {@link #setSubmitPassesToDialog(boolean)}.
	 * @param passesOn true to let Enter go on
	 * @return this entry for chaining
	 */
	public TextField submitPassesToDialog(final boolean passesOn) {
		setSubmitPassesToDialog(passesOn);
		return this;
	}

	/**
	 * Add a listener of {@link #SUBMIT}, called for each Enter, with the text. It lives as long as the widget, with
	 * nothing to keep; {@code subscribe(SUBMIT, listener)} returns a subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public TextField onSubmit(final Consumer<String> listener) {
		subscribe(SUBMIT, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public TextField borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public TextField borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public TextField background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public TextField transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public TextField border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public TextField cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public TextField padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public TextField padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public TextField padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public TextField margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public TextField margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public TextField margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public TextField onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public TextField onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public TextField id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public TextField tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public TextField tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public TextField shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public TextField visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public TextField grow() {
		super.grow();
		return this;
	}

	@Override
	public TextField grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public TextField stretch() {
		super.stretch();
		return this;
	}

	@Override
	public TextField stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public TextField align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public TextField minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public TextField minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public TextField minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public TextField maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public TextField maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public TextField maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public TextField width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public TextField height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public TextField widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public TextField heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public TextField clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public TextField clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public TextField focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public TextField tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public TextField style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public TextField disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public TextField cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
