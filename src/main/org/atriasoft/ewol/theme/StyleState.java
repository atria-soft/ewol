/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.theme;

/**
 * The states a style can vary on, as bits of one mask: a widget can be hovered
 * and focused at once. A value is looked for in the active states by priority
 * ({@link #PRIORITY}: disabled, invalid, drop-refused, drop-ok, pressed, hover, checked, focused), then in the
 * base of the style: a hovered and focused button takes the background of
 * {@code hover} and the outline of {@code focused}.
 * <p>A mask is a plain {@code int}: combine states with {@code |} ({@code StyleState.HOVER | StyleState.CHECKED}),
 * test one with {@code &} ({@code (state & StyleState.HOVER) != 0}), drop one with {@code & ~}. A widget reads its own
 * with {@code getStyleState()} (disabled, hover and focus come from the base widget) and adds its own states by
 * overriding {@code getStyleState(boolean disabled)}.</p>
 */
public final class StyleState {
	/** No state: the base of the style. */
	public static final int NORMAL = 0;
	/** The pointer is over the widget. */
	public static final int HOVER = 1;
	/** The widget is held down. */
	public static final int PRESSED = 1 << 1;
	/** The widget has the keyboard focus. */
	public static final int FOCUSED = 1 << 2;
	/** The widget takes no input. */
	public static final int DISABLED = 1 << 3;
	/** The widget is checked or selected (a tick, a radio, a toggle, a row). */
	public static final int CHECKED = 1 << 4;
	/** The widget holds a value that is not valid (a number out of its range, a text that is not a number). */
	public static final int INVALID = 1 << 5;
	/** A drag the widget takes is over it: a drop here would be taken. */
	public static final int DROP_OK = 1 << 6;
	/** A drag the widget does not take is over it: a drop here would be refused. */
	public static final int DROP_REFUSED = 1 << 7;
	/** The states by priority, the first one wins. */
	static final int[] PRIORITY = { DISABLED, INVALID, DROP_REFUSED, DROP_OK, PRESSED, HOVER, CHECKED, FOCUSED };
	/** Their names in a theme file, in the order of {@link #PRIORITY}. */
	static final String[] NAMES = { "disabled", "invalid", "drop-refused", "drop-ok", "pressed", "hover", "checked",
			"focused" };

	/**
	 * The bit of a state named in a theme file.
	 * @param name "hover", "pressed", "focused", "disabled", "invalid", "checked", "drop-ok" or "drop-refused"
	 * @return its bit, -1 for an unknown name
	 */
	public static int fromName(final String name) {
		for (int iii = 0; iii < NAMES.length; iii++) {
			if (NAMES[iii].equals(name)) {
				return PRIORITY[iii];
			}
		}
		return -1;
	}

	/**
	 * The name of a single state bit in a theme file.
	 * @param state one bit of this class
	 * @return its name, null for {@link #NORMAL} or several bits
	 */
	public static String toName(final int state) {
		for (int iii = 0; iii < PRIORITY.length; iii++) {
			if (PRIORITY[iii] == state) {
				return NAMES[iii];
			}
		}
		return null;
	}

	/** The index of a single state bit in {@link #PRIORITY}, -1 if it is not one. */
	static int index(final int state) {
		for (int iii = 0; iii < PRIORITY.length; iii++) {
			if (PRIORITY[iii] == state) {
				return iii;
			}
		}
		return -1;
	}

	private StyleState() {}
}
