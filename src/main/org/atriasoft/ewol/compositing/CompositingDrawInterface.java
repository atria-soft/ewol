/** @file
 * @author Edouard DUPIN
 * @copyright 2025, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.compositing;

import org.atriasoft.etk.BorderRadius;
import org.atriasoft.etk.Color;
import org.atriasoft.etk.Insets;
import org.atriasoft.etk.math.Vector2f;

public interface CompositingDrawInterface {
	void clear();
	
	void flush();
	
	void setPaintFillColor(final Color color);
	
	void setPaintStrokeColor(final Color color);
	
	void setPaintStrokeWidth(final float width);
	
	void addLine(final Vector2f startPos, final Vector2f stopPos);
	
	/**
	 * A rectangle, filled with the fill color, its stroke a band of the stroke width inside it. The three
	 * {@code addRectangle} take the same two first arguments: the bottom left corner and the size (never a second
	 * corner).
	 * @param position the bottom left corner
	 * @param size the width and the height
	 */
	void addRectangle(final Vector2f position, final Vector2f size);

	/**
	 * A rectangle with rounded corners, as {@link #addRectangle(Vector2f, Vector2f)}.
	 * @param position the bottom left corner
	 * @param size the width and the height
	 * @param roundedCorner the radius of the corners (its x)
	 */
	void addRectangle(final Vector2f position, final Vector2f size, final Vector2f roundedCorner);
	
	void addCircle(final Vector2f position, final float radius);
	
	void addEllipse(final Vector2f center, final Vector2f radius);

	/**
	 * A rectangle with a border of its own width on each side and a radius per corner, as
	 * {@link #addRectangle(Vector2f, Vector2f)}: the border is inside the rectangle.
	 * @param position the bottom left corner
	 * @param size the width and the height (not the opposite corner)
	 * @param thickness the width of the border on each side
	 * @param radius the radius of each corner
	 */
	void addRectangle(Vector2f position, Vector2f size, Insets thickness, BorderRadius radius);
	
}
