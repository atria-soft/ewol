package bench;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.atriasoft.ewol.testing.HeadlessUi;
import org.atriasoft.ewol.widget.CheckBox;
import org.atriasoft.ewol.widget.Label;
import org.atriasoft.ewol.widget.TextField;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Reference solution of task 10: the test of the sign-up screen. */
class Task10Test {
	private HeadlessUi ui;

	@BeforeEach
	void show() {
		this.ui = HeadlessUi.show(Signup::window);
	}

	@AfterEach
	void reset() {
		HeadlessUi.reset();
	}

	private TextField field(final String id) {
		return this.ui.find(TextField.class, f -> id.equals(f.getId()));
	}

	private void fill(final String user, final String password, final String confirm, final boolean terms) {
		this.ui.click(field("username")).type(user);
		this.ui.click(field("password")).type(password);
		this.ui.click(field("confirm")).type(confirm);
		if (terms) {
			this.ui.click(this.ui.find(CheckBox.class, box -> "I accept the terms".equals(box.getText())));
		}
	}

	private boolean createDisabled() {
		return this.ui.button("Create account").isDisabled();
	}

	private boolean shown(final String text) {
		return !this.ui.findAll(Label.class).stream().filter(l -> text.equals(l.getText())).toList().isEmpty();
	}

	@Test
	void startsDisabledAndClean() {
		assertTrue(createDisabled());
		assertFalse(shown("At least 8 characters"));
		assertFalse(shown("Passwords do not match"));
		this.ui.checkLayout();
	}

	@Test
	void validFormEnablesTheButtonAndCreates() {
		fill("alice", "secret12", "secret12", true);
		assertFalse(createDisabled());
		this.ui.click(this.ui.button("Create account"));
		assertEquals("Account created for alice", this.ui.find(Label.class, l -> "status".equals(l.getId())).getText());
		this.ui.click(field("username")).type("x");
		assertEquals("", this.ui.find(Label.class, l -> "status".equals(l.getId())).getText());
	}

	@Test
	void usernameMinimumIsThree() {
		fill("al", "secret12", "secret12", true);
		assertTrue(createDisabled());
		this.ui.click(field("username")).type("i");
		assertFalse(createDisabled());
	}

	@Test
	void passwordMinimumIsEightWithItsMessage() {
		this.ui.click(field("username")).type("alice");
		this.ui.click(field("password")).type("1234567");
		this.ui.click(field("confirm")).type("1234567");
		this.ui.click(this.ui.find(CheckBox.class, box -> "I accept the terms".equals(box.getText())));
		assertTrue(shown("At least 8 characters"), "7 characters are too short");
		assertTrue(createDisabled());
		this.ui.click(field("password")).type("8");
		assertFalse(shown("At least 8 characters"));
		assertTrue(createDisabled(), "the confirmation no longer equals the password");
		this.ui.click(field("confirm")).type("8");
		assertFalse(createDisabled());
	}

	@Test
	void confirmationMustEqualThePassword() {
		fill("alice", "secret12", "secret13", true);
		assertTrue(shown("Passwords do not match"));
		assertTrue(createDisabled(), "same length, different last character");
		this.ui.click(field("confirm")).press("backspace").type("2");
		assertFalse(shown("Passwords do not match"));
		assertFalse(createDisabled());
		this.ui.click(field("confirm")).press("backspace").type("X");
		assertTrue(shown("Passwords do not match"));
		assertTrue(createDisabled());
	}

	@Test
	void caseMattersInTheConfirmation() {
		fill("alice", "Secret12", "secret12", true);
		assertTrue(createDisabled());
		assertTrue(shown("Passwords do not match"));
	}

	@Test
	void termsAreRequiredAndCanBeWithdrawn() {
		fill("alice", "secret12", "secret12", false);
		assertTrue(createDisabled(), "terms not accepted");
		final CheckBox terms = this.ui.find(CheckBox.class, box -> "I accept the terms".equals(box.getText()));
		this.ui.click(terms);
		assertFalse(createDisabled());
		this.ui.click(terms);
		assertTrue(createDisabled(), "terms withdrawn");
	}
}
