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
	/** A click, or a call of the application ({@link Widget#requestFocus()}). */
	OTHER
}
