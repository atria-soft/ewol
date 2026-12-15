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
 * @param newValue the value the getter gives after the setter was called: the value the user gave, or what the setter
 *        made of it when it rounds or clamps it (the value given to the setter for a row without a getter)
 */
public record PropertyChange(Property<?> property, Object oldValue, Object newValue) {

	/**
	 * Give the old value back to the setter of the property, to undo this change. It is no edit of the user: the grid
	 * emits no {@link PropertyGrid#onChange change} for it. The grid does not know the object changed under it: call
	 * {@link PropertyGrid#refresh()} afterwards to show the value.
	 *
	 * <p>The checks of an edit apply, and nothing is written (the result is false) when one fails: the property has no
	 * setter or is not enabled now, the old value is refused by the rule of {@code validate}, or the getter no longer
	 * gives the value this change wrote (a later edit, or the application, changed it: undoing this change would
	 * overwrite that one). Undo the later changes first, in the reverse order.</p>
	 * @return whether the old value was given to the setter
	 */
	public boolean undo() {
		return this.property.undoObject(this.oldValue, this.newValue);
	}

	/**
	 * @return whether {@link #undo()} would write the old value now (the same checks, nothing written): an application
	 *         can disable the undo of the changes for which it is false
	 */
	public boolean canUndo() {
		return this.property.canUndoObject(this.oldValue, this.newValue);
	}
}
