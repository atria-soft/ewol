package org.atriasoft.ewol.widget;

import java.util.Arrays;
import java.util.function.Consumer;

import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A code of a few characters typed in one box each (a PIN, a code received by mail or by SMS). Typing a character
 * fills the box and moves to the next one, Backspace goes back, the arrows move, and a paste (Ctrl+V) fills all the
 * boxes.
 * <pre>{@code
 * PinInput.create(6).onComplete(code -> verify(code));
 * PinInput.create(4).secret(true);
 * PinInput.create(8).alphanumeric(true);
 * }</pre>
 *
 * <p>The characters are digits, or letters and digits with {@link #setAlphanumeric(boolean)}: what is not accepted is
 * not typed and not pasted. {@link #CHANGE} ({@link #onChange}) tells the value after each typing, deletion or paste of
 * the user; {@link #COMPLETE} ({@link #onComplete}) comes after it when all the boxes are filled. The setters
 * ({@link #setValue(String)}, {@link #clear()}...) never emit.</p>
 *
 * <p>The group is one tab stop: it takes the focus as a whole, and the box the next character goes to shows the ring.
 * A click on a box moves there. With {@link #setSecret(boolean)} the boxes show a dot in place of the character (the
 * value is the real one). {@link #setInvalid(boolean)} gives the boxes the danger color, as a field.</p>
 *
 * <p>Theme: {@code PinInput} gives the {@code gap} between the boxes, {@code PinInput.cell} the look of a box
 * ({@code cell-width}, {@code cell-height}, the frame keys of a box, the {@code focused}, {@code checked} (filled) and
 * {@code invalid} states).</p>
 */
public final class PinInput extends CompoundWidget {
	/** The user typed, deleted or pasted: the value then. */
	public static final WidgetEvent<String> CHANGE = WidgetEvent.of(PinInput.class, "CHANGE");
	/** All the boxes are filled after an action of the user: the code. */
	public static final WidgetEvent<String> COMPLETE = WidgetEvent.of(PinInput.class, "COMPLETE");

	private static final int DEFAULT_LENGTH = 6;
	private static final float DEFAULT_GAP = 8.0f;
	/** What a box of a secret code shows. */
	private static final String SECRET_MARK = "•";
	private static final char BACKSPACE = 0x08;
	private static final char DELETE = 0x7F;

	private final LinearLayout row = new LinearLayout(DisplayMode.HORIZONTAL);
	private PinCell[] cells = new PinCell[0];
	/** The characters, 0 for an empty box. */
	private char[] chars = new char[0];
	/** The box the next character goes to. */
	private int current = 0;
	private boolean alphanumeric = false;
	private boolean secret = false;
	private boolean invalid = false;

	/** A code of six digits. */
	public PinInput() {
		this(DEFAULT_LENGTH);
	}

	/**
	 * A code of digits.
	 * @param length the number of boxes (1 or more)
	 */
	public PinInput(final int length) {
		this.row.setAlign(Alignment.CENTER);
		setPart(this.row);
		setFocusable(true);
		setTabStop(true);
		this.propertyStretch = false;
		applyGap();
		setLength(length);
		// the clipboard fills all the boxes, even when the window has Ctrl+V of its own
		shortcut("ctrl+v", this::pasteClipboard);
	}

	// ========================================================================
	// The code
	// ========================================================================

	/** @return the number of boxes */
	public int getLength() {
		return this.chars.length;
	}

	/**
	 * Change the number of boxes. The characters already typed stay, up to the new length. Nothing is emitted.
	 * @param length the number of boxes (1 or more)
	 * @throws IllegalArgumentException for fewer than one box
	 */
	public void setLength(final int length) {
		if (length < 1) {
			throw new IllegalArgumentException("PinInput.setLength(" + length + "): a code has at least one box");
		}
		if (length == this.chars.length) {
			return;
		}
		this.chars = Arrays.copyOf(this.chars, length);
		final PinCell[] old = this.cells;
		this.cells = Arrays.copyOf(old, length);
		for (int iii = old.length; iii < length; iii++) {
			this.cells[iii] = new PinCell(this);
		}
		// the boxes beyond the new length leave the row
		this.row.clear();
		for (final PinCell cell : this.cells) {
			this.row.add(cell);
		}
		this.current = Math.min(this.current, length - 1);
		refresh();
		requestLayout();
	}

	/**
	 * Fluent {@link #setLength(int)}.
	 * @param length the number of boxes
	 * @return this widget
	 */
	public PinInput length(final int length) {
		setLength(length);
		return this;
	}

	/**
	 * @return the characters typed, in order of the boxes (the empty boxes leave no gap: a code with a hole in it, after
	 *         a Delete, gives the characters that remain); empty for none
	 */
	public String getValue() {
		final StringBuilder out = new StringBuilder(this.chars.length);
		for (final char one : this.chars) {
			if (one != 0) {
				out.append(one);
			}
		}
		return out.toString();
	}

	/**
	 * Put a code from the application: the characters that are accepted fill the boxes from the first one, the others
	 * are left out, the rest of the boxes empties. Nothing is emitted.
	 * @param value the code, null for none
	 */
	public void setValue(final String value) {
		fill(value == null ? "" : value);
		this.current = Math.min(count(), this.chars.length - 1);
		refresh();
	}

	/**
	 * Fluent {@link #setValue(String)}.
	 * @param value the code
	 * @return this widget
	 */
	public PinInput value(final String value) {
		setValue(value);
		return this;
	}

	/** Empty all the boxes and go back to the first one. Nothing is emitted. */
	public void clear() {
		setValue("");
	}

	/** @return true when all the boxes are filled */
	public boolean isComplete() {
		return count() == this.chars.length;
	}

	/** @return the index of the box the next character goes to (0 for the first) */
	public int getCurrentIndex() {
		return this.current;
	}

	/**
	 * Move to a box from the code. Nothing is emitted.
	 * @param index the box, 0 for the first
	 */
	public void setCurrentIndex(final int index) {
		this.current = Math.max(0, Math.min(index, this.chars.length - 1));
		refresh();
	}

	/** @return the text a box shows (a dot for a secret code), empty for an empty box */
	public String getCellText(final int index) {
		return this.chars[index] == 0 ? "" : this.secret ? SECRET_MARK : String.valueOf(this.chars[index]);
	}

	private int count() {
		int total = 0;
		for (final char one : this.chars) {
			if (one != 0) {
				total++;
			}
		}
		return total;
	}

	private boolean accepts(final char typed) {
		if (typed >= '0' && typed <= '9') {
			return true;
		}
		return this.alphanumeric && Character.isLetterOrDigit(typed);
	}

	private boolean acceptsAny(final String text) {
		for (int iii = 0; iii < text.length(); iii++) {
			if (accepts(text.charAt(iii))) {
				return true;
			}
		}
		return false;
	}

	/** Put the accepted characters of a text in the boxes from the first one. */
	private void fill(final String text) {
		Arrays.fill(this.chars, (char) 0);
		int next = 0;
		for (int iii = 0; iii < text.length() && next < this.chars.length; iii++) {
			if (accepts(text.charAt(iii))) {
				this.chars[next++] = text.charAt(iii);
			}
		}
	}

	// ========================================================================
	// Options
	// ========================================================================

	/** @return true when letters are accepted besides the digits */
	public boolean isAlphanumeric() {
		return this.alphanumeric;
	}

	/**
	 * Accept the letters besides the digits (or only the digits again, which drops the letters already typed).
	 * @param alphanumeric true for letters and digits
	 */
	public void setAlphanumeric(final boolean alphanumeric) {
		if (this.alphanumeric == alphanumeric) {
			return;
		}
		this.alphanumeric = alphanumeric;
		fill(getValue());
		this.current = Math.min(this.current, count() == this.chars.length ? this.chars.length - 1 : count());
		refresh();
	}

	/**
	 * Fluent {@link #setAlphanumeric(boolean)}.
	 * @param alphanumeric true for letters and digits
	 * @return this widget
	 */
	public PinInput alphanumeric(final boolean alphanumeric) {
		setAlphanumeric(alphanumeric);
		return this;
	}

	/** @return true when the boxes show a dot in place of the characters */
	public boolean isSecret() {
		return this.secret;
	}

	/**
	 * Show a dot in place of each character ({@link #getValue()} stays the real code).
	 * @param secret true for dots
	 */
	public void setSecret(final boolean secret) {
		if (this.secret != secret) {
			this.secret = secret;
			refresh();
		}
	}

	/**
	 * Fluent {@link #setSecret(boolean)}.
	 * @param secret true for dots
	 * @return this widget
	 */
	public PinInput secret(final boolean secret) {
		setSecret(secret);
		return this;
	}

	/** @return true while the code shows that it is not valid */
	public boolean isInvalid() {
		return this.invalid;
	}

	/**
	 * Show that the code is not valid (or that it is again): the boxes take the danger color of the theme.
	 * @param invalid true for the invalid state
	 */
	public void setInvalid(final boolean invalid) {
		if (this.invalid != invalid) {
			this.invalid = invalid;
			refresh();
		}
	}

	/**
	 * Fluent {@link #setInvalid(boolean)}.
	 * @param invalid true for the invalid state
	 * @return this widget
	 */
	public PinInput invalid(final boolean invalid) {
		setInvalid(invalid);
		return this;
	}

	// ========================================================================
	// What the user does
	// ========================================================================

	private void refresh() {
		for (int iii = 0; iii < this.cells.length; iii++) {
			this.cells[iii].show(getCellText(iii), iii == this.current);
		}
		requestRedrawTree();
	}

	/** What a change of the user tells: the new value, then the code when it is complete. */
	private void changedByUser(final String before) {
		refresh();
		final String value = getValue();
		if (!value.equals(before)) {
			emit(CHANGE, value);
			if (isComplete()) {
				emit(COMPLETE, value);
			}
		}
	}

	private void typeChar(final char typed) {
		final String before = getValue();
		final String beforeLayout = String.valueOf(this.chars);
		this.chars[this.current] = typed;
		if (this.current < this.chars.length - 1) {
			this.current++;
		}
		finishEdit(before, beforeLayout);
	}

	private void backspace() {
		final String before = getValue();
		final String beforeLayout = String.valueOf(this.chars);
		if (this.chars[this.current] != 0) {
			this.chars[this.current] = 0;
		} else if (this.current > 0) {
			this.current--;
			this.chars[this.current] = 0;
		}
		finishEdit(before, beforeLayout);
	}

	private void deleteChar() {
		final String before = getValue();
		final String beforeLayout = String.valueOf(this.chars);
		this.chars[this.current] = 0;
		finishEdit(before, beforeLayout);
	}

	/** A box typed over with the same character is no change; any other edit is one. */
	private void finishEdit(final String before, final String beforeLayout) {
		if (String.valueOf(this.chars).equals(beforeLayout)) {
			refresh();
			return;
		}
		changedByUser(before);
	}

	/** Ctrl+V: the accepted characters of the clipboard fill all the boxes, from the first one. */
	private void pasteClipboard() {
		try {
			final String text = TextEditing.paste();
			if (text.isEmpty()) {
				return;
			}
			if (!acceptsAny(text)) {
				// nothing the code accepts: the boxes stay exactly as they were, gaps included
				return;
			}
			final String before = getValue();
			final String beforeLayout = String.valueOf(this.chars);
			fill(text);
			this.current = Math.min(count(), this.chars.length - 1);
			finishEdit(before, beforeLayout);
		} catch (final Throwable ex) {
			refresh();
			throw ex;
		}
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (event.status() != KeyStatus.down) {
			return false;
		}
		final KeySpecial special = event.specialKey();
		if (TextEditing.withControl(special) || special != null && (special.getAlt() || special.getMeta())) {
			return false;
		}
		if (event.type() == KeyKeyboard.CHARACTER) {
			final Character typed = event.getChar();
			if (typed == null) {
				return false;
			}
			if (typed == BACKSPACE) {
				backspace();
				return true;
			}
			if (typed == DELETE) {
				deleteChar();
				return true;
			}
			if (accepts(typed)) {
				typeChar(typed);
				return true;
			}
			return false;
		}
		switch (event.type()) {
			case LEFT:
				setCurrentIndex(this.current - 1);
				return true;
			case RIGHT:
				setCurrentIndex(this.current + 1);
				return true;
			case START:
				setCurrentIndex(0);
				return true;
			case END:
				setCurrentIndex(this.chars.length - 1);
				return true;
			default:
				return false;
		}
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		if (event.inputId() != 1 || event.status() != KeyStatus.pressSingle) {
			return false;
		}
		final Vector2f pos = event.pos();
		for (int iii = 0; iii < this.cells.length; iii++) {
			final Vector2f origin = this.cells[iii].getOrigin();
			final Vector2f size = this.cells[iii].getSize();
			if (pos.x() >= origin.x() && pos.x() < origin.x() + size.x() && pos.y() >= origin.y()
					&& pos.y() < origin.y() + size.y()) {
				requestFocus(FocusCause.POINTER);
				setCurrentIndex(iii);
				return true;
			}
		}
		// a click between the boxes only gives the focus
		requestFocus(FocusCause.POINTER);
		return true;
	}

	/** The group takes the input of its boxes: they have no focus of their own. */
	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		// the whole code takes the click, the gaps between the boxes too
		if (!isVisible()) {
			return null;
		}
		final Vector2f origin = getOrigin();
		final Vector2f size = getSize();
		final boolean inside = pos.x() >= origin.x() && pos.x() <= origin.x() + size.x() && pos.y() >= origin.y()
				&& pos.y() <= origin.y() + size.y();
		return inside ? this : null;
	}

	@Override
	protected void onGetFocus() {
		refresh();
	}

	@Override
	protected void onLostFocus() {
		refresh();
	}

	private void applyGap() {
		this.row.setGap(getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP));
	}

	@Override
	protected void measure() {
		applyGap();
		super.measure();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * A code of digits.
	 * @param length the number of boxes
	 * @return a new PinInput
	 */
	public static PinInput create(final int length) {
		return new PinInput(length);
	}

	/**
	 * A code of six digits.
	 * @return a new PinInput
	 */
	public static PinInput create() {
		return new PinInput();
	}

	/**
	 * Add a listener of {@link #CHANGE}, called when the user types, deletes or pastes, with the value.
	 * @param listener the listener (not null)
	 * @return this widget
	 */
	public PinInput onChange(final Consumer<String> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	/**
	 * Add a listener of {@link #COMPLETE}, called when the user has filled all the boxes, with the code.
	 * @param listener the listener (not null)
	 * @return this widget
	 */
	public PinInput onComplete(final Consumer<String> listener) {
		subscribe(COMPLETE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from Widget
	@Override
	public PinInput onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public PinInput onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public PinInput id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public PinInput tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public PinInput tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public PinInput shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public PinInput visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public PinInput grow() {
		super.grow();
		return this;
	}

	@Override
	public PinInput grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public PinInput stretch() {
		super.stretch();
		return this;
	}

	@Override
	public PinInput stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public PinInput align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public PinInput minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public PinInput minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public PinInput minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public PinInput maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public PinInput maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public PinInput maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public PinInput width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public PinInput height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public PinInput widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public PinInput heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public PinInput clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public PinInput clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public PinInput focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public PinInput tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public PinInput style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public PinInput disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public PinInput cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
