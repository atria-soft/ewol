/*
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.internal;

import org.atriasoft.etk.Color;

/**
 * Internal, not an API: what a widget tells the layout dump ({@code org.atriasoft.ewol.testing.LayoutDump}) about
 * itself, which the dump can not read from its public methods.
 * @param text the text it shows, as the user reads it (markup removed), null for a widget without text
 * @param textWidth the width of that text in pixels of the screen, -1 when unknown
 * @param textColor the color the text is drawn with, null when unknown (a gradient, a color in the markup)
 * @param textSize the size of the font in points (the unit of the {@code font-size} of the theme), 0 when unknown
 * @param textBold true when the text is drawn in bold
 * @param background the background it draws under its content (may be translucent), null for none
 * @param imageBackground true when it draws an image behind its content: the colors under it are not known
 * @param stacksChildren true for a container whose children are meant to overlap or to be placed outside it (a stack,
 *        the layers of a window, the pages of a carousel that slides)
 * @param scrollsX true for a container that scrolls its content on the horizontal axis (the content may go past it)
 * @param scrollsY true for a container that scrolls its content on the vertical axis
 */
public record LayoutFacts(String text, float textWidth, Color textColor, float textSize, boolean textBold,
		Color background, boolean imageBackground, boolean stacksChildren, boolean scrollsX, boolean scrollsY) {
	/**
	 * The same facts with a text.
	 * @param newText the text
	 * @param newTextWidth its width in pixels of the screen
	 * @param newTextColor its color, null when unknown
	 * @param newTextSize the size of its font in points
	 * @param newTextBold true when it is bold
	 * @return the new facts
	 */
	public LayoutFacts withText(final String newText, final float newTextWidth, final Color newTextColor,
			final float newTextSize, final boolean newTextBold) {
		return new LayoutFacts(newText, newTextWidth, newTextColor, newTextSize, newTextBold, this.background,
				this.imageBackground, this.stacksChildren, this.scrollsX, this.scrollsY);
	}
}
