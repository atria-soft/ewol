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
		final TextField name = ui.findById(TextField.class, "name");  // its id(...) in Forms
		assertTrue(ui.button("Save").isDisabled());                   // nothing modified: nothing to save
		ui.click(ui.findAll(TextField.class).get(1)).type("alice@example.com");
		assertFalse(ui.button("Save").isDisabled());                  // modified: Save is enabled
		ui.click(ui.button("Save"));                                  // checks: the name is required
		assertTrue(name.isInvalid());
		ui.find(Label.class, label -> label.getDisplayedText().equals("Name: Required"));   // the summary
		ui.type("root").press("enter");                               // the focus went to the name; Enter submits
		ui.find(Label.class, label -> label.getText().equals("This name is taken"));
		ui.clear(name).type("Alice").press("enter");
		assertFalse(name.isInvalid());
		// the message is hidden once cleared: findAll gives the shown widgets only
		assertTrue(ui.findAll(Label.class, label -> label.getText().equals("This name is taken")).isEmpty());
		ui.find(Label.class, label -> label.getText().equals("Alice, France, by EMAIL"));
		assertTrue(ui.button("Save").isDisabled());                   // saved: the values are the start ones
	}
}
