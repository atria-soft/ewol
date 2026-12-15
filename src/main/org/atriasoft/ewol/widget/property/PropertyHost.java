/**
 * @author Edouard DUPIN
 * @copyright 2026, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.property;

/**
 * What an editor asks of the rows that hold it.
 */
interface PropertyHost {
	/**
	 * A value the user gave: checked by the rule of the property, given to its setter, told to the listeners of the grid
	 * ({@link PropertyChange}), then every row reads its getter again.
	 * @param <T> the type of the value
	 * @param property the property
	 * @param value the value
	 * @return false when the rule refused it (the setter was not called, the message shows under the row)
	 */
	<T> boolean commit(Property<T> property, T value);
}
