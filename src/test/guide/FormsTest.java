package guide;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextField;
import org.junit.jupiter.api.Test;

class FormsTest {
	@Test
	void theNameIsRequired() {
		// built, shown at its size and laid out; it fails here if a widget gets no room or is cut
		final HeadlessUi ui = HeadlessUi.show(Forms::window);
		final TextField name = ui.find(TextField.class);              // the first text field of the window
		ui.click(ui.button("Save"));
		assertTrue(name.isInvalid());
		ui.find(Label.class, label -> label.getText().equals("The name is required"));   // throws when none is shown
		ui.click(name).type("Alice").press("enter");                  // Enter in the field saves too
		assertFalse(name.isInvalid());
		ui.find(Label.class, label -> label.getText().equals("Alice, France, by EMAIL"));
	}
}
