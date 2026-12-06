package org.atriasoft.ewol.widget;

/** What the buttons of a {@link ButtonGroup} do when the user presses them. */
public enum ButtonGroupMode {
	/** Plain buttons: each one acts on its own, none stays selected. The default. */
	ACTION,
	/** A segmented choice: one button is selected at a time (the keyboard works as a radio group: one tab stop, the arrows). */
	SINGLE,
	/** Toggles: each button is selected or not, on its own. */
	MULTIPLE
}
