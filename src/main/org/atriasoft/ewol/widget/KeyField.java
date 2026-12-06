package org.atriasoft.ewol.widget;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;

import org.atriasoft.etk.Color;
import org.atriasoft.etk.math.Vector2f;
import org.atriasoft.etranslate.ETranslate;
import org.atriasoft.ewol.event.EventEntry;
import org.atriasoft.ewol.event.EventInput;
import org.atriasoft.ewol.event.KeyChord;
import org.atriasoft.ewol.event.WidgetEvent;
import org.atriasoft.ewol.theme.StyleState;
import org.atriasoft.ewol.widget.LinearLayout.DisplayMode;
import org.atriasoft.ewol.widget.menu.ShortcutBadge;
import org.atriasoft.ewol.widget.menu.ShortcutFormatter;
import org.atriasoft.gale.context.Cursor;
import org.atriasoft.gale.key.KeyKeyboard;
import org.atriasoft.gale.key.KeySpecial;
import org.atriasoft.gale.key.KeyStatus;

/**
 * A key binding: shows a key or a chord ({@link KeyChord}) as key badges, and records the next one the user presses.
 * The controls of a game, the shortcuts of an application.
 * <pre>{@code
 * KeyField.create().value(bindings.get("forward"))
 *         .onChange(chord -> bindings.put("forward", chord));
 * }</pre>
 *
 * <p>A click or Enter starts the capture: the field takes its {@code checked} state (the waiting state of its style)
 * and shows a prompt ({@code "Press a key…"}); the next key, with the modifiers held, becomes the value. While it
 * waits, every key is the field's: no shortcut of the window or of a menu runs, Tab does not leave it, Escape does not
 * close the dialog around it. Escape cancels the capture; Backspace or Delete clears the value (a field that is
 * {@link #clearable(boolean) clearable}, the default; else they are keys to bind). A modifier pressed and released alone
 * binds it alone ({@code "shift"}); {@link #allowModifiers(boolean) allowModifiers(false)} binds single keys only (the
 * modifiers held are dropped, a modifier binds at once). {@link #allowMouse(boolean) allowMouse(true)} binds a mouse
 * button too: a click on the field while it waits (left, middle, right). Leaving the field (the focus goes elsewhere),
 * disabling or hiding it cancels the capture. The release of a key held before the capture began (Shift held to run)
 * is not the field's: it reaches the window, which lets the key go.</p>
 *
 * <p>A limit: Ctrl+Alt+H, I, J and M are recorded as Ctrl+Alt+Backspace, Tab and Enter (the keyboard gives the same
 * control character for both, see {@link KeyChord#of}).</p>
 *
 * <p>A key bound twice: the {@link #validator(Function) validator} sees each key before the field takes it and may
 * refuse it with a message, shown in the field (its {@code invalid} state) while it waits on for another key. A
 * settings screen checks the other fields there:</p>
 * <pre>{@code
 * field.validator(chord -> {
 *     for (KeyField other : fields) {
 *         if (other != field && chord.equals(other.getValue())) {
 *             return "Already bound";
 *         }
 *     }
 *     return null;
 * });
 * }</pre>
 *
 * <p>Event: {@link #CHANGE} ({@link #onChange}), when the user binds a key or clears it (the new value, null when
 * cleared); {@link #setValue} never emits it.</p>
 */
public final class KeyField extends AbstractBox {
	/** The user bound a key or cleared the binding (never a setter): the new value, null when cleared. */
	public static final WidgetEvent<KeyChord> CHANGE = WidgetEvent.of(KeyField.class, "CHANGE");

	private static final char ESCAPE = 0x1B;
	private static final char BACKSPACE = 0x08;
	private static final char DELETE = 0x7F;
	/** The gap between the key badges when the theme has no {@code gap}. */
	private static final float DEFAULT_GAP = 4.0f;

	private final LinearLayout content;
	private KeyChord value = null;
	private boolean capturing = false;
	private boolean allowModifiers = true;
	private boolean allowMouse = false;
	private boolean clearable = true;
	private Function<KeyChord, String> validator = null;
	/** The message of the last key the validator refused, null when none shows. */
	private String refusal = null;
	private String prompt = "_T{ewol.keyfield.prompt}";
	private String emptyText = "_T{ewol.keyfield.none}";
	/** The modifier pressed alone while capturing: bound when it is released with nothing else pressed. */
	private String pendingModifier = null;
	/** A second modifier, a key or a click came with the pending one: its release binds nothing. */
	private boolean pendingSpoiled = false;
	/** The keys pressed since the field waits: only their releases are the field's. */
	private final Set<String> pressedInCapture = new HashSet<>();
	/** The revision of the translations the content was built with (the names of the mouse buttons). */
	private int translationRevision = -1;

