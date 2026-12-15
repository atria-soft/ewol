/**
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.property;

/**
 * What the user changed in a {@link PropertyGrid}: the property, the value it had and the value it has now. It is
 * given to {@link PropertyGrid#onChange(java.util.function.Consumer)} after the setter of the property was called, so
 * an application can record it (an undo stack) or pass it on. The values are those of the property (an
 * {@link Integer} for an integer row, a {@code Vector3f} for a vector, an angle in degrees as a {@link Double}).
 * @param property the property that changed
 * @param oldValue the value the getter gave before the edit
 * @param newValue the value given to the setter
 */
public record PropertyChange(Property<?> property, Object oldValue, Object newValue) {

	/**
	 * Give the old value back to the setter of the property, to undo this change. It is no edit of the user: the grid
	 * emits no {@link PropertyGrid#onChange change} for it. The grid does not know the object changed under it: call
	 * {@link PropertyGrid#refresh()} afterwards to show the value. A read only property is left as it is.
	 */
	public void undo() {
		this.property.writeObject(this.oldValue);
	}
}
