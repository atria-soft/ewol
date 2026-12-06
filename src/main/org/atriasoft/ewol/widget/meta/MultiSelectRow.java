/*
 * @author Edouard DUPIN
 * @copyright 2011, Edouard DUPIN, all right reserved
 * @license MPL v2.0 (see license file)
 */
package org.atriasoft.ewol.widget.meta;

/**
 * A row of the list of a {@code MultiSelect}: the title of a group, or an option.
 *
 * @param option the index of the option in the options of the select, -1 for the title of a group
 * @param label the text of the row
 * @param icon the name of the icon before the label, null for none
 * @param header true for the title of a group (it can not be chosen)
 * @param checked true for a chosen option (the check mark)
 * @param disabled true for an option that can not be chosen now
 * @param indented true for an option of a group
 * @param matchStart the first character of the label that the search matched
 * @param matchLength the number of characters matched, 0 for none
 */
public record MultiSelectRow(int option, String label, String icon, boolean header, boolean checked,
		boolean disabled, boolean indented, int matchStart, int matchLength) {

	/**
	 * @param label the title of the group
	 * @return the row of a title
	 */
	public static MultiSelectRow header(final String label) {
		return new MultiSelectRow(-1, label, null, true, false, true, false, 0, 0);
	}

	/** @return whether the user can choose this row */
	public boolean selectable() {
		return !this.header && !this.disabled;
	}
}