	/** A field without binding. */
	public KeyField() {
		this.propertyCanFocus = true;
		this.propertyTabStop = true;
		setMaxClickCount(1);
		this.content = new LinearLayout(DisplayMode.HORIZONTAL);
		this.content.setAlign(Alignment.LEFT);
		setPart(this.content);
		rebuild();
	}

	@Override
	protected Alignment getChildAlign() {
		return Alignment.LEFT;
	}

	@Override
	protected int getStyleState(final boolean disabled) {
		int state = super.getStyleState(disabled);
		if (this.capturing) {
			// hover outranks checked: the pointer over the field must not hide that it waits for a key
			state = (state & ~StyleState.HOVER) | StyleState.CHECKED;
		}
		if (this.refusal != null) {
			state |= StyleState.INVALID;
		}
		return state;
	}

	@Override
	protected boolean capturesKeys() {
		if (this.capturing && (isDisabled() || !isShownInTree())) {
			// a widget around it was disabled or hidden while it waited: it waits no more
			cancelCapture();
		}
		return this.capturing;
	}

	@Override
	protected boolean editsTextWith(final KeySpecial special, final Character unicodeValue, final KeyKeyboard kbMove) {
		// Enter starts the capture, Backspace and Delete clear: no window shortcut takes them from the field
		if (kbMove != KeyKeyboard.CHARACTER || unicodeValue == null || hasModifier(special)) {
			return false;
		}
		final char typed = unicodeValue;
		return typed == '\n' || typed == '\r' || (this.clearable && (typed == BACKSPACE || typed == DELETE));
	}

	private static boolean hasModifier(final KeySpecial special) {
		return special != null && (special.getCtrl() || special.getAlt() || special.getMeta() || special.getShift());
	}

	// ========================================================================
	// The value
	// ========================================================================

	/** @return the key bound, null when none */
	public KeyChord getValue() {
		return this.value;
	}

	/**
	 * Bind a key, from the code: {@link #CHANGE} is not emitted (a capture under way ends).
	 * @param value the key, null for none
	 */
	public void setValue(final KeyChord value) {
		this.capturing = false;
		this.refusal = null;
		this.value = value;
		rebuild();
	}

	/**
	 * Bind a key written as a chord, from the code ({@link KeyChord#parse(String)}).
	 * @param chord {@code "ctrl+s"}, {@code "F5"}, {@code "w"}, {@code "shift"}, {@code "mouse-left"}; null or empty for
	 *        none
	 * @throws IllegalArgumentException when the text names no key
	 */
	public void setValue(final String chord) {
		setValue(chord == null || chord.isBlank() ? null : KeyChord.parseOrThrow(chord));
	}

	/** @return true while the field waits for a key */
	public boolean isCapturing() {
		return this.capturing;
	}

	/**
	 * Wait for a key, as a click or Enter does (the field takes the focus). Nothing when it is disabled or cannot take
	 * the focus (hidden, not in a window).
	 */
	public void startCapture() {
		if (isDisabled() || !isShownInTree()) {
			return;
		}
		if (!isFocused()) {
			requestFocus();
		}
		if (!isFocused()) {
			return;
		}
		this.capturing = true;
		this.refusal = null;
		this.pendingModifier = null;
		this.pendingSpoiled = false;
		this.pressedInCapture.clear();
		rebuild();
	}

	@Override
	public void setDisabled(final boolean disabled) {
		if (disabled) {
			cancelCapture();
		}
		super.setDisabled(disabled);
	}

	@Override
	public void setVisible(final boolean visible) {
		if (!visible) {
			cancelCapture();
		}
		super.setVisible(visible);
	}

	/** Stop waiting for a key, as Escape does: the value stays. */
	public void cancelCapture() {
		if (!this.capturing) {
			return;
		}
		this.capturing = false;
		this.refusal = null;
		rebuild();
	}

	/** The user chose a key: the validator may refuse it, else it is the value. */
	private void commit(final KeyChord chord) {
		this.pendingModifier = null;
		this.pendingSpoiled = false;
		if (chord != null && this.validator != null) {
			final String message = this.validator.apply(chord);
			if (message != null) {
				this.refusal = message;
				rebuild();
				return;
			}
		}
		this.capturing = false;
		this.refusal = null;
		final boolean changed = chord == null ? this.value != null : !chord.equals(this.value);
		this.value = chord;
		rebuild();
		if (changed) {
			emit(CHANGE, chord);
		}
	}

