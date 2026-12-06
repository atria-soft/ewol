/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget;

/** The look of a {@link Sidebar}: a style of the theme for the panel and one for the page beside it. */
public enum SidebarVariant {
	/** A flat panel against the edge, with a line between it and the page. */
	PLAIN("Sidebar", "Sidebar.content"),
	/** A rounded panel kept away from the edges of the window, with a shadow. */
	FLOATING("Sidebar.floating", "Sidebar.content"),
	/** A panel without frame, and the page in a rounded card beside it. */
	INSET("Sidebar.inset", "Sidebar.inset.content");

	private final String panelStyle;
	private final String contentStyle;

	SidebarVariant(final String panelStyle, final String contentStyle) {
		this.panelStyle = panelStyle;
		this.contentStyle = contentStyle;
	}

	/** @return the style of the panel */
	public String panelStyle() {
		return this.panelStyle;
	}

	/** @return the style of the holder of the page */
	public String contentStyle() {
		return this.contentStyle;
	}
}
