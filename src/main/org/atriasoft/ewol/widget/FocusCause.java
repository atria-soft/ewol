/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/**
 * Why a widget gets the focus ({@link Widget#requestFocus(FocusCause)}).
 */
public enum FocusCause {
	/** Tab, Shift+Tab or the arrows: the focus ring shows, a trigger of a popover opens, a scroll view brings the widget in. */
	KEYBOARD,
	/**
	 * A click or a tap: the widget has the focus, and a button, a box, a radio, a select or a slider shows no focus ring
	 * (a text field keeps its focus frame, a list its stronger selection). A click does it by itself: any
	 * {@link Widget#requestFocus()} made while the pointer's event is handled counts as the pointer's.
	 */
	POINTER,
	/** A call of the application ({@link Widget#requestFocus()}): the focus ring shows, as for the keyboard. */
	OTHER
}
