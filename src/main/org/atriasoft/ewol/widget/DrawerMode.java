/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/** How an open {@link Drawer} sits with its content. */
public enum DrawerMode {
	/** Over the content: the window is dimmed, the keyboard stays in the panel (Escape and a click outside close it). */
	OVER,
	/** Beside the content, which gives it room and stays usable. */
	PUSH
}
