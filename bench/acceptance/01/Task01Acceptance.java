package bench.acceptance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.Button;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.Select;
import org.atriasoft.ewol.widget.TextField;
import org.junit.jupiter.api.Test;

class Task01Acceptance extends AcceptanceBase {
	private static final String USER_ERROR = "At least 3 characters";
	private static final String MAIL_ERROR = "Enter a valid e-mail address";

	@Test
	void startsClean() {
		final HeadlessUi ui = show("bench.Task01");
		assertTrue(ui.button("Save").isDisabled(), "Save must be disabled while the form is empty");
		assertNotShown(ui, USER_ERROR);
		assertNotShown(ui, MAIL_ERROR);
		assertEquals("", byId(ui, TextField.class, "username").getText());
		final Select<?> language = byId(ui, Select.class, "language");
		assertEquals("English", String.valueOf(language.getValue()), "the language starts on English");
	}

	@Test
	void validationShowsErrorsUnderTheFields() {
		final HeadlessUi ui = show("bench.Task01");
		final TextField username = byId(ui, TextField.class, "username");
		final TextField email = byId(ui, TextField.class, "email");

		ui.click(username).type("al");
		assertShows(ui, USER_ERROR);
		assertTrue(ui.button("Save").isDisabled(), "Save stays disabled with a username of 2 characters");
		final Label error = ui.find(Label.class, label -> USER_ERROR.equals(label.getText()));
		assertTrue(error.getOrigin().y() != username.getOrigin().y(),
				"the error is under the field, not on the same line");

		ui.type("ice");
		assertNotShown(ui, USER_ERROR);
		assertTrue(ui.button("Save").isDisabled(), "Save stays disabled while the e-mail is empty");

		ui.click(email).type("bob");
		assertShows(ui, MAIL_ERROR);
		assertTrue(ui.button("Save").isDisabled(), "Save stays disabled with an invalid e-mail");
		ui.type("@example.com");
		assertNotShown(ui, MAIL_ERROR);
		assertTrue(!ui.button("Save").isDisabled(), "Save is enabled when both fields are valid");

		enter(ui, username, "x");
		assertShows(ui, USER_ERROR);
		assertTrue(ui.button("Save").isDisabled(), "Save is disabled again when the username becomes invalid");
	}

	@Test
	void saveReportsTheValues() {
		final HeadlessUi ui = show("bench.Task01");
		ui.click(byId(ui, TextField.class, "username")).type("alice");
		ui.click(byId(ui, TextField.class, "email")).type("alice@example.com");
		ui.select(byId(ui, Select.class, "language"), "French");
		final CheckBox notifications = ui.find(CheckBox.class, box -> "Notifications".equals(box.getText()));
		ui.click(notifications);
		assertTrue(notifications.isChecked());
		final Button save = ui.button("Save");
		ui.click(save);
		assertEquals("Saved: alice, alice@example.com, French, notifications on", byId(ui, Label.class, "status").getText());
		ui.checkLayout();
	}
}
