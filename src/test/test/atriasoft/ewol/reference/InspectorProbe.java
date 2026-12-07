package test.atriasoft.ewol.reference;

import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Widget;

/**
 * Where the widget the inspector points at is made: the inspector writes the file and the line of the place a widget was
 * created in its tooltip, so that this class keeps to one line (the line number is in the picture of the scene
 * {@code inspector}: moving the line below changes the picture, record it again).
 */
final class InspectorProbe {
	private InspectorProbe() {}

	static Widget target() {
		return Label.create("Inspected");
	}
}
