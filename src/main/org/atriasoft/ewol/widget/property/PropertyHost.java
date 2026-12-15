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

	/**
	 * @param property the property
	 * @return whether the user may change it now: it has a setter and its {@code enabled} supplier says yes. A value
	 *         given for a property that is not is dropped
	 */
	boolean isEditable(Property<?> property);

	/**
	 * Show (or end) the error of a row, for a value that never reached the rule of the property (a text that is no colour).
	 * @param property the property
	 * @param message the message under the row, null to end it
	 */
	void reject(Property<?> property, String message);
}