	/** The user cleared the binding (Backspace or Delete). */
	private void clearByUser() {
		this.capturing = false;
		this.refusal = null;
		final boolean changed = this.value != null;
		this.value = null;
		rebuild();
		if (changed) {
			emit(CHANGE, null);
		}
	}

	// ========================================================================
	// The content: the key badges, the prompt, the refusal
	// ========================================================================

	/** Show what the field holds now. */
	private void rebuild() {
		this.translationRevision = ETranslate.getRevision();
		this.content.clear();
		this.content.setGap(getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP));
		if (this.refusal != null) {
			this.content.add(new Label(this.refusal).style("Label.error"));
		} else if (this.capturing) {
			this.content.add(new Label(this.prompt));
		} else if (this.value == null) {
			this.content.add(new Label(this.emptyText).style("Label.muted"));
		} else {
			for (final String token : tokens(this.value)) {
				this.content.add(ShortcutBadge.create(token));
			}
		}
		requestLayout();
		requestRedraw();
	}

	/** The badges of a chord: its modifiers, then its key ({@code ["Ctrl", "S"]}, {@code ["Mouse left"]}). */
	private static List<String> tokens(final KeyChord chord) {
		final StringBuilder modifiers = new StringBuilder();
		if (chord.isCtrl()) {
			modifiers.append("ctrl+");
		}
		if (chord.isShift()) {
			modifiers.append("shift+");
		}
		if (chord.isAlt()) {
			modifiers.append("alt+");
		}
		if (chord.isMeta()) {
			modifiers.append("meta+");
		}
		final List<String> out = new ArrayList<>(ShortcutFormatter.parse(modifiers.toString()));
		out.add(keyText(chord));
		return out;
	}

	/** The text of the key of a chord, without its modifiers. */
	private static String keyText(final KeyChord chord) {
		if (chord.isMouse()) {
			return ETranslate.get("_T{ewol.keyfield." + chord.getKey() + "}");
		}
		return switch (chord.getKey()) {
			case "plus" -> "+";
			case "pageup" -> ETranslate.get("_T{ewol.keyfield.pageup}");
			case "pagedown" -> ETranslate.get("_T{ewol.keyfield.pagedown}");
			case "caplock" -> ETranslate.get("_T{ewol.keyfield.capslock}");
			case "numlock" -> ETranslate.get("_T{ewol.keyfield.numlock}");
			case "contextmenu" -> ETranslate.get("_T{ewol.keyfield.menu}");
			default -> {
				final List<String> parsed = ShortcutFormatter.parse(chord.getKey());
				// a key the formatter reads as nothing is shown by its name
				yield parsed.isEmpty() ? chord.getKey() : parsed.get(0);
			}
		};
	}

	@Override
	protected void measure() {
		// the language changed: the names of the mouse buttons and of some keys follow it (the labels follow it alone)
		if (this.translationRevision != ETranslate.getRevision() && this.value != null) {
			rebuild();
		}
		this.content.setGap(getStyle().number("gap", StyleState.NORMAL, DEFAULT_GAP));
		super.measure();
	}

	// ========================================================================
	// The input
	// ========================================================================

	@Override
	protected Widget getWidgetAtPos(final Vector2f pos) {
		// the badges and the labels inside are drawings of the field: a click on them is the field's
		if (this.propertyHide) {
			return null;
		}
		return isInside(relativePosition(pos)) ? this : null;
	}

	@Override
	protected boolean onEventInput(final EventInput event) {
		final boolean over = isInside(relativePosition(event.pos()));
		if (event.inputId() == 0) {
			return over;
		}
		if (event.status() != KeyStatus.down) {
			return over && event.inputId() >= 1 && event.inputId() <= 3;
		}
		if (!over || event.inputId() < 1 || event.inputId() > 3) {
			return false;
		}
		if (this.capturing) {
			// a click spoils a modifier held: Ctrl down, a click, Ctrl up binds no "ctrl"
			this.pendingSpoiled = true;
			// a button bound while the field waits, when it binds the mouse
			if (this.allowMouse) {
				commit(KeyChord.mouse(event.specialKey(), event.inputId(), this.allowModifiers));
			}
			return true;
		}
		if (event.inputId() != 1) {
			return false;
		}
		requestFocus(FocusCause.POINTER);
		startCapture();
		return true;
	}

	@Override
	protected boolean onEventEntry(final EventEntry event) {
		if (this.capturing) {
			return capture(event);
		}
		if (event.type() != KeyKeyboard.CHARACTER || event.status() != KeyStatus.down || event.getChar() == null
				|| hasModifier(event.specialKey())) {
			return false;
		}
		final char typed = event.getChar();
		if (event.isEnter()) {
			if (!event.repeat()) {
				startCapture();
			}
			return true;
		}
		if (this.clearable && (typed == BACKSPACE || typed == DELETE)) {
			if (!event.repeat()) {
				clearByUser();
			}
			return true;
		}
		return false;
	}

	/**
	 * A key while the field waits: every press is the field's, and the release of a key pressed while it waits. The
	 * release of a key held before (Shift held to run, a key of a window shortcut) is not: it goes the usual way, to the
	 * window.
	 * @return true when the field took the key
	 */
	private boolean capture(final EventEntry event) {
		final String pressed = pressIdentity(event);
		if (event.status() != KeyStatus.down) {
			if (!this.pressedInCapture.remove(pressed)) {
				return false;
			}
		} else if (event.repeat()) {
			// a repeat is taken, but marks no press: the key may have been held before the field waited
			return true;
		} else {
			this.pressedInCapture.add(pressed);
		}
		final KeySpecial special = event.specialKey();
		final KeyChord alone = KeyChord.of(null, event.type(), null, false);
		if (alone != null && alone.isModifierOnly()) {
			captureModifier(alone.getKey(), event.status() == KeyStatus.down);
			return true;
		}
		if (event.status() != KeyStatus.down) {
			return true;
		}
		this.pendingSpoiled = true;
		if (event.type() == KeyKeyboard.CHARACTER && event.getChar() != null) {
			final char typed = event.getChar();
			if (typed == ESCAPE) {
				cancelCapture();
				return true;
			}
			if (this.clearable && (typed == BACKSPACE || typed == DELETE) && !hasModifier(special)) {
				clearByUser();
				return true;
			}
		}
		final KeyChord chord = KeyChord.of(special, event.type(), event.getChar(), this.allowModifiers);
		if (chord != null) {
			commit(chord);
		}
		return true;
	}

	/** The key of an event, the same for its press and its release (gale gives the release the character of the press). */
	private static String pressIdentity(final EventEntry event) {
		if (event.type() != KeyKeyboard.CHARACTER) {
			return event.type().name();
		}
		return event.getChar() == null ? "?" : String.valueOf(Character.toLowerCase(event.getChar()));
	}

	/** A modifier pressed or released while the field waits: alone, its release binds it. */
	private void captureModifier(final String name, final boolean pressed) {
		if (!this.allowModifiers) {
			// single keys only: a modifier is a key of its own, bound at once
			if (pressed) {
				commit(KeyChord.parse(name));
			}
			return;
		}
		if (pressed) {
			if (this.pendingModifier == null) {
				this.pendingModifier = name;
				this.pendingSpoiled = false;
			} else if (!this.pendingModifier.equals(name)) {
				this.pendingSpoiled = true;
			}
			return;
		}
		if (name.equals(this.pendingModifier)) {
			final boolean alone = !this.pendingSpoiled;
			this.pendingModifier = null;
			this.pendingSpoiled = false;
			if (alone) {
				commit(KeyChord.parse(name));
			}
		}
	}

	@Override
	protected void onGetFocus() {
		requestRedraw();
	}

	@Override
	protected void onLostFocus() {
		// leaving the field: it does not wait any more
		cancelCapture();
		requestRedraw();
	}

	// ========================================================================
	// The settings
	// ========================================================================

	/** @return whether a chord keeps the modifiers held (true by default) */
	public boolean isAllowModifiers() {
		return this.allowModifiers;
	}

	/**
	 * Whether a key keeps the modifiers held with it ({@code ctrl+s}), true by default; false binds single keys only.
	 * @param allow false for single keys
	 */
	public void setAllowModifiers(final boolean allow) {
		this.allowModifiers = allow;
	}

	/** @return whether a mouse button can be bound (false by default) */
	public boolean isAllowMouse() {
		return this.allowMouse;
	}

	/**
	 * Whether a mouse button can be bound: a click on the field while it waits (left, middle or right). False by
	 * default.
	 * @param allow true to bind the mouse buttons
	 */
	public void setAllowMouse(final boolean allow) {
		this.allowMouse = allow;
	}

	/** @return whether Backspace and Delete clear the value (true by default) */
	public boolean isClearable() {
		return this.clearable;
	}

	/**
	 * Whether Backspace and Delete clear the value, true by default; false makes them keys to bind (an action that
	 * must keep a key).
	 * @param clearable false to keep a value
	 */
	public void setClearable(final boolean clearable) {
		this.clearable = clearable;
	}

	/**
	 * Check each key before the field takes it: the function returns null to accept it, or the message of its
	 * refusal (a plain text or a {@code _T{key}}), which the field shows while it waits on for another key. A
	 * settings screen finds a key bound twice there (see the class).
	 * @param validator the check, null for none
	 */
	public void setValidator(final Function<KeyChord, String> validator) {
		this.validator = validator;
	}

	/** @return the text shown while the field waits, as given (a {@code _T{key}} stays one) */
	public String getPrompt() {
		return this.prompt;
	}

	/**
	 * The text shown while the field waits for a key.
	 * @param prompt a plain text or a {@code _T{key}}; by default {@code _T{ewol.keyfield.prompt}} ("Press a key…")
	 */
	public void setPrompt(final String prompt) {
		this.prompt = prompt == null ? "" : prompt;
		rebuild();
	}

	/** @return the text shown when no key is bound, as given */
	public String getEmptyText() {
		return this.emptyText;
	}

	/**
	 * The text shown when no key is bound.
	 * @param text a plain text or a {@code _T{key}}; by default {@code _T{ewol.keyfield.none}} ("None")
	 */
	public void setEmptyText(final String text) {
		this.emptyText = text == null ? "" : text;
		rebuild();
	}

	// ========================================================================
	// Factory methods and Fluent API
	// ========================================================================

	/**
	 * Create a field without binding.
	 * @return a new KeyField
	 */
	public static KeyField create() {
		return new KeyField();
	}

	/**
	 * Fluent {@link #setValue(KeyChord)}.
	 * @param value the key, null for none
	 * @return this field
	 */
	public KeyField value(final KeyChord value) {
		setValue(value);
		return this;
	}

	/**
	 * Fluent {@link #setValue(String)}.
	 * @param chord {@code "ctrl+s"}, {@code "F5"}, {@code "w"}; null for none
	 * @return this field
	 */
	public KeyField value(final String chord) {
		setValue(chord);
		return this;
	}

	/**
	 * Fluent {@link #setAllowModifiers(boolean)}.
	 * @param allow false for single keys
	 * @return this field
	 */
	public KeyField allowModifiers(final boolean allow) {
		setAllowModifiers(allow);
		return this;
	}

	/**
	 * Fluent {@link #setAllowMouse(boolean)}.
	 * @param allow true to bind the mouse buttons
	 * @return this field
	 */
	public KeyField allowMouse(final boolean allow) {
		setAllowMouse(allow);
		return this;
	}

	/**
	 * Fluent {@link #setClearable(boolean)}.
	 * @param clearable false to keep a value
	 * @return this field
	 */
	public KeyField clearable(final boolean clearable) {
		setClearable(clearable);
		return this;
	}

	/**
	 * Fluent {@link #setValidator(Function)}.
	 * @param validator the check (null accepts, a message refuses), null for none
	 * @return this field
	 */
	public KeyField validator(final Function<KeyChord, String> validator) {
		setValidator(validator);
		return this;
	}

	/**
	 * Fluent {@link #setPrompt(String)}.
	 * @param prompt a plain text or a {@code _T{key}}
	 * @return this field
	 */
	public KeyField prompt(final String prompt) {
		setPrompt(prompt);
		return this;
	}

	/**
	 * Fluent {@link #setEmptyText(String)}.
	 * @param text a plain text or a {@code _T{key}}
	 * @return this field
	 */
	public KeyField emptyText(final String text) {
		setEmptyText(text);
		return this;
	}

	/**
	 * Add a listener of {@link #CHANGE}, called for each key the user binds or clears, with the new value (null when
	 * cleared). It lives as long as the widget, with nothing to keep; {@code subscribe(CHANGE, listener)} returns a
	 * subscription that removes it.
	 * @param listener the listener (not null)
	 * @return this widget for chaining
	 */
	public KeyField onChange(final Consumer<KeyChord> listener) {
		subscribe(CHANGE, listener);
		return this;
	}

	// BEGIN fluent overrides (generated by tools/gen-fluent.py, do not edit: run the script)
	// from AbstractBox
	@Override
	public KeyField borderWidth(final float width) {
		super.borderWidth(width);
		return this;
	}

	@Override
	public KeyField borderColor(final Color color) {
		super.borderColor(color);
		return this;
	}

	@Override
	public KeyField background(final Color color) {
		super.background(color);
		return this;
	}

	@Override
	public KeyField transition(final String css) {
		super.transition(css);
		return this;
	}

	@Override
	public KeyField border(final float width, final Color color) {
		super.border(width, color);
		return this;
	}

	@Override
	public KeyField cornerRadius(final float... radius) {
		super.cornerRadius(radius);
		return this;
	}

	@Override
	public KeyField padding(final float padding) {
		super.padding(padding);
		return this;
	}

	@Override
	public KeyField padding(final float vertical, final float horizontal) {
		super.padding(vertical, horizontal);
		return this;
	}

	@Override
	public KeyField padding(final float top, final float right, final float bottom, final float left) {
		super.padding(top, right, bottom, left);
		return this;
	}

	@Override
	public KeyField margin(final float margin) {
		super.margin(margin);
		return this;
	}

	@Override
	public KeyField margin(final float vertical, final float horizontal) {
		super.margin(vertical, horizontal);
		return this;
	}

	@Override
	public KeyField margin(final float top, final float right, final float bottom, final float left) {
		super.margin(top, right, bottom, left);
		return this;
	}

	// from Widget
	@Override
	public KeyField onFocus(final Runnable listener) {
		super.onFocus(listener);
		return this;
	}

	@Override
	public KeyField onBlur(final Runnable listener) {
		super.onBlur(listener);
		return this;
	}

	@Override
	public KeyField id(final String id) {
		super.id(id);
		return this;
	}

	@Override
	public KeyField tooltip(final String text) {
		super.tooltip(text);
		return this;
	}

	@Override
	public KeyField tooltip(final String title, final String text) {
		super.tooltip(title, text);
		return this;
	}

	@Override
	public KeyField shortcut(final String keys, final Runnable action) {
		super.shortcut(keys, action);
		return this;
	}

	@Override
	public KeyField visible(final boolean visible) {
		super.visible(visible);
		return this;
	}

	@Override
	public KeyField grow() {
		super.grow();
		return this;
	}

	@Override
	public KeyField grow(final float weight) {
		super.grow(weight);
		return this;
	}

	@Override
	public KeyField stretch() {
		super.stretch();
		return this;
	}

	@Override
	public KeyField stretch(final boolean stretch) {
		super.stretch(stretch);
		return this;
	}

	@Override
	public KeyField align(final Alignment align) {
		super.align(align);
		return this;
	}

	@Override
	public KeyField minSize(final float width, final float height) {
		super.minSize(width, height);
		return this;
	}

	@Override
	public KeyField minWidth(final float width) {
		super.minWidth(width);
		return this;
	}

	@Override
	public KeyField minHeight(final float height) {
		super.minHeight(height);
		return this;
	}

	@Override
	public KeyField maxSize(final float width, final float height) {
		super.maxSize(width, height);
		return this;
	}

	@Override
	public KeyField maxWidth(final float width) {
		super.maxWidth(width);
		return this;
	}

	@Override
	public KeyField maxHeight(final float height) {
		super.maxHeight(height);
		return this;
	}

	@Override
	public KeyField width(final float width) {
		super.width(width);
		return this;
	}

	@Override
	public KeyField height(final float height) {
		super.height(height);
		return this;
	}

	@Override
	public KeyField widthPercent(final float percent) {
		super.widthPercent(percent);
		return this;
	}

	@Override
	public KeyField heightPercent(final float percent) {
		super.heightPercent(percent);
		return this;
	}

	@Override
	public KeyField clearMinSize() {
		super.clearMinSize();
		return this;
	}

	@Override
	public KeyField clearMaxSize() {
		super.clearMaxSize();
		return this;
	}

	@Override
	public KeyField focusable(final boolean canFocus) {
		super.focusable(canFocus);
		return this;
	}

	@Override
	public KeyField tabStop(final boolean tabStop) {
		super.tabStop(tabStop);
		return this;
	}

	@Override
	public KeyField style(final String styleName) {
		super.style(styleName);
		return this;
	}

	@Override
	public KeyField disabled(final boolean disabled) {
		super.disabled(disabled);
		return this;
	}

	@Override
	public KeyField cursor(final Cursor cursor) {
		super.cursor(cursor);
		return this;
	}
	// END fluent overrides
}
